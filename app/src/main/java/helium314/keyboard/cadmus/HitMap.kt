// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.graphics.Rect
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Where the taps of the user land compared to the key they were meant for, made from what [TypingRecorder] keeps. */
class HitMap(val width: Int, val height: Int, val keys: Map<Int, Rect>, val taps: List<Tap>) {
    /** [x] and [y] count from the middle of the key [meant], where 1 is its width or height */
    class Tap(val meant: Int, val hit: Int, val x: Float, val y: Float)

    enum class Direction { LEFT, RIGHT, UP, DOWN }

    /** out of 100 taps meant for [key], [percent] land on [hit] */
    class Miss(val key: Int, val direction: Direction, val percent: Int, val hit: List<Int>)

    /** where most of the taps for one key land, in pixels of the keyboard */
    class Area(val key: Int, val x: Float, val y: Float, val radiusX: Float, val radiusY: Float)

    private val byKey = taps.groupBy { it.meant }.filterValues { it.size >= MIN_TAPS }

    val hasEnough get() = byKey.isNotEmpty()

    val misses: List<Miss> = byKey.mapNotNull { (key, taps) ->
        val missed = taps.filter { it.hit != key }
        val percent = (100f * missed.size / taps.size).roundToInt()
        if (percent < MIN_PERCENT) return@mapNotNull null
        val x = missed.map { it.x }.average()
        val y = missed.map { it.y }.average()
        val direction = if (abs(x) > abs(y)) if (x < 0) Direction.LEFT else Direction.RIGHT
            else if (y < 0) Direction.UP else Direction.DOWN
        val hit = missed.groupingBy { it.hit }.eachCount().entries.sortedByDescending { it.value }
        Miss(key, direction, percent, hit.filter { it.value * 2 >= hit[0].value }.take(2).map { it.key })
    }.sortedByDescending { it.percent }.take(MAX_MISSES)

    val areas: List<Area> = byKey.mapNotNull { (key, taps) ->
        val rect = keys[key] ?: return@mapNotNull null
        fun spread(values: List<Float>, middle: Double) = sqrt(values.sumOf { (it - middle) * (it - middle) } / values.size).toFloat()
        val x = taps.map { it.x }
        val y = taps.map { it.y }
        Area(key, positionX(rect, x.average().toFloat()), positionY(rect, y.average().toFloat()),
            1.5f * spread(x, x.average()) * rect.width(), 1.5f * spread(y, y.average()) * rect.height())
    }

    fun positionX(key: Rect, x: Float) = key.exactCenterX() + x * key.width()
    fun positionY(key: Rect, y: Float) = key.exactCenterY() + y * key.height()

    companion object {
        const val MIN_TAPS = 20
        const val MIN_PERCENT = 3
        const val MAX_MISSES = 5

        /** null if nothing was recorded */
        fun of(lines: Sequence<String>): HitMap? {
            var width = 0
            var height = 0
            var keys = emptyMap<Int, Rect>()
            val taps = mutableListOf<Tap>()
            lines.forEach { text ->
                val line = runCatching { JSONObject(text) }.getOrNull() ?: return@forEach // the last one may be cut off
                line.optJSONObject("layout")?.let { layout ->
                    width = layout.getInt("w")
                    height = layout.getInt("h")
                    keys = layout.getJSONArray("keys").arrays().associate {
                        it.getInt(0) to Rect(it.getInt(1), it.getInt(2), it.getInt(1) + it.getInt(3), it.getInt(2) + it.getInt(4))
                    }
                }
                val touches = line.optJSONArray("p") ?: return@forEach
                if (!line.has("view")) taps.addAll(tapsOf(touches.arrays().map { intArrayOf(it.getInt(0), it.getInt(1), it.getInt(2)) },
                    line.getString("c"), keys))
            }
            return if (keys.isEmpty() || width <= 0 || height <= 0) null else HitMap(width, height, keys, taps)
        }

        private fun JSONArray.arrays() = List(length()) { getJSONArray(it) }

        /**
         * The word the user kept tells which key each tap was meant for. A tap on another key only counts as a miss if
         * that key is next to it, everything else is a spelling mistake or a change of mind.
         */
        fun tapsOf(touches: List<IntArray>, chosen: String, keys: Map<Int, Rect>): List<Tap> {
            val taps = mutableListOf<Tap>()
            val letters = chosen.lowercase().map { it.code } + ' '.code
            fun add(touch: IntArray, meant: Int) {
                val hit = Character.toLowerCase(touch[0])
                val key = keys[meant] ?: return
                if (hit != meant && !areNeighbors(key, keys[hit] ?: return)) return
                taps.add(Tap(meant, hit, (touch[1] - key.exactCenterX()) / key.width(), (touch[2] - key.exactCenterY()) / key.height()))
            }
            val written = ArrayList<IntArray>()
            val deleted = HashMap<Int, IntArray>() // by position, the last one there
            touches.forEach { touch ->
                if (touch[0] == KeyCode.DELETE) {
                    if (written.isNotEmpty()) deleted[written.lastIndex] = written.removeAt(written.lastIndex)
                } else written.add(touch)
            }
            val count = if (written.lastOrNull()?.get(0) == ' '.code) written.size - 1 else written.size
            if (count != letters.size - 1) return emptyList() // letters are missing or too many, so no telling which is which
            written.forEachIndexed { i, touch -> add(touch, letters[i]) }
            deleted.forEach { (i, touch) ->
                val meant = letters.getOrNull(i) ?: return@forEach
                if (Character.toLowerCase(touch[0]) != meant) add(touch, meant) // else it was only in the way
            }
            return taps
        }

        internal fun areNeighbors(a: Rect, b: Rect): Boolean {
            val space = minOf(a.width(), b.width()) / 2
            return a.left - space < b.right && b.left - space < a.right && a.top - space < b.bottom && b.top - space < a.bottom
        }
    }
}

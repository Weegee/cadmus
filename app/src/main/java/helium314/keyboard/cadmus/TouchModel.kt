// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * What was learned about where the taps for each key land. All offsets count from the middle of the drawn key, in
 * widths and heights of the common key, so that they hold on a keyboard of another size. Only numbers, no words.
 * Guards and results: docs/development/touch-learning.md
 */
class TouchModel {
    /** [n] samples (at most [MEMORY], older ones fade), mean [x], [y] and variance [vx], [vy] */
    class Key(var n: Float = 0f, var x: Float = 0f, var y: Float = 0f, var vx: Float = 0f, var vy: Float = 0f) {
        fun add(dx: Float, dy: Float) {
            n = minOf(n + 1, MEMORY)
            val part = 1 / n
            val wasX = dx - x
            val wasY = dy - y
            x += part * wasX
            y += part * wasY
            vx += part * (wasX * (dx - x) - vx)
            vy += part * (wasY * (dy - y) - vy)
        }

        fun copy(atMost: Float) = Key(minOf(n, atMost), x, y, vx, vy)
    }

    /** what was learned on one layout, by the code of the key */
    class Profile(val keys: MutableMap<Int, Key> = HashMap()) {
        private var usualX = 0f
        private var usualY = 0f

        init { findUsualSpread() }

        fun add(code: Int, dx: Float, dy: Float) {
            if (abs(dx) > OUTLIER || abs(dy) > OUTLIER) return
            keys.getOrPut(code) { Key() }.add(dx, dy)
            findUsualSpread()
        }

        /** where the middle of the area of [code] is, [prior] being where it is without anything learned */
        fun offsetX(code: Int, prior: Float) = offset(keys[code], keys[code]?.x, prior)
        fun offsetY(code: Int, prior: Float) = offset(keys[code], keys[code]?.y, prior)

        private fun offset(key: Key?, mean: Float?, prior: Float) = if (key == null || mean == null) prior
            else ((key.n * mean + PRIOR_WEIGHT * prior) / (key.n + PRIOR_WEIGHT)).coerceIn(-CAP, CAP)

        /** how much larger than usual the area of [code] is, as its taps scatter more or less than usual */
        // of the space bar only the height is learned, so its width stays
        fun widthFactor(code: Int) = if (code == SPACE) 1f else factor(keys[code], keys[code]?.vx, usualX)
        fun heightFactor(code: Int) = factor(keys[code], keys[code]?.vy, usualY)

        private fun factor(key: Key?, variance: Float?, usual: Float) =
            if (key == null || variance == null || usual <= 0 || key.n < 2) 1f
            else (1 + (sqrt(variance) / usual - 1) * key.n / (key.n + PRIOR_WEIGHT)).coerceIn(1 - SPREAD, 1 + SPREAD)

        private fun findUsualSpread() {
            var sumX = 0f
            var sumY = 0f
            var weightX = 0f
            var weight = 0f
            for ((code, key) in keys) {
                if (code != SPACE) {
                    sumX += key.n * sqrt(key.vx)
                    weightX += key.n
                }
                sumY += key.n * sqrt(key.vy)
                weight += key.n
            }
            usualX = if (weightX > 0) sumX / weightX else 0f
            usualY = if (weight > 0) sumY / weight else 0f
        }
    }

    // the one used last is at the end
    private val profiles = LinkedHashMap<String, Profile>()
    private val unsaved = HashMap<String, Profile>() // made from another layout, nothing learned on this one yet

    val isEmpty get() = profiles.isEmpty()

    /**
     * What is known for the layout [id]. A layout never typed on starts with what was learned on the one used last
     * in the same orientation, given little weight so that it is soon replaced by what happens here.
     */
    fun profile(id: String): Profile = profiles[id] ?: unsaved.getOrPut(id) {
        val last = profiles.entries.lastOrNull { it.key.substringBefore('|') == id.substringBefore('|') }?.value
        Profile(last?.keys.orEmpty().mapValuesTo(HashMap()) { it.value.copy(CARRIED) })
    }

    /** the profile of [id] to add to: from now on it is kept, and counts as the one used last */
    fun learnOn(id: String): Profile {
        val profile = profile(id)
        unsaved.clear() // they may hold what is now out of date
        profiles.remove(id)
        profiles[id] = profile
        while (profiles.size > MAX_PROFILES) profiles.remove(profiles.keys.first())
        return profile
    }

    /** what was learned on [id] itself, or null */
    fun learned(id: String): Profile? = profiles[id]

    fun clear() {
        profiles.clear()
        unsaved.clear()
    }

    fun toJson(): String = JSONObject().also { all ->
        all.put("order", org.json.JSONArray(profiles.keys.toList()))
        all.put("profiles", JSONObject().also { byId ->
            profiles.forEach { (id, profile) ->
                byId.put(id, JSONObject().also { keys ->
                    profile.keys.forEach { (code, k) ->
                        keys.put(code.toString(), org.json.JSONArray(listOf(k.n, k.x, k.y, k.vx, k.vy).map { it.toDouble() }))
                    }
                })
            }
        })
    }.toString()

    /** replaces everything with [text] from [toJson]; anything unreadable counts as nothing learned */
    fun read(text: String) {
        clear()
        runCatching {
            val all = JSONObject(text)
            val order = all.getJSONArray("order")
            val byId = all.getJSONObject("profiles")
            for (i in 0 until order.length()) {
                val id = order.getString(i)
                val keys = byId.getJSONObject(id)
                profiles[id] = Profile(keys.keys().asSequence().associateTo(HashMap()) { code ->
                    val v = keys.getJSONArray(code)
                    code.toInt() to Key(v.getDouble(0).toFloat(), v.getDouble(1).toFloat(), v.getDouble(2).toFloat(),
                        v.getDouble(3).toFloat(), v.getDouble(4).toFloat())
                })
            }
        }.onFailure { clear() }
    }

    /** a key as far as the choice needs it: the area that takes touches, where it is drawn, and its usual shift */
    class Spot(val code: Int, val left: Int, val top: Int, val right: Int, val bottom: Int,
               val middleX: Float, val middleY: Float, val width: Int, val height: Int, val priorX: Float)

    companion object {
        /** samples a key remembers; newer ones push the older ones out */
        const val MEMORY = 100f
        /** samples it takes to move an area half the way to where the taps land */
        const val PRIOR_WEIGHT = 10f
        /** samples that count after a change of layout */
        const val CARRIED = 5f
        /** furthest an area moves, in keys: the inner half of a key is always its own */
        const val CAP = 0.25f
        const val SPREAD = 0.15f
        const val OUTLIER = 1f
        private const val SPACE = ' '.code
        private const val MAX_PROFILES = 12

        /**
         * The index of the key meant by a touch at [x], [y], or -1 if it is near none. Without anything learned
         * this is the key whose area holds the touch, shifted by its prior.
         */
        fun choose(x: Int, y: Int, spots: List<Spot>, unitWidth: Int, unitHeight: Int, profile: Profile): Int {
            spots.forEachIndexed { i, s ->
                if (abs(x - s.middleX) < s.width / 4f && abs(y - s.middleY) < s.height / 4f) return i
            }
            var best = -1
            var bestScore = CAP
            spots.forEachIndexed { i, s ->
                val halfWidth = (s.right - s.left) / 2f
                val halfHeight = (s.bottom - s.top) / 2f
                val dx = x - (s.left + halfWidth + profile.offsetX(s.code, s.priorX) * unitWidth)
                val dy = y - (s.top + halfHeight + profile.offsetY(s.code, 0f) * unitHeight)
                // how far outside of the area, in keys; below zero inside
                val score = maxOf((abs(dx) - halfWidth * profile.widthFactor(s.code)) / unitWidth,
                    (abs(dy) - halfHeight * profile.heightFactor(s.code)) / unitHeight)
                // on a border the larger code wins, as in KeyDetector
                if (score < bestScore || score == bestScore && best >= 0 && s.code > spots[best].code) {
                    best = i
                    bestScore = score
                }
            }
            return best
        }
    }
}

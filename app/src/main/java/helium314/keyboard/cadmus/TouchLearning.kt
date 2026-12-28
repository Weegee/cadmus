// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import java.io.File
import java.util.concurrent.Executors

/**
 * Learns per key where the user taps and keeps it in a file of its own, see [TouchModel]. Off unless switched on;
 * never learned in password fields, in incognito mode or where an app forbids learning.
 */
object TouchLearning {
    const val PREF = "cadmus_learn_touches"
    const val DEFAULT = false
    const val FILE = "cadmus_touch.json"
    private const val TAG = "TouchLearning"
    /** fewer letters than this is no letter keyboard, for example the popup of a key */
    private const val MIN_LETTERS = 20

    private val model = TouchModel()
    private var file: File? = null
    private val writer = Executors.newSingleThreadExecutor()
    /** the taps of a corrected word, learned once the correction was left standing */
    private var pending: Pair<String, List<HitMap.Tap>>? = null
    private var pendingUnits: Map<Int, Pair<Float, Float>> = emptyMap()

    val isOn get() = Settings.getValues()?.mLearnTouches == true

    /** reads the file again, at the start and after a backup was restored */
    fun init(context: Context) {
        val stored = File(context.filesDir, FILE)
        file = stored
        pending = null
        model.read(if (stored.isFile) runCatching { stored.readText() }.getOrDefault("") else "")
    }

    /** for the settings, which may run without the keyboard ever having been there */
    fun ensure(context: Context) {
        if (file == null) init(context)
    }

    fun reset() {
        pending = null
        model.clear()
        val stored = file ?: return
        writer.execute { stored.delete() }
    }

    /** where the letters are and how large the keys, so that each layout keeps what was learned on it */
    fun layoutId(letters: Map<Int, Rect>, isLandscape: Boolean): String {
        val rows = letters.entries.groupBy { it.value.top }.toSortedMap().values.joinToString("/") { row ->
            row.sortedBy { it.value.left }.joinToString("") { String(Character.toChars(it.key)) }
        }
        fun usual(sizes: List<Int>) = sizes.sorted()[sizes.size / 2] / 8
        return "${if (isLandscape) "l" else "p"}|${usual(letters.values.map { it.width() })}x" +
            "${usual(letters.values.map { it.height() })}|$rows"
    }

    private fun letterRects(keys: List<Key>) = keys.filter { !it.isSpacer && Character.isLetter(it.code) }
        .associate { Character.toLowerCase(it.code) to Rect(it.x, it.y, it.x + it.width, it.y + it.height) }

    /** the layout of these keys, or null if they are no letter keyboard */
    fun layoutIdOf(keys: List<Key>): String? {
        val letters = letterRects(keys)
        if (letters.size < MIN_LETTERS) return null
        return layoutId(letters, Settings.getValues()?.mDisplayOrientation == Configuration.ORIENTATION_LANDSCAPE)
    }

    /** what is known for the layout [id], or null if learning is off */
    fun profile(id: String?): TouchModel.Profile? = if (id == null || !isOn) null else model.profile(id)

    /** what was learned on a layout with these letters, in either orientation; for the hit map */
    fun learnedOn(context: Context, letters: Map<Int, Rect>): TouchModel.Profile? =
        // while switched off the areas are where they are without learning; the setting is read from the preferences,
        // as the settings may run without the keyboard having loaded them
        if (letters.size < MIN_LETTERS || !context.prefs().getBoolean(PREF, DEFAULT)) null
        else model.learned(layoutId(letters, false)) ?: model.learned(layoutId(letters, true))

    /**
     * Learns from a finished word: [touches] as code, x and y, with those deleted again, on [keyboard]. A word left as
     * typed counts at once. A corrected one counts when the next word is finished without the correction taken back.
     */
    fun onWord(keyboard: Keyboard, touches: List<IntArray>, typed: String, chosen: String) {
        confirmPending()
        if (!isOn || !keyboard.mId.element.isAlphabet) return
        val id = layoutIdOf(keyboard.sortedKeys) ?: return
        val keys = keyboard.sortedKeys.filter { !it.isSpacer }
            .associate { Character.toLowerCase(it.code) to Rect(it.x, it.y, it.x + it.width, it.y + it.height) }
        val taps = HitMap.tapsOf(touches, chosen, keys)
        if (taps.isEmpty()) return
        // from parts of the meant key to parts of the common key
        val units = keys.mapValues { (_, key) ->
            key.width().toFloat() / keyboard.mMostCommonKeyWidth to key.height().toFloat() / keyboard.mMostCommonKeyHeight
        }
        pending = id to taps
        pendingUnits = units
        if (typed == chosen) confirmPending()
    }

    /** the correction was taken back or the word is being changed again: its taps prove nothing */
    fun dropPending() {
        pending = null
    }

    fun confirmPending() {
        val (id, taps) = pending ?: return
        pending = null
        val profile = model.learnOn(id)
        for (tap in taps) {
            val (width, height) = pendingUnits[tap.meant] ?: continue
            // the space bar is so wide that only the height says something
            val x = if (tap.meant == ' '.code) 0f else tap.x * width
            profile.add(tap.meant, x, tap.y * height)
        }
        save()
    }

    private fun save() {
        val stored = file ?: return
        val text = model.toJson()
        writer.execute {
            try {
                val new = File(stored.path + ".new")
                new.writeText(text)
                new.renameTo(stored)
            } catch (e: Exception) {
                Log.w(TAG, "not saved: ${e.javaClass.simpleName}")
            }
        }
    }

    /** for tests: everything that was to be written is on disk when this returns */
    internal fun flush() = writer.submit {}.get()

    /**
     * The sweet spot of [key] for the correction, moved from [usual] towards where its taps land as far as
     * there are taps. [isX] picks the direction, [unit] is the common key width or height.
     */
    @JvmStatic
    fun sweetSpot(id: String?, key: Key, usual: Float, unit: Int, isX: Boolean): Float {
        val learned = profile(id)?.keys?.get(Character.toLowerCase(key.code)) ?: return usual
        if (!Character.isLetter(key.code)) return usual
        val middle = if (isX) key.x + key.width / 2f else key.y + key.height / 2f
        val there = middle + (if (isX) learned.x else learned.y).coerceIn(-TouchModel.CAP, TouchModel.CAP) * unit
        return (learned.n * there + TouchModel.PRIOR_WEIGHT * usual) / (learned.n + TouchModel.PRIOR_WEIGHT)
    }

    @JvmStatic
    fun idFor(keys: List<Key>): String? = if (isOn) layoutIdOf(keys) else null
}

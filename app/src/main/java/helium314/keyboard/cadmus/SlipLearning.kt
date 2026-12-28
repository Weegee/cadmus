// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.graphics.Rect
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.Log
import java.io.File
import java.util.concurrent.Executors

/**
 * Learns which letters the user confuses and lets that weigh in the correction, see [SlipModel]. Off unless switched
 * on; never learned in password fields, in incognito mode or where an app forbids learning.
 */
object SlipLearning {
    const val PREF = "cadmus_learn_slips"
    const val DEFAULT = false
    const val FILE = "cadmus_slips.json"
    private const val TAG = "SlipLearning"
    /** how much a habitual slip can raise the score of a suggestion */
    private const val GAIN = 0.3f
    private const val MAX_RANKED = 10

    private val model = SlipModel()
    private var file: File? = null
    private val writer = Executors.newSingleThreadExecutor()
    /** the slips of a corrected word, learned once the correction was left standing */
    private var pending: List<Slip>? = null
    private var letters: Pair<Keyboard, Map<Int, Rect>>? = null

    val isOn get() = Settings.getValues()?.mLearnSlips == true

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

    private fun lettersOf(keyboard: Keyboard): Map<Int, Rect> {
        letters?.let { if (it.first === keyboard) return it.second }
        val rects = keyboard.sortedKeys.filter { !it.isSpacer && Character.isLetter(it.code) }
            .associate { Character.toLowerCase(it.code) to Rect(it.x, it.y, it.x + it.width, it.y + it.height) }
        letters = keyboard to rects
        return rects
    }

    /**
     * Whether [slip] counts on [keyboard]: one key for another only if the two lie next to each other on the layout
     * shown now, apart from letters that differ by a mark.
     */
    private fun fits(slip: Slip, keyboard: Keyboard): Boolean {
        if (slip.kind == Slip.Kind.OTHER) return false
        if (slip.kind != Slip.Kind.NEIGHBOUR || slip.isMark) return true
        val keys = lettersOf(keyboard)
        return HitMap.areNeighbors(keys[slip.a] ?: return false, keys[slip.b] ?: return false)
    }

    /**
     * Learns from a finished word: [touches] as code, x and y, with those deleted again. A corrected word counts when
     * the next one is finished without the correction taken back. A word left as typed counts the neighbouring keys
     * that were deleted and typed again.
     */
    fun onWord(keyboard: Keyboard, touches: List<IntArray>, typed: String, chosen: String) {
        confirmPending()
        if (!isOn || !keyboard.mId.element.isAlphabet) return
        if (typed.equals(chosen, true)) {
            if (touches.none { it[0] == KeyCode.DELETE }) return
            learn(HitMap.tapsOf(touches, chosen, lettersOf(keyboard)).filter { it.hit != it.meant }
                .map { Slip(Slip.Kind.NEIGHBOUR, it.hit, it.meant) })
        } else pending = Slip.between(typed, chosen).filter { fits(it, keyboard) }
    }

    /** the word is being changed again: it proves nothing */
    fun dropPending() {
        pending = null
    }

    fun confirmPending() {
        val slips = pending ?: return
        pending = null
        learn(slips)
    }

    /** the correction of [typed] to [committed] was taken back: that counts against it */
    fun onReverted(keyboard: Keyboard, typed: String, committed: String) {
        pending = null
        if (!isOn) return
        learn(Slip.between(typed, committed).filter { fits(it, keyboard) }, refused = true)
    }

    private fun learn(slips: List<Slip>, refused: Boolean = false) {
        if (slips.isEmpty()) return
        slips.forEach { model.add(it, refused) }
        save()
    }

    /** false if corrections like this one were mostly taken back: then it is only suggested */
    fun allows(typed: String, correction: String, keyboard: Keyboard): Boolean =
        !isOn || model.isEmpty || Slip.between(typed, correction).none { fits(it, keyboard) && model.isRefused(it) }

    /** raises the suggestions that undo a slip the user makes often, and sorts them in again */
    fun rank(suggestions: MutableList<SuggestedWordInfo>, typed: String, keyboard: Keyboard) {
        if (!isOn || model.isEmpty || !keyboard.mId.element.isAlphabet) return
        var changed = false
        for (i in 0 until minOf(suggestions.size, MAX_RANKED)) {
            val info = suggestions[i]
            if (info.score <= 0 || info.isKindOf(SuggestedWordInfo.KIND_WHITELIST)
                || info.isKindOf(SuggestedWordInfo.KIND_SHORTCUT)) continue
            val slips = Slip.between(typed, info.word)
            // every difference has to be a slip of this user, on this layout
            val weight = slips.minOfOrNull { if (fits(it, keyboard)) model.weight(it) else 0f } ?: continue
            if (weight <= 0f) continue
            val score = (info.score * (1.0 + GAIN * weight)).coerceAtMost(Int.MAX_VALUE - 1.0).toInt()
            suggestions[i] = info.copy(score = score).also { it.wordToReplace = info.wordToReplace }
            changed = true
        }
        if (changed) suggestions.sortByDescending { it.score }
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
}

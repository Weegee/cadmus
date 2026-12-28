// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.text.InputType
import android.view.MotionEvent
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.LastComposedWord
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.InputTypeUtils
import helium314.keyboard.latin.utils.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Records how the user wrote each finished word, so the keyboard can learn where the fingers land and how mistakes arise.
 *
 * Off by default. The file stays in the storage of this app, outside of any backup, and is encrypted until
 * the phone is unlocked. Never recorded: password fields, incognito mode, fields that forbid learning, and
 * anything beside words and numbers (addresses, links). See docs/development/recording.md for the format.
 */
object TypingRecorder {
    const val PREF_RECORD_TYPING = "cadmus_record_typing"
    const val DEFAULT_RECORD_TYPING = false
    private const val TAG = "TypingRecorder"
    private const val MAX_BYTES = 30L * 1024 * 1024
    private const val NEWEST_BYTES = 4L * 1024 * 1024 // about 10000 words, read in a moment
    private const val MAX_TOUCHES = 96
    private const val MAX_CANDIDATES = 5
    private const val RECENT_TOUCHES = 4 // the one before a mark, with fingers overlapping
    private const val UNKNOWN_CODE = 0

    /** one finger on the keyboard; [code] is what it typed, [UNKNOWN_CODE] for a character from a long press */
    private class Touch(val pointer: Int, val x: Int, val y: Int, val time: Long, val contact: List<Int>) {
        var code = UNKNOWN_CODE
        var endX = x
        var endY = y
        var held = -1L // until the finger has left
    }

    /** a line for the file and the touches it holds */
    private class Line(val touches: List<Touch>, val write: () -> Unit)

    private val writer = Executors.newSingleThreadExecutor()
    private val touches = ArrayDeque<Touch>()
    private var lastKeyed: Touch? = null // the latest one that typed something
    private var swiping: Touch? = null // began a swipe whose result is not there yet
    private val recent = ArrayDeque<Touch>() // unlike touches, kept when a word is finished
    private val waiting = ArrayDeque<Line>() // in the order they were made
    private var resumedWord: String? = null
    private var lastLayout = ""
    internal var maxBytes = MAX_BYTES // smaller in tests

    // The app keeps its settings where they are readable before the first unlock (/data/user_de). This file belongs
    // in the storage that opens with the unlock (/data/user), for which Android has no public call.
    private fun file(context: Context): File {
        val folder = File(context.applicationContext.noBackupFilesDir.path.replace("/user_de/", "/user/"))
        folder.mkdirs()
        return File(folder, "typing.jsonl")
    }

    private fun isAllowed(settings: SettingsValues?) = settings != null && settings.mRecordTyping && isPrivacyOk(settings)

    /** touches are kept in memory for the recording and for [TouchLearning] and [SlipLearning], which store numbers only */
    private fun isCollecting(settings: SettingsValues?) = settings != null
        && (settings.mRecordTyping || settings.mLearnTouches || settings.mLearnSlips) && isPrivacyOk(settings)

    private fun isPrivacyOk(settings: SettingsValues) = !settings.mIncognitoModeEnabled && !settings.mInputAttributes.mIsPasswordField
        // number, phone and date fields hold codes and card numbers, and cannot say that they forbid learning
        && settings.mInputAttributes.mInputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT

    fun isPlainWord(word: String) = word.isNotEmpty() && word.length <= 48
        && word.all { it.isLetterOrDigit() || it == '\'' || it == '’' || it == '-' } && word.any { it.isLetterOrDigit() }

    /** another text field: nothing from the one before may end up in the next word */
    fun onNewField() {
        writeWaiting(all = true)
        TouchLearning.confirmPending()
        SlipLearning.confirmPending()
        touches.clear()
        recent.clear()
        resumedWord = null
    }

    fun onTouchDown(pointer: Int, event: MotionEvent, index: Int) {
        // the first finger down: whatever was still on the keyboard is gone, seen leaving or not
        if (event.actionMasked == MotionEvent.ACTION_DOWN) writeWaiting(all = true)
        onTouchDown(pointer, event.getX(index).toInt(), event.getY(index).toInt(), event.eventTime,
            listOf(event.getTouchMajor(index).toInt(), event.getTouchMinor(index).toInt(),
                Math.toDegrees(event.getOrientation(index).toDouble()).toInt(), (event.getPressure(index) * 1000).toInt()))
    }

    fun onTouchDown(pointer: Int, x: Int, y: Int, time: Long, contact: List<Int>) {
        if (!isCollecting(Settings.getValues())) return recent.clear()
        if (touches.size >= MAX_TOUCHES) touches.removeFirst()
        if (recent.size >= RECENT_TOUCHES) recent.removeFirst()
        val touch = Touch(pointer, x, y, time, contact)
        touches.addLast(touch)
        recent.addLast(touch)
    }

    fun onTouchUp(pointer: Int, x: Int, y: Int, time: Long) {
        val touch = recent.lastOrNull { it.pointer == pointer } ?: touches.lastOrNull { it.pointer == pointer }
            // a finger held through several other taps: its word is finished, only the waiting line knows it
            ?: waiting.flatMap { it.touches }.lastOrNull { it.pointer == pointer && it.held < 0 } ?: return
        touch.endX = x
        touch.endY = y
        touch.held = time - touch.time
        writeWaiting()
    }

    /** the finger [pointer] turned out to swipe, which may finish a tapped word while it is still down */
    fun onSwipeStart(pointer: Int) {
        swiping = touches.lastOrNull { it.pointer == pointer }
    }

    /** the swipe made a word, and what was tapped before it is finished: the next word to finish is the swiped one */
    fun onSwipeRecognised() {
        swiping = null
    }

    /** the swipe was cancelled or made no word, so its finger is part of none */
    fun onSwipeDropped() {
        touches.remove(swiping)
        swiping = null
    }

    /** the key a touch turned out to be */
    fun onKey(pointer: Int, code: Int) {
        touches.lastOrNull { it.pointer == pointer }?.let {
            it.code = code
            lastKeyed = it
        }
        val at = recent.indexOfLast { it.pointer == pointer }
        if (at < 0) return
        recent[at].code = code
        if (code == '.'.code || code == ','.code) recordMark(recent.getOrNull(at - 1), recent[at])
    }

    /** The press on the delete key only took back a pending space: it deleted no letter of the next word. */
    fun onPendingSpaceDropped() {
        // another finger may have landed since
        val at = touches.indexOfLast { it.code == KeyCode.DELETE }
        if (at >= 0 && at >= touches.size - 2) touches.removeAt(at)
    }

    /**
     * Takes away the touches of what is finished now. A finger may land before the one on the space bar has left,
     * so what came after the key that ended it stays for the next word. Without such a key, all go.
     * A swiping finger belongs to the next word too, until the swipe has become a word.
     */
    private fun takeFinished(isSwipe: Boolean = false, isPicked: Boolean = false, isDeleted: Boolean = false): List<Touch> {
        val at = if (isPicked) -1 else touches.indexOfFirst { it === lastKeyed } // a suggestion was tapped, no key
        val code = lastKeyed?.code ?: UNKNOWN_CODE
        val count = when {
            at < 0 -> touches.size
            // the first letter of the next word is what ends a swiped one
            isPartOfWord(code) -> if (isSwipe) at else touches.size
            code > 0 || isDeleted && code == KeyCode.DELETE -> at + 1
            else -> touches.size
        }
        val swipeAt = touches.indexOfFirst { it === swiping }
        return List(if (swipeAt < 0) count else minOf(count, swipeAt)) { touches.removeFirst() }
    }

    /** a finished word that is not recorded, for example a snippet */
    fun onWordSkipped(isSwipe: Boolean) {
        takeFinished(isSwipe)
        resumedWord = null
    }

    /**
     * Period and comma get a line of their own: after the space bar they belong to no word. [before] shows the way
     * the finger came. Not in fields for addresses and links, where they are part of one.
     */
    private fun recordMark(before: Touch?, mark: Touch) {
        val settings = Settings.getValues()
        if (!isAllowed(settings) || InputTypeUtils.isUriOrEmailType(settings.mInputAttributes.mInputType)) return
        val switcher = KeyboardSwitcher.getInstance()
        val keyboard = switcher.keyboard ?: return
        val context = switcher.mainKeyboardView?.context ?: return
        write(context, JSONObject(), keyboard, "m", listOfNotNull(before, mark))
    }

    /** the cursor went back into a finished word, so what follows is a correction of it */
    fun onWordResumed(word: String) {
        TouchLearning.dropPending()
        SlipLearning.dropPending()
        resumedWord = word
    }

    /** the best suggestions with their scores */
    fun candidatesOf(suggestions: SuggestedWords) = List(minOf(suggestions.size, 2 * MAX_CANDIDATES)) {
        suggestions.getWord(it) to suggestions.getInfo(it).score
    }

    fun onWordCommitted(
        context: Context, settings: SettingsValues, typed: String, chosen: String, commitType: Int,
        pointers: InputPointers, isSwipe: Boolean, isResumed: Boolean, locale: String,
        previousWord: CharSequence?, candidates: List<Pair<String, Int>>
    ) {
        val original = if (isResumed) resumedWord else null
        val finished = takeFinished(isSwipe, isPicked = commitType == LastComposedWord.COMMIT_TYPE_MANUAL_PICK)
        val typedWith = if (isSwipe || isResumed) null else touchesOf(finished, typed)
        resumedWord = null
        if (typedWith != null && isCollecting(settings) && isPlainWord(typed) && isPlainWord(chosen)) {
            KeyboardSwitcher.getInstance().keyboard?.let { keyboard ->
                val taps = typedWith.map { intArrayOf(it.code, it.x, it.y) }
                TouchLearning.onWord(keyboard, taps, typed, chosen)
                SlipLearning.onWord(keyboard, taps, typed, chosen)
            }
        } else {
            TouchLearning.confirmPending()
            SlipLearning.confirmPending()
        }
        if (!isAllowed(settings) || !isPlainWord(typed) || !isPlainWord(chosen)) return
        if (isResumed && (original == null || original == chosen || !isPlainWord(original))) return // only looked at
        val keyboard = KeyboardSwitcher.getInstance().keyboard ?: return
        val line = JSONObject().put("t", typed).put("c", chosen).put("k", commitType).put("l", locale)
        if (original != null) line.put("o", original)
        if (isSwipe) line.put("s", path(pointers))
        if (previousWord != null && isPlainWord(previousWord.toString())) line.put("b", previousWord.toString())
        val best = candidates.filter { isPlainWord(it.first) }.distinctBy { it.first }.take(MAX_CANDIDATES)
        if (best.isNotEmpty()) line.put("a", JSONArray(best.map { JSONArray(listOf(it.first, it.second)) }))
        write(context, line, keyboard, "p", typedWith)
    }

    /** the word made of a swipe was wrong: the user deleted it at once */
    fun onSwipeRejected(context: Context, settings: SettingsValues, word: String, pointers: InputPointers) {
        takeFinished(isDeleted = true)
        if (!isAllowed(settings) || !isPlainWord(word)) return
        val keyboard = KeyboardSwitcher.getInstance().keyboard ?: return
        val line = JSONObject().put("n", word).put("s", path(pointers)).toString()
        val layout = layout(keyboard)
        writeInOrder { write(context, line, layout) }
    }

    /** the user took an automatic correction back */
    fun onReverted(context: Context, settings: SettingsValues, typed: String, committed: String) {
        takeFinished(isDeleted = true)
        TouchLearning.dropPending()
        SlipLearning.dropPending()
        if (isCollecting(settings) && isPlainWord(typed) && isPlainWord(committed)) {
            KeyboardSwitcher.getInstance().keyboard?.let { SlipLearning.onReverted(it, typed, committed) }
        }
        if (!isAllowed(settings) || !isPlainWord(typed) || !isPlainWord(committed)) return
        val line = JSONObject().put("r", typed).put("c", committed).toString()
        writeInOrder { write(context, line, null) }
    }

    /**
     * The touches that made [typed], with those deleted again and the space bar after it. Null if they do not
     * explain the word, for example because a part was pasted.
     * Each one: code, x, y, x and y where the finger left, ms since the touch before, ms held,
     * long and short side of the finger, its angle and pressure
     */
    private fun touchesOf(finished: List<Touch>, typed: String): List<Touch>? {
        val last = finished.lastOrNull()?.code ?: return null
        val isEnded = last > 0 && !isPartOfWord(last) // by the separator this very touch typed
        val end = if (isEnded) finished.size - 1 else finished.size
        var start = end
        while (start > 0 && (finished[start - 1].code <= 0 || isPartOfWord(finished[start - 1].code))) start--
        if (!explains(finished.subList(start, end), typed)) return null
        return finished.subList(start, if (last == ' '.code) end + 1 else end)
    }

    private fun isPartOfWord(code: Int) = Character.isLetterOrDigit(code) || code == '\''.code || code == '-'.code

    private fun explains(word: List<Touch>, typed: String): Boolean {
        val written = ArrayList<Int>()
        for (touch in word) when {
            touch.code == KeyCode.DELETE -> if (written.isEmpty()) return false else written.removeAt(written.lastIndex)
            touch.code >= 0 -> written.add(touch.code)
        }
        val expected = StringUtils.toCodePointArray(typed)
        return written.size == expected.size && written.indices.all {
            written[it] == UNKNOWN_CODE || Character.toLowerCase(written[it]) == Character.toLowerCase(expected[it])
        }
    }

    private fun toJson(word: List<Touch>): JSONArray {
        var before = -1L
        return JSONArray(word.map { touch ->
            val pause = if (before < 0) -1 else minOf(touch.time - before, 9999)
            before = touch.time
            JSONArray(listOf(touch.code, touch.x, touch.y, touch.endX, touch.endY, pause, minOf(touch.held, 9999)) + touch.contact)
        })
    }

    /** the swipe as x, y and ms since its start */
    private fun path(pointers: InputPointers): JSONArray {
        val size = pointers.pointerSize
        val start = if (size > 0) pointers.times[0] else 0
        return JSONArray(listOf(JSONArray(pointers.xCoordinates.take(size)), JSONArray(pointers.yCoordinates.take(size)),
            JSONArray(pointers.times.take(size).map { it - start })))
    }

    private fun layout(keyboard: Keyboard): String = JSONObject()
        .put("w", keyboard.mOccupiedWidth).put("h", keyboard.mOccupiedHeight)
        .put("keys", JSONArray(keyboard.sortedKeys.filter { !it.isSpacer }
            .map { JSONArray(listOf(Character.toLowerCase(it.code), it.x, it.y, it.width, it.height)) }))
        .toString()

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /**
     * The keyboard lets go of the space bar itself when the next finger leaves first, so a word can be finished
     * while one of its fingers is still down. Its line waits for that finger, and later lines wait behind it.
     */
    private fun writeInOrder(touches: List<Touch> = emptyList(), write: () -> Unit) {
        waiting.addLast(Line(touches, write))
        writeWaiting()
    }

    /** With [all] also the lines whose fingers were never seen to leave. */
    private fun writeWaiting(all: Boolean = false) {
        while (waiting.isNotEmpty() && (all || waiting.first().touches.none { it.held < 0 })) waiting.removeFirst().write()
    }

    /** [touches] go into [line] as [field], with where and when their fingers left */
    private fun write(context: Context, line: JSONObject, keyboard: Keyboard, field: String, touches: List<Touch>?) {
        // digits come from the symbol view, whose keys sit elsewhere
        val isLetters = keyboard.mId.element.isAlphabet
        if (!isLetters) line.put("view", keyboard.mId.element.name)
        val layout = if (isLetters) layout(keyboard) else null
        writeInOrder(touches.orEmpty()) {
            if (touches != null) line.put(field, toJson(touches))
            write(context, line.toString(), layout)
        }
    }

    private fun write(context: Context, line: String, layout: String?) {
        writer.execute {
            try {
                val file = file(context)
                if (file.length() > maxBytes) dropOlderHalf(file)
                val text = StringBuilder()
                // the day, not the time: enough to train on older words and test on newer ones
                val day = today()
                if (layout != null && day + layout != lastLayout) {
                    text.append(JSONObject().put("day", day).put("v", BuildConfig.VERSION_NAME).put("layout", JSONObject(layout))).append('\n')
                    lastLayout = day + layout
                }
                file.appendText(text.append(line).append('\n').toString())
            } catch (e: Exception) { // storage is locked before the first unlock; typing must go on
                Log.w(TAG, "word not recorded: ${e.javaClass.simpleName}")
            }
        }
    }

    /** the newer words tell more about how the user types today */
    private fun dropOlderHalf(file: File) {
        val rest = File(file.path + ".new")
        var toSkip = file.length() / 2
        var layout: String? = null
        rest.bufferedWriter().use { out ->
            file.forEachLine { line ->
                if (toSkip > 0) {
                    toSkip -= line.length + 1
                    if (line.startsWith("{\"day\"")) layout = line
                    if (toSkip <= 0) layout?.let { out.appendLine(it) }
                } else out.appendLine(line)
            }
        }
        rest.renameTo(file)
    }

    fun countWords(context: Context): Int = try {
        file(context).useLines { lines -> lines.count { it.startsWith("{\"t\"") } }
    } catch (_: Exception) { 0 }

    /** Hands over the newest lines, after the layout they were typed on. Waits for the file, so not for the main thread. */
    fun <T> readNewest(context: Context, bytes: Long = NEWEST_BYTES, use: (Sequence<String>) -> T): T? = writer.submit(Callable {
        val file = file(context).takeIf { it.exists() } ?: return@Callable null
        var toSkip = file.length() - bytes
        var layout: String? = null
        file.useLines { lines ->
            use(lines.flatMap { line ->
                if (toSkip <= 0) return@flatMap listOfNotNull(layout, line).also { layout = null }
                toSkip -= line.length + 1
                if (line.startsWith("{\"day\"")) layout = line
                emptyList()
            })
        }
    }).get()

    fun export(context: Context, out: OutputStream) {
        writer.submit { file(context).takeIf { it.exists() }?.inputStream()?.use { it.copyTo(out) } }.get()
    }

    fun delete(context: Context) {
        waiting.clear()
        writer.submit { file(context).delete(); lastLayout = "" }.get()
    }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.util.concurrent.Executors

/**
 * Records where the user touched the keyboard for each finished word, so the keyboard can learn from it.
 *
 * Off by default. The file stays in the storage of this app, outside of any backup, and is encrypted until
 * the phone is unlocked. Never recorded: password fields, incognito mode, fields that forbid learning, and
 * anything beside words and numbers (addresses, links).
 */
object TypingRecorder {
    const val PREF_RECORD_TYPING = "cadmus_record_typing"
    const val DEFAULT_RECORD_TYPING = false
    private const val TAG = "TypingRecorder"
    private const val MAX_BYTES = 30L * 1024 * 1024

    private val writer = Executors.newSingleThreadExecutor()
    private val removed = ArrayList<IntArray>()
    private var lastLayout = ""

    // The app keeps its settings where they are readable before the first unlock (/data/user_de). This file belongs
    // in the storage that opens with the unlock (/data/user), for which Android has no public call.
    private fun file(context: Context): File {
        val folder = File(context.applicationContext.noBackupFilesDir.path.replace("/user_de/", "/user/"))
        folder.mkdirs()
        return File(folder, "typing.jsonl")
    }

    fun isPlainWord(word: String) = word.isNotEmpty() && word.length <= 48
        && word.all { it.isLetterOrDigit() || it == '\'' || it == '’' || it == '-' } && word.any { it.isLetterOrDigit() }

    /** a character of the current word was deleted: what the user touched there was probably a mistake */
    fun onDeleted(codePoint: Int, x: Int, y: Int) {
        if (removed.size < 32) removed.add(intArrayOf(codePoint, x, y))
    }

    fun onWordCommitted(
        context: Context, settings: SettingsValues, typed: String, chosen: String, commitType: Int,
        pointers: InputPointers, isSwipe: Boolean, locale: String
    ) {
        val deleted = ArrayList(removed)
        removed.clear()
        if (!settings.mRecordTyping || settings.mIncognitoModeEnabled || settings.mInputAttributes.mIsPasswordField || isSwipe) return
        if (!isPlainWord(typed) || !isPlainWord(chosen)) return
        val keyboard = KeyboardSwitcher.getInstance().keyboard ?: return
        val count = minOf(typed.codePointCount(0, typed.length), pointers.pointerSize)
        val line = JSONObject()
            .put("t", typed).put("c", chosen).put("k", commitType).put("l", locale)
            .put("x", JSONArray(pointers.xCoordinates.take(count))).put("y", JSONArray(pointers.yCoordinates.take(count)))
        if (deleted.isNotEmpty()) line.put("d", JSONArray(deleted.map { JSONArray(it.toList()) }))
        // digits come from the symbol view, whose keys sit elsewhere
        val isLetters = keyboard.mId.element.isAlphabet
        if (!isLetters) line.put("view", keyboard.mId.element.name)
        write(context, line.toString(), if (isLetters) layout(keyboard) else null)
    }

    /** the user took an automatic correction back */
    fun onReverted(context: Context, settings: SettingsValues, typed: String, committed: String) {
        if (!settings.mRecordTyping || settings.mIncognitoModeEnabled || settings.mInputAttributes.mIsPasswordField) return
        if (!isPlainWord(typed) || !isPlainWord(committed)) return
        write(context, JSONObject().put("r", typed).put("c", committed).toString(), null)
    }

    private fun layout(keyboard: Keyboard): String = JSONObject()
        .put("w", keyboard.mOccupiedWidth).put("h", keyboard.mOccupiedHeight)
        .put("keys", JSONArray(keyboard.sortedKeys.filter { !it.isSpacer }
            .map { JSONArray(listOf(Character.toLowerCase(it.code), it.x, it.y, it.width, it.height)) }))
        .toString()

    private fun write(context: Context, line: String, layout: String?) {
        writer.execute {
            try {
                val file = file(context)
                if (file.length() > MAX_BYTES) return@execute
                val text = StringBuilder()
                if (layout != null && layout != lastLayout) {
                    // the day, not the time: enough to train on older words and test on newer ones
                    text.append(JSONObject().put("day", LocalDate.now().toString()).put("layout", JSONObject(layout))).append('\n')
                    lastLayout = layout
                }
                file.appendText(text.append(line).append('\n').toString())
            } catch (e: Exception) { // storage is locked before the first unlock; typing must go on
                Log.w(TAG, "word not recorded: ${e.javaClass.simpleName}")
            }
        }
    }

    fun countWords(context: Context): Int = try {
        file(context).useLines { lines -> lines.count { it.startsWith("{\"t\"") } }
    } catch (_: Exception) { 0 }

    fun export(context: Context, out: OutputStream) {
        writer.submit { file(context).takeIf { it.exists() }?.inputStream()?.use { it.copyTo(out) } }.get()
    }

    fun delete(context: Context) {
        writer.submit { file(context).delete(); lastLayout = "" }.get()
    }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.backgroundScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Words the user removed from the suggestions of one language. The dictionaries that come with the app can't be changed,
 * so these words are kept in a file with one word per line.
 */
class BlockedWords(private val file: File?) {
    private val scope = backgroundScope(Dispatchers.IO)
    private val words: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val changes = HashMap<String, Boolean>() // since the start, the last one per word
    private var isLoaded = false
    private var isUnsaved = false
    private var isClosed = false

    init {
        scope.launch { load() }
    }

    operator fun contains(word: String) = word in words

    /** all of them; reads the file if needed, so not for the main thread */
    fun all(): List<String> {
        load()
        return words.sorted()
    }

    fun add(word: String) = change(word, true)

    fun remove(word: String) = change(word, false)

    private fun change(word: String, isBlocked: Boolean) {
        synchronized(changes) {
            changes[word] = isBlocked
            isUnsaved = true
            if (isBlocked) words.add(word) else words.remove(word)
        }
        scope.launch { save() }
    }

    @Synchronized
    private fun load() {
        if (isLoaded) return
        isLoaded = true
        try {
            val saved = if (file?.isFile == true) CadmusLog.io("words.read") { file.readLines() } else return
            // what was changed in the meantime is newer than the file
            synchronized(changes) { words.addAll(saved.filter { it.isNotEmpty() && changes[it] != false }) }
        } catch (e: IOException) {
            Log.e(TAG, "can't read ${file?.name}", e)
        }
    }

    // always writes the whole list as it is now, so it doesn't matter in which order the changes get here
    @Synchronized
    private fun save() {
        if (file == null || isClosed) return
        load()
        val lines = synchronized(changes) {
            if (!isUnsaved) return
            isUnsaved = false
            words.sorted()
        }
        try {
            if (file.isDirectory) file.delete()
            file.parentFile?.mkdirs()
            // a half-written file would lose the whole list
            val new = File(file.path + ".new")
            CadmusLog.io("words.write") { new.writeText(lines.joinToString("") { "$it\n" }) }
            if (!new.renameTo(file)) throw IOException("can't rename ${new.name}")
        } catch (e: IOException) {
            Log.e(TAG, "can't write ${file.name}", e)
        }
    }

    /** Afterwards nothing is written any more, the file may be replaced. */
    @Synchronized
    private fun close() {
        save()
        isClosed = true
    }

    companion object {
        private const val TAG = "BlockedWords"
        private val byPath = ConcurrentHashMap<String, BlockedWords>()

        /** The same list for everyone, so that no one overwrites the words of another. */
        fun of(locale: Locale, context: Context?): BlockedWords {
            val filesDir = context?.filesDir ?: return BlockedWords(null)
            val file = File(File(filesDir, "blacklists"), locale.toLanguageTag() + ".txt")
            return byPath.getOrPut(file.path) { BlockedWords(file) }
        }

        /** Needed before and after a backup replaces the files. */
        fun forgetAll() {
            byPath.values.forEach { it.close() }
            byPath.clear()
        }
    }
}

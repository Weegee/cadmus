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
    private var isLoaded = false

    init {
        scope.launch { load() }
    }

    operator fun contains(word: String) = word in words

    /** all of them; reads the file if needed, so not for the main thread */
    fun all(): List<String> {
        load()
        return words.sorted()
    }

    fun add(word: String) {
        if (words.add(word)) scope.launch { save { words.add(word) } }
    }

    fun remove(word: String) {
        if (words.remove(word)) scope.launch { save { words.remove(word) } }
    }

    @Synchronized
    private fun load() {
        if (isLoaded) return
        isLoaded = true
        try {
            if (file?.isFile == true) words.addAll(file.readLines().filter { it.isNotEmpty() })
        } catch (e: IOException) {
            Log.e(TAG, "can't read ${file?.name}", e)
        }
    }

    // always writes the whole list, so it doesn't matter in which order the changes get here
    @Synchronized
    private fun save(change: () -> Unit) {
        load()
        change()
        if (file == null) return
        try {
            if (file.isDirectory) file.delete()
            file.parentFile?.mkdirs()
            file.writeText(words.sorted().joinToString("") { "$it\n" })
        } catch (e: IOException) {
            Log.e(TAG, "can't write ${file.name}", e)
        }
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

        /** Needed when a backup has replaced the files. */
        fun forgetAll() = byPath.clear()
    }
}

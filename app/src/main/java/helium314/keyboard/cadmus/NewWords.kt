// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import helium314.keyboard.latin.dictionary.DictionaryFactory
import helium314.keyboard.latin.utils.Log
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A word no dictionary knows is learned only after it was typed several times, so that typing mistakes do not become
 * words. Kept are these words and a number each: a use counts for the word, taking it back or deleting it against it.
 * Capitals are ignored. All methods read or write a file, so they are not for the main thread.
 */
class NewWords(private val file: File) {
    /** the words used last are at the end */
    private val counts by lazy { load() }

    /**
     * Counts one more use of an unknown word and returns how often it goes into the user history now: not before
     * [needed] uses, then with all of them, and once for every use of a word that [isLearned] already.
     */
    @Synchronized
    fun timesToLearn(word: String, needed: Int, isLearned: Boolean): Int {
        val count = put(word, count(word) + 1)
        return if (isLearned) 1 else if (count < needed) 0 else count
    }

    /** A word just typed always counts against itself, an older one only if it was counted before. */
    @Synchronized
    fun takenBack(word: String, justTyped: Boolean) {
        if (justTyped || word.lowercase() in counts) put(word, maxOf(AGAINST_MOST, count(word) - 1))
    }

    /** a word the user deleted has to be typed more often than a new one; returns what counted before */
    @Synchronized
    fun deleted(word: String): Int = count(word).also { put(word, -USES) }

    @Synchronized
    fun set(word: String, count: Int) {
        put(word, count)
    }

    @Synchronized
    fun count(word: String) = counts[word.lowercase()] ?: 0

    @Synchronized
    fun clear() {
        counts.clear()
        file.delete()
    }

    private fun put(word: String, count: Int): Int {
        val key = word.lowercase()
        counts.remove(key) // to the end
        counts[key] = count
        while (counts.size > MOST_WORDS) counts.remove(counts.keys.first())
        save()
        return count
    }

    private fun load(): LinkedHashMap<String, Int> {
        val loaded = LinkedHashMap<String, Int>()
        try {
            if (file.isFile) CadmusLog.io("newwords.read") { file.readLines() }.forEach {
                val count = it.substringAfter('\t', "").toIntOrNull() ?: return@forEach
                loaded[it.substringBefore('\t')] = count
            }
        } catch (e: IOException) {
            Log.e(TAG, "can't read ${file.name}", e)
        }
        return loaded
    }

    private fun save() {
        try {
            file.parentFile?.mkdirs()
            // a half-written file would lose all counts
            val new = File(file.path + ".new")
            CadmusLog.io("newwords.write") { new.writeText(counts.entries.joinToString("") { "${it.key}\t${it.value}\n" }) }
            if (!new.renameTo(file)) throw IOException("can't rename ${new.name}")
        } catch (e: IOException) {
            Log.e(TAG, "can't write ${file.name}", e)
        }
    }

    companion object {
        private const val TAG = "NewWords"

        /** uses until an unknown word is learned */
        const val USES = 2
        /** the same for a word one typing mistake away from a frequent word */
        const val USES_NEAR = 4
        /** the lowest frequency of a main dictionary (0 to 255) that makes a word frequent */
        const val FREQUENT = 100

        private const val AGAINST_MOST = -4
        private const val MOST_WORDS = 2000
        private const val LETTERS = "abcdefghijklmnopqrstuvwxyzäöüß'"

        private var instance: NewWords? = null

        /** the file was replaced, what was read from it no longer counts */
        @Synchronized
        fun forgetAll() {
            instance = null
        }

        @Synchronized
        fun of(context: Context): NewWords {
            val file = File(context.filesDir, "new_words.txt")
            return instance?.takeIf { it.file == file } ?: NewWords(file).also { instance = it }
        }

        /**
         * The most frequent word one typing mistake away from [word] (a letter missing, added, wrong, or two swapped),
         * if it is frequent. [frequency] is below zero for a word that does not exist.
         */
        fun similarFrequentWord(word: String, frequency: (String) -> Int): String? {
            val lower = word.lowercase()
            var best: String? = null
            var bestFrequency = FREQUENT - 1
            fun check(other: String) {
                if (other == lower || other.isEmpty()) return
                // German nouns are in the dictionary with a capital only
                for (form in arrayOf(other, other.replaceFirstChar { it.uppercaseChar() })) {
                    val found = frequency(form)
                    if (found > bestFrequency) {
                        best = form
                        bestFrequency = found
                    }
                }
            }
            for (i in 0..lower.length) {
                val start = lower.substring(0, i)
                val rest = lower.substring(i)
                for (letter in LETTERS) {
                    check(start + letter + rest)
                    if (rest.isNotEmpty()) check(start + letter + rest.substring(1))
                }
                if (rest.isNotEmpty()) check(start + rest.substring(1))
                if (rest.length > 1) check(start + rest[1] + rest[0] + rest.substring(2))
            }
            return best
        }
    }
}

/** what [find] said about words, kept while a page is open: looking takes long */
class TypoMarks(private val find: (Collection<String>) -> Map<String, String>) {
    /** the frequent word per likely typo, empty for the other words */
    private val looked = ConcurrentHashMap<String, String>()

    /** asks [find] only about words it has not seen yet */
    fun of(words: Collection<String>): Map<String, String> {
        val new = words.filterNot(looked::containsKey)
        if (new.isNotEmpty()) {
            val found = find(new)
            new.forEach { looked[it] = found[it] ?: "" }
        }
        return words.mapNotNull { word -> looked[word]?.ifEmpty { null }?.let { word to it } }.toMap()
    }
}

/** for each of [words] that looks like a typing mistake in all [locales]: the frequent word it is close to */
fun likelyTypos(context: Context, locales: List<Locale>, words: Collection<String>): Map<String, String> {
    val dictionaries = locales.map { DictionaryFactory.createMainDictionaryCollection(context, it, false) }
    try {
        return words.mapNotNull { word ->
            if (dictionaries.any { it.isValidWord(word) || it.isValidWord(word.lowercase()) }) return@mapNotNull null
            dictionaries.firstNotNullOfOrNull { dictionary ->
                NewWords.similarFrequentWord(word) { dictionary.getFrequency(it) }
            }?.let { word to it }
        }.toMap()
    } finally {
        dictionaries.forEach { it.close() }
    }
}

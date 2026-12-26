// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.utils.TextAtCursor
import kotlinx.serialization.json.Json

/**
 * Texts with a shortcut. Typing the shortcut suggests the whole text, a tap inserts it. The personal dictionary can't hold
 * them: it ends at 48 characters, and its shortcuts have no digits.
 */
object Snippets {
    /** the texts by their shortcuts */
    @JvmStatic
    fun read(prefs: SharedPreferences): Map<String, String> =
        runCatching { Json.decodeFromString<Map<String, String>>(prefs.getString(Settings.PREF_SNIPPETS, null)!!) }
            .getOrDefault(emptyMap())

    fun write(prefs: SharedPreferences, snippets: Map<String, String>) =
        prefs.edit { putString(Settings.PREF_SNIPPETS, Json.encodeToString(snippets.toSortedMap(String.CASE_INSENSITIVE_ORDER).toMap())) }

    /**
     * The text for the shortcut right before the cursor, null if there is none. [composing] is the word being typed: with fast
     * keys the text field is still behind it.
     */
    @JvmStatic
    fun find(snippets: Map<String, String>, textAtCursor: TextAtCursor?, composing: String): SuggestedWordInfo? {
        if (snippets.isEmpty()) return null
        val text = textAtCursor?.text ?: ""
        val cursor = textAtCursor?.cursorPosition ?: 0
        if (cursor > text.length || cursor < text.length && text[cursor].isLetterOrDigit()) return null
        val before = text.substring(0, cursor).takeLastWhile { !it.isWhitespace() }
        val typed = if (composing.startsWith(before)) composing.ifEmpty { before } else before
        if (typed.isEmpty()) return null
        val snippet = snippets[typed] ?: snippets.entries.firstOrNull { it.key.equals(typed, true) }?.value ?: return null
        return SuggestedWordInfo(snippet, "", SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_SHORTCUT,
            Dictionary.DICTIONARY_SNIPPETS, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE, null)
            .apply { wordToReplace = typed }
    }

    /** [words] with [snippet] as the first suggestion after what was typed. A shortcut is never corrected. */
    @JvmStatic
    fun addTo(words: SuggestedWords, snippet: SuggestedWordInfo): SuggestedWords {
        val list = words.filterTo(ArrayList()) { it.word != snippet.word }
        list.add(if (words.isPrediction || list.isEmpty()) 0 else 1, snippet)
        return SuggestedWords(list, words.rawSuggestions, words.typedWordInfo, words.typedWordValid, false,
            words.isObsoleteSuggestions, words.inputStyle, words.sequenceNumber)
    }

    @JvmStatic
    fun isSnippet(info: SuggestedWordInfo?) = info?.sourceDict === Dictionary.DICTIONARY_SNIPPETS

    /** the position of the snippet in [words], -1 if there is none */
    @JvmStatic
    fun indexIn(words: SuggestedWords) = words.indexOfFirst { isSnippet(it) }
}

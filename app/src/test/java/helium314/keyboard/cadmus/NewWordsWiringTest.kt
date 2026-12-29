// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.UserDictionary
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.ExpandableBinaryDictionary
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * How the dictionaries of the keyboard use [NewWords]. The dictionaries are stand-ins, as the native code is missing
 * in unit tests. All unknown words here are invented.
 */
@RunWith(RobolectricTestRunner::class)
class NewWordsWiringTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private class Words(context: Context, type: String, locale: Locale, private val words: Map<String, Int> = emptyMap()) :
        ExpandableBinaryDictionary(context, "stand_in_${type}_$locale", locale, type, null) {
        override fun loadInitialContentsLocked() {}
        override fun isInDictionary(word: String) = word in words
        // as the real history, which does not make a word a known one
        override fun isValidWord(word: String) = mDictType != Dictionary.TYPE_USER_HISTORY && isInDictionary(word)
        override fun getFrequency(word: String) = words[word] ?: -1
        override fun removeUnigramEntryDynamically(word: String) {}
    }

    private class Language(val group: Any, val history: ExpandableBinaryDictionary)

    private val groupClass = Class.forName("helium314.keyboard.latin.DictionaryGroup")

    private fun language(locale: Locale, main: Map<String, Int>, history: Map<String, Int> = emptyMap()): Language {
        val historyDictionary = Words(context, Dictionary.TYPE_USER_HISTORY, locale, history)
        val subDictionaries = mapOf(
            Dictionary.TYPE_USER_HISTORY to historyDictionary,
            Dictionary.TYPE_USER to Words(context, Dictionary.TYPE_USER, locale),
        )
        val constructor = groupClass.declaredConstructors.first { it.parameterCount == 4 }
        constructor.isAccessible = true
        val group = constructor.newInstance(locale, Words(context, Dictionary.TYPE_MAIN, locale, main),
            subDictionaries, context)
        return Language(group, historyDictionary)
    }

    private fun facilitator(vararg languages: Language) = DictionaryFacilitatorImpl().also { facilitator ->
        ReflectionHelpers.setField(facilitator, "dictionaryGroups", languages.map { it.group })
    }

    private val german = mapOf("Haus" to 150)
    private val english = mapOf("house" to 150)

    private fun DictionaryFacilitatorImpl.timesToLearn(language: Language, word: String): Int =
        ReflectionHelpers.callInstanceMethod(this, "timesToLearn",
            ClassParameter.from(ExpandableBinaryDictionary::class.java, language.history),
            ClassParameter.from(String::class.java, word))

    private fun DictionaryFacilitatorImpl.groupFor(word: String, isBeginningOfSentence: Boolean): Any? =
        ReflectionHelpers.callInstanceMethod(this, "findDictGroupForAddingWord",
            ClassParameter.from(String::class.java, word),
            ClassParameter.from(Boolean::class.javaPrimitiveType!!, false),
            ClassParameter.from(Boolean::class.javaPrimitiveType!!, isBeginningOfSentence))

    private fun count(word: String) = NewWords.of(context).count(word)

    /** the facilitator counts in the background */
    private fun waitForCount(word: String, expected: Int) {
        val end = System.currentTimeMillis() + 5000
        while (count(word) != expected && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals(expected, count(word))
    }

    @BeforeTest fun reset() {
        NewWords.of(context).clear()
    }

    @Test fun aKnownWordNeedsNoProofAndIsNotCounted() {
        val de = language(Locale.GERMANY, german)
        val facilitator = facilitator(de, language(Locale.UK, english))
        assertEquals(1, facilitator.timesToLearn(de, "Haus"))
        assertEquals(1, facilitator.timesToLearn(de, "house")) // known to the other language
        assertEquals(0, count("house"))
    }

    @Test fun anUnknownWordIsLearnedLaterTheCloserItIsToAFrequentOne() {
        val de = language(Locale.GERMANY, german)
        val facilitator = facilitator(de)
        assertEquals(listOf(0, 2), List(2) { facilitator.timesToLearn(de, "blorf") })
        assertEquals(listOf(0, 0, 0, 4), List(4) { facilitator.timesToLearn(de, "Hauz") })
    }

    @Test fun aNewWordGoesToTheLanguageBeingWritten() {
        val de = language(Locale.GERMANY, german)
        val en = language(Locale.UK, english)
        ReflectionHelpers.setField(en.group, "confidence", 2)
        val facilitator = facilitator(de, en)
        assertSame(en.group, facilitator.groupFor("blorf", false))
        assertSame(en.group, facilitator.groupFor("Blorf", true))
        assertNull(facilitator.groupFor("Haus", true)) // a known word with a capital stays undecided
        ReflectionHelpers.setField(de.group, "confidence", 2)
        assertSame(de.group, facilitator.groupFor("Haus", false)) // only German has it
    }

    @Test fun onlyTheLanguageBeingWrittenKeepsItsWordsFromBeingReplaced() {
        val de = language(Locale.GERMANY, german)
        val en = language(Locale.UK, english)
        // the order of the languages is left to chance, so both are tried
        for (facilitator in listOf(facilitator(de, en), facilitator(en, de))) {
            ReflectionHelpers.setField(de.group, "confidence", 2)
            ReflectionHelpers.setField(en.group, "confidence", 1)
            assertTrue(facilitator.isValidSuggestionWord("Haus"))
            assertFalse(facilitator.isValidSuggestionWord("house"))
            ReflectionHelpers.setField(en.group, "confidence", 2)
            assertTrue(facilitator.isValidSuggestionWord("Haus")) // a tie: either language may be meant
            assertTrue(facilitator.isValidSuggestionWord("House")) // also at the start of a sentence
        }
    }

    @Test fun takingBackAndDeletingCountAgainstAWord() {
        val de = language(Locale.GERMANY, german)
        val facilitator = facilitator(de)
        facilitator.timesToLearn(de, "blorf")
        facilitator.unlearnFromUserHistory("blorf", NgramContext.BEGINNING_OF_SENTENCE, 0,
            DictionaryFacilitator.UnlearnEvent.BACKSPACE)
        waitForCount("blorf", 0)
        facilitator.removeWord("blorf")
        waitForCount("blorf", -NewWords.USES)
    }

    class PersonalWords : ContentProvider() {
        val added = mutableListOf<String>()
        override fun insert(uri: Uri, values: ContentValues?): Uri {
            added.add(values!!.getAsString(UserDictionary.Words.WORD))
            return uri
        }
        override fun onCreate() = true
        override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?,
                           sortOrder: String?) = null
        override fun getType(uri: Uri) = null
        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0
    }

    @Test fun aWordOfTheHistoryReachesThePersonalDictionaryOnlyAfterEnoughUses() {
        val personal = Robolectric.setupContentProvider(PersonalWords::class.java, UserDictionary.AUTHORITY)
        // the history may still hold a typo from before the counting started
        val de = language(Locale.GERMANY, german, mapOf("blorf" to 130))
        val facilitator = facilitator(de)
        @Suppress("UNCHECKED_CAST")
        fun add() = ReflectionHelpers.callInstanceMethod<Any?>(facilitator, "addToPersonalDictionaryIfInvalidButInHistory",
            ClassParameter.from(String::class.java, "blorf"),
            ClassParameter.from(groupClass as Class<Any>, de.group))
        add()
        assertEquals(emptyList<String>(), personal.added)
        NewWords.of(context).set("blorf", NewWords.USES)
        add()
        assertEquals(listOf("blorf"), personal.added)
    }
}

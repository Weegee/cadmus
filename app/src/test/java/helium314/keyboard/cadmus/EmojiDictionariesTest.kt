// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.DictionaryFactory
import helium314.keyboard.latin.dictionary.DictionaryInfoUtils
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class EmojiDictionariesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun germanAndEnglishAreAlwaysSearched() {
        assertEquals(listOf("de", "en"), EmojiDictionaries.languages(Locale.GERMANY).map { it.language })
        assertEquals(listOf("en", "de"), EmojiDictionaries.languages(Locale.US).map { it.language })
        assertEquals(listOf("fr", "de", "en"), EmojiDictionaries.languages(Locale.FRANCE).map { it.language })
    }

    @Test fun bothDictionariesComeWithTheApp() {
        for (locale in listOf(Locale.GERMANY, Locale.US)) {
            val file = EmojiDictionaries.fileFor(locale, context)
            assertTrue(file != null && file.length() > 100_000, "$locale: $file")
            assertEquals(file, EmojiDictionaries.fileFor(locale, context), "extracted once")
        }
        assertNull(EmojiDictionaries.fileFor(Locale.FRANCE, context))
    }

    @Test fun anAddedDictionaryComesFirst() {
        val added = File(DictionaryInfoUtils.getCacheDirectoryForLocale(Locale.GERMANY, context), "emoji_user.dict")
        added.writeText("x")
        try {
            assertEquals(added, EmojiDictionaries.fileFor(Locale.GERMANY, context))
        } finally {
            added.delete()
        }
    }

    @Test fun suggestionsWhileTypingStayWithoutEmojiUnlessWanted() {
        fun types(emoji: Boolean) = DictionaryFactory.getAvailableDictsForLocale(Locale.GERMANY, context, emoji)
            .let { (files, names) -> files.map { it.name } + names }.map { it.substringBefore("_").substringBefore(".") }
        File(DictionaryInfoUtils.getCacheDirectoryForLocale(Locale.GERMANY, context)!!).listFiles()?.forEach { it.delete() }
        assertTrue(Dictionary.TYPE_EMOJI !in types(false))
        assertTrue(Dictionary.TYPE_EMOJI in types(true))
        EmojiDictionaries.fileFor(Locale.GERMANY, context)
        assertTrue(Dictionary.TYPE_EMOJI !in types(false), "also after the search has extracted it")
    }
}

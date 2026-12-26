// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import helium314.keyboard.latin.SingleDictionaryFacilitator
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.DictionaryCollection
import helium314.keyboard.latin.dictionary.DictionaryFactory
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import java.io.File
import java.util.Locale

/** Emoji are found by their German and English names at once, and by those of the current language */
object EmojiDictionaries {
    fun languages(current: Locale): List<Locale> =
        listOf(current, Locale.GERMAN, Locale.ENGLISH).distinctBy { it.language }

    /** a facilitator over all languages; [current] is only its name, see [SingleDictionaryFacilitator.isForLocale] */
    @JvmStatic
    fun open(current: Locale, context: Context): SingleDictionaryFacilitator? {
        val dictionaries = languages(current).mapNotNull { locale ->
            fileFor(locale, context)?.let { DictionaryFactory.getDictionary(it, locale) }
        }
        if (dictionaries.isEmpty()) return null
        return SingleDictionaryFacilitator(
            DictionaryCollection(Dictionary.TYPE_EMOJI, current, dictionaries, FloatArray(dictionaries.size) { 1f }), CAPACITY
        )
    }

    /** a dictionary the user added comes before the one in the app */
    fun fileFor(locale: Locale, context: Context): File? {
        DictionaryInfoUtils.getCachedDictForLocaleAndType(locale, Dictionary.TYPE_EMOJI, context)?.let { return it }
        DictionaryInfoUtils.getCachedDictsForLocale(locale, context).firstOrNull { it.name == "${Dictionary.TYPE_EMOJI}.dict" }
            ?.let { return it }
        val name = "${Dictionary.TYPE_EMOJI}_${locale.language}.dict"
        if (DictionaryInfoUtils.getAssetsDictionaryList(context)?.contains(name) != true) return null
        return DictionaryInfoUtils.extractAssetsDictionary(name, locale, context)
    }

    private const val CAPACITY = 54
}

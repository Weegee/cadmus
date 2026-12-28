// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.suggestions.Suggest
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.settings.Settings
import java.util.Locale
import java.util.concurrent.TimeUnit

/** What [ReplayTest] needs from the version under test. */
internal class ReplayEngine(private val context: Context) {
    private val facilitator = DictionaryFacilitatorImpl()
    private val suggest = Suggest(facilitator)

    fun load(locale: Locale) {
        facilitator.resetDictionaries(context, locale, false, false, false, "", null)
        facilitator.waitForLoadingMainDictionaries(60, TimeUnit.SECONDS)
        check(facilitator.hasAtLeastOneInitializedMainDictionary()) { "no dictionary for $locale" }
    }

    /** every word the keyboard had on hand at the last [correction], the typed one among them */
    var offered = emptyList<String>()
        private set

    /** the word the space bar would put in place of the typed one, or null */
    fun correction(composer: WordComposer, before: NgramContext, keyboard: Keyboard): String? {
        val values = Settings.getValues()
        suggest.setAutoCorrectionThreshold(values.mAutoCorrectionThreshold)
        val words = suggest.getSuggestedWords(composer, null, before, keyboard, values.mSettingsValuesForSuggestion,
            values.mAutoCorrectEnabled, InputStyle.TYPING, 0)
        offered = List(words.size) { words.getWord(it) }
        return if (words.willAutoCorrect) words.getWord(SuggestedWords.INDEX_OF_AUTO_CORRECTION) else null
    }
}

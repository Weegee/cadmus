package helium314.keyboard

import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import java.util.Locale
import kotlin.test.assertTrue
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import helium314.keyboard.latin.spellcheck.AndroidSpellCheckerService
import helium314.keyboard.latin.spellcheck.AndroidSpellCheckerSession
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertNotEquals

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodManager2::class,
    ShadowDictionaryFacilitatorImpl::class,
])
class SpellCheckerTest {
    private val checkService = Robolectric.setupService(AndroidSpellCheckerService::class.java)
    private val checker = AndroidSpellCheckerSession(checkService)

    @Test fun `number is not a typo`() {
        val result = checker.onGetSuggestions(TextInfo("123"), 2)
        assertNotEquals(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, result.suggestionsAttributes)
    }

    @Test fun `$ is not a typo`() {
        val result = checker.onGetSuggestions(TextInfo("$"), 2)
        assertNotEquals(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, result.suggestionsAttributes)
    }

    @Test fun `single letter is not a typo`() {
        val result = checker.onGetSuggestions(TextInfo("q"), 2)
        assertNotEquals(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, result.suggestionsAttributes)
    }

    @Test fun `link is not a typo`() {
        val result = checker.onGetSuggestions(TextInfo("https://example.com"), 2)
        assertNotEquals(SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO, result.suggestionsAttributes)
    }

    @Test fun `spell checker uses all enabled keyboard languages`() {
        val english = SubtypeSettings.getResourceSubtypesForLocale(Locale.US).first().toSettingsSubtype()
        val german = SubtypeSettings.getResourceSubtypesForLocale(Locale.GERMAN).first().toSettingsSubtype()
        checkService.prefs().edit()
            .putString(Settings.PREF_ENABLED_SUBTYPES, SubtypeSettings.createPrefSubtypes(listOf(english, german)))
            .putString(Settings.PREF_SELECTED_SUBTYPE, english.toPref())
            .apply()
        SubtypeSettings.reloadEnabledSubtypes(checkService)
        val facilitator = DictionaryFacilitatorImpl()
        facilitator.resetDictionaries(checkService, Locale.US, false, false, false, "spellcheck_", null)
        val locales = facilitator.localesAndConfidences()
        assertTrue(locales != null && locales.contains("en") && locales.contains("de"))
    }
}

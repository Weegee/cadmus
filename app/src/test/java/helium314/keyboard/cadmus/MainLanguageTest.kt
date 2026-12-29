// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.latin.App
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.common.Constants.Subtype.ExtraValue
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** With two languages the main one stays first. Both directions, because an unordered set gets one of them right. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class])
class MainLanguageTest {
    private val context = ApplicationProvider.getApplicationContext<App>()

    @Test fun `German stays the main language with English as second`() = check(Locale.GERMAN, Locale.US)

    @Test fun `English stays the main language with German as second`() = check(Locale.US, Locale.GERMAN)

    private fun check(main: Locale, second: Locale) {
        val subtype = SubtypeSettings.getResourceSubtypesForLocale(main).first().toSettingsSubtype()
            .with(ExtraValue.SECONDARY_LOCALES, second.toLanguageTag())
        context.prefs().edit {
            putString(Settings.PREF_ADDITIONAL_SUBTYPES, SubtypeSettings.createPrefSubtypes(listOf(subtype)))
            putString(Settings.PREF_ENABLED_SUBTYPES, SubtypeSettings.createPrefSubtypes(listOf(subtype)))
            putString(Settings.PREF_SELECTED_SUBTYPE, subtype.toPref())
        }
        SubtypeSettings.reloadEnabledSubtypes(context)
        val facilitator = DictionaryFacilitatorImpl()
        facilitator.resetDictionaries(context, main, false, false, false, "", null)
        assertEquals(main, facilitator.mainLocale)
        // the order of the groups, main language first
        val order = facilitator.localesAndConfidences()?.split(", ")?.map { it.substringBefore(' ') }
        assertEquals(listOf(main.toString(), second.toString()), order)
        // the same two languages the other way round need new groups, or the old main language stays
        assertTrue(facilitator.usesSameSettings(listOf(main, second), false, false))
        assertFalse(facilitator.usesSameSettings(listOf(second, main), false, false))
        facilitator.closeDictionaries()
    }
}

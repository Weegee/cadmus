// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class NewDefaultsTest {
    private val prefs: SharedPreferences = RuntimeEnvironment.getApplication().prefs()

    /** heights in portrait and landscape after an update from the version with [code] */
    private fun afterUpdate(portrait: Float?, landscape: Float?, code: Int = 109): List<Float> {
        prefs.edit(commit = true) {
            clear()
            putInt(Settings.PREF_VERSION_CODE, code)
            portrait?.let { putFloat(PORTRAIT, it) }
            landscape?.let { putFloat(LANDSCAPE, it) }
        }
        NewDefaults.apply(prefs, code)
        return listOf(Settings.readHeightScale(prefs, false, false), Settings.readHeightScale(prefs, true, false))
    }

    @Test fun neverTouchedFollowsTheNewDefault() = assertEquals(listOf(0.9f, 0.85f), afterUpdate(null, null))

    @Test fun storedOldDefaultBecomesTheNewOne() {
        assertEquals(listOf(0.9f, 0.85f), afterUpdate(0.9f, 0.67f))
        assertFalse(prefs.contains(LANDSCAPE), "so that it follows the next change as well")
    }

    @Test fun ownValuesStay() {
        assertEquals(listOf(1.1f, 0.7f), afterUpdate(1.1f, 0.7f))
        assertEquals(listOf(0.67f, 0.85f), afterUpdate(0.67f, null), "the old landscape value, chosen for portrait")
    }

    @Test fun theOldValuePickedAfterTheUpdateStays() =
        assertEquals(listOf(0.9f, 0.67f), afterUpdate(null, 0.67f, 110))

    @Test fun aValueFromAHeliBoardBackupStays() =
        assertEquals(listOf(0.9f, 0.67f), afterUpdate(null, 0.67f, 4301))

    /** the way an update takes, and a restored backup of an older version */
    @Test fun theUpdateRunsIt() {
        prefs.edit(commit = true) { clear(); putInt(Settings.PREF_VERSION_CODE, 108); putFloat(LANDSCAPE, 0.67f) }
        checkVersionUpgrade(RuntimeEnvironment.getApplication())
        assertEquals(BuildConfig.VERSION_CODE, prefs.getInt(Settings.PREF_VERSION_CODE, 0))
        assertEquals(0.85f, Settings.readHeightScale(prefs, true, false))
    }

    /** the second languages of the English line under [key] after an update from 109 */
    private fun secondOfEnglish(stored: Map<String, String>, wordsOfDe: Boolean = false, code: Int = 109): List<String?> {
        prefs.edit(commit = true) { clear(); stored.forEach { (key, value) -> putString(key, value) } }
        NewDefaults.oneGerman(prefs, code, wordsOfDe)
        return listOf(Settings.PREF_ADDITIONAL_SUBTYPES, Settings.PREF_ENABLED_SUBTYPES, Settings.PREF_SELECTED_SUBTYPE)
            .map { key ->
                val english = prefs.getString(key, null)?.split(Separators.SETS)?.firstOrNull { it.startsWith("en-GB") }
                english?.substringAfter("SecondaryLocales=")?.substringBefore(",")
            }
    }

    private val oldEnglish = "en-GB${Separators.SET}KeyboardLayoutSet=MAIN:qwertz,SecondaryLocales=de:de-DE," +
        "SupportTouchPositionCorrection,TrySuppressingImeSwitcher"
    private val oldLines = mapOf(
        Settings.PREF_ADDITIONAL_SUBTYPES to "de-DE${Separators.SET}SecondaryLocales=en-GB${Separators.SETS}$oldEnglish",
        Settings.PREF_ENABLED_SUBTYPES to oldEnglish,
        Settings.PREF_SELECTED_SUBTYPE to oldEnglish,
    )

    @Test fun theStoredOldEnglishGetsOneGerman() =
        assertEquals(listOf<String?>("de-DE", "de-DE", "de-DE"), secondOfEnglish(oldLines))

    @Test fun aNewInstallationHasOneGerman() {
        assertEquals(listOf<String?>(null, null, null), secondOfEnglish(emptyMap()))
        assertFalse("de:de-DE" in Defaults.PREF_ADDITIONAL_SUBTYPES + Defaults.PREF_ENABLED_SUBTYPES)
    }

    @Test fun anOwnChoiceOfLanguagesStays() {
        val own = oldEnglish.replace("de:de-DE", "de:fr")
        assertEquals(listOf<String?>(null, "de:fr", null), secondOfEnglish(mapOf(Settings.PREF_ENABLED_SUBTYPES to own)))
        val changed = oldEnglish.replace("qwertz", "qwerty")
        assertEquals("de:de-DE", secondOfEnglish(mapOf(Settings.PREF_ENABLED_SUBTYPES to changed))[1])
    }

    @Test fun wordsLearnedUnderDeKeepTheOldLine() {
        assertEquals(listOf<String?>("de:de-DE", "de:de-DE", "de:de-DE"), secondOfEnglish(oldLines, wordsOfDe = true))
        assertEquals(listOf<String?>("de:de-DE", "de:de-DE", null), secondOfEnglish(emptyMap(), wordsOfDe = true),
            "a keyboard that only followed the default")
        val own = oldEnglish.replace("de:de-DE", "fr")
        assertEquals(listOf<String?>("fr", null, null),
            secondOfEnglish(mapOf(Settings.PREF_ADDITIONAL_SUBTYPES to own), wordsOfDe = true))
    }

    @Test fun laterVersionsAreLeftAlone() {
        assertEquals("de:de-DE", secondOfEnglish(oldLines, code = 110)[1])
        assertEquals(listOf<String?>(null, null, null), secondOfEnglish(emptyMap(), wordsOfDe = true, code = 110))
    }

    @Test fun findsWordsOfDe() {
        val folder = Files.createTempDirectory("words").toFile()
        try {
            assertFalse(NewDefaults.hasWordsOfDe(listOf(folder)))
            File(folder, "UserHistoryDictionary.de-DE.dict").mkdirs()
            File(folder, "blacklists").mkdirs()
            File(folder, "blacklists/de.txt").writeText("")
            assertFalse(NewDefaults.hasWordsOfDe(listOf(folder)))
            File(folder, "blacklists/de.txt").writeText("Haus\n")
            assertTrue(NewDefaults.hasWordsOfDe(listOf(folder)))
            File(folder, "blacklists/de.txt").delete()
            File(folder, "UserHistoryDictionary.de.dict").mkdirs()
            assertTrue(NewDefaults.hasWordsOfDe(listOf(folder)))
        } finally {
            folder.deleteRecursively()
        }
    }

    private companion object {
        const val PORTRAIT = "keyboard_height_scale_false_false"
        const val LANDSCAPE = "keyboard_height_scale_true_false"
    }
}

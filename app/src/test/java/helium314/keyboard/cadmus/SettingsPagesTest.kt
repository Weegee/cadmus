// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.LayoutType
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.initPreview
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class SettingsPagesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val hadLibrary = JniUtils.sHaveGestureLib

    @BeforeTest fun setUp() {
        JniUtils.sHaveGestureLib = true
        initPreview(context)
        AudioAndHapticFeedbackManager.init(context)
    }

    @AfterTest fun tearDown() {
        JniUtils.sHaveGestureLib = hadLibrary
    }

    private fun keys(prefs: SharedPreferences) = SettingsPage.entries.flatMap { page -> page.sections(prefs).flatMap { it.keys } }

    /** many settings only show when another one is on or off */
    private fun inAllStates(check: (List<String>) -> Unit) {
        val prefs = context.getSharedPreferences("pages", Context.MODE_PRIVATE) // other tests use the real ones
        val switches = Defaults::class.java.declaredFields.filter { it.type == Boolean::class.java && it.name.startsWith("PREF_") }
            .mapNotNull { field -> runCatching { Settings::class.java.getField(field.name).get(null) as String }.getOrNull() }
        ToolbarMode.entries.forEach { mode ->
            listOf(true, false).forEach { on ->
                prefs.edit(commit = true) {
                    clear()
                    switches.forEach { putBoolean(it, on) }
                    putString(Settings.PREF_TOOLBAR_MODE, mode.name)
                    if (on) putFloat(Settings.PREF_EMOJI_FONT_SCALE, 1.5f)
                    if (on) putInt(Settings.PREF_EMOJI_MAX_SDK, 30)
                }
                check(keys(prefs))
            }
        }
    }

    @Test fun `no setting is on two pages`() = inAllStates { keys ->
        assertEquals(emptyList(), keys.groupBy { it }.filterValues { it.size > 1 }.keys.toList())
    }

    @Test fun `every setting on a page exists`() = inAllStates { keys ->
        assertEquals(emptyList(), keys.filter { SettingsActivity.settingsContainer[it] == null })
    }

    @Test fun `every setting has a place`() {
        val found = mutableSetOf<String>()
        inAllStates { found.addAll(it) }
        val elsewhere = setOf(
            // about
            SettingsWithoutKey.APP, SettingsWithoutKey.VERSION, SettingsWithoutKey.LICENSE, SettingsWithoutKey.HIDDEN_FEATURES,
            SettingsWithoutKey.GITHUB, SettingsWithoutKey.GITHUB_WIKI, SettingsWithoutKey.SAVE_LOG, SettingsWithoutKey.DEBUG_SETTINGS, TOUR,
            DEBUG_LOG, SAVE_DEBUG_LOG, SHARE_DEBUG_LOG, DELETE_DEBUG_LOG,
            // pages of their own
            SettingsWithoutKey.BACKUP_RESTORE, SettingsWithoutKey.EDIT_PERSONAL_DICTIONARY, EDIT_SNIPPETS,
            // depends on what the user picked for the space bar
            Settings.PREF_LANGUAGE_SWIPE_DISTANCE, Settings.PREF_TOUCHPAD_SENSITIVITY, Settings.PREF_TOUCHPAD_EDGE_SCROLL,
        ) + LayoutType.entries.map { Settings.PREF_LAYOUT_PREFIX + it.name }
        assertEquals(emptyList(), SettingsActivity.settingsContainer.filter("").map { it.key }.filter { it !in found && it !in elsewhere })
    }
}

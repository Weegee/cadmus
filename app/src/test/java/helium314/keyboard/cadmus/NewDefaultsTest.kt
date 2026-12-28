// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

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

    private companion object {
        const val PORTRAIT = "keyboard_height_scale_false_false"
        const val LANDSCAPE = "keyboard_height_scale_true_false"
    }
}

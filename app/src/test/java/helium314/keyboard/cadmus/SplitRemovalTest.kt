// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.checkAndConvertCode
import helium314.keyboard.latin.App
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// the floating and the split keyboard are gone: what older settings and layouts still hold must do no harm
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class SplitRemovalTest {
    private val context = ApplicationProvider.getApplicationContext<App>()

    @Test fun oldSettingsAreTakenOver() {
        val prefs = context.prefs()
        prefs.edit {
            putInt(Settings.PREF_VERSION_CODE, 108)
            putString(Settings.PREF_TOOLBAR_KEYS, listOf("SPLIT", "FLOATING", "UNDO")
                .joinToString(Separators.ENTRY) { it + Separators.KV + "true" })
            putFloat("${Settings.PREF_SIDE_PADDING_SCALE_PREFIX}_true_false_false", 2f)
        }
        checkVersionUpgrade(context)
        assertEquals("UNDO", getEnabledToolbarKeys(prefs).joinToString { it.name })
        assertEquals(2f, prefs.getFloat("${Settings.PREF_SIDE_PADDING_SCALE_PREFIX}_true_false", 0f))
        assertEquals(2f, Settings.readSidePaddingScale(prefs, true, false))
        assertFalse(prefs.contains("${Settings.PREF_SIDE_PADDING_SCALE_PREFIX}_true_false_false"))
    }

    @Test fun oldKeyCodesDoNothing() {
        for (code in listOf(-109, -113))
            assertEquals(KeyCode.NOT_SPECIFIED, code.checkAndConvertCode())
    }
}

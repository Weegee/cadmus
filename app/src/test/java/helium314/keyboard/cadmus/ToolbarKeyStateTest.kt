// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.os.Looper
import android.widget.FrameLayout
import android.widget.ImageButton
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.latin.App
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.setToolbarButtonsActivatedStateOnPrefChange
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class])
class ToolbarKeyStateTest {
    @Test fun switchedOnKeysStandOut() {
        assertTrue(ToolbarKeyState.isOn(ToolbarKey.INCOGNITO, true))
        assertTrue(ToolbarKeyState.isOn(ToolbarKey.AUTOCORRECT, true))
        assertFalse(ToolbarKeyState.isOn(ToolbarKey.INCOGNITO, false))
        // keys that act once are "activated" for their normal colour, but are never on
        assertFalse(ToolbarKeyState.isOn(ToolbarKey.UNDO, true))
    }

    @Test fun switchingIncognitoColoursTheKeyOnTheMainThread() {
        val context = ApplicationProvider.getApplicationContext<App>()
        val button = ImageButton(context).apply { tag = ToolbarKey.INCOGNITO }
        val toolbar = FrameLayout(context).apply { addView(button) }
        context.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }

        setToolbarButtonsActivatedStateOnPrefChange(toolbar, Settings.PREF_ALWAYS_INCOGNITO_MODE)
        Thread.sleep(100)
        assertNull(button.foreground, "changed from a background thread")
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        assertNotNull(button.foreground)
    }
}

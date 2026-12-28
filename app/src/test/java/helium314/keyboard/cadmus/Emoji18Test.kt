// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.os.Build
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.emoji.SupportedEmojis
import helium314.keyboard.latin.App
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// HeliBoard #2799
@RunWith(RobolectricTestRunner::class)
class Emoji18Test {
    private val dir = File("src/main/assets/emoji")
    private val new = File(dir, "minApi.txt").readLines().first { it.startsWith("38 ") }.split(" ").drop(1)

    @Test fun `every Emoji 18 entry is in a category`() {
        val listed = dir.listFiles()!!.filter { it.name.first().isUpperCase() }.flatMap { file -> file.readLines().flatMap { it.split(" ") } }
        assertEquals(19, new.size)
        assertEquals(emptyList(), new - listed.toSet())
    }

    @Test fun `they are hidden until the phone can draw them`() {
        val context = ApplicationProvider.getApplicationContext<App>()
        for ((maxSdk, hidden) in listOf(37 to true, 38 to false)) {
            // the first load notes the system, so the value set after it counts
            SupportedEmojis.load(context)
            context.prefs().edit { putInt(Settings.PREF_EMOJI_MAX_SDK, maxSdk) }
            SupportedEmojis.load(context)
            if (hidden) assertTrue(new.all { SupportedEmojis.isUnsupported(it) })
            else assertFalse(new.any { SupportedEmojis.isUnsupported(it) })
        }
    }

    @Test fun `a system update shows the emojis it brings on an existing installation`() {
        val context = ApplicationProvider.getApplicationContext<App>()
        // as an installation from before looks: determined once, on an older system
        context.prefs().edit { clear().putInt(Settings.PREF_EMOJI_MAX_SDK, 36) }
        val sdk = Build.VERSION.SDK_INT
        val fingerprint = Build.FINGERPRINT
        try {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 38)
            ReflectionHelpers.setStaticField(Build::class.java, "FINGERPRINT", "updated system")
            SupportedEmojis.load(context)
            assertEquals(38, context.prefs().getInt(Settings.PREF_EMOJI_MAX_SDK, 0))
            assertFalse(new.any { SupportedEmojis.isUnsupported(it) })
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", sdk)
            ReflectionHelpers.setStaticField(Build::class.java, "FINGERPRINT", fingerprint)
        }
    }
}

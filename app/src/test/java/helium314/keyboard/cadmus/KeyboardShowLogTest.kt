// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.os.Binder
import android.os.IBinder
import android.os.Looper
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.latin.App
import helium314.keyboard.latin.LatinIME
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.time.Duration
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowInputMethodService::class], application = App::class)
class KeyboardShowLogTest {
    private fun shows(): Int {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)) // the next frame
        val log = ByteArrayOutputStream().also { CadmusLog.log.writeTo(it) }.toString("UTF-8")
        // the same line again is only counted, in the line that follows it
        var last = false
        return log.lines().sumOf { line ->
            val repeats = if (last && "\"event\":\"log.repeated\"" in line)
                line.substringAfter("\"count\":").takeWhile(Char::isDigit).toInt() else 0
            if (repeats == 0) last = "\"event\":\"keyboard.show\"" in line
            if (repeats == 0 && last) 1 else repeats
        }
    }

    @Test
    fun eachTimeTheHiddenKeyboardComesUpOneLineIsWritten() {
        val service = Robolectric.setupService(LatinIME::class.java)
        // without a token the window can not be shown; attachToken wants a display area, which there is none of here
        val window = service.window!!
        window.javaClass.getDeclaredMethod("setToken", IBinder::class.java).apply { isAccessible = true }.invoke(window, Binder())
        CadmusLog.hidden()
        CadmusLog.log.clear()
        service.showWindow(true)
        assertEquals(1, shows())
        service.showWindow(true) // another text field while it is up
        assertEquals(1, shows())
        service.hideWindow()
        service.showWindow(true)
        assertEquals(2, shows())
    }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.keyboard.internal.keyboard_parser.loadEmojiDefaultVersionsAndPopupSpecs
import helium314.keyboard.latin.App
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.util.Base64
import java.util.Locale
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class], application = App::class)
class CadmusLogTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        CadmusLog.hidden()
        CadmusLog.log.clear()
        CadmusLog.field(false)
    }

    private fun text(): String {
        shadowOf(android.os.Looper.getMainLooper()).idle()
        return ByteArrayOutputStream().also { CadmusLog.log.writeTo(it) }.toString("UTF-8")
    }

    private fun type() {
        CadmusLog.keyStarted(writes = true, isSecret = false)
        CadmusLog.suggestionsShown()
        CadmusLog.keyHandled()
    }

    @Test
    fun whatWasTypedOrNamedNeverReachesTheLog() {
        // put together here, so that no file holds something that looks like a secret
        val secret = "Hunter" + "zwei" + "Geheim"
        app.prefs().edit {
            putString(Settings.PREF_USER_COLORS_PREFIX + secret, secret)
            putString(Settings.PREF_SAVED_APP_SUBTYPE_PREFIX + secret, secret)
            putString("unknown_$secret", secret)
            putString(Settings.PREF_RECENT_EMOJIS, secret)
            putBoolean(Settings.PREF_AUTO_CAP, false)
        }
        BlockedWords.of(Locale.GERMANY, app).add(secret)
        Log.e("Somewhere", "could not take $secret", IllegalStateException(secret))
        type()
        CadmusLog.hidden()
        val log = text()
        assertTrue(log, "\"setting\":\"${Settings.PREF_AUTO_CAP}\"" in log)
        assertTrue(log, "java.lang.IllegalStateException" in log)
        assertTrue(log, "\"setting\":\"${Settings.PREF_USER_COLORS_PREFIX}\"" in log)
        listOf(
            secret, secret.lowercase(), Base64.getEncoder().encodeToString(secret.toByteArray()),
            URLEncoder.encode(secret, "UTF-8"),
        ).forEach { assertFalse(log, it in log) }
    }

    @Test
    fun typingIsWrittenAsFiguresWhenTheKeyboardGoes() {
        repeat(3) { type() }
        CadmusLog.dropped("noise")
        CadmusLog.view("SYMBOLS")
        CadmusLog.view("SYMBOLS_SHIFTED") // the same kind of view
        CadmusLog.view("ALPHABET")
        assertFalse(text(), "speed.chars" in text())
        CadmusLog.hidden()
        val log = text()
        val chars = log.lines().single { "\"event\":\"speed.chars\"" in it }
        assertTrue(chars, "\"count\":3" in chars && "\"p50_ms\":" in chars && "\"p95_ms\":" in chars && "\"max_ms\":" in chars)
        assertTrue(log, "\"event\":\"speed.suggestions\"" in log)
        assertTrue(log, log.lines().any { "\"event\":\"touch.dropped\"" in it && "\"name\":\"noise\"" in it && "\"count\":1" in it })
        assertTrue(log, log.lines().any { "\"view\":\"symbols\"" in it && "\"count\":1" in it })
        assertFalse(log, "(hidden)" in log)
    }

    @Test
    fun inASecretFieldNothingAboutTypingIsCounted() {
        CadmusLog.view("ALPHABET")
        CadmusLog.field(true)
        CadmusLog.keyStarted(writes = true, isSecret = true)
        CadmusLog.suggestionsShown()
        CadmusLog.keyHandled()
        CadmusLog.dropped("noise")
        CadmusLog.view("SYMBOLS")
        CadmusLog.view("ALPHABET")
        CadmusLog.hidden()
        val log = text()
        listOf("speed.chars", "speed.suggestions", "touch.dropped", "view.changes").forEach { assertFalse(log, it in log) }
    }

    @Test
    fun switchedOffNothingIsKeptForLater() {
        CadmusLog.log.enabled = false
        type()
        CadmusLog.log.enabled = true
        CadmusLog.hidden()
        assertFalse(text(), "speed.chars" in text())
    }

    @Test
    fun readingAnEmojiFileOnTheMainThreadIsTimed() {
        // another skin tone than before, so that the file is read again
        app.prefs().edit { putString(Settings.PREF_EMOJI_SKIN_TONE, "\uD83C\uDFFF") }
        loadEmojiDefaultVersionsAndPopupSpecs(app)
        app.prefs().edit { remove(Settings.PREF_EMOJI_SKIN_TONE) }
        loadEmojiDefaultVersionsAndPopupSpecs(app)
        CadmusLog.hidden()
        val log = text()
        assertTrue(log, log.lines().any { "\"event\":\"main.io\"" in it && "\"name\":\"emoji.read\"" in it && "\"count\":2" in it })
    }

    @Test
    fun onlyKnownSettingNamesAreWritten() {
        assertEquals(Settings.PREF_AUTO_CAP, CadmusLog.settingName(Settings.PREF_AUTO_CAP))
        assertEquals(TypingRecorder.PREF_RECORD_TYPING, CadmusLog.settingName(TypingRecorder.PREF_RECORD_TYPING))
        assertEquals(Settings.PREF_LAYOUT_PREFIX, CadmusLog.settingName(Settings.PREF_LAYOUT_PREFIX + "MAIN_mine"))
        assertNull(CadmusLog.settingName(Settings.PREF_EMOJI_COUNTS))
        assertNull(CadmusLog.settingName("something_else"))
    }

    @Test
    fun percentilesOfTheLatestDurations() {
        val durations = CadmusLog.Durations()
        assertNull(durations.take())
        (1..100).forEach { durations.add(it * 1_000_000L) }
        assertEquals(
            listOf("count" to 100, "p50_ms" to 50.0, "p95_ms" to 95.0, "max_ms" to 100.0),
            durations.take()!!.toList(),
        )
        assertNull(durations.take())
    }
}

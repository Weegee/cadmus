// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.text.InputType
import kotlin.test.assertNull
import kotlin.test.assertNotNull
import kotlin.test.assertNotEquals
import org.robolectric.RuntimeEnvironment
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.keyboard.KeyboardLayoutSet
import android.graphics.Rect
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class TouchLearningTest {
    private lateinit var ime: Context
    private lateinit var keyboard: Keyboard
    private var clock = 1000L

    @BeforeTest fun start() {
        val service = Robolectric.setupService(LatinIME::class.java)
        ime = service
        KeyboardSwitcher.getInstance().onCreateInputView(service, false)
        KeyboardSwitcher.getInstance().reloadMainKeyboard()
        keyboard = KeyboardSwitcher.getInstance().keyboard!!
        TypingRecorder.onNewField()
        TypingRecorder.delete(ime)
        TouchLearning.init(ime)
        TouchLearning.reset()
        TouchLearning.flush()
        ime.prefs().edit { remove(Settings.PREF_ALWAYS_INCOGNITO_MODE) }
        settings(learn = true)
    }

    private fun settings(learn: Boolean, inputType: Int = InputType.TYPE_CLASS_TEXT) {
        ime.prefs().edit {
            putBoolean(TouchLearning.PREF, learn)
            putBoolean(TypingRecorder.PREF_RECORD_TYPING, false)
        }
        val field = EditorInfo().apply { this.inputType = inputType }
        Settings.getInstance().loadSettings(ime, Locale.GERMANY, InputAttributes(field, false, ime.packageName))
    }

    private fun key(char: Char): Key = keyboard.sortedKeys.first { it.code == char.code }

    /** taps each letter [off] key widths right of its middle and commits the word with [chosen] in its place */
    private fun write(typed: String, off: Float, chosen: String = typed) {
        (typed + ' ').forEachIndexed { i, char ->
            val key = key(char)
            val x = (key.x + key.width * (0.5f + if (char == ' ') 0f else off)).toInt()
            clock += 100
            TypingRecorder.onTouchDown(0, x, key.y + key.height / 2, clock, listOf(7, 5, 30, 1000))
            TypingRecorder.onTouchUp(0, x, key.y + key.height / 2, clock + 60)
            TypingRecorder.onKey(0, char.code)
            if (i == typed.length) TypingRecorder.onWordCommitted(ime, Settings.getValues(), typed, chosen,
                0, helium314.keyboard.latin.common.InputPointers(48), false, false, "de_DE", null, emptyList())
        }
    }

    private fun stored() = File(ime.filesDir, TouchLearning.FILE).also { TouchLearning.flush() }

    /** the key found [off] key widths right of the middle of [char] */
    private fun found(char: Char, off: Float): Char {
        val key = key(char)
        val detector = KeyDetector().also { it.setKeyboard(keyboard, 0f, 0f) }
        val x = (key.x + key.width * (0.5f + off)).toInt()
        return detector.detectHitKey(x, key.y + key.height / 2)!!.code.toChar()
    }

    @Test fun learnsWithoutRecordingAndKeepsNoWords() {
        assertEquals('f', found('d', 0.55f))
        repeat(40) { write("das", 0.3f) }
        assertEquals('d', found('d', 0.55f))
        assertEquals('f', found('f', 0f))
        val text = stored().readText()
        assertFalse("das" in text)
        assertEquals(0, TypingRecorder.countWords(ime))
    }

    @Test fun switchedOffLearnsNothingAndChangesNothing() {
        repeat(40) { write("das", 0.3f) }
        settings(learn = false)
        assertEquals('f', found('d', 0.55f))
        TouchLearning.reset()
        repeat(10) { write("das", 0.3f) }
        assertFalse(stored().exists())
    }

    @Test fun learnsNothingInPasswordFieldsAndIncognito() {
        settings(learn = true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        write("das", 0.3f)
        ime.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        settings(learn = true)
        write("das", 0.3f)
        TouchLearning.confirmPending()
        assertFalse(stored().exists())
    }

    @Test fun aCorrectionCountsOnlyIfItStays() {
        write("fas", 0f, chosen = "das")
        TypingRecorder.onReverted(ime, Settings.getValues(), "fas", "das")
        TypingRecorder.onNewField()
        assertFalse(stored().exists())
        write("fas", 0f, chosen = "das")
        assertFalse(stored().exists())
        TypingRecorder.onNewField()
        assertTrue(stored().exists())
    }

    @Test fun resetPutsTheAreasBack() {
        repeat(40) { write("das", 0.3f) }
        TouchLearning.reset()
        assertEquals('f', found('d', 0.55f))
        assertFalse(stored().exists())
    }

    @Test fun theBackupTakesWhatWasLearned() {
        repeat(40) { write("das", 0.3f) }
        TouchLearning.flush()
        val backup = ByteArrayOutputStream().also { Backup.write(ime, setOf(Backup.Part.SETTINGS), it) }.toByteArray()
        TouchLearning.reset()
        TouchLearning.flush()
        assertEquals('f', found('d', 0.55f))
        Backup.restore(ime, setOf(Backup.Part.SETTINGS), backup.inputStream())
        settings(learn = true) // the restore brought the settings of the backup
        assertEquals('d', found('d', 0.55f))
    }

    @Test fun theHitMapShowsNothingLearnedWhileSwitchedOff() {
        repeat(40) { write("das", 0.3f) }
        // the letters as the recording keeps them, which is what the hit map has
        val letters = keyboard.sortedKeys.filter { !it.isSpacer && Character.isLetter(it.code) }
            .associate { it.code to Rect(it.x, it.y, it.x + it.width, it.y + it.height) }
        assertNotNull(TouchLearning.learnedOn(ime, letters))
        settings(learn = false)
        assertNull(TouchLearning.learnedOn(ime, letters))
    }

    /** the id of the keyboard shown for a screen, a German layout and a height */
    private fun idOf(screen: String, layout: String = "qwertz", height: Float = 1f): String {
        RuntimeEnvironment.setQualifiers(screen)
        val service = Robolectric.setupService(LatinIME::class.java)
        service.prefs().edit {
            for (i in 0..3) putFloat(createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, i, 2), height)
        }
        SubtypeSettings.reloadEnabledSubtypes(service)
        service.switchToSubtype(SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.GERMANY, layout, true))
        KeyboardSwitcher.getInstance().onCreateInputView(service, false)
        KeyboardLayoutSet.onKeyboardThemeChanged()
        KeyboardSwitcher.getInstance().reloadMainKeyboard()
        return TouchLearning.layoutIdOf(KeyboardSwitcher.getInstance().keyboard!!.sortedKeys)!!
    }

    @Test fun eachLayoutHasItsOwnIdAndGoingBackFindsIt() {
        val upright = "de-w412dp-h915dp-port-notnight-420dpi"
        val first = idOf(upright)
        val others = mapOf(
            "higher" to idOf(upright, height = 1.3f),
            "umlaut keys and so more columns" to idOf(upright, layout = "qwertz+"),
            "other letters" to idOf(upright, layout = "qwerty"),
            "turned" to idOf("de-w915dp-h412dp-land-notnight-420dpi"),
        )
        others.forEach { (what, id) -> assertNotEquals(first, id, what) }
        assertTrue('ü' in others.getValue("umlaut keys and so more columns"))
        assertTrue(others.getValue("turned").startsWith("l|"))
        assertEquals(first, idOf(upright))
    }
}

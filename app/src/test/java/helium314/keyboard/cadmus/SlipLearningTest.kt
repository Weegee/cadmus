// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.InputAttributes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class, ShadowLocaleManagerCompat::class])
class SlipLearningTest {
    private lateinit var ime: LatinIME
    private var clock = 1000L

    private val keyboard: Keyboard get() = KeyboardSwitcher.getInstance().keyboard!!

    @BeforeTest fun start() {
        ime = Robolectric.setupService(LatinIME::class.java)
        SubtypeSettings.reloadEnabledSubtypes(ime)
        KeyboardSwitcher.getInstance().onCreateInputView(ime, false)
        show(Locale.GERMANY)
        TypingRecorder.onNewField()
        TypingRecorder.delete(ime)
        SlipLearning.init(ime)
        SlipLearning.reset()
        SlipLearning.flush()
        ime.prefs().edit { remove(Settings.PREF_ALWAYS_INCOGNITO_MODE) }
        settings()
    }

    private fun show(locale: Locale) {
        ime.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale(locale).first())
        KeyboardSwitcher.getInstance().reloadMainKeyboard()
    }

    private fun settings(learn: Boolean = true, inputType: Int = InputType.TYPE_CLASS_TEXT) {
        ime.prefs().edit {
            putBoolean(SlipLearning.PREF, learn)
            putBoolean(TouchLearning.PREF, false)
            putBoolean(TypingRecorder.PREF_RECORD_TYPING, false)
        }
        val field = EditorInfo().apply { this.inputType = inputType }
        Settings.getInstance().loadSettings(ime, Locale.GERMANY, InputAttributes(field, false, ime.packageName))
    }

    /** taps [keys], where '<' is delete, and commits the word with [chosen] in place of [typed] */
    private fun write(keys: String, typed: String = keys, chosen: String = typed) {
        (keys + ' ').forEachIndexed { i, char ->
            val code = if (char == '<') KeyCode.DELETE else char.code
            val key = keyboard.sortedKeys.first { it.code == code }
            val x = key.x + key.width / 2
            val y = key.y + key.height / 2
            clock += 100
            TypingRecorder.onTouchDown(0, x, y, clock, listOf(7, 5, 30, 1000))
            TypingRecorder.onTouchUp(0, x, y, clock + 60)
            TypingRecorder.onKey(0, code)
            if (i == keys.length) TypingRecorder.onWordCommitted(ime, Settings.getValues(), typed, chosen,
                0, InputPointers(48), false, false, "de_DE", null, emptyList())
        }
    }

    private fun stored() = File(ime.filesDir, SlipLearning.FILE).also { SlipLearning.flush() }

    private fun word(word: String, score: Int) = SuggestedWordInfo(word, "", score, SuggestedWordInfo.KIND_CORRECTION,
        Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)

    /** which of two suggestions of about the same score comes first for [typed] */
    private fun first(typed: String, other: String, meant: String): String {
        val words = mutableListOf(word(other, 1000), word(meant, 900))
        SlipLearning.rank(words, typed, keyboard)
        return words.first().word
    }

    private fun correct(typed: String, meant: String, times: Int) {
        repeat(times) { write(typed, chosen = meant) }
        TypingRecorder.onNewField()
    }

    @Test fun aHabitualSlipMovesItsCorrectionUpAndNoWordIsKept() {
        assertEquals("hass", first("hsus", "hass", "haus"))
        correct("hsus", "haus", 8)
        assertEquals("haus", first("hsus", "hass", "haus"))
        val text = stored().readText()
        assertFalse("haus" in text || "hsus" in text)
        assertEquals(0, TypingRecorder.countWords(ime))
    }

    @Test fun neighboursAreThoseOfTheLayoutShownNow() {
        correct("hazs", "haus", 8) // z and u touch on the German layout only
        assertEquals("haus", first("hazs", "hazy", "haus"))
        show(Locale.UK)
        assertEquals("hazy", first("hazs", "hazy", "haus"))
        show(Locale.GERMANY)
        assertEquals("haus", first("hazs", "hazy", "haus"))
    }

    @Test fun aNeighbourDeletedAndTypedAgainCounts() {
        repeat(8) { write("hs<aus", "haus") }
        assertEquals("haus", first("hsus", "hass", "haus"))
    }

    @Test fun aCorrectionTakenBackIsNoLongerMadeOnItsOwn() {
        assertTrue(SlipLearning.allows("veil", "viel", keyboard))
        repeat(3) {
            write("veil", chosen = "viel")
            TypingRecorder.onReverted(ime, Settings.getValues(), "veil", "viel")
        }
        TypingRecorder.onNewField()
        assertFalse(SlipLearning.allows("veil", "viel", keyboard))
        assertFalse(SlipLearning.allows("Bein", "Bien", keyboard)) // the same two letters
        assertTrue(SlipLearning.allows("hsus", "haus", keyboard))
    }

    @Test fun learnsNothingSwitchedOffInPasswordFieldsAndIncognito() {
        settings(learn = false)
        correct("hsus", "haus", 3)
        settings(inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        correct("hsus", "haus", 3)
        ime.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        settings()
        correct("hsus", "haus", 3)
        assertFalse(stored().exists())
    }

    @Test fun resetForgetsEverything() {
        correct("hsus", "haus", 8)
        SlipLearning.reset()
        assertFalse(stored().exists())
        assertEquals("hass", first("hsus", "hass", "haus"))
    }
}

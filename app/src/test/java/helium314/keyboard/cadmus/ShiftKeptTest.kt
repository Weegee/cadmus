// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.os.Looper
import helium314.keyboard.ShadowBinaryDictionary
import helium314.keyboard.ShadowBinaryDictionaryUtils
import helium314.keyboard.ShadowDictionaryFacilitatorImpl
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.locale
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** A Shift pressed by hand survives the emoji page and a change of language (HeliBoard 1870, 2830). */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class,
    ShadowDictionaryFacilitatorImpl::class, ShadowBinaryDictionaryUtils::class, ShadowBinaryDictionary::class])
class ShiftKeptTest {
    private lateinit var ime: LatinIME
    private val switcher get() = KeyboardSwitcher.getInstance()
    private val shown get() = switcher.keyboard!!.mId.element

    private fun start() {
        ime = Robolectric.setupService(LatinIME::class.java)
        SubtypeSettings.reloadEnabledSubtypes(ime)
        ime.switchToSubtype(SubtypeSettings.getEnabledSubtypes().first { it.locale() == "de-DE".constructLocale() })
        switcher.onCreateInputView(ime, false)
        switcher.reloadMainKeyboard()
        // the field of the test is empty, so the letters start in capitals: go to small ones first
        if (shown != KeyboardElement.ALPHABET) tap(KeyCode.SHIFT)
        assertEquals(KeyboardElement.ALPHABET, shown)
    }

    private fun tap(code: Int) = with(ime.mKeyboardActionListener) {
        onPressKey(code, 0, 1, HapticEvent.NO_HAPTICS)
        onCodeInput(code, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        onReleaseKey(code, false)
    }

    private fun otherLanguage() {
        ime.switchToSubtype(SubtypeSettings.getEnabledSubtypes().first { it.locale() != "de-DE".constructLocale() })
        shadowOf(Looper.getMainLooper()).idle() // dictionaries and shift state follow in a message
    }

    @Test fun shiftSurvivesTheEmojiPage() {
        start()
        tap(KeyCode.SHIFT)
        val shifted = shown
        tap(KeyCode.EMOJI)
        tap(KeyCode.ALPHA)
        assertEquals(shifted, shown)
    }

    @Test fun shiftSurvivesAChangeOfLanguage() {
        start()
        tap(KeyCode.SHIFT)
        val shifted = shown
        otherLanguage()
        assertEquals(shifted, shown)
    }

    @Test fun capsLockSurvivesAChangeOfLanguage() {
        start()
        tap(KeyCode.CAPS_LOCK)
        val locked = shown
        otherLanguage()
        assertEquals(locked, shown)
    }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class TypingRecorderTest {
    private lateinit var ime: Context

    @BeforeTest fun start() {
        val service = Robolectric.setupService(LatinIME::class.java)
        ime = service
        KeyboardSwitcher.getInstance().onCreateInputView(service, false)
        KeyboardSwitcher.getInstance().reloadMainKeyboard()
        TypingRecorder.delete(ime)
    }

    private fun record(on: Boolean, inputType: Int = InputType.TYPE_CLASS_TEXT) {
        ime.prefs().edit { putBoolean(TypingRecorder.PREF_RECORD_TYPING, on) }
        val field = EditorInfo().apply { this.inputType = inputType }
        Settings.getInstance().loadSettings(ime, Locale.GERMANY, InputAttributes(field, false, ime.packageName))
    }

    private fun commit(typed: String, chosen: String = typed, swipe: Boolean = false) {
        val pointers = InputPointers(48)
        typed.forEachIndexed { i, _ -> pointers.addPointer(10 * i, 100 + i, 0, 0) }
        TypingRecorder.onWordCommitted(ime, Settings.getValues(), typed, chosen, 1, pointers, swipe, "de-DE")
    }

    private fun lines(): List<JSONObject> {
        val out = ByteArrayOutputStream()
        TypingRecorder.export(ime, out)
        return out.toString().lines().filter { it.isNotEmpty() }.map { JSONObject(it) }
    }

    @Test fun recordsTouchesAndTheChosenWord() {
        record(true)
        TypingRecorder.onDeleted('x'.code, 5, 6)
        commit("hslo", "hallo")
        commit("2026")
        val lines = lines()
        assertTrue(lines[0].getJSONObject("layout").getJSONArray("keys").length() > 25)
        assertEquals("hslo", lines[1].getString("t"))
        assertEquals("hallo", lines[1].getString("c"))
        assertEquals("[0,10,20,30]", lines[1].getJSONArray("x").toString())
        assertEquals("[[120,5,6]]", lines[1].getJSONArray("d").toString())
        assertTrue(!lines[2].has("d"))
        assertEquals(2, TypingRecorder.countWords(ime))
        TypingRecorder.delete(ime)
        assertEquals(0, TypingRecorder.countWords(ime))
    }

    @Test fun recordsNothingWhenOffOrPrivate() {
        record(false)
        commit("hallo")
        record(true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        commit("geheim")
        record(true)
        commit("name@example.org")
        commit("hallo", swipe = true)
        ime.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        record(true)
        commit("hallo")
        assertEquals(0, lines().size)
    }

    @Test fun updateKeepsSettingsOfTheFirstCadmus() {
        ime.prefs().edit { putInt(Settings.PREF_VERSION_CODE, 1); putBoolean("show_hints", false); putString("theme_colors", "dynamic") }
        val before = ime.prefs().all - Settings.PREF_VERSION_CODE
        checkVersionUpgrade(ime)
        val after = ime.prefs().all - Settings.PREF_VERSION_CODE
        assertEquals(before.filterKeys { it in after }, after.filterKeys { it in before })
        assertEquals(before.keys, before.keys intersect after.keys)
    }
}

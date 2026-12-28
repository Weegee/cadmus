// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.os.Looper
import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.PointerTracker
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.LastComposedWord
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.json.JSONObject
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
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
        TypingRecorder.onNewField() // the recorder outlives a test, and so do the touches it holds
        TypingRecorder.delete(ime)
        ime.prefs().edit { remove(Settings.PREF_ALWAYS_INCOGNITO_MODE) } // the settings outlive a test
    }

    private fun record(on: Boolean, inputType: Int = InputType.TYPE_CLASS_TEXT) {
        ime.prefs().edit { putBoolean(TypingRecorder.PREF_RECORD_TYPING, on) }
        val field = EditorInfo().apply { this.inputType = inputType }
        Settings.getInstance().loadSettings(ime, Locale.GERMANY, InputAttributes(field, false, ime.packageName))
    }

    private var clock = 1000L

    /** a tap on each key; the code 0 stands for a long press */
    private fun tap(vararg codes: Int) = codes.forEachIndexed { i, code ->
        clock += 100
        TypingRecorder.onTouchDown(0, 10 * i, 100 + i, clock, listOf(7, 5, 30, 1000))
        TypingRecorder.onTouchUp(0, 10 * i + 1, 102 + i, clock + 60)
        if (code != 0) TypingRecorder.onKey(0, code)
    }

    private fun tap(text: String) = tap(*text.map { it.code }.toIntArray())

    /** the finger [pointer] lands and stays */
    private fun down(pointer: Int) {
        clock += 100
        TypingRecorder.onTouchDown(pointer, 10 * pointer, 100, clock, listOf(7, 5, 30, 1000))
    }

    private fun lift(pointer: Int) = TypingRecorder.onTouchUp(pointer, 10 * pointer, 100, clock + 60)

    private fun commit(typed: String, chosen: String = typed, swipe: Boolean = false, resumed: Boolean = false,
        type: Int = LastComposedWord.COMMIT_TYPE_DECIDED_WORD) {
        val pointers = InputPointers(48)
        if (swipe) repeat(3) { pointers.addPointer(10 * it, 100 + it, 0, 500 + 20 * it) }
        TypingRecorder.onWordCommitted(ime, Settings.getValues(), typed, chosen, type, pointers, swipe, resumed, "de-DE",
            "mein", listOf(chosen to 90, "halle" to 40, "halle" to 40, "a@b" to 3))
    }

    /** what the swipe library found, empty if nothing */
    private fun swipeResult(vararg words: String) {
        val dictionary = Dictionary.PhonyDictionary("test")
        val suggestions = SuggestedWords(words.map { SuggestedWordInfo(it, "", 0, 0, dictionary, 0, 0) },
            null, null, false, false, false, InputStyle.TAIL_BATCH, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        (ime as LatinIME).mHandler.showTailBatchInputResult(suggestions)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun codes(line: JSONObject) = line.getJSONArray("p").let { p -> (0 until p.length()).map { p.getJSONArray(it).getInt(0) } }

    private fun codesOf(text: String) = text.map { it.code }

    private fun lines(): List<JSONObject> {
        val out = ByteArrayOutputStream()
        TypingRecorder.export(ime, out)
        return out.toString().lines().filter { it.isNotEmpty() }.map { JSONObject(it) }
    }

    @Test fun recordsTouchesWithMistakesAndTheChosenWord() {
        record(true)
        tap("hsx"); tap(KeyCode.DELETE); tap("lo ")
        commit("hslo", "hallo")
        tap("2026 ")
        commit("2026")
        val lines = lines()
        assertTrue(lines[0].getJSONObject("layout").getJSONArray("keys").length() > 25)
        assertEquals("hslo", lines[1].getString("t"))
        assertEquals("hallo", lines[1].getString("c"))
        assertEquals("mein", lines[1].getString("b"))
        assertEquals("[[\"hallo\",90],[\"halle\",40]]", lines[1].getJSONArray("a").toString())
        val touches = lines[1].getJSONArray("p")
        assertEquals("[104,0,100,1,102,-1,60,7,5,30,1000]", touches[0].toString())
        assertEquals("[115,10,101,11,103,100,60,7,5,30,1000]", touches[1].toString())
        assertEquals(listOf('h'.code, 's'.code, 'x'.code, KeyCode.DELETE, 'l'.code, 'o'.code, ' '.code),
            (0 until touches.length()).map { touches.getJSONArray(it).getInt(0) })
        assertEquals(5, lines[2].getJSONArray("p").length())
        assertEquals(2, TypingRecorder.countWords(ime))
        TypingRecorder.delete(ime)
        assertEquals(0, TypingRecorder.countWords(ime))
    }

    @Test fun touchesThatDoNotExplainTheWordAreLeftOut() {
        record(true)
        tap("abc "); commit("hallo") // pasted or from another source
        tap('f'.code, 0, 'r'.code, ','.code); commit("für") // the umlaut comes from a long press
        tap("name@"); tap("gut "); commit("gut") // nothing from before the word
        tap("geheim"); TypingRecorder.onNewField(); tap("ja "); commit("ja")
        val lines = lines().filter { it.has("t") } // without the line of the comma
        assertTrue(!lines[0].has("p"))
        assertEquals(3, lines[1].getJSONArray("p").length())
        assertEquals(4, lines[2].getJSONArray("p").length())
        assertEquals(3, lines[3].getJSONArray("p").length())
    }

    @Test fun recordsPeriodAndCommaAlsoAfterTheSpaceBar() {
        record(true)
        tap("ja,"); commit("ja") // the comma ends the word
        tap(". ") // after the space bar, ending no word
        val lines = lines().drop(1)
        assertEquals(3, lines.size)
        assertEquals("[[97,10,101,11,103,-1,60,7,5,30,1000],[44,20,102,21,104,100,60,7,5,30,1000]]",
            lines[0].getJSONArray("m").toString()) // the mark is handled before the word it ends
        assertEquals("ja", lines[1].getString("t"))
        assertEquals(2, lines[1].getJSONArray("p").length()) // the word stays as before: without its mark
        val after = lines[2].getJSONArray("m")
        assertEquals('.'.code, after.getJSONArray(after.length() - 1).getInt(0))
        assertEquals(1, TypingRecorder.countWords(ime))
    }

    @Test fun recordsTheWayFromTheSpaceBarToAMark() {
        record(true)
        tap("ja "); commit("ja"); tap(",")
        val mark = lines().last().getJSONArray("m")
        assertEquals(listOf(' '.code, ','.code), List(mark.length()) { mark.getJSONArray(it).getInt(0) })
    }

    @Test fun recordsNoMarkWhenPrivateAndNothingFromTheFieldBefore() {
        record(true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        tap("a.,")
        record(true, InputType.TYPE_CLASS_NUMBER)
        tap("1.5")
        record(true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        tap("c.")
        record(true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        tap("d.")
        record(false)
        tap("b.")
        assertEquals(0, lines().size)
        record(true)
        tap("geheim"); TypingRecorder.onNewField(); tap(".")
        assertEquals(1, lines().last().getJSONArray("m").length())
    }

    @Test fun recordsSwipesAndRejectedOnes() {
        record(true)
        tap(0, 'j'.code); commit("hallo", swipe = true)
        tap("a "); commit("ja")
        val pointers = InputPointers(48).apply { addPointer(3, 4, 0, 900) }
        TypingRecorder.onSwipeRejected(ime, Settings.getValues(), "halt", pointers)
        val lines = lines().drop(1)
        assertEquals("[[0,10,20],[100,101,102],[0,20,40]]", lines[0].getJSONArray("s").toString())
        assertEquals(3, lines[1].getJSONArray("p").length()) // its first letter ended the swipe
        assertEquals("halt", lines[2].getString("n"))
        assertEquals("[[3],[4],[0]]", lines[2].getJSONArray("s").toString())
    }

    @Test fun keepsTheFingerThatLandsBeforeTheSpaceBarIsLeft() {
        record(true)
        tap("ja"); down(1); down(2) // space bar, then the d of the next word
        lift(1); TypingRecorder.onKey(1, ' '.code); commit("ja")
        lift(2); TypingRecorder.onKey(2, 'd'.code); tap("u "); commit("du")
        val lines = lines().drop(1)
        assertEquals(codesOf("ja "), codes(lines[0]))
        assertEquals(codesOf("du "), codes(lines[1]))
    }

    @Test fun keepsTheFingerThatEndsTheSpaceBarByLeavingFirst() {
        record(true)
        tap("ja"); down(1); down(2); lift(2)
        TypingRecorder.onKey(1, ' '.code); commit("ja") // the keyboard lets go of the space bar first
        TypingRecorder.onKey(2, 'd'.code); lift(1)
        tap("u "); commit("du")
        val lines = lines().drop(1)
        assertEquals(codesOf("ja "), codes(lines[0]))
        assertEquals(codesOf("du "), codes(lines[1]))
    }

    @Test fun keepsTheNextFingerAfterASwipeAndATakenBackWord() {
        record(true)
        tap(0); down(1); down(2) // swipe, then the letter that ends it and one more
        lift(1); TypingRecorder.onKey(1, 'j'.code); commit("hallo", swipe = true)
        lift(2); TypingRecorder.onKey(2, 'a'.code); tap(" "); commit("ja")
        down(1); down(2) // delete takes the correction back, the next finger is already there
        lift(1); TypingRecorder.onKey(1, KeyCode.DELETE)
        TypingRecorder.onReverted(ime, Settings.getValues(), "ja", "da")
        lift(2); TypingRecorder.onKey(2, 'd'.code); tap("u "); commit("du")
        val lines = lines().drop(1)
        assertEquals(codesOf("ja "), codes(lines[1]))
        assertEquals(codesOf("du "), codes(lines[3]))
    }

    @Test fun recordsAMarkThatLandsBeforeTheSpaceBarIsLeft() {
        record(true)
        tap("ja"); down(1); down(2)
        lift(1); TypingRecorder.onKey(1, ' '.code); commit("ja")
        lift(2); TypingRecorder.onKey(2, '.'.code)
        down(1); commit("da", type = LastComposedWord.COMMIT_TYPE_MANUAL_PICK) // takes the finger still down
        lift(1); TypingRecorder.onKey(1, ','.code)
        val lines = lines().drop(1)
        assertEquals(codesOf("ja "), codes(lines[0]))
        assertEquals(codesOf(" ."), lines[1].getJSONArray("m").let { m -> listOf(m.getJSONArray(0).getInt(0), m.getJSONArray(1).getInt(0)) })
        assertEquals(','.code, lines[3].getJSONArray("m").getJSONArray(1).getInt(0))
    }

    @Test fun leavesTheSwipingFingerForTheSwipedWord() {
        record(true)
        tap("jaa"); tap(KeyCode.DELETE); down(1) // the next word is swiped
        PointerTracker.getPointerTracker(1).onStartBatchInput() // finishes the tapped word
        commit("ja")
        lift(1)
        swipeResult("hallo")
        tap("d"); commit("hallo", swipe = true)
        tap("u "); commit("du")
        val lines = lines().drop(1)
        assertEquals(codesOf("jaa") + KeyCode.DELETE, codes(lines[0]))
        assertTrue(lines[1].has("s"))
        assertEquals(codesOf("du "), codes(lines[2]))
    }

    /** a tapped word that is no word stays open in case the swipe is its end, so only the result finishes it */
    @Test fun leavesTheSwipingFingerWhenTheResultFinishesTheTappedWord() {
        record(true)
        val service = ime as LatinIME
        fun type(text: String) = text.forEach { tap(it.toString()); service.onCodeInput(it.code, -1, -1, false) }
        type("xq"); down(1)
        PointerTracker.getPointerTracker(1).onStartBatchInput()
        lift(1)
        swipeResult("haus")
        type(" du ")
        val lines = lines().filter { it.has("t") }
        assertEquals(listOf("xq", "haus", "du"), lines.map { it.getString("t") })
        assertEquals(codesOf("xq"), codes(lines[0]))
        assertTrue(lines[1].has("s"))
        assertEquals(codesOf("du "), codes(lines[2]))
    }

    @Test fun dropsTheFingerOfASwipeThatMadeNoWord() {
        record(true)
        val service = ime as LatinIME
        tap("ja"); down(1)
        PointerTracker.getPointerTracker(1).onStartBatchInput()
        commit("ja")
        lift(1)
        swipeResult()
        tap("du "); commit("du")
        down(1)
        PointerTracker.getPointerTracker(1).onStartBatchInput()
        service.onCancelBatchInput()
        tap("so "); commit("so")
        val lines = lines().drop(1)
        assertEquals(codesOf("du "), codes(lines[1]))
        assertEquals(codesOf("so "), codes(lines[2]))
    }

    @Test fun dropsTheFingerOfASwipeWhoseResultNeverComes() {
        record(true)
        down(1)
        PointerTracker.getPointerTracker(1).onStartBatchInput()
        lift(1)
        (ime as LatinIME).mHandler.onFinishInputView(true) // the input ends before the result is there
        shadowOf(Looper.getMainLooper()).idle()
        tap("du "); commit("du")
        assertEquals(codesOf("du "), codes(lines().last()))
    }

    @Test fun aPickedSuggestionTakesEveryTouch() {
        record(true)
        tap(" "); tap(0); commit("ü", type = LastComposedWord.COMMIT_TYPE_MANUAL_PICK)
        tap("ja "); commit("ja")
        val lines = lines().drop(1)
        assertEquals(listOf(0), codes(lines[0]))
        assertEquals(codesOf("ja "), codes(lines[1]))
    }

    /** the finger [pointer] leaves [ms] after the latest touch, a little beside where it landed */
    private fun leave(pointer: Int, ms: Int) = TypingRecorder.onTouchUp(pointer, 10 * pointer + 2, 103, clock + ms)

    @Test fun learnsWhenTheSpaceBarIsLeftAfterTheKeyboardLetGoOfIt() {
        record(true)
        tap("ja"); down(1); down(2); lift(2)
        TypingRecorder.onKey(1, ' '.code); commit("ja")
        TypingRecorder.onKey(2, 'd'.code); leave(1, 200)
        val space = lines()[1].getJSONArray("p").getJSONArray(2)
        assertEquals("[32,10,100,12,103,100,300,7,5,30,1000]", space.toString())
    }

    @Test fun stillSeesTheSpaceBarLeaveAfterSeveralMoreTaps() {
        record(true)
        tap("ja"); down(1); down(2); lift(2)
        TypingRecorder.onKey(1, ' '.code); commit("ja")
        TypingRecorder.onKey(2, 'd'.code); tap("und"); leave(1, 200)
        val space = lines()[1].getJSONArray("p").getJSONArray(2)
        assertEquals("[32,10,100,12,103,100,600,7,5,30,1000]", space.toString())
    }

    @Test fun givesTheLiftOfAHeldMarkNotToAnEarlierLetterOfTheSameFinger() {
        record(true)
        tap("ja"); down(0); down(1); lift(1)
        TypingRecorder.onKey(0, '.'.code); commit("ja") // the period waits, and the word behind it
        TypingRecorder.onKey(1, 'd'.code)
        repeat(3) { down(1); lift(1) }
        leave(0, 200)
        val lines = lines().drop(1)
        assertEquals(600, lines[0].getJSONArray("m").getJSONArray(1).getInt(6))
        val letter = lines[1].getJSONArray("p").getJSONArray(1)
        assertEquals("[97,10,101,11,103,100,60,7,5,30,1000]", letter.toString())
    }

    @Test fun learnsWhenAMarkIsLeftAfterTheKeyboardLetGoOfIt() {
        record(true)
        tap("ja"); down(1); down(2); lift(2)
        TypingRecorder.onKey(1, '.'.code); commit("ja")
        TypingRecorder.onKey(2, 'd'.code); leave(1, 200)
        val lines = lines().drop(1)
        assertEquals(300, lines[0].getJSONArray("m").getJSONArray(1).getInt(6))
        assertEquals("ja", lines[1].getString("t")) // still after the mark that ended it
    }

    @Test fun writesTheWordThoughTheFingerIsNeverSeenToLeave() {
        record(true)
        tap("ja"); down(1); TypingRecorder.onKey(1, ' '.code); commit("ja")
        TypingRecorder.onNewField()
        assertEquals(-1, lines()[1].getJSONArray("p").getJSONArray(2).getInt(6))
        down(1); TypingRecorder.onKey(1, ' '.code); commit("nun")
        val event = MotionEvent.obtain(clock, clock, MotionEvent.ACTION_DOWN, 1f, 1f, 0) // no finger was on the keyboard
        TypingRecorder.onTouchDown(0, event, 0)
        event.recycle()
        assertEquals("nun", lines().last().getString("t"))
    }

    @Test fun deletingTheRecordAlsoDropsTheWordStillWaiting() {
        record(true)
        tap("ja"); down(1); TypingRecorder.onKey(1, ' '.code); commit("ja")
        TypingRecorder.delete(ime)
        lift(1); TypingRecorder.onNewField()
        assertEquals(0, lines().size)
    }

    @Test fun recordsWhatAFinishedWordWasChangedTo() {
        record(true)
        TypingRecorder.onWordResumed("halo"); commit("hallo", resumed = true)
        TypingRecorder.onWordResumed("welt"); commit("welt", resumed = true) // only looked at
        val lines = lines().drop(1)
        assertEquals(1, lines.size)
        assertEquals("halo", lines[0].getString("o"))
        assertTrue(!lines[0].has("p"))
    }

    @Test fun keepsTheNewerHalfWhenFull() {
        record(true)
        TypingRecorder.maxBytes = 20_000
        try {
            repeat(400) { commit("wort$it") }
            val lines = lines()
            assertTrue(lines[0].has("layout"))
            assertEquals("wort399", lines.last().getString("c"))
            assertTrue(lines.size in 50..399)
        } finally { TypingRecorder.maxBytes = 30L * 1024 * 1024 }
    }

    @Test fun recordsNothingWhenOffOrPrivate() {
        record(false)
        commit("hallo")
        record(true, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        commit("geheim")
        record(true, InputType.TYPE_CLASS_NUMBER)
        tap("1234 "); commit("1234")
        record(true)
        commit("name@example.org")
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

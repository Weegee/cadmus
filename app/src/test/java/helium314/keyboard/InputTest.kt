package helium314.keyboard

import android.content.Intent
import helium314.keyboard.cadmus.ClipFieldActivity
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.database.ClipboardDao
import org.robolectric.util.ReflectionHelpers
import helium314.keyboard.latin.R
import android.widget.TextView
import android.widget.FrameLayout
import android.view.inputmethod.EditorInfo
import android.content.ClipboardManager
import android.content.ClipData
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.event.Event
import kotlin.test.assertFalse
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.settings.Settings
import androidx.core.content.edit
import android.view.MotionEvent
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

// todo: expand with swipe & touch stuff
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowInputMethodService::class,
    ShadowLooper::class,
])
class InputTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val keyboardSwitcher = KeyboardSwitcher.getInstance()
    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
        // create keyboardView
        keyboardSwitcher.onCreateInputView(latinIME, true)
        // create and set keyboard
        keyboardSwitcher.reloadMainKeyboard()
    }

    @Test fun pressShift() {
        assertEquals(KeyboardElement.ALPHABET, keyboardSwitcher.keyboard?.mId?.element)
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN)
        assertEquals(KeyboardElement.ALPHABET_MANUAL_SHIFTED, keyboardSwitcher.keyboard?.mId?.element)
    }

    @Test fun keyInput() {
        touchKey('a'.code, MotionEvent.ACTION_DOWN)
        touchKey('a'.code, MotionEvent.ACTION_UP)
        assertEquals("a", ShadowInputMethodService.text)
    }

    @Test fun holdShift() {
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN)
        assertEquals(KeyboardElement.ALPHABET_MANUAL_SHIFTED, keyboardSwitcher.keyboard?.mId?.element)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks() // this doesn't actually wait, just results in handling the delayed message immediately
        assertEquals(KeyboardElement.ALPHABET_SHIFT_LOCKED, keyboardSwitcher.keyboard?.mId?.element)
    }

    @Test fun slidingInput() {
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN)
        touchKey('F'.code, MotionEvent.ACTION_MOVE)
        touchKey('F'.code, MotionEvent.ACTION_UP)
        assertEquals("F", ShadowInputMethodService.text)
        assertEquals(KeyboardElement.ALPHABET, keyboardSwitcher.keyboard?.mId?.element)
    }

    private fun tap(code: Int, eventTime: Long = 0L) {
        touchKey(code, MotionEvent.ACTION_DOWN, eventTime)
        touchKey(code, MotionEvent.ACTION_UP, eventTime)
    }

    private fun element() = keyboardSwitcher.keyboard?.mId?.element

    @Test fun twoSpacesWriteAPeriod() {
        tap('a'.code, 100)
        tap(' '.code, 200)
        tap(' '.code, 300)
        assertEquals("a. ", ShadowInputMethodService.text)
    }

    @Test fun slidingFrom123ToACharacterReturnsToLetters() {
        for (character in listOf('1', '\'')) {
            touchKey(KeyCode.SYMBOL_ALPHA, MotionEvent.ACTION_DOWN)
            assertEquals(KeyboardElement.SYMBOLS, element())
            touchKey(character.code, MotionEvent.ACTION_MOVE)
            touchKey(character.code, MotionEvent.ACTION_UP)
            assertEquals(KeyboardElement.ALPHABET, element(), "after $character")
        }
        assertEquals("1'", ShadowInputMethodService.text)
    }

    @Test fun anApostropheUnder123ReturnsToLettersAndACommaDoesNot() {
        tap(KeyCode.SYMBOL_ALPHA)
        tap(','.code)
        assertEquals(KeyboardElement.SYMBOLS, element())
        tap('\''.code)
        assertEquals(KeyboardElement.ALPHABET, element())
    }

    @Test fun endCapsLockWithShift() {
        // keyboardSwitcher.setAlphabetShiftLockedKeyboard() isn't enough because it doesn't set the fully correct state
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_UP)

        // need to set event time to prevent mTouchNoiseThresholdTime thing triggering (todo: should be done automatically in the test)
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN, 50L)
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_UP, 50L)
        assertEquals(KeyboardElement.ALPHABET, keyboardSwitcher.keyboard?.mId?.element)
    }

    @Test fun slidingInputFromCapsLock() {
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_UP)

        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN, 50L)
        assertEquals(KeyboardElement.ALPHABET, keyboardSwitcher.keyboard?.mId?.element)
        touchKey('f'.code, MotionEvent.ACTION_MOVE)
        touchKey('f'.code, MotionEvent.ACTION_UP)
        assertEquals("f", ShadowInputMethodService.text)
        assertEquals(KeyboardElement.ALPHABET_SHIFT_LOCKED, keyboardSwitcher.keyboard?.mId?.element)
    }

    @Test fun capsLockEndsWhenTheAppEmptiesTheField() {
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_DOWN)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        touchKey(KeyCode.SHIFT, MotionEvent.ACTION_UP)
        tap('A'.code, 100)
        assertEquals(KeyboardElement.ALPHABET_SHIFT_LOCKED, element())
        keyboardSwitcher.onTextSent(0, null)
        assertEquals(KeyboardElement.ALPHABET, element())
    }

    @Test fun closingTheNumberPadReturnsToLetters() {
        tap(KeyCode.SYMBOL_ALPHA)
        toolbarKey(KeyCode.NUMPAD)
        assertEquals(KeyboardElement.NUMPAD, element())
        toolbarKey(KeyCode.NUMPAD)
        assertEquals(KeyboardElement.ALPHABET, element())
    }

    // the space a picked word leaves pending must come before a clip, however the clip was chosen
    @Test fun aClipFromTheListGetsTheWaitingSpace() {
        pickWord("Hallo")
        latinIME.clipboardHistoryManager.paste(clipOf("Welt"))
        assertEquals("Hallo Welt", ShadowInputMethodService.text)
    }

    @Test fun aSearchedClipGetsTheWaitingSpaceToo() {
        pickWord("Hallo")
        searchAndChoose(clipOf("Welt"))
        assertEquals("Hallo Welt", ShadowInputMethodService.text)
    }

    @Test fun theWaitingSpaceStaysBehindWhenTheTextChangedMeanwhile() {
        pickWord("Hallo")
        searchAndChoose(clipOf("Welt")) { ShadowInputMethodService.reset() }
        assertEquals("Welt", ShadowInputMethodService.text)
    }

    private fun pickWord(word: String) {
        showField() // forgets what an earlier test left in the keyboard's copy of the text
        latinIME.pickSuggestionManually(
            SuggestedWordInfo(word, "", 1, SuggestedWordInfo.KIND_CORRECTION, Dictionary.DICTIONARY_USER_TYPED, 0, 0))
    }

    /** an app says where its cursor is when its field gets the keyboard */
    private fun showField() {
        latinIME.onStartInputView(latinIME.currentInputEditorInfo.apply {
            initialSelStart = ShadowInputMethodService.selectionStart
            initialSelEnd = ShadowInputMethodService.selectionEnd
        }, false)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
    }

    private fun clipOf(text: String): Long {
        val dao = ClipboardDao.getInstance(latinIME)!!
        dao.addClip(1, false, text)
        return dao.getAll().first { it.text == text }.id
    }

    /** the field of the app is left for the search field and comes back, then the search reports the chosen clip */
    private fun searchAndChoose(id: Long, meanwhile: () -> Unit = {}) {
        latinIME.clipboardHistoryManager.openClipField(latinIME)
        latinIME.onFinishInputView(true)
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
        meanwhile()
        showField()
        latinIME.sendBroadcast(Intent(ClipFieldActivity.DONE_ACTION).setPackage(latinIME.packageName)
            .putExtra(ClipFieldActivity.CLIP_ID, id))
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks()
    }

    private fun toolbarKey(code: Int) =
        keyboardSwitcher.onEvent(Event.createSoftwareKeypressEvent(code, 0, 0, 0, false), 0, null)

    /** @return the text after moving up from a key by this share of a row */
    private fun moveUp(code: Int, rows: Float, time: Long, textBefore: String = ""): String {
        if (textBefore.isNotEmpty()) latinIME.onTextInput(textBefore)
        val key = keyboardSwitcher.keyboard!!.getKey(code)!!
        val x = key.x + key.width / 2f
        val y = key.y + key.height / 2f
        val way = rows * keyboardSwitcher.keyboard!!.mMostCommonKeyHeight
        val start = 1000L
        for ((action, share) in listOf(MotionEvent.ACTION_DOWN to 0f, MotionEvent.ACTION_MOVE to 0.5f, MotionEvent.ACTION_MOVE to 1f, MotionEvent.ACTION_UP to 1f))
            keyboardSwitcher.mainKeyboardView!!.onTouchEvent(
                MotionEvent.obtain(start, start + (time * share).toLong(), action, x, y - way * share, 0))
        return ShadowInputMethodService.text
    }

    @Test fun flickUpTypesACapital() = assertEquals("A", moveUp('a'.code, 0.9f, 100))

    @Test fun aTapThatSlipsIsNoFlick() = assertEquals("a", moveUp('a'.code, 0.1f, 100))

    @Test fun flickUpCanBeSwitchedOff() {
        latinIME.prefs().edit(commit = true) { putBoolean(Settings.PREF_FLICK_UP_CAPITAL, false) }
        assertFalse(moveUp('a'.code, 0.9f, 100).contains("A"))
        latinIME.prefs().edit(commit = true) { clear() }
    }

    @Test fun flickUpOnDeleteJoinsWords() = assertEquals("Haustür", moveUp(KeyCode.DELETE, 0.9f, 100, "Haus Tür"))

    @Test fun aTapOnDeleteThatSlipsDeletes() = assertEquals("Hau", moveUp(KeyCode.DELETE, 0.1f, 100, "Haus"))

    @Test fun cutWithoutSelectionCutsEverything() {
        latinIME.onTextInput("one two")
        latinIME.onEvent(Event.createSoftwareKeypressEvent(KeyCode.CLIPBOARD_CUT, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        assertEquals(listOf(android.R.id.selectAll, android.R.id.cut), ShadowInputMethodService.contextMenuActions)
    }

    @Test fun copyingEndsTheSelection() {
        latinIME.onTextInput("one two")
        ShadowInputMethodService.selectionStart = 0
        latinIME.onUpdateSelection(7, 7, 0, 7, -1, -1)
        latinIME.onEvent(Event.createSoftwareKeypressEvent(KeyCode.CLIPBOARD_COPY, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        assertEquals("", ShadowInputMethodService.selectedText)
        assertEquals(7, ShadowInputMethodService.cursor)
    }

    @Test fun aCopiedCodeIsSuggestedAsAsterisks() = assertEquals("******", suggestedClip("493817"))

    @Test fun otherCopiedTextIsSuggestedAsItIs() = assertEquals("hello", suggestedClip("hello"))

    private fun suggestedClip(text: String): String {
        val clipboard = latinIME.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("", text))
        // only a clip copied just now is suggested, and the clock of the test system starts in 1970
        ReflectionHelpers.setField(clipboard.primaryClip!!.description, "mTimeStamp", System.currentTimeMillis())
        val view = latinIME.clipboardHistoryManager.getClipboardSuggestionView(EditorInfo(), FrameLayout(latinIME))!!
        return view.findViewById<TextView>(R.id.clipboard_suggestion_text).text.toString()
    }

    private fun touchKey(code: Int, action: Int, eventTime: Long = 0L) {
        val kb = keyboardSwitcher.keyboard!!
        val key = kb.getKey(code)!!
        val x = key.x + key.width / 2
        val y = key.y + key.height / 2
        val me = MotionEvent.obtain( // todo: there are many more parameters, also related to pointers
            0L,
            eventTime,
            action,
            x.toFloat(),
            y.toFloat(),
            0
        )
        keyboardSwitcher.mainKeyboardView!!.onTouchEvent(me)
    }

    @BeforeTest
    fun reset() {
        keyboardSwitcher.reloadMainKeyboard()
        ShadowInputMethodService.reset()
    }
}

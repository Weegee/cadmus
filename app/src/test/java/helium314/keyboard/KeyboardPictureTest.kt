// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.SystemClock
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.CompletionInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.cadmus.TouchAreas
import helium314.keyboard.cadmus.Tour
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.keyboard.KeyDetector
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.latin.R
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.keyboard.clipboard.ClipboardHistoryView
import helium314.keyboard.keyboard.emoji.EmojiPalettesView
import helium314.keyboard.keyboard.internal.LayoutDirective
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Checks the picked layout; with CADMUS_PICTURES=DIR it also draws the keyboard to PNG files,
 * with CADMUS_SETTINGS=preferences.json (from a backup) with these settings. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class KeyboardPictureTest {
    private lateinit var lastIme: LatinIME

    /** with [strip] the service also gets the suggestion strip, as when the system takes the input view */
    private fun start(qualifiers: String, inputType: Int? = null, layout: String? = null, strip: Boolean = false): Pair<KeyboardSwitcher, View> {
        RuntimeEnvironment.setQualifiers(qualifiers)
        System.getenv("CADMUS_SETTINGS")?.takeIf { it.isNotEmpty() }?.let { restore(File(it).readLines()) }
        val ime = Robolectric.setupService(LatinIME::class.java)
        lastIme = ime
        SubtypeSettings.reloadEnabledSubtypes(ime)
        val subtype = if (!System.getenv("CADMUS_SETTINGS").isNullOrEmpty() && ime.prefs().contains(Settings.PREF_SELECTED_SUBTYPE)) SubtypeSettings.getSelectedSubtype(ime.prefs())
            else SubtypeSettings.getEnabledSubtypes().first { it.locale() == "de-DE".constructLocale() }
        ime.switchToSubtype(if (layout == null) subtype
            else SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.ENGLISH, layout, true))
        val switcher = KeyboardSwitcher.getInstance()
        val view = switcher.onCreateInputView(ime, false)
        if (strip) ime.updateSuggestionStripView(view)
        switcher.reloadMainKeyboard()
        if (inputType != null) { // the kind of text field, as the app would report it
            val info = EditorInfo().apply { this.inputType = inputType }
            Settings.getInstance().loadSettings(ime, ime.resources.configuration.locales[0],
                InputAttributes(info, false, ime.packageName))
            switcher.loadKeyboard(info, Settings.getValues(), ime.currentAutoCapsState, ime.currentRecapitalizeState, null)
        }
        return switcher to view
    }

    private fun restore(lines: List<String>) = RuntimeEnvironment.getApplication().prefs().edit(commit = true) {
        lines.chunked(2).filter { it.size == 2 }.forEach { (kind, json) ->
            for ((key, value) in Json.parseToJsonElement(json).jsonObject) when (kind.substringBefore(" settings")) {
                "boolean" -> putBoolean(key, value.jsonPrimitive.boolean)
                "int" -> putInt(key, value.jsonPrimitive.int)
                "long" -> putLong(key, value.jsonPrimitive.long)
                "float" -> putFloat(key, value.jsonPrimitive.float)
                "string" -> putString(key, value.jsonPrimitive.content)
            }
        }
    }

    /** [screen] draws a whole window, otherwise the view takes the height it needs */
    private fun draw(view: View, name: String, screen: Boolean = false) {
        val dir = System.getenv("CADMUS_PICTURES")
        if (dir.isNullOrEmpty()) return
        val width = view.resources.displayMetrics.widthPixels
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(view.resources.displayMetrics.heightPixels, if (screen) View.MeasureSpec.EXACTLY else View.MeasureSpec.AT_MOST))
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(view.measuredWidth, view.measuredHeight, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** one part of the keyboard on the keyboard's background, [height] in dp */
    private fun drawPart(part: View, height: Int, name: String) {
        val metrics = part.resources.displayMetrics
        val h = (height * metrics.density).toInt()
        repeat(2) { // a list fills only after its first layout
            part.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            part.layout(0, 0, metrics.widthPixels, h)
            shadowOf(Looper.getMainLooper()).idle()
        }
        val bitmap = Bitmap.createBitmap(metrics.widthPixels, h, Bitmap.Config.ARGB_8888)
        settleTexts(part)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Settings.getValues().mColors.get(ColorType.MAIN_BACKGROUND))
        part.draw(canvas)
        File(System.getenv("CADMUS_PICTURES"), "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    // a centred single line scrolls into place right before it is drawn on a screen
    private fun settleTexts(at: View) {
        if (at is TextView) at.viewTreeObserver.dispatchOnPreDraw()
        if (at is ViewGroup) for (i in 0 until at.childCount) settleTexts(at.getChildAt(i))
    }

    private fun find(at: View, type: Class<*>): View? = if (type.isInstance(at)) at
        else (at as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { find(group.getChildAt(it), type) } }

    /** labels or icons of the keys left and right of the space bar */
    private fun besideSpace(switcher: KeyboardSwitcher): List<String?> {
        val row = switcher.keyboard!!.sortedKeys.filter { !it.isSpacer }
        val space = row.first { it.code == ' '.code }
        val line = row.filter { it.y == space.y }.sortedBy { it.x }
        val at = line.indexOf(space)
        return listOf(line.getOrNull(at - 1), line.getOrNull(at + 1)).map { it?.label ?: it?.iconName }
    }

    @Test fun lettersHaveTenColumns() {
        val (switcher, _) = start(PORTRAIT)
        val keyboard = switcher.keyboard!!
        val top = assertNotNull(keyboard.getKey('q'.code))
        assertEquals(listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p"),
            keyboard.sortedKeys.filter { it.y == top.y && !it.isSpacer }.sortedBy { it.x }.map { it.label })
        assertEquals(10, keyboard.sortedKeys.count { it.y == top.y && !it.isSpacer })
        assertNull(keyboard.getKey('ü'.code))
        assertTrue(keyboard.getKey('u'.code)!!.popupKeys!!.any { it.mCode == 'ü'.code })
    }

    @Test fun startsWithGermanAndEnglishTogether() {
        start(PORTRAIT)
        val enabled = SubtypeSettings.getEnabledSubtypes().map { it.toSettingsSubtype() }
        assertEquals(setOf("de-DE", "en-GB"), enabled.map { it.locale.toLanguageTag() }.toSet())
        assertTrue(enabled.all { it.mainLayoutName() == "qwertz" && it.hasExtraValueOf("SecondaryLocales") })
    }

    /** labels or icons of the whole bottom row */
    private fun bottomRow(switcher: KeyboardSwitcher): List<String?> {
        val row = switcher.keyboard!!.sortedKeys.filter { !it.isSpacer }
        val space = row.first { it.code == ' '.code }
        return row.filter { it.y == space.y }.sortedBy { it.x }
            .map { if (it.code == ' '.code) "space" else it.label ?: it.iconName }
    }

    @Test fun bottomRowOfATextFieldIsTheIPhones() {
        val (switcher, _) = start(PORTRAIT)
        assertEquals(listOf<String?>("123", "emoji", "space", "enter_key"), bottomRow(switcher))
        val space = switcher.keyboard!!.getKey(' '.code)!!
        assertTrue(space.width + space.horizontalGap > 0.48f * switcher.keyboard!!.mOccupiedWidth)
        // what sat on the comma key is on the emoji key
        assertTrue(switcher.keyboard!!.getKey(KeyCode.EMOJI)!!.popupKeys!!.any { it.mCode == KeyCode.SETTINGS })
        switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS, 0, null)
        assertEquals(listOf<String?>("ABC", "emoji", "space", "enter_key"), bottomRow(switcher))
    }

    @Test fun mailAndAddressFieldsShowTheirCharacters() {
        for ((type, expected) in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to listOf("123", "emoji", "space", "@", ".", "enter_key"),
            InputType.TYPE_TEXT_VARIATION_URI to listOf("123", ".", "/", "space", ".com", "enter_key"),
        )) {
            val (switcher, _) = start(PORTRAIT, InputType.TYPE_CLASS_TEXT or type)
            assertEquals(expected, bottomRow(switcher))
        }
    }

    @Test fun shiftAndDeleteAreDrawnLikeOnTheIPhoneButTouchStaysGapless() {
        val (switcher, _) = start(PORTRAIT)
        val keyboard = switcher.keyboard!!
        val letter = keyboard.getKey('y'.code)!!
        for (code in listOf(KeyCode.SHIFT, KeyCode.DELETE))
            assertEquals(1.35f, keyboard.getKey(code)!!.width.toFloat() / letter.width, 0.07f)
        assertTrue(keyboard.getKey(KeyCode.SHIFT)!!.hitBox.right >= letter.hitBox.left)
        assertTrue(keyboard.getKey(KeyCode.DELETE)!!.hitBox.left <= keyboard.getKey('m'.code)!!.hitBox.right)
    }

    private fun detector(switcher: KeyboardSwitcher) = KeyDetector().apply { setKeyboard(switcher.keyboard!!, 0f, 0f) }

    @Test fun everyTouchOnAPortraitKeyboardHitsAKey() {
        for (size in listOf("w360dp-h780dp", "w412dp-h915dp", "w448dp-h997dp")) {
            val (switcher, _) = start(PORTRAIT.replace("w412dp-h915dp", size))
            for (page in listOf("letters", "symbols")) {
                val keyboard = switcher.keyboard!!
                val detector = detector(switcher)
                for (y in 0 until keyboard.mOccupiedHeight) for (x in 0 until keyboard.mOccupiedWidth step 3)
                    assertNotNull(detector.detectHitKey(x, y), "$size, $page: nothing at $x, $y")
                assertNotNull(detector.detectHitKey(keyboard.mOccupiedWidth - 1, keyboard.mOccupiedHeight - 1))
                // outside of the keyboard, where a finger lets go of a key without typing it
                assertNull(detector.detectHitKey(100, -1))
                assertNull(detector.detectHitKey(100, keyboard.mOccupiedHeight))
                switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS, 0, null)
            }
        }
    }

    @Test fun inLandscapeOnlyHalfAKeyBesideTheKeysReacts() {
        val (switcher, _) = start(LANDSCAPE)
        val keyboard = switcher.keyboard!!
        val detector = detector(switcher)
        val q = keyboard.getKey('q'.code)!!.hitBox
        val p = keyboard.getKey('p'.code)!!.hitBox
        val half = keyboard.mMostCommonKeyWidth / 2
        assertTrue(q.left > half, "there is room beside the keys")
        assertEquals('q'.code, detector.detectHitKey(q.left - half + 1, q.centerY())?.code)
        assertEquals('p'.code, detector.detectHitKey(p.right + half - 2, p.centerY())?.code)
        assertNull(detector.detectHitKey(q.left - half - 2, q.centerY()))
        assertNull(detector.detectHitKey(p.right + half + 2, p.centerY()))
        for (y in 0 until keyboard.mOccupiedHeight) for (x in q.left until p.right step 3)
            assertNotNull(detector.detectHitKey(x, y), "nothing at $x, $y")
    }

    @Test fun lettersTakeTouchesALittleFurtherLeftInPortraitOnly() {
        val (switcher, _) = start(PORTRAIT)
        val near = (switcher.keyboard!!.mMostCommonKeyWidth * TouchAreas.LETTERS_LEFT / 2).toInt()
        fun leftOf(key: Int, y: Int? = null) = switcher.keyboard!!.getKey(key)!!.hitBox
            .let { detector(switcher).detectHitKey(it.left - near, y ?: it.centerY())?.code }
        assertEquals('d'.code, leftOf('d'.code))
        assertEquals('n'.code, leftOf('n'.code))
        assertEquals(KeyCode.DELETE, leftOf(KeyCode.DELETE))
        assertEquals(KeyCode.EMOJI, leftOf(' '.code), "the row of the space bar stays as drawn")
        switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS, 0, null)
        assertEquals('1'.code, leftOf('2'.code), "digits stay as drawn")
        val (landscape, _) = start(LANDSCAPE)
        val d = landscape.keyboard!!.getKey('d'.code)!!.hitBox
        assertEquals('s'.code, detector(landscape).detectHitKey(d.left - near, d.centerY())?.code)
    }

    /** a low keyboard in portrait has the proportions of one in landscape, but thumbs land as in portrait */
    @Test fun lettersTakeTouchesFurtherLeftAtEveryHeightInPortrait() {
        val prefs = RuntimeEnvironment.getApplication().prefs()
        val keys = listOf("_false_false", "_true_false").map { Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX + it }
        try {
            for (height in listOf(0.3f, 0.5f, 1.5f)) {
                prefs.edit(commit = true) { keys.forEach { putFloat(it, height) } }
                for ((qualifiers, expected) in listOf(PORTRAIT to 'd', LANDSCAPE to 's')) {
                    val (switcher, _) = start(qualifiers)
                    val keyboard = switcher.keyboard!!
                    val near = (keyboard.mMostCommonKeyWidth * TouchAreas.LETTERS_LEFT / 2).toInt()
                    val d = keyboard.getKey('d'.code)!!.hitBox
                    assertEquals(expected.code, detector(switcher).detectHitKey(d.left - near, d.centerY())?.code,
                        "$qualifiers at $height, ${keyboard.mOccupiedWidth} x ${keyboard.mOccupiedHeight}")
                }
            }
        } finally { // the preferences outlive a test
            prefs.edit(commit = true) { keys.forEach { remove(it) } }
        }
    }

    /** sizes in dp hold on every phone; reasons in docs/development/layout-decision.md */
    @Test fun rowsAreHighEnoughOnSmallAndLargePhones() {
        fun rowInDp(qualifiers: String): Float {
            val (switcher, view) = start(qualifiers)
            return switcher.keyboard!!.mMostCommonKeyHeight / view.resources.displayMetrics.density
        }
        for (size in listOf("w360dp-h780dp", "w412dp-h915dp", "w448dp-h997dp"))
            assertTrue(rowInDp(PORTRAIT.replace("w412dp-h915dp", size)) in 47.5f..62f, size)
        for (size in listOf("w780dp-h360dp", "w915dp-h412dp", "w997dp-h448dp"))
            assertTrue(rowInDp(LANDSCAPE.replace("w915dp-h412dp", size)) in 35f..45f, size)
    }

    /** Dvorak brings two letters of its own into the bottom row */
    @Test fun twoLetterBottomRowsKeepTheirSidesInEveryField() {
        for ((type, expected) in listOf(
            InputType.TYPE_TEXT_VARIATION_NORMAL to listOf("123", "emoji", "q", "space", "z", "enter_key"),
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to listOf("123", "emoji", "q", "space", "@", "z", "enter_key"),
            InputType.TYPE_TEXT_VARIATION_URI to listOf("123", ".", "q", "space", "z", ".com", "enter_key"),
        )) {
            val (switcher, _) = start(PORTRAIT, InputType.TYPE_CLASS_TEXT or type, "dvorak")
            assertEquals(expected, bottomRow(switcher))
        }
    }

    @Test fun symbolPagesAreTheIPhones() {
        val (switcher, _) = start(PORTRAIT)
        fun row(of: Char) = switcher.keyboard!!.sortedKeys.filter { !it.isSpacer }.let { keys ->
            val y = keys.first { it.code == of.code }.y
            keys.filter { it.y == y && it.code > ' '.code }.sortedBy { it.x }.joinToString("") { it.label!! }
        }
        // holding a letter still gives the symbols it gave before
        assertTrue(switcher.keyboard!!.getKey('a'.code)!!.popupKeys!!.any { it.mCode == '@'.code })
        switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS, 0, null)
        assertEquals("1234567890", row('1'))
        assertEquals("-/:;()€&@\"", row('-'))
        assertEquals(".,?!'", row('?'))
        switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS_SHIFTED, 0, null)
        assertEquals("[]{}#%^*+=", row('['))
        assertEquals("_\\|~<>$£¥·", row('_'))
        assertEquals(".,?!'", row('?'))
    }

    @Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class, ShadowInputMethodService::class,
        ShadowDictionaryFacilitatorImpl::class, ShadowBinaryDictionaryUtils::class])
    @Test fun drawClipboard() {
        assumeTrue(!System.getenv("CADMUS_PICTURES").isNullOrEmpty())
        val (switcher, view) = start(PORTRAIT)
        switcher.setClipboardKeyboard(); draw(view, "clipboard-light")
    }

    /** the pending space, several copied texts and the sortable pinned clips */
    @Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class, ShadowInputMethodService::class,
        ShadowDictionaryFacilitatorImpl::class, ShadowBinaryDictionaryUtils::class, ShadowBinaryDictionary::class])
    @Test fun drawPickedViews() {
        assumeTrue(!System.getenv("CADMUS_PICTURES").isNullOrEmpty())
        for ((theme, light) in listOf("light" to PORTRAIT, "dark" to PORTRAIT.replace("notnight", "night")))
            for (language in listOf("de", "en")) {
                val (switcher, view) = start(light.replaceFirst("de-", "$language-"))
                switcher.mainKeyboardView!!.setSpacePending(true)
                draw(view, "pending-space-$language-$theme")
                switcher.mainKeyboardView!!.setSpacePending(false)

                val clipboard = lastIme.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                for (text in listOf("https://example.org/termine", "+49 000 0000000", "Beispielstraße 12, 12345 Musterstadt")) {
                    SystemClock.setCurrentTimeMillis(System.currentTimeMillis())
                    clipboard.setPrimaryClip(ClipData.newPlainText("", text))
                    shadowOf(Looper.getMainLooper()).idle()
                    Thread.sleep(5)
                }
                val strip = view.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)
                val clips = assertNotNull(lastIme.clipboardHistoryManager.getClipboardSuggestionView(null, strip))
                strip.setExternalSuggestionView(clips, false, false)
                drawPart(strip, 44, "several-clips-$language-$theme")

                val dao = ClipboardDao.getInstance(lastIme)!!
                for ((i, text) in listOf("Viele Grüße und bis bald", "name@example.org").withIndex())
                    dao.addClip(System.currentTimeMillis() + i + 1, true, text)
                switcher.setClipboardKeyboard()
                val history = assertNotNull(find(view, ClipboardHistoryView::class.java))
                drawPart(history, 300, "pinned-order-$language-$theme")
            }
    }

    /** the emoji and clipboard pages have their own bottom rows, without comma or period as well */
    @Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class, ShadowInputMethodService::class,
        ShadowDictionaryFacilitatorImpl::class, ShadowBinaryDictionaryUtils::class, ShadowBinaryDictionary::class])
    @Test fun emojiAndClipboardPagesHaveTheirOwnBottomRow() {
        val (switcher, view) = start(PORTRAIT)
        // the pages are built only when first shown, find them by their class
        fun find(at: View, type: Class<*>): View? = if (type.isInstance(at)) at
            else (at as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { find(group.getChildAt(it), type) } }
        fun codes(page: Class<*>) = find(view, page)!!.findViewById<MainKeyboardView>(R.id.bottom_row_keyboard).keyboard!!
            .sortedKeys.filter { !it.isSpacer }.map { it.code }
        switcher.setClipboardKeyboard()
        val clipboard = codes(ClipboardHistoryView::class.java)
        switcher.setEmojiKeyboard()
        val emoji = codes(EmojiPalettesView::class.java)
        for (row in listOf(clipboard, emoji)) {
            assertTrue(KeyCode.ALPHA in row && ' '.code in row && KeyCode.DELETE in row, "$row")
            assertTrue(','.code !in row && '.'.code !in row, "$row")
        }
    }

    @Test fun drawAll() {
        assumeTrue(!System.getenv("CADMUS_PICTURES").isNullOrEmpty())
        for ((name, qualifiers) in listOf("light" to PORTRAIT, "dark" to PORTRAIT.replace("notnight", "night"), "landscape" to LANDSCAPE)) {
            val (switcher, view) = start(qualifiers)
            draw(view, "letters-$name")
            switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS, 0, null); draw(view, "symbols-$name")
            switcher.toggleLayout(LayoutDirective.Utility.SYMBOLS_SHIFTED, 0, null); draw(view, "more-symbols-$name")
            switcher.toggleLayout(LayoutDirective.Utility.NUMPAD, 0, null); draw(view, "numpad-$name")
            for ((field, variation) in listOf("mail" to InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                "address" to InputType.TYPE_TEXT_VARIATION_URI)) {
                val (_, fieldView) = start(qualifiers, InputType.TYPE_CLASS_TEXT or variation)
                draw(fieldView, "$field-$name")
            }
        }
    }

    /** clipboard, emoji page, filled strip and introduction, also landscape and with 200 % font */
    @Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class, ShadowInputMethodService::class,
        ShadowDictionaryFacilitatorImpl::class, ShadowBinaryDictionaryUtils::class, ShadowBinaryDictionary::class])
    @Test fun drawViews() {
        assumeTrue(!System.getenv("CADMUS_PICTURES").isNullOrEmpty())
        val gestures = JniUtils.sHaveGestureLib
        JniUtils.sHaveGestureLib = true // the introduction has a step for swiping
        for ((name, qualifiers, font) in listOf(Triple("light", PORTRAIT, 1f), Triple("dark", PORTRAIT.replace("notnight", "night"), 1f),
            Triple("landscape", LANDSCAPE, 1f), Triple("large", PORTRAIT, 2f))) {
            RuntimeEnvironment.setFontScale(font)
            val (switcher, view) = start(qualifiers, InputType.TYPE_CLASS_TEXT, strip = true)
            fillClipboard()
            val screen = onScreen(view)
            val words = listOf("Donaudampfschifffahrt", "Donnerstag", "Donner").mapIndexed { i, word ->
                SuggestedWordInfo(CompletionInfo(i.toLong(), i, word)) }
            (find(view, SuggestionStripView::class.java) as SuggestionStripView).setSuggestions(SuggestedWords(words,
                null, null, false, false, false, InputStyle.TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER))
            fun shoot(what: String) { shadowOf(Looper.getMainLooper()).idle(); draw(screen, "$what-$name", true) }
            shoot("strip")
            switcher.toggleLayout(LayoutDirective.Utility.NUMPAD, 0, null); shoot("numpad2")
            switcher.setEmojiKeyboard(); shoot("emoji")
            switcher.setClipboardKeyboard(); shoot("clips")
            drawTour(qualifiers, name)
            ClipboardDao.getInstance(RuntimeEnvironment.getApplication())!!.let { dao ->
                dao.listener = null // the window of this round is done with
                dao.clear()
            }
        }
        RuntimeEnvironment.setFontScale(1f)
        JniUtils.sHaveGestureLib = gestures
    }

    /** puts the input view at the bottom of a window as large as the screen, as the service does */
    private fun onScreen(view: View): View {
        val controller = Robolectric.buildActivity(Activity::class.java)
        controller.get().setTheme(android.R.style.Theme_Material_Light_NoActionBar)
        val activity = controller.setup().get()
        activity.setContentView(view, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        shadowOf(Looper.getMainLooper()).idle()
        return activity.window.decorView
    }

    @Test fun theStepCounterOfTheIntroductionStaysOnOneLineInLargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        try {
            val (_, view) = start(PORTRAIT, InputType.TYPE_CLASS_TEXT, strip = true)
            val screen = onScreen(view)
            // whoever saw the introduction of 0.6.0 is told what is new and where the settings went
            assertEquals(listOf(Tour.Step.NEWS, Tour.Step.TOOLBAR), Tour.steps(Settings.getInstance().current, 1))
            val metrics = view.resources.displayMetrics
            fun layOut() {
                shadowOf(Looper.getMainLooper()).idle()
                screen.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY))
                screen.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
            }
            layOut()
            Tour.isRequested = true
            Tour.onKeyboardOpened(view as ViewGroup, false)
            layOut()
            val counter = texts(view.findViewById(R.id.cadmus_tour)).single { it.text.startsWith("1 von ") }
            assertEquals(1, counter.lineCount)
        } finally {
            Tour.isRequested = false
            RuntimeEnvironment.setFontScale(1f)
        }
    }

    /** address fields have a point where the emoji key is, so the step about that key waits */
    @Test fun theStepAboutTheEmojiKeyWaitsForAFieldThatHasIt() {
        val prefs = RuntimeEnvironment.getApplication().prefs()
        try {
            prefs.edit(commit = true) { remove(Tour.PREF_SEEN) } // new: all but the last one
            assertEquals(listOf("1 von 3", "2 von 3", "3 von 3"), clickThroughTour(InputType.TYPE_TEXT_VARIATION_URI).map { it.first })
            assertEquals(2, prefs.getInt(Tour.PREF_SEEN, 0))
            assertEquals(listOf("1 von 1"), clickThroughTour(InputType.TYPE_TEXT_VARIATION_NORMAL).map { it.first })
            assertEquals(3, prefs.getInt(Tour.PREF_SEEN, 0))
        } finally { // the preferences outlive a test
            prefs.edit(commit = true) { remove(Tour.PREF_SEEN) }
        }
    }

    @Test fun whatIsNewIsToldOnceAfterAnUpdateAndNeverAfterAFirstInstall() {
        val prefs = RuntimeEnvironment.getApplication().prefs()
        val news = "Neu seit dem Update"
        val settings = "Zwischenablage und Einstellungen"
        fun titles(variation: Int = InputType.TYPE_TEXT_VARIATION_NORMAL) = clickThroughTour(variation).map { it.second }
        fun updated() = prefs.edit(commit = true) { putInt(Tour.PREF_SEEN, 1) } // saw the introduction of 0.6.0
        try {
            prefs.edit(commit = true) { remove(Tour.PREF_SEEN) } // a first install
            val first = titles()
            assertTrue(first.size in 1..5 && news !in first, "$first")
            assertEquals(emptyList(), titles())

            updated()
            assertEquals(listOf(news, settings), titles())
            assertEquals(emptyList(), titles())

            updated() // and an address field comes first
            assertEquals(listOf(news), titles(InputType.TYPE_TEXT_VARIATION_URI))
            assertEquals(emptyList(), titles(InputType.TYPE_TEXT_VARIATION_URI))
            assertEquals(listOf(settings), titles())
            assertEquals(emptyList(), titles())

            updated() // and help is opened before anything was told
            Tour.isRequested = true
            val help = titles()
            assertTrue(help.size in 1..5 && news !in help, "$help")
            Tour.isRequested = false
            assertEquals(listOf(news, settings), titles())
        } finally {
            Tour.isRequested = false
            prefs.edit(commit = true) { remove(Tour.PREF_SEEN) }
        }
    }

    @Test fun noCopiedTextsArePromisedWithoutASuggestionStrip() {
        val prefs = RuntimeEnvironment.getApplication().prefs()
        try {
            for (mode in ToolbarMode.entries) {
                prefs.edit(commit = true) { putString(Settings.PREF_TOOLBAR_MODE, mode.name) }
                start(PORTRAIT, InputType.TYPE_CLASS_TEXT)
                val hasStrip = mode == ToolbarMode.EXPANDABLE || mode == ToolbarMode.SUGGESTION_STRIP
                assertEquals(hasStrip, Tour.hasClipRow(Settings.getValues()), mode.name)
            }
        } finally {
            prefs.edit(commit = true) { remove(Settings.PREF_TOOLBAR_MODE) }
        }
    }

    @Test fun theStepAboutHoldingShowsASuggestionWithItsBinAndPutsTheRowBack() {
        val (_, view) = start(PORTRAIT, InputType.TYPE_CLASS_TEXT, strip = true)
        val screen = onScreen(view)
        val strip = find(view, SuggestionStripView::class.java) as SuggestionStripView
        fun words(vararg words: String) = SuggestedWords(words.mapIndexed { i, word -> SuggestedWordInfo(CompletionInfo(i.toLong(), i, word)) },
            null, null, false, false, false, InputStyle.TYPING, SuggestedWords.NOT_A_SEQUENCE_NUMBER)
        fun row() = texts(view.findViewById(R.id.suggestions_strip)).filter { it.text.isNotEmpty() }
        fun shown() = row().map { it.text.toString() }.sorted()
        fun binAt() = row().filter { it.compoundDrawables[0] != null }.map { it.text.toString() }
        fun layOut() = layOut(screen, view)
        fun tourTo(title: String) {
            Tour.isRequested = true
            Tour.onKeyboardOpened(view as ViewGroup, false)
            layOut()
            while (texts(view.findViewById(R.id.cadmus_tour)).first().text.toString() != title) next(view)
            layOut()
        }
        strip.setSuggestions(words("Donner", "Donnerstag"))
        layOut()
        val before = shown()
        try {
            tourTo("Halten kann mehr")
            assertEquals(listOf("Halle", "Hals", "hallo"), shown())
            assertEquals(listOf("hallo"), binAt())
            // what the keyboard finds meanwhile waits for the end of the step
            strip.setSuggestions(words("Tag", "Tage"))
            assertEquals(listOf("Halle", "Hals", "hallo"), shown())
            next(view)
            layOut()
            assertEquals(listOf("Tage"), shown()) // the first counts as typed
            assertEquals(emptyList(), binAt())
            endTour(view)
            // closing the keyboard in the middle of the step puts the row back as well
            strip.setSuggestions(words("Donner", "Donnerstag"))
            tourTo("Halten kann mehr")
            Tour.close(view as ViewGroup)
            layOut()
            assertEquals(before, shown())
            assertEquals(emptyList(), binAt())
        } finally {
            endTour(view)
        }
    }

    /** clicks to the end, as the tour remembers its step when the keyboard closes */
    private fun endTour(view: View) {
        Tour.isRequested = true
        Tour.onKeyboardOpened(view as ViewGroup, false)
        shadowOf(Looper.getMainLooper()).idle()
        while (Tour.isShown(view)) texts(view.findViewById(R.id.cadmus_tour))
            .first { it is Button && it.text.toString() in listOf("Weiter", "Fertig") }.performClick()
        Tour.isRequested = false
    }

    private fun layOut(screen: View, view: View) {
        val metrics = view.resources.displayMetrics
        shadowOf(Looper.getMainLooper()).idle()
        screen.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY))
        screen.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun next(view: View) = texts(view.findViewById(R.id.cadmus_tour)).first { it is Button && it.text.toString() == "Weiter" }.performClick()

    @Test fun theCardOfTheIntroductionFitsSmallScreensInLargeFont() {
        RuntimeEnvironment.setFontScale(2f)
        try {
            for (size in listOf("w360dp-h640dp", "w320dp-h568dp")) {
                val (_, view) = start("de-$size-port-notnight-xhdpi", InputType.TYPE_CLASS_TEXT, strip = true)
                val screen = onScreen(view)
                layOut(screen, view)
                Tour.isRequested = true
                Tour.onKeyboardOpened(view as ViewGroup, false)
                layOut(screen, view)
                while (Tour.isShown(view)) {
                    val tour = view.findViewById<ViewGroup>(R.id.cadmus_tour)
                    val card = tour.getChildAt(0)
                    val title = texts(tour).first().text
                    assertTrue(card.top + card.translationY >= 0, "$title is cut off at the top of $size")
                    val button = texts(tour).first { it is Button && it.text.toString() in listOf("Weiter", "Fertig") }
                    assertTrue(button.height > 0 && boundsBottom(button, card) <= card.height, "$title has no button on $size")
                    assertEquals(1, (button as Button).lineCount, "the button of $title breaks apart on $size")
                    draw(screen, "small-$size-$title", true)
                    button.performClick()
                    layOut(screen, view)
                }
            }
        } finally {
            Tour.isRequested = false
            RuntimeEnvironment.setFontScale(1f)
        }
    }

    private fun boundsBottom(view: View, ancestor: View): Int {
        var at = view
        var bottom = view.height
        while (at !== ancestor) {
            bottom += at.top
            at = at.parent as View
        }
        return bottom
    }

    /** opens a text field of [variation], clicks through what is shown and returns counter and title of each step */
    private fun clickThroughTour(variation: Int): List<Pair<String, String>> {
        val (_, view) = start(PORTRAIT, InputType.TYPE_CLASS_TEXT or variation, strip = true)
        val screen = onScreen(view)
        val metrics = view.resources.displayMetrics
        fun layOut() {
            shadowOf(Looper.getMainLooper()).idle()
            screen.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY))
            screen.layout(0, 0, metrics.widthPixels, metrics.heightPixels)
        }
        layOut()
        Tour.onKeyboardOpened(view as ViewGroup, false)
        layOut()
        val steps = mutableListOf<Pair<String, String>>()
        while (Tour.isShown(view)) {
            val texts = texts(view.findViewById(R.id.cadmus_tour))
            val counter = texts.first { it.text.matches(Regex("\\d+ von \\d+")) }
            steps.add(counter.text.toString() to texts.first().text.toString())
            texts.first { it is Button && it.text.toString() in listOf("Weiter", "Fertig") }.performClick()
            layOut()
        }
        return steps
    }

    private fun texts(at: View): List<TextView> = if (at is TextView) listOf(at)
        else (at as? ViewGroup)?.let { group -> (0 until group.childCount).flatMap { texts(group.getChildAt(it)) } }.orEmpty()

    private fun fillClipboard() {
        val context = RuntimeEnvironment.getApplication()
        val dao = ClipboardDao.getInstance(context)!!
        val now = System.currentTimeMillis()
        dao.addClip(now - 40_000, true, "Angeheftet: DE00 0000 0000 0000 0000 00")
        dao.addClip(now - 30_000, false, "Ein sehr langer kopierter Text. ".repeat(12_000))
        dao.addClip(now - 20_000, false, "Treffen am Freitag um 18 Uhr, https://example.org/ort")
        File(context.filesDir, "clipboard").mkdirs()
        val picture = Bitmap.createBitmap(600, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(0xff3377bb.toInt()) }
        File(context.filesDir, "clipboard/bild.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        dao.insertNewEntry(now - 10_000, false, null, "bild.png", listOf("image/png"), context)
    }

    /** one picture per step of the introduction, on a screen as tall as the phone */
    private fun drawTour(qualifiers: String, name: String) {
        val (_, view) = start(qualifiers, InputType.TYPE_CLASS_TEXT, strip = true)
        val screen = onScreen(view)
        val looper = shadowOf(Looper.getMainLooper())
        Tour.isRequested = true
        Tour.onKeyboardOpened(view as ViewGroup, false)
        looper.idle()
        for (step in 1..Tour.Step.entries.size) {
            if (!Tour.isShown(view)) break
            looper.idle()
            draw(screen, "tour$step-$name", true)
            val buttons = find(view.findViewById(R.id.cadmus_tour), LinearLayout::class.java)!!
            fun press(at: View): Boolean = if (at is Button && at.text.toString() in listOf("Weiter", "Fertig")) at.performClick()
                else at is ViewGroup && (0 until at.childCount).any { press(at.getChildAt(it)) }
            assertTrue(press(buttons))
            looper.idle()
        }
        Tour.close(view)
        Tour.isRequested = false
        val prefs = RuntimeEnvironment.getApplication().prefs()
        prefs.edit(commit = true) { putInt(Tour.PREF_SEEN, 1) } // after an update from 0.6.0
        Tour.onKeyboardOpened(view, false)
        looper.idle()
        draw(screen, "news-$name", true)
        Tour.close(view)
        prefs.edit(commit = true) { remove(Tour.PREF_SEEN) }
    }

    /** the first page of the setup: welcome-light.png and welcome-dark.png are setup_welcome_image.png
     * in res/drawable-nodpi and res/drawable-night-nodpi; 375 dp at hdpi make them 563 pixels wide */
    @Test fun drawWelcome() {
        assumeTrue(!System.getenv("CADMUS_PICTURES").isNullOrEmpty())
        val prefs = RuntimeEnvironment.getApplication().prefs()
        // here the languages have no names; this is what the space bar writes where the names don't fit
        prefs.edit(commit = true) { putString(Settings.PREF_SPACE_BAR_TEXT, "DE - EN") }
        try {
            for ((name, night) in listOf("light" to "notnight", "dark" to "night")) {
                val (switcher, view) = start("en-w375dp-h812dp-port-$night-hdpi")
                assertEquals(listOf<String?>("123", "emoji", "space", "enter_key"), bottomRow(switcher))
                draw(view, "welcome-$name")
            }
        } finally { // the preferences outlive a test
            prefs.edit(commit = true) { remove(Settings.PREF_SPACE_BAR_TEXT) }
        }
    }

    private companion object {
        const val PORTRAIT = "de-w412dp-h915dp-port-notnight-420dpi"
        const val LANDSCAPE = "de-w915dp-h412dp-land-notnight-420dpi"
    }
}

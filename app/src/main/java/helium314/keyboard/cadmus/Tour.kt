// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardActionListener.SwipeAction
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.suggestions.SuggestionStripView
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.dpToPx
import helium314.keyboard.latin.utils.prefs

/**
 * Shows once, on the keyboard itself, what it can do: at most five steps, each at its keys, the rest dimmed.
 * Help opens it again. A step added later gets the next number as [Step.since], then an update shows only that one.
 * A step with [Step.isUpdateOnly] is not part of the first tour, which stays at five steps: it tells whoever has
 * seen an older one, once.
 */
object Tour {
    const val PREF_SEEN = "cadmus_tour_seen"

    enum class Step(val since: Int, @StringRes val title: Int, @StringRes val text: Int, val isUpdateOnly: Boolean = false) {
        SWIPE(1, R.string.cadmus_tour_swipe, R.string.cadmus_tour_swipe_text),
        CURSOR(1, R.string.cadmus_tour_cursor, R.string.cadmus_tour_cursor_text),
        HOLD(1, R.string.cadmus_tour_hold, R.string.cadmus_tour_hold_text),
        CAPITAL(1, R.string.cadmus_tour_capital, R.string.cadmus_tour_capital_text),
        NEWS(2, R.string.cadmus_tour_news, R.string.cadmus_tour_news_space, isUpdateOnly = true),
        // the highest number: while it is held back, everything below it counts as seen
        TOOLBAR(3, R.string.cadmus_tour_toolbar, R.string.cadmus_tour_toolbar_text),
    }

    /** opened from the settings: all steps, seen before or not */
    @JvmField var isRequested = false
    private var stepAt = 0 // the keyboard may close on the way

    /** the new steps whose feature is switched on; [all] is the first tour, seen before or not */
    fun steps(settings: SettingsValues, seen: Int, all: Boolean = false) = Step.entries.filter {
        (if (it.isUpdateOnly) !all && seen in 1 until it.since else all || it.since > seen) && when (it) {
        Step.SWIPE -> settings.mGestureInputEnabled
        Step.CURSOR -> settings.mSpaceSwipeHorizontal == SwipeAction.MOVE_CURSOR
        Step.HOLD -> settings.mDeleteHoldWords
        Step.CAPITAL -> settings.mFlickUpCapital
        Step.NEWS -> hasPendingSpace(settings) || hasClipRow(settings)
        Step.TOOLBAR -> settings.mToolbarMode == ToolbarMode.EXPANDABLE
        }
    }

    internal fun hasPendingSpace(settings: SettingsValues) = settings.mAutospaceAfterSuggestion
        || settings.mAutospaceAfterPunctuation || settings.mGestureInputEnabled && settings.mAutospaceAfterGestureTyping

    internal fun hasClipRow(settings: SettingsValues) = settings.mSuggestClipboardContent && settings.mClipboardHistoryEnabled
        && !settings.mSuggestionStripHiddenPerUserSettings // no strip, or one with buttons only

    fun isShown(inputView: View?) = inputView?.findViewById<View>(R.id.cadmus_tour) != null

    /** The keyboard was opened. Shows the tour if there is something new, room for it and an ordinary text field. */
    @JvmStatic
    fun onKeyboardOpened(inputView: ViewGroup?, isFullscreen: Boolean) {
        if (inputView == null || isShown(inputView)) return
        val settings = Settings.getValues()
        val prefs = inputView.context.prefs()
        val seenBefore = prefs.getInt(PREF_SEEN, 0)
        val steps = steps(settings, seenBefore, isRequested)
        // help shows the first tour only, so news not told yet stay new
        val keepsNews = isRequested && steps(settings, seenBefore).any { it.isUpdateOnly }
        val attributes = settings.mInputAttributes
        val isPortrait = inputView.resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        if (steps.isEmpty() || isFullscreen || !isPortrait || settings.mIncognitoModeEnabled
            || attributes.mIsPasswordField || attributes.mInputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return
        inputView.post { // the keys have their places now
            val keyboardView = inputView.findViewById<MainKeyboardView>(R.id.keyboard_view)
            if (isShown(inputView) || keyboardView?.isShown != true || findKey(keyboardView, 'a'.code) == null) return@post
            // the last step is about the emoji key, which address fields and a setting take away
            val hasEmojiKey = findKey(keyboardView, KeyCode.EMOJI) != null
            val shown = steps.filter { it != Step.TOOLBAR || hasEmojiKey }
            if (shown.isEmpty()) return@post
            // a step held back stays new and comes in the next field that has its key
            val seen = if (shown.size < steps.size) Step.TOOLBAR.since - 1 else Step.TOOLBAR.since
            inputView.addView(TourView(inputView.context, inputView, shown, stepAt.coerceIn(shown.indices), { stepAt = it }) {
                stepAt = 0
                isRequested = false
                if (!keepsNews) prefs.edit { putInt(PREF_SEEN, seen) }
                close(inputView)
            })
        }
    }

    /** The keyboard was closed. The tour goes on at the same step next time. */
    @JvmStatic
    fun close(inputView: ViewGroup?) {
        inputView?.removeView(inputView.findViewById(R.id.cadmus_tour) ?: return)
    }

    internal fun findKey(keyboardView: MainKeyboardView, code: Int): Key? =
        keyboardView.keyboard?.let { it.getKey(code) ?: it.getKey(Character.toUpperCase(code)) }
}

@SuppressLint("ViewConstructor") // only made here
private class TourView(
    context: Context,
    private val inputView: ViewGroup,
    private val steps: List<Tour.Step>,
    private var at: Int,
    private val onStep: (Int) -> Unit,
    private val onDone: () -> Unit,
) : FrameLayout(context) {
    private val keyboardView = inputView.findViewById<MainKeyboardView>(R.id.keyboard_view)
    private val strip = inputView.findViewById<View>(R.id.strip_container)
    private val colors = Settings.getValues().mColors
    private val accent = colors.get(ColorType.ACTION_KEY_BACKGROUND)
    private val textColor = colors.get(ColorType.KEY_TEXT)
    private val density = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accent
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val holes = Path()
    private val trail = Path()
    private val counter = text(14f)
    private val title = text(18f).apply { typeface = Typeface.DEFAULT_BOLD }
    private val body = text(16f)
    private val skip = button(R.string.cadmus_tour_skip, 0, readableOn(colors.get(ColorType.MAIN_BACKGROUND), accent, textColor)) { onDone() }
    private val next = button(R.string.cadmus_tour_next, accent, readableOn(accent, colors.get(ColorType.ACTION_KEY_ICON))) {
        if (at == steps.lastIndex) onDone() else show(at + 1)
    }
    private val card = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(colors.get(ColorType.MAIN_BACKGROUND), 20)
        setPadding(dp(16), dp(16), dp(12), dp(8))
        addView(title)
        // the text scrolls where the card would not fit otherwise: small screens with large font
        addView(ScrollView(context).apply { isScrollbarFadingEnabled = false; addView(body) },
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, 1f).apply { topMargin = dp(4); bottomMargin = dp(6) })
        // beside two buttons in large font the counter would break apart
        val stacked = resources.configuration.fontScale > 1.3f
        if (stacked) addView(counter)
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
            if (!stacked) addView(counter, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            // under each other where a label would break apart; the margins and paddings around the row take 52 dp
            val wanted = listOf(skip, next).sumOf { it.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED); it.measuredWidth }
            if (stacked && wanted > resources.displayMetrics.widthPixels - dp(52)) orientation = LinearLayout.VERTICAL
            listOf(skip, next).forEach { addView(it, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)) }
        }, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    init {
        id = R.id.cadmus_tour
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        setWillNotDraw(false)
        isClickable = true // nothing below gets the touches
        ViewCompat.setAccessibilityHeading(title, true)
        ViewCompat.setAccessibilityLiveRegion(card, ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE)
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            .apply { leftMargin = dp(12); rightMargin = dp(12) })
        show(at)
    }

    private fun show(step: Int) {
        at = step
        onStep(step)
        showExample()
        title.setText(steps[at].title)
        body.text = when (steps[at]) {
            Tour.Step.SWIPE -> context.getString(steps[at].text, context.getString(R.string.cadmus_tour_word))
            Tour.Step.TOOLBAR -> context.getString(if (Settings.getValues().mToolbarTwoRows) R.string.cadmus_tour_two_rows_text else steps[at].text)
            Tour.Step.NEWS -> Settings.getValues().let { settings -> listOfNotNull(
                context.getString(steps[at].text).takeIf { Tour.hasPendingSpace(settings) },
                context.getString(R.string.cadmus_tour_news_clips).takeIf { Tour.hasClipRow(settings) },
            ).joinToString("\n\n") }
            else -> context.getString(steps[at].text)
        }
        counter.text = context.getString(R.string.cadmus_tour_count, at + 1, steps.size)
        skip.isVisible = at < steps.lastIndex
        next.setText(if (at < steps.lastIndex) R.string.cadmus_tour_next else R.string.cadmus_tour_done)
        invalidate()
    }

    /** the step about holding shows a suggestion with its bin in the row above the keys, which is empty otherwise */
    private fun showExample() {
        val row = inputView.findViewById<SuggestionStripView>(R.id.suggestion_strip_view) ?: return
        val settings = Settings.getValues()
        if (steps[at] != Tour.Step.HOLD || !settings.mSuggestionsEnabled || settings.mSuggestionStripHiddenPerUserSettings) row.endExample()
        else resources.getStringArray(R.array.cadmus_tour_examples).let { row.showExample(it[0], it[1], it[2]) }
    }

    override fun onDetachedFromWindow() {
        inputView.findViewById<SuggestionStripView>(R.id.suggestion_strip_view)?.endExample()
        super.onDetachedFromWindow()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val space = height - (if (strip.isShown) boundsOf(strip) else boundsOf(keyboardView)).top.toInt() + dp(10)
        val room = height - space - dp(8)
        if (card.height > room) {
            card.measure(MeasureSpec.makeMeasureSpec(card.width, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(room, MeasureSpec.EXACTLY))
            card.layout(card.left, height - room, card.right, height)
        }
        card.translationY = -space.toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        holes.reset()
        trail.reset()
        val targets = findTargets()
        targets.forEach { holes.addRoundRect(it, dp(9).toFloat(), dp(9).toFloat(), Path.Direction.CW) }
        canvas.save()
        canvas.clipOutPath(holes)
        canvas.drawColor(0x99000000.toInt())
        line.strokeWidth = (if (steps[at] == Tour.Step.SWIPE) 9 else 5) * density
        val onKey = steps[at] == Tour.Step.CURSOR // its arrows lie inside the highlighted space bar
        if (!onKey) canvas.drawPath(trail, line)
        canvas.restore()
        if (onKey) canvas.drawPath(trail, line)
        line.strokeWidth = 3 * density
        canvas.drawPath(holes, line)
    }

    /** the places the step is about; fills [trail] with the way of the finger */
    private fun findTargets(): List<RectF> = when (steps[at]) {
        Tour.Step.SWIPE -> {
            val keys = context.getString(R.string.cadmus_tour_word).mapNotNull { boundsOf(it.code) }
            keys.forEachIndexed { i, key -> if (i == 0) trail.moveTo(key.centerX(), key.centerY()) else trail.lineTo(key.centerX(), key.centerY()) }
            keys.distinct()
        }
        Tour.Step.CURSOR -> listOfNotNull(boundsOf(Constants.CODE_SPACE)?.also { key ->
            arrow(key.left + 12 * density, key.centerY(), -1f, 0f) // inside, the keys beside it stay free
            arrow(key.right - 12 * density, key.centerY(), 1f, 0f)
        })
        Tour.Step.HOLD -> listOfNotNull(boundsOf(KeyCode.DELETE),
            inputView.findViewById<View>(R.id.suggestions_strip)?.takeIf { it.isShown && it.width > 0 }?.let { boundsOf(it) })
        Tour.Step.CAPITAL -> listOfNotNull(boundsOf('a'.code)?.also { key ->
            trail.moveTo(key.centerX(), key.centerY())
            trail.lineTo(key.centerX(), key.top - key.height() * .7f)
            arrow(key.centerX(), key.top - key.height() * .7f, 0f, -1f)
        })
        Tour.Step.NEWS -> Settings.getValues().let { settings ->
            val space = if (Tour.hasPendingSpace(settings)) listOfNotNull(boundsOf(Constants.CODE_SPACE), boundsOf(KeyCode.DELETE))
                else emptyList()
            space + listOfNotNull(strip.takeIf { it.isShown && Tour.hasClipRow(settings) }?.let { boundsOf(it) })
        }
        Tour.Step.TOOLBAR -> listOfNotNull(boundsOf(strip), boundsOf(KeyCode.EMOJI))
    }

    /** a tip at x, y that points to dx, dy */
    private fun arrow(x: Float, y: Float, dx: Float, dy: Float) {
        val size = 9 * density
        trail.moveTo(x - dx * size + dy * size, y - dy * size + dx * size)
        trail.lineTo(x, y)
        trail.lineTo(x - dx * size - dy * size, y - dy * size - dx * size)
    }

    private fun boundsOf(code: Int): RectF? {
        val key = Tour.findKey(keyboardView, code) ?: return null
        val view = boundsOf(keyboardView)
        val left = view.left + keyboardView.paddingLeft + key.drawX
        val top = view.top + keyboardView.paddingTop + key.y
        return RectF(left, top, left + key.drawWidth, top + key.height)
    }

    private fun boundsOf(view: View): RectF {
        val own = IntArray(2).also { getLocationInWindow(it) }
        val other = IntArray(2).also { view.getLocationInWindow(it) }
        val x = (other[0] - own[0]).toFloat()
        val y = (other[1] - own[1]).toFloat()
        return RectF(x, y, x + view.width, y + view.height)
    }

    private fun dp(value: Int) = value.dpToPx(resources)

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    private fun text(size: Float) = TextView(context).apply { textSize = size; setTextColor(textColor) }

    private fun button(@StringRes label: Int, fill: Int, color: Int, onClick: () -> Unit) = Button(context).apply {
        setText(label)
        isAllCaps = false
        textSize = 16f
        stateListAnimator = null
        minHeight = dp(48)
        setPadding(dp(18), 0, dp(18), 0)
        setTextColor(color)
        background = RippleDrawable(ColorStateList.valueOf(textColor and 0x33FFFFFF), rounded(fill, 24), rounded(textColor, 24))
        setOnClickListener { onClick() }
    }
}

/** The first of the [colors] that can be read as text on the [background], else black or white. Themes have icons that can't. */
internal fun readableOn(background: Int, vararg colors: Int): Int {
    fun contrast(color: Int) = ColorUtils.calculateContrast(color or OPAQUE, background or OPAQUE)
    return colors.firstOrNull { contrast(it) >= 4.5 } ?: listOf(Color.BLACK, Color.WHITE).maxBy { contrast(it) }
}

private const val OPAQUE = 0xFF000000.toInt()

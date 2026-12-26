// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import helium314.keyboard.keyboard.KeyboardActionListener.SwipeAction
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.DebugSettings
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey
import kotlinx.coroutines.launch

/** Settings under one heading. The keys are those of the settings container. */
class SettingsSection(@StringRes val title: Int, val keys: List<String>)

/** The pages with nothing but settings, sorted by what the user wants to do. */
enum class SettingsPage(
    @StringRes val title: Int, @StringRes val summary: Int, @DrawableRes val icon: Int,
    val sections: (SharedPreferences) -> List<SettingsSection>
) {
    WRITING(R.string.cadmus_page_writing, R.string.cadmus_page_writing_summary, R.drawable.ic_settings_correction, ::writingSections),
    SWIPING(R.string.cadmus_page_swiping, R.string.cadmus_page_swiping_summary, R.drawable.ic_settings_gesture, ::swipingSections),
    KEYS(R.string.cadmus_page_keys, R.string.cadmus_page_keys_summary, R.drawable.ic_settings_layout, ::keysSections),
    TOOLBAR(R.string.cadmus_page_toolbar, R.string.cadmus_page_toolbar_summary, R.drawable.sym_keyboard_clipboard_rounded, ::toolbarSections),
    EMOJI(R.string.cadmus_page_emoji, R.string.cadmus_page_emoji_summary, R.drawable.sym_keyboard_smiley_rounded, ::emojiSections),
    LOOK(R.string.settings_screen_appearance, R.string.cadmus_page_look_summary, R.drawable.ic_settings_appearance, ::lookSections);

    val route get() = "page_" + name.lowercase()
}

private fun writingSections(prefs: SharedPreferences): List<SettingsSection> {
    val corrects = prefs.getBoolean(Settings.PREF_AUTO_CORRECTION, Defaults.PREF_AUTO_CORRECTION)
    val stripVisible = Settings.readToolbarMode(prefs).let { it == ToolbarMode.SUGGESTION_STRIP || it == ToolbarMode.EXPANDABLE }
    val suggests = stripVisible && prefs.getBoolean(Settings.PREF_SHOW_SUGGESTIONS, Defaults.PREF_SHOW_SUGGESTIONS)
    val swipes = JniUtils.sHaveGestureLib && prefs.getBoolean(Settings.PREF_GESTURE_INPUT, Defaults.PREF_GESTURE_INPUT)
    return listOf(
        SettingsSection(R.string.cadmus_section_correction, listOfNotNull(
            Settings.PREF_AUTO_CORRECTION,
            Settings.PREF_AUTO_CORRECT_CONFIDENCE.takeIf { corrects },
            Settings.PREF_MORE_AUTO_CORRECTION.takeIf { corrects },
            Settings.PREF_AUTOCORRECT_SHORTCUTS.takeIf { corrects },
            Settings.PREF_AUTOCORRECT_CAPITALIZED_SUGGESTION.takeIf { corrects },
            Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT.takeIf { corrects },
            Settings.PREF_AUTO_CAP,
            Settings.PREF_BLOCK_POTENTIALLY_OFFENSIVE,
        )),
        SettingsSection(R.string.settings_category_suggestions, listOfNotNull(
            Settings.PREF_SHOW_SUGGESTIONS.takeIf { stripVisible },
            Settings.PREF_ALWAYS_SHOW_SUGGESTIONS.takeIf { suggests },
            Settings.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT.takeIf {
                suggests && prefs.getBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, Defaults.PREF_ALWAYS_SHOW_SUGGESTIONS) },
            Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER.takeIf { suggests },
            Settings.PREF_BIGRAM_PREDICTIONS,
            Settings.PREF_SUGGEST_EMOJIS.takeIf { suggests || corrects },
            Settings.PREF_SUGGEST_PUNCTUATION,
            Settings.PREF_PUNCTUATION_SUGGESTIONS.takeIf {
                prefs.getBoolean(Settings.PREF_SUGGEST_PUNCTUATION, Defaults.PREF_SUGGEST_PUNCTUATION) },
            Settings.PREF_USE_APPS,
            Settings.PREF_SPELLCHECK_SUGGEST,
            SettingsWithoutKey.DICTIONARIES,
        )),
        SettingsSection(R.string.cadmus_section_spaces, listOfNotNull(
            Settings.PREF_KEY_USE_DOUBLE_SPACE_PERIOD,
            Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION,
            Settings.PREF_AUTOSPACE_AFTER_SUGGESTION,
            Settings.PREF_AUTOSPACE_BEFORE_GESTURE_TYPING.takeIf { swipes },
            Settings.PREF_AUTOSPACE_AFTER_GESTURE_TYPING.takeIf { swipes },
            Settings.PREF_SHIFT_REMOVES_AUTOSPACE,
            Settings.PREF_URL_DETECTION,
        )),
        SettingsSection(R.string.cadmus_category, listOfNotNull(
            Settings.PREF_KEY_USE_PERSONALIZED_DICTS,
            Settings.PREF_ADD_TO_PERSONAL_DICTIONARY.takeIf {
                prefs.getBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, Defaults.PREF_KEY_USE_PERSONALIZED_DICTS) },
            Settings.PREF_ALWAYS_INCOGNITO_MODE,
            TypingRecorder.PREF_RECORD_TYPING,
            HIT_MAP,
            EXPORT_TYPING,
            DELETE_TYPING,
        )),
    )
}

private fun swipingSections(prefs: SharedPreferences): List<SettingsSection> {
    val swipes = JniUtils.sHaveGestureLib && prefs.getBoolean(Settings.PREF_GESTURE_INPUT, Defaults.PREF_GESTURE_INPUT)
    val showsTrail = swipes && prefs.getBoolean(Settings.PREF_GESTURE_PREVIEW_TRAIL, Defaults.PREF_GESTURE_PREVIEW_TRAIL)
    val showsWord = swipes && prefs.getBoolean(Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT, Defaults.PREF_GESTURE_FLOATING_PREVIEW_TEXT)
    val onSpace = listOf(Settings.readHorizontalSpaceSwipe(prefs), Settings.readVerticalSpaceSwipe(prefs))
    return listOf(
        SettingsSection(R.string.cadmus_section_swipe_words, listOfNotNull(
            Settings.PREF_GESTURE_INPUT.takeIf { JniUtils.sHaveGestureLib },
            Settings.PREF_GESTURE_PREVIEW_TRAIL.takeIf { swipes },
            Settings.PREF_GESTURE_TRAIL_FADEOUT_DURATION.takeIf { showsTrail || showsWord },
            Settings.PREF_GESTURE_FLOATING_PREVIEW_TEXT.takeIf { swipes },
            Settings.PREF_GESTURE_FLOATING_PREVIEW_DYNAMIC.takeIf { showsWord },
            Settings.PREF_GESTURE_SPACE_AWARE.takeIf { swipes },
            Settings.PREF_GESTURE_ABOVE_CAPITAL.takeIf { swipes },
            Settings.PREF_GESTURE_AFTER_TAPS.takeIf { swipes },
            Settings.PREF_GESTURE_FAST_TYPING_COOLDOWN.takeIf { swipes },
            SettingsWithoutKey.LOAD_GESTURE_LIB,
        )),
        SettingsSection(R.string.cadmus_section_space_bar, listOfNotNull(
            Settings.PREF_SPACE_HORIZONTAL_SWIPE,
            Settings.PREF_SPACE_VERTICAL_SWIPE,
            Settings.PREF_CURSOR_SPEED.takeIf { SwipeAction.MOVE_CURSOR in onSpace },
            Settings.PREF_LANGUAGE_SWIPE_DISTANCE.takeIf { SwipeAction.SWITCH_LANGUAGE in onSpace },
            Settings.PREF_TOUCHPAD_SENSITIVITY.takeIf { onSpace[1] == SwipeAction.TOUCHPAD_MODE },
            Settings.PREF_TOUCHPAD_EDGE_SCROLL.takeIf { onSpace[1] == SwipeAction.TOUCHPAD_MODE },
        )),
        SettingsSection(R.string.cadmus_section_other_keys, listOf(
            Settings.PREF_DELETE_SWIPE,
            Settings.PREF_FLICK_UP_CAPITAL,
            Settings.PREF_FLICK_UP_JOIN_WORDS,
        )),
    )
}

private fun keysSections(prefs: SharedPreferences): List<SettingsSection> {
    val hints = prefs.getBoolean(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS)
    val numberRow = prefs.getBoolean(Settings.PREF_SHOW_NUMBER_ROW, Defaults.PREF_SHOW_NUMBER_ROW)
    return listOf(
        SettingsSection(R.string.cadmus_section_which_keys, listOfNotNull(
            Settings.PREF_SHOW_NUMBER_ROW,
            if (numberRow) Settings.PREF_SHOW_NUMBER_ROW_HINTS.takeIf { hints } else Settings.PREF_SHOW_NUMBER_ROW_IN_SYMBOLS,
            Settings.PREF_SHOW_EMOJI_KEY,
            Settings.PREF_SHOW_LANGUAGE_SWITCH_KEY,
            Settings.PREF_LANGUAGE_SWITCH_KEY,
            Settings.PREF_SHOW_DPAD_KEY,
            Settings.PREF_CUSTOM_CURRENCY_KEY,
            SettingsWithoutKey.LAYOUTS,
        )),
        SettingsSection(R.string.cadmus_section_long_press, listOfNotNull(
            Settings.PREF_KEY_LONGPRESS_TIMEOUT,
            Settings.PREF_PUNCTUATION_LONGPRESS_TIMEOUT,
            Settings.PREF_MORE_POPUP_KEYS,
            Settings.PREF_POPUP_KEYS_ORDER,
            Settings.PREF_REMOVE_REDUNDANT_POPUPS,
            Settings.PREF_SHOW_TLD_POPUP_KEYS,
            Settings.PREF_DELETE_HOLD_WORDS,
            Settings.PREF_SHIFT_DELETE_FORWARD,
            Settings.PREF_SPACE_TO_CHANGE_LANG,
            Settings.PREFS_LONG_PRESS_SYMBOLS_FOR_NUMPAD,
        )),
        SettingsSection(R.string.cadmus_section_hints, listOfNotNull(
            Settings.PREF_SHOW_HINTS,
            Settings.PREF_POPUP_KEYS_HINT_ORDER.takeIf { hints },
            Settings.PREF_SHOW_POPUP_HINTS,
        )),
        SettingsSection(R.string.cadmus_section_feedback, listOfNotNull(
            Settings.PREF_POPUP_ON,
            Settings.PREF_VIBRATE_ON.takeIf { AudioAndHapticFeedbackManager.getInstance().hasVibrator() },
            Settings.PREF_VIBRATE_IN_DND_MODE.takeIf { prefs.getBoolean(Settings.PREF_VIBRATE_ON, Defaults.PREF_VIBRATE_ON) },
            Settings.PREF_SOUND_ON,
            Settings.PREF_KEYPRESS_SOUND_VOLUME.takeIf { prefs.getBoolean(Settings.PREF_SOUND_ON, Defaults.PREF_SOUND_ON) },
        )),
        SettingsSection(R.string.cadmus_section_back_to_letters, listOf(
            Settings.PREF_ABC_AFTER_SYMBOL_SPACE,
            Settings.PREF_ABC_AFTER_NUMPAD_SPACE,
            Settings.PREF_ABC_AFTER_EMOJI,
            Settings.PREF_ABC_AFTER_CLIP,
            Settings.PREF_SAVE_SUBTYPE_PER_APP,
        )),
    )
}

private fun toolbarSections(prefs: SharedPreferences): List<SettingsSection> {
    val mode = Settings.readToolbarMode(prefs)
    val isVisible = mode != ToolbarMode.HIDDEN
    val hasBoth = mode == ToolbarMode.EXPANDABLE
    val aboveClips = isVisible || !prefs.getBoolean(Settings.PREF_TOOLBAR_HIDING_GLOBAL, Defaults.PREF_TOOLBAR_HIDING_GLOBAL)
    val history = prefs.getBoolean(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, Defaults.PREF_ENABLE_CLIPBOARD_HISTORY)
    return listOf(
        SettingsSection(R.string.settings_screen_toolbar, listOfNotNull(
            Settings.PREF_TOOLBAR_MODE,
            Settings.PREF_TOOLBAR_TWO_ROWS.takeIf { hasBoth },
            Settings.PREF_TOOLBAR_KEYS.takeIf { hasBoth || mode == ToolbarMode.TOOLBAR_KEYS },
            Settings.PREF_PINNED_TOOLBAR_KEYS.takeIf { hasBoth || mode == ToolbarMode.SUGGESTION_STRIP },
            Settings.PREF_QUICK_PIN_TOOLBAR_KEYS.takeIf { hasBoth },
            Settings.PREF_AUTO_SHOW_TOOLBAR.takeIf { hasBoth },
            Settings.PREF_AUTO_HIDE_TOOLBAR.takeIf { hasBoth },
            Settings.PREF_TOOLBAR_HIDING_GLOBAL.takeIf { !isVisible },
            Settings.PREF_TOOLBAR_SWIPE_DOWN_TO_HIDE.takeIf { isVisible },
            Settings.PREF_SHOW_ONLY_TOOLBAR_WITH_HARDWARE_KEYBOARD.takeIf { isVisible },
            Settings.PREF_VARIABLE_TOOLBAR_DIRECTION.takeIf { isVisible },
            Settings.PREF_TOOLBAR_CUSTOM_KEY_CODES.takeIf { aboveClips },
            Settings.PREF_TIMESTAMP_FORMAT,
        )),
        SettingsSection(R.string.cadmus_section_clipboard, listOfNotNull(
            Settings.PREF_ENABLE_CLIPBOARD_HISTORY,
            Settings.PREF_CLIPBOARD_HISTORY_RETENTION_TIME.takeIf { history },
            Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST.takeIf { history },
            Settings.PREF_CLIPBOARD_USE_FILES.takeIf { history },
            Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT.takeIf {
                history && prefs.getBoolean(Settings.PREF_CLIPBOARD_USE_FILES, Defaults.PREF_CLIPBOARD_USE_FILES) },
            Settings.PREF_SUGGEST_CLIPBOARD_CONTENT,
            Settings.PREF_SUGGEST_CLIP_PARTS.takeIf {
                prefs.getBoolean(Settings.PREF_SUGGEST_CLIPBOARD_CONTENT, Defaults.PREF_SUGGEST_CLIPBOARD_CONTENT) },
            Settings.PREF_CLEAN_COPIED_LINKS,
            Settings.PREF_CLIPBOARD_TOOLBAR_KEYS.takeIf { aboveClips },
        )),
    )
}

private fun emojiSections(prefs: SharedPreferences) = listOf(
    SettingsSection(R.string.cadmus_section_emoji_find, listOf(
        Settings.PREF_FREQUENT_EMOJIS_FIRST,
        Settings.PREF_EMOJI_SEARCH_STAYS_OPEN,
        Settings.PREF_INLINE_EMOJI_SEARCH,
        Settings.PREF_SHOW_EMOJI_DESCRIPTIONS,
        Settings.PREF_ENABLE_EMOJI_ALT_PHYSICAL_KEY,
    )),
    SettingsSection(R.string.cadmus_section_emoji_look, listOfNotNull(
        Settings.PREF_EMOJI_SKIN_TONE.takeIf { prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0) >= 24 },
        Settings.PREF_EMOJI_FONT_SCALE,
        Settings.PREF_EMOJI_KEY_FIT.takeIf {
            prefs.getFloat(Settings.PREF_EMOJI_FONT_SCALE, Defaults.PREF_EMOJI_FONT_SCALE) != 1f },
        SettingsWithoutKey.CUSTOM_EMOJI_FONT,
        Settings.PREF_EMOJI_MAX_SDK,
    )),
)

private fun lookSections(prefs: SharedPreferences): List<SettingsSection> {
    val isSplit = listOf(Settings.PREF_ENABLE_SPLIT_KEYBOARD, Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE,
        Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED, Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE)
        .any { prefs.getBoolean(it, Defaults.PREF_ENABLE_SPLIT_KEYBOARD) }
    return listOf(
        SettingsSection(R.string.cadmus_section_colors, listOfNotNull(
            Settings.PREF_THEME_STYLE,
            Settings.PREF_THEME_COLORS,
            Settings.PREF_THEME_DAY_NIGHT,
            Settings.PREF_THEME_COLORS_NIGHT.takeIf { prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT) },
            Settings.PREF_THEME_KEY_BORDERS,
            Settings.PREF_NAVBAR_COLOR,
            Settings.PREF_ICON_STYLE,
            Settings.PREF_ACCENT_SHIFTED_ICON,
            Settings.PREF_CUSTOM_ICON_NAMES,
            SettingsWithoutKey.BACKGROUND_IMAGE,
            SettingsWithoutKey.BACKGROUND_IMAGE_LANDSCAPE,
        )),
        SettingsSection(R.string.cadmus_section_size, listOfNotNull(
            Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX,
            Settings.PREF_BOTTOM_ROW_SCALE_PREFIX,
            Settings.PREF_BOTTOM_PADDING_SCALE_PREFIX,
            Settings.PREF_SIDE_PADDING_SCALE_PREFIX,
            Settings.PREF_KEY_GAP_SCALE_PREFIX.takeIf {
                prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, Defaults.PREF_THEME_KEY_BORDERS) },
            Settings.PREF_ENABLE_SPLIT_KEYBOARD,
            Settings.PREF_SPLIT_SPACER_SCALE_PREFIX.takeIf { isSplit },
        )),
        SettingsSection(R.string.cadmus_section_font, listOfNotNull(
            Settings.PREF_FONT_SCALE,
            Settings.PREF_HINT_FONT_SCALE.takeIf { prefs.getBoolean(Settings.PREF_SHOW_HINTS, Defaults.PREF_SHOW_HINTS) },
            SettingsWithoutKey.CUSTOM_FONT,
            Settings.PREF_SPACE_BAR_TEXT,
        )),
    )
}

fun showsDebugSettings(prefs: SharedPreferences) = BuildConfig.DEBUG
    || prefs.getBoolean(DebugSettings.PREF_SHOW_DEBUG_SETTINGS, Defaults.PREF_SHOW_DEBUG_SETTINGS)

/** Composes again whenever a setting changes. */
@Composable
fun changingPrefs(): SharedPreferences {
    val activity = LocalContext.current.getActivity() as? SettingsActivity
    activity?.prefChanged?.collectAsState()?.value
    return LocalContext.current.prefs()
}

/** Rows that belong together on one surface, with thin gaps between them. */
@Composable
fun SettingsCard(rows: List<@Composable () -> Unit>, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.animateContentSize()) {
            rows.forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.surface)
                row()
            }
        }
    }
}

@Composable
fun SettingsHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(top = 16.dp, start = 4.dp, bottom = 6.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall
    )
}

/** Everything on one page. The marks at the top jump to a section and show which one is in view. */
@Composable
fun SettingsPageScreen(page: SettingsPage, onClickBack: () -> Unit) {
    val sections = page.sections(changingPrefs())
    SearchSettingsScreen(onClickBack, stringResource(page.title), emptyList()) {
        val scroll = rememberScrollState()
        val scope = rememberCoroutineScope()
        val tops = remember { mutableStateMapOf<Int, Int>() }
        // the last sections may be too short to reach the top, so a mark that was tapped stays marked until the page moves
        var jump by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val current by remember(sections.size) { derivedStateOf {
            jump?.takeIf { it.second == scroll.value }?.first
                ?: if (scroll.value > 0 && scroll.value == scroll.maxValue) sections.lastIndex
                else sections.indices.lastOrNull { (tops[it] ?: 0) <= scroll.value + 1 } ?: 0
        } }
        SectionMarks(sections.map { stringResource(it.title) }, current) {
            scope.launch {
                scroll.animateScrollTo(tops[it] ?: 0)
                jump = it to scroll.value
            }
        }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp)) {
            sections.forEachIndexed { i, section ->
                Column(Modifier.onGloballyPositioned { tops[i] = it.positionInParent().y.toInt() }) {
                    SettingsHeading(stringResource(section.title))
                    SettingsCard(section.keys.mapNotNull { SettingsActivity.settingsContainer[it] }.map { setting ->
                        { key(setting.key) { setting.Preference() } }
                    })
                }
            }
            BottomSpace()
        }
    }
}

/** lets the last row scroll above the navigation bar */
@Composable
fun ColumnScope.BottomSpace() {
    Spacer(Modifier.height(16.dp))
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))
}

@Composable
private fun SectionMarks(titles: List<String>, current: Int, onClick: (Int) -> Unit) {
    val requesters = remember(titles.size) { titles.map { BringIntoViewRequester() } }
    LaunchedEffect(current) { requesters.getOrNull(current)?.bringIntoView() }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        titles.forEachIndexed { i, title ->
            FilterChip(
                selected = i == current,
                onClick = { onClick(i) },
                label = { Text(title, style = MaterialTheme.typography.labelLarge) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp).bringIntoViewRequester(requesters[i])
            )
        }
    }
}

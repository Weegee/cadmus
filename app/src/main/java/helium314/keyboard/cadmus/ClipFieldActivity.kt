// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.keyboard.emoji.EmojiSearchActivity
import helium314.keyboard.latin.ClipboardHistoryEntry
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.settings.Settings

/** Searches or edits the clipboard history between the app and the keys, the way [EmojiSearchActivity] does it for emojis. */
class ClipFieldActivity : ComponentActivity() {
    private val colors = Settings.getValues().mColors
    private val background = Color(colors.get(ColorType.MAIN_BACKGROUND))
    private val field = Color(colors.get(ColorType.EMOJI_SEARCH_BACKGROUND))
    private val textColor = Color(colors.get(ColorType.EMOJI_SEARCH_TEXT))
    private val iconColor = Color(colors.get(ColorType.EMOJI_KEY_TEXT))
    private val handler = Handler(Looper.getMainLooper())
    private var clips: ClipboardDao? = null
    private var chosen = NO_CLIP
    private var edited: Pair<Long, String>? = null
    private var keyboardSeen = false
    private var keyboardClosed = false

    private val closeWithKeyboard = Runnable {
        keyboardClosed = true
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clips = ClipboardDao.getInstance(this)
        KeyboardSwitcher.getInstance().resetKeyboardStateToAlphabet()
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { view, insets ->
            if (insets.isVisible(WindowInsetsCompat.Type.ime())) {
                keyboardSeen = true
                handler.removeCallbacks(closeWithKeyboard)
            } else if (keyboardSeen) {
                handler.postDelayed(closeWithKeyboard, 300) // it is gone for a moment when the field changes
            }
            ViewCompat.onApplyWindowInsets(view, insets)
        }
        val toEdit = intent.getLongExtra(CLIP_ID, NO_CLIP).let { id -> clips?.getAll()?.firstOrNull { it.id == id } }
        setContent {
            var opened by remember { mutableStateOf(toEdit) }
            var heightPx by remember { mutableIntStateOf(0) }
            val height = with(LocalDensity.current) { heightPx.toDp() }
            Column(Modifier.fillMaxSize().background(Color(0x80000000)).clickable { finish() }
                .windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets(bottom = height))),
                verticalArrangement = Arrangement.Bottom
            ) {
                Column(Modifier.fillMaxWidth().background(background).clickable(false) {}
                    .onGloballyPositioned { heightPx = it.size.height }.padding(6.dp)) {
                    val clip = opened
                    key(clip?.id) {
                        if (clip == null) Search(heightPx) { opened = it } else Edit(clip, heightPx)
                    }
                }
            }
        }
    }

    @Composable private fun Search(heightPx: Int, onEdit: (ClipboardHistoryEntry) -> Unit) {
        var query by remember { mutableStateOf(TextFieldValue(lastQuery, TextRange(lastQuery.length))) }
        val found = remember(query.text) { ClipSearch.find(clips?.getAll().orEmpty(), query.text) }
        Row(Modifier.fillMaxWidth().background(field, RoundedCornerShape(24.dp)), verticalAlignment = Alignment.CenterVertically) {
            Button(R.drawable.ic_arrow_back, R.string.spoken_description_action_previous) { finish() }
            Box(Modifier.weight(1f)) {
                if (query.text.isEmpty()) Text(stringResource(R.string.search_field_placeholder), color = textColor.copy(alpha = 0.7f))
                Field(query, heightPx, true, { found.firstOrNull()?.let { choose(it) } }) { query = it; lastQuery = it.text }
            }
            if (query.text.isNotEmpty()) Button(R.drawable.ic_close_rounded, R.string.cadmus_clear_search) { query = TextFieldValue(); lastQuery = "" }
        }
        Box(Modifier.fillMaxWidth().height(RESULTS_HEIGHT)) {
            if (found.isEmpty()) Text(stringResource(R.string.cadmus_no_clip_found), Modifier.align(Alignment.Center), color = iconColor)
            else LazyColumn {
                items(found, { it.id }) { clip ->
                    Row(Modifier.padding(top = 6.dp).fillMaxWidth().background(field, RoundedCornerShape(12.dp)).clickable { choose(clip) }
                        .heightIn(min = 52.dp).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(clip.text.orEmpty().take(300), color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = fontFamily)
                            Text(ageOf(this@ClipFieldActivity, clip), color = textColor.copy(alpha = 0.75f), fontSize = 14.sp, maxLines = 1)
                        }
                        if (ClipSearch.canEdit(clip)) Button(R.drawable.ic_edit, R.string.cadmus_edit_clip) { onEdit(clip) }
                    }
                }
            }
        }
    }

    @Composable private fun Edit(clip: ClipboardHistoryEntry, heightPx: Int) {
        var text by remember { mutableStateOf(TextFieldValue(clip.text.orEmpty(), TextRange(clip.text.orEmpty().length))) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(96.dp).background(field, RoundedCornerShape(12.dp))
                .border(2.dp, Color(colors.get(ColorType.ACTION_KEY_BACKGROUND)), RoundedCornerShape(12.dp)).padding(12.dp, 10.dp)
            ) { Field(text, heightPx, false, {}) { if (it.text.length <= ClipSearch.MAX_EDIT_LENGTH) text = it } }
            Column {
                Button(R.drawable.ic_close_rounded, android.R.string.cancel) { finish() }
                Button(R.drawable.ic_setup_check, R.string.save, text.text.isNotBlank()) {
                    edited = clip.id to text.text
                    finish()
                }
            }
        }
    }

    @Composable private fun Field(value: TextFieldValue, heightPx: Int, oneLine: Boolean, onDone: () -> Unit, onChange: (TextFieldValue) -> Unit) {
        val focus = remember { FocusRequester() }
        BasicTextField(value, onChange, Modifier.fillMaxWidth().focusRequester(focus),
            textStyle = TextStyle(color = textColor, fontSize = 16.sp, fontFamily = fontFamily),
            cursorBrush = SolidColor(textColor),
            singleLine = oneLine,
            // the suggestions are hidden here, so nothing may be corrected unseen
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = if (oneLine) ImeAction.Done else ImeAction.Default,
                platformImeOptions = PlatformImeOptions(EmojiSearchActivity.encodePrivateImeOptions(EmojiSearchActivity.PrivateImeOptions(heightPx)))),
            keyboardActions = KeyboardActions(onDone = { onDone() })
        )
        LaunchedEffect(Unit) { focus.requestFocus() }
    }

    @Composable private fun Button(icon: Int, description: Int, enabled: Boolean = true, onClick: () -> Unit) =
        IconButton(onClick, Modifier, enabled) {
            Icon(painterResource(icon), stringResource(description), tint = if (enabled) iconColor else iconColor.copy(alpha = 0.4f))
        }

    private val fontFamily by lazy { KeyboardTypeface.customFontFamily() }

    private fun choose(clip: ClipboardHistoryEntry) {
        chosen = clip.id
        lastQuery = ""
        finish()
    }

    override fun onStop() {
        handler.removeCallbacks(closeWithKeyboard)
        val done = Intent(DONE_ACTION).setPackage(packageName).putExtra(CLIP_ID, chosen).putExtra(KEYBOARD_CLOSED, keyboardClosed)
        edited?.let { (id, text) -> done.putExtra(EDITED_ID, id).putExtra(EDITED_TEXT, text) }
        sendBroadcast(done)
        super.onStop()
    }

    companion object {
        const val DONE_ACTION = "CLIP_FIELD_DONE"
        const val CLIP_ID = "CLIP_ID"
        const val KEYBOARD_CLOSED = "KEYBOARD_CLOSED"
        const val EDITED_ID = "EDITED_ID"
        const val EDITED_TEXT = "EDITED_TEXT"
        const val NO_CLIP = -1L
        private val RESULTS_HEIGHT = 174.dp // three clips
        private var lastQuery = ""

        /** opens the search, or the clip with this [id] for editing */
        fun open(context: Context, id: Long = NO_CLIP) {
            lastQuery = ""
            context.startActivity(Intent(context, ClipFieldActivity::class.java).putExtra(CLIP_ID, id)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK))
        }

        fun ageOf(context: Context, clip: ClipboardHistoryEntry): String = if (clip.isPinned) context.getString(R.string.cadmus_pinned)
            else if (System.currentTimeMillis() - clip.timeStamp < DateUtils.MINUTE_IN_MILLIS) context.getString(R.string.cadmus_just_now)
            else DateUtils.getRelativeTimeSpanString(clip.timeStamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    }
}

// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.latin

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.text.InputType
import android.text.TextUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.core.content.edit
import androidx.core.view.inputmethod.InputContentInfoCompat
import androidx.core.view.isGone
import androidx.core.view.isVisible
import helium314.keyboard.cadmus.isCodeOrCardNumber
import helium314.keyboard.cadmus.ClipFieldActivity
import helium314.keyboard.cadmus.ClipParts
import helium314.keyboard.cadmus.CleanLinks
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.compat.ClipboardManagerCompat
import helium314.keyboard.cadmus.SeveralClips
import helium314.keyboard.event.Event
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.isValidNumber
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.databinding.ClipboardSuggestionBinding
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.InputTypeUtils
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ClipboardHistoryManager(
        private val latinIME: LatinIME
) : ClipboardManager.OnPrimaryClipChangedListener {

    private lateinit var clipboardManager: ClipboardManager
    private var clipboardSuggestionView: View? = null
    private var clipboardDao: ClipboardDao? = null
    private var tempPrimaryClip = false

    fun onCreate() {
        clipboardManager = latinIME.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager.addPrimaryClipChangedListener(this)
        clipboardDao = ClipboardDao.getInstance(latinIME)
        if (latinIME.mSettings.current.mClipboardHistoryEnabled)
            fetchPrimaryClip()
    }

    fun onDestroy() {
        clipboardManager.removePrimaryClipChangedListener(this)
    }

    override fun onPrimaryClipChanged() {
        // Make sure we read clipboard content only if history settings is set
        if (latinIME.mSettings.current.mClipboardHistoryEnabled)
            fetchPrimaryClip()
        if (tempPrimaryClip) return // only for a moment, the clip itself stays the same
        dontShowCurrentSuggestion = false
        usedParts.clear()
    }

    private fun textOf(clipItem: ClipData.Item): String {
        val text = clipItem.coerceToText(latinIME).toString()
        return if (latinIME.mSettings.current.mCleanCopiedLinks) CleanLinks.clean(text) else text
    }

    /** what was pasted already does not need to be suggested any more */
    fun onPasted(text: String?, timeStamp: Long? = null) {
        val clipData = clipboardManager.primaryClip ?: return
        val clipItem = clipData.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return
        if (timeStamp == ClipboardManagerCompat.getClipTimestamp(clipData) || !text.isNullOrEmpty() && text == textOf(clipItem))
            dismissCurrentClip()
    }

    /** also finds a clip that the app pasted by itself */
    private fun isBeforeCursor(clip: String): Boolean {
        val end = clip.takeLast(MAX_COMPARED_LENGTH)
        return latinIME.mInputLogic.mConnection.getTextBeforeCursor(end.length, 0)?.toString() == end
    }

    // todo for later
    //  setting whether to store sensitive clip data?
    //  care about other clip items than first?
    private fun fetchPrimaryClip() {
        if (tempPrimaryClip) return // avoid updating history
        val clipData = clipboardManager.primaryClip ?: return
        if (clipData.itemCount == 0) return
        val clipItem = clipData.getItemAt(0) ?: return
        val description = clipData.description ?: return
        val timeStamp = ClipboardManagerCompat.getClipTimestamp(clipData)
        if (timeStamp == latinIME.prefs().getLong(PREF_DELETED_CLIP, 0)) return // Android still holds it, but the user does not want to see it


        if (description.hasMimeType("text/*")) {
            val content = textOf(clipItem)
            if (content.isEmpty()) return
            SeveralClips.remember(content, timeStamp, ClipboardManagerCompat.getClipSensitivity(description) == true)
            clipboardDao?.addClip(timeStamp, false, content)
        } else if (maySaveFromUri(clipItem.uri, latinIME)) {
            clipboardDao?.addClipUri(timeStamp, false, clipItem.uri, description, latinIME)
        }
    }

    fun getPrimaryClipIfText(): String? {
        if (tempPrimaryClip) return null // avoid updating history
        val clipData = clipboardManager.primaryClip ?: return null
        if (clipData.itemCount == 0) return null
        val clipItem = clipData.getItemAt(0) ?: return null
        return if (clipData.description?.hasMimeType("text/*") == true)
            textOf(clipItem).takeIf { it.isNotEmpty() }
        else null
    }

    // fallback method because in some apps there is no supported mime type and commitContend does nothing,
    // but KeyEvent.KEYCODE_PASTE for pasting from primary clip works fine
    // (actually we do change the primary clip, but (try to) revert immediately)
    fun pasteWithoutChangingClips(content: InputContentInfoCompat) {
        Log.d(TAG, "trying fallback pasting with system clipboard")
        val primaryClip = clipboardManager.primaryClip
        val tempClip = ClipData(content.description, ClipData.Item(content.contentUri))
        tempPrimaryClip = true
        clipboardManager.setPrimaryClip(tempClip)
        latinIME.onEvent(Event.createSoftwareKeypressEvent(KeyCode.CLIPBOARD_PASTE, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        tempPrimaryClip = false
        if (primaryClip == null)
            return
        // we need to wait a little before switching back to the original primary clip
        // a. it can happen that we switch back before the pasting has started, in that case we only past the primary clip
        // b. if we switch while the clip is pasted, it might crash the app (tested with joplin and logseq)
        // todo: replacing the current primary clip is far from ideal, try finding a different way
        GlobalScope.launch {
            delay(500)
            try {
                clipboardManager.setPrimaryClip(primaryClip)
            } catch (e: Exception) {
                Log.i(TAG, "could not go back to old primary clip", e)
                // happens wen the clip was a file
                // try to find it in out clipboard entries
                val clip = clipboardDao?.getAll()?.firstOrNull { it.timeStamp == ClipboardManagerCompat.getClipTimestamp(primaryClip) }
                if (clip?.filename != null)
                    clipboardManager.setPrimaryClip(ClipData(
                        ClipDescription(clip.text, clip.mimeTypes?.toTypedArray()),
                        ClipData.Item(clip.getContentUri(latinIME))
                    ))
                else if (clip != null)
                    clipboardManager.setPrimaryClip(ClipData(
                        ClipDescription("", arrayOf("text/*")),
                        ClipData.Item(clip.text)
                    ))
            }
        }
    }

    fun toggleClipPinned(id: Long) {
        clipboardDao?.togglePinned(id)
    }

    fun clearHistory() {
        finishRemoval()
        val dao = clipboardDao
        val removed = dao?.getAll()?.filter { !it.isPinned }.orEmpty()
        // the undo bar is part of the clipboard view: from elsewhere the clips are deleted at once
        if (removed.isNotEmpty() && dao?.listener != null) {
            removedEntries.addAll(removed)
            historyCleared = true
            primaryAtClear = primaryMark()
            dao?.removeNonPinned()
        } else {
            dao?.clearNonPinned()
            ClipboardManagerCompat.clearPrimaryClip(clipboardManager)
        }
        removeClipboardSuggestion()
    }

    fun canRemove(index: Int) = clipboardDao?.isPinned(index) == false

    fun isPinned(index: Int) = index >= 0 && clipboardDao?.isPinned(index) == true

    fun movePinned(from: Int, to: Int) = clipboardDao?.movePinned(from, to) == true

    /** the clips that were deleted last, until they can't be brought back any more */
    private val removedEntries = mutableListOf<ClipboardHistoryEntry>()
    val hasRemovedEntries: Boolean get() = removedEntries.isNotEmpty()
    var historyCleared = false
        private set

    private var primaryAtClear: Pair<Long, String?>? = null

    /** tells one primary clip from the next */
    private fun primaryMark() = clipboardManager.primaryClip?.let { it.description.timestamp to getPrimaryClipIfText() }

    fun removeWithUndo(id: Long) {
        finishRemoval()
        clipboardDao?.remove(id)?.let { removedEntries.add(it) }
    }

    fun undoRemoval() {
        removedEntries.forEach { clipboardDao?.restore(it) }
        removedEntries.clear()
        historyCleared = false
    }

    fun finishRemoval() {
        if (removedEntries.isEmpty()) return
        val entries = removedEntries.toList()
        removedEntries.clear()
        val clearPrimary = historyCleared
        historyCleared = false
        clipboardDao?.finishRemoval(entries)
        if (clearPrimary) {
            // whatever was copied since the clearing stays in the system clipboard
            if (primaryMark() == primaryAtClear) ClipboardManagerCompat.clearPrimaryClip(clipboardManager)
            return
        }
        val primary = clipboardManager.primaryClip ?: return
        if (entries.any {
                ClipboardManagerCompat.getClipTimestamp(primary) == it.timeStamp
                    || it.text != null && getPrimaryClipIfText() == it.text
            })
            latinIME.prefs().edit { putLong(PREF_DELETED_CLIP, ClipboardManagerCompat.getClipTimestamp(primary)) }
    }

    /** the system clipboard follows if it holds the same text, so pasting gives the edited one */
    fun editEntry(id: Long, text: String) {
        val old = clipboardDao?.getAll()?.firstOrNull { it.id == id }?.text ?: return
        val isPrimary = getPrimaryClipIfText() == old
        clipboardDao?.updateText(id, text)
        if (isPrimary && old != text) clipboardManager.setPrimaryClip(ClipData.newPlainText("", text))
    }

    /** opens the search, or the clip with this [id] for editing */
    fun openClipField(context: Context, id: Long = ClipFieldActivity.NO_CLIP) {
        latinIME.mInputLogic.keepPendingSpace()
        ClipFieldActivity.open(context, id)
    }

    /** returns whether the clip was there */
    fun paste(id: Long): Boolean {
        val clip = clipboardDao?.getAll()?.firstOrNull { it.id == id } ?: return false
        onPasted(clip.text, clip.timeStamp)
        if (clip.filename != null) latinIME.mKeyboardActionListener.onContent(clip.getContentInfo(latinIME))
        else latinIME.mKeyboardActionListener.onTextInput(clip.text)
        return true
    }

    fun sortHistoryEntries() {
        clipboardDao?.sort()
    }

    // We do not want to update history while user is visualizing it, so we check retention only
    // when history is about to be shown
    fun prepareClipboardHistory() = clipboardDao?.clearOldClips(true)

    fun getHistorySize() = clipboardDao?.count() ?: 0

    fun getHistoryEntry(position: Int) = clipboardDao?.getAt(position)

    fun setHistoryChangeListener(listener: ClipboardDao.Listener?) {
        clipboardDao?.listener = listener
    }

    private fun isClipSensitive(inputType: Int): Boolean {
        ClipboardManagerCompat.getClipSensitivity(clipboardManager.primaryClip?.description)?.let { return it }
        return InputTypeUtils.isPasswordInputType(inputType)
    }

    fun getClipboardSuggestionView(editorInfo: EditorInfo?, parent: ViewGroup?): View? {
        // maybe no need to create a new view
        // but a cache has to consider a few possible changes, so better don't implement without need
        clipboardSuggestionView = null

        // get the content, or return null
        if (!latinIME.mSettings.current.mSuggestClipboardContent) return null
        if (dontShowCurrentSuggestion) return null
        if (parent == null) return null
        val clipData = clipboardManager.primaryClip ?: return null
        if (clipData.itemCount == 0) return null
        val clipItem = clipData.getItemAt(0) ?: return null
        val hasText = clipData.description?.hasMimeType("text/*") == true
        val hasImage = clipData.description?.hasMimeType("image/*") == true && clipItem.uri != null
        if (!hasText && !hasImage) return null
        val timeStamp = ClipboardManagerCompat.getClipTimestamp(clipData)
        if (System.currentTimeMillis() - timeStamp > RECENT_TIME_MILLIS) return null
        if (hasText && latinIME.mSettings.current.mClipboardHistoryEnabled) {
            val recent = SeveralClips.recent(clipboardDao?.getAll().orEmpty().map { it.text }, System.currentTimeMillis(), RECENT_TIME_MILLIS)
            if (recent.size > 1) {
                clipboardSuggestionView = severalClips(recent, editorInfo?.inputType ?: InputType.TYPE_NULL, parent)
                return clipboardSuggestionView
            }
        }
        val content = textOf(clipItem)
        // pasted from the row of several texts, and the older ones have left it since
        if (hasText && SeveralClips.wasPasted(content)) return null
        if (hasText && content.isNotEmpty() && isBeforeCursor(content)) {
            dismissCurrentClip()
            return null
        }

        // create the view
        val binding = ClipboardSuggestionBinding.inflate(LayoutInflater.from(latinIME), parent, false)
        val textView = binding.clipboardSuggestionText
        val clipIcon = KeyboardIconsSet.instance.getIconDrawable(ToolbarKey.PASTE.name.lowercase())
        clipIcon?.setBounds(0, 0, textView.lineHeight, textView.lineHeight) // scale the icon to the text
        textView.setCompoundDrawablesRelative(clipIcon, null, null, null)
        val inputType = editorInfo?.inputType ?: InputType.TYPE_NULL
        if (hasText) {
            if (TextUtils.isEmpty(content)) return null
            if (InputTypeUtils.isNumberInputType(inputType) && !content.isValidNumber()) return null
            val shortenedContent = content.take(200) // for display only
            KeyboardTypeface.applyToTextView(textView)
            textView.text = (if (isClipSensitive(inputType) || isCodeOrCardNumber(content)) "*".repeat(shortenedContent.length) else shortenedContent)
        }
        val onClickListener = View.OnClickListener {
            dismissCurrentClip()
            if (hasText) latinIME.onTextInput(content)
            else latinIME.onEvent(Event.createSoftwareKeypressEvent(KeyCode.CLIPBOARD_PASTE, 0,
                Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
            AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
            clipboardSuggestionView?.isGone = true
        }
        textView.setOnClickListener(onClickListener)

        if (hasImage) {
            if (InputTypeUtils.isNumberInputType(inputType)) return null
            val imageView = binding.clipboardSuggestionImage
            imageView.isVisible = true
            try {
                imageView.setImageURI(clipItem.uri)
            } catch (e: Exception) {
                Log.w(TAG, "error setting clipboard image", e) // happens with SecurityException: Permission Denial
                return null
            }
            imageView.setOnClickListener(onClickListener)
        }

        val closeButton = binding.clipboardSuggestionClose
        closeButton.setImageDrawable(KeyboardIconsSet.instance.getIconDrawable(ToolbarKey.CLOSE_HISTORY.name.lowercase()))
        // don't, because this makes the button harder to hit (but the size is nice)
        // closeButton.layoutParams.width = textView.lineHeight // scale the icon to the text
        // closeButton.layoutParams.height = textView.lineHeight
        // just shrink the image a little, but don't change button size
        closeButton.scaleX = 0.8f
        closeButton.scaleY = 0.8f
        closeButton.setOnClickListener { removeClipboardSuggestion() }

        val colors = latinIME.mSettings.current.mColors
        textView.setTextColor(colors.get(ColorType.KEY_TEXT))
        clipIcon?.let { colors.setColor(it, ColorType.CLIPBOARD_SUGGESTION_ICON) }
        colors.setColor(closeButton, ColorType.REMOVE_SUGGESTION_ICON)
        colors.setBackground(binding.root, ColorType.CLIPBOARD_SUGGESTION_BACKGROUND)

        val allParts = if (hasText && latinIME.mSettings.current.mSuggestClipParts && !isClipSensitive(inputType)) ClipParts.of(content)
            else emptyList()
        val parts = allParts - usedParts
        if (allParts.isNotEmpty() && parts.isEmpty()) return null // all were pasted
        clipboardSuggestionView = if (parts.isEmpty()) binding.root else withParts(binding, parts, parent)
        return clipboardSuggestionView
    }

    /** up to three recently copied texts of equal width, a tap pastes one; null if none is left to offer */
    private fun severalClips(recent: List<SeveralClips.Copy>, inputType: Int, parent: ViewGroup): View? {
        recent.filter { isBeforeCursor(it.text) }.forEach { SeveralClips.rememberPasted(it.text) }
        val offered = recent.filter { clip ->
            val text = clip.text
            !clip.isPasted
                    && (!InputTypeUtils.isNumberInputType(inputType) || text.isValidNumber())
        }.take(SeveralClips.MAX)
        if (offered.isEmpty()) return null
        val row = LinearLayout(latinIME)
        row.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        val colors = latinIME.mSettings.current.mColors
        val gap = (6 * latinIME.resources.displayMetrics.density).toInt()
        for (clip in offered) {
            val text = clip.text
            val chip = ClipboardSuggestionBinding.inflate(LayoutInflater.from(latinIME), row, false)
            chip.clipboardSuggestionClose.isGone = true
            chip.root.setPaddingRelative(0, 0, 0, 0) // three in a row: all the room goes to the text
            chip.clipboardSuggestionText.apply {
                setPaddingRelative(gap, 0, gap, 0)
                KeyboardTypeface.applyToTextView(this)
                // the start of an address says nothing about it
                val shown = text.take(200).removePrefix("https://").replace(lineBreak, ", ")
                val secret = clip.isSecret || InputTypeUtils.isPasswordInputType(inputType)
                        || isCodeOrCardNumber(text)
                this.text = if (secret) "*".repeat(shown.length) else shown
                setTextColor(colors.get(ColorType.KEY_TEXT))
                setOnClickListener {
                    SeveralClips.rememberPasted(text) // before the input, which asks for the next suggestion
                    latinIME.onTextInput(text)
                    AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
                    row.isGone = true
                }
            }
            // no close button in the picked design: a long press waves the whole row away
            chip.clipboardSuggestionText.setOnLongClickListener {
                offered.forEach { SeveralClips.rememberPasted(it.text) }
                removeClipboardSuggestion()
                true
            }
            colors.setBackground(chip.root, ColorType.CLIPBOARD_SUGGESTION_BACKGROUND)
            val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            if (row.childCount > 0) params.marginStart = gap
            row.addView(chip.root, params)
        }
        return row
    }

    /** the whole clip, and beside it each part that can be pasted alone; the row scrolls */
    private fun withParts(binding: ClipboardSuggestionBinding, parts: List<String>, parent: ViewGroup): View {
        val row = LinearLayout(latinIME)
        val scrollView = HorizontalScrollView(latinIME)
        scrollView.isHorizontalScrollBarEnabled = false
        // without this the strip would not give it its full height
        scrollView.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT)
        scrollView.addView(row, ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val maxWidth = parent.width.takeIf { it > 0 }?.let { it * 2 / 5 } ?: (160 * latinIME.resources.displayMetrics.density).toInt()
        binding.clipboardSuggestionText.maxWidth = maxWidth
        row.addView(binding.root)
        val gap = (6 * latinIME.resources.displayMetrics.density).toInt()
        for (part in parts) {
            val chip = ClipboardSuggestionBinding.inflate(LayoutInflater.from(latinIME), row, false)
            chip.clipboardSuggestionClose.isGone = true
            chip.clipboardSuggestionText.apply {
                KeyboardTypeface.applyToTextView(this)
                text = part.replace(lineBreak, ", ")
                this.maxWidth = maxWidth * 3 / 2
                setTextColor(latinIME.mSettings.current.mColors.get(ColorType.KEY_TEXT))
                setOnClickListener {
                    usedParts.add(part) // before the input, which asks for the next suggestion
                    latinIME.onTextInput(part)
                    AudioAndHapticFeedbackManager.getInstance().performHapticAndAudioFeedback(KeyCode.NOT_SPECIFIED, it, HapticEvent.KEY_PRESS)
                    scrollView.isGone = true
                }
            }
            latinIME.mSettings.current.mColors.setBackground(chip.root, ColorType.CLIPBOARD_SUGGESTION_BACKGROUND)
            (chip.root.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart = gap
            row.addView(chip.root)
        }
        return scrollView
    }

    /** the current clip was pasted or waved away: it is not offered again, also not beside later ones */
    private fun dismissCurrentClip() {
        dontShowCurrentSuggestion = true
        val text = getPrimaryClipIfText() ?: return
        SeveralClips.rememberPasted(text)
    }

    private fun removeClipboardSuggestion() {
        dismissCurrentClip()
        val csv = clipboardSuggestionView ?: return
        if (csv.parent != null && !csv.isGone) {
            // clipboard view is shown ->
            latinIME.setNeutralSuggestionStrip()
            latinIME.mHandler.postResumeSuggestions(false)
        }
        csv.isGone = true
    }

    companion object {
        private val TAG = "ClipboardHistoryManager"
        private const val PREF_DELETED_CLIP = "cadmus_deleted_clip"

        // avoid showing the current suggestion because it has been dismissed or pasted
        private var dontShowCurrentSuggestion: Boolean = false

        // parts of the current clip that were pasted alone
        private val usedParts = mutableSetOf<String>()

        private const val MAX_COMPARED_LENGTH = 200
        private val lineBreak = Regex(",? ?\\s*\\n\\s*")

        const val RECENT_TIME_MILLIS = 3 * 60 * 1000L // 3 minutes (for clipboard suggestions)

        private fun maySaveFromUri(uri: Uri?, context: Context): Boolean {
            val maxSize = context.prefs().getInt(Settings.PREF_CLIPBOARD_FILES_SIZE_LIMIT, Defaults.PREF_CLIPBOARD_FILES_SIZE_LIMIT)
            val saveUriData = context.prefs().getBoolean(Settings.PREF_CLIPBOARD_USE_FILES, Defaults.PREF_CLIPBOARD_USE_FILES)
            if (uri == null || !saveUriData) return false
            try {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null).use {
                    if (it?.moveToFirst() != true) return false
                    val size = it.getLong(0)
                    return size <= maxSize * 1000000 // maxSize is megabytes
                }
            } catch (e: Exception) {
                Log.w(TAG, "error checking clip size", e) // happens with SecurityException: Permission Denial
                return false
            }
        }
    }
}

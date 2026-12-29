// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.keyboard.clipboard

import android.annotation.SuppressLint
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import helium314.keyboard.cadmus.ClipFieldActivity
import helium314.keyboard.cadmus.ClipSearch
import helium314.keyboard.latin.ClipboardHistoryEntry
import helium314.keyboard.latin.ClipboardHistoryManager
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings

class ClipboardAdapter(
       val clipboardLayoutParams: ClipboardLayoutParams,
       val keyEventListener: OnKeyEventListener
) : RecyclerView.Adapter<ClipboardAdapter.ViewHolder>() {

    var clipboardHistoryManager: ClipboardHistoryManager? = null
    /** called when a finger lands on the handle of a pinned clip */
    var startDrag: (RecyclerView.ViewHolder) -> Unit = {}
    /** called when a screen reader moved a clip to the given position */
    var followMovedClip: (Int) -> Unit = {}

    var pinnedIconResId = 0
    var itemBackgroundId = 0
    var itemTypeFace: Typeface? = null
    var itemTextColor = 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.clipboard_entry_key, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.setContent(getItem(position))
    }

    private fun getItem(position: Int) = clipboardHistoryManager?.getHistoryEntry(position)

    override fun getItemCount() = clipboardHistoryManager?.getHistorySize() ?: 0

    inner class ViewHolder(
            view: View
    ) : RecyclerView.ViewHolder(view), View.OnClickListener, View.OnTouchListener, View.OnLongClickListener {

        private val pinnedIconView: ImageView
        private val contentTextView: TextView
        private val contentImageView: ImageView
        private val ageView: TextView
        private val editButton: ImageButton
        private val handle: ImageView
        private var moveActions = emptyList<Int>()

        init {
            view.apply {
                setOnClickListener(this@ViewHolder)
                setOnTouchListener(this@ViewHolder)
                setOnLongClickListener(this@ViewHolder)
                setBackgroundResource(itemBackgroundId)
                isHapticFeedbackEnabled = false
            }
            Settings.getValues().mColors.setBackground(view, ColorType.KEY_BACKGROUND)
            pinnedIconView = view.findViewById<ImageView>(R.id.clipboard_entry_pinned_icon).apply {
                visibility = View.GONE
                setImageResource(pinnedIconResId)
            }
            contentTextView = view.findViewById<TextView>(R.id.clipboard_entry_text_content).apply {
                typeface = itemTypeFace
                setTextColor(itemTextColor)
            }
            contentImageView = view.findViewById(R.id.clipboard_entry_image_content)
            ageView = view.findViewById<TextView>(R.id.clipboard_entry_age).apply {
                typeface = itemTypeFace
                setTextColor(itemTextColor)
            }
            editButton = view.findViewById<ImageButton>(R.id.clipboard_entry_edit).apply {
                setColorFilter(itemTextColor)
                setOnClickListener { keyEventListener.onEdit(view.tag as Long) }
            }
            view.findViewById<ImageButton>(R.id.clipboard_entry_delete).apply {
                setColorFilter(itemTextColor)
                setOnClickListener { keyEventListener.onDelete(view.tag as Long) }
            }
            handle = view.findViewById<ImageView>(R.id.clipboard_entry_handle).apply {
                setColorFilter(itemTextColor)
                setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) startDrag(this@ViewHolder)
                    true
                }
            }
            clipboardLayoutParams.setItemProperties(view)
            val colors = Settings.getValues().mColors
            colors.setColor(pinnedIconView, ColorType.CLIPBOARD_PIN)
        }

        fun setContent(historyEntry: ClipboardHistoryEntry?) {
            if (historyEntry == null) return
            itemView.tag = historyEntry.id
            if (historyEntry.filename != null) {
                historyEntry.setImageAndDescription(contentImageView, contentTextView)
            } else {
                contentTextView.text = historyEntry.text?.take(1000) // truncate displayed text for performance reasons
            }
            ageView.text = ClipFieldActivity.ageOf(itemView.context, historyEntry)
            editButton.visibility = if (ClipSearch.canEdit(historyEntry)) View.VISIBLE else View.GONE
            handle.visibility = if (historyEntry.isPinned) View.VISIBLE else View.GONE
            offerMoving(historyEntry.isPinned)
            pinnedIconView.visibility = if (historyEntry.isPinned) View.VISIBLE else View.GONE
            contentImageView.visibility = if (historyEntry.filename != null) View.VISIBLE else View.GONE
            contentTextView.visibility = if (contentTextView.text.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

        /** dragging is out of reach for a screen reader: the same move as two actions of the row */
        private fun offerMoving(isPinned: Boolean) {
            moveActions.forEach { ViewCompat.removeAccessibilityAction(itemView, it) }
            moveActions = if (!isPinned) emptyList()
                else listOf(R.string.move_clip_up to -1, R.string.move_clip_down to 1).map { (label, step) ->
                    ViewCompat.addAccessibilityAction(itemView, itemView.context.getString(label)) { _, _ -> move(step) }
                }
        }

        private fun move(step: Int): Boolean {
            val from = absoluteAdapterPosition
            if (clipboardHistoryManager?.movePinned(from, from + step) != true) return false
            notifyItemMoved(from, from + step)
            followMovedClip(from + step)
            return true
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                keyEventListener.onKeyDown(view.tag as Long)
            }
            return false
        }

        override fun onClick(view: View) {
            keyEventListener.onKeyUp(view.tag as Long)
        }

        override fun onLongClick(view: View): Boolean {
            clipboardHistoryManager?.toggleClipPinned(view.tag as Long)
            return true
        }
    }
}

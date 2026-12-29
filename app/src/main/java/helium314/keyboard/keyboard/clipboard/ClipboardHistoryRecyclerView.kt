// SPDX-License-Identifier: GPL-3.0-only

package helium314.keyboard.keyboard.clipboard

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.doOnPreDraw
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import helium314.keyboard.latin.ClipboardHistoryManager
import androidx.core.view.isVisible
import androidx.core.view.isInvisible

class ClipboardHistoryRecyclerView @JvmOverloads constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr) {

    var placeholderView: View? = null
    val historyManager: ClipboardHistoryManager? get() = (adapter as? ClipboardAdapter?)?.clipboardHistoryManager
    private val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
        // only pinned clips move, and only by their handle: a long press on a row stays pinning
        override fun isLongPressDragEnabled() = false
        override fun getDragDirs(recyclerView: RecyclerView, viewHolder: ViewHolder) =
            if (historyManager?.isPinned(viewHolder.absoluteAdapterPosition) == true)
                ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.START or ItemTouchHelper.END
            else 0
        override fun canDropOver(recyclerView: RecyclerView, current: ViewHolder, target: ViewHolder) =
            historyManager?.isPinned(target.absoluteAdapterPosition) == true
        override fun onMove(recyclerView: RecyclerView, viewHolder: ViewHolder, target: ViewHolder): Boolean {
            val from = viewHolder.absoluteAdapterPosition
            val to = target.absoluteAdapterPosition
            if (historyManager?.movePinned(from, to) != true) return false
            adapter?.notifyItemMoved(from, to)
            return true
        }
        override fun getSwipeDirs(recyclerView: RecyclerView, viewHolder: ViewHolder): Int {
            if (historyManager?.canRemove(viewHolder.absoluteAdapterPosition) == false)
                return 0 // block swipe for pinned items
            return super.getSwipeDirs(recyclerView, viewHolder)
        }
        // the default is half of the whole list, which clips in the left column can't reach
        override fun getSwipeThreshold(viewHolder: ViewHolder): Float =
            if (width == 0) super.getSwipeThreshold(viewHolder) else 0.4f * viewHolder.itemView.width / width
        override fun onSwiped(viewHolder: ViewHolder, dir: Int) {
            (viewHolder.itemView.tag as? Long)?.let { (adapter as? ClipboardAdapter)?.keyEventListener?.onDelete(it) }
        }
    }).also { it.attachToRecyclerView(this) }

    /** brings a moved clip into view, and with [focus] puts the screen reader back on it */
    fun follow(position: Int, focus: Boolean) {
        // only after the layout of the move: the list keeps its old top row, which leaves a clip moved above it out of sight,
        // and a scroll in that same layout does not reach it
        doOnPreDraw {
            val row = layoutManager?.findViewByPosition(position) // not a row that is still fading out
            val shown = row != null && row.top >= paddingTop && row.bottom <= height - paddingBottom
            if (!shown) (layoutManager as? StaggeredGridLayoutManager)?.scrollToPositionWithOffset(position, 0)
            if (focus) {
                if (shown) focusClip(position) else doOnPreDraw { focusClip(position) }
            }
        }
    }

    private fun focusClip(position: Int) {
        layoutManager?.findViewByPosition(position)
            ?.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
    }

    private val adapterDataObserver: AdapterDataObserver = object : AdapterDataObserver() {
        override fun onChanged() {
            checkAdapterContentChange()
        }

        override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
            checkAdapterContentChange()
        }

        override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
            checkAdapterContentChange()
        }

        override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) {
            checkAdapterContentChange()
        }
    }

    private fun checkAdapterContentChange() {
        if (placeholderView == null) return
        val adapterIsEmpty = adapter == null || adapter?.itemCount == 0
        if (isVisible && adapterIsEmpty) {
            placeholderView!!.visibility = VISIBLE
            visibility = INVISIBLE
        } else if (isInvisible && !adapterIsEmpty) {
            placeholderView!!.visibility = INVISIBLE
            visibility = VISIBLE
        }
    }

    override fun setAdapter(adapter: Adapter<*>?) {
        this.adapter?.unregisterAdapterDataObserver(adapterDataObserver)
        super.setAdapter(adapter)
        (adapter as? ClipboardAdapter)?.let {
            it.startDrag = touchHelper::startDrag
            it.followMovedClip = { position -> follow(position, true) }
        }
        checkAdapterContentChange()
        adapter?.registerAdapterDataObserver(adapterDataObserver)
    }

}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.ClipboardHistoryEntry

/**
 * The order the user dragged the pinned clips into (HeliBoard #818, #2053).
 * Clips are told apart by their time stamp: it survives a restored backup, ids do not.
 */
object PinnedOrder {
    const val PREF = "cadmus_pinned_order"

    private var prefs: SharedPreferences? = null
    private var order = listOf<Long>()

    fun load(preferences: SharedPreferences) {
        prefs = preferences
        order = preferences.getString(PREF, null)?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()
    }

    /** Order of two pinned clips; clips never dragged come first, the newest on top. */
    fun compare(a: ClipboardHistoryEntry, b: ClipboardHistoryEntry): Int {
        val byHand = order.indexOf(a.timeStamp).compareTo(order.indexOf(b.timeStamp))
        return if (byHand != 0) byHand else b.timeStamp.compareTo(a.timeStamp)
    }

    fun save(pinned: List<ClipboardHistoryEntry>) = set(pinned.map { it.timeStamp })

    /** a clip got a new time stamp and keeps its place */
    fun renamed(from: Long, to: Long) {
        if (from in order) set(order.map { if (it == from) to else it })
    }

    fun forget(timeStamp: Long) {
        if (timeStamp in order) set(order - timeStamp)
    }

    private fun set(new: List<Long>) {
        order = new
        prefs?.edit { putString(PREF, new.joinToString(",")) }
    }
}

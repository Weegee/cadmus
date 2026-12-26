// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.ClipboardHistoryEntry

object ClipSearch {
    /** longer texts can't be edited in the few lines above the keys */
    const val MAX_EDIT_LENGTH = 20_000

    /** clips that contain every word of the [query], in the order of the list */
    fun find(clips: List<ClipboardHistoryEntry>, query: String): List<ClipboardHistoryEntry> {
        val words = query.split(' ', '\n').filter { it.isNotEmpty() }
        return clips.filter { clip -> words.all { clip.text?.contains(it, ignoreCase = true) == true } }
    }

    fun canEdit(clip: ClipboardHistoryEntry) = clip.filename == null && (clip.text?.length ?: 0) in 1..MAX_EDIT_LENGTH
}

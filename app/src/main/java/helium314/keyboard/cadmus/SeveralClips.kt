// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.ClipboardHistoryEntry

/** Several copied texts side by side in the suggestion strip (HeliBoard #1005). */
object SeveralClips {
    const val MAX = 3

    // only in memory: the history does not store whether the app marked a text as secret
    private val secrets = mutableSetOf<Long>()
    private val pasted = mutableSetOf<Pair<Long, Long>>()

    fun rememberSecret(timeStamp: Long) { secrets.add(timeStamp) }

    fun isSecret(clip: ClipboardHistoryEntry) = clip.timeStamp in secrets

    fun rememberPasted(clip: ClipboardHistoryEntry) { pasted.add(clip.id to clip.timeStamp) }

    fun wasPasted(clip: ClipboardHistoryEntry) = clip.id to clip.timeStamp in pasted

    /** The texts copied in the last [within] milliseconds, newest first. */
    fun recentTexts(clips: List<ClipboardHistoryEntry>, now: Long, within: Long) = clips
        .filter { it.filename == null && !it.text.isNullOrEmpty() && now - it.timeStamp <= within }
        .sortedByDescending { it.timeStamp }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/**
 * Several copied texts side by side in the suggestion strip (HeliBoard #1005).
 *
 * Offered is only what this process saw being copied, held in memory. The history cannot say that: pinning renews
 * its time, and it does not store whether an app marked a text as secret.
 */
object SeveralClips {
    const val MAX = 3

    class Copy(val text: String, val time: Long, val isSecret: Boolean) {
        var isPasted = false
    }

    private val copies = mutableListOf<Copy>()

    fun remember(text: String, time: Long, secret: Boolean) {
        val before = copies.firstOrNull { it.text == text }
        if (before?.time == time) return // the same copy, read again
        copies.remove(before)
        copies.add(Copy(text, time, secret || before?.isSecret == true))
    }

    fun rememberPasted(text: String) = copies.filter { it.text == text }.forEach { it.isPasted = true }

    fun wasPasted(text: String) = copies.any { it.text == text && it.isPasted }

    /** The texts copied in the last [within] milliseconds that are still in the [history], newest first. */
    fun recent(history: List<String?>, now: Long, within: Long): List<Copy> {
        copies.removeAll { now - it.time > within }
        val kept = history.toHashSet()
        return copies.filter { it.text in kept }.sortedByDescending { it.time }
    }

    /** as after a new start of the keyboard */
    fun forget() = copies.clear()
}

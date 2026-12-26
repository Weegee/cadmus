// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import androidx.compose.runtime.mutableStateListOf

/** The emojis picked so far while the emoji search stays open. */
class ChosenEmojis {
    private val emojis = mutableStateListOf<String>()

    val text: String get() = emojis.joinToString("")

    fun add(emoji: String) { emojis.add(emoji) }

    /** one emoji, also if it consists of several characters */
    fun dropLast() { if (emojis.isNotEmpty()) emojis.removeAt(emojis.lastIndex) }

    /** in the order they were picked, to remember them as used */
    fun all(): List<String> = emojis.toList()
}

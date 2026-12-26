// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json

/** The page of text smileys: a grid of wide keys, the ones used most come first. They have their own counts, the page of recent emojis has no room for them. */
object Emoticons {
    const val COLUMNS = 3

    @JvmStatic
    fun used(context: Context, emoticon: String) = context.prefs().edit {
        putString(Settings.PREF_EMOTICON_COUNTS, Json.encodeToString(EmojiCounts.plusOne(counts(context), emoticon)))
    }

    /** the most used first, the rest in the order of [emoticons] */
    fun <T> inOrder(context: Context, emoticons: List<T>, text: (T) -> String?): List<T> {
        val counts = counts(context)
        return emoticons.sortedByDescending { counts[text(it)] ?: 0 }
    }

    private fun counts(context: Context): Map<String, Int> =
        runCatching { Json.decodeFromString<Map<String, Int>>(context.prefs().getString(Settings.PREF_EMOTICON_COUNTS, null)!!) }
            .getOrDefault(emptyMap())
}

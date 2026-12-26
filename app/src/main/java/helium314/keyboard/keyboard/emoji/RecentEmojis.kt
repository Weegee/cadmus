// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import androidx.core.content.edit
import helium314.keyboard.cadmus.EmojiCounts
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json

// manages recently used emojis
object RecentEmojis {
    private val prefs = Settings.getCurrentContext().prefs()

    fun set(emojis: List<String>) {
        prefs.edit { putString(Settings.PREF_RECENT_EMOJIS, Json.encodeToString(emojis)) }
    }

    @JvmStatic
    fun add(emoji: String) {
        if (emoji.isEmpty()) return
        val recents = get()
        recents.removeAll { it == emoji }
        recents.add(0, emoji)
        val counts = EmojiCounts.plusOne(counts(), emoji)
        if (recents.size > MAX_COUNT) // the new one stays, even if all others were used more often
            recents.removeAll(EmojiCounts.mostUsedFirst(recents.drop(1), counts).drop(MAX_COUNT - 1).toSet())
        set(recents)
        setCounts(counts.filterKeys { it in recents })
    }

     @JvmStatic
     fun addCodepoint(emoji: Int) {
         if (emoji > 0) add(StringUtils.newSingleCodePointString(emoji))
     }

    @JvmStatic
    fun remove(emoji: String) {
        if (emoji.isEmpty()) return
        val recents = get()
        if (recents.removeAll { it == emoji }) set(recents)
        setCounts(counts() - emoji)
    }

    @JvmStatic
    fun removeCodepoint(emoji: Int) {
        if (emoji > 0) remove(StringUtils.newSingleCodePointString(emoji))
    }

    @JvmStatic
    fun clear() {
        set(emptyList())
        setCounts(emptyMap())
    }

    @JvmStatic
    fun get(): MutableList<String> {
        val pref = prefs.getString(Settings.PREF_RECENT_EMOJIS, Defaults.PREF_RECENT_EMOJIS)
        if (pref.isNullOrEmpty()) return mutableListOf()
        return runCatching { Json.decodeFromString<MutableList<String>>(pref) }
            .getOrNull() ?: mutableListOf()
    }

    /** as the emoji page shows them */
    @JvmStatic
    fun inOrder(): List<String> =
        if (Settings.getValues().mFrequentEmojisFirst) EmojiCounts.mostUsedFirst(get(), counts()) else get()

    private fun counts(): Map<String, Int> =
        runCatching { Json.decodeFromString<Map<String, Int>>(prefs.getString(Settings.PREF_EMOJI_COUNTS, null)!!) }
            .getOrDefault(emptyMap())

    private fun setCounts(counts: Map<String, Int>) =
        prefs.edit { putString(Settings.PREF_EMOJI_COUNTS, Json.encodeToString(counts)) }

    private const val MAX_COUNT = 80 // config_emoji_keyboard_max_recents_key_count
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyboard.emoji

import android.content.Context
import android.graphics.Paint
import android.os.Build
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardTypeface
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs

object SupportedEmojis {
    private val unsupportedEmojis = hashSetOf<String>()
    /** the system [Settings.PREF_EMOJI_MAX_SDK] was determined on, as an update may bring new emojis */
    private const val PREF_DETERMINED_ON = "emoji_max_sdk_system"

    fun load(context: Context) {
        determineMaxSdk(context)
        val maxSdk = context.prefs().getInt(Settings.PREF_EMOJI_MAX_SDK, 0)
        unsupportedEmojis.clear()
        context.assets.open("emoji/minApi.txt").reader().readLines().forEach {
            val s = it.split(" ")
            val minApi = s.first().toInt()
            if (minApi > maxSdk)
                unsupportedEmojis.addAll(s.drop(1))
        }
    }

    private fun determineMaxSdk(context: Context) {
        val prefs = context.prefs()
        if (prefs.contains(Settings.PREF_EMOJI_MAX_SDK) && prefs.getString(PREF_DETERMINED_ON, null) == Build.FINGERPRINT) return
        val paint = Paint()
        (KeyboardTypeface.emojiTypeface() ?: KeyboardTypeface.customTypeface())
            ?.let { paint.setTypeface(it) }
        val maxApi = context.assets.open("emoji/minApi.txt").reader().readLines().maxOf {
            val s = it.split(" ")
            val supported = paint.hasGlyph(s[1])
            if (supported) s.first().toInt() else 0
        }
        // never lower than before: a value set by hand stays when it is higher
        val newMax = maxOf(maxApi, Build.VERSION.SDK_INT, prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0))
        prefs.edit {
            putInt(Settings.PREF_EMOJI_MAX_SDK, newMax)
            putString(PREF_DETERMINED_ON, Build.FINGERPRINT)
        }
    }

    fun isUnsupported(emoji: String) = emoji in unsupportedEmojis
}

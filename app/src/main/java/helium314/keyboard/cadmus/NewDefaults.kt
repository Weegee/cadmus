// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.common.Constants.Subtype.ExtraValue
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import java.io.File
import kotlin.math.abs

/**
 * Brings changed defaults to keyboards in use. A setting that was never touched is not stored and follows the default by
 * itself; one that is stored with the old default, by a backup or from HeliBoard, is removed here. Any other value stays.
 */
object NewDefaults {
    /** the default was [old] up to the version code [until] */
    private class Change(val key: String, val old: Float, val until: Int)

    private val changes = listOf(
        // height in landscape, unfolded and folded
        Change(createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, 1, 2), 0.67f, 109),
        Change(createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, 3, 2), 0.67f, 109),
    )

    /** [storedVersion] is the version code that wrote [prefs] */
    fun apply(prefs: SharedPreferences, storedVersion: Int) {
        val outdated = changes.filter { change ->
            storedVersion <= change.until && (prefs.all[change.key] as? Float)?.let { abs(it - change.old) < 0.001f } == true
        }
        if (outdated.isNotEmpty()) prefs.edit { outdated.forEach { remove(it.key) } }
    }

    private fun english(second: String) = "en-GB${Separators.SET}${ExtraValue.KEYBOARD_LAYOUT_SET}=MAIN:qwertz," +
        "SecondaryLocales=$second,SupportTouchPositionCorrection,TrySuppressingImeSwitcher"
    /** German twice, up to version code 109; each of the two has its own learned and blocked words */
    private val twice = english("de${Separators.KV}de-DE")
    private val once = english("de-DE")

    /** whether something is stored for "de" alone, which only the old line reads */
    fun hasWordsOfDe(folders: List<File>) = folders.any {
        File(it, "UserHistoryDictionary.de.dict").exists() || File(it, "blacklists/de.txt").length() > 0
    }

    /**
     * English keeps one German beside it. With [wordsOfDe] the old line stays, also written down for a keyboard that only
     * followed the default, so that nothing learned gets lost; the dictionary is searched once anyway ([SameWords]).
     */
    fun oneGerman(prefs: SharedPreferences, storedVersion: Int, wordsOfDe: Boolean) {
        if (storedVersion > 109) return
        fun isTwice(line: String) = line.isNotEmpty() && line.toSettingsSubtype() == twice.toSettingsSubtype()
        fun lines(key: String) = prefs.getString(key, null)?.split(Separators.SETS)
        prefs.edit {
            if (wordsOfDe) {
                if (lines(Settings.PREF_ADDITIONAL_SUBTYPES)?.none(::isTwice) == true) return@edit
                mapOf(
                    Settings.PREF_ADDITIONAL_SUBTYPES to Defaults.PREF_ADDITIONAL_SUBTYPES,
                    Settings.PREF_ENABLED_SUBTYPES to Defaults.PREF_ENABLED_SUBTYPES,
                ).forEach { (key, default) -> if (!prefs.contains(key)) putString(key, default.replace(once, twice)) }
            } else {
                listOf(Settings.PREF_ADDITIONAL_SUBTYPES, Settings.PREF_ENABLED_SUBTYPES, Settings.PREF_SELECTED_SUBTYPE)
                    .forEach { key ->
                        val old = lines(key)?.takeIf { it.any(::isTwice) } ?: return@forEach
                        putString(key, old.joinToString(Separators.SETS) { if (isTwice(it)) once else it })
                    }
            }
        }
    }
}

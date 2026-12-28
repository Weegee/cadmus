// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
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
}

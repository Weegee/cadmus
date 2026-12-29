// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.cadmus.NewDefaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.dictionary.DictionaryInfoUtils
import helium314.keyboard.latin.dictionary.DictionaryInfoUtils.USER_DICTIONARY_SUFFIX
import helium314.keyboard.latin.utils.DeviceProtectedUtils
import helium314.keyboard.latin.utils.LayoutUtilsCustom
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.upgradeToolbarPrefs

fun checkVersionUpgrade(context: Context) {
    val prefs = context.prefs()
    val oldVersion = prefs.getInt(Settings.PREF_VERSION_CODE, 0)
    if (oldVersion != BuildConfig.VERSION_CODE)
        AppUpgrade.onUpgrade(context)
}

private object AppUpgrade {
    fun onUpgrade(context: Context) {
        val prefs = context.prefs()
        val storedVersion = prefs.getInt(Settings.PREF_VERSION_CODE, 0)
        if (storedVersion == 0) {
            // fresh install -> no need to upgrade, as this does things like keeping old defaults which is on wanted on actual upgrade
            prefs.edit { putInt(Settings.PREF_VERSION_CODE, BuildConfig.VERSION_CODE) }
            return
        }
        // clear extracted dictionaries, in case updated version contains newer ones
        DictionaryInfoUtils.getCacheDirectories(context).forEach {
            for (file in it.listFiles()!!) {
                if (!file.name.endsWith(USER_DICTIONARY_SUFFIX))
                    file.delete()
            }
        }
        upgradeToolbarPrefs(prefs)
        // the split keyboard is gone: side padding no longer has a value of its own for it
        for (landscape in listOf(false, true)) for (folded in listOf(false, true)) {
            val old = "${Settings.PREF_SIDE_PADDING_SCALE_PREFIX}_${landscape}_false_$folded"
            if (!prefs.contains(old)) continue
            val scale = prefs.getFloat(old, 0f)
            prefs.edit {
                putFloat("${Settings.PREF_SIDE_PADDING_SCALE_PREFIX}_${landscape}_$folded", scale)
                remove(old)
            }
        }
        // HeliBoard 4.2 and Cadmus 0.2.0 knew only on and off for deleting with a swipe
        if (prefs.contains("delete_swipe")) {
            val enabled = prefs.getBoolean("delete_swipe", true)
            prefs.edit {
                putInt(Settings.PREF_DELETE_SWIPE, if (enabled) 1 else 0)
                remove("delete_swipe")
            }
        }
        NewDefaults.apply(prefs, storedVersion)
        NewDefaults.oneGerman(prefs, storedVersion,
            NewDefaults.hasWordsOfDe(listOf(context.filesDir, DeviceProtectedUtils.getFilesDir(context))))
        SubtypeSettings.reloadEnabledSubtypes(context) // read before this ran
        LayoutUtilsCustom.onLayoutFileChanged() // just to be sure
        prefs.edit { putInt(Settings.PREF_VERSION_CODE, BuildConfig.VERSION_CODE) }
    }
}

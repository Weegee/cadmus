// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.core.graphics.ColorUtils
import helium314.keyboard.latin.common.ColorType
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.dpToPx

/** Toolbar keys that are switched on have a coloured background (HeliBoard #2695). */
object ToolbarKeyState {
    /** false for keys that only do something once, they are never "on" */
    fun isOn(key: Any?, activated: Boolean) = when (key) {
        ToolbarKey.SELECTION_MODE -> SelectionMode.isOn
        ToolbarKey.INCOGNITO, ToolbarKey.AUTOCORRECT -> activated
        else -> false
    }

    fun showOn(view: View) {
        view.foreground = if (!isOn(view.tag, view.isActivated)) null else GradientDrawable().apply {
            setColor(ColorUtils.setAlphaComponent(Settings.getValues().mColors.get(ColorType.TOOL_BAR_KEY_ENABLED_BACKGROUND), 0x50))
            cornerRadius = 8.dpToPx(view.resources).toFloat()
        }
    }
}

// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.KeyboardTypeface

/** The look of the space bar while a space is pending: the theme's accent and a word that says so. */
class PendingSpace(private val accent: Int) {
    private var source: Drawable? = null
    private var tinted: Drawable? = null

    /** A copy of the space bar's [background] in the accent colour, pressed like the original. */
    fun background(background: Drawable): Drawable {
        if (source !== background) {
            source = background
            tinted = background.constantState?.newDrawable()?.mutate()
                ?.apply { colorFilter = PorterDuffColorFilter(accent, PorterDuff.Mode.SRC_IN) }
        }
        return tinted?.also { it.state = background.state } ?: background
    }

    fun drawLabel(label: String, key: Key, canvas: Canvas, paint: Paint, textSize: Float, margin: Int) {
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = KeyboardTypeface.resolve(label, Typeface.DEFAULT)
        paint.textSize = textSize
        paint.textScaleX = 1f
        val room = (key.width - 2 * margin).toFloat()
        val width = paint.measureText(label)
        if (width > room) paint.textScaleX = room / width
        paint.clearShadowLayer()
        paint.color = textColor(accent)
        val baseline = key.height / 2f - (paint.ascent() + paint.descent()) / 2
        canvas.drawText(label, key.width / 2f, baseline, paint)
        paint.textScaleX = 1f
    }

    companion object {
        /** White or black, whichever reads better on [background]. */
        fun textColor(background: Int): Int {
            val opaque = ColorUtils.setAlphaComponent(background, 255)
            val white = ColorUtils.calculateContrast(Color.WHITE, opaque)
            return if (white >= ColorUtils.calculateContrast(Color.BLACK, opaque)) Color.WHITE else Color.BLACK
        }
    }
}

package com.jonn.trackd.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.max

/** Small generated bitmaps for RemoteViews: buttons circles and progress bars. */
object WidgetBitmaps {
    fun roundedRect(width: Int, height: Int, radius: Float, color: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
        return bitmap
    }

    fun circle(color: Int, diameter: Int): Bitmap =
        roundedRect(diameter, diameter, diameter / 2f, color)

    /**
     * One bitmap holds the rounded track and the rounded accent fill, so the
     * progress bar works in RemoteViews without tint APIs or ProgressBar.
     */
    fun progress(percent: Int, trackColor: Int, accentColor: Int): Bitmap {
        val width = 160
        val height = 10
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = height / 2f

        paint.color = trackColor
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)

        val pct = percent.coerceIn(0, 100)
        if (pct > 0) {
            val fillWidth = max(height.toFloat(), width * pct / 100f).coerceAtMost(width.toFloat())
            paint.color = accentColor
            canvas.drawRoundRect(RectF(0f, 0f, fillWidth, height.toFloat()), radius, radius, paint)
        }
        return bitmap
    }
}

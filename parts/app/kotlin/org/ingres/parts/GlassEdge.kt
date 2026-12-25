/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * Permukaan kaca untuk overlay (Game Toolbox), sama dengan kartu Kaca di halaman Ingres Parts:
 * warna dasar [fill], kilau tipis dari atas, dan tepi terang yang memudar ke bawah. Blur di
 * belakangnya diurus jendela, bukan di sini.
 */
internal class GlassEdge(
    private val radius: Float,
    private val fill: Int,
    private val stroke: Float,
    private val sheen: Boolean = true,
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var sheenShader: Shader? = null
    private var edgeShader: Shader? = null
    private var level = 255

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        val top = bounds.top.toFloat()
        val h = bounds.height().toFloat()
        sheenShader = LinearGradient(0f, top, 0f, top + h * 0.45f, 0x1FFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        edgeShader = LinearGradient(0f, top, 0f, top + h, 0x73FFFFFF, 0x24FFFFFF, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        // Garis tepi digambar di dalam batas supaya tidak terpotong.
        val half = stroke / 2f
        rect.set(bounds)
        rect.inset(half, half)
        val r = minOf(radius, minOf(rect.width(), rect.height()) / 2f)
        paint.style = Paint.Style.FILL
        paint.shader = null
        paint.color = fill
        paint.alpha = (fill ushr 24) * level / 255
        canvas.drawRoundRect(rect, r, r, paint)
        paint.color = -1
        paint.alpha = level
        if (sheen) {
            paint.shader = sheenShader
            canvas.drawRoundRect(rect, r, r, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        paint.shader = edgeShader
        canvas.drawRoundRect(rect, r, r, paint)
    }

    override fun setAlpha(alpha: Int) {
        level = alpha
        invalidateSelf()
    }

    override fun setColorFilter(filter: ColorFilter?) {
        paint.colorFilter = filter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

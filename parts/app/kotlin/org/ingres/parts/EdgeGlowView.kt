/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator
import org.ingres.parts.logic.GlowStyle

/**
 * Cahaya yang menempel di satu tepi layar: inti hampir putih, meluruh ke dalam, kedua ujung memudar.
 * [level] 0..1 = tumbuh dari tengah sampai terang penuh.
 */
class EdgeGlowView(ctx: Context) : View(ctx) {
    private val paint = Paint()
    private val fade = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private var animator: ValueAnimator? = null

    /** GlowStyle.LEFT / TOP / RIGHT / BOTTOM. */
    var edge = GlowStyle.RIGHT
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    /** RGB. */
    var color = 0
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    /** Terang paling tinggi, 0..1. */
    var strength = 1f
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    var level = 0f
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    fun animateTo(target: Float, durationMs: Long, delayMs: Long = 0, onEnd: (() -> Unit)? = null) {
        animator?.cancel()
        animator =
            ValueAnimator.ofFloat(level, target).apply {
                duration = durationMs
                startDelay = delayMs
                interpolator = DecelerateInterpolator()
                addUpdateListener { level = it.animatedValue as Float }
                addListener(
                    object : AnimatorListenerAdapter() {
                        private var cancelled = false

                        override fun onAnimationCancel(animation: Animator) {
                            cancelled = true
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            if (!cancelled) onEnd?.invoke()
                        }
                    },
                )
                start()
            }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animator?.cancel()
        animator = null
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val a = (255 * strength * minOf(1f, level * 1.25f)).toInt()
        if (w <= 0 || h <= 0 || a <= 0) return
        val sideways = edge == GlowStyle.LEFT || edge == GlowStyle.RIGHT
        val depth = (if (sideways) w else h) * (0.6f + 0.4f * level)
        // Garis dari tepi layar ke arah dalam.
        val x0 = if (edge == GlowStyle.RIGHT) w else 0f
        val y0 = if (edge == GlowStyle.BOTTOM) h else 0f
        val x1 = if (sideways) (if (edge == GlowStyle.RIGHT) w - depth else depth) else 0f
        val y1 = if (sideways) 0f else (if (edge == GlowStyle.BOTTOM) h - depth else depth)
        paint.shader = LinearGradient(x0, y0, x1, y1, IntArray(STOPS.size) { shade(it) }, STOPS, Shader.TileMode.CLAMP)
        // Tumbuh dari tengah ke dua ujung.
        val along = if (sideways) h else w
        val half = along / 2 * (0.35f + 0.65f * level)
        val from = along / 2 - half
        val to = along / 2 + half
        fade.shader =
            LinearGradient(
                if (sideways) 0f else from, if (sideways) from else 0f,
                if (sideways) 0f else to, if (sideways) to else 0f,
                FADE, FADE_AT, Shader.TileMode.CLAMP,
            )
        val layer = canvas.saveLayerAlpha(0f, 0f, w, h, a)
        canvas.drawRect(0f, 0f, w, h, paint)
        canvas.drawRect(0f, 0f, w, h, fade)
        canvas.restoreToCount(layer)
    }

    private fun shade(i: Int): Int {
        val white = WHITE[i]
        fun mix(c: Int) = (c + (255 - c) * white).toInt()
        return Color.argb((255 * LIGHT[i]).toInt(), mix(color shr 16 and 0xFF), mix(color shr 8 and 0xFF), mix(color and 0xFF))
    }

    private companion object {
        /** Jarak dari tepi (bagian dari kedalaman), terang, dan campuran putih di titik itu. */
        val STOPS = floatArrayOf(0f, 0.08f, 0.14f, 0.20f, 0.26f, 0.32f, 0.40f, 0.52f, 0.66f, 0.82f, 1f)
        val LIGHT = floatArrayOf(0.95f, 0.90f, 0.72f, 0.51f, 0.35f, 0.24f, 0.16f, 0.11f, 0.06f, 0.02f, 0f)
        val WHITE = floatArrayOf(0.46f, 0.42f, 0.20f, 0.08f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
        val FADE = intArrayOf(Color.TRANSPARENT, 0x66000000, Color.BLACK, Color.BLACK, 0x66000000, Color.TRANSPARENT)
        val FADE_AT = floatArrayOf(0f, 0.07f, 0.17f, 0.83f, 0.93f, 1f)
    }
}

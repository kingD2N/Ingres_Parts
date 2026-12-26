/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Toast
import kotlin.math.abs
import org.ingres.parts.logic.BubbleEdgeStyle
import org.ingres.parts.logic.ToolboxPosition

/**
 * Garis di tepi layar untuk gelembung. Geser ke dalam = buka/tutup gelembung; geser lalu tahan (atau
 * belum ada gelembung) = panel aplikasi ([BubblePanel]); tekan lama lalu geser naik/turun = pindahkan
 * garis. Gestur kembali dikecualikan sepanjang garis. Dipanggil di thread utama.
 */
class BubbleEdge(ctx: Context, private val prefs: PartsPrefs) {
    private val ctx = ContextThemeWrapper(ctx, android.R.style.Theme_DeviceDefault)
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val panel = BubblePanel(this.ctx, prefs)
    private var bar: BarView? = null
    private var params: WindowManager.LayoutParams? = null
    private var style = BubbleEdgeStyle.Style.DEFAULT

    /** Tampilkan atau perbarui garis. */
    fun show(s: BubbleEdgeStyle.Style) {
        val old = style
        style = s
        val v = bar
        val lp = params
        if (v != null && lp != null) {
            if (s != old) {
                place(lp)
                update(v, lp)
                v.invalidate()
            }
            return
        }
        val nlp =
            WindowManager.LayoutParams(
                0,
                0,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                title = "IngresPartsBubbleEdge"
                trusted()
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        place(nlp)
        val nv = BarView()
        nv.setOnTouchListener(Touch(nv))
        try {
            wm.addView(nv, nlp)
            bar = nv
            params = nlp
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menampilkan garis gelembung", e)
        }
    }

    fun hide() {
        panel.hide()
        val v = bar ?: return
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup garis gelembung", e)
        }
        bar = null
        params = null
    }

    /** Panel aplikasi tanpa menggeser garis (tombol di halamannya). */
    fun openPanel() = panel.show(style.side)

    private fun place(lp: WindowManager.LayoutParams) {
        lp.width = dp(TOUCH_W)
        lp.height = dp(style.length)
        lp.gravity = (if (style.side == ToolboxPosition.START) Gravity.LEFT else Gravity.RIGHT) or Gravity.TOP
        lp.x = 0
        lp.y = ToolboxPosition.toY(style.pos, screenHeight(), lp.height)
    }

    private fun screenHeight() = wm.maximumWindowMetrics.bounds.height()

    private fun update(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm.updateViewLayout(v, lp)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memindah garis gelembung", e)
        }
    }

    private fun toggle() {
        BubbleLink.send(ctx, null) { code ->
            when (code) {
                BubbleEdgeStyle.RESULT_OK -> {}
                BubbleEdgeStyle.RESULT_EMPTY -> panel.show(style.side)
                else -> Toast.makeText(ctx, R.string.bubble_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private inner class Touch(private val v: BarView) : View.OnTouchListener {
        private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        private val trigger = dp(BubbleEdgeStyle.TRIGGER_DP).toFloat()
        private var state = IDLE
        private var downX = 0f
        private var downY = 0f
        private var startY = 0

        private val startMove = Runnable {
            state = MOVING
            startY = params?.y ?: 0
            v.pull = 1f
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        private val holdPanel = Runnable {
            state = DONE
            v.pull = 0f
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            panel.show(style.side)
        }

        override fun onTouch(view: View, ev: MotionEvent): Boolean {
            val dx = ev.rawX - downX
            val dy = ev.rawY - downY
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    state = IDLE
                    main.postDelayed(startMove, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> onMove(if (style.side == ToolboxPosition.START) dx else -dx, dx, dy)
                MotionEvent.ACTION_UP -> {
                    val was = state
                    reset()
                    if (was == ARMED) toggle()
                    if (was == MOVING) savePosition()
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (state == MOVING) savePosition()
                    reset()
                }
            }
            return true
        }

        private fun onMove(inward: Float, dx: Float, dy: Float) {
            when (state) {
                DONE -> return
                MOVING -> {
                    val lp = params ?: return
                    lp.y = (startY + dy.toInt()).coerceIn(0, maxOf(0, screenHeight() - lp.height))
                    update(v, lp)
                    return
                }
            }
            if (abs(dx) > slop || abs(dy) > slop) main.removeCallbacks(startMove)
            v.pull = (inward / trigger).coerceIn(0f, 1f)
            val swipe = BubbleEdgeStyle.isSwipe(inward, dy, trigger, state == ARMED)
            if (swipe && state == IDLE) {
                state = ARMED
                v.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                if (BubbleLink.canOpenApps(ctx)) main.postDelayed(holdPanel, HOLD_MS)
            } else if (!swipe && state == ARMED) {
                state = IDLE
                main.removeCallbacks(holdPanel)
            }
        }

        private fun savePosition() {
            val lp = params ?: return
            style = style.withPos(ToolboxPosition.toPermille(lp.y, screenHeight(), lp.height))
            prefs.bubbleEdge = style
        }

        private fun reset() {
            main.removeCallbacks(startMove)
            main.removeCallbacks(holdPanel)
            state = IDLE
            v.pull = 0f
        }
    }

    /** Garis menempel di tepi, memudar di ujung atas dan bawah; menebal saat ditarik. */
    private inner class BarView : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val fade = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }

        /** 0..1: sejauh mana jari menarik garis. */
        var pull = 0f
            set(v) {
                if (field == v) return
                field = v
                invalidate()
            }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            super.onLayout(changed, l, t, r, b)
            // Gestur kembali tidak mengambil geseran yang mulai dari garis ini.
            systemGestureExclusionRects = listOf(Rect(0, 0, r - l, b - t))
        }

        override fun onConfigurationChanged(newConfig: Configuration?) {
            super.onConfigurationChanged(newConfig)
            // Layar diputar: hitung ulang tinggi dari permil yang tersimpan.
            post {
                val lp = params ?: return@post
                place(lp)
                update(this, lp)
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0 || h <= 0) return
            val start = style.side == ToolboxPosition.START
            val alpha = (255 * minOf(1f, style.alpha / 100f + pull * 0.3f)).toInt()
            val rgb = style.color
            val core = minOf(w, dp(style.width) * (1f + pull * 0.8f))
            val layer = canvas.saveLayer(0f, 0f, w, h, null)
            if (style.glow) {
                val reach = minOf(w, core + dp(GLOW_DP) * (1f + pull * 0.4f))
                val from = if (start) 0f else w
                val to = if (start) reach else w - reach
                paint.shader =
                    LinearGradient(from, 0f, to, 0f, argb(alpha * 7 / 10, rgb), argb(0, rgb), Shader.TileMode.CLAMP)
                canvas.drawRect(minOf(from, to), 0f, maxOf(from, to), h, paint)
            }
            paint.shader = null
            paint.color = argb(alpha, rgb)
            // Separuh lebarnya di luar tepi: hanya sudut dalam yang membulat.
            if (start) canvas.drawRoundRect(-core, 0f, core, h, core, core, paint)
            else canvas.drawRoundRect(w - core, 0f, w + core, h, core, core, paint)
            fade.shader =
                LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(Color.TRANSPARENT, Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.18f, 0.82f, 1f),
                    Shader.TileMode.CLAMP,
                )
            canvas.drawRect(0f, 0f, w, h, fade)
            canvas.restoreToCount(layer)
        }

        private fun argb(alpha: Int, rgb: Int) = (alpha shl 24) or rgb
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    private companion object {
        const val TAG = "IngresParts"
        const val IDLE = 0
        /** Sudah ditarik cukup jauh, menunggu dilepas atau ditahan. */
        const val ARMED = 1
        const val MOVING = 2
        /** Panel sudah dibuka oleh gerakan ini. */
        const val DONE = 3
        const val HOLD_MS = 350L
        /** Lebar daerah sentuh (dp). */
        const val TOUCH_W = 22
        const val GLOW_DP = 14
    }
}

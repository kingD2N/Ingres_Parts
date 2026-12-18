/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import org.ingres.parts.logic.Crosshair
import org.ingres.parts.logic.OverlayPosition

/**
 * Crosshair kustom di tengah layar (digeser sesuai gaya) selama game. Jendela kecil seukuran
 * gambarnya, tidak menerima sentuhan (semua sentuhan langsung ke game) dan ditandai trusted
 * overlay (izin INTERNAL_SYSTEM_WINDOW, app platform), supaya Android 12+ tidak memblokir sentuhan
 * yang lewat di bawahnya. Tanpa izin itu jendela dibuat 80% opasitas (batas sentuhan tembus).
 *
 * Mode geser (dari Game Toolbox): jendela bisa disentuh; geser = pindah crosshair, ketuk = selesai
 * dan posisi baru dikirim ke [onAdjusted] (dp dari tengah). Dipanggil di thread utama.
 */
class CrosshairOverlay(private val ctx: Context, private val onAdjusted: (Int, Int) -> Unit) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val density = ctx.resources.displayMetrics.density
    private var view: CrosshairView? = null
    private var params: WindowManager.LayoutParams? = null
    private var style: Crosshair.Style? = null

    /** Sedang mode geser. */
    var adjusting = false
        private set

    fun show(s: Crosshair.Style) {
        val v = view
        val lp = params
        if (v != null && lp != null) {
            if (s == style) return
            style = s
            v.style = s
            layout(lp, s)
            update(v, lp)
            return
        }
        val nv = CrosshairView(ctx).apply { style = s }
        val nlp =
            WindowManager.LayoutParams(
                0,
                0,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.CENTER
                title = "IngresPartsCrosshair"
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                // Pusat = tengah layar penuh, bukan tengah area di luar status/navigation bar.
                fitInsetsTypes = 0
                try {
                    setTrustedOverlay()
                } catch (e: Throwable) {
                    alpha = UNTRUSTED_ALPHA
                }
            }
        layout(nlp, s)
        try {
            wm.addView(nv, nlp)
            view = nv
            params = nlp
            style = s
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menampilkan crosshair", e)
        }
    }

    fun hide() {
        val v = view ?: return
        adjusting = false
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup crosshair", e)
        }
        view = null
        params = null
        style = null
    }

    /** Mulai mode geser; false bila crosshair tidak sedang tampil. */
    fun startAdjust(): Boolean {
        val v = view ?: return false
        val lp = params ?: return false
        if (adjusting) return true
        adjusting = true
        v.adjusting = true
        lp.flags = FLAGS
        v.setOnTouchListener(DragListener())
        style?.let { layout(lp, it) }
        update(v, lp)
        return true
    }

    /** Akhiri mode geser tanpa menyimpan (mis. keluar game). */
    fun stopAdjust() {
        val v = view ?: return
        val lp = params ?: return
        if (!adjusting) return
        adjusting = false
        v.adjusting = false
        v.setOnTouchListener(null)
        lp.flags = FLAGS or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        style?.let { layout(lp, it) }
        update(v, lp)
    }

    /** Ukuran jendela dari gambar (mode geser: minimal ADJUST_DP supaya mudah dipegang) dan geser. */
    private fun layout(lp: WindowManager.LayoutParams, s: Crosshair.Style) {
        val side = Crosshair.windowPx(Crosshair.geometry(s), density, if (adjusting) dp(ADJUST_DP) else 0)
        lp.width = side
        lp.height = side
        lp.x = Math.round(s.offsetX * density)
        lp.y = Math.round(s.offsetY * density)
    }

    private fun update(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm.updateViewLayout(v, lp)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memperbarui crosshair", e)
        }
    }

    private fun screenSize(): Pair<Int, Int> {
        val b = wm.maximumWindowMetrics.bounds
        return b.width() to b.height()
    }

    /** Geser = pindah (tetap di dalam layar); ketuk tanpa geser = simpan posisi dan selesai. */
    private inner class DragListener : View.OnTouchListener {
        private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false

        override fun onTouch(v: View, ev: MotionEvent): Boolean {
            val lp = params ?: return false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!dragging && OverlayPosition.isDrag(dx, dy, slop)) dragging = true
                    if (dragging) {
                        val (w, h) = screenSize()
                        val maxPx = Math.round(Crosshair.OFFSET_MAX * density)
                        lp.x = (startX + dx.toInt()).coerceIn(-minOf(w / 2, maxPx), minOf(w / 2, maxPx))
                        lp.y = (startY + dy.toInt()).coerceIn(-minOf(h / 2, maxPx), minOf(h / 2, maxPx))
                        update(v, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        val x = Crosshair.offsetDp(lp.x, density)
                        val y = Crosshair.offsetDp(lp.y, density)
                        stopAdjust()
                        onAdjusted(x, y)
                    }
                    dragging = false
                }
                MotionEvent.ACTION_CANCEL -> dragging = false
            }
            return true
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    /** Menggambar crosshair di tengah view; mode geser menambah kotak putus-putus sebagai pegangan. */
    private class CrosshairView(ctx: Context) : View(ctx) {
        private val density = ctx.resources.displayMetrics.density
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
        private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val box =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f * density
                color = 0xCC7EDB7B.toInt()
                pathEffect = DashPathEffect(floatArrayOf(8f * density, 6f * density), 0f)
            }
        private val boxFill = Paint().apply { color = 0x33000000 }
        private val rect = RectF()

        var style: Crosshair.Style = Crosshair.Style.DEFAULT
            set(v) {
                field = v
                invalidate()
            }

        var adjusting = false
            set(v) {
                field = v
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            if (adjusting) {
                val inset = box.strokeWidth
                rect.set(inset, inset, width - inset, height - inset)
                val r = 12f * density
                canvas.drawRoundRect(rect, r, r, boxFill)
                canvas.drawRoundRect(rect, r, r, box)
            }
            drawCrosshair(canvas, cx, cy, style, density, line, edge, fill)
        }
    }

    companion object {
        private const val TAG = "IngresPartsCrosshair"
        private const val FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        /** Batas opasitas jendela yang sentuhannya masih tembus (Android 12+, bukan trusted overlay). */
        private const val UNTRUSTED_ALPHA = 0.8f
        /** Sisi minimal jendela saat mode geser (dp). */
        private const val ADJUST_DP = 96

        /**
         * Gambar crosshair [s] berpusat di ([cx], [cy]) dengan skala [scale] px per dp. Dipakai
         * overlay dan pratinjau di halaman pengaturan.
         */
        fun drawCrosshair(canvas: Canvas, cx: Float, cy: Float, s: Crosshair.Style, scale: Float, line: Paint, edge: Paint, fill: Paint) {
            val g = Crosshair.geometry(s)
            val stroke = g.stroke * scale
            val out = Crosshair.OUTLINE * scale
            // Digambar penuh lalu lapisannya dibuat transparan sesuai opasitas, supaya garis tepi
            // tidak tembus menggelapkan warna crosshair.
            val opaque = Color.BLACK or s.color
            val black = Color.BLACK
            line.strokeWidth = stroke
            line.color = opaque
            fill.color = opaque
            edge.strokeWidth = stroke + 2f * out
            edge.color = black
            val layer = canvas.saveLayerAlpha(null, s.outlineAlpha())
            val l = g.lines
            if (s.outline) {
                // Garis tepi: garis hitam lebih tebal dan sedikit lebih panjang di kedua ujung.
                var i = 0
                while (i + 3 < l.size) {
                    val dx = l[i + 2] - l[i]
                    val dy = l[i + 3] - l[i + 1]
                    val len = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
                    val ex = if (len > 0f) dx / len * Crosshair.OUTLINE else 0f
                    val ey = if (len > 0f) dy / len * Crosshair.OUTLINE else 0f
                    canvas.drawLine(
                        cx + (l[i] - ex) * scale,
                        cy + (l[i + 1] - ey) * scale,
                        cx + (l[i + 2] + ex) * scale,
                        cy + (l[i + 3] + ey) * scale,
                        edge,
                    )
                    i += 4
                }
                if (g.circle > 0f) canvas.drawCircle(cx, cy, g.circle * scale, edge)
                if (g.dot > 0f) {
                    fill.color = black
                    canvas.drawCircle(cx, cy, (g.dot + Crosshair.OUTLINE) * scale, fill)
                    fill.color = opaque
                }
            }
            var i = 0
            while (i + 3 < l.size) {
                canvas.drawLine(cx + l[i] * scale, cy + l[i + 1] * scale, cx + l[i + 2] * scale, cy + l[i + 3] * scale, line)
                i += 4
            }
            if (g.circle > 0f) canvas.drawCircle(cx, cy, g.circle * scale, line)
            if (g.dot > 0f) canvas.drawCircle(cx, cy, g.dot * scale, fill)
            canvas.restoreToCount(layer)
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.IThermalService
import android.os.Looper
import android.os.ServiceManager
import android.os.Temperature
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView
import org.ingres.parts.logic.OverlayPosition
import org.ingres.parts.logic.Readings

/**
 * Overlay kecil (bawaan di pojok kiri atas): FPS layar, suhu CPU, dan suhu baterai, diperbarui
 * tiap detik. FPS dari sde-crtc-0/measured_fps (frame yang benar-benar dikirim ke panel),
 * suhu CPU dari thermal HAL (izin DEVICE_POWER), suhu baterai dari BatteryManager.
 * Bisa digeser ke mana saja; posisi disimpan sebagai permil layar (OverlayPosition) supaya
 * tetap pas saat layar diputar. Sentuhan di luar overlay tetap sampai ke game.
 */
class FpsOverlay(private val ctx: Context, private val prefs: PartsPrefs) {
    private val handler = Handler(Looper.getMainLooper())
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private var view: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private val thermal: IThermalService? =
        try {
            // Nama layanan sama dengan Context.THERMAL_SERVICE (konstanta tersembunyi).
            IThermalService.Stub.asInterface(ServiceManager.getService("thermalservice"))
        } catch (e: Exception) {
            Log.w(TAG, "Layanan thermal tidak tersedia", e)
            null
        }

    private val tick =
        object : Runnable {
            override fun run() {
                view?.text = currentText()
                handler.postDelayed(this, INTERVAL_MS)
            }
        }

    fun show() {
        if (view != null) return
        val tv =
            object : TextView(ctx) {
                // Layar diputar: hitung ulang posisi dari permil yang tersimpan.
                override fun onConfigurationChanged(newConfig: Configuration?) {
                    super.onConfigurationChanged(newConfig)
                    post { place() }
                }
            }.apply {
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.MONOSPACE
                val pad = dp(6)
                setPadding(pad, dp(3), pad, dp(3))
                background =
                    GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(0x99000000.toInt())
                    }
                text = currentText()
                setOnTouchListener(DragListener())
            }
        // Tanpa FLAG_NOT_TOUCHABLE supaya bisa digeser; FLAG_NOT_FOCUSABLE membuat sentuhan
        // di luar overlay tetap diteruskan ke aplikasi/game di bawahnya.
        val lp =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                title = "IngresPartsOverlay"
            }
        applyPlacement(tv, lp)
        try {
            wm.addView(tv, lp)
            view = tv
            params = lp
            handler.postDelayed(tick, INTERVAL_MS)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menampilkan overlay", e)
        }
    }

    fun hide() {
        val v = view ?: return
        handler.removeCallbacks(tick)
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup overlay", e)
        }
        view = null
        params = null
    }

    private fun screenSize(): Pair<Int, Int> {
        val b = wm.maximumWindowMetrics.bounds
        return b.width() to b.height()
    }

    /** Ukuran overlay; sebelum tampil pertama kali diukur dari teksnya. */
    private fun viewSize(v: View): Pair<Int, Int> {
        if (v.width > 0 && v.height > 0) return v.width to v.height
        val unspecified = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        v.measure(unspecified, unspecified)
        return v.measuredWidth to v.measuredHeight
    }

    /** Posisi tersimpan (permil), atau pojok kiri atas kalau belum pernah digeser. */
    private fun applyPlacement(v: View, lp: WindowManager.LayoutParams) {
        val px = prefs.overlayX
        val py = prefs.overlayY
        if (!OverlayPosition.isSet(px, py)) {
            lp.x = dp(12)
            lp.y = dp(36)
            return
        }
        val (w, h) = screenSize()
        val (vw, vh) = viewSize(v)
        lp.x = OverlayPosition.toPx(px, w, vw)
        lp.y = OverlayPosition.toPx(py, h, vh)
    }

    private fun place() {
        val v = view ?: return
        val lp = params ?: return
        applyPlacement(v, lp)
        update(v, lp)
    }

    private fun update(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm.updateViewLayout(v, lp)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memindah overlay", e)
        }
    }

    /** Geser = pindah overlay (tetap di dalam layar); posisi disimpan saat dilepas. */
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
                        lp.x = OverlayPosition.clampPx(startX + dx.toInt(), w, v.width)
                        lp.y = OverlayPosition.clampPx(startY + dy.toInt(), h, v.height)
                        update(v, lp)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        val (w, h) = screenSize()
                        prefs.overlayX = OverlayPosition.toPermille(lp.x, w, v.width)
                        prefs.overlayY = OverlayPosition.toPermille(lp.y, h, v.height)
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP) {
                        v.performClick()
                    }
                    dragging = false
                }
            }
            return true
        }
    }

    private fun currentText(): String {
        val fps = Readings.parseFps(SysNodes.read(SysNodes.NODE_FPS))
        return "FPS ${Readings.formatFps(fps)}  CPU ${Readings.formatTemp(cpuTemp())}  BAT ${Readings.formatTemp(batteryTemp())}"
    }

    /** Suhu CPU (derajat C) dari thermal HAL, NaN bila tidak ada. Aman dari thread mana pun. */
    fun cpuTemp(): Float {
        val temps: Array<Temperature> =
            try {
                thermal?.currentTemperatures ?: return Float.NaN
            } catch (e: Exception) {
                return Float.NaN
            }
        return Readings.pickCpuTemp(
            Array(temps.size) { temps[it].name ?: "" },
            IntArray(temps.size) { temps[it].type },
            FloatArray(temps.size) { temps[it].value },
            Temperature.TYPE_CPU,
        )
    }

    private fun batteryTemp(): Float {
        val i: Intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return Float.NaN
        val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return if (t == Int.MIN_VALUE) Float.NaN else t / 10f
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    private companion object {
        const val TAG = "IngresPartsOverlay"
        const val INTERVAL_MS = 1000L
    }
}

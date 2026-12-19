/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.WindowManager
import org.ingres.parts.charging.BlissChargingAnimationView
import org.ingres.parts.charging.ChargingStyles
import org.ingres.parts.charging.RrChargingView

/**
 * Animasi charger: diputar sekali setiap charger dicolok, di atas layar kunci dan aplikasi.
 * Gaya-gayanya dari ResurrectedRemix OS (lihat charging/). Jendelanya tidak menerima sentuhan
 * (trusted overlay, sentuhan tembus ke bawah) dan ditutup sendiri setelah animasi selesai, saat
 * charger dicabut, atau saat layar mati. Semua panggilan di thread utama.
 */
class ChargingAnimation(private val ctx: Context) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val pm = ctx.getSystemService(PowerManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var pendingStyle = ChargingStyles.NONE

    private val showPending = Runnable { show(pendingStyle) }
    private val timeout = Runnable { hide() }

    /** Charger baru dicolok. [wake] = nyalakan layar bila sedang mati (seperti HyperOS). */
    fun onPowerConnected(style: String, wake: Boolean) {
        handler.removeCallbacks(showPending)
        if (style == ChargingStyles.NONE) return
        if (pm?.isInteractive != true) {
            if (!wake) return
            try {
                pm?.wakeUp(SystemClock.uptimeMillis(), PowerManager.WAKE_REASON_PLUGGED_IN, WAKE_DETAILS)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menyalakan layar untuk animasi charger", e)
                return
            }
        }
        // Tunggu sebentar: layar menyala dan charger selesai negosiasi daya (label watt).
        pendingStyle = style
        handler.postDelayed(showPending, SETTLE_MS)
    }

    fun onPowerDisconnected() {
        handler.removeCallbacks(showPending)
        hide()
    }

    fun onScreenOff() {
        handler.removeCallbacks(showPending)
        hide()
    }

    /** Pratinjau dari halaman pengaturan (langsung, tanpa menunggu charger). */
    fun preview(style: String) {
        handler.removeCallbacks(showPending)
        show(style)
    }

    val isShowing: Boolean
        get() = view != null

    private fun show(style: String) {
        hide()
        val v =
            try {
                ChargingStyles.create(ctx, style)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal membuat animasi charger $style", e)
                null
            } ?: return
        val sticky =
            try {
                ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            } catch (e: Exception) {
                null
            }
        val level = levelOf(sticky)
        val watts = ChargingStyles.watts(sticky)
        val speed = ChargingStyles.speed(watts)
        val lp =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                // Sama dengan riak charger SystemUI: tampil di atas layar kunci.
                WindowManager.LayoutParams.TYPE_NAVIGATION_BAR_PANEL,
                FLAGS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                title = "IngresPartsChargingAnimation"
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
                try {
                    setTrustedOverlay()
                } catch (e: Throwable) {
                    alpha = UNTRUSTED_ALPHA
                }
            }
        try {
            wm.addView(v, lp)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menampilkan animasi charger", e)
            return
        }
        view = v
        val end = Runnable { if (view === v) hide() }
        try {
            when (v) {
                is RrChargingView -> {
                    v.level = level
                    v.speed = speed
                    v.label = ChargingStyles.label(ctx, speed, watts)
                    v.play(end)
                }
                is BlissChargingAnimationView -> {
                    v.configure(ChargingStyles.blissStyle(style), level, end)
                    v.startAnimation()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Animasi charger gagal diputar", e)
            hide()
            return
        }
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, MAX_SHOW_MS)
    }

    fun hide() {
        handler.removeCallbacks(timeout)
        val v = view ?: return
        // Dikosongkan dulu: RrChargingView memanggil end saat dilepas dari jendela.
        view = null
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup animasi charger", e)
        }
    }

    private fun levelOf(sticky: Intent?): Int {
        if (sticky == null) return 0
        val level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 0
    }

    private companion object {
        const val TAG = "IngresParts"
        const val WAKE_DETAILS = "org.ingres.parts:charging"
        const val SETTLE_MS = 700L
        // Batas pengaman bila animasi tidak memanggil selesai (gaya terlama ~6 detik).
        const val MAX_SHOW_MS = 12_000L
        const val UNTRUSTED_ALPHA = 0.8f
        const val FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
    }
}

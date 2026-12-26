/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.Surface
import android.view.WindowManager
import org.ingres.parts.logic.GlowStyle
import org.ingres.parts.logic.TriggerAction

/**
 * Cahaya di tepi layar, tepat di sebelah tombol bahu, selama tombolnya ditekan. Jendelanya tanpa
 * sentuhan dan baru dibuat saat ditekan; setelah padam dibiarkan sebentar supaya tekanan beruntun di
 * game tidak membuat jendela berulang-ulang. Dipanggil di thread utama.
 */
class TriggerGlow(private val ctx: Context, private val prefs: PartsPrefs) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val slots = mapOf(TriggerAction.KEY_UPPER to Slot(), TriggerAction.KEY_LOWER to Slot())

    /** Layar diputar selagi cahayanya menyala: pindahkan supaya tetap di sebelah tombolnya. */
    private val turned =
        object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit

            override fun onDisplayChanged(displayId: Int) {
                if (displayId == Display.DEFAULT_DISPLAY) slots.values.forEach { it.follow() }
            }
        }
    private var listening = false

    private fun listen() {
        val want = slots.values.any { it.shown }
        if (want == listening) return
        val dm = ctx.getSystemService(DisplayManager::class.java) ?: return
        listening = want
        if (want) dm.registerDisplayListener(turned, main) else dm.unregisterDisplayListener(turned)
    }

    /** Tombol bahu ditekan atau dilepas. */
    fun key(keyCode: Int, down: Boolean) {
        val s = prefs.glow
        val slot = slots[keyCode] ?: return
        if (!down) slot.release()
        else if (s.trigger && ctx.getSystemService(PowerManager::class.java)?.isInteractive != false) slot.press(s, keyCode)
    }

    /** Halaman setelan: nyalakan sebentar dengan gaya yang sedang diatur. */
    fun preview(style: GlowStyle, keyCode: Int) {
        val slot = slots[keyCode] ?: return
        slot.press(style, keyCode)
        slot.release(PREVIEW_MS)
    }

    fun hide() = slots.values.forEach { it.remove() }

    private inner class Slot {
        private var view: EdgeGlowView? = null
        private var pressedAt = 0L
        private var last: Pair<GlowStyle, Int>? = null
        val shown
            get() = view != null

        private val removeLater = Runnable { remove() }
        /** Kabar "dilepas" hilang (mis. layanan dimatikan saat ditekan). */
        private val timeout = Runnable { release() }

        fun press(s: GlowStyle, keyCode: Int) {
            main.removeCallbacks(removeLater)
            main.removeCallbacks(timeout)
            val lp = params(s, keyCode)
            var v = view
            try {
                if (v == null) {
                    v = EdgeGlowView(ctx)
                    wm.addView(v, lp.first)
                    view = v
                } else if (!same(v.layoutParams as WindowManager.LayoutParams, lp.first)) {
                    wm.updateViewLayout(v, lp.first)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Cahaya tombol bahu tidak bisa ditampilkan", e)
                return
            }
            v.edge = lp.second
            last = s to keyCode
            listen()
            v.color = s.color
            v.strength = s.alpha / 100f
            pressedAt = android.os.SystemClock.uptimeMillis()
            v.animateTo(1f, GROW_MS)
            main.postDelayed(timeout, TIMEOUT_MS)
        }

        /** Layar diputar: letakkan lagi di sebelah tombol yang sama. */
        fun follow() {
            val v = view ?: return
            val (s, keyCode) = last ?: return
            val lp = params(s, keyCode)
            if (v.edge == lp.second && same(v.layoutParams as WindowManager.LayoutParams, lp.first)) return
            try {
                wm.updateViewLayout(v, lp.first)
                v.edge = lp.second
            } catch (e: Exception) {
                Log.w(TAG, "Cahaya tombol bahu tidak bisa dipindah", e)
            }
        }

        /** @param hold cahaya bertahan paling tidak selama ini sejak ditekan */
        fun release(hold: Long = MIN_MS) {
            main.removeCallbacks(timeout)
            val v = view ?: return
            val wait = maxOf(0L, pressedAt + hold - android.os.SystemClock.uptimeMillis())
            main.removeCallbacks(removeLater)
            if (wait == 0L) v.animateTo(0f, FADE_MS)
            else main.postDelayed({ if (view === v && pressedAt + hold <= android.os.SystemClock.uptimeMillis()) v.animateTo(0f, FADE_MS) }, wait)
            main.postDelayed(removeLater, wait + FADE_MS + LINGER_MS)
        }

        fun remove() {
            main.removeCallbacks(removeLater)
            main.removeCallbacks(timeout)
            val v = view ?: return
            view = null
            listen()
            try {
                wm.removeViewImmediate(v)
            } catch (e: Exception) {
                Log.w(TAG, "Cahaya tombol bahu tidak bisa ditutup", e)
            }
        }
    }

    private fun same(a: WindowManager.LayoutParams, b: WindowManager.LayoutParams) =
        a.x == b.x && a.y == b.y && a.width == b.width && a.height == b.height

    private fun params(s: GlowStyle, keyCode: Int): Pair<WindowManager.LayoutParams, Int> {
        val b = wm.maximumWindowMetrics.bounds
        val rotation =
            ctx.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val at = s.placeKey(keyCode, rotation, b.width(), b.height())
        val lp =
            WindowManager.LayoutParams(
                at.w,
                at.h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                title = "IngresPartsTriggerGlow"
                trusted()
                gravity = Gravity.TOP or Gravity.LEFT
                x = at.x
                y = at.y
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            }
        return lp to at.edge
    }

    private companion object {
        const val TAG = "IngresParts"
        const val GROW_MS = 110L
        const val FADE_MS = 320L
        /** Ketukan sangat singkat tetap terlihat. */
        const val MIN_MS = 140L
        const val LINGER_MS = 3000L
        const val PREVIEW_MS = 900L
        const val TIMEOUT_MS = 30_000L
    }
}

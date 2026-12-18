/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Banner kecil gaya HyperOS di atas tengah layar selama game (mis. pengingat istirahat): kapsul
 * gelap dengan ikon bulat hijau, judul, dan keterangan. Muncul perlahan, hilang sendiri setelah
 * [SHOW_MS]. Tidak menerima sentuhan (trusted overlay) supaya game tetap bisa dimainkan.
 */
class GameBanner(private val ctx: Context) {
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null
    private val hideRunnable = Runnable { fadeOut() }

    fun show(icon: Int, heading: String, body: String) {
        hideNow()
        val root =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(8), dp(18), dp(8))
                background =
                    GradientDrawable().apply {
                        cornerRadius = dp(28).toFloat()
                        setColor(PANEL)
                        setStroke(dp(1), STROKE)
                    }
                alpha = 0f
            }
        val bubble =
            FrameLayout(ctx).apply {
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT) }
            }
        bubble.addView(
            ImageView(ctx).apply {
                setImageResource(icon)
                setColorFilter(ON_ACCENT)
            },
            FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER),
        )
        root.addView(bubble, LinearLayout.LayoutParams(dp(36), dp(36)))
        val texts =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
            }
        texts.addView(
            TextView(ctx).apply {
                this.text = heading
                setTextColor(TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            },
        )
        texts.addView(
            TextView(ctx).apply {
                this.text = body
                setTextColor(SUBTEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            },
        )
        root.addView(texts)
        val lp =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(18)
                title = "IngresPartsBanner"
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                try {
                    setTrustedOverlay()
                } catch (e: Throwable) {
                    alpha = 0.8f
                }
            }
        try {
            wm.addView(root, lp)
            view = root
            root.translationY = -dp(16).toFloat()
            root.animate().alpha(1f).translationY(0f).setDuration(ANIM_MS).start()
            handler.postDelayed(hideRunnable, SHOW_MS)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menampilkan banner", e)
        }
    }

    private fun fadeOut() {
        val v = view ?: return
        v.animate().alpha(0f).translationY(-dp(16).toFloat()).setDuration(ANIM_MS).withEndAction { hideNow() }.start()
    }

    fun hideNow() {
        handler.removeCallbacks(hideRunnable)
        val v = view ?: return
        view = null
        v.animate().cancel()
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup banner", e)
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    companion object {
        private const val TAG = "IngresParts"
        private const val SHOW_MS = 7000L
        private const val ANIM_MS = 250L
        // Warna gaya HyperOS dengan aksen hijau Ingres Parts (sama dengan Game Toolbox).
        const val PANEL = 0xEB15181A.toInt()
        const val STROKE = 0x22FFFFFF
        const val ACCENT = 0xFF7EDB7B.toInt()
        const val ON_ACCENT = 0xFF0E2A0D.toInt()
        const val TEXT = 0xFFFFFFFF.toInt()
        const val SUBTEXT = 0xB3FFFFFF.toInt()
    }
}

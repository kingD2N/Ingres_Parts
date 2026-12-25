/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import org.ingres.parts.logic.BubbleEdgeStyle

/**
 * Penghubung ke gelembung SystemUI (tambalan bubbles/patch.py, dipasang skrip build ROM): jumlah
 * gelembung lewat Settings.Secure, buka/tutup lewat siaran yang hanya bisa dikirim aplikasi sistem.
 * ROM tanpa tambalan: halamannya tidak ditampilkan.
 */
object BubbleLink {
    private const val TAG = "IngresParts"
    private const val SYSTEMUI = "com.android.systemui"

    private fun marker(ctx: Context): String? =
        try {
            Settings.Secure.getString(ctx.contentResolver, BubbleEdgeStyle.KEY_READY)
        } catch (e: Exception) {
            Log.w(TAG, "Dukungan gelembung tidak bisa diperiksa", e)
            null
        }

    fun isSupported(ctx: Context): Boolean = BubbleEdgeStyle.isReady(marker(ctx), Build.VERSION.INCREMENTAL)

    /** ROM ini bisa membuka aplikasi sebagai gelembung (bukan hanya percakapan). */
    fun canOpenApps(ctx: Context): Boolean = isSupported(ctx) && BubbleEdgeStyle.canOpenApps(marker(ctx))

    fun setCount(ctx: Context, prefs: PartsPrefs, count: Int) {
        prefs.bubbleCount = count
        applyCount(ctx, prefs)
    }

    /** Saat app mulai (juga setelah pulihkan cadangan): samakan dengan pilihan tersimpan. */
    fun applyCount(ctx: Context, prefs: PartsPrefs) {
        val value = BubbleEdgeStyle.countValue(prefs.bubbleCount)
        try {
            val cr = ctx.contentResolver
            if (Settings.Secure.getString(cr, BubbleEdgeStyle.KEY_MAX) != value) {
                Settings.Secure.putString(cr, BubbleEdgeStyle.KEY_MAX, value)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyimpan jumlah gelembung", e)
        }
    }

    /**
     * Buka/tutup gelembung, atau buka [pkg] sebagai gelembung. [onResult] (thread utama) menerima
     * BubbleEdgeStyle.RESULT_*.
     */
    fun send(ctx: Context, pkg: String?, onResult: (Int) -> Unit) {
        val intent =
            Intent(BubbleEdgeStyle.ACTION)
                .setPackage(SYSTEMUI)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        if (pkg != null) intent.putExtra(BubbleEdgeStyle.EXTRA_PACKAGE, pkg)
        val done =
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) = onResult(resultCode)
            }
        try {
            ctx.sendOrderedBroadcast(
                intent, null, done, Handler(Looper.getMainLooper()), BubbleEdgeStyle.RESULT_NONE, null, null,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menghubungi gelembung", e)
            onResult(BubbleEdgeStyle.RESULT_NONE)
        }
    }
}

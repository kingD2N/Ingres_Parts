/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.ActivityManager
import android.content.Context
import android.content.pm.IPackageDataObserver
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reset Dolby (Alat): obat tanpa suara / HP lag karena layanan Dolby vendor (DMS) crash terus,
 * dan audio spasial yang bermasalah. Sama dengan perbaikan manual 20/12/2026:
 *  1. data aplikasi Dolby dihapus ("pm clear org.lunaris.dolby", butuh CLEAR_APP_USER_DATA,
 *     signature|installer: Ingres Parts bertanda tangan platform);
 *  2. init.ingres_parts.rc menghentikan DMS, membuang databasenya (/data/vendor/dolby), menyalakan
 *     DMS lagi, dan memulai ulang audioserver.
 * Setelan Dolby kembali ke bawaan (dax-default.xml). Dijalankan di luar thread utama.
 */
object DolbyReset {
    private const val TAG = "IngresParts"
    private const val CLEAR_TIMEOUT_S = 10L
    /** Tunggu DMS dan audioserver hidup lagi sebelum akses notifikasi Dolby dicek ulang. */
    private const val SETTLE_MS = 4_000L

    /** Aplikasi Dolby ada di ROM ini. */
    fun available(ctx: Context): Boolean =
        try {
            ctx.packageManager.getApplicationInfo(DefaultAccess.DOLBY_PKG, 0)
            true
        } catch (e: Exception) {
            false
        }

    /** @return true bila semua langkah terkirim */
    fun run(ctx: Context): Boolean {
        var ok = clearDolbyApp(ctx)
        // Nonce: init hanya terpicu bila nilai properti berubah.
        ok = SysNodes.setProp(SysNodes.PROP_DOLBY_RESET, System.currentTimeMillis().toString()) && ok
        Thread.sleep(SETTLE_MS)
        // Hapus data aplikasi bisa mencabut akses notifikasi (profil per aplikasi) dan memunculkan
        // lagi entri Dolby ganda di Setelan: dirapikan lagi seperti saat boot.
        try {
            DefaultAccess.grantDolbyListener(ctx)
            EntryPoints.hideDuplicates(ctx)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal merapikan aplikasi Dolby sesudah reset", e)
        }
        Log.i(TAG, "Reset Dolby ${if (ok) "selesai" else "sebagian gagal"}")
        return ok
    }

    private fun clearDolbyApp(ctx: Context): Boolean {
        if (!available(ctx)) return true
        val am = ctx.getSystemService(ActivityManager::class.java) ?: return false
        val done = CountDownLatch(1)
        val ok = AtomicBoolean(false)
        val observer =
            object : IPackageDataObserver.Stub() {
                override fun onRemoveCompleted(packageName: String?, succeeded: Boolean) {
                    ok.set(succeeded)
                    done.countDown()
                }
            }
        return try {
            am.clearApplicationUserData(DefaultAccess.DOLBY_PKG, observer) &&
                done.await(CLEAR_TIMEOUT_S, TimeUnit.SECONDS) && ok.get()
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menghapus data aplikasi Dolby", e)
            false
        }
    }
}

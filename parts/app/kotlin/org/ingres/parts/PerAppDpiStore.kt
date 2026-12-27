/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import org.ingres.parts.logic.PerAppDpi

/**
 * Menyimpan pilihan DPI / lebar-dp minimal / skala font per aplikasi ke Settings.Secure
 * ({@link PerAppDpi#KEY}). Framework (com.android.server.wm.PerAppDpi, dipasang lewat
 * perappdpi/patch.py) membacanya langsung saat runtime, jadi tidak perlu diterapkan ulang saat
 * boot. Setelah berubah, aplikasi sasaran dihentikan paksa supaya membaca konfigurasi baru.
 */
object PerAppDpiStore {
    private const val TAG = "IngresParts"

    /**
     * Framework ROM ini sudah ditambal (perappdpi/patch.py). Nomor build ikut dibandingkan supaya
     * penanda dari ROM sebelumnya (dirty flash) tidak ikut terbaca.
     */
    fun isSupported(ctx: Context): Boolean =
        try {
            Settings.Secure.getString(ctx.contentResolver, PerAppDpi.KEY_READY) == Build.VERSION.INCREMENTAL
        } catch (e: Exception) {
            Log.w(TAG, "Dukungan DPI per aplikasi tidak bisa diperiksa", e)
            false
        }

    /** Pilihan tiap paket sekarang (dari Settings.Secure). */
    fun read(ctx: Context): Map<String, PerAppDpi.Setting> =
        try {
            PerAppDpi.decode(Settings.Secure.getString(ctx.contentResolver, PerAppDpi.KEY))
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membaca DPI per aplikasi", e)
            emptyMap()
        }

    fun get(ctx: Context, pkg: String): PerAppDpi.Setting = read(ctx)[pkg] ?: PerAppDpi.Setting.NONE

    /** Mengganti seluruh daftar (pulihkan cadangan); hanya aplikasi yang berubah dihentikan paksa. */
    fun replaceAll(ctx: Context, map: Map<String, PerAppDpi.Setting>) {
        val old = read(ctx)
        val changed = PerAppDpi.changed(old, map)
        if (changed.isEmpty()) return
        try {
            Settings.Secure.putString(ctx.contentResolver, PerAppDpi.KEY, PerAppDpi.encode(map))
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memulihkan DPI per aplikasi", e)
            return
        }
        for (pkg in changed) if (pkg != ctx.packageName) forceStop(ctx, pkg)
    }

    /** Menyetel satu paket (bawaan = hapus), menulis Settings.Secure, lalu menghentikan paksa aplikasinya. */
    fun set(ctx: Context, pkg: String, s: PerAppDpi.Setting) {
        val value = PerAppDpi.encode(PerAppDpi.put(read(ctx), pkg, s))
        try {
            val cr = ctx.contentResolver
            if (Settings.Secure.getString(cr, PerAppDpi.KEY) != value) {
                Settings.Secure.putString(cr, PerAppDpi.KEY, value)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyimpan DPI per aplikasi", e)
            return
        }
        forceStop(ctx, pkg)
    }

    /** Paksa aplikasi mulai ulang agar override Configuration langsung dipakai. */
    private fun forceStop(ctx: Context, pkg: String) {
        try {
            ctx.getSystemService(ActivityManager::class.java)?.forceStopPackage(pkg)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menghentikan $pkg", e)
        }
    }
}

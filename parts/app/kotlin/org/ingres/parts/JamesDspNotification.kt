/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log

/**
 * Menyembunyikan notifikasi tetap JamesDSP "Pemroses audio aktif" (kanal service_status) sekali
 * saja, seperti pengguna mematikan kanal itu di Setelan > Notifikasi. JamesDSP tetap berjalan
 * (layanan latar tampil di pengelola tugas latar); peringatan lainnya dari JamesDSP tetap muncul.
 *
 * Kanal dibuat JamesDSP saat pertama berjalan, jadi dicoba saat Ingres Parts mulai dan tiap layar
 * menyala sampai berhasil. Setelah itu tidak disentuh lagi: bila pengguna menyalakan kanal itu
 * kembali, pilihannya dihormati.
 *
 * Kanal yang dimatikan lewat INotificationManager.updateNotificationChannelForPackage ditandai
 * "dikunci pengguna", jadi Android tidak menaikkan lagi tingkat kanal layanan latar itu.
 * Izin: STATUS_BAR_SERVICE (signature, app platform). Kanal dibaca lewat
 * getNotificationChannelsForPackage (boleh dengan STATUS_BAR_SERVICE); getNotificationChannelForPackage
 * di Android 16 hanya untuk uid system ("Disallowed call for uid ..."). Lewat refleksi supaya build
 * tidak gagal bila bentuk method berubah; gagal = dicoba lagi nanti.
 */
object JamesDspNotification {
    private const val TAG = "IngresParts"
    private const val CHANNEL = "service_status"

    fun hideOnce(ctx: Context, prefs: PartsPrefs) {
        if (prefs.jamesDspNotifHidden) return
        val uid =
            try {
                ctx.packageManager.getPackageUid(JamesDspPreset.PKG, PackageManager.PackageInfoFlags.of(0))
            } catch (e: PackageManager.NameNotFoundException) {
                return // ROM tanpa JamesDSP
            }
        try {
            val svc = NotificationManager::class.java.getMethod("getService").invoke(null) ?: return
            val slice =
                svc.javaClass
                    .getMethod("getNotificationChannelsForPackage", String::class.java, Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
                    .invoke(svc, JamesDspPreset.PKG, uid, false) ?: return
            val channels = slice.javaClass.getMethod("getList").invoke(slice) as? List<*> ?: return
            val ch = channels.filterIsInstance<NotificationChannel>().firstOrNull { it.id == CHANNEL }
                ?: return // JamesDSP belum pernah berjalan
            if (ch.importance != NotificationManager.IMPORTANCE_NONE) {
                ch.importance = NotificationManager.IMPORTANCE_NONE
                svc.javaClass
                    .getMethod("updateNotificationChannelForPackage", String::class.java, Int::class.javaPrimitiveType, NotificationChannel::class.java)
                    .invoke(svc, JamesDspPreset.PKG, uid, ch)
                Log.i(TAG, "Notifikasi tetap JamesDSP disembunyikan")
            }
            prefs.jamesDspNotifHidden = true
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyembunyikan notifikasi JamesDSP", e)
        }
    }
}

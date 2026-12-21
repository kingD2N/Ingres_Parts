/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemProperties
import android.service.notification.NotificationListenerService
import android.util.Log

/**
 * Akses yang selalu menyala di ROM ingres: dicek tiap boot dan diberikan lagi bila mati.
 */
object DefaultAccess {
    private const val TAG = "IngresParts"

    /**
     * Aplikasi Dolby Atmos (org.lunaris.dolby: DolbyUI, hardware/dolby Ghosuto dan cnb-aidl) memakai
     * layanan notifikasi untuk profil per aplikasi. Semua layanan notifikasi milik paket itu diberi
     * akses. Butuh MANAGE_NOTIFICATION_LISTENERS (signature, Ingres Parts bertanda tangan platform).
     * Layanan yang sudah punya akses dilewati supaya tidak diputus lalu disambung ulang.
     * ROM bisa mematikannya dengan sys.ingres.parts.dolby_listener=0 (system.prop): akses tidak
     * diberikan otomatis, pilihan pengguna diikuti (Infinity X A17, 21/12/2026: profil per aplikasi
     * Dolby membuat suara hilang dan aplikasi lag).
     * @return true bila aplikasi Dolby ada dan aksesnya sudah menyala
     */
    fun grantDolbyListener(ctx: Context): Boolean {
        if (SystemProperties.get(PROP_DOLBY_LISTENER, "1") == "0") {
            Log.i(TAG, "Akses notifikasi Dolby otomatis dimatikan ROM ($PROP_DOLBY_LISTENER=0)")
            return false
        }
        val listeners = listeners(ctx, DOLBY_PKG)
        if (listeners.isEmpty()) return false
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
        val enabled = enabledListeners(nm)
        var ok = true
        for (cn in listeners) {
            if (cn in enabled) continue
            try {
                nm.setNotificationListenerAccessGranted(cn, true)
                Log.i(TAG, "Akses notifikasi diberikan: ${cn.flattenToShortString()}")
            } catch (e: Exception) {
                Log.e(TAG, "Gagal memberi akses notifikasi ke ${cn.flattenToShortString()}", e)
                ok = false
            }
        }
        return ok
    }

    /** Layanan notifikasi yang sedang punya akses (System API, butuh MANAGE_NOTIFICATION_LISTENERS). */
    private fun enabledListeners(nm: NotificationManager): Set<ComponentName> =
        try {
            nm.enabledNotificationListeners.toSet()
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca daftar akses notifikasi", e)
            emptySet()
        }

    private fun listeners(ctx: Context, pkg: String): List<ComponentName> =
        try {
            ctx.packageManager
                .queryIntentServices(Intent(NotificationListenerService.SERVICE_INTERFACE).setPackage(pkg), 0)
                .mapNotNull { it.serviceInfo }
                .filter { it.permission == android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE }
                .map { ComponentName(it.packageName, it.name) }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca layanan notifikasi $pkg", e)
            emptyList()
        }

    const val DOLBY_PKG = "org.lunaris.dolby"
    const val PROP_DOLBY_LISTENER = "sys.ingres.parts.dolby_listener"
}

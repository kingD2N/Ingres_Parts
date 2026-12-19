/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.util.Log

/**
 * Akses yang menyala bawaan di ROM ingres. Diberikan sekali; sesudahnya pengguna bebas
 * mematikannya di Setelan (tidak diberikan ulang).
 */
object DefaultAccess {
    private const val TAG = "IngresParts"

    /**
     * Aplikasi Dolby Atmos (org.lunaris.dolby: DolbyUI, hardware/dolby Ghosuto dan cnb-aidl) memakai
     * layanan notifikasi untuk profil per aplikasi. Semua layanan notifikasi milik paket itu diberi
     * akses. Butuh MANAGE_NOTIFICATION_LISTENERS (signature, Ingres Parts bertanda tangan platform).
     * @return true bila aplikasi Dolby ada dan aksesnya sudah diberikan
     */
    fun grantDolbyListener(ctx: Context): Boolean {
        val listeners = listeners(ctx, DOLBY_PKG)
        if (listeners.isEmpty()) return false
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return false
        var ok = true
        for (cn in listeners) {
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
}

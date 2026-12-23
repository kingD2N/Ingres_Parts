/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.os.UserHandle
import android.util.Log
import org.ingres.parts.ui.PartsActivity

/**
 * Notifikasi Ingres Parts: peringatan baterai (suhu, boros saat layar mati, cas selesai), laporan
 * sesi game, dan status pengisian. Boleh dipanggil dari thread mana pun.
 */
object Notifier {
    private const val TAG = "IngresParts"
    const val CHANNEL = "battery_alerts"
    const val ID_TEMP = 1001
    const val ID_DRAIN = 1002
    const val ID_GAME_REPORT = 1003
    /** Notifikasi tetap selama dicas (ChargeNotifier). */
    const val ID_CHARGING = 1004
    /** Cas selesai: penuh atau mencapai batas cas. */
    const val ID_CHARGE_DONE = 1005
    /** Kalibrasi baterai: tahap berikutnya / selesai. */
    const val ID_CALIB = 1006
    /** Laporan sesi game: tanpa suara (muncul saat keluar game). */
    const val CHANNEL_GAME = "game_reports"
    /** Status pengisian: tanpa suara, diperbarui selama dicas. */
    const val CHANNEL_CHARGING = "charging_status"

    /** Extra intent PartsActivity: halaman yang dibuka (SCREEN_HISTORY). */
    const val EXTRA_SCREEN = "org.ingres.parts.extra.SCREEN"
    const val SCREEN_HISTORY = "history"
    const val SCREEN_REPORTS = "game_reports"
    const val SCREEN_BATTERY = "battery"
    const val SCREEN_CALIB = "calibration"

    fun ensure(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        try {
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = ctx.getString(R.string.notif_channel_desc) },
                )
            }
            if (nm.getNotificationChannel(CHANNEL_GAME) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_GAME, ctx.getString(R.string.notif_channel_game), NotificationManager.IMPORTANCE_LOW)
                        .apply { description = ctx.getString(R.string.notif_channel_game_desc) },
                )
            }
            if (nm.getNotificationChannel(CHANNEL_CHARGING) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_CHARGING, ctx.getString(R.string.notif_channel_charging), NotificationManager.IMPORTANCE_LOW)
                        .apply {
                            description = ctx.getString(R.string.notif_channel_charging_desc)
                            setShowBadge(false)
                        },
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membuat channel notifikasi", e)
        }
        grantSelf(ctx)
    }

    /**
     * POST_NOTIFICATIONS izin runtime: app platform memberikannya ke dirinya sendiri
     * (GRANT_RUNTIME_PERMISSIONS). grantRuntimePermission adalah System API, dipanggil lewat
     * refleksi supaya gagal dengan aman bila bentuknya berubah di versi Android lain.
     */
    private fun grantSelf(ctx: Context) {
        if (ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        try {
            val pm = ctx.packageManager
            pm.javaClass
                .getMethod("grantRuntimePermission", String::class.java, String::class.java, UserHandle::class.java)
                .invoke(pm, ctx.packageName, Manifest.permission.POST_NOTIFICATIONS, Process.myUserHandle())
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memberi izin notifikasi", e)
        }
    }

    /**
     * Aman dari thread mana pun.
     * @param openScreen halaman yang dibuka saat notifikasi diketuk, null = halaman utama
     * @param alertOnce tanpa bunyi bila notifikasi dengan id ini masih tampil (mis. proses mulai ulang)
     */
    fun post(
        ctx: Context,
        id: Int,
        title: String,
        text: String,
        openScreen: String?,
        channel: String = CHANNEL,
        alertOnce: Boolean = false,
    ) {
        ensure(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val n =
            Notification.Builder(ctx, channel)
                .setSmallIcon(R.drawable.ic_stat_parts)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setContentIntent(contentIntent(ctx, id, openScreen))
                .setAutoCancel(true)
                .setOnlyAlertOnce(alertOnce)
                .build()
        try {
            nm.notify(id, n)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menampilkan notifikasi", e)
        }
    }

    /**
     * Notifikasi tetap selama dicas (channel status pengisian, tanpa suara): persen baterai sebagai
     * bilah progres. Diperbarui di tempat (id sama), jadi tidak berbunyi lagi.
     */
    fun postCharging(ctx: Context, title: String, text: String, subText: String?, level: Int) {
        ensure(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        val b =
            Notification.Builder(ctx, CHANNEL_CHARGING)
                .setSmallIcon(R.drawable.ic_stat_parts)
                .setContentTitle(title)
                .setContentText(text)
                .setProgress(100, level.coerceIn(0, 100), false)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setContentIntent(contentIntent(ctx, ID_CHARGING, SCREEN_BATTERY))
        if (subText != null) b.setSubText(subText)
        try {
            nm.notify(ID_CHARGING, b.build())
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menampilkan notifikasi", e)
        }
    }

    fun cancel(ctx: Context, vararg ids: Int) {
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        for (id in ids) {
            try {
                nm.cancel(id)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal menghapus notifikasi", e)
            }
        }
    }

    private fun contentIntent(ctx: Context, id: Int, openScreen: String?): PendingIntent {
        val intent =
            Intent(ctx, PartsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (openScreen != null) putExtra(EXTRA_SCREEN, openScreen) }
        return PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

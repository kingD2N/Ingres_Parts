/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.util.Log
import android.webkit.WebView
import org.ingres.parts.logic.FreezeList

/**
 * Bekukan aplikasi (Alat > Bekukan aplikasi): aplikasi dinonaktifkan untuk pengguna ini
 * (COMPONENT_ENABLED_STATE_DISABLED_USER, sama dengan "Nonaktifkan" di info aplikasi). Selama beku
 * aplikasi tidak berjalan, tidak memakai baterai, dan hilang dari layar utama; data dan login tetap.
 * Izin CHANGE_COMPONENT_ENABLED_STATE sudah dimiliki aplikasi platform ini, jadi tanpa root.
 *
 * Panggilan ke PackageManager bisa lambat: jalankan di luar thread utama, kecuali [open].
 */
object AppFreezer {
    private const val TAG = "IngresParts"

    fun isFrozen(pm: PackageManager, pkg: String): Boolean =
        try {
            when (pm.getApplicationEnabledSetting(pkg)) {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED,
                -> true
                else -> false
            }
        } catch (e: IllegalArgumentException) {
            false
        }

    /** null bila aplikasi tidak terpasang; aplikasi beku tetap ditemukan. */
    fun info(pm: PackageManager, pkg: String): ApplicationInfo? =
        try {
            pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_DISABLED_COMPONENTS.toLong()))
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    /** Aplikasi yang sedang dipegang sistem: launcher, keyboard, telepon, WebView, admin perangkat. */
    fun rolesInUse(ctx: Context): Set<String> {
        val out = HashSet<String>()
        fun add(name: String, read: () -> Unit) {
            try {
                read()
            } catch (e: Exception) {
                Log.w(TAG, "Bekukan: $name tidak terbaca", e)
            }
        }
        add("launcher") {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            ctx.packageManager.resolveActivity(home, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                ?.activityInfo?.packageName?.let { out += it }
        }
        add("keyboard") {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')?.takeIf { it.isNotEmpty() }?.let { out += it }
        }
        add("telepon") {
            val tm = ctx.getSystemService(TelecomManager::class.java)
            tm?.defaultDialerPackage?.let { out += it }
            tm?.systemDialerPackage?.let { out += it }
        }
        add("WebView") { WebView.getCurrentWebViewPackage()?.packageName?.let { out += it } }
        add("admin perangkat") {
            ctx.getSystemService(DevicePolicyManager::class.java)?.activeAdmins?.forEach { out += it.packageName }
        }
        return out
    }

    fun isProtected(ai: ApplicationInfo, roles: Set<String>): Boolean =
        (ai.flags and ApplicationInfo.FLAG_PERSISTENT) != 0 || FreezeList.isProtected(ai.packageName, ai.uid, roles)

    /** @return true bila aplikasi sekarang beku */
    fun freeze(ctx: Context, pkg: String, roles: Set<String> = rolesInUse(ctx)): Boolean {
        val pm = ctx.packageManager
        val ai = info(pm, pkg) ?: return false
        if (isFrozen(pm, pkg)) return true
        // Diperiksa lagi setiap kali: keyboard atau launcher bisa diganti setelah masuk daftar.
        if (isProtected(ai, roles)) {
            Log.w(TAG, "Tidak dibekukan, sedang dipakai sistem: $pkg")
            return false
        }
        return try {
            // Tanpa DONT_KILL_APP: prosesnya langsung dihentikan.
            pm.setApplicationEnabledSetting(pkg, PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER, 0)
            isFrozen(pm, pkg)
        } catch (e: Exception) {
            // Mis. dikunci admin perangkat, atau paket wajib di Android 17.
            Log.w(TAG, "Gagal membekukan $pkg", e)
            false
        }
    }

    /** @return true bila aplikasi sekarang aktif */
    fun unfreeze(ctx: Context, pkg: String): Boolean {
        val pm = ctx.packageManager
        if (info(pm, pkg) == null) return false
        if (!isFrozen(pm, pkg)) return true
        return try {
            // DONT_KILL_APP: tanpa ini Android menghentikan aplikasi sesaat setelah diaktifkan,
            // tepat ketika sedang dibuka.
            pm.setApplicationEnabledSetting(pkg, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
            !isFrozen(pm, pkg)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengaktifkan $pkg", e)
            false
        }
    }

    /** Aktifkan lalu buka. @return false bila tidak bisa dibuka (tidak punya layar sendiri) */
    fun open(ctx: Context, pkg: String): Boolean {
        if (!unfreeze(ctx, pkg)) return false
        return try {
            val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            true
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membuka $pkg", e)
            false
        }
    }

    /**
     * Bekukan semua aplikasi di daftar yang tidak dikunci.
     * @param auto bekukan otomatis: aplikasi di [keep], yang sedang dipakai, dan yang punya
     *     notifikasi dilewati sesuai setelan
     * @return jumlah aplikasi yang baru dibekukan
     */
    fun freezeAll(ctx: Context, prefs: PartsPrefs, auto: Boolean, keep: Set<String> = emptySet()): Int {
        val pm = ctx.packageManager
        val list = prefs.freezeList.filter { !it.value && info(pm, it.key) != null && !isFrozen(pm, it.key) }
        if (list.isEmpty()) return 0
        val roles = rolesInUse(ctx)
        val busy = if (auto && prefs.freezeSkipBusy) CacheCleaner.inUse(ctx) + keep else emptySet()
        val notifying = if (auto && prefs.freezeSkipNotif) notifying(ctx) else emptySet()
        var n = 0
        for ((pkg, locked) in list) {
            if (FreezeList.shouldFreeze(locked, auto, pkg in busy, pkg in notifying) && freeze(ctx, pkg, roles)) n++
        }
        Log.i(TAG, "Bekukan${if (auto) " otomatis" else " semua"}: $n dari ${list.size} aplikasi")
        return n
    }

    fun unfreezeAll(ctx: Context, prefs: PartsPrefs): Int =
        prefs.freezeList.keys.count { isFrozen(ctx.packageManager, it) && unfreeze(ctx, it) }

    /**
     * Aplikasi dengan notifikasi yang belum dihapus (INotificationManager, izin ACCESS_NOTIFICATIONS).
     * Lewat refleksi supaya build tidak gagal bila bentuknya berubah; gagal = tidak ada yang dilewati.
     */
    private fun notifying(ctx: Context): Set<String> =
        try {
            val svc = NotificationManager::class.java.getMethod("getService").invoke(null)
            val all =
                svc.javaClass
                    .getMethod("getActiveNotificationsWithAttribution", String::class.java, String::class.java)
                    .invoke(svc, ctx.packageName, null) as? Array<*>
            all.orEmpty().filterIsInstance<StatusBarNotification>().filter { it.isClearable }.map { it.packageName }.toSet()
        } catch (e: Exception) {
            Log.w(TAG, "Daftar notifikasi tidak terbaca", e)
            emptySet()
        }
}

/**
 * Bekukan otomatis setelah layar mati. Dipanggil di thread utama; pewaktu AlarmManager (tetap
 * berjalan saat CPU tidur), pekerjaannya di thread latar.
 */
class AutoFreeze(private val ctx: Context, private val prefs: PartsPrefs) {
    private val handler = Handler(Looper.getMainLooper())
    private val alarms: AlarmManager? = ctx.getSystemService(AlarmManager::class.java)
    private var screenOff = false
    private var top: String? = null
    private var plugged = { false }
    private val due = AlarmManager.OnAlarmListener { onDue() }

    /** @param last aplikasi yang terbuka saat layar mati (dilewati bila setelannya menyala) */
    fun onScreenOff(last: String?, isPlugged: () -> Boolean) {
        screenOff = true
        top = last
        plugged = isPlugged
        if (!prefs.freezeAuto || prefs.freezeList.isEmpty()) return
        try {
            alarms?.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + FreezeList.delayMs(prefs.freezeDelay),
                "IngresParts:beku", due, handler,
            )
        } catch (e: Exception) {
            Log.w("IngresParts", "Gagal menjadwalkan bekukan otomatis", e)
        }
    }

    fun onScreenOn() {
        screenOff = false
        alarms?.cancel(due)
    }

    private fun onDue() {
        if (!screenOff || !prefs.freezeAuto || (prefs.freezeSkipCharging && plugged())) return
        val keep = setOfNotNull(top)
        Thread({
            try {
                AppFreezer.freezeAll(ctx, prefs, auto = true, keep = keep)
            } catch (e: Exception) {
                Log.e("IngresParts", "Bekukan otomatis gagal", e)
            }
        }, "ingres-beku").start()
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.Executors
import org.ingres.parts.logic.DrainReport

/**
 * Boros saat layar mati: mencatat tiap sesi layar mati yang tidak dicas (lihat DrainReport) beserta
 * aplikasi yang paling banyak memakai daya selama itu.
 *
 * Pelaku = selisih daya per UID dari BatteryUsageStats (izin BATTERY_STATS) antara layar mati dan
 * menyala. Pengukuran hanya saat layar berubah (tidak membangunkan HP), di thread latar. Dipanggil di
 * thread utama.
 */
class ScreenOffDrain(private val ctx: Context, private val prefs: PartsPrefs) {
    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "IngresPartsDrain").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())

    private var off = false
    private var offAt = 0L
    private var levelOff = -1
    private var pluggedDuring = false
    private var generation = 0
    private var lastSnapAt = 0L

    @Volatile private var before: Map<Int, Double>? = null

    fun onScreenOff() {
        if (off) return
        off = true
        val (level, plugged) = levelAndPlugged()
        offAt = System.currentTimeMillis()
        levelOff = level
        pluggedDuring = plugged
        if (plugged) return
        // Layar dimatikan berkali-kali dalam waktu dekat: pakai pengukuran sebelumnya.
        val now = SystemClock.elapsedRealtime()
        if (before != null && now - lastSnapAt < SNAP_GAP_MS) return
        lastSnapAt = now
        val gen = ++generation
        before = null
        io.execute {
            val snap = usageByUid()
            main.post { if (gen == generation && off) before = snap }
        }
    }

    fun onPlugged(plugged: Boolean) {
        if (off && plugged) pluggedDuring = true
    }

    /** @param onAlert dipanggil di thread utama bila sesi ini boros */
    fun onScreenOn(onAlert: (DrainReport.Session) -> Unit) {
        if (!off) return
        off = false
        val (level, plugged) = levelAndPlugged()
        if (pluggedDuring || plugged) return
        val start = offAt
        val end = System.currentTimeMillis()
        val lvlOff = levelOff
        if (!DrainReport.worthKeeping(DrainReport.Session(start, end, lvlOff, level, null))) return
        val b = before
        io.execute {
            val top = if (b != null) DrainReport.top(b, usageByUid() ?: emptyMap(), DrainReport.TOP) else emptyList()
            val s = DrainReport.Session(start, end, lvlOff, level, top)
            prefs.drainSessions = DrainReport.prepend(prefs.drainSessions, s)
            if (prefs.drainAlertEnabled && DrainReport.shouldAlert(s)) main.post { onAlert(s) }
        }
    }

    fun sessions(): List<DrainReport.Session> = DrainReport.decodeList(prefs.drainSessions)

    fun clear() {
        prefs.drainSessions = ""
    }

    private fun levelAndPlugged(): Pair<Int, Boolean> {
        val i: Intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return -1 to false
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level < 0 || scale <= 0) -1 else level * 100 / scale
        return pct to (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
    }

    /**
     * Daya terpakai per UID (mAh) sejak statistik baterai terakhir direset. BatteryStatsManager.
     * getBatteryUsageStats adalah System API: lewat refleksi supaya gagal dengan aman (tanpa pelaku)
     * bila bentuknya berubah di versi Android lain.
     */
    private fun usageByUid(): Map<Int, Double>? =
        try {
            val bsm = ctx.getSystemService(BATTERY_STATS_SERVICE) ?: return null
            val stats = bsm.javaClass.getMethod("getBatteryUsageStats").invoke(bsm) ?: return null
            try {
                val list = stats.javaClass.getMethod("getUidBatteryConsumers").invoke(stats) as? List<*> ?: return null
                val out = HashMap<Int, Double>()
                for (c in list) {
                    if (c == null) continue
                    val uid = c.javaClass.getMethod("getUid").invoke(c) as Int
                    val mah = (c.javaClass.getMethod("getConsumedPower").invoke(c) as Number).toDouble()
                    out[uid] = (out[uid] ?: 0.0) + mah
                }
                out
            } finally {
                (stats as? AutoCloseable)?.close()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Statistik baterai per aplikasi tidak terbaca", e)
            null
        }

    companion object {
        private const val TAG = "IngresParts"
        private const val BATTERY_STATS_SERVICE = "batterystats"
        private const val SNAP_GAP_MS = 2 * 60_000L

        /** Nama pelaku dari UID: nama aplikasi, atau kelompok sistem untuk UID < 10000. */
        fun uidLabel(ctx: Context, uid: Int): String {
            when (uid) {
                0 -> return ctx.getString(R.string.uid_kernel)
                1000 -> return ctx.getString(R.string.uid_system)
                1001 -> return ctx.getString(R.string.uid_radio)
                1002 -> return ctx.getString(R.string.uid_bluetooth)
                1010 -> return ctx.getString(R.string.uid_wifi)
            }
            val pm = ctx.packageManager
            val pkgs =
                try {
                    pm.getPackagesForUid(uid)
                } catch (e: Exception) {
                    null
                }
            if (pkgs != null) {
                for (p in pkgs) {
                    try {
                        val ai = pm.getApplicationInfo(p, PackageManager.ApplicationInfoFlags.of(0L))
                        return ai.loadLabel(pm).toString()
                    } catch (e: Exception) {
                        // paket lain dengan UID sama
                    }
                }
                if (pkgs.isNotEmpty()) return pkgs[0]
            }
            return if (uid < 10000) ctx.getString(R.string.uid_other_system, uid) else "uid $uid"
        }
    }
}

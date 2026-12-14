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
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import java.util.Locale
import org.ingres.parts.logic.GameSession
import org.ingres.parts.logic.Readings
import org.ingres.parts.logic.ThermalProfile

/**
 * Laporan sesi game: selama game di depan, tiap 2 detik dicatat FPS (sde-crtc-0/measured_fps),
 * suhu CPU dan baterai, dan ping overlay (bila diukur). Saat game ditutup dan tidak dibuka lagi
 * dalam semenit, ringkasannya dikirim sebagai notifikasi dan disimpan (10 terakhir).
 *
 * Semua isi sesi hanya disentuh thread latar "IngresPartsReport"; PartsController (thread utama)
 * meneruskan kejadian lewat [bg].
 */
class GameReport(
    private val ctx: Context,
    private val prefs: PartsPrefs,
    private val overlay: FpsOverlay,
) {
    private val thread = HandlerThread("IngresPartsReport").apply { start() }
    private val bg = Handler(thread.looper)
    private var session: GameSession? = null

    private val sampler =
        object : Runnable {
            override fun run() {
                sampleNow()
                bg.postDelayed(this, GameSession.SAMPLE_MS)
            }
        }
    private val finisher = Runnable { finishNow() }

    /** Game [pkg] di depan. Game yang sama dalam GRACE_MS = sesi lama dilanjutkan. */
    fun onGameStart(pkg: String, profile: String, level: Int, plugged: Boolean) {
        val now = SystemClock.elapsedRealtime()
        bg.post {
            bg.removeCallbacks(finisher)
            val s = session
            val cur =
                if (s != null && s.pkg() == pkg && s.canResume(now)) {
                    s.resume(now)
                    s
                } else {
                    if (s != null) finish(s)
                    GameSession(pkg, now, profile).also { session = it }
                }
            cur.setProfile(profile)
            cur.battery(level, plugged)
            bg.removeCallbacks(sampler)
            bg.postDelayed(sampler, GameSession.SAMPLE_MS)
        }
    }

    /** Keluar game (atau layar mati): sesi dijeda, ditutup bila tidak kembali dalam GRACE_MS. */
    fun onGameStop() {
        val now = SystemClock.elapsedRealtime()
        bg.post {
            bg.removeCallbacks(sampler)
            val s = session ?: return@post
            s.pause(now)
            bg.removeCallbacks(finisher)
            bg.postDelayed(finisher, GameSession.GRACE_MS)
        }
    }

    fun onBattery(level: Int, plugged: Boolean) {
        bg.post { session?.battery(level, plugged) }
    }

    /** Profil thermal yang sedang berlaku (diubah dari Game Toolbox saat main). */
    fun onProfile(key: String) {
        bg.post { session?.setProfile(key) }
    }

    private fun sampleNow() {
        val s = session ?: return
        if (!s.isRunning) return
        try {
            val fps = Readings.parseFps(SysNodes.read(SysNodes.NODE_FPS))
            s.sample(fps, overlay.cpuTemp(), batteryTemp(), overlay.lastPing())
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengambil sampel sesi game", e)
        }
    }

    private fun finishNow() {
        val s = session ?: return
        session = null
        finish(s)
    }

    private fun finish(s: GameSession) {
        val r = s.finish(SystemClock.elapsedRealtime(), System.currentTimeMillis())
        // Dimatikan di tengah sesi = sesi dibuang.
        if (!prefs.gameReport || !r.worthReporting()) return
        prefs.gameReports = GameSession.prepend(prefs.gameReports, r)
        try {
            Notifier.post(
                ctx,
                Notifier.ID_GAME_REPORT,
                ctx.getString(R.string.report_notif_title, appLabel(ctx, r.pkg)),
                lines(ctx, r).joinToString("\n"),
                Notifier.SCREEN_REPORTS,
                Notifier.CHANNEL_GAME,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengirim laporan sesi game", e)
        }
    }

    private fun batteryTemp(): Float {
        val i: Intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return Float.NaN
        val t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        return if (t == Int.MIN_VALUE) Float.NaN else t / 10f
    }

    companion object {
        private const val TAG = "IngresParts"

        fun appLabel(ctx: Context, pkg: String): String =
            try {
                val pm = ctx.packageManager
                pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L)).loadLabel(pm).toString()
            } catch (e: Exception) {
                pkg
            }

        fun duration(ctx: Context, ms: Long): String {
            val minutes = (ms / 60_000L).toInt()
            return if (minutes < 60) ctx.getString(R.string.duration_m, minutes)
            else ctx.getString(R.string.duration_hm, minutes / 60, minutes % 60)
        }

        fun profileLabel(ctx: Context, key: String?): String? {
            val p = ThermalProfile.fromKeyOrNull(key) ?: return null
            return ctx.getString(
                when (p) {
                    ThermalProfile.HEMAT -> R.string.thermal_hemat
                    ThermalProfile.HARIAN -> R.string.thermal_harian
                    ThermalProfile.SEIMBANG -> R.string.thermal_seimbang
                    ThermalProfile.GAMING -> R.string.thermal_gaming
                    ThermalProfile.PERFORMA -> R.string.thermal_performa
                },
            )
        }

        /** Isi laporan, satu baris per bagian (notifikasi dan halaman Laporan sesi game). */
        fun lines(ctx: Context, r: GameSession.Summary): List<String> {
            val loc = Locale.getDefault()
            val out = ArrayList<String>()
            val profile = profileLabel(ctx, r.profile)
            out +=
                if (profile != null) ctx.getString(R.string.report_line_duration_profile, duration(ctx, r.durationMs), profile)
                else ctx.getString(R.string.report_line_duration, duration(ctx, r.durationMs))
            out +=
                if (r.avgFps.isNaN()) ctx.getString(R.string.report_line_no_fps)
                else ctx.getString(
                    R.string.report_line_fps,
                    Readings.formatFps(r.avgFps),
                    Readings.formatFps(r.lowFps),
                    Readings.formatFps(r.maxFps),
                )
            out += ctx.getString(R.string.report_line_temp, Readings.formatTemp(r.cpuMax), Readings.formatTemp(r.batMax))
            val used = r.batteryUsed()
            val rate = r.perHour()
            out +=
                when {
                    r.charged -> ctx.getString(R.string.report_line_charged)
                    used < 0 -> ctx.getString(R.string.report_line_battery_unknown)
                    rate.isNaN() -> ctx.getString(R.string.report_line_battery, used)
                    else -> ctx.getString(R.string.report_line_battery_rate, used, String.format(loc, "%.0f", rate))
                }
            if (r.pingMs != GameSession.NO_PING) out += ctx.getString(R.string.report_line_ping, r.pingMs)
            return out
        }
    }
}

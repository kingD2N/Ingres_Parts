/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.ActivityManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.app.usage.StorageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.IPackageDataObserver
import android.content.pm.PackageManager
import android.os.Process
import android.util.Log
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.ingres.parts.logic.CacheClean

/**
 * Pembersih cache aplikasi (Alat > Pembersih cache), seperti "Hapus cache" di info aplikasi.
 * Ukuran dari StorageStatsManager (PACKAGE_USAGE_STATS), hapus lewat
 * PackageManager.deleteApplicationCacheFiles: Android 16/17 hanya menjalankannya untuk pemegang
 * INTERNAL_DELETE_CACHE_FILES (signature, Ingres Parts bertanda tangan platform); pemegang
 * DELETE_CACHE_FILES saja diabaikan diam-diam. Data, login, dan unduhan aplikasi tidak tersentuh.
 * Semua fungsi di sini dijalankan di luar thread utama.
 */
object CacheCleaner {
    private const val TAG = "IngresParts"
    private const val JOB_ID = 0x1ca5e
    private const val CLEAR_TIMEOUT_S = 10L

    data class Entry(val pkg: String, val label: String, val bytes: Long, val system: Boolean)

    data class Result(val apps: Int, val bytes: Long)

    /** Aplikasi yang punya cache, terbesar dulu. */
    fun scan(ctx: Context, minBytes: Long = CacheClean.LIST_MIN_BYTES, stop: () -> Boolean = { false }): List<Entry> {
        val pm = ctx.packageManager
        val ssm = ctx.getSystemService(StorageStatsManager::class.java) ?: return emptyList()
        val user = Process.myUserHandle()
        val apps =
            try {
                pm.getInstalledApplications(0)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal membaca daftar aplikasi", e)
                emptyList()
            }
        val out = ArrayList<Entry>()
        for (ai in apps) {
            if (stop()) break
            val bytes =
                try {
                    ssm.queryStatsForPackage(ai.storageUuid, ai.packageName, user).cacheBytes
                } catch (e: Exception) {
                    0L
                }
            if (bytes < minBytes) continue
            out += Entry(ai.packageName, label(pm, ai), bytes, (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
        }
        out.sortByDescending { it.bytes }
        return out
    }

    /** Hapus cache satu aplikasi. @return true bila sistem melaporkan berhasil */
    fun clear(ctx: Context, pkg: String): Boolean {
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
            ctx.packageManager.deleteApplicationCacheFiles(pkg, observer)
            done.await(CLEAR_TIMEOUT_S, TimeUnit.SECONDS) && ok.get()
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menghapus cache $pkg", e)
            false
        }
    }

    /**
     * Hapus cache semua aplikasi yang tidak sedang dipakai.
     * @param auto pembersihan terjadwal: cache kecil (< 1 MiB) dilewati
     * @param entries hasil [scan] bila sudah ada (halaman Pembersih), null = pindai dulu
     * @param stop dicek di antara aplikasi; true = berhenti (mis. HP dipakai lagi)
     */
    fun clearAll(ctx: Context, auto: Boolean, entries: List<Entry>? = null, stop: () -> Boolean = { false }): Result {
        val list = entries ?: scan(ctx, if (auto) CacheClean.AUTO_MIN_BYTES else 1L, stop)
        val busy = inUse(ctx)
        var apps = 0
        var bytes = 0L
        for (e in list) {
            if (stop()) break
            if (!CacheClean.shouldClean(e.bytes, e.pkg in busy, auto)) continue
            if (clear(ctx, e.pkg)) {
                apps++
                bytes += e.bytes
            }
        }
        Log.i(TAG, "Pembersih cache${if (auto) " otomatis" else ""}: $apps aplikasi, ${bytes / 1024} KiB")
        return Result(apps, bytes)
    }

    /** Paket dengan proses yang terlihat atau terasa (musik, panggilan, layanan latar depan). */
    private fun inUse(ctx: Context): Set<String> {
        val am = ctx.getSystemService(ActivityManager::class.java) ?: return emptySet()
        val out = HashSet<String>()
        try {
            for (p in am.runningAppProcesses ?: emptyList()) {
                if (p.importance > ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE) continue
                p.pkgList?.let { out.addAll(it) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca proses yang berjalan", e)
        }
        return out
    }

    private fun label(pm: PackageManager, ai: ApplicationInfo): String =
        try {
            pm.getApplicationLabel(ai).toString()
        } catch (e: Exception) {
            ai.packageName
        }

    /**
     * Pasang/lepas job pembersih otomatis sesuai jadwal. Idempoten: job yang sudah sama tidak
     * dipasang ulang (jadwalnya tidak tergeser).
     */
    fun applySchedule(ctx: Context, schedule: String) {
        val js = ctx.getSystemService(JobScheduler::class.java) ?: return
        val interval = CacheClean.intervalMs(schedule)
        try {
            if (interval <= 0) {
                if (js.getPendingJob(JOB_ID) != null) js.cancel(JOB_ID)
                return
            }
            if (js.getPendingJob(JOB_ID)?.intervalMillis == interval) return
            val job =
                JobInfo.Builder(JOB_ID, ComponentName(ctx, CacheCleanJob::class.java))
                    .setPeriodic(interval, CacheClean.flexMs(schedule))
                    // Hanya saat HP tidak dipakai, sedang dicas, dan baterai tidak lemah.
                    .setRequiresDeviceIdle(true)
                    .setRequiresCharging(true)
                    .setRequiresBatteryNotLow(true)
                    .setPersisted(true)
                    .build()
            js.schedule(job)
            Log.i(TAG, "Pembersih cache otomatis: $schedule")
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengatur jadwal pembersih cache", e)
        }
    }
}

/**
 * Pembersih cache terjadwal. Thread prioritas latar; berhenti di aplikasi berikutnya begitu
 * JobScheduler mencabut syaratnya (HP dipakai lagi atau charger dicabut).
 */
class CacheCleanJob : JobService() {
    @Volatile private var stopped = false

    override fun onStartJob(params: JobParameters): Boolean {
        stopped = false
        val t =
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                try {
                    val r = CacheCleaner.clearAll(this, auto = true) { stopped }
                    PartsPrefs(this).recordCacheAuto(System.currentTimeMillis(), r.apps, r.bytes)
                } catch (e: Exception) {
                    Log.e(TAG, "Pembersih cache otomatis gagal", e)
                }
                jobFinished(params, false)
            }, "ingres-cache")
        t.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        stopped = true
        // Jangan diulang segera: tunggu periode berikutnya saat HP diam lagi.
        return false
    }

    private companion object {
        const val TAG = "IngresParts"
    }
}

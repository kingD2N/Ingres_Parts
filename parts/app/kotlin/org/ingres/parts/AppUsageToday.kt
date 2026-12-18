/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.os.SystemClock
import java.time.LocalDate
import java.util.concurrent.Executors
import org.ingres.parts.logic.DailyUsage

/**
 * Pemakaian baterai per aplikasi hari ini (halaman Riwayat baterai). Angka per UID dibaca dari
 * BatteryUsageStats ([reader], thread latar) saat persen baterai berubah, charger dicolok/dicabut,
 * dan layar menyala/mati, lalu diolah DailyUsage (titik awal per hari, tahan reset statistik).
 */
class AppUsageToday(private val prefs: PartsPrefs, private val reader: () -> Map<Int, Double>?) {
    private val exec = Executors.newSingleThreadExecutor { r -> Thread(r, "IngresPartsUsage").apply { isDaemon = true } }
    private var lastAt = 0L

    /** Ambil bacaan di latar; tanpa [force] paling sering tiap MIN_GAP_MS. Dipanggil di thread utama. */
    fun sample(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && lastAt != 0L && now - lastAt < MIN_GAP_MS) return
        lastAt = now
        exec.execute { update() }
    }

    /** Bacaan baru lalu pemakaian hari ini per UID (mAh). Panggil di thread latar. */
    fun readToday(): Map<Int, Double> {
        val st = update() ?: DailyUsage.decode(prefs.dailyUsage)?.takeIf { it.day == today() }
        return DailyUsage.today(st)
    }

    @Synchronized
    private fun update(): DailyUsage.State? {
        val cur = reader() ?: return null
        val st = DailyUsage.update(DailyUsage.decode(prefs.dailyUsage), today(), cur)
        prefs.dailyUsage = DailyUsage.encode(st)
        return st
    }

    private fun today(): Int {
        val d = LocalDate.now()
        return d.year * 10000 + d.monthValue * 100 + d.dayOfMonth
    }

    private companion object {
        const val MIN_GAP_MS = 2 * 60_000L
    }
}

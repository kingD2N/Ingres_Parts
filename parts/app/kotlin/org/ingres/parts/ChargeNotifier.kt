/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.os.SystemClock
import android.util.Log
import org.ingres.parts.logic.BatteryInfo
import org.ingres.parts.logic.ChargeNotice
import org.ingres.parts.logic.ChargePolicy
import java.util.concurrent.Executors

/**
 * Notifikasi pengisian gaya RROS. Selama dicas: notifikasi tetap tanpa suara berisi persen (bilah
 * progres), perkiraan waktu penuh atau sampai batas cas, daya, suhu dan jenis charger. Saat
 * baterai penuh atau mencapai batas cas: notifikasi "Cas selesai" sekali per colokan (channel
 * peringatan baterai, bersuara). Semua notifikasi dihapus saat charger dicabut.
 *
 * [update] dipanggil di thread utama. Info baterai dibaca (node qcom-battery lewat ADSP) dan
 * notifikasi dikirim di satu thread latar, berurutan, supaya hapus saat dicabut tidak didahului
 * kiriman lama.
 */
class ChargeNotifier(private val ctx: Context, private val battery: BatteryReader) {
    private val logic = ChargeNotice()
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "IngresChargeNotif") }

    /** Yang terakhir ditampilkan; SHOWN_UNKNOWN = belum tahu (proses baru mulai). */
    private var shown = SHOWN_UNKNOWN
    private var lastLevel = Int.MIN_VALUE
    private var lastStatus = 0
    private var lastPostAt = 0L

    /** Colokan sedang berjalan: perkiraan waktu perlu diperbarui berkala. */
    val active: Boolean
        get() = logic.active()

    /**
     * @param transientUnplug charger tampak tercabut karena batas cas baru memutus/menyambung input
     * @param held cas ditahan batas kustom (input_suspend)
     * @param status teks keadaan cas (PartsController.chargeStatusRes)
     */
    fun update(
        enabled: Boolean,
        plugged: Boolean,
        transientUnplug: Boolean,
        level: Int,
        mode: String,
        limit: Int,
        held: Boolean,
        bypass: Boolean,
        status: Int,
    ) {
        val now = SystemClock.elapsedRealtime()
        val target = BatteryInfo.chargeTarget(mode, limit)
        val next = logic.update(enabled, plugged, transientUnplug, level, target, held, bypass, now)
        when (next) {
            ChargeNotice.NONE ->
                if (shown != ChargeNotice.NONE) {
                    worker.execute { Notifier.cancel(ctx, Notifier.ID_CHARGING, Notifier.ID_CHARGE_DONE) }
                }
            ChargeNotice.CHARGING ->
                if (shown != ChargeNotice.CHARGING || level != lastLevel || status != lastStatus || now - lastPostAt >= REFRESH_MS) {
                    val first = shown != ChargeNotice.CHARGING
                    lastLevel = level
                    lastStatus = status
                    lastPostAt = now
                    val statusText = ctx.getString(status)
                    worker.execute {
                        // Colokan baru (atau tujuan cas diubah): notifikasi selesai yang lama dibuang.
                        if (first) Notifier.cancel(ctx, Notifier.ID_CHARGE_DONE)
                        postCharging(level, statusText)
                    }
                }
            ChargeNotice.DONE_NEW -> {
                val title = doneTitle(mode, target)
                val text = doneText(mode, target)
                worker.execute {
                    Notifier.cancel(ctx, Notifier.ID_CHARGING)
                    Notifier.post(ctx, Notifier.ID_CHARGE_DONE, title, text, Notifier.SCREEN_BATTERY, alertOnce = true)
                }
            }
            else -> Unit
        }
        shown = if (next == ChargeNotice.DONE_NEW) ChargeNotice.DONE else next
    }

    /** Di thread latar: info baterai terbaru lalu notifikasi tetap. */
    private fun postCharging(level: Int, statusText: String) {
        try {
            val snap = battery.read()
            val pct = if (snap != null && snap.level >= 0) snap.level else level.coerceAtLeast(0)
            val title = ctx.getString(R.string.battery_status, pct, statusText)
            val parts = ArrayList<String>()
            var sub: String? = null
            if (snap != null) {
                val u = BatteryInfo.UNKNOWN
                if (snap.minutesToFull != u) {
                    val t = duration(snap.minutesToFull)
                    parts +=
                        if (snap.targetPercent < 100) ctx.getString(R.string.charge_notif_to_target, snap.targetPercent, t)
                        else ctx.getString(R.string.charge_notif_full_in, t)
                }
                if (snap.currentMa != u && snap.currentMa >= BatteryInfo.IDLE_MA && !snap.watts.isNaN()) {
                    parts += BatteryInfo.formatWatts(snap.watts)
                }
                if (!snap.tempC.isNaN()) parts += BatteryInfo.formatTempC(snap.tempC)
                val kind = ctx.getString(chargerKindRes(snap.chargerKind))
                sub = if (snap.chargerWatts != u) ctx.getString(R.string.charger_with_watts, kind, snap.chargerWatts) else kind
            }
            val text = if (parts.isEmpty()) statusText else parts.joinToString(" · ")
            Notifier.postCharging(ctx, title, text, sub, pct)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memperbarui notifikasi pengisian", e)
        }
    }

    private fun doneTitle(mode: String, target: Int): String =
        when {
            target >= 100 -> ctx.getString(R.string.charge_done_full)
            ChargePolicy.MODE_OPTIMAL80 == ChargePolicy.normalizeMode(mode) -> ctx.getString(R.string.charge_done_optimal, target)
            else -> ctx.getString(R.string.charge_done_limit, target)
        }

    private fun doneText(mode: String, target: Int): String {
        val end = logic.doneLevel()
        var text =
            if (logic.charged()) ctx.getString(R.string.charge_done_text, logic.startLevel(), end, duration(logic.chargedMinutes()))
            else ctx.getString(R.string.charge_done_text_none, end.coerceAtLeast(0))
        if (target < 100 && ChargePolicy.MODE_LIMIT == ChargePolicy.normalizeMode(mode)) {
            text += " " + ctx.getString(R.string.charge_done_resume, target - ChargePolicy.RESUME_GAP)
        }
        return text
    }

    private fun duration(minutes: Int): String =
        if (minutes >= 60) ctx.getString(R.string.duration_hm, minutes / 60, minutes % 60)
        else ctx.getString(R.string.duration_m, minutes)

    private companion object {
        const val TAG = "IngresParts"
        const val SHOWN_UNKNOWN = -1
        /** Notifikasi tetap diperbarui paling jarang tiap ini walau persen belum berubah. */
        const val REFRESH_MS = 20_000L
    }
}

/** Nama jenis charger (BatteryInfo.KIND_*) untuk halaman info baterai dan notifikasi pengisian. */
internal fun chargerKindRes(kind: Int): Int =
    when (kind) {
        BatteryInfo.KIND_NONE -> R.string.charger_none
        BatteryInfo.KIND_USB -> R.string.charger_usb
        BatteryInfo.KIND_STANDARD -> R.string.charger_standard
        BatteryInfo.KIND_QC -> R.string.charger_qc
        BatteryInfo.KIND_PD -> R.string.charger_pd
        BatteryInfo.KIND_PPS -> R.string.charger_pps
        else -> R.string.charger_unknown
    }

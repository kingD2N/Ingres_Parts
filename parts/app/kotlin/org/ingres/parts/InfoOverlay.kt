/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.ActivityManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.TextView
import org.ingres.parts.logic.InfoOverlayStyle
import org.ingres.parts.logic.Readings

/**
 * Info Overlay: 1-2 baris teks kecil di atas layar (bawaan di kanan status bar): suhu CPU, suhu
 * baterai, arus, dan isi lain yang dipilih. Pengganti overlay Cool Tool tanpa iklan.
 *
 * Posisi terkunci: jendela tidak menerima sentuhan sama sekali (sentuhan tembus ke status bar dan
 * aplikasi di bawahnya) dan hanya diatur dari halaman Info Overlay di Ingres Parts. Jendela
 * TYPE_APPLICATION_OVERLAY ada di bawah status bar dan panel notifikasi, jadi tertutup saat panel
 * ditarik. Ditandai trusted overlay (app platform) supaya Android 12+ tidak menahan sentuhan yang
 * lewat di bawahnya.
 *
 * Pembacaan (sysfs, thermal HAL, arus, jaringan, RAM) di thread latar sendiri, hanya isi yang
 * dipilih; berhenti saat layar mati. Suhu & persen baterai diambil dari controller di thread utama.
 */
class InfoOverlay(
    private val ctx: Context,
    private val battery: BatteryReader,
    /** Suhu CPU dari thermal HAL (cadangan bila thermal_zone tidak terbaca). Aman dari thread mana pun. */
    private val halCpuTemp: () -> Float,
    /** Suhu baterai (derajat C) dan persen dari controller; dibaca di thread utama. */
    private val batteryTemp: () -> Float,
    private val batteryLevel: () -> Int,
) {
    private val main = Handler(Looper.getMainLooper())
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val am = ctx.getSystemService(ActivityManager::class.java)
    private var view: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    @Volatile private var style: InfoOverlayStyle.Style? = null

    private var worker: HandlerThread? = null
    private var workerHandler: Handler? = null
    private var screenOn = true

    /** Status bar sedang disembunyikan aplikasi (layar penuh / immersive). */
    private var statusBarHidden = false
    private var gameActive = false

    /** Overlay sedang disembunyikan (layar penuh, game, atau posisi miring). */
    private var concealed = false

    /** Alpha jendela saat tampil (di bawah 1 hanya bila tidak bisa ditandai tepercaya). */
    private var shownAlpha = 1f

    /** HP sedang miring (lanskap): posisinya diatur terpisah dari posisi tegak. */
    private var landscape = false

    /** Hasil pembacaan terakhir (ditulis thread latar, dibaca thread utama). */
    private class Sample(
        val cpu: Float = Float.NaN,
        val currentMa: Int = Int.MIN_VALUE,
        val speed: Double = 0.0,
        val ramAvail: Long = -1,
        val ramTotal: Long = -1,
        val fps: Float = Float.NaN,
    )

    @Volatile private var sample = Sample()

    // Hanya dipakai thread latar.
    private var lastBytes = -1L
    private var lastBytesAt = 0L

    private val sampler =
        object : Runnable {
            override fun run() {
                val s = style ?: return
                try {
                    sample = read(s)
                } catch (e: Exception) {
                    Log.w(TAG, "Gagal membaca isi overlay", e)
                }
                main.post { render() }
                workerHandler?.postDelayed(this, s.intervalMs.toLong())
            }
        }

    /** Tampilkan atau perbarui gaya (dipanggil di thread utama). */
    fun show(s: InfoOverlayStyle.Style) {
        val old = style
        style = s
        val v = view
        val lp = params
        if (v != null && lp != null) {
            if (s == old) return
            styleView(v, s)
            layout(lp, s)
            update(v, lp)
            applyVisibility()
            render()
            if (old == null || old.intervalMs != s.intervalMs || old.zone != s.zone) restartSampling()
            return
        }
        landscape = isLandscape(ctx.resources.configuration)
        val nv =
            object : TextView(ctx) {
                override fun onConfigurationChanged(newConfig: Configuration?) {
                    super.onConfigurationChanged(newConfig)
                    // Setelah pengukuran ulang akibat rotasi selesai.
                    post { onRotated(isLandscape(newConfig ?: resources.configuration)) }
                }
            }.apply {
                includeFontPadding = false
                typeface = Typeface.DEFAULT
                // Angka selebar sama supaya teks tidak bergoyang tiap diperbarui.
                fontFeatureSettings = "tnum"
                setOnApplyWindowInsetsListener { _, insets ->
                    statusBarHidden = !insets.isVisible(WindowInsets.Type.statusBars())
                    // Sesudah tata letak ini selesai: alpha jendela tidak diubah di tengahnya.
                    main.post { applyVisibility() }
                    insets
                }
            }
        styleView(nv, s)
        val nlp =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                FLAGS,
                PixelFormat.TRANSLUCENT,
            ).apply {
                title = "IngresPartsInfo"
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                // Y = dari tepi atas layar, bukan dari bawah status bar.
                fitInsetsTypes = 0
                shownAlpha =
                    try {
                        setTrustedOverlay()
                        1f
                    } catch (e: Throwable) {
                        UNTRUSTED_ALPHA
                    }
                concealed = isConcealed(s)
                alpha = if (concealed) 0f else shownAlpha
            }
        layout(nlp, s)
        try {
            wm.addView(nv, nlp)
            view = nv
            params = nlp
            render()
            applyVisibility()
            restartSampling()
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menampilkan Info Overlay", e)
            style = null
        }
    }

    fun hide() {
        style = null
        stopSampling()
        val v = view ?: return
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup Info Overlay", e)
        }
        view = null
        params = null
        statusBarHidden = false
        concealed = false
    }

    /** Layar mati: berhenti membaca (hemat baterai); nyala: lanjut. */
    fun onScreen(on: Boolean) {
        if (screenOn == on) return
        screenOn = on
        if (on) restartSampling() else stopSampling()
    }

    /** Game dari daftar sedang dibuka (disembunyikan bila "sembunyikan di layar penuh" menyala). */
    fun setGameActive(active: Boolean) {
        if (gameActive == active) return
        gameActive = active
        applyVisibility()
    }

    private fun isLandscape(c: Configuration): Boolean = c.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** HP diputar: pindah ke posisi arah layar yang baru. */
    private fun onRotated(land: Boolean) {
        if (landscape == land) return
        landscape = land
        val v = view ?: return
        val lp = params ?: return
        val s = style ?: return
        styleView(v, s)
        layout(lp, s)
        update(v, lp)
        applyVisibility()
    }

    private fun isConcealed(s: InfoOverlayStyle.Style): Boolean =
        s.hiddenIn(landscape) || (s.hideFullscreen && (statusBarHidden || gameActive))

    /**
     * Disembunyikan lewat alpha jendela, bukan View.INVISIBLE. Android tidak mengirim perubahan status
     * bar ke jendela yang tidak terlihat, dan sejak Android 17 juga tidak mengirim ulang saat jendela
     * ditampilkan lagi. Dengan INVISIBLE overlay menganggap status bar masih hilang dan tidak pernah
     * tampil lagi setelah keluar dari layar penuh. Lapisan dengan alpha 0 tidak ikut digambar layar.
     */
    private fun applyVisibility() {
        val v = view ?: return
        val lp = params ?: return
        val s = style ?: return
        val hide = isConcealed(s)
        if (hide == concealed) return
        concealed = hide
        lp.alpha = if (hide) 0f else shownAlpha
        update(v, lp)
        if (!hide) render()
    }

    private fun restartSampling() {
        stopSampling()
        if (style == null || !screenOn) return
        val t = worker ?: HandlerThread("IngresPartsInfo").also {
            it.start()
            worker = it
        }
        val h = workerHandler ?: Handler(t.looper).also { workerHandler = it }
        lastBytes = -1L
        h.post(sampler)
    }

    private fun stopSampling() {
        workerHandler?.removeCallbacks(sampler)
        if (style == null || !screenOn) {
            worker?.quitSafely()
            worker = null
            workerHandler = null
        }
    }

    /** Baca isi yang dipilih saja (thread latar). */
    private fun read(s: InfoOverlayStyle.Style): Sample {
        val cpu =
            if (!s.shows(InfoOverlayStyle.CPU_TEMP)) Float.NaN
            else {
                val zone = if (s.zone >= 0) InfoOverlayStyle.parseZoneTemp(SysNodes.read(zonePath(s.zone))) else Float.NaN
                if (zone.isNaN()) halCpuTemp() else zone
            }
        val ma = if (s.shows(InfoOverlayStyle.CURRENT)) battery.currentMa() else Int.MIN_VALUE
        var speed = 0.0
        if (s.shows(InfoOverlayStyle.NET)) {
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            val now = SystemClock.elapsedRealtime()
            val bytes = if (rx < 0 || tx < 0) -1L else rx + tx
            speed = InfoOverlayStyle.speed(lastBytes, bytes, now - lastBytesAt)
            lastBytes = bytes
            lastBytesAt = now
        }
        var avail = -1L
        var total = -1L
        if (s.shows(InfoOverlayStyle.RAM)) {
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            avail = mi.availMem
            total = mi.totalMem
        }
        val fps = if (s.shows(InfoOverlayStyle.FPS)) Readings.parseFps(SysNodes.read(SysNodes.NODE_FPS)) else Float.NaN
        return Sample(cpu, ma, speed, avail, total, fps)
    }

    private fun render() {
        if (concealed) return
        val v = view ?: return
        val s = style ?: return
        v.text = buildText(ctx, s, values())
    }

    /** Nilai untuk teks overlay (juga dipakai pratinjau di halaman pengaturan). */
    class Values(
        val cpu: Float,
        val batt: Float,
        val currentMa: Int,
        val level: Int,
        val speed: Double,
        val ramAvail: Long,
        val ramTotal: Long,
        val fps: Float,
    )

    /** Nilai terakhir yang dibaca overlay (untuk pratinjau; kosong bila overlay belum jalan). */
    fun values(): Values = sample.let { Values(it.cpu, batteryTemp(), it.currentMa, batteryLevel(), it.speed, it.ramAvail, it.ramTotal, it.fps) }

    private fun styleView(v: TextView, s: InfoOverlayStyle.Style) {
        v.gravity =
            when (s.anchorFor(landscape)) {
                InfoOverlayStyle.LEFT -> Gravity.START
                InfoOverlayStyle.CENTER -> Gravity.CENTER_HORIZONTAL
                else -> Gravity.END
            }
        val padH = dp(if (s.bg > 0) 6 else 2)
        val padV = dp(if (s.bg > 0) 3 else 0)
        v.setPadding(padH, padV, padH, padV)
        v.background =
            if (s.bg > 0) {
                GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor((Math.round(s.bg * 255f / 100f) shl 24))
                }
            } else {
                null
            }
        // Latar transparan/tipis: bayangan tipis supaya tetap terbaca di latar terang.
        if (s.bg < 30) v.setShadowLayer(dp(2).toFloat(), 0f, 0f, 0xB0000000.toInt()) else v.setShadowLayer(0f, 0f, 0f, 0)
    }

    private fun layout(lp: WindowManager.LayoutParams, s: InfoOverlayStyle.Style) {
        lp.gravity =
            Gravity.TOP or
                when (s.anchorFor(landscape)) {
                    InfoOverlayStyle.LEFT -> Gravity.START
                    InfoOverlayStyle.CENTER -> Gravity.CENTER_HORIZONTAL
                    else -> Gravity.END
                }
        lp.x = dp(s.xFor(landscape))
        lp.y = dp(s.yFor(landscape))
    }

    private fun update(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm.updateViewLayout(v, lp)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memperbarui Info Overlay", e)
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    companion object {
        private const val TAG = "IngresPartsInfo"
        private const val FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        private const val UNTRUSTED_ALPHA = 0.8f

        fun zonePath(zone: Int): String = "/sys/devices/virtual/thermal/thermal_zone$zone/temp"

        /** Nama sensor thermal_zone (mis. "cpu-1-0-usr"), null bila tidak terbaca. */
        fun zoneType(zone: Int): String? = SysNodes.read("/sys/devices/virtual/thermal/thermal_zone$zone/type")

        /**
         * Teks 1-2 baris: tiap baris memakai ukuran dan warnanya sendiri; suhu diwarnai menurut
         * panasnya bila warna otomatis menyala. Baris tanpa isi dilewati.
         */
        fun buildText(ctx: Context, s: InfoOverlayStyle.Style, v: Values): CharSequence {
            val out = SpannableStringBuilder()
            val dm = ctx.resources.displayMetrics
            for (row in intArrayOf(InfoOverlayStyle.ROW_1, InfoOverlayStyle.ROW_2)) {
                val items = s.itemsIn(row)
                if (items.isEmpty()) continue
                if (out.isNotEmpty()) out.append('\n')
                val rowStart = out.length
                val base = s.colorOf(row)
                items.forEachIndexed { i, item ->
                    if (i > 0) out.append(' ')
                    val start = out.length
                    out.append(InfoOverlayStyle.prefix(item)).append(text(item, v))
                    val color =
                        when {
                            s.autoColor && item == InfoOverlayStyle.CPU_TEMP -> InfoOverlayStyle.heatColor(v.cpu, base)
                            s.autoColor && item == InfoOverlayStyle.BATT_TEMP -> InfoOverlayStyle.heatColor(v.batt, base)
                            else -> base
                        }
                    out.setSpan(ForegroundColorSpan(0xFF000000.toInt() or color), start, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                val px = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, s.sizeOf(row).toFloat(), dm).toInt()
                out.setSpan(AbsoluteSizeSpan(px), rowStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            return out
        }

        private fun text(item: String, v: Values): String =
            when (item) {
                InfoOverlayStyle.CPU_TEMP -> InfoOverlayStyle.formatTemp(v.cpu)
                InfoOverlayStyle.BATT_TEMP -> InfoOverlayStyle.formatTemp(v.batt)
                InfoOverlayStyle.CURRENT -> InfoOverlayStyle.formatCurrent(v.currentMa)
                InfoOverlayStyle.LEVEL -> InfoOverlayStyle.formatLevel(v.level)
                InfoOverlayStyle.NET -> InfoOverlayStyle.formatSpeed(v.speed)
                InfoOverlayStyle.RAM -> InfoOverlayStyle.formatRam(v.ramAvail, v.ramTotal)
                InfoOverlayStyle.FPS -> InfoOverlayStyle.formatFps(v.fps)
                else -> ""
            }
    }
}

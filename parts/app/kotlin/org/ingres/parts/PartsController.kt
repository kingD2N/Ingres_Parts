/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.os.BatteryManager
import android.os.PowerManager
import org.ingres.parts.logic.BatteryInfo
import org.ingres.parts.logic.BypassGuard
import org.ingres.parts.logic.Calibration
import org.ingres.parts.logic.DrainReport
import org.ingres.parts.logic.HotBypass
import org.ingres.parts.logic.TempWarning
import java.util.Locale
import org.ingres.parts.logic.ChargeCurrent
import org.ingres.parts.logic.ChargePolicy
import org.ingres.parts.logic.ColorModes
import org.ingres.parts.logic.CoolCharge
import org.ingres.parts.logic.Crosshair
import org.ingres.parts.logic.InfoOverlayStyle
import org.ingres.parts.logic.BreakReminder
import org.ingres.parts.logic.BubbleEdgeStyle
import org.ingres.parts.logic.GameProfiles
import org.ingres.parts.logic.GameTuning
import org.ingres.parts.logic.ThermalProfile
import org.ingres.parts.logic.TriggerAction

/**
 * Otak Ingres Parts. Semua method dipanggil di thread utama.
 *
 * Masukan: status baterai, aplikasi di depan, layar, boot, dan setelan dari UI.
 * Keluaran: properti sys.ingres.parts.* (ditulis ke sysfs oleh init), overlay FPS, crosshair, dan
 * laporan sesi game. Game di daftar boleh punya profil sendiri (GameProfiles); tanpa profil ikut setelan
 * Mode game.
 * Properti hanya ditulis bila nilainya berubah dari yang terakhir ditulis.
 */
class PartsController(private val ctx: Context) {
    val prefs = PartsPrefs(ctx)
    private val overlay = FpsOverlay(ctx, prefs)
    /** Crosshair kustom; posisi hasil mode geser disimpan ke gaya game di depan. */
    private val crosshair = CrosshairOverlay(ctx) { x, y -> onCrosshairMoved(x, y) }
    /** Info baterai untuk halaman Ingres Parts (dibaca di luar thread utama). */
    val battery = BatteryReader(ctx, prefs)
    /** Info Overlay (suhu/arus terkunci di atas layar), pengganti Cool Tool. */
    val infoOverlay = InfoOverlay(ctx, battery, { overlay.cpuTemp() }, { batteryTemp }, { batteryLevel })
    /** Gaya Info Overlay yang sedang dipratinjau dari halamannya (null = tidak). */
    private var infoPreview: InfoOverlayStyle.Style? = null
    /** Garis tepi untuk gelembung, dan gayanya yang sedang dipratinjau (null = tidak). */
    private val bubbleEdge = BubbleEdge(ctx, prefs)

    /** Cahaya di tepi layar saat tombol bahu ditekan. */
    val triggerGlow = TriggerGlow(ctx, prefs)
    private var bubblePreview: BubbleEdgeStyle.Style? = null
    /** Riwayat baterai (dibaca halaman Riwayat dan laporan bug). */
    val history = BatteryHistory(ctx, prefs, battery)
    val overrides = GameOverrides(ctx, prefs)
    private val toolbox = GameToolbox(ctx, this)
    /** Laporan sesi game (thread latar sendiri). */
    private val report = GameReport(ctx, prefs, overlay)
    /** Banner gaya HyperOS (pengingat istirahat). */
    private val banner = GameBanner(ctx)
    /** Animasi charger saat dicolok (gaya RROS). */
    private val chargingAnim = ChargingAnimation(ctx)
    /** Notifikasi pengisian (gaya RROS): persen, perkiraan waktu penuh, lalu Cas selesai. */
    private val chargeNotifier = ChargeNotifier(ctx, battery)

    /** Paket di layar depan terakhir (untuk Bersihkan RAM). */
    var topPackage: String? = null
        private set

    // Masukan
    var batteryLevel = -1
        private set
    var plugged = false
        private set
    /** Suhu baterai (derajat C), NaN = belum diketahui. */
    var batteryTemp = Float.NaN
        private set
    /** Tingkat cas dingin yang berlaku (CoolCharge.NORMAL/HOT/VERY_HOT). */
    var coolLevel = CoolCharge.NORMAL
        private set
    var gameActive = false
        private set
    /** Game di depan (null = bukan game); dasar profil per game. */
    var gamePackage: String? = null
        private set
    /** Pratinjau overlay dari halaman Mode game sedang tampil. */
    private var previewing = false
    /** Gaya crosshair yang sedang dipratinjau dari halaman pengaturannya (null = tidak). */
    private var crosshairPreview: Crosshair.Style? = null

    /** Kunci gestur dari Game Toolbox: hanya untuk sesi game ini, lepas otomatis saat keluar game. */
    var gestureLocked = false
        private set
    private var booted = false

    // Keluaran terakhir. init.ingres_parts.rc mengembalikan input_suspend dan
    // night_charging ke 0 setiap boot, jadi nilai awalnya "0".
    private val written =
        mutableMapOf<String, String>(
            SysNodes.PROP_INPUT_SUSPEND to "0",
            SysNodes.PROP_NIGHT_CHARGING to "0",
        )
    var charge: ChargePolicy.State = ChargePolicy.decide(ChargePolicy.MODE_NORMAL, 0, -1, false, false, false)
        private set

    private var flatNonce = 0
    /** Waktu (elapsedRealtime) input_suspend terakhir diubah; 0 = belum pernah. */
    private var suspendChangedAt = 0L
    private var fccNonce = 0

    /** Penjaga bypass: memastikan FCC 0 benar-benar membuat baterai diam (lihat BypassGuard). */
    val bypassGuard = BypassGuard()
    private val bypassTick = Runnable { onBypassTick() }
    private val chargeNoticeTick = Runnable { updateChargeNotice() }
    private val hotBypass = HotBypass()
    private val tempWarning = TempWarning()

    /** Boros saat layar mati (halaman Riwayat baterai dan notifikasinya). */
    val drain = ScreenOffDrain(ctx, prefs)

    /** Lokasi & Bluetooth dan rapikan RAM saat layar mati lama. */
    val idle = IdleActions(ctx, prefs)
    /** Bekukan aplikasi otomatis setelah layar mati (Alat > Bekukan aplikasi). */
    private val autoFreeze = AutoFreeze(ctx, prefs)
    private val calibTick = Runnable { stepCalibration() }

    /** Pemakaian baterai per aplikasi hari ini (halaman Riwayat baterai). */
    val usage = AppUsageToday(prefs) { drain.usageByUid() }

    /** Awal sesi game di depan (elapsedRealtime), 0 = bukan game. */
    var gameStartedAt = 0L
        private set
    /** Game di depan ditandai game oleh pembuatnya (syarat resolusi & FPS per game). */
    var gameTuningSupported = false
        private set
    private val breakTick = Runnable { onBreakTick() }

    /** GameKeys (aplikasi + gamekeyd) terpasang di ROM ini. */
    val gameKeysInstalled: Boolean by lazy { EntryPoints.isInstalled(ctx, GameKeysControl.PKG) }

    /**
     * Tombol bahu dipakai GameKeys (mengetuk layar): hanya saat sakelar GameKeys menyala dan game
     * dari daftar sedang dibuka. Selain itu tombol bahu menjalankan aksi Ingres Parts, termasuk di
     * dalam game bila GameKeys dimatikan.
     */
    val gameKeysOwnsTriggers: Boolean
        get() = gameActive && prefs.gameKeysEnabled && gameKeysInstalled

    /** Bypass sedang berjalan karena baterai panas. */
    val hotBypassActive: Boolean
        get() = hotBypass.active()

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val gameKeysToken = Any()

    /** Dipanggil sekali saat proses mulai. */
    fun start() {
        // Batas arus yang belum dilepas (app atau HP mati saat bypass/cas dingin): lepas dulu.
        if (prefs.pendingFccRestore > 0) {
            Log.w(TAG, "Melepas batas arus cas yang tertinggal")
            if (write(SysNodes.PROP_FCC, SysNodes.FCC_RELEASE, force = true)) prefs.pendingFccRestore = 0
        }
        Notifier.ensure(ctx)
        applyAll()
        applyRomAnimations()
        applyGlass()
        applyCacheSchedule()
        NetCombo.applySaved(ctx, prefs)
        StatusBarTwoRows.applySaved(ctx, prefs)
        BubbleLink.applyCount(ctx, prefs)
        MonetColors.start(ctx, prefs)
        idle.onStart(ctx.getSystemService(PowerManager::class.java)?.isInteractive ?: true)
        infoOverlay.onScreen(ctx.getSystemService(PowerManager::class.java)?.isInteractive ?: true)
        JamesDspNotification.hideOnce(ctx, prefs)
    }

    /** Job pembersih cache otomatis mengikuti jadwal (Alat > Pembersih cache). Idempoten. */
    fun applyCacheSchedule() {
        CacheCleaner.applySchedule(ctx, prefs.cacheSchedule)
    }

    /**
     * Sesudah cadangan dipulihkan (thread utama): semua yang biasanya diterapkan saat app mulai,
     * supaya berlaku tanpa reboot. [oldTunings] dan [oldCombo] = keadaan sebelum dipulihkan.
     */
    fun applyRestored(oldTunings: Map<String, GameTuning.Tuning>, oldCombo: Boolean) {
        applyAll()
        applyRomAnimations()
        applyGlass()
        applyCacheSchedule()
        val combo = NetCombo.isOn(ctx, prefs)
        if (combo != oldCombo) NetCombo.set(ctx, prefs, combo)
        StatusBarTwoRows.applyRestored(ctx, prefs)
        BubbleLink.applyCount(ctx, prefs)
        MonetColors.applySaved(ctx, prefs)
        val tunings = prefs.gameTunings
        // Game yang tidak ada lagi di setelan yang dipulihkan kembali ke bawaan.
        val changed = tunings + (oldTunings - tunings.keys).mapValues { GameTuning.Tuning.DEFAULT }
        if (changed.isNotEmpty()) Thread({ GameModeControl.applyAll(ctx, changed) }, "ingres-pulih").start()
    }

    fun onBootCompleted() {
        booted = true
        applyAll()
        applyRomAnimations()
        applyGlass()
        // Akses notifikasi aplikasi Dolby (berjalan di latar + profil otomatis) selalu menyala:
        // diberikan lagi tiap boot bila mati (mis. setelah aplikasi Dolby dimatikan lalu dinyalakan).
        DefaultAccess.grantDolbyListener(ctx)
        // GameManagerService sudah menyimpan setelan ini; tulis ulang supaya selalu sama.
        val tunings = prefs.gameTunings
        if (tunings.isNotEmpty()) Thread { GameModeControl.applyAll(ctx, tunings) }.start()
        // HAL layar bisa menyetel ulang mode warna saat boot; tulis ulang Flat sekali lagi.
        if (prefs.flatMode) pushFlat("1")
        // SystemUI memasang ulang warna wallpaper saat boot; pastikan palet kustom di atasnya.
        MonetColors.applySaved(ctx, prefs)
        Thread({ HomeShortcuts.repair(ctx) }, "ingres-pintasan").start()
    }

    /** Charger dicolok (ACTION_POWER_CONNECTED). Tidak diputar selama game (menutupi layar). */
    fun onPowerConnected() {
        if (gameActive) return
        // Batas cas memutus input charger (input_suspend); saat diputus/disambung lagi charger
        // bisa tampak dicabut lalu dicolok. Itu bukan colokan pengguna: jangan putar (dan jangan
        // menyalakan layar, mis. tengah malam saat cas dilanjutkan).
        val sinceSuspend = SystemClock.elapsedRealtime() - suspendChangedAt
        if (written[SysNodes.PROP_INPUT_SUSPEND] == "1" || (suspendChangedAt != 0L && sinceSuspend < SUSPEND_QUIET_MS)) return
        if (prefs.chargeAnimSource != RomAnimations.SOURCE_PARTS) return
        chargingAnim.onPowerConnected(prefs.chargeAnimStyle, prefs.chargeAnimWake)
    }

    fun onPowerDisconnected() {
        chargingAnim.onPowerDisconnected()
    }

    /**
     * Animasi bawaan ROM (charger, layar mati) diatur sesuai sumber pilihan pengguna, supaya
     * tidak bertumpuk dengan animasi Ingres Parts. Saat app mulai, saat boot, dan saat diubah.
     */
    fun applyRomAnimations() {
        try {
            RomAnimations.applyCharge(ctx, prefs)
            RomAnimations.applyScreenOff(ctx, prefs)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengatur animasi bawaan ROM", e)
        }
    }

    /** Efek kaca sistem dan animasi layar hidup (hanya ROM yang framework-nya sudah ditambal). */
    fun applyGlass() = GlassEffects.apply(ctx, prefs)

    /** Coba animasi layar mati: layar dimatikan seperti menekan tombol daya. */
    fun tryScreenOff() {
        try {
            ctx.getSystemService(PowerManager::class.java)?.goToSleep(SystemClock.uptimeMillis())
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mematikan layar", e)
        }
    }

    /** Pratinjau animasi charger dari halaman pengaturan. */
    fun previewChargingAnimation(style: String) {
        chargingAnim.preview(style)
    }

    /** @param tempC suhu baterai (derajat C), NaN bila tidak ada */
    fun onBattery(level: Int, isPlugged: Boolean, tempC: Float) {
        battery.learnIfNeeded(isPlugged)
        history.onBattery(level, isPlugged, tempC)
        drain.onPlugged(isPlugged)
        val sameTemp = tempC == batteryTemp || (tempC.isNaN() && batteryTemp.isNaN())
        if (level != batteryLevel || isPlugged != plugged) usage.sample(force = isPlugged != plugged)
        if (level == batteryLevel && isPlugged == plugged && sameTemp) return
        batteryLevel = level
        plugged = isPlugged
        batteryTemp = tempC
        if (gameActive) report.onBattery(level, isPlugged)
        stepCalibration(apply = false)
        applyCharge()
        if (tempWarning.update(prefs.tempWarnEnabled, tempC, prefs.tempWarnTemp)) postTempWarning(tempC)
    }

    /**
     * Notifikasi baterai panas dengan penyebabnya: sedang dicas (berapa watt), aplikasi di layar,
     * suhu CPU, atau layar mati. Dibaca di thread latar (thermal HAL lewat binder).
     */
    private fun postTempWarning(tempC: Float) {
        val pkg = topPackage
        val isPlugged = plugged
        val hot = hotBypass.active()
        Thread {
            try {
                val loc = Locale.getDefault()
                val screenOn = ctx.getSystemService(PowerManager::class.java)?.isInteractive ?: true
                val parts = ArrayList<String>()
                if (isPlugged) {
                    val sticky = ctx.registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
                    val mv = sticky?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, BatteryInfo.UNKNOWN) ?: BatteryInfo.UNKNOWN
                    val ma = battery.currentMa()
                    val w = if (ma != BatteryInfo.UNKNOWN && ma > 0) BatteryInfo.watts(mv, ma) else Float.NaN
                    parts +=
                        if (w.isNaN() || w < 0.5f) ctx.getString(R.string.temp_warn_charging)
                        else ctx.getString(R.string.temp_warn_charging_w, String.format(loc, "%.1f", w))
                }
                if (!screenOn) {
                    parts += ctx.getString(R.string.temp_warn_screen_off)
                } else if (pkg != null && pkg != ctx.packageName) {
                    val label =
                        try {
                            val pm = ctx.packageManager
                            pm.getApplicationInfo(pkg, android.content.pm.PackageManager.ApplicationInfoFlags.of(0L)).loadLabel(pm).toString()
                        } catch (e: Exception) {
                            null
                        }
                    if (label != null) parts += ctx.getString(R.string.temp_warn_app, label)
                }
                val cpu = overlay.cpuTemp()
                if (!cpu.isNaN()) parts += ctx.getString(R.string.temp_warn_cpu, String.format(loc, "%.0f", cpu))
                parts +=
                    when {
                        hot -> ctx.getString(R.string.temp_warn_advice_hot_bypass)
                        isPlugged -> ctx.getString(R.string.temp_warn_advice_plugged)
                        else -> ctx.getString(R.string.temp_warn_advice)
                    }
                Notifier.post(
                    ctx,
                    Notifier.ID_TEMP,
                    ctx.getString(R.string.temp_warn_title, String.format(loc, "%.1f", tempC)),
                    parts.joinToString(" "),
                    null,
                )
            } catch (e: Exception) {
                Log.w(TAG, "Gagal mengirim peringatan suhu", e)
            }
        }.start()
    }

    private fun postDrainAlert(s: DrainReport.Session) {
        val loc = Locale.getDefault()
        val minutes = (s.durationMs() / 60_000).toInt()
        val dur = ctx.getString(R.string.duration_hm, minutes / 60, minutes % 60)
        var text = ctx.getString(R.string.drain_alert_text, s.drop(), dur, String.format(loc, "%.1f", s.perHour()))
        if (s.top.isNotEmpty()) {
            val who =
                s.top.joinToString(", ") {
                    ctx.getString(R.string.drain_who_item, ScreenOffDrain.uidLabel(ctx, it.uid), String.format(loc, "%.0f", it.mah))
                }
            text += " " + ctx.getString(R.string.drain_alert_who, who)
        }
        Notifier.post(ctx, Notifier.ID_DRAIN, ctx.getString(R.string.drain_alert_title), text, Notifier.SCREEN_HISTORY)
    }

    fun onForeground(pkg: String) {
        topPackage = pkg
        setGame(if (pkg in prefs.games) pkg else null)
    }

    fun onScreenOff() {
        chargingAnim.onScreenOff()
        history.onScreen(false)
        drain.onScreenOff()
        usage.sample()
        setGame(null)
        NetCombo.onScreen(ctx, prefs, false)
        idle.onScreenOff()
        autoFreeze.onScreenOff(topPackage) { plugged }
        infoOverlay.onScreen(false)
    }

    fun onScreenOn() {
        NetCombo.onScreen(ctx, prefs, true)
        idle.onScreenOn()
        autoFreeze.onScreenOn()
        infoOverlay.onScreen(true)
        JamesDspNotification.hideOnce(ctx, prefs)
        history.onScreen(true)
        usage.sample()
        drain.onScreenOn { postDrainAlert(it) }
        // Panel bisa melupakan mode Flat saat layar mati; tulis ulang.
        if (prefs.flatMode) pushFlat("1")
    }

    /**
     * Game di depan berubah: [pkg] = game dari daftar, null = keluar game. Pindah langsung dari game
     * satu ke game lain juga dihitung, supaya profil game baru dipakai dan laporan sesinya terpisah.
     */
    private fun setGame(pkg: String?) {
        if (pkg == gamePackage) return
        val wasActive = gameActive
        gamePackage = pkg
        gameActive = pkg != null
        gestureLocked = false
        crosshair.stopAdjust()
        gameStartedAt = if (pkg != null) SystemClock.elapsedRealtime() else 0L
        gameTuningSupported = pkg != null && GameModeControl.isGame(ctx, pkg)
        if (pkg == null) banner.hideNow()
        Log.d(TAG, "Mode game: ${pkg ?: "mati"}")
        applyAll()
        if (pkg != null) {
            if (prefs.gameReport) report.onGameStart(pkg, effectiveThermal().key, batteryLevel, plugged)
        } else if (wasActive) {
            report.onGameStop()
        }
    }

    /** Profil game di depan (bawaan = ikut setelan Mode game). */
    private fun profile(): GameProfiles.Profile = prefs.gameProfile(gamePackage)

    private fun effectiveThermal(): ThermalProfile =
        ThermalProfile.effective(prefs.thermalBase, gameActive, GameProfiles.thermalKey(profile(), prefs.thermalGame))

    // Game Toolbox: nilai dan sakelar untuk game di depan. Game dengan isian profil sendiri
    // mengubah profilnya; selain itu setelan Mode game yang diubah.

    /** Overlay FPS untuk game ini. */
    val gameOverlayOn: Boolean
        get() = GameProfiles.flag(profile().overlay, prefs.gameOverlay)

    fun toggleGameOverlay() {
        val pkg = gamePackage
        val p = profile()
        if (pkg != null && p.overlay != GameProfiles.SWITCH_GAME) prefs.setGameProfile(pkg, p.withOverlay(GameProfiles.toggled(p.overlay)))
        else prefs.gameOverlay = !prefs.gameOverlay
        applyAll()
    }

    /** Crosshair untuk game ini. */
    val gameCrosshairOn: Boolean
        get() = GameProfiles.flag(profile().crosshair, prefs.gameCrosshair)

    fun toggleGameCrosshair() {
        val pkg = gamePackage
        val p = profile()
        if (pkg != null && p.crosshair != GameProfiles.SWITCH_GAME) prefs.setGameProfile(pkg, p.withCrosshair(GameProfiles.toggled(p.crosshair)))
        else prefs.gameCrosshair = !prefs.gameCrosshair
        applyAll()
    }

    /** Suhu CPU (derajat C, NaN bila tidak ada) untuk Game Toolbox. */
    fun cpuTemp(): Float = overlay.cpuTemp()

    /** Resolusi & batas FPS game di depan. */
    val gameTuning: GameTuning.Tuning
        get() = prefs.gameTuning(gamePackage)

    /**
     * Simpan dan terapkan resolusi/FPS game [pkg]. false bila Android menolaknya (app tidak
     * ditandai game oleh pembuatnya); setelan tetap disimpan.
     */
    fun setGameTuning(pkg: String, t: GameTuning.Tuning): Boolean {
        prefs.setGameTuning(pkg, t)
        return GameModeControl.apply(ctx, pkg, t)
    }

    /** Game Toolbox: resolusi berikutnya untuk game di depan (berlaku setelah game dibuka ulang). */
    fun cycleGameRes(): Boolean {
        val pkg = gamePackage ?: return false
        return setGameTuning(pkg, gameTuning.nextRes())
    }

    /** Game Toolbox: batas FPS berikutnya untuk game di depan (langsung berlaku). */
    fun cycleGameFps(): Boolean {
        val pkg = gamePackage ?: return false
        return setGameTuning(pkg, gameTuning.nextFps())
    }

    /** Pengingat istirahat: jadwal ulang dari awal sesi game (dipanggil applyAll). */
    private fun scheduleBreak() {
        handler.removeCallbacks(breakTick)
        if (!gameActive || gameStartedAt == 0L) return
        val delay = BreakReminder.delayMs(gameStartedAt, SystemClock.elapsedRealtime(), prefs.breakMinutes)
        if (delay > 0) handler.postDelayed(breakTick, delay)
    }

    private fun onBreakTick() {
        if (!gameActive) return
        val played = SystemClock.elapsedRealtime() - gameStartedAt
        val hm = BreakReminder.hoursMinutes(played)
        val heading =
            if (hm[0] > 0) ctx.getString(R.string.break_title_hm, hm[0], hm[1])
            else ctx.getString(R.string.break_title_m, hm[1])
        val temp = if (batteryTemp.isNaN()) "-" else String.format(Locale.getDefault(), "%.0f°C", batteryTemp)
        banner.show(R.drawable.ic_tb_timer, heading, ctx.getString(R.string.break_body, batteryLevel.coerceAtLeast(0), temp))
        scheduleBreak()
    }

    /** Mode geser crosshair (Game Toolbox): false bila crosshair tidak tampil. */
    fun startCrosshairAdjust(): Boolean = gameActive && crosshair.startAdjust()

    /** Hasil mode geser: disimpan sebagai gaya khusus game ini (disalin dari gaya umum bila belum ada). */
    private fun onCrosshairMoved(x: Int, y: Int) {
        val pkg = gamePackage ?: return
        prefs.setCrosshairStyle(pkg, prefs.crosshairStyleOf(pkg).withOffset(x, y))
        applyCrosshair()
    }

    /** Pratinjau crosshair dari halaman pengaturannya (null = tutup pratinjau). */
    fun previewCrosshair(style: Crosshair.Style?) {
        crosshairPreview = style
        applyCrosshair()
    }

    /** Sentuhan 480 Hz untuk game ini. */
    val gameTouchOn: Boolean
        get() = GameProfiles.flag(profile().touch, prefs.gameTouch)

    fun toggleGameTouch() {
        val pkg = gamePackage
        val p = profile()
        if (pkg != null && p.touch != GameProfiles.SWITCH_GAME) prefs.setGameProfile(pkg, p.withTouch(GameProfiles.toggled(p.touch)))
        else prefs.gameTouch = !prefs.gameTouch
        applyAll()
    }

    /** Kunci thermal untuk game ini (kunci profil atau ThermalProfile.KEY_FOLLOW). */
    val gameThermalKey: String
        get() = GameProfiles.thermalKey(profile(), prefs.thermalGame)

    fun setGameThermal(key: String) {
        val pkg = gamePackage
        val p = profile()
        if (pkg != null && p.thermal != GameProfiles.THERMAL_GAME) prefs.setGameProfile(pkg, p.withThermal(key))
        else prefs.thermalGame = key
        applyAll()
    }

    /** Nyalakan/matikan kunci gestur (Game Toolbox); hanya berlaku selama game terbuka. */
    fun setGestureLock(on: Boolean) {
        gestureLocked = on && gameActive
        applyAll()
    }

    /** Panggil setelah setelan berubah dari UI. */
    fun applyAll() {
        scheduleBreak()
        applyCharge()
        applyThermal()
        applyTouch()
        applyOverlay()
        applyCrosshair()
        applyInfoOverlay()
        applyBubbleEdge()
        applyFlat()
        applyGameKeys()
        applyGameExtras()
        applyAccessibility()
    }

    /**
     * Selama game: notifikasi pop-up, kunci kecerahan, mode warna, dan Game Toolbox. Di luar game
     * (juga saat app baru mulai) semua dikembalikan ke nilai aslinya.
     */
    private fun applyGameExtras() {
        // Game yang juga ada di Game Space: dua-duanya diurus Game Space supaya tidak bentrok.
        val gameSpace = gameActive && overrides.gameSpaceHandles(topPackage)
        overrides.headsUp(gameActive && prefs.gameHideHeadsUp && !gameSpace)
        overrides.brightness(gameActive && prefs.gameLockBrightness && !gameSpace)
        overrides.colorMode(if (gameActive) GameProfiles.colorMode(profile(), prefs.gameColorMode) else ColorModes.FOLLOW)
        overrides.gestureLock(gameActive && gestureLocked && prefs.toolboxEnabled)
        if (gameActive && prefs.toolboxEnabled) toolbox.show() else toolbox.hide()
    }

    /**
     * Cahaya tombol bahu butuh layanan aksesibilitas untuk mengetahui tombolnya ditekan, tetapi tidak
     * menyalakannya sendiri: hanya ikut bila sudah menyala untuk fitur lain.
     */
    val glowHasKeys: Boolean
        get() = prefs.a11yAlways || prefs.toolboxEnabled || triggersOutsideGame

    /** Ada aksi tombol bahu di luar game. */
    val triggersOutsideGame: Boolean
        get() =
            prefs.triggerUpper != TriggerAction.NONE ||
                prefs.triggerLower != TriggerAction.NONE ||
                prefs.triggerCombo != TriggerAction.NONE

    /** Tombol bahu perlu disaring: ada aksinya, atau cahayanya menyala. */
    val wantsTriggerKeys: Boolean
        get() = triggersOutsideGame || prefs.glow.trigger

    /**
     * Layanan aksesibilitas menyala bawaan (a11yAlways), dan selalu menyala bila tombol bahu di luar
     * game atau Game Toolbox dipakai. Bila pengguna mengubahnya di Setelan > Aksesibilitas sejak
     * terakhir ditulis di sini, pilihan pengguna yang diikuti (mis. aplikasi bank menolak layanan
     * aksesibilitas aktif -> dimatikan pengguna -> tidak dinyalakan lagi).
     */
    private fun applyAccessibility() {
        val last = prefs.a11yLastSet
        val now = IngresAccessibilityService.isEnabled(ctx)
        if (last != null && now != last) prefs.a11yAlways = now
        val want = prefs.a11yAlways || prefs.toolboxEnabled || triggersOutsideGame
        IngresAccessibilityService.update(ctx, want)
        prefs.a11yLastSet = want
        IngresAccessibilityService.instance?.setKeyFilter(wantsTriggerKeys)
        if (!prefs.glow.trigger) triggerGlow.hide()
    }

    /** Kalibrasi baterai sedang berjalan: batas cas dan bypass biasa ditunda. */
    val calibrating: Boolean
        get() = Calibration.active(prefs.calibration.stage)

    fun startCalibration() {
        prefs.calibration = Calibration.start(System.currentTimeMillis())
        postCalibration(Calibration.CHARGE_FULL)
        stepCalibration(apply = false)
        applyCharge()
    }

    fun cancelCalibration() {
        handler.removeCallbacks(calibTick)
        prefs.calibration = Calibration.State(Calibration.OFF, 0, 0)
        Notifier.cancel(ctx, Notifier.ID_CALIB)
        applyCharge()
    }

    /**
     * Maju ke tahap kalibrasi berikutnya bila syaratnya terpenuhi (dari siaran baterai dan pewaktu
     * selama menahan di 100%).
     */
    private fun stepCalibration(apply: Boolean = true) {
        handler.removeCallbacks(calibTick)
        val before = prefs.calibration
        if (!Calibration.active(before.stage)) return
        val now = System.currentTimeMillis()
        val step = Calibration.step(before, batteryLevel, plugged, now)
        if (step.state.stage != before.stage || step.state.fullSince != before.fullSince) prefs.calibration = step.state
        when (step.event) {
            Calibration.EV_NEXT -> postCalibration(step.state.stage)
            Calibration.EV_DONE -> postCalibration(STAGE_DONE)
            Calibration.EV_EXPIRED -> postCalibration(STAGE_EXPIRED)
        }
        val left = Calibration.holdLeftMs(step.state, now)
        if (left >= 0) handler.postDelayed(calibTick, left + 1_000L)
        if (apply && step.event != Calibration.EV_NONE) applyCharge()
    }

    private fun postCalibration(stage: Int) {
        val (title, text) =
            when (stage) {
                Calibration.CHARGE_FULL -> R.string.calib_n1_title to R.string.calib_n1_text
                Calibration.DRAIN -> R.string.calib_n2_title to R.string.calib_n2_text
                Calibration.RECHARGE -> R.string.calib_n3_title to R.string.calib_n3_text
                STAGE_DONE -> R.string.calib_done_title to R.string.calib_done_text
                else -> R.string.calib_expired_title to R.string.calib_expired_text
            }
        Notifier.post(ctx, Notifier.ID_CALIB, ctx.getString(title), ctx.getString(text, Calibration.LOW_LEVEL), Notifier.SCREEN_CALIB)
    }

    private fun applyCharge() {
        val now = SystemClock.elapsedRealtime()
        val hot = hotBypass.update(prefs.hotBypassEnabled, plugged, batteryTemp, prefs.hotBypassTemp, now)
        // Kalibrasi: baterai harus bisa 100% (batas cas & bypass biasa ditunda; bypass panas tetap).
        val calib = calibrating
        val mode = if (calib) ChargePolicy.MODE_NORMAL else prefs.chargeMode
        val wanted = hot || (!calib && prefs.bypassEnabled && (!prefs.bypassGameOnly || gameActive))
        val bypassWanted = bypassGuard.update(wanted, plugged, batteryLevel, now)
        val next =
            ChargePolicy.decide(
                mode,
                prefs.chargeLimit,
                batteryLevel,
                plugged,
                charge.suspendInput,
                bypassWanted,
            )
        charge = next
        coolLevel = CoolCharge.decide(prefs.coolEnabled, plugged, batteryTemp, prefs.coolTemp, coolLevel)
        write(SysNodes.PROP_NIGHT_CHARGING, if (next.nightCharging) "1" else "0")
        // Bypass (FCC 0) menang; selain itu batas paling ketat dari cas dingin dan batas daya.
        val fcc =
            ChargeCurrent.target(
                plugged,
                next.bypass,
                CoolCharge.fccUa(coolLevel),
                ChargeCurrent.powerCapUa(prefs.powerLimitEnabled, prefs.powerLimitWatts),
            )
        applyFcc(fcc)
        write(SysNodes.PROP_INPUT_SUSPEND, if (next.suspendInput) "1" else "0")
        scheduleBypassTick()
        updateChargeNotice()
    }

    /** Teks keadaan cas sekarang (halaman Baterai, dasbor, dan notifikasi pengisian). */
    fun chargeStatusRes(): Int {
        val c = charge
        return when {
            c.bypass && hotBypassActive -> R.string.status_bypass_hot
            c.bypass -> R.string.status_bypass
            c.suspendInput -> R.string.status_held
            plugged && coolLevel == CoolCharge.VERY_HOT -> R.string.status_cool_very_hot
            plugged && coolLevel == CoolCharge.HOT -> R.string.status_cool
            plugged && prefs.powerLimitEnabled -> R.string.status_power_limited
            plugged -> R.string.status_charging
            else -> R.string.status_unplugged
        }
    }

    /**
     * Notifikasi pengisian: dihitung ulang tiap status cas berubah (applyCharge) dan tiap
     * CHARGE_NOTICE_TICK_MS selama dicolok, supaya perkiraan waktu tetap baru walau persen belum naik.
     */
    private fun updateChargeNotice() {
        val now = SystemClock.elapsedRealtime()
        val transientUnplug = suspendChangedAt != 0L && now - suspendChangedAt < SUSPEND_QUIET_MS
        chargeNotifier.update(
            prefs.chargeNotifEnabled,
            plugged,
            transientUnplug,
            batteryLevel,
            if (calibrating) ChargePolicy.MODE_NORMAL else prefs.chargeMode,
            prefs.chargeLimit,
            charge.suspendInput,
            charge.bypass,
            chargeStatusRes(),
        )
        if (!chargeNotifier.active) {
            handler.removeCallbacks(chargeNoticeTick)
        } else if (!handler.hasCallbacks(chargeNoticeTick)) {
            handler.postDelayed(chargeNoticeTick, CHARGE_NOTICE_TICK_MS)
        }
    }

    /** Jadwal sampel tetap tiap TICK_MS: peristiwa baterai yang sering tidak boleh menundanya terus. */
    private fun scheduleBypassTick() {
        if (!bypassGuard.bypassing()) {
            handler.removeCallbacks(bypassTick)
        } else if (!handler.hasCallbacks(bypassTick)) {
            handler.postDelayed(bypassTick, bypassGuard.tickMs())
        }
    }

    /** Ukur arus baterai selama bypass: tulis ulang FCC 0 bila perlu, atau kembali ke cas biasa. */
    private fun onBypassTick() {
        if (!bypassGuard.bypassing()) return
        val now = SystemClock.elapsedRealtime()
        val rewrite = bypassGuard.sample(battery.currentMa(), now)
        if (rewrite && charge.bypass) {
            Log.w(TAG, "Bypass: baterai masih terisi ${bypassGuard.lastMa()} mA, FCC 0 ditulis ulang")
            forceFcc(SysNodes.FCC_BYPASS)
        }
        // Bypass karena panas selesai setelah baterai dingin dan waktu minimal lewat (tanpa
        // menunggu peristiwa baterai berikutnya).
        val hotEnded =
            hotBypass.active() &&
                !hotBypass.update(prefs.hotBypassEnabled, plugged, batteryTemp, prefs.hotBypassTemp, now)
        if (!bypassGuard.bypassing()) {
            Log.w(TAG, "Bypass dihentikan: ${BypassGuard.name(bypassGuard.state())} (${bypassGuard.lastMa()} mA)")
            applyCharge()
        } else if (hotEnded) {
            applyCharge()
        } else {
            handler.postDelayed(bypassTick, bypassGuard.tickMs())
        }
    }

    /** Tulis FCC lagi walau nilainya sama (init hanya terpicu bila properti berubah). */
    private fun forceFcc(v: String) {
        if (write(SysNodes.PROP_FCC, v, force = true)) {
            fccNonce++
            SysNodes.setProp(SysNodes.PROP_FCC_APPLY, "${SystemClock.elapsedRealtime()}.$fccNonce")
        }
    }

    /**
     * Batas arus cas baterai (FCC): "0" = bypass (HP berjalan dari charger), angka uA = cas dingin
     * atau batas daya, null = tanpa batas. ingres memakai qti_battery_charger yang meneruskan nilai ke ADSP sebagai
     * batas tetap, jadi saat selesai FCC TIDAK diisi angka (itu membatasi cas berikutnya),
     * melainkan dilepas dengan nilai negatif (UINT_MAX di ADSP).
     */
    private fun applyFcc(target: String?) {
        val pending = prefs.pendingFccRestore > 0
        if (target != null) {
            // Tandai dulu (commit) supaya batas bisa dilepas walau proses mati sesudahnya.
            if (!pending) prefs.pendingFccRestore = 1
            write(SysNodes.PROP_FCC, target, force = !pending)
        } else if (pending) {
            if (write(SysNodes.PROP_FCC, SysNodes.FCC_RELEASE, force = true)) prefs.pendingFccRestore = 0
        }
    }

    private fun applyThermal() {
        val p = effectiveThermal()
        if (gameActive) report.onProfile(p.key)
        if (!booted) return
        val value = p.sconfig.toString()
        // Profil bawaan ROM (20) sudah ditulis ROM saat boot: jangan menulis apa pun sampai
        // pengguna memilih profil lain, supaya bawaan Ingres Parts = perilaku ROM.
        if (written[SysNodes.PROP_SCONFIG] == null && p.sconfig == ThermalProfile.ROM_DEFAULT_SCONFIG) return
        write(SysNodes.PROP_SCONFIG, value)
    }

    /**
     * Sampling sentuh (driver Goodix ingres): bump_sample_rate 1 = 480 Hz, 0 = 240 Hz. Node tidak
     * bisa dibaca, jadi nilainya ditentukan penuh dari setelan Ingres Parts: 480 Hz di semua aplikasi,
     * atau hanya saat game di daftar dibuka. Sakelar "High touch polling rate" di Setelan
     * dihilangkan (sm8450-common) selama Ingres Parts terpasang, supaya tidak bentrok.
     */
    private fun applyTouch() {
        val high = prefs.touchAlways || (gameActive && gameTouchOn)
        write(SysNodes.PROP_TOUCH_BOOST, if (high) "1" else "0")
    }

    private fun applyOverlay() {
        // Pratinjau tetap tampil walau setelan lain diubah selagi halaman Mode game terbuka.
        if ((gameActive && gameOverlayOn) || previewing) overlay.show() else overlay.hide()
    }

    private fun applyCrosshair() {
        val preview = crosshairPreview
        when {
            preview != null -> crosshair.show(preview)
            gameActive && gameCrosshairOn -> crosshair.show(prefs.crosshairStyleOf(gamePackage))
            else -> crosshair.hide()
        }
    }

    private fun applyFlat() {
        val v = if (prefs.flatMode) "1" else "0"
        // Belum pernah diubah dan mati: biarkan panel apa adanya.
        if (written[SysNodes.PROP_FLAT] == null && v == "0") return
        if (written[SysNodes.PROP_FLAT] != v) pushFlat(v)
    }

    /** Isi nilai lalu naikkan nonce pemicu, supaya init menulis walau nilainya sama. */
    private fun pushFlat(v: String) {
        if (write(SysNodes.PROP_FLAT, v, force = true)) {
            flatNonce++
            SysNodes.setProp(SysNodes.PROP_FLAT_APPLY, "${android.os.SystemClock.elapsedRealtime()}.$flatNonce")
        }
    }

    /**
     * Tombol bahu: gamekeyd (GameKeys) dijalankan ROM saat boot selesai dan mengambil alih layar
     * sentuh (sentuhan diteruskan lewat uinput). Dimatikan = layanan aksesibilitas GameKeys dimatikan
     * dan prosesnya dihentikan, lalu gamekeyd dihentikan. Dinyalakan = gamekeyd dijalankan, layanan
     * aksesibilitas menyusul setelah gamekeyd siap (lihat GameKeysControl). Tidak menyentuh apa pun
     * selama pengguna belum pernah mematikannya, dan baru ditulis sesudah boot.
     */
    private fun applyGameKeys() {
        if (!booted) return
        val on = prefs.gameKeysEnabled
        val v = if (on) "1" else "0"
        if (written[SysNodes.PROP_GAMEKEYS] == null && on) return
        if (written[SysNodes.PROP_GAMEKEYS] == v) return
        if (!EntryPoints.isInstalled(ctx, GameKeysControl.PKG)) return
        handler.removeCallbacksAndMessages(gameKeysToken)
        if (on) {
            write(SysNodes.PROP_GAMEKEYS, v)
            handler.postDelayed({ GameKeysControl.setAccessibility(ctx, true) }, gameKeysToken, GAMEKEYS_START_MS)
        } else {
            GameKeysControl.setAccessibility(ctx, false)
            GameKeysControl.forceStop(ctx)
            write(SysNodes.PROP_GAMEKEYS, v)
        }
    }

    private fun applyInfoOverlay() {
        val s = infoPreview ?: if (prefs.infoOverlay) prefs.infoOverlayStyle else null
        if (s != null) infoOverlay.show(s) else infoOverlay.hide()
        infoOverlay.setGameActive(gameActive)
    }

    private fun applyBubbleEdge() {
        val s = bubblePreview ?: prefs.bubbleEdge
        if (s.on && !(s.hideInGame && gameActive) && BubbleLink.isSupported(ctx)) bubbleEdge.show(s) else bubbleEdge.hide()
    }

    /** Halaman Gelembung: slider sedang digeser (null = selesai, pakai yang tersimpan). */
    fun previewBubbleEdge(style: BubbleEdgeStyle.Style?) {
        bubblePreview = style
        applyBubbleEdge()
    }

    fun openBubblePanel() = bubbleEdge.openPanel()

    /** Pratinjau dari halaman Info Overlay: tampil dengan gaya ini walau sakelarnya mati (null = selesai). */
    fun previewInfoOverlay(style: InfoOverlayStyle.Style?) {
        infoPreview = style
        applyInfoOverlay()
    }

    /** Uji overlay dari UI tanpa harus membuka game. */
    fun previewOverlay(show: Boolean) {
        previewing = show
        applyOverlay()
    }

    private fun write(key: String, value: String, force: Boolean = false): Boolean {
        if (!force && written[key] == value) return true
        val ok = SysNodes.setProp(key, value)
        if (ok) {
            if (key == SysNodes.PROP_INPUT_SUSPEND && written[key] != value) suspendChangedAt = SystemClock.elapsedRealtime()
            written[key] = value
        }
        return ok
    }

    private companion object {
        const val TAG = "IngresParts"
        /** Notifikasi kalibrasi selain tahap: selesai / dihentikan. */
        const val STAGE_DONE = 100
        const val STAGE_EXPIRED = 101
        /** Jeda sebelum layanan aksesibilitas GameKeys dinyalakan lagi (gamekeyd mendaftarkan diri). */
        const val GAMEKEYS_START_MS = 1500L
        /** Siaran colok dalam jeda ini setelah input_suspend diubah dianggap bukan dari pengguna. */
        const val SUSPEND_QUIET_MS = 15_000L
        /** Notifikasi pengisian diperbarui paling lambat tiap ini selama dicolok. */
        const val CHARGE_NOTICE_TICK_MS = 30_000L
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.content.SharedPreferences
import org.ingres.parts.logic.BreakReminder
import org.ingres.parts.logic.BubbleEdgeStyle
import org.ingres.parts.logic.CacheClean
import org.ingres.parts.logic.Calibration
import org.ingres.parts.logic.ChargeCurrent
import org.ingres.parts.logic.ChargePolicy
import org.ingres.parts.logic.ColorModes
import org.ingres.parts.logic.CoolCharge
import org.ingres.parts.logic.Crosshair
import org.ingres.parts.logic.FreezeList
import org.ingres.parts.logic.GameList
import org.ingres.parts.logic.GameProfiles
import org.ingres.parts.logic.GameTuning
import org.ingres.parts.logic.GestureLock
import org.ingres.parts.logic.GlassFx
import org.ingres.parts.logic.GlassStyle
import org.ingres.parts.logic.GlowStyle
import org.ingres.parts.logic.HotBypass
import org.ingres.parts.logic.IdleRules
import org.ingres.parts.logic.InfoOverlayStyle
import org.ingres.parts.logic.MonetPalette
import org.ingres.parts.logic.OverlayPosition
import org.ingres.parts.logic.PhotoCrop
import org.ingres.parts.logic.StatusBarRows
import org.ingres.parts.logic.TempWarning
import org.ingres.parts.logic.ThermalProfile
import org.ingres.parts.logic.ToolboxPosition
import org.ingres.parts.logic.TriggerAction
import org.ingres.parts.charging.ChargingStyles

/**
 * Setelan Ingres Parts, disimpan di penyimpanan device-protected supaya terbaca sebelum
 * HP dibuka kuncinya sesudah boot. Semua bawaan = tidak mengubah apa pun dari ROM.
 */
class PartsPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.createDeviceProtectedStorageContext().getSharedPreferences("parts", Context.MODE_PRIVATE)

    var chargeMode: String
        get() = ChargePolicy.normalizeMode(prefs.getString(K_CHARGE_MODE, ChargePolicy.MODE_NORMAL))
        set(v) = prefs.edit().putString(K_CHARGE_MODE, ChargePolicy.normalizeMode(v)).apply()

    var chargeLimit: Int
        get() = ChargePolicy.clampLimit(prefs.getInt(K_CHARGE_LIMIT, ChargePolicy.DEFAULT_LIMIT))
        set(v) = prefs.edit().putInt(K_CHARGE_LIMIT, ChargePolicy.clampLimit(v)).apply()

    var bypassEnabled: Boolean
        get() = prefs.getBoolean(K_BYPASS, false)
        set(v) = prefs.edit().putBoolean(K_BYPASS, v).apply()

    var bypassGameOnly: Boolean
        get() = prefs.getBoolean(K_BYPASS_GAME_ONLY, true)
        set(v) = prefs.edit().putBoolean(K_BYPASS_GAME_ONLY, v).apply()

    /** Cas dingin: arus cas diturunkan saat baterai panas. */
    var coolEnabled: Boolean
        get() = prefs.getBoolean(K_COOL, false)
        set(v) = prefs.edit().putBoolean(K_COOL, v).apply()

    /** Suhu baterai (derajat C) mulai cas dingin. */
    var coolTemp: Int
        get() = CoolCharge.clampTemp(prefs.getInt(K_COOL_TEMP, CoolCharge.DEFAULT_TEMP))
        set(v) = prefs.edit().putInt(K_COOL_TEMP, CoolCharge.clampTemp(v)).apply()

    /** Bypass otomatis saat baterai panas ketika dicas (HotBypass). */
    var hotBypassEnabled: Boolean
        get() = prefs.getBoolean(K_HOT_BYPASS, false)
        set(v) = prefs.edit().putBoolean(K_HOT_BYPASS, v).apply()

    var hotBypassTemp: Int
        get() = HotBypass.clamp(prefs.getInt(K_HOT_BYPASS_TEMP, HotBypass.DEFAULT_C))
        set(v) = prefs.edit().putInt(K_HOT_BYPASS_TEMP, HotBypass.clamp(v)).apply()

    /** Notifikasi saat baterai panas, dengan penyebabnya (TempWarning). */
    var tempWarnEnabled: Boolean
        get() = prefs.getBoolean(K_TEMP_WARN, true)
        set(v) = prefs.edit().putBoolean(K_TEMP_WARN, v).apply()

    var tempWarnTemp: Int
        get() = TempWarning.clamp(prefs.getInt(K_TEMP_WARN_TEMP, TempWarning.DEFAULT_C))
        set(v) = prefs.edit().putInt(K_TEMP_WARN_TEMP, TempWarning.clamp(v)).apply()

    /** Notifikasi pengisian: status selama dicas dan Cas selesai (ChargeNotifier). */
    var chargeNotifEnabled: Boolean
        get() = prefs.getBoolean(K_CHARGE_NOTIF, true)
        set(v) = prefs.edit().putBoolean(K_CHARGE_NOTIF, v).apply()

    /** Jadwal pembersih cache otomatis (CacheClean: off, daily, weekly). Bawaan mati. */
    var cacheSchedule: String
        get() = CacheClean.normalize(prefs.getString(K_CACHE_SCHEDULE, CacheClean.OFF))
        set(v) = prefs.edit().putString(K_CACHE_SCHEDULE, CacheClean.normalize(v)).apply()

    /** Hasil pembersih cache otomatis terakhir (waktu ms, 0 = belum pernah). Tidak ikut cadangan. */
    val cacheAutoLast: Long
        get() = prefs.getLong(K_CACHE_AUTO_LAST, 0L)
    val cacheAutoApps: Int
        get() = prefs.getInt(K_CACHE_AUTO_APPS, 0)
    val cacheAutoBytes: Long
        get() = prefs.getLong(K_CACHE_AUTO_BYTES, 0L)

    fun recordCacheAuto(timeMs: Long, apps: Int, bytes: Long) {
        prefs.edit()
            .putLong(K_CACHE_AUTO_LAST, timeMs)
            .putInt(K_CACHE_AUTO_APPS, apps)
            .putLong(K_CACHE_AUTO_BYTES, bytes)
            .apply()
    }

    /** Bekukan aplikasi (FreezeList): paket ke tanda kunci (true = dilewati bekukan semua/otomatis). */
    var freezeList: Map<String, Boolean>
        get() = FreezeList.decode(prefs.getString(K_FREEZE_LIST, ""))
        set(v) = prefs.edit().putString(K_FREEZE_LIST, FreezeList.encode(v)).apply()

    /** Bekukan otomatis setelah layar mati [freezeDelay] menit. Bawaan mati. */
    var freezeAuto: Boolean
        get() = prefs.getBoolean(K_FREEZE_AUTO, false)
        set(v) = prefs.edit().putBoolean(K_FREEZE_AUTO, v).apply()

    var freezeDelay: Int
        get() = FreezeList.normalizeDelay(prefs.getInt(K_FREEZE_DELAY, FreezeList.DEFAULT_DELAY))
        set(v) = prefs.edit().putInt(K_FREEZE_DELAY, FreezeList.normalizeDelay(v)).apply()

    /** Yang dilewati bekukan otomatis: saat dicas, aplikasi yang sedang dipakai, yang ada notifikasinya. */
    var freezeSkipCharging: Boolean
        get() = prefs.getBoolean(K_FREEZE_SKIP_CHARGING, false)
        set(v) = prefs.edit().putBoolean(K_FREEZE_SKIP_CHARGING, v).apply()

    var freezeSkipBusy: Boolean
        get() = prefs.getBoolean(K_FREEZE_SKIP_BUSY, true)
        set(v) = prefs.edit().putBoolean(K_FREEZE_SKIP_BUSY, v).apply()

    var freezeSkipNotif: Boolean
        get() = prefs.getBoolean(K_FREEZE_SKIP_NOTIF, true)
        set(v) = prefs.edit().putBoolean(K_FREEZE_SKIP_NOTIF, v).apply()

    /** Notifikasi saat baterai boros selama layar mati (DrainReport). */
    var drainAlertEnabled: Boolean
        get() = prefs.getBoolean(K_DRAIN_ALERT, true)
        set(v) = prefs.edit().putBoolean(K_DRAIN_ALERT, v).apply()

    /** Sesi layar mati yang tercatat (DrainReport, terbaru dulu). Tidak ikut cadangan. */
    var drainSessions: String
        get() = prefs.getString(K_DRAIN_SESSIONS, "") ?: ""
        set(v) {
            prefs.edit().putString(K_DRAIN_SESSIONS, v).apply()
        }

    /** Batas daya cas cepat (perkiraan watt charger). */
    var powerLimitEnabled: Boolean
        get() = prefs.getBoolean(K_POWER_LIMIT, false)
        set(v) = prefs.edit().putBoolean(K_POWER_LIMIT, v).apply()

    var powerLimitWatts: Int
        get() = ChargeCurrent.clampWatts(prefs.getInt(K_POWER_LIMIT_W, ChargeCurrent.DEFAULT_W))
        set(v) = prefs.edit().putInt(K_POWER_LIMIT_W, ChargeCurrent.clampWatts(v)).apply()

    var thermalBase: String
        get() = ThermalProfile.fromKey(prefs.getString(K_THERMAL_BASE, null)).key
        set(v) = prefs.edit().putString(K_THERMAL_BASE, ThermalProfile.fromKey(v).key).apply()

    /** Kunci profil thermal saat game, atau ThermalProfile.KEY_FOLLOW. */
    var thermalGame: String
        get() {
            val v = prefs.getString(K_THERMAL_GAME, ThermalProfile.GAMING.key)
            return if (v == ThermalProfile.KEY_FOLLOW) v else ThermalProfile.fromKey(v).key
        }
        set(v) {
            val k = if (v == ThermalProfile.KEY_FOLLOW) v else ThermalProfile.fromKey(v).key
            prefs.edit().putString(K_THERMAL_GAME, k).apply()
        }

    var games: Set<String>
        get() = GameList.decode(prefs.getString(K_GAMES, ""))
        set(v) = prefs.edit().putString(K_GAMES, GameList.encode(v)).apply()

    var gameTouch: Boolean
        get() = prefs.getBoolean(K_GAME_TOUCH, true)
        set(v) = prefs.edit().putBoolean(K_GAME_TOUCH, v).apply()

    /** Sentuhan 480 Hz di semua aplikasi (pengganti "High touch polling rate" di Setelan). */
    var touchAlways: Boolean
        get() = prefs.getBoolean(K_TOUCH_ALWAYS, false)
        set(v) = prefs.edit().putBoolean(K_TOUCH_ALWAYS, v).apply()

    var gameOverlay: Boolean
        get() = prefs.getBoolean(K_GAME_OVERLAY, false)
        set(v) = prefs.edit().putBoolean(K_GAME_OVERLAY, v).apply()

    /** Tombol bahu (layanan gamekeyd). Bawaan menyala seperti ROM. */
    var gameKeysEnabled: Boolean
        get() = prefs.getBoolean(K_GAMEKEYS, true)
        set(v) = prefs.edit().putBoolean(K_GAMEKEYS, v).apply()

    var flatMode: Boolean
        get() = prefs.getBoolean(K_FLAT, false)
        set(v) = prefs.edit().putBoolean(K_FLAT, v).apply()

    /** Lokasi & Bluetooth dimatikan setelah layar mati lama (Alat > Hemat daya layar mati). */
    var idleRadios: Boolean
        get() = prefs.getBoolean(K_IDLE_RADIOS, false)
        set(v) = prefs.edit().putBoolean(K_IDLE_RADIOS, v).apply()

    var idleRadiosMinutes: Int
        get() = IdleRules.normalizeRadioDelay(prefs.getInt(K_IDLE_RADIOS_MIN, IdleRules.DEFAULT_RADIO_DELAY))
        set(v) = prefs.edit().putInt(K_IDLE_RADIOS_MIN, IdleRules.normalizeRadioDelay(v)).apply()

    /** Lokasi / Bluetooth sedang dimatikan oleh Ingres Parts (dinyalakan lagi saat layar menyala). */
    var idleLocationOff: Boolean
        get() = prefs.getBoolean(K_IDLE_LOC_OFF, false)
        set(v) {
            prefs.edit().putBoolean(K_IDLE_LOC_OFF, v).commit()
        }
    var idleBluetoothOff: Boolean
        get() = prefs.getBoolean(K_IDLE_BT_OFF, false)
        set(v) {
            prefs.edit().putBoolean(K_IDLE_BT_OFF, v).commit()
        }

    /** Notifikasi tetap JamesDSP sudah disembunyikan sekali (lihat JamesDspNotification). */
    var jamesDspNotifHidden: Boolean
        get() = prefs.getBoolean(K_JDSP_NOTIF_HIDDEN, false)
        set(v) = prefs.edit().putBoolean(K_JDSP_NOTIF_HIDDEN, v).apply()

    /** Rapikan RAM saat layar mati. */
    var ramTidy: Boolean
        get() = prefs.getBoolean(K_RAM_TIDY, false)
        set(v) = prefs.edit().putBoolean(K_RAM_TIDY, v).apply()

    /** Waktu dinding (ms) RAM terakhir dirapikan, 0 = belum pernah. */
    var ramTidyLast: Long
        get() = prefs.getLong(K_RAM_TIDY_LAST, 0L)
        set(v) = prefs.edit().putLong(K_RAM_TIDY_LAST, v).apply()

    /** Kalibrasi baterai (Calibration): tahap, mulai, dan sejak kapan 100% di tahap cas. */
    var calibration: Calibration.State
        get() =
            Calibration.State(
                prefs.getInt(K_CALIB_STAGE, Calibration.OFF),
                prefs.getLong(K_CALIB_STARTED, 0L),
                prefs.getLong(K_CALIB_FULL_SINCE, 0L),
            )
        set(v) {
            prefs.edit()
                .putInt(K_CALIB_STAGE, v.stage)
                .putLong(K_CALIB_STARTED, v.startedAt)
                .putLong(K_CALIB_FULL_SINCE, v.fullSince)
                .commit()
        }

    /** Wi-Fi + Data seluler (Alat > Jaringan). null = belum pernah disimpan (lihat NetCombo.isOn). */
    var netCombo: Boolean?
        get() = if (prefs.contains(K_NET_COMBO)) prefs.getBoolean(K_NET_COMBO, false) else null
        set(v) {
            val e = prefs.edit()
            if (v == null) e.remove(K_NET_COMBO) else e.putBoolean(K_NET_COMBO, v)
            e.apply()
        }

    /**
     * >0 selama arus cas (FCC) dibatasi (bypass atau cas dingin) dan belum dilepas: dipakai untuk
     * melepas batas arus setelah app atau HP mulai ulang. (Versi lama menyimpan angka arus di sini.)
     */
    var pendingFccRestore: Int
        get() = prefs.getInt(K_FCC_RESTORE, 0)
        set(v) {
            prefs.edit().putInt(K_FCC_RESTORE, v).commit()
        }

    /** Aksi tombol bahu atas/bawah di luar game (TriggerAction.*). */
    var triggerUpper: String
        get() = TriggerAction.normalize(prefs.getString(K_TRIGGER_UPPER, TriggerAction.NONE))
        set(v) = prefs.edit().putString(K_TRIGGER_UPPER, TriggerAction.normalize(v)).apply()

    var triggerLower: String
        get() = TriggerAction.normalize(prefs.getString(K_TRIGGER_LOWER, TriggerAction.NONE))
        set(v) = prefs.edit().putString(K_TRIGGER_LOWER, TriggerAction.normalize(v)).apply()

    /** Aksi saat kedua tombol bahu ditekan bersamaan (TriggerAction.*). */
    var triggerCombo: String
        get() = TriggerAction.normalize(prefs.getString(K_TRIGGER_COMBO, TriggerAction.NONE))
        set(v) = prefs.edit().putString(K_TRIGGER_COMBO, TriggerAction.normalize(v)).apply()

    /** Paket aplikasi untuk aksi "Buka aplikasi" per tombol: "upper", "lower", "combo". */
    fun triggerApp(slot: String): String = prefs.getString(K_TRIGGER_APP + slot, "") ?: ""

    fun setTriggerApp(slot: String, pkg: String) {
        prefs.edit().putString(K_TRIGGER_APP + slot, pkg).apply()
    }

    /**
     * Layanan aksesibilitas Ingres Parts selalu menyala (bawaan: ya). Bila pengguna mematikan atau
     * menyalakannya di Setelan > Aksesibilitas, pilihan itu yang dipakai (lihat applyAccessibility).
     */
    var a11yAlways: Boolean
        get() = prefs.getBoolean(K_A11Y_ALWAYS, true)
        set(v) = prefs.edit().putBoolean(K_A11Y_ALWAYS, v).apply()

    /** Status layanan aksesibilitas terakhir yang ditulis Ingres Parts (null = belum pernah). */
    var a11yLastSet: Boolean?
        get() = if (prefs.contains(K_A11Y_LAST)) prefs.getBoolean(K_A11Y_LAST, false) else null
        set(v) {
            if (v == null) prefs.edit().remove(K_A11Y_LAST).apply()
            else prefs.edit().putBoolean(K_A11Y_LAST, v).apply()
        }

    /** Animasi charger saat dicolok (charging.ChargingStyles), bawaan: tidak ada. */
    var chargeAnimStyle: String
        get() = ChargingStyles.normalize(prefs.getString(K_CHARGE_ANIM, ChargingStyles.NONE))
        set(v) = prefs.edit().putString(K_CHARGE_ANIM, ChargingStyles.normalize(v)).apply()

    /**
     * Sumber animasi charger (RomAnimations.SOURCE_*): bawaan ROM, Ingres Parts (animasi ROM
     * dimatikan supaya tidak bertumpuk), atau mati semua. Belum pernah dipilih: Ingres Parts bila
     * gaya sudah dipilih di versi sebelumnya, selain itu bawaan ROM.
     */
    var chargeAnimSource: String
        get() {
            if (RomAnimations.romHasChargeAnim) return RomAnimations.SOURCE_ROM
            val v = prefs.getString(K_CHARGE_ANIM_SOURCE, null)
            if (v != null) return RomAnimations.normalizeChargeSource(v)
            return if (chargeAnimStyle != ChargingStyles.NONE) RomAnimations.SOURCE_PARTS else RomAnimations.SOURCE_ROM
        }
        set(v) = prefs.edit().putString(K_CHARGE_ANIM_SOURCE, RomAnimations.normalizeChargeSource(v)).apply()

    /** Sumber animasi layar mati (RomAnimations.SOURCE_ROM/SOURCE_PARTS), bawaan: ROM. */
    var screenOffSource: String
        get() = RomAnimations.normalizeScreenOffSource(prefs.getString(K_SCREEN_OFF_SOURCE, null))
        set(v) = prefs.edit().putString(K_SCREEN_OFF_SOURCE, RomAnimations.normalizeScreenOffSource(v)).apply()

    /** Gaya layar mati pilihan (nilai screen_off_animation ROM), -1 = belum dipilih. */
    var screenOffStyle: Int
        get() = prefs.getInt(K_SCREEN_OFF_STYLE, -1)
        set(v) = prefs.edit().putInt(K_SCREEN_OFF_STYLE, v).apply()

    /** Animasi layar hidup: GlassFx.SCREEN_ON_OFF, SCREEN_ON_SAME, atau nomor gaya layar mati. */
    var screenOnStyle: Int
        get() = prefs.getInt(K_SCREEN_ON_STYLE, GlassFx.SCREEN_ON_OFF)
        set(v) = prefs.edit().putInt(K_SCREEN_ON_STYLE, v).apply()

    /** Efek kaca sistem (GlassEffects). */
    var glassDialogs: GlassFx.Dialogs
        get() = GlassFx.Dialogs.decode(prefs.getString(K_GLASS_DIALOGS, null))
        set(v) = prefs.edit().putString(K_GLASS_DIALOGS, v.encode()).apply()

    var glassApps: GlassFx.Apps
        get() = GlassFx.Apps.decode(prefs.getString(K_GLASS_APPS, null))
        set(v) = prefs.edit().putString(K_GLASS_APPS, v.encode()).apply()

    /** Nilai asli setelan ROM yang diubah RomAnimations (null = kunci belum ada di ROM). */
    fun hasRomSaved(key: String): Boolean = prefs.contains(K_ROM_SAVED + key)

    fun romSaved(key: String): String? =
        prefs.getString(K_ROM_SAVED + key, null)?.let { if (it.startsWith("v:")) it.substring(2) else null }

    fun saveRom(key: String, value: String?) =
        prefs.edit().putString(K_ROM_SAVED + key, if (value == null) "-" else "v:$value").apply()

    fun clearRomSaved(key: String) = prefs.edit().remove(K_ROM_SAVED + key).apply()

    /** Layar dinyalakan untuk animasi charger bila charger dicolok saat layar mati. */
    var chargeAnimWake: Boolean
        get() = prefs.getBoolean(K_CHARGE_ANIM_WAKE, true)
        set(v) = prefs.edit().putBoolean(K_CHARGE_ANIM_WAKE, v).apply()

    /** Tampilan Ingres Parts ikut warna sistem (Material You); false = hijau Ingres klasik. */
    var uiColorSystem: Boolean
        get() = prefs.getBoolean(K_UI_COLOR_SYSTEM, true)
        set(v) = prefs.edit().putBoolean(K_UI_COLOR_SYSTEM, v).apply()

    /** Gaya tampilan Ingres Parts (GlassStyle: Klasik, Kaca, Kaca + foto) dan slider kacanya. */
    var uiGlass: GlassStyle.Config
        get() = GlassStyle.Config.decode(prefs.getString(K_UI_GLASS, null))
        set(v) = prefs.edit().putString(K_UI_GLASS, v.encode()).apply()

    /** Posisi dan perbesaran foto latar (PhotoCrop); dicadangkan bersama fotonya (SettingsBackup). */
    var uiPhotoCrop: PhotoCrop
        get() = PhotoCrop.decode(prefs.getString(K_UI_PHOTO_CROP, null))
        set(v) = prefs.edit().putString(K_UI_PHOTO_CROP, v.encode()).apply()

    /** Warna aksen diambil dari foto latar (hanya di gaya Kaca + foto). */
    var uiAccentPhoto: Boolean
        get() = prefs.getBoolean(K_UI_ACCENT_PHOTO, false)
        set(v) = prefs.edit().putBoolean(K_UI_ACCENT_PHOTO, v).apply()

    /** Warna aksen hasil hitungan dari foto (ARGB), 0 = belum ada. */
    var uiPhotoAccent: Int
        get() = prefs.getInt(K_UI_PHOTO_ACCENT, 0)
        set(v) = prefs.edit().putInt(K_UI_PHOTO_ACCENT, v).apply()

    /** Panel Game Toolbox bergaya kaca (buram, tepi terang); false = panel gelap seperti dulu. */
    var toolboxGlass: Boolean
        get() = prefs.getBoolean(K_TOOLBOX_GLASS, true)
        set(v) = prefs.edit().putBoolean(K_TOOLBOX_GLASS, v).apply()

    /** Game Toolbox: tab di tepi layar saat game dibuka. */
    var toolboxEnabled: Boolean
        get() = prefs.getBoolean(K_TOOLBOX, false)
        set(v) = prefs.edit().putBoolean(K_TOOLBOX, v).apply()

    /** Tepi tab Game Toolbox: ToolboxPosition.START (kiri) / END (kanan). */
    var toolboxSide: String
        get() = ToolboxPosition.normalizeSide(prefs.getString(K_TOOLBOX_SIDE, ToolboxPosition.END))
        set(v) = prefs.edit().putString(K_TOOLBOX_SIDE, ToolboxPosition.normalizeSide(v)).apply()

    /** Tinggi tab Game Toolbox, permil dari ruang gerak (0 = atas, 1000 = bawah). */
    var toolboxPos: Int
        get() = ToolboxPosition.clampPermille(prefs.getInt(K_TOOLBOX_POS, ToolboxPosition.DEFAULT_PERMILLE))
        set(v) = prefs.edit().putInt(K_TOOLBOX_POS, ToolboxPosition.clampPermille(v)).apply()

    /** Posisi overlay FPS, permil dari ruang gerak; OverlayPosition.UNSET = pojok kiri atas. */
    var overlayX: Int
        get() = OverlayPosition.normalize(prefs.getInt(K_OVERLAY_X, OverlayPosition.UNSET))
        set(v) = prefs.edit().putInt(K_OVERLAY_X, OverlayPosition.normalize(v)).apply()

    var overlayY: Int
        get() = OverlayPosition.normalize(prefs.getInt(K_OVERLAY_Y, OverlayPosition.UNSET))
        set(v) = prefs.edit().putInt(K_OVERLAY_Y, OverlayPosition.normalize(v)).apply()

    var gameHideHeadsUp: Boolean
        get() = prefs.getBoolean(K_GAME_HEADSUP, false)
        set(v) = prefs.edit().putBoolean(K_GAME_HEADSUP, v).apply()

    var gameLockBrightness: Boolean
        get() = prefs.getBoolean(K_GAME_BRIGHTNESS, false)
        set(v) = prefs.edit().putBoolean(K_GAME_BRIGHTNESS, v).apply()

    /** Laporan sesi game: ringkasan FPS, suhu, dan baterai saat keluar game. */
    var gameReport: Boolean
        get() = prefs.getBoolean(K_GAME_REPORT, true)
        set(v) = prefs.edit().putBoolean(K_GAME_REPORT, v).apply()

    /** Laporan sesi game tersimpan (GameSession.prepend), terbaru dulu. Ditulis dari thread latar. */
    var gameReports: String
        get() = prefs.getString(K_GAME_REPORTS, "") ?: ""
        set(v) {
            prefs.edit().putString(K_GAME_REPORTS, v).apply()
        }

    /** Jenis jaringan dan ping di overlay FPS. */
    var overlayPing: Boolean
        get() = prefs.getBoolean(K_OVERLAY_PING, true)
        set(v) = prefs.edit().putBoolean(K_OVERLAY_PING, v).apply()

    /** Profil per game (GameProfiles); game tanpa profil ikut setelan Mode game. */
    var gameProfiles: Map<String, GameProfiles.Profile>
        get() = GameProfiles.decode(prefs.getString(K_GAME_PROFILES, ""))
        set(v) = prefs.edit().putString(K_GAME_PROFILES, GameProfiles.encode(v)).apply()

    fun gameProfile(pkg: String?): GameProfiles.Profile = GameProfiles.get(gameProfiles, pkg)

    fun setGameProfile(pkg: String, p: GameProfiles.Profile) {
        val m = gameProfiles.toMutableMap()
        if (p.isDefault()) m.remove(pkg) else m[pkg] = p
        gameProfiles = m
    }

    /** Crosshair kustom di tengah layar saat main game (setelan Mode game; profil game bisa mengubahnya). */
    var gameCrosshair: Boolean
        get() = prefs.getBoolean(K_GAME_CROSSHAIR, false)
        set(v) = prefs.edit().putBoolean(K_GAME_CROSSHAIR, v).apply()

    /** Gaya crosshair umum (game tanpa gaya khusus). */
    var crosshairStyle: Crosshair.Style
        get() = Crosshair.Style.decodeOrDefault(prefs.getString(K_CROSSHAIR_STYLE, null))
        set(v) = prefs.edit().putString(K_CROSSHAIR_STYLE, v.encode()).apply()

    /** Gaya crosshair khusus per game. */
    var crosshairStyles: Map<String, Crosshair.Style>
        get() = Crosshair.decodeMap(prefs.getString(K_CROSSHAIR_STYLES, ""))
        set(v) = prefs.edit().putString(K_CROSSHAIR_STYLES, Crosshair.encodeMap(v)).apply()

    /** Gaya crosshair untuk game [pkg]: gaya khususnya, atau gaya umum (juga untuk pkg null). */
    fun crosshairStyleOf(pkg: String?): Crosshair.Style = pkg?.let { crosshairStyles[it] } ?: crosshairStyle

    fun hasOwnCrosshair(pkg: String): Boolean = crosshairStyles.containsKey(pkg)

    /** Simpan gaya: [pkg] null = gaya umum, selain itu gaya khusus game itu. */
    fun setCrosshairStyle(pkg: String?, s: Crosshair.Style) {
        if (pkg == null) {
            crosshairStyle = s
        } else {
            crosshairStyles = crosshairStyles.toMutableMap().apply { put(pkg, s) }
        }
    }

    /** Game [pkg] kembali memakai gaya umum. */
    fun clearCrosshairStyle(pkg: String) {
        crosshairStyles = crosshairStyles.toMutableMap().apply { remove(pkg) }
    }

    /** Resolusi & batas FPS per game (GameTuning); game tanpa isian = bawaan game. */
    var gameTunings: Map<String, GameTuning.Tuning>
        get() = GameTuning.decode(prefs.getString(K_GAME_TUNING, ""))
        set(v) = prefs.edit().putString(K_GAME_TUNING, GameTuning.encode(v)).apply()

    fun gameTuning(pkg: String?): GameTuning.Tuning = GameTuning.get(gameTunings, pkg)

    fun setGameTuning(pkg: String, t: GameTuning.Tuning) {
        gameTunings = gameTunings.toMutableMap().apply { if (t.isDefault()) remove(pkg) else put(pkg, t) }
    }

    /** Pengingat istirahat saat main game: selang menit (BreakReminder.OPTIONS), 0 = mati. */
    var breakMinutes: Int
        get() = BreakReminder.normalize(prefs.getInt(K_BREAK_MINUTES, 0))
        set(v) = prefs.edit().putInt(K_BREAK_MINUTES, BreakReminder.normalize(v)).apply()

    /** Status hitungan pemakaian aplikasi hari ini (DailyUsage); ditulis dari thread latar. */
    var dailyUsage: String
        get() = prefs.getString(K_DAILY_USAGE, "") ?: ""
        set(v) {
            prefs.edit().putString(K_DAILY_USAGE, v).apply()
        }

    /** Mode warna layar saat game, atau ColorModes.FOLLOW. */
    var gameColorMode: Int
        get() = prefs.getInt(K_GAME_COLOR, ColorModes.FOLLOW)
        set(v) = prefs.edit().putInt(K_GAME_COLOR, v).apply()

    /** Catat riwayat baterai. */
    var historyEnabled: Boolean
        get() = prefs.getBoolean(K_HISTORY, true)
        set(v) = prefs.edit().putBoolean(K_HISTORY, v).apply()

    // Nilai asli yang sedang diganti selama game (dikembalikan saat keluar game atau app mulai lagi).
    var origHeadsUp: Int
        get() = prefs.getInt(K_ORIG_HEADSUP, -1)
        set(v) {
            prefs.edit().putInt(K_ORIG_HEADSUP, v).commit()
        }

    var brightnessLocked: Boolean
        get() = prefs.getBoolean(K_ORIG_BRIGHTNESS, false)
        set(v) {
            prefs.edit().putBoolean(K_ORIG_BRIGHTNESS, v).commit()
        }

    var origColorMode: Int
        get() = prefs.getInt(K_ORIG_COLOR, ColorModes.FOLLOW)
        set(v) {
            prefs.edit().putInt(K_ORIG_COLOR, v).commit()
        }

    /** Skala inset gestur kembali sebelum kunci gestur ("kiri;kanan"), GestureLock.NONE = tidak dikunci. */
    var origBackInset: String
        get() = prefs.getString(K_ORIG_BACK_INSET, GestureLock.NONE) ?: GestureLock.NONE
        set(v) {
            prefs.edit().putString(K_ORIG_BACK_INSET, v).commit()
        }

    /** Info Overlay (pengganti Cool Tool): teks suhu/arus terkunci di atas layar. */
    var infoOverlay: Boolean
        get() = prefs.getBoolean(K_INFO_OVERLAY, false)
        set(v) = prefs.edit().putBoolean(K_INFO_OVERLAY, v).apply()

    var infoOverlayStyle: InfoOverlayStyle.Style
        get() = InfoOverlayStyle.Style.decodeOrDefault(prefs.getString(K_INFO_OVERLAY_STYLE, null))
        set(v) = prefs.edit().putString(K_INFO_OVERLAY_STYLE, v.encode()).apply()

    /** Status bar 2 baris (hanya berpengaruh di ROM dengan tambalan SystemUI-nya). */
    var statusBarRows: StatusBarRows.Style
        get() = StatusBarRows.Style.decode(prefs.getString(K_STATUS_BAR_ROWS, null))
        set(v) = prefs.edit().putString(K_STATUS_BAR_ROWS, v.encode()).apply()

    /** Jumlah gelembung dan garis tepi pembukanya (hanya di ROM dengan tambalan gelembung). */
    var bubbleCount: Int
        get() = BubbleEdgeStyle.normalizeCount(prefs.getInt(K_BUBBLE_COUNT, BubbleEdgeStyle.COUNT_MIN))
        set(v) = prefs.edit().putInt(K_BUBBLE_COUNT, BubbleEdgeStyle.normalizeCount(v)).apply()

    var bubbleEdge: BubbleEdgeStyle.Style
        get() = BubbleEdgeStyle.Style.decode(prefs.getString(K_BUBBLE_EDGE, null))
        set(v) = prefs.edit().putString(K_BUBBLE_EDGE, v.encode()).apply()

    /** Efek cahaya di tepi layar: tombol bahu dan tab Game Toolbox. */
    var glow: GlowStyle
        get() = GlowStyle.decode(prefs.getString(K_GLOW, null))
        set(v) = prefs.edit().putString(K_GLOW, v.encode()).apply()

    /** Palet kustom (Monet): dipakai atau tidak, dan isinya. */
    var monetEnabled: Boolean
        get() = prefs.getBoolean(K_MONET, false)
        set(v) = prefs.edit().putBoolean(K_MONET, v).apply()

    var monetConfig: MonetPalette.Config
        get() = MonetPalette.Config.decode(prefs.getString(K_MONET_CONFIG, null))
        set(v) = prefs.edit().putString(K_MONET_CONFIG, v.encode()).apply()

    /** Palet yang terakhir dipasang ke sistem (internal, tidak dicadangkan); kosong = tidak ada. */
    var monetApplied: String
        get() = prefs.getString(K_MONET_APPLIED, null) ?: ""
        set(v) = prefs.edit().putString(K_MONET_APPLIED, v).apply()

    /** Warna utama wallpaper terakhir (internal, untuk palet kustom saat boot). */
    var monetSeed: Int
        get() = prefs.getInt(K_MONET_SEED, 0xFF2E7D32.toInt())
        set(v) {
            if (v != monetSeed) prefs.edit().putInt(K_MONET_SEED, v).apply()
        }

    /** Setelan pengguna untuk file cadangan (tanpa status internal). */
    fun exportable(): Map<String, Any> {
        val out = LinkedHashMap<String, Any>()
        for ((k, v) in prefs.all) {
            if (k in BACKUP_TYPES && v != null) out[k] = v
        }
        return out
    }

    /** Pulihkan dari file cadangan; nilai dirapikan lagi saat dibaca lewat properti di atas. */
    fun import(values: Map<String, Any>) {
        val e = prefs.edit()
        for ((k, v) in values) {
            when (v) {
                is Boolean -> e.putBoolean(k, v)
                is Int -> e.putInt(k, v)
                is String -> e.putString(k, v)
            }
        }
        e.commit()
    }

    /**
     * Tanda current_now saat baterai terpakai (-1 atau 1), 0 = belum diketahui. Dipelajari saat
     * charger tercabut, karena kernel tidak selalu memakai konvensi Android.
     */
    var dischargeSign: Int
        get() = prefs.getInt(K_DISCHARGE_SIGN, 0).coerceIn(-1, 1)
        set(v) = prefs.edit().putInt(K_DISCHARGE_SIGN, v.coerceIn(-1, 1)).apply()

    companion object {
        /**
         * Kunci yang ikut dicadangkan dan tipenya. Setelan baru yang bisa diubah pengguna wajib
         * ditambahkan di sini; yang di luar "parts" (DPI, CPU/GPU, LED, foto) ada di SettingsBackup.
         */
        val BACKUP_TYPES: Map<String, Char> =
            mapOf(
                "charge_mode" to 's',
                "charge_limit" to 'i',
                "bypass_enabled" to 'b',
                "bypass_game_only" to 'b',
                "cool_charge" to 'b',
                "cool_charge_temp" to 'i',
                "hot_bypass" to 'b',
                "hot_bypass_temp" to 'i',
                "temp_warn" to 'b',
                "temp_warn_temp" to 'i',
                "charge_notif" to 'b',
                "cache_schedule" to 's',
                "idle_radios" to 'b',
                "idle_radios_min" to 'i',
                "ram_tidy" to 'b',
                "freeze_list" to 's',
                "freeze_auto" to 'b',
                "freeze_delay" to 'i',
                "freeze_skip_charging" to 'b',
                "freeze_skip_busy" to 'b',
                "freeze_skip_notif" to 'b',
                "drain_alert" to 'b',
                "power_limit" to 'b',
                "power_limit_watts" to 'i',
                "thermal_base" to 's',
                "thermal_game" to 's',
                "games" to 's',
                "game_touch" to 'b',
                "game_overlay" to 'b',
                "touch_always" to 'b',
                "flat_mode" to 'b',
                "gamekeys_enabled" to 'b',
                "trigger_upper" to 's',
                "trigger_lower" to 's',
                "trigger_combo" to 's',
                "trigger_app_upper" to 's',
                "trigger_app_lower" to 's',
                "trigger_app_combo" to 's',
                "charge_anim_source" to 's',
                "charge_anim_style" to 's',
                "charge_anim_wake" to 'b',
                "screen_off_source" to 's',
                "screen_off_style" to 'i',
                "screen_on_style" to 'i',
                "glass_dialogs" to 's',
                "glass_apps" to 's',
                "net_combo" to 'b',
                "a11y_always" to 'b',
                "ui_color_system" to 'b',
                "ui_photo_crop" to 's',
                "ui_glass" to 's',
                "ui_accent_photo" to 'b',
                "toolbox_glass" to 'b',
                "toolbox" to 'b',
                "toolbox_side" to 's',
                "toolbox_pos" to 'i',
                "overlay_x" to 'i',
                "overlay_y" to 'i',
                "game_headsup" to 'b',
                "game_brightness" to 'b',
                "game_color_mode" to 'i',
                "game_report" to 'b',
                "overlay_ping" to 'b',
                "game_profiles" to 's',
                "game_crosshair" to 'b',
                "crosshair_style" to 's',
                "crosshair_styles" to 's',
                "info_overlay" to 'b',
                "info_overlay_style" to 's',
                "status_bar_rows" to 's',
                "bubble_count" to 'i',
                "bubble_edge" to 's',
                "glow" to 's',
                "monet" to 'b',
                "monet_config" to 's',
                "game_tuning" to 's',
                "break_minutes" to 'i',
                "history" to 'b',
            )


        const val K_CHARGE_MODE = "charge_mode"
        const val K_CHARGE_LIMIT = "charge_limit"
        const val K_BYPASS = "bypass_enabled"
        const val K_BYPASS_GAME_ONLY = "bypass_game_only"
        const val K_COOL = "cool_charge"
        const val K_COOL_TEMP = "cool_charge_temp"
        const val K_HOT_BYPASS = "hot_bypass"
        const val K_HOT_BYPASS_TEMP = "hot_bypass_temp"
        const val K_TEMP_WARN = "temp_warn"
        const val K_TEMP_WARN_TEMP = "temp_warn_temp"
        const val K_CHARGE_NOTIF = "charge_notif"
        const val K_CACHE_SCHEDULE = "cache_schedule"
        const val K_CACHE_AUTO_LAST = "cache_auto_last"
        const val K_CACHE_AUTO_APPS = "cache_auto_apps"
        const val K_CACHE_AUTO_BYTES = "cache_auto_bytes"
        const val K_FREEZE_LIST = "freeze_list"
        const val K_FREEZE_AUTO = "freeze_auto"
        const val K_FREEZE_DELAY = "freeze_delay"
        const val K_FREEZE_SKIP_CHARGING = "freeze_skip_charging"
        const val K_FREEZE_SKIP_BUSY = "freeze_skip_busy"
        const val K_FREEZE_SKIP_NOTIF = "freeze_skip_notif"
        const val K_DRAIN_ALERT = "drain_alert"
        const val K_DRAIN_SESSIONS = "drain_sessions"
        const val K_POWER_LIMIT = "power_limit"
        const val K_POWER_LIMIT_W = "power_limit_watts"
        const val K_THERMAL_BASE = "thermal_base"
        const val K_THERMAL_GAME = "thermal_game"
        const val K_GAMES = "games"
        const val K_GAME_TOUCH = "game_touch"
        const val K_GAME_OVERLAY = "game_overlay"
        const val K_TOUCH_ALWAYS = "touch_always"
        const val K_FLAT = "flat_mode"
        const val K_NET_COMBO = "net_combo"
        const val K_IDLE_RADIOS = "idle_radios"
        const val K_IDLE_RADIOS_MIN = "idle_radios_min"
        const val K_IDLE_LOC_OFF = "idle_loc_off"
        const val K_IDLE_BT_OFF = "idle_bt_off"
        const val K_RAM_TIDY = "ram_tidy"
        // v2: versi pertama menandai selesai walau kanal dikunci sistem; diulang sekali lagi.
        const val K_JDSP_NOTIF_HIDDEN = "jdsp_notif_hidden_v2"
        const val K_RAM_TIDY_LAST = "ram_tidy_last"
        const val K_CALIB_STAGE = "calib_stage"
        const val K_CALIB_STARTED = "calib_started"
        const val K_CALIB_FULL_SINCE = "calib_full_since"
        const val K_GAMEKEYS = "gamekeys_enabled"
        const val K_FCC_RESTORE = "fcc_restore"
        const val K_DISCHARGE_SIGN = "discharge_sign"
        const val K_TRIGGER_UPPER = "trigger_upper"
        const val K_TRIGGER_LOWER = "trigger_lower"
        const val K_TRIGGER_COMBO = "trigger_combo"
        const val K_TRIGGER_APP = "trigger_app_"
        const val K_TOOLBOX = "toolbox"
        const val K_A11Y_ALWAYS = "a11y_always"
        const val K_CHARGE_ANIM = "charge_anim_style"
        const val K_UI_COLOR_SYSTEM = "ui_color_system"
        const val K_UI_GLASS = "ui_glass"
        const val K_UI_PHOTO_CROP = "ui_photo_crop"
        const val K_UI_ACCENT_PHOTO = "ui_accent_photo"
        const val K_UI_PHOTO_ACCENT = "ui_photo_accent"
        const val K_TOOLBOX_GLASS = "toolbox_glass"
        const val K_CHARGE_ANIM_WAKE = "charge_anim_wake"
        const val K_CHARGE_ANIM_SOURCE = "charge_anim_source"
        const val K_SCREEN_OFF_SOURCE = "screen_off_source"
        const val K_SCREEN_OFF_STYLE = "screen_off_style"
        const val K_SCREEN_ON_STYLE = "screen_on_style"
        const val K_GLASS_DIALOGS = "glass_dialogs"
        const val K_GLASS_APPS = "glass_apps"
        const val K_ROM_SAVED = "rom_saved."
        const val K_A11Y_LAST = "a11y_last_set"
        const val K_TOOLBOX_SIDE = "toolbox_side"
        const val K_TOOLBOX_POS = "toolbox_pos"
        const val K_OVERLAY_X = "overlay_x"
        const val K_OVERLAY_Y = "overlay_y"
        const val K_GAME_HEADSUP = "game_headsup"
        const val K_GAME_BRIGHTNESS = "game_brightness"
        const val K_GAME_COLOR = "game_color_mode"
        const val K_GAME_REPORT = "game_report"
        const val K_GAME_REPORTS = "game_reports"
        const val K_OVERLAY_PING = "overlay_ping"
        const val K_GAME_PROFILES = "game_profiles"
        const val K_GAME_CROSSHAIR = "game_crosshair"
        const val K_CROSSHAIR_STYLE = "crosshair_style"
        const val K_CROSSHAIR_STYLES = "crosshair_styles"
        const val K_INFO_OVERLAY = "info_overlay"
        const val K_INFO_OVERLAY_STYLE = "info_overlay_style"
        const val K_STATUS_BAR_ROWS = "status_bar_rows"
        const val K_BUBBLE_COUNT = "bubble_count"
        const val K_BUBBLE_EDGE = "bubble_edge"
        const val K_GLOW = "glow"
        const val K_MONET = "monet"
        const val K_MONET_CONFIG = "monet_config"
        const val K_MONET_APPLIED = "monet_applied"
        const val K_MONET_SEED = "monet_seed"
        const val K_GAME_TUNING = "game_tuning"
        const val K_BREAK_MINUTES = "break_minutes"
        const val K_DAILY_USAGE = "daily_usage"
        const val K_HISTORY = "history"
        const val K_ORIG_HEADSUP = "orig_headsup"
        const val K_ORIG_BRIGHTNESS = "orig_brightness_locked"
        const val K_ORIG_COLOR = "orig_color_mode"
        const val K_ORIG_BACK_INSET = "orig_back_inset"
    }
}

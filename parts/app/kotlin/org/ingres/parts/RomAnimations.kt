/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.os.SystemProperties
import android.provider.Settings
import android.util.Log

/**
 * Animasi bawaan ROM yang bisa bertabrakan dengan Ingres Parts.
 *
 * Charger: bila animasi charger Ingres Parts dipakai (atau semua dimatikan), animasi cas ROM
 * dimatikan lewat setelannya sendiri supaya tidak tampil bertumpuk:
 *  - Lunaris: Settings.System charging_animation (0 = mati, juga untuk "91% ⚡" dari Notifier);
 *    semua ROM A17 memakai kunci yang sama lewat tambalan SystemUI (chargeanim/patch.py, di EvoX
 *    build-evox.sh);
 *  - Lunaris/EvoX/Infinity X/Mist/RROS: charging_animation_enabled (animasi di layar kunci/AOD);
 *  - RROS: rr_charging_animation ("none" = mati).
 * Kunci yang tidak dikenal ROM hanya tersimpan tanpa efek.
 *
 * Layar mati: animasinya digambar mesin ROM sendiri (system_server), jadi hanya ada satu
 * animasi. Ingres Parts cukup memilih gayanya di Settings.System screen_off_animation.
 *
 * Nilai asli setiap kunci disimpan sebelum diubah dan dikembalikan saat sumbernya kembali ke
 * "Bawaan ROM". Semua fungsi aman dipanggil berulang.
 */
object RomAnimations {
    private const val TAG = "IngresParts"

    const val SOURCE_ROM = "rom"
    const val SOURCE_PARTS = "parts"
    const val SOURCE_OFF = "off"

    private const val KEY_CHARGE = "charging_animation"
    private const val KEY_CHARGE_VIEW = "charging_animation_enabled"
    private const val KEY_RR_CHARGE = "rr_charging_animation"
    const val KEY_SCREEN_OFF = "screen_off_animation"
    private const val KEY_RR_SHUFFLE = "rr_screen_off_shuffle"

    /** Nilai "mati" setiap kunci animasi cas ROM. */
    private val CHARGE_OFF = linkedMapOf(KEY_CHARGE to "0", KEY_CHARGE_VIEW to "0", KEY_RR_CHARGE to "none")

    /** Cadangan nilai bawaan ROM bila kunci yang belum pernah diisi tidak bisa dikosongkan lagi. */
    private val DEFAULTS =
        mapOf(KEY_CHARGE to "1", KEY_CHARGE_VIEW to "0", KEY_RR_CHARGE to "", KEY_SCREEN_OFF to "0", KEY_RR_SHUFFLE to "0")

    /**
     * ROM punya animasi charger sendiri yang tidak bisa dimatikan dari sini (AxionOS, AlphaDroid
     * A16: diset device tree lewat sys.ingres.parts.rom_charge_anim=1). Animasi charger Ingres
     * Parts disembunyikan dan sumbernya selalu "Bawaan ROM", supaya tidak tumpang tindih.
     * Tidak termasuk: Lunaris (animasi bawaannya mati sejak awal dan hanya tampil di layar
     * kunci) dan semua ROM A17 (animasi bawaannya bisa dimatikan, lihat chargeanim/patch.py).
     */
    val romHasChargeAnim: Boolean by lazy {
        SystemProperties.get(PROP_ROM_CHARGE_ANIM, "0") == "1"
    }
    const val PROP_ROM_CHARGE_ANIM = "sys.ingres.parts.rom_charge_anim"

    fun normalizeChargeSource(v: String?): String =
        when (v) {
            SOURCE_PARTS, SOURCE_OFF -> v
            else -> SOURCE_ROM
        }

    fun normalizeScreenOffSource(v: String?): String = if (v == SOURCE_PARTS) v else SOURCE_ROM

    /** Terapkan sumber animasi charger: ROM = kembalikan setelan ROM, lainnya = matikan animasi ROM. */
    fun applyCharge(ctx: Context, prefs: PartsPrefs) {
        if (prefs.chargeAnimSource == SOURCE_ROM) {
            CHARGE_OFF.keys.forEach { restoreRom(ctx, prefs, it) }
        } else {
            CHARGE_OFF.forEach { (key, off) -> setRom(ctx, prefs, key, off) }
        }
    }

    // ---- Animasi layar mati ----

    /** Gaya layar mati: [id] = nilai screen_off_animation di ROM. */
    class ScreenOffStyle(val id: Int, val title: Int, val desc: Int)

    enum class Engine { NONE, CLASSIC, RROS }

    /**
     * Mesin animasi layar mati ROM. RROS: ScreenOffShaders (framework). ROM dengan kunci
     * SCREEN_OFF_ANIMATION: gaya 0..15 (Lunaris, EvoX, crDroid, DerpFest) atau hanya beberapa yang
     * pertama ([classicCount]). ROM lain: tidak ada.
     */
    val engine: Engine by lazy {
        when {
            classExists("com.android.internal.rr.ScreenOffShaders") -> Engine.RROS
            systemField("SCREEN_OFF_ANIMATION") != null -> Engine.CLASSIC
            else -> Engine.NONE
        }
    }

    /**
     * Jumlah gaya yang dikenal mesin ROM (DisplayPowerController.SCREEN_OFF_*, tidak terbaca dari
     * aplikasi), diset device tree bila kurang dari 16: AlphaDroid & Mist 3, Infinity X 6,
     * PenguinOS 7. Gaya di atasnya dianggap "pudar" oleh ROM, jadi tidak ditawarkan.
     */
    private val classicCount: Int by lazy {
        SystemProperties.getInt(PROP_SCREEN_OFF_STYLES, CLASSIC_STYLES.size).coerceIn(1, CLASSIC_STYLES.size)
    }
    private const val PROP_SCREEN_OFF_STYLES = "sys.ingres.parts.screen_off_styles"

    fun screenOffStyles(): List<ScreenOffStyle> =
        when (engine) {
            Engine.CLASSIC -> CLASSIC_STYLES.take(classicCount)
            Engine.RROS -> RROS_STYLES
            Engine.NONE -> emptyList()
        }

    fun findScreenOff(id: Int): ScreenOffStyle? = screenOffStyles().firstOrNull { it.id == id }

    /** Nilai screen_off_animation yang sedang dipakai ROM (0 = pudar bawaan Android). */
    fun currentScreenOff(ctx: Context): Int =
        Settings.System.getString(ctx.contentResolver, KEY_SCREEN_OFF)?.trim()?.toIntOrNull() ?: 0

    /** Terapkan sumber animasi layar mati (Ingres Parts = tulis gaya pilihan ke setelan ROM). */
    fun applyScreenOff(ctx: Context, prefs: PartsPrefs) {
        val style = findScreenOff(prefs.screenOffStyle)
        if (prefs.screenOffSource == SOURCE_PARTS && style != null) {
            setRom(ctx, prefs, KEY_SCREEN_OFF, style.id.toString())
            // RROS: acak gaya dimatikan supaya gaya pilihan yang selalu dipakai.
            if (engine == Engine.RROS) setRom(ctx, prefs, KEY_RR_SHUFFLE, "0")
        } else {
            restoreRom(ctx, prefs, KEY_SCREEN_OFF)
            restoreRom(ctx, prefs, KEY_RR_SHUFFLE)
        }
    }

    // ---- Simpan/kembalikan setelan ROM ----

    private fun setRom(ctx: Context, prefs: PartsPrefs, key: String, value: String) {
        val cr = ctx.contentResolver
        val cur =
            try {
                Settings.System.getString(cr, key)
            } catch (e: Exception) {
                Log.w(TAG, "Gagal membaca $key", e)
                return
            }
        // Nilai asli disimpan sekali, sebelum Ingres Parts mengubahnya pertama kali.
        if (!prefs.hasRomSaved(key)) prefs.saveRom(key, cur)
        if (cur != value) put(ctx, key, value)
    }

    private fun restoreRom(ctx: Context, prefs: PartsPrefs, key: String) {
        if (!prefs.hasRomSaved(key)) return
        val orig = prefs.romSaved(key)
        val done =
            if (orig != null) {
                put(ctx, key, orig)
            } else {
                // Belum pernah diisi: dikosongkan lagi, jadi ROM memakai bawaannya sendiri.
                put(ctx, key, null) || DEFAULTS[key]?.let { put(ctx, key, it) } ?: true
            }
        if (done) prefs.clearRomSaved(key)
    }

    private fun put(ctx: Context, key: String, value: String?): Boolean =
        try {
            Settings.System.putString(ctx.contentResolver, key, value)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengisi $key=$value", e)
            false
        }

    private fun classExists(name: String): Boolean =
        try {
            Class.forName(name, false, null)
            true
        } catch (e: Throwable) {
            false
        }

    private fun systemField(name: String): String? =
        try {
            Settings.System::class.java.getField(name).get(null) as? String
        } catch (e: Throwable) {
            null
        }

    // Urutan = nomor gaya di ROM (DisplayPowerController.SCREEN_OFF_*), lihat classicCount.
    private val CLASSIC_STYLES =
        listOf(
            ScreenOffStyle(0, R.string.so_fade, R.string.so_fade_desc),
            ScreenOffStyle(1, R.string.so_crt, R.string.so_crt_desc),
            ScreenOffStyle(2, R.string.so_scale, R.string.so_scale_desc),
            ScreenOffStyle(3, R.string.so_iris, R.string.so_iris_desc),
            ScreenOffStyle(4, R.string.so_desaturate, R.string.so_desaturate_desc),
            ScreenOffStyle(5, R.string.so_shutter, R.string.so_shutter_desc),
            ScreenOffStyle(6, R.string.so_blackhole, R.string.so_blackhole_desc),
            ScreenOffStyle(7, R.string.so_burn, R.string.so_burn_desc),
            ScreenOffStyle(8, R.string.so_particle, R.string.so_particle_desc),
            ScreenOffStyle(9, R.string.so_shatter, R.string.so_shatter_desc),
            ScreenOffStyle(10, R.string.so_neon, R.string.so_neon_desc),
            ScreenOffStyle(11, R.string.so_halftone, R.string.so_halftone_desc),
            ScreenOffStyle(12, R.string.so_flash, R.string.so_flash_desc),
            ScreenOffStyle(13, R.string.so_thermal, R.string.so_thermal_desc),
            ScreenOffStyle(14, R.string.so_peel, R.string.so_peel_desc),
            ScreenOffStyle(15, R.string.so_ripple, R.string.so_ripple_desc),
        )

    // RROS: gaya RR (ScreenOffShaders 100..110) lalu gaya upstream (0..6).
    private val RROS_STYLES =
        listOf(
            ScreenOffStyle(100, R.string.so_ember, R.string.so_ember_desc),
            ScreenOffStyle(101, R.string.so_pulse, R.string.so_pulse_desc),
            ScreenOffStyle(102, R.string.so_glitch, R.string.so_glitch_desc),
            ScreenOffStyle(103, R.string.so_melt, R.string.so_melt_desc),
            ScreenOffStyle(104, R.string.so_warp, R.string.so_warp_desc),
            ScreenOffStyle(105, R.string.so_tiles, R.string.so_tiles_desc),
            ScreenOffStyle(106, R.string.so_equalizer, R.string.so_equalizer_desc),
            ScreenOffStyle(107, R.string.so_scan, R.string.so_scan_desc),
            ScreenOffStyle(108, R.string.so_blink, R.string.so_blink_desc),
            ScreenOffStyle(109, R.string.so_dust, R.string.so_dust_desc),
            ScreenOffStyle(110, R.string.so_afterglow, R.string.so_afterglow_desc),
        ) + CLASSIC_STYLES.take(7)
}

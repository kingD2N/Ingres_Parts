/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.charging

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.view.View
import org.ingres.parts.R
import kotlin.math.roundToInt

/**
 * Gaya animasi charger (dari ResurrectedRemix OS: gaya RR, gaya ala OEM, dan gaya BlissRoms).
 * Gaya yang di RROS bergantung pada SystemUI (riak Pixel, SuperVOOC, overlay Moto/Nothing) tidak
 * ikut, karena Ingres Parts menggambarnya sendiri di jendela overlay.
 */
object ChargingStyles {
    const val NONE = "none"

    const val HYPEROS = "hyperos"
    const val NEON = "rr_neon"
    const val DEFIB = "rr_defib"
    const val PULSE = "rr_pulse"
    const val LIGHTNING = "rr_lightning"
    const val ONEUI = "oneui"
    const val ORIGINOS = "originos"
    const val SUPERCHARGE = "supercharge"
    const val BLISS_FLASH = "bliss_flash"
    const val BLISS_GLOW = "bliss_glow"
    const val BLISS_BATTERY = "bliss_battery"

    class Style(val key: String, val title: Int, val source: Int)

    /** Urutan tampil di Ingres Parts. */
    val ALL: List<Style> =
        listOf(
            Style(HYPEROS, R.string.charge_anim_hyperos, R.string.charge_anim_src_xiaomi),
            Style(NEON, R.string.charge_anim_neon, R.string.charge_anim_src_rr),
            Style(DEFIB, R.string.charge_anim_defib, R.string.charge_anim_src_rr),
            Style(PULSE, R.string.charge_anim_pulse, R.string.charge_anim_src_rr),
            Style(LIGHTNING, R.string.charge_anim_lightning, R.string.charge_anim_src_rr),
            Style(ONEUI, R.string.charge_anim_oneui, R.string.charge_anim_src_samsung),
            Style(ORIGINOS, R.string.charge_anim_originos, R.string.charge_anim_src_vivo),
            Style(SUPERCHARGE, R.string.charge_anim_supercharge, R.string.charge_anim_src_huawei),
            Style(BLISS_FLASH, R.string.charge_anim_bliss_flash, R.string.charge_anim_src_bliss),
            Style(BLISS_GLOW, R.string.charge_anim_bliss_glow, R.string.charge_anim_src_bliss),
            Style(BLISS_BATTERY, R.string.charge_anim_bliss_battery, R.string.charge_anim_src_bliss),
        )

    /** Kunci yang dikenal, selain itu [NONE]. */
    fun normalize(key: String?): String = ALL.firstOrNull { it.key == key }?.key ?: NONE

    fun find(key: String): Style? = ALL.firstOrNull { it.key == key }

    /** View animasi untuk [key]; null untuk [NONE]. */
    fun create(context: Context, key: String): View? =
        when (key) {
            HYPEROS -> HyperBubblesView(context)
            NEON -> NeonRevivalView(context)
            DEFIB -> DefibrillatorView(context)
            PULSE -> PulseRingView(context)
            LIGHTNING -> LightningView(context)
            ONEUI -> OneUiCapsuleView(context)
            ORIGINOS -> OriginOrbView(context)
            SUPERCHARGE -> SuperChargeView(context)
            BLISS_FLASH, BLISS_GLOW, BLISS_BATTERY -> BlissChargingAnimationView(context)
            else -> null
        }

    fun blissStyle(key: String): Int =
        when (key) {
            BLISS_GLOW -> BlissChargingAnimationView.STYLE_GLOW_PULSE
            BLISS_BATTERY -> BlissChargingAnimationView.STYLE_BATTERY_FILL
            else -> BlissChargingAnimationView.STYLE_FLASH
        }

    /**
     * Daya maksimum charger (watt) dari siaran baterai: arus x tegangan maksimum yang disepakati
     * charger (µA x µV). 0 bila belum diketahui (mis. tepat saat dicolok).
     */
    fun watts(sticky: Intent?): Int {
        if (sticky == null) return 0
        val ua = sticky.getIntExtra(BatteryManager.EXTRA_MAX_CHARGING_CURRENT, -1)
        var uv = sticky.getIntExtra(BatteryManager.EXTRA_MAX_CHARGING_VOLTAGE, -1)
        if (ua <= 0) return 0
        if (uv <= 0) uv = DEFAULT_CHARGING_VOLTAGE_UV
        return ((ua / 1000f) * (uv / 1000f) / 1_000_000f).roundToInt()
    }

    /** Kecepatan untuk tempo animasi RR (normal / cepat / super). */
    fun speed(watts: Int): Int =
        when {
            watts >= SUPER_WATTS -> RrChargingView.SPEED_SUPER
            watts >= FAST_WATTS -> RrChargingView.SPEED_FAST
            else -> RrChargingView.SPEED_NORMAL
        }

    fun label(context: Context, speed: Int, watts: Int): String {
        val state =
            context.getString(
                when (speed) {
                    RrChargingView.SPEED_SUPER -> R.string.charge_anim_state_super
                    RrChargingView.SPEED_FAST -> R.string.charge_anim_state_fast
                    else -> R.string.charge_anim_state_normal
                },
            )
        return if (watts >= MIN_WATTS) context.getString(R.string.charge_anim_state_watts, state, watts) else state
    }

    // Sama dengan BatteryStatus settingslib: tegangan 5 V bila charger tidak melaporkannya.
    private const val DEFAULT_CHARGING_VOLTAGE_UV = 5_000_000
    private const val MIN_WATTS = 5
    // POCO F4 GT: charger bawaan 120 W (dibatasi ~100 W), PD/QC biasa 18-33 W.
    private const val FAST_WATTS = 15
    private const val SUPER_WATTS = 45
}

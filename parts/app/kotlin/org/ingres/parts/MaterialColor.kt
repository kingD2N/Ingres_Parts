/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.provider.Settings
import android.util.Log
import org.json.JSONObject
import java.util.Locale

/**
 * Warna Material You seluruh sistem, lewat setelan yang sama dengan "Wallpaper & gaya"
 * (Settings.Secure theme_customization_overlay_packages, dibaca ThemeOverlayController SystemUI):
 * warna pilihan = sumber "preset" dengan warna benih, atau kembali ikut warna wallpaper.
 * Kunci lain di setelan itu (font, bentuk ikon, paket ikon) tidak disentuh.
 */
object MaterialColor {
    private const val TAG = "IngresParts"

    private const val SYSTEM_PALETTE = "android.theme.customization.system_palette"
    private const val ACCENT_COLOR = "android.theme.customization.accent_color"
    private const val DYNAMIC_COLOR = "android.theme.customization.dynamic_color"
    private const val THEME_STYLE = "android.theme.customization.theme_style"
    private const val COLOR_SOURCE = "android.theme.customization.color_source"
    private const val COLOR_INDEX = "android.theme.customization.color_index"
    private const val COLOR_BOTH = "android.theme.customization.color_both"
    private const val TIMESTAMP = "_applied_timestamp"
    private const val SOURCE_PRESET = "preset"
    private const val SOURCE_HOME = "home_wallpaper"

    /** Gaya palet yang diterima SystemUI (ThemeStyle), urutan tampil di Ingres Parts. */
    const val STYLE_TONAL_SPOT = "TONAL_SPOT"
    val STYLES = listOf(STYLE_TONAL_SPOT, "VIBRANT", "EXPRESSIVE", "SPRITZ", "RAINBOW", "FRUIT_SALAD", "MONOCHROMATIC")

    /** Warna benih siap pakai (ARGB). */
    val PRESETS =
        intArrayOf(
            0xFF2E7D32.toInt(), // hijau Ingres
            0xFF8BC34A.toInt(),
            0xFF009688.toInt(),
            0xFF00BCD4.toInt(),
            0xFF03A9F4.toInt(),
            0xFF1B6EF3.toInt(),
            0xFF3F51B5.toInt(),
            0xFF6750A4.toInt(),
            0xFF9C27B0.toInt(),
            0xFFE91E63.toInt(),
            0xFFF44336.toInt(),
            0xFFFF5722.toInt(),
            0xFFFF9800.toInt(),
            0xFFFFC107.toInt(),
            0xFF795548.toInt(),
            0xFF607D8B.toInt(),
        )

    /** Keadaan sekarang. [color] null = ikut wallpaper. */
    class State(val color: Int?, val style: String)

    fun read(ctx: Context): State {
        val o = json(ctx)
        val style = o.optString(THEME_STYLE).takeIf { it in STYLES } ?: STYLE_TONAL_SPOT
        val color =
            if (o.optString(COLOR_SOURCE) == SOURCE_PRESET) parse(o.optString(SYSTEM_PALETTE)) else null
        return State(color, style)
    }

    /** Warna pilihan untuk seluruh sistem (layar utama dan layar kunci). */
    fun applyColor(ctx: Context, color: Int, style: String): Boolean {
        val o = json(ctx)
        val hex = String.format(Locale.ROOT, "%06X", color and 0xFFFFFF)
        o.put(SYSTEM_PALETTE, hex)
        o.put(ACCENT_COLOR, hex)
        o.remove(DYNAMIC_COLOR)
        o.remove(COLOR_INDEX)
        o.put(COLOR_SOURCE, SOURCE_PRESET)
        o.put(COLOR_BOTH, "1")
        o.put(THEME_STYLE, normalizeStyle(style))
        return write(ctx, o)
    }

    /** Kembali memakai warna dari wallpaper layar utama. */
    fun applyWallpaper(ctx: Context, style: String): Boolean {
        val o = json(ctx)
        o.remove(SYSTEM_PALETTE)
        o.remove(ACCENT_COLOR)
        o.remove(DYNAMIC_COLOR)
        o.remove(COLOR_INDEX)
        o.put(COLOR_SOURCE, SOURCE_HOME)
        o.put(THEME_STYLE, normalizeStyle(style))
        return write(ctx, o)
    }

    /** Untuk cadangan: "RRGGBB:GAYA", atau ":GAYA" bila ikut wallpaper. */
    fun export(ctx: Context): String {
        val s = read(ctx)
        val hex = if (s.color == null) "" else String.format(Locale.ROOT, "%06X", s.color and 0xFFFFFF)
        return "$hex:${s.style}"
    }

    /** Kebalikan [export]; tidak menulis apa pun bila warnanya sudah sama. */
    fun import(ctx: Context, raw: String) {
        val style = normalizeStyle(raw.substringAfter(':', ""))
        val hex = raw.substringBefore(':')
        val color = if (hex.isEmpty()) null else parse(hex) ?: return
        val now = read(ctx)
        if (now.color == color && now.style == style) return
        if (color == null) applyWallpaper(ctx, style) else applyColor(ctx, color, style)
    }

    fun normalizeStyle(style: String?): String = if (style != null && style in STYLES) style else STYLE_TONAL_SPOT

    private fun json(ctx: Context): JSONObject =
        try {
            val s = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES)
            if (s.isNullOrBlank()) JSONObject() else JSONObject(s)
        } catch (e: Exception) {
            Log.w(TAG, "Setelan warna tema tidak terbaca, mulai dari kosong", e)
            JSONObject()
        }

    private fun write(ctx: Context, o: JSONObject): Boolean =
        try {
            // Penanda waktu membuat SystemUI menerapkan ulang walau warnanya sama.
            o.put(TIMESTAMP, System.currentTimeMillis())
            Settings.Secure.putString(ctx.contentResolver, Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, o.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyimpan warna Material", e)
            false
        }

    private fun parse(hex: String?): Int? {
        if (hex.isNullOrBlank()) return null
        return try {
            android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex")
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}

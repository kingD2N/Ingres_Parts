/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import android.util.Log

/**
 * "Wi-Fi + Data seluler": data seluler tetap tersambung saat Wi-Fi aktif, dan pindah otomatis ke
 * data seluler bila Wi-Fi tidak ada internet atau buruk.
 *
 * - mobile_data_always_on=1: jaringan seluler tidak diputus saat Wi-Fi tersambung (Opsi
 *   pengembang "Data seluler selalu aktif"), jadi perpindahan ke data seluler langsung tanpa jeda.
 *   Pintar: hanya selama layar menyala. Saat layar mati diisi 0 supaya data siaga tidak
 *   menguras baterai; bila Wi-Fi putus saat layar mati Android tetap pindah ke data seluler,
 *   hanya beberapa detik lebih lambat.
 * - network_avoid_bad_wifi=1: Wi-Fi tanpa internet / buruk tidak dipakai sebagai jaringan utama
 *   (tetap 1 saat layar mati).
 *
 * Bukan penggabungan kecepatan: satu koneksi tetap lewat satu jaringan. Pilihan pengguna disimpan
 * di PartsPrefs.netCombo; Settings.Global hanya hasil penerapannya. Mati = kembali ke bawaan Android.
 */
object NetCombo {
    private const val TAG = "IngresParts"
    private const val ALWAYS_ON = "mobile_data_always_on"
    private const val AVOID_BAD_WIFI = "network_avoid_bad_wifi"

    /** Pilihan pengguna. Versi lama hanya menyimpan di Settings.Global: dibaca dari sana sekali. */
    fun isOn(ctx: Context, prefs: PartsPrefs): Boolean =
        prefs.netCombo ?: legacyOn(ctx).also { prefs.netCombo = it }

    fun set(ctx: Context, prefs: PartsPrefs, on: Boolean): Boolean {
        if (!apply(ctx, on, screenOn(ctx))) return false
        prefs.netCombo = on
        Log.i(TAG, "Wi-Fi + Data seluler: ${if (on) "nyala" else "mati"}")
        return true
    }

    /** Saat app mulai / boot: terapkan lagi sesuai layar sekarang. */
    fun applySaved(ctx: Context, prefs: PartsPrefs) {
        if (isOn(ctx, prefs)) apply(ctx, true, screenOn(ctx))
    }

    /** Layar menyala / mati. Tidak menyentuh apa pun bila sakelar mati. */
    fun onScreen(ctx: Context, prefs: PartsPrefs, screenOn: Boolean) {
        if (prefs.netCombo == true) apply(ctx, true, screenOn)
    }

    private fun legacyOn(ctx: Context): Boolean {
        val cr = ctx.contentResolver
        return Settings.Global.getInt(cr, ALWAYS_ON, 0) == 1 && Settings.Global.getString(cr, AVOID_BAD_WIFI) == "1"
    }

    private fun screenOn(ctx: Context): Boolean =
        ctx.getSystemService(PowerManager::class.java)?.isInteractive ?: true

    /** Menulis hanya bila berbeda (layar menyala memanggil dua kali: SCREEN_ON + USER_PRESENT). */
    private fun apply(ctx: Context, on: Boolean, screenOn: Boolean): Boolean {
        val cr = ctx.contentResolver
        return try {
            val always = if (on && screenOn) 1 else 0
            if (Settings.Global.getInt(cr, ALWAYS_ON, 0) != always) Settings.Global.putInt(cr, ALWAYS_ON, always)
            // null = ikut bawaan operator (config_networkAvoidBadWifi / carrier config).
            val avoid = if (on) "1" else null
            if (Settings.Global.getString(cr, AVOID_BAD_WIFI) != avoid) Settings.Global.putString(cr, AVOID_BAD_WIFI, avoid)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengubah Wi-Fi + Data seluler", e)
            false
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.provider.Settings
import android.util.Log

/**
 * "Wi-Fi + Data seluler": data seluler tetap tersambung saat Wi-Fi aktif, dan pindah otomatis ke
 * data seluler bila Wi-Fi tidak ada internet atau buruk.
 *
 * - mobile_data_always_on=1: jaringan seluler tidak diputus saat Wi-Fi tersambung (Opsi
 *   pengembang "Data seluler selalu aktif"), jadi perpindahan ke data seluler langsung tanpa jeda.
 * - network_avoid_bad_wifi=1: Wi-Fi tanpa internet / buruk tidak dipakai sebagai jaringan utama.
 *
 * Bukan penggabungan kecepatan: satu koneksi tetap lewat satu jaringan. Setelan disimpan Android
 * sendiri (Settings.Global), jadi tetap setelah reboot. Mati = kembali ke bawaan Android.
 */
object NetCombo {
    private const val TAG = "IngresParts"
    private const val ALWAYS_ON = "mobile_data_always_on"
    private const val AVOID_BAD_WIFI = "network_avoid_bad_wifi"

    fun isOn(ctx: Context): Boolean {
        val cr = ctx.contentResolver
        return Settings.Global.getInt(cr, ALWAYS_ON, 0) == 1 && Settings.Global.getString(cr, AVOID_BAD_WIFI) == "1"
    }

    fun set(ctx: Context, on: Boolean): Boolean {
        val cr = ctx.contentResolver
        return try {
            Settings.Global.putInt(cr, ALWAYS_ON, if (on) 1 else 0)
            // null = ikut bawaan operator (config_networkAvoidBadWifi / carrier config).
            Settings.Global.putString(cr, AVOID_BAD_WIFI, if (on) "1" else null)
            Log.i(TAG, "Wi-Fi + Data seluler: ${if (on) "nyala" else "mati"}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengubah Wi-Fi + Data seluler", e)
            false
        }
    }
}

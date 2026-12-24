/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.provider.Settings
import android.util.Log
import org.ingres.parts.logic.StatusBarRows

/**
 * Status bar 2 baris. Yang menyusun adalah tambalan SystemUI (statusbar/patch.py, dipasang skrip
 * build ROM); Ingres Parts hanya menyimpan pilihan dan menulisnya ke Settings.Secure, yang
 * langsung dibaca SystemUI tanpa mulai ulang. ROM tanpa tambalan: halamannya tidak ditampilkan.
 */
object StatusBarTwoRows {
    private const val TAG = "IngresParts"
    private const val SYSTEMUI = "com.android.systemui"

    /** Bool yang ditambahkan tambalan ke sumber daya SystemUI. */
    private const val MARKER = "ingres_status_bar_rows"

    @Volatile private var supported: Boolean? = null

    fun isSupported(ctx: Context): Boolean =
        supported ?: try {
            (ctx.packageManager.getResourcesForApplication(SYSTEMUI).getIdentifier(MARKER, "bool", SYSTEMUI) != 0).also { supported = it }
        } catch (e: Exception) {
            Log.w(TAG, "SystemUI tidak bisa diperiksa", e)
            false
        }

    fun set(ctx: Context, prefs: PartsPrefs, style: StatusBarRows.Style, persist: Boolean = true) {
        if (persist) prefs.statusBarRows = style
        write(ctx, style)
    }

    /** Saat app mulai (juga setelah pulihkan cadangan): samakan dengan pilihan tersimpan. */
    fun applySaved(ctx: Context, prefs: PartsPrefs) {
        if (isSupported(ctx)) write(ctx, prefs.statusBarRows)
    }

    private fun write(ctx: Context, style: StatusBarRows.Style) {
        // Mati dan jam ukuran bawaan = kunci dihapus, SystemUI memakai status bar bawaan ROM.
        val value = if (style.isStock) null else style.encode()
        try {
            val cr = ctx.contentResolver
            if (Settings.Secure.getString(cr, StatusBarRows.KEY) != value) Settings.Secure.putString(cr, StatusBarRows.KEY, value)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyimpan susunan status bar", e)
        }
    }
}

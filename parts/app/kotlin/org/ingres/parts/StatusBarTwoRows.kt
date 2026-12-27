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
 *
 * ROM yang punya status bar 2 baris sendiri (RROS): pengguna memilih "Bawaan ROM" atau "Ingres
 * Parts". Keduanya tidak pernah aktif bersamaan: memilih Ingres Parts mematikan sakelar bawaan ROM
 * (nilai aslinya dikembalikan saat kembali ke bawaan), dan bila sakelar bawaan ROM dinyalakan dari
 * menu ROM, SystemUI memakai susunan ROM.
 */
object StatusBarTwoRows {
    private const val TAG = "IngresParts"
    private const val SYSTEMUI = "com.android.systemui"

    /** Bool yang ditambahkan tambalan ke sumber daya SystemUI. */
    private const val MARKER = "ingres_status_bar_rows"

    /** String tambalan: kunci Settings.System sakelar 2 baris bawaan ROM (hanya ada di ROM yang punya). */
    private const val NATIVE = "ingres_status_bar_rows_native"

    @Volatile private var supported: Boolean? = null
    @Volatile private var nativeRead = false
    @Volatile private var native: String? = null

    fun isSupported(ctx: Context): Boolean =
        supported ?: try {
            (ctx.packageManager.getResourcesForApplication(SYSTEMUI).getIdentifier(MARKER, "bool", SYSTEMUI) != 0).also { supported = it }
        } catch (e: Exception) {
            Log.w(TAG, "SystemUI tidak bisa diperiksa", e)
            false
        }

    /** Kunci sakelar status bar 2 baris bawaan ROM, null = ROM ini tidak punya. */
    fun nativeKey(ctx: Context): String? {
        if (nativeRead) return native
        try {
            val res = ctx.packageManager.getResourcesForApplication(SYSTEMUI)
            val id = res.getIdentifier(NATIVE, "string", SYSTEMUI)
            native = if (id != 0) res.getString(id).ifEmpty { null } else null
            nativeRead = true
        } catch (e: Exception) {
            Log.w(TAG, "SystemUI tidak bisa diperiksa", e)
        }
        return native
    }

    /** Status bar 2 baris bawaan ROM sedang menyala. */
    fun isNativeOn(ctx: Context): Boolean {
        val key = nativeKey(ctx) ?: return false
        return try {
            Settings.System.getString(ctx.contentResolver, key).let { !it.isNullOrEmpty() && it != "0" }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membaca $key", e)
            false
        }
    }

    /** Sakelar bawaan ROM diubah langsung oleh pengguna: nilai lama tidak perlu dikembalikan lagi. */
    fun setNativeOn(ctx: Context, prefs: PartsPrefs, on: Boolean) {
        val key = nativeKey(ctx) ?: return
        prefs.clearRomSaved(key)
        putNative(ctx, key, if (on) "1" else "0")
    }

    /** Pilih sumber di ROM yang punya 2 baris sendiri: [parts] = Ingres Parts, selain itu bawaan ROM. */
    fun select(ctx: Context, prefs: PartsPrefs, style: StatusBarRows.Style, parts: Boolean): StatusBarRows.Style {
        val next = style.withOn(parts)
        val key = nativeKey(ctx)
        if (key != null && parts) {
            if (isNativeOn(ctx)) {
                prefs.saveRom(key, Settings.System.getString(ctx.contentResolver, key))
                putNative(ctx, key, "0")
            }
            set(ctx, prefs, next)
        } else {
            set(ctx, prefs, next)
            if (key != null && prefs.hasRomSaved(key)) {
                putNative(ctx, key, prefs.romSaved(key) ?: "0")
                prefs.clearRomSaved(key)
            }
        }
        return next
    }

    private fun putNative(ctx: Context, key: String, value: String) {
        try {
            Settings.System.putString(ctx.contentResolver, key, value)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengisi $key=$value", e)
        }
    }

    fun set(ctx: Context, prefs: PartsPrefs, style: StatusBarRows.Style, persist: Boolean = true) {
        if (persist) prefs.statusBarRows = style
        write(ctx, style)
    }

    /** Saat app mulai (juga setelah pulihkan cadangan): samakan dengan pilihan tersimpan. */
    fun applySaved(ctx: Context, prefs: PartsPrefs) {
        if (isSupported(ctx)) write(ctx, prefs.statusBarRows)
    }

    /** Sesudah cadangan dipulihkan: 2 baris bawaan ROM ikut dimatikan bila pilihannya Ingres Parts. */
    fun applyRestored(ctx: Context, prefs: PartsPrefs) {
        if (!isSupported(ctx)) return
        val style = prefs.statusBarRows
        if (style.on && isNativeOn(ctx)) select(ctx, prefs, style, true) else write(ctx, style)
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

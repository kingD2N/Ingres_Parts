/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Log
import org.ingres.parts.logic.BackupCodec
import org.ingres.parts.logic.BackupParts
import org.ingres.parts.logic.PerAppDpi
import org.ingres.parts.logic.PhotoCrop

/**
 * Cadangan setelan (Alat > Cadangkan/Pulihkan setelan): satu file teks berisi semua setelan Ingres
 * Parts, DPI per aplikasi, CPU/GPU per aplikasi, LED, warna Material, dan foto latar. CPU/GPU dan
 * LED adalah aplikasi sendiri; isinya diambil lewat BackupProvider masing-masing. Bagian yang tidak
 * ada (aplikasinya tidak terpasang, atau file dari versi lama) dilewati tanpa mengubah apa pun.
 *
 * Lambat, panggil di luar thread utama. Sesudah [read] panggil PartsController.applyRestored() di
 * thread utama.
 */
object SettingsBackup {
    private const val TAG = "IngresParts"
    private const val PERF_PKG = "org.ingres.perf"
    private const val LEDS_PKG = "org.lineageos.leds"
    private const val KEY_DATA = "data"
    private const val KEY_COUNT = "count"

    /** Yang tersimpan / dipulihkan, untuk ditampilkan. -1 = bagian itu tidak ada. */
    class Result(val settings: Int, val dpiApps: Int, val perfApps: Int, val leds: Boolean, val photo: Boolean)

    fun write(ctx: Context, uri: Uri, prefs: PartsPrefs): Result? =
        try {
            val out = LinkedHashMap<String, Any>(prefs.exportable())
            // Posisi foto dihitung sebagai bagian foto latar.
            val settings = out.keys.count { it != PartsPrefs.K_UI_PHOTO_CROP }

            val dpi = PerAppDpiStore.read(ctx)
            val hasDpi = dpi.isNotEmpty() || PerAppDpiStore.isSupported(ctx)
            if (hasDpi) out[BackupParts.DPI] = PerAppDpi.encode(dpi) ?: ""

            val perf = call(ctx, PERF_PKG, "export", null)
            perf?.getString(KEY_DATA)?.let { out[BackupParts.PERF] = it }

            val leds = call(ctx, LEDS_PKG, "export", null)?.getString(KEY_DATA)
            if (leds != null) out[BackupParts.LEDS] = leds

            out[BackupParts.MATERIAL] = MaterialColor.export(ctx)

            val photo = UiPhoto.exportBytes(ctx)
            if (photo != null) out[BackupParts.PHOTO] = Base64.encodeToString(photo, Base64.NO_WRAP)

            val bytes = BackupCodec.encode(out).toByteArray()
            ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
                ?: throw IllegalStateException("tidak bisa menulis $uri")
            Result(settings, if (hasDpi) dpi.size else -1, perf?.getInt(KEY_COUNT, -1) ?: -1, leds != null, photo != null)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mencadangkan setelan", e)
            null
        }

    /**
     * Pulihkan semua yang ada di file. [w] x [h] = ukuran layar tegak untuk foto latar.
     * @return null bila file bukan cadangan Ingres Parts
     */
    fun read(ctx: Context, uri: Uri, prefs: PartsPrefs, w: Int, h: Int): Result? =
        try {
            val all = BackupCodec.decode(readText(ctx, uri), BackupParts.allowed(PartsPrefs.BACKUP_TYPES))
            if (all == null) null else restore(ctx, all, prefs, w, h)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memulihkan setelan", e)
            null
        }

    private fun restore(ctx: Context, all: Map<String, Any>, prefs: PartsPrefs, w: Int, h: Int): Result {
        val settings = BackupParts.settingsOnly(all)
        // Posisi foto hanya berlaku untuk foto di file yang sama.
        val crop = settings.remove(PartsPrefs.K_UI_PHOTO_CROP) as? String
        prefs.import(settings)

        val dpi = BackupParts.part(all, BackupParts.DPI)?.let { PerAppDpi.decode(it) }
        if (dpi != null) PerAppDpiStore.replaceAll(ctx, dpi)

        val perf =
            BackupParts.part(all, BackupParts.PERF)?.let { call(ctx, PERF_PKG, "import", it) }
        val leds =
            BackupParts.part(all, BackupParts.LEDS)?.let { call(ctx, LEDS_PKG, "import", it) }

        BackupParts.part(all, BackupParts.MATERIAL)?.let { MaterialColor.import(ctx, it) }

        val photo = BackupParts.part(all, BackupParts.PHOTO)?.let { restorePhoto(ctx, it, prefs, PhotoCrop.decode(crop), w, h) }
        return Result(settings.size, dpi?.size ?: -1, perf?.getInt(KEY_COUNT, -1) ?: -1, leds != null, photo == true)
    }

    private fun restorePhoto(ctx: Context, base64: String, prefs: PartsPrefs, crop: PhotoCrop, w: Int, h: Int): Boolean {
        val bytes =
            try {
                Base64.decode(base64, Base64.DEFAULT)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Foto latar di cadangan rusak", e)
                return false
            }
        if (!UiPhoto.importBytes(ctx, bytes) || !UiPhoto.render(ctx, crop, w, h)) return false
        prefs.uiPhotoCrop = crop
        return true
    }

    /** null bila file terlalu besar untuk sebuah cadangan (salah pilih file). */
    private fun readText(ctx: Context, uri: Uri): String? {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readNBytes(BackupParts.MAX_BYTES + 1) } ?: return null
        return if (bytes.size > BackupParts.MAX_BYTES) null else bytes.toString(Charsets.UTF_8)
    }

    private fun call(ctx: Context, pkg: String, method: String, data: String?): Bundle? {
        if (!EntryPoints.isInstalled(ctx, pkg)) return null
        return try {
            val extras = if (data == null) null else Bundle().apply { putString(KEY_DATA, data) }
            ctx.contentResolver.call(Uri.parse("content://$pkg.backup"), method, null, extras)
        } catch (e: Exception) {
            // Versi lama aplikasinya belum punya pintu cadangan.
            Log.w(TAG, "$pkg: $method cadangan dilewati", e)
            null
        }
    }
}

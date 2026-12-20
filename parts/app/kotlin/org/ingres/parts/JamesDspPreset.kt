/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import java.io.File
import java.io.FileNotFoundException

/**
 * Preset suara ingres untuk JamesDSP (ROM tanpa Dolby, mis. Lunaris A16).
 *
 * ROM memasang preset di [FILE]. JamesDSP menyimpan setelannya sendiri dan tidak punya cara
 * mengatur nilai bawaan dari luar, jadi preset dibuka di JamesDSP seperti file .tar biasa
 * (ACTION_VIEW): JamesDSP menanyakan "Import only" atau "Import and activate". File convolver dan DDC yang
 * dipakai preset sudah ditanam di aplikasi JamesDSP ROM ini.
 */
object JamesDspPreset {
    const val PKG = "james.dsp"
    const val FILE = "/product/etc/jamesdsp/ingres-preset.tar"
    const val NAME = "ingres-preset.tar"
    private const val AUTHORITY = "org.ingres.parts.jamesdsp"
    private const val ACTIVITY = "me.timschneeberger.rootlessjamesdsp.activity.MainActivity"

    fun available(ctx: Context): Boolean = File(FILE).canRead() && EntryPoints.isInstalled(ctx, PKG)

    fun open(ctx: Context): Boolean {
        val intent =
            Intent(Intent.ACTION_VIEW)
                .setClassName(PKG, ACTIVITY)
                .setDataAndType(Uri.parse("content://$AUTHORITY/$NAME"), "application/x-tar")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Gagal membuka preset di JamesDSP", e)
            false
        }
    }

    private const val TAG = "IngresParts"
}

/** Hanya membaca [JamesDspPreset.FILE]; tidak diekspor, JamesDSP mendapat izin baca lewat intent. */
class JamesDspPresetProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun check(uri: Uri): File {
        if (uri.lastPathSegment != JamesDspPreset.NAME) throw FileNotFoundException(uri.toString())
        return File(JamesDspPreset.FILE)
    }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor {
        val file = check(uri)
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val row =
            cols.map {
                when (it) {
                    OpenableColumns.DISPLAY_NAME -> JamesDspPreset.NAME
                    OpenableColumns.SIZE -> file.length()
                    else -> null
                }
            }
        return MatrixCursor(cols, 1).apply { addRow(row) }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("hanya baca")
        return ParcelFileDescriptor.open(check(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "application/x-tar"

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = 0
}

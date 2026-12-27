/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.perf

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit

/**
 * Pintu cadangan untuk Ingres Parts (Alat > Cadangkan/Pulihkan setelan): hanya call() "export" dan
 * "import". Dijaga izin STATUS_BAR_SERVICE (signature), jadi hanya aplikasi sistem yang bisa memakai.
 */
class BackupProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        ctx.enforceCallingOrSelfPermission(PERMISSION, "cadangan CPU/GPU per aplikasi")
        val app = ctx.applicationContext as? PerfApplication ?: return null
        val data = extras?.getString(KEY_DATA)
        return try {
            onMain {
                if (!app.isReady) return@onMain null
                when (method) {
                    METHOD_EXPORT -> app.perf.exportBackup()
                    METHOD_IMPORT -> if (data != null && app.perf.importBackup(data)) data else null
                    else -> null
                }
            }?.let { s ->
                Bundle().apply {
                    putString(KEY_DATA, s)
                    // Baris pertama = sakelar utama, selebihnya satu baris per aplikasi.
                    putInt(KEY_COUNT, (s.count { it == '\n' } - 1).coerceAtLeast(0))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "$method gagal", e)
            null
        }
    }

    /** PerfController hanya boleh dipakai dari thread utama; call() datang di thread Binder. */
    private fun <T> onMain(block: () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) return block()
        val task = FutureTask { block() }
        Handler(Looper.getMainLooper()).post(task)
        return task.get(TIMEOUT_S, TimeUnit.SECONDS)
    }

    override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, s: String?, a: Array<String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<String>?): Int = 0

    private companion object {
        const val TAG = "IngresPerfBackup"
        const val PERMISSION = "android.permission.STATUS_BAR_SERVICE"
        const val METHOD_EXPORT = "export"
        const val METHOD_IMPORT = "import"
        const val KEY_DATA = "data"
        const val KEY_COUNT = "count"
        const val TIMEOUT_S = 10L
    }
}

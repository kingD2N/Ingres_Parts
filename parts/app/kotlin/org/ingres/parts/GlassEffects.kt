/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.content.Context
import android.provider.Settings
import android.util.Log
import org.ingres.parts.logic.GlassFx

/**
 * Efek kaca di sistem: dialog dan pop-up, aplikasi transparan, dan animasi layar hidup. Digambar
 * framework yang sudah ditambal (glass/patch.py); Ingres Parts hanya mengisi setelannya. ROM tanpa
 * tambalan itu: menunya tidak tampil dan tidak ada yang ditulis.
 */
object GlassEffects {
    private const val TAG = "IngresParts"

    val isSupported: Boolean by lazy {
        try {
            Class.forName("com.android.internal.policy.IngresGlass", false, null)
            true
        } catch (e: Throwable) {
            false
        }
    }

    /** Tulis semua setelan sesuai pilihan; aman dipanggil berulang. */
    fun apply(ctx: Context, prefs: PartsPrefs) {
        if (!isSupported) return
        put(ctx, GlassFx.KEY_DIALOGS, prefs.glassDialogs.forSystem())
        put(ctx, GlassFx.KEY_APPS, prefs.glassApps.forSystem())
        val style = prefs.screenOnStyle
        val known = style == GlassFx.SCREEN_ON_SAME || RomAnimations.findScreenOff(style) != null
        put(ctx, GlassFx.KEY_SCREEN_ON, if (known) style.toString() else null)
    }

    private fun put(ctx: Context, key: String, value: String?) {
        try {
            val cr = ctx.contentResolver
            if (Settings.Secure.getString(cr, key) != value) Settings.Secure.putString(cr, key, value)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengisi $key", e)
        }
    }
}

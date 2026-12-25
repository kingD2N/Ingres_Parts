/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.Icon
import android.os.Bundle
import android.util.Log
import android.widget.Toast

/**
 * Pintasan layar utama untuk Bekukan aplikasi. Ikon aplikasi beku hilang dari launcher, jadi
 * pintasannya milik Ingres Parts: diketuk = aplikasi diaktifkan lalu dibuka ([FreezeShortcutActivity]).
 * Launcher menampilkan konfirmasinya sendiri sebelum memasang.
 */
object HomeShortcuts {
    const val EXTRA_PKG = "pkg"
    const val ACTION_OPEN = "org.ingres.parts.action.OPEN_FROZEN"
    const val ACTION_FREEZE_ALL = "org.ingres.parts.action.FREEZE_ALL"

    /** Pintasan satu aplikasi. @return false bila launcher tidak mendukung */
    fun addApp(ctx: Context, pkg: String, label: String): Boolean {
        val icon =
            try {
                ctx.packageManager.getApplicationIcon(AppFreezer.info(ctx.packageManager, pkg) ?: return false)
            } catch (e: Exception) {
                return false
            }
        val i = Intent(ACTION_OPEN).setClass(ctx, FreezeShortcutActivity::class.java).putExtra(EXTRA_PKG, pkg)
        return request(ctx, "app:$pkg", label, toIcon(ctx, icon), i)
    }

    fun addFreezeAll(ctx: Context): Boolean =
        request(
            ctx, "freeze_all", ctx.getString(R.string.freeze_all), Icon.createWithResource(ctx, R.mipmap.ic_shortcut_freeze),
            Intent(ACTION_FREEZE_ALL).setClass(ctx, FreezeShortcutActivity::class.java),
        )

    private fun request(ctx: Context, id: String, label: String, icon: Icon, intent: Intent): Boolean =
        try {
            val sm = ctx.getSystemService(ShortcutManager::class.java)
            sm != null && sm.isRequestPinShortcutSupported &&
                sm.requestPinShortcut(
                    ShortcutInfo.Builder(ctx, id).setShortLabel(label.ifBlank { id }).setIcon(icon).setIntent(intent).build(),
                    null,
                )
        } catch (e: Exception) {
            Log.w("IngresParts", "Gagal meminta pintasan $id", e)
            false
        }

    /** Ikon adaptif diteruskan utuh (108 dp) supaya bentuknya mengikuti launcher. */
    private fun toIcon(ctx: Context, d: Drawable): Icon {
        val density = ctx.resources.displayMetrics.density
        if (d is AdaptiveIconDrawable) {
            val size = Math.round(108 * density)
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            for (layer in listOfNotNull(d.background, d.foreground)) {
                layer.setBounds(0, 0, size, size)
                layer.draw(c)
            }
            return Icon.createWithAdaptiveBitmap(b)
        }
        val size = Math.round(48 * density)
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, size, size)
        d.draw(Canvas(b))
        return Icon.createWithBitmap(b)
    }
}

/**
 * Dibuka pintasan layar utama, tanpa tampilan (Theme.NoDisplay: harus selesai di onCreate). Tidak
 * diekspor: launcher menjalankan pintasan atas nama Ingres Parts, aplikasi lain tidak bisa.
 */
class FreezeShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext
        when (intent?.action) {
            HomeShortcuts.ACTION_OPEN -> {
                val pkg = intent.getStringExtra(HomeShortcuts.EXTRA_PKG)
                if (pkg == null || !AppFreezer.open(this, pkg)) {
                    val gone = pkg == null || AppFreezer.info(packageManager, pkg) == null
                    Toast.makeText(app, if (gone) R.string.freeze_not_installed else R.string.freeze_cant_open, Toast.LENGTH_SHORT).show()
                }
            }
            HomeShortcuts.ACTION_FREEZE_ALL ->
                Thread({
                    val n = AppFreezer.freezeAll(app, PartsPrefs(app), auto = false)
                    app.mainExecutor.execute {
                        Toast.makeText(app, app.getString(R.string.freeze_done, n), Toast.LENGTH_SHORT).show()
                    }
                }, "ingres-beku").start()
        }
        finish()
    }
}

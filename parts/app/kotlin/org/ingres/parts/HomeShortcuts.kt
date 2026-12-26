/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.Activity
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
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
 *
 * Android mencatat pemilik pintasan dari ikon peluncur aplikasinya. Ingres Parts biasanya tidak punya
 * ikon, jadi pemiliknya kosong dan sebagian launcher (mis. Smart Launcher) menampilkan pintasan rusak
 * yang membuka Play Store. Karena itu ikonnya ([prepare]) dinyalakan sebelum pintasan pertama dibuat.
 */
object HomeShortcuts {
    const val EXTRA_PKG = "pkg"
    const val ACTION_OPEN = "org.ingres.parts.action.OPEN_FROZEN"
    const val ACTION_FREEZE_ALL = "org.ingres.parts.action.FREEZE_ALL"

    /** Kabar dari sistem: launcher menyetujui pintasan [EXTRA_PKG] (lihat [addApp] dengan notify). */
    const val ACTION_PINNED = "org.ingres.parts.action.SHORTCUT_PINNED"

    /** Launcher perlu waktu sebentar untuk mengenali ikon yang baru dinyalakan. */
    const val ICON_SETTLE_MS = 2500L
    private const val TAG = "IngresParts"
    private const val ID_FREEZE_ALL = "freeze_all"
    private const val ID_APP = "app:"

    /** Ikon Ingres Parts di daftar aplikasi (activity-alias di manifest). */
    private fun homeIcon(ctx: Context) = ComponentName(ctx.packageName, "org.ingres.parts.HomeIcon")

    /**
     * Nyalakan ikon Ingres Parts bila belum.
     * @return true bila baru saja dinyalakan: tunggu [ICON_SETTLE_MS] sebelum meminta pintasan
     */
    fun prepare(ctx: Context): Boolean {
        val pm = ctx.packageManager
        val icon = homeIcon(ctx)
        if (pm.getComponentEnabledSetting(icon) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return false
        pm.setComponentEnabledSetting(icon, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        return true
    }

    /**
     * Perbaiki pintasan yang dibuat sebelum Ingres Parts punya ikon (pemiliknya kosong). Tanpa pintasan
     * tidak ada yang berubah. Lambat (ikon): panggil di luar thread utama, setelah HP dibuka kuncinya.
     */
    fun repair(ctx: Context) {
        try {
            val sm = ctx.getSystemService(ShortcutManager::class.java) ?: return
            val pinned = sm.pinnedShortcuts
            if (pinned.isEmpty()) return
            prepare(ctx)
            val fixed =
                pinned.filter { it.activity != homeIcon(ctx) }.mapNotNull {
                    val label = it.shortLabel?.toString().orEmpty()
                    if (it.id == ID_FREEZE_ALL) freezeAllInfo(ctx) else appInfo(ctx, it.id.removePrefix(ID_APP), label)
                }
            if (fixed.isNotEmpty()) Log.i(TAG, "Pintasan diperbaiki: ${fixed.size}, hasil ${sm.updateShortcuts(fixed)}")
        } catch (e: Exception) {
            Log.w(TAG, "Pintasan layar utama tidak bisa diperiksa", e)
        }
    }

    /** Launcher yang sedang dipakai bisa menerima pintasan. */
    fun isSupported(ctx: Context): Boolean =
        try {
            ctx.getSystemService(ShortcutManager::class.java)?.isRequestPinShortcutSupported == true
        } catch (e: Exception) {
            false
        }

    /** Aplikasi yang pintasannya sudah ada di layar utama. */
    fun pinnedApps(ctx: Context): Set<String> =
        try {
            ctx.getSystemService(ShortcutManager::class.java)?.pinnedShortcuts.orEmpty()
                .filter { it.id.startsWith(ID_APP) }
                .map { it.id.removePrefix(ID_APP) }
                .toSet()
        } catch (e: Exception) {
            emptySet()
        }

    /**
     * Pintasan satu aplikasi.
     *
     * @param notify kirim [ACTION_PINNED] ke Ingres Parts sendiri begitu launcher menyetujui
     * @return false bila launcher tidak mendukung
     */
    fun addApp(ctx: Context, pkg: String, label: String, notify: Boolean = false): Boolean =
        request(ctx, appInfo(ctx, pkg, label), if (notify) pinnedSender(ctx, pkg) else null)

    /** Satu PendingIntent per aplikasi (identifier), supaya kabar terlambat tidak tertukar. */
    private fun pinnedSender(ctx: Context, pkg: String): IntentSender =
        PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ACTION_PINNED).setPackage(ctx.packageName).setIdentifier(pkg).putExtra(EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ).intentSender

    fun addFreezeAll(ctx: Context): Boolean = request(ctx, freezeAllInfo(ctx))

    private fun appInfo(ctx: Context, pkg: String, label: String): ShortcutInfo? {
        val icon =
            try {
                ctx.packageManager.getApplicationIcon(AppFreezer.info(ctx.packageManager, pkg) ?: return null)
            } catch (e: Exception) {
                return null
            }
        val i = Intent(ACTION_OPEN).setClass(ctx, FreezeShortcutActivity::class.java).putExtra(EXTRA_PKG, pkg)
        return info(ctx, ID_APP + pkg, label, toIcon(ctx, icon), i)
    }

    private fun freezeAllInfo(ctx: Context): ShortcutInfo =
        info(
            ctx, ID_FREEZE_ALL, ctx.getString(R.string.freeze_all), Icon.createWithResource(ctx, R.mipmap.ic_shortcut_freeze),
            Intent(ACTION_FREEZE_ALL).setClass(ctx, FreezeShortcutActivity::class.java),
        )

    private fun info(ctx: Context, id: String, label: String, icon: Icon, intent: Intent): ShortcutInfo =
        ShortcutInfo.Builder(ctx, id)
            .setShortLabel(label.ifBlank { id })
            .setIcon(icon)
            .setIntent(intent)
            .setActivity(homeIcon(ctx))
            .build()

    private fun request(ctx: Context, info: ShortcutInfo?, done: IntentSender? = null): Boolean =
        try {
            val sm = ctx.getSystemService(ShortcutManager::class.java)
            if (info == null || sm == null || !sm.isRequestPinShortcutSupported) {
                false
            } else {
                // Pintasan yang sudah pernah dibuat diminta ulang apa adanya: perbarui dulu isinya.
                if (sm.pinnedShortcuts.any { it.id == info.id }) sm.updateShortcuts(listOf(info))
                sm.requestPinShortcut(info, done)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Gagal meminta pintasan ${info?.id}", e)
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

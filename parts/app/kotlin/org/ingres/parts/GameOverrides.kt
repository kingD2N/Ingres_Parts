/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.StatusBarManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.util.Log
import android.view.Display
import org.ingres.parts.logic.ColorModes
import org.ingres.parts.logic.GameSpaceList
import org.ingres.parts.logic.GestureLock

/**
 * Setelan sistem yang diganti sementara selama game: notifikasi pop-up (heads-up), kecerahan
 * otomatis, mode warna layar, dan kunci gestur. Nilai asli disimpan (commit) sebelum diganti dan dikembalikan
 * saat keluar game, atau saat app mulai lagi bila sempat mati di tengah game.
 */
class GameOverrides(private val ctx: Context, private val prefs: PartsPrefs) {
    private val cr = ctx.contentResolver
    private val statusBar: StatusBarManager? = ctx.getSystemService(StatusBarManager::class.java)
    /** disable() dipegang token milik proses ini; otomatis lepas kalau proses mati. */
    private var barsDisabled = false

    /**
     * Game ini juga diatur Game Space bawaan ROM: Game Space sudah mematikan notifikasi pop-up
     * dan kecerahan otomatis sendiri, jadi Ingres Parts tidak ikut mengganti setelan yang sama.
     */
    fun gameSpaceHandles(pkg: String?): Boolean {
        if (pkg.isNullOrEmpty()) return false
        return try {
            GameSpaceList.contains(Settings.System.getString(cr, GameSpaceList.SETTING), pkg) &&
                EntryPoints.isInstalled(ctx, GameSpaceList.PKG)
        } catch (e: Exception) {
            false
        }
    }

    /** Paket game yang juga ada di daftar Game Space (untuk catatan di layar). */
    fun sharedWithGameSpace(games: Set<String>): Set<String> =
        try {
            if (!EntryPoints.isInstalled(ctx, GameSpaceList.PKG)) emptySet()
            else GameSpaceList.parse(Settings.System.getString(cr, GameSpaceList.SETTING)).intersect(games)
        } catch (e: Exception) {
            emptySet()
        }

    /**
     * @param block sembunyikan notifikasi pop-up sekarang
     *
     * Hanya diganti bila masih menyala, dan hanya dikembalikan bila nilainya masih buatan Ingres
     * Parts (0); kalau pengguna atau aplikasi lain sudah mengubahnya, nilai itu dihormati.
     */
    fun headsUp(block: Boolean) {
        try {
            val orig = prefs.origHeadsUp
            if (block && orig < 0) {
                val cur = Settings.Global.getInt(cr, HEADS_UP, 1)
                if (cur == 0) return
                prefs.origHeadsUp = cur
                Settings.Global.putInt(cr, HEADS_UP, 0)
            } else if (!block && orig >= 0) {
                if (Settings.Global.getInt(cr, HEADS_UP, 1) == 0) Settings.Global.putInt(cr, HEADS_UP, orig)
                prefs.origHeadsUp = -1
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengatur notifikasi pop-up", e)
        }
    }

    /**
     * Kunci kecerahan: kecerahan otomatis dimatikan sementara dan kecerahan saat itu dipertahankan
     * (tanpa ini layar melompat ke kecerahan manual terakhir).
     */
    fun brightness(lock: Boolean) {
        try {
            val dm = ctx.getSystemService(DisplayManager::class.java)
            if (lock && !prefs.brightnessLocked) {
                val mode = Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, MANUAL)
                if (mode != AUTO) return
                val level = dm?.getBrightness(Display.DEFAULT_DISPLAY)
                prefs.brightnessLocked = true
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, MANUAL)
                if (level != null && !level.isNaN() && level > 0f) dm.setBrightness(Display.DEFAULT_DISPLAY, level)
            } else if (!lock && prefs.brightnessLocked) {
                // Pengguna menyalakan lagi sendiri selama game: tidak perlu apa-apa.
                if (Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, AUTO) == MANUAL) {
                    Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, AUTO)
                }
                prefs.brightnessLocked = false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengatur kunci kecerahan", e)
        }
    }

    /**
     * Kunci gestur selama game: gestur kembali (lebar tepi 0), beranda dan aplikasi terbaru
     * (Launcher tidak memulai gestur geser ke atas bila keduanya dimatikan, sama seperti saat
     * layar disematkan), tombol navigasi, dan tarik notifikasi. Cara AOSP, jadi sama di semua ROM.
     * Skala tepi asli disimpan (commit) dulu dan dikembalikan saat dibuka, keluar game, atau
     * saat app mulai lagi bila sempat mati di tengah game.
     */
    fun gestureLock(lock: Boolean) {
        try {
            if (lock) {
                if (prefs.origBackInset == GestureLock.NONE) {
                    prefs.origBackInset =
                        GestureLock.encode(
                            Settings.Secure.getString(cr, BACK_INSET_LEFT),
                            Settings.Secure.getString(cr, BACK_INSET_RIGHT),
                        )
                    Settings.Secure.putFloat(cr, BACK_INSET_LEFT, GestureLock.LOCKED_SCALE)
                    Settings.Secure.putFloat(cr, BACK_INSET_RIGHT, GestureLock.LOCKED_SCALE)
                }
                if (!barsDisabled) {
                    statusBar?.disable(LOCK_FLAGS)
                    barsDisabled = true
                }
            } else {
                if (barsDisabled) {
                    statusBar?.disable(StatusBarManager.DISABLE_NONE)
                    barsDisabled = false
                }
                val orig = GestureLock.decode(prefs.origBackInset)
                if (orig != null) {
                    Settings.Secure.putString(cr, BACK_INSET_LEFT, orig[0])
                    Settings.Secure.putString(cr, BACK_INSET_RIGHT, orig[1])
                    prefs.origBackInset = GestureLock.NONE
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal mengatur kunci gestur", e)
        }
    }

    /** @param target mode warna yang diinginkan sekarang, atau ColorModes.FOLLOW */
    fun colorMode(target: Int) {
        val orig = prefs.origColorMode
        if (target != ColorModes.FOLLOW) {
            if (orig == ColorModes.FOLLOW) {
                val cur = ColorModeControl.current(ctx)
                if (cur == ColorModes.FOLLOW || cur == target) return
                prefs.origColorMode = cur
            }
            if (ColorModeControl.current(ctx) != target) ColorModeControl.set(ctx, target)
        } else if (orig != ColorModes.FOLLOW) {
            ColorModeControl.set(ctx, orig)
            prefs.origColorMode = ColorModes.FOLLOW
        }
    }

    private companion object {
        const val TAG = "IngresParts"
        /** Settings.Global.HEADS_UP_NOTIFICATIONS_ENABLED (konstanta tersembunyi). */
        const val HEADS_UP = "heads_up_notifications_enabled"
        const val AUTO = Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
        const val MANUAL = Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        /** Settings.Secure.BACK_GESTURE_INSET_SCALE_LEFT/RIGHT (konstanta tersembunyi). */
        const val BACK_INSET_LEFT = "back_gesture_inset_scale_left"
        const val BACK_INSET_RIGHT = "back_gesture_inset_scale_right"
        const val LOCK_FLAGS =
            StatusBarManager.DISABLE_HOME or StatusBarManager.DISABLE_RECENT or
                StatusBarManager.DISABLE_BACK or StatusBarManager.DISABLE_EXPAND
    }
}

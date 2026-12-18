/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.GameManager
import android.app.GameModeConfiguration
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import org.ingres.parts.logic.GameTuning

/**
 * Resolusi dan batas FPS per game lewat GameManager (System API, izin MANAGE_GAME_MODE untuk app
 * platform). Setelan selain bawaan = mode game CUSTOM dengan skala resolusi dan FPS override;
 * bawaan = mode STANDARD. Android hanya menerimanya untuk app berkategori game
 * (android:appCategory="game" / isGame), selain itu diam-diam diabaikan.
 *
 * FPS langsung berlaku; resolusi dibaca Android saat proses game dimulai, jadi berlaku setelah game
 * ditutup dan dibuka lagi. GameManagerService menyimpan setelan ini sendiri (tetap ada setelah
 * reboot); Ingres Parts menulis ulang saat mulai supaya selalu sama dengan setelannya.
 */
object GameModeControl {
    private const val TAG = "IngresParts"

    /** App ditandai game oleh pembuatnya (syarat GameManager). */
    fun isGame(ctx: Context, pkg: String): Boolean =
        try {
            val ai = ctx.packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
            ai.category == ApplicationInfo.CATEGORY_GAME
        } catch (e: Exception) {
            false
        }

    /** Terapkan setelan [t] ke game [pkg]; false bila gagal atau bukan game. */
    fun apply(ctx: Context, pkg: String, t: GameTuning.Tuning): Boolean {
        val gm = ctx.getSystemService(GameManager::class.java) ?: return false
        if (!isGame(ctx, pkg)) return false
        return try {
            if (t.isDefault()) {
                gm.setGameMode(pkg, GameManager.GAME_MODE_STANDARD)
            } else {
                val cfg = GameModeConfiguration.Builder().setScalingFactor(t.scale()).setFpsOverride(t.fps).build()
                gm.updateCustomGameModeConfiguration(pkg, cfg)
                gm.setGameMode(pkg, GameManager.GAME_MODE_CUSTOM)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Gagal mengatur resolusi/FPS $pkg", e)
            false
        }
    }

    /**
     * Tulis ulang semua setelan tersimpan (saat app mulai). Game yang pernah diatur lalu
     * dikembalikan ke bawaan sudah di-STANDARD-kan saat diubah.
     */
    fun applyAll(ctx: Context, map: Map<String, GameTuning.Tuning>) {
        for ((pkg, t) in map) apply(ctx, pkg, t)
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.om.FabricatedOverlay
import android.content.om.IOverlayManager
import android.content.om.OverlayIdentifier
import android.content.om.OverlayInfo
import android.content.om.OverlayManager
import android.content.om.OverlayManagerTransaction
import android.content.pm.PackageManager
import android.content.res.Resources
import android.os.PatternMatcher
import android.os.Process
import android.os.ServiceManager
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import com.android.internal.graphics.cam.Cam
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import org.ingres.parts.logic.MonetPalette

/**
 * Palet Material You kustom untuk seluruh sistem, pengganti aplikasi palet tambahan: satu
 * fabricated overlay milik Ingres Parts di atas warna framework (android:color/system_*).
 *
 * SystemUI memasang ulang overlay warnanya (dan menaikkannya ke prioritas tertinggi) saat boot
 * dan saat wallpaper atau Warna Material berubah. [check] melihat urutan overlay setiap kali
 * overlay framework berubah dan menaikkan palet ini lagi bila tertimpa.
 */
object MonetColors {
    private const val TAG = "IngresParts"
    private const val OVERLAY = "ingres_monet"
    private const val TARGET = "android"
    private const val SYSTEMUI = "com.android.systemui"
    private const val BLACK_THEME = "com.android.system.theme.black"
    private const val COLORBLENDR = "com.drdisagree.colorblendr"
    private const val ACTION_OVERLAY_CHANGED = "android.intent.action.OVERLAY_CHANGED"
    private const val PERMISSION = "android.permission.CHANGE_OVERLAY_PACKAGES"

    /** Naikkan bila pemetaan warna di MonetPalette berubah: palet dipasang ulang saat app mulai. */
    private const val MAP_VERSION = 2
    private const val SETTLE_MS = 700L

    // Pengaman bila ada pihak lain yang terus menimpa: berhenti dulu, jangan saling rebut.
    private const val RETRY_WINDOW_MS = 60_000L
    private const val RETRY_MAX = 5

    private val executor = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "IngresMonet") }
    private var pending: ScheduledFuture<*>? = null
    private val raises = ArrayDeque<Long>()

    private enum class Place { MISSING, DISABLED, COVERED, TOP }

    fun isSupported(ctx: Context): Boolean =
        colorId("system_accent1_200_dark") != 0 && ctx.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Aplikasi ColorBlendr masih terpasang: keduanya menulis warna yang sama. */
    fun colorBlendrInstalled(ctx: Context): Boolean =
        try {
            ctx.packageManager.getApplicationInfo(COLORBLENDR, 0).enabled
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }

    /** Dipanggil sekali saat proses mulai. */
    fun start(ctx: Context, prefs: PartsPrefs) {
        if (!isSupported(ctx)) return
        ctx.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (prefs.monetEnabled) schedule(ctx, prefs)
                }
            },
            IntentFilter(ACTION_OVERLAY_CHANGED).apply {
                addDataScheme("package")
                addDataSchemeSpecificPart(TARGET, PatternMatcher.PATTERN_LITERAL)
            },
            Context.RECEIVER_NOT_EXPORTED,
        )
        applySaved(ctx, prefs)
    }

    /** Samakan dengan pilihan tersimpan (app mulai, sesudah pulihkan cadangan, sesudah boot). */
    fun applySaved(ctx: Context, prefs: PartsPrefs) {
        if (!isSupported(ctx)) return
        executor.execute { sync(ctx, prefs) }
    }

    fun set(ctx: Context, prefs: PartsPrefs, enabled: Boolean, config: MonetPalette.Config) {
        prefs.monetConfig = config
        prefs.monetEnabled = enabled
        executor.execute { if (enabled) apply(ctx, prefs) else remove(ctx, prefs) }
    }

    @Synchronized
    private fun schedule(ctx: Context, prefs: PartsPrefs) {
        pending?.cancel(false)
        pending = executor.schedule({ check(ctx, prefs) }, SETTLE_MS, TimeUnit.MILLISECONDS)
    }

    private fun sync(ctx: Context, prefs: PartsPrefs) {
        if (!prefs.monetEnabled) {
            if (place(ctx) != Place.MISSING) remove(ctx, prefs)
        } else if (prefs.monetApplied != fingerprint(prefs.monetConfig)) {
            apply(ctx, prefs)
        } else {
            check(ctx, prefs)
        }
    }

    private fun check(ctx: Context, prefs: PartsPrefs) {
        if (!prefs.monetEnabled) return
        when (place(ctx)) {
            Place.TOP -> {}
            // Dimatikan dari luar (cmd overlay disable): jangan dilawan, itu jalan darurat.
            Place.DISABLED -> {
                Log.w(TAG, "Palet kustom dimatikan dari luar")
                prefs.monetEnabled = false
            }
            Place.MISSING -> apply(ctx, prefs)
            Place.COVERED -> {
                val now = SystemClock.elapsedRealtime()
                while (raises.isNotEmpty() && now - raises.first() > RETRY_WINDOW_MS) raises.removeFirst()
                if (raises.size >= RETRY_MAX) {
                    Log.w(TAG, "Palet kustom terus ditimpa, berhenti dulu")
                    return
                }
                raises.addLast(now)
                // Templat neon tidak bergantung wallpaper: cukup dinaikkan lagi.
                if (prefs.monetConfig.source == MonetPalette.SOURCE_NEON) raise(ctx) else apply(ctx, prefs)
            }
        }
    }

    private fun id(ctx: Context) = OverlayIdentifier(ctx.packageName, OVERLAY)

    /** Urutan overlay framework: yang terakhir di daftar menang. */
    private fun place(ctx: Context): Place =
        try {
            val list = ctx.getSystemService(OverlayManager::class.java).getOverlayInfosForTarget(TARGET, Process.myUserHandle())
            val own = id(ctx)
            val at = list.indexOfFirst { it.overlayIdentifier == own }
            when {
                at < 0 -> Place.MISSING
                list[at].state == OverlayInfo.STATE_DISABLED -> Place.DISABLED
                // Idmap hilang atau rusak (mis. sesudah ROM diperbarui): pasang ulang.
                !list[at].isEnabled -> Place.MISSING
                list.drop(at + 1).any { it.isEnabled && (it.packageName == SYSTEMUI || it.packageName == BLACK_THEME) } -> Place.COVERED
                else -> Place.TOP
            }
        } catch (e: Exception) {
            Log.e(TAG, "Urutan overlay warna tidak terbaca", e)
            Place.TOP
        }

    private fun apply(ctx: Context, prefs: PartsPrefs) {
        try {
            val config = prefs.monetConfig
            val dark = dark(ctx, prefs, config)
            val light = light(config, dark)
            val overlay = FabricatedOverlay(OVERLAY, TARGET)
            overlay.setOwningPackage(ctx.packageName)
            var n = 0
            for ((name, color) in MonetPalette.roles(dark, light, config.black)) {
                // Nama yang tidak ada di versi Android ini dilewati.
                if (colorId(name) == 0) continue
                overlay.setResourceValue("$TARGET:color/$name", TypedValue.TYPE_INT_COLOR_ARGB8, color, null)
                n++
            }
            // Nama tanpa akhiran (system_neutral1_600) biasanya menunjuk ke pasangan di atas, tetapi
            // overlay lain bisa menimpanya langsung (tema hitam LineageOS/Lunaris): tulis juga, dengan
            // nilai sendiri untuk tema terang dan gelap.
            for (i in 0 until MonetPalette.SIZE) {
                val name = MonetPalette.shadeName(i)
                if (colorId(name) == 0) continue
                overlay.setResourceValue("$TARGET:color/$name", TypedValue.TYPE_INT_COLOR_ARGB8, light[i], null)
                overlay.setResourceValue("$TARGET:color/$name", TypedValue.TYPE_INT_COLOR_ARGB8, dark[i], "night")
                n++
            }
            disableLeftovers(ctx)
            // setEnabled juga menaikkan overlay ini ke prioritas tertinggi.
            commit(
                ctx,
                OverlayManagerTransaction.Builder()
                    .registerFabricatedOverlay(overlay)
                    .setEnabled(id(ctx), true, Process.myUserHandle().identifier),
            )
            prefs.monetApplied = fingerprint(config)
            Log.i(TAG, "Palet kustom dipasang ($n warna)")
        } catch (e: Exception) {
            Log.e(TAG, "Gagal memasang palet kustom", e)
        }
    }

    /**
     * ColorBlendr yang dicopot tanpa mematikan temanya meninggalkan overlay yang terus menyala dan
     * menimpa warna di sistem dan aplikasi. Matikan sisanya; selama aplikasinya masih terpasang
     * tidak disentuh (halaman palet memberi peringatan).
     */
    private fun disableLeftovers(ctx: Context) {
        if (colorBlendrInstalled(ctx)) return
        val user = Process.myUserHandle().identifier
        val all =
            try {
                IOverlayManager.Stub.asInterface(ServiceManager.getService(Context.OVERLAY_SERVICE)).getAllOverlays(user)
            } catch (e: Exception) {
                Log.w(TAG, "Daftar overlay tidak terbaca", e)
                return
            }
        for (list in all.values) {
            for (o in (list as? List<*>).orEmpty()) {
                val info = o as? OverlayInfo ?: continue
                if (!info.isEnabled || info.overlayName?.startsWith(COLORBLENDR) != true) continue
                try {
                    commit(ctx, OverlayManagerTransaction.Builder().setEnabled(info.overlayIdentifier, false, user))
                    Log.i(TAG, "Sisa ColorBlendr dimatikan: ${info.overlayName}")
                } catch (e: Exception) {
                    Log.w(TAG, "Sisa ColorBlendr tidak bisa dimatikan: ${info.overlayName}", e)
                }
            }
        }
    }

    private fun raise(ctx: Context) {
        try {
            commit(ctx, OverlayManagerTransaction.Builder().setEnabled(id(ctx), true, Process.myUserHandle().identifier))
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menaikkan palet kustom", e)
        }
    }

    private fun remove(ctx: Context, prefs: PartsPrefs) {
        try {
            commit(ctx, OverlayManagerTransaction.Builder().unregisterFabricatedOverlay(id(ctx)))
            prefs.monetApplied = ""
        } catch (e: Exception) {
            Log.e(TAG, "Gagal melepas palet kustom", e)
        }
    }

    private fun commit(ctx: Context, builder: OverlayManagerTransaction.Builder) {
        ctx.getSystemService(OverlayManager::class.java).commit(builder.build())
    }

    private fun fingerprint(c: MonetPalette.Config) = "$MAP_VERSION|${c.encode()}"

    private fun colorId(name: String): Int = Resources.getSystem().getIdentifier(name, "color", TARGET)

    // ---- Palet ----

    /** Palet tema gelap, yang tampil dan bisa diubah di halaman palet. */
    fun dark(ctx: Context, prefs: PartsPrefs, c: MonetPalette.Config): IntArray {
        if (c.source == MonetPalette.SOURCE_NEON) return MonetPalette.build(MonetPalette.neon(c.hue), c)
        val state = MaterialColor.read(ctx)
        return MonetPalette.build(tonal(state.color ?: wallpaperSeed(ctx, prefs), state.style), c)
    }

    /** Teks neon tidak terbaca di latar putih: tema terang memakai palet biasa serona. */
    private fun light(c: MonetPalette.Config, dark: IntArray): IntArray {
        if (c.source != MonetPalette.SOURCE_NEON) return dark
        val style = if (c.hue < 0) "MONOCHROMATIC" else MaterialColor.STYLE_TONAL_SPOT
        return MonetPalette.build(tonal(MonetPalette.hueColor(c.hue), style), c.withoutCustom())
    }

    /** Warna utama wallpaper; saat boot bisa belum ada, pakai yang terakhir diketahui. */
    private fun wallpaperSeed(ctx: Context, prefs: PartsPrefs): Int {
        val now =
            try {
                ctx.getSystemService(WallpaperManager::class.java)?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
            } catch (e: Exception) {
                Log.w(TAG, "Warna wallpaper tidak terbaca", e)
                null
            }
        if (now != null) prefs.monetSeed = now
        return now ?: prefs.monetSeed
    }

    /** 65 warna dari satu warna benih: tiap kelompok = rona (geser dari benih) dan kejenuhan. */
    @Synchronized
    private fun tonal(seed: Int, style: String): IntArray {
        val key = "$seed|$style"
        tonalCache?.let { if (it.first == key) return it.second }
        return compute(seed, style).also { tonalCache = key to it }
    }

    private var tonalCache: Pair<String, IntArray>? = null

    private fun compute(seed: Int, style: String): IntArray {
        val cam = Cam.fromInt(seed)
        // (geser rona, kejenuhan) untuk aksen 1-3 dan netral 1-2.
        val g =
            when (style) {
                "VIBRANT" -> floatArrayOf(0f, 130f, 12f, 24f, 24f, 32f, 0f, 10f, 0f, 12f)
                "EXPRESSIVE" -> floatArrayOf(240f, 40f, 45f, 24f, 120f, 32f, 15f, 8f, 15f, 12f)
                "SPRITZ" -> floatArrayOf(0f, 12f, 0f, 8f, 0f, 16f, 0f, 2f, 0f, 2f)
                "RAINBOW" -> floatArrayOf(0f, 48f, 0f, 16f, 60f, 24f, 0f, 0f, 0f, 0f)
                "FRUIT_SALAD" -> floatArrayOf(-50f, 48f, -50f, 36f, 0f, 36f, 0f, 10f, 0f, 16f)
                "MONOCHROMATIC" -> FloatArray(10)
                else -> floatArrayOf(0f, 36f, 0f, 16f, 60f, 24f, 0f, 6f, 0f, 8f)
            }
        // Benih abu-abu tidak punya rona: jangan dipaksa berwarna.
        val gray = cam.chroma < 4f
        return IntArray(MonetPalette.SIZE) { i ->
            val group = i / MonetPalette.TONES.size
            val hue = (cam.hue + g[group * 2] + 360f) % 360f
            Cam.getInt(hue, if (gray) 0f else g[group * 2 + 1], 100f - MonetPalette.TONES[i % MonetPalette.TONES.size] / 10f)
        }
    }
}

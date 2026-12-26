/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.ingres.parts.logic.BypassGuard
import org.ingres.parts.logic.GlassStyle
import org.ingres.parts.logic.GlowStyle
import org.ingres.parts.logic.PhotoBlur
import org.ingres.parts.logic.Readings
import org.ingres.parts.logic.ThermalProfile
import org.ingres.parts.logic.ToolboxPosition

/**
 * Game Toolbox: tab tipis di tepi layar selama game di daftar terbuka. Bisa digeser ke mana saja
 * lalu menempel ke tepi kiri/kanan terdekat (posisi disimpan). Diketuk = panel gaya HyperOS
 * (Game Turbo): game dan lama main, statistik FPS/suhu/baterai, pilihan performa (thermal), dan
 * kisi ubin bulat: kunci gestur, pop-up, kecerahan, overlay FPS, crosshair + posisinya, sentuhan
 * 480 Hz, resolusi, batas FPS, bersihkan RAM, screenshot. Panelnya kaca buram yang serasi dengan
 * tampilan Kaca Ingres Parts (bisa dimatikan). Semua pintasan mengubah setelan Mode game yang sama, jadi
 * tersimpan untuk game berikutnya. Dipanggil di thread utama.
 */
class GameToolbox(ctx: Context, private val controller: PartsController) {
    private val ctx = ContextThemeWrapper(ctx, android.R.style.Theme_DeviceDefault)
    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val prefs get() = controller.prefs
    private var handle: View? = null
    private var handleLp: WindowManager.LayoutParams? = null
    private var bar: View? = null

    /** Gaya tab yang sedang tampil; berubah di setelan = tab dibuat ulang. */
    private var look: GlowStyle? = null
    private var panel: LinearLayout? = null
    private var panelRoot: View? = null

    // Gaya panel (Tampilan Ingres Parts -> Panel kaca) dibaca saat tab dan panel dibuka.
    private var glass = true
    private var accent = GameBanner.ACCENT
    private var onAccent = GameBanner.ON_ACCENT

    /** Aksen hijau, atau warna foto latar bila Ingres Parts juga memakainya. */
    private fun loadLook() {
        glass = prefs.toolboxGlass
        val photo = prefs.uiPhotoAccent
        val fromPhoto = glass && photo != 0 && prefs.uiAccentPhoto && prefs.uiGlass.style == GlassStyle.PHOTO
        accent = if (fromPhoto) photo else GameBanner.ACCENT
        onAccent = if (fromPhoto) PhotoBlur.onAccent(photo) else GameBanner.ON_ACCENT
    }

    private fun tint(color: Int, alpha: Int) = (alpha shl 24) or (color and 0xFFFFFF)

    fun show() {
        val style = prefs.glow
        if (handle != null) {
            if (panel != null || !tabChanged(look, style)) return
            hide()
        }
        look = style
        loadLook()
        val b =
            if (style.toolbox) {
                EdgeGlowView(ctx).apply {
                    color = style.color
                    strength = style.alpha / 100f
                    level = GLOW_IDLE
                }
            } else {
                View(ctx).apply {
                    background =
                        GradientDrawable().apply {
                            cornerRadius = dp(3).toFloat()
                            setColor(tint(accent, 0xCC))
                        }
                }
            }
        val touch =
            object : FrameLayout(ctx) {
                // Layar diputar: hitung ulang tinggi dari permil yang tersimpan.
                override fun onConfigurationChanged(newConfig: Configuration?) {
                    super.onConfigurationChanged(newConfig)
                    post { place() }
                }
            }.apply {
                if (style.toolbox) addView(b)
                else addView(b, FrameLayout.LayoutParams(dp(5), dp(64), barGravity()))
                setOnClickListener { if (panel == null) showPanel() else hidePanel() }
                setOnTouchListener(DragListener())
                contentDescription = ctx.getString(R.string.toolbox_title)
            }
        val lp =
            if (style.toolbox) overlayParams(dp(GlowStyle.DEPTH_DP), dp(style.toolboxLength())) else overlayParams(dp(22), dp(72))
        applyPlacement(lp)
        (b as? EdgeGlowView)?.edge = glowEdge()
        try {
            wm.addView(touch, lp)
            handle = touch
            handleLp = lp
            bar = b
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menampilkan Game Toolbox", e)
        }
    }

    /** Hanya yang terlihat di tab; setelan cahaya tombol bahu tidak ikut. */
    private fun tabChanged(a: GlowStyle?, b: GlowStyle) =
        a == null || a.toolbox != b.toolbox || (b.toolbox && (a.color != b.color || a.length != b.length || a.alpha != b.alpha))

    private fun glowEdge() = if (startSide()) GlowStyle.LEFT else GlowStyle.RIGHT

    /** Tab bercahaya: terang penuh selama disentuh. */
    private fun glow(on: Boolean) {
        (bar as? EdgeGlowView)?.animateTo(if (on) 1f else GLOW_IDLE, if (on) 110L else 320L)
    }

    private fun startSide() = prefs.toolboxSide == ToolboxPosition.START

    private fun barGravity() = (if (startSide()) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL

    private fun screenSize(): Pair<Int, Int> {
        val b = wm.maximumWindowMetrics.bounds
        return b.width() to b.height()
    }

    /** Tab menempel di tepi tersimpan, tinggi dari permil. */
    private fun applyPlacement(lp: WindowManager.LayoutParams) {
        val (_, h) = screenSize()
        lp.gravity = (if (startSide()) Gravity.START else Gravity.END) or Gravity.TOP
        lp.x = 0
        lp.y = ToolboxPosition.toY(prefs.toolboxPos, h, lp.height)
    }

    private fun place() {
        val v = handle ?: return
        val lp = handleLp ?: return
        applyPlacement(lp)
        val b = bar
        val blp = b?.layoutParams as? FrameLayout.LayoutParams
        if (b is EdgeGlowView) {
            b.edge = glowEdge()
        } else if (b != null && blp != null) {
            blp.gravity = barGravity()
            b.layoutParams = blp
        }
        update(v, lp)
    }

    private fun update(v: View, lp: WindowManager.LayoutParams) {
        try {
            wm.updateViewLayout(v, lp)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal memindah Game Toolbox", e)
        }
    }

    /** Ketuk = buka/tutup panel; geser = pindah tab, dilepas = menempel ke tepi terdekat. */
    private inner class DragListener : View.OnTouchListener {
        private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false

        override fun onTouch(v: View, ev: MotionEvent): Boolean {
            val lp = handleLp ?: return false
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    glow(true)
                    downX = ev.rawX
                    downY = ev.rawY
                    dragging = false
                    val loc = IntArray(2)
                    v.getLocationOnScreen(loc)
                    startX = loc[0]
                    startY = loc[1]
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!dragging && ToolboxPosition.isDrag(dx, dy, slop)) {
                        dragging = true
                        hidePanel()
                    }
                    if (dragging) {
                        lp.gravity = Gravity.START or Gravity.TOP
                        lp.x = startX + dx.toInt()
                        lp.y = startY + dy.toInt()
                        update(v, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    glow(false)
                    if (dragging) {
                        val (w, h) = screenSize()
                        prefs.toolboxSide = ToolboxPosition.sideFor(lp.x + v.width / 2, w)
                        prefs.toolboxPos = ToolboxPosition.toPermille(lp.y, h, v.height)
                        place()
                    } else {
                        v.performClick()
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    glow(false)
                    if (dragging) place()
                }
            }
            return true
        }
    }

    fun hide() {
        hidePanel()
        val v = handle ?: return
        remove(v)
        handle = null
        handleLp = null
        bar = null
    }

    private fun showPanel() {
        loadLook()
        val p =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(14), dp(14), dp(12))
                background = plainPanel()
            }
        fill(p)
        val scroll =
            ScrollView(ctx).apply {
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                addView(p)
                // Sentuhan di luar panel (ke game) menutup panel.
                setOnTouchListener { _, ev ->
                    if (ev.action == MotionEvent.ACTION_OUTSIDE) hidePanel()
                    false
                }
            }
        val (_, h) = screenSize()
        val lp =
            overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
                flags = flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                gravity = (if (startSide()) Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
                x = dp(26)
            }
        // Panel tidak lebih tinggi dari 92% layar (lanskap); sisanya digulir.
        val maxH = (h * 0.92f).toInt()
        p.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        if (p.measuredHeight > maxH) lp.height = maxH
        try {
            wm.addView(scroll, lp)
            panel = p
            panelRoot = scroll
            p.alpha = 0f
            p.translationX = (if (startSide()) -dp(24) else dp(24)).toFloat()
            p.animate().alpha(1f).translationX(0f).setDuration(180L).start()
            // Latar buram seperti HyperOS bila blur lintas jendela aktif; selain itu latar gelap biasa.
            p.post { applyBlur(p) }
            main.postDelayed(statsTick, STATS_MS)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuka panel Game Toolbox", e)
        }
    }

    private fun hidePanel() {
        main.removeCallbacks(statsTick)
        val root = panelRoot ?: return
        remove(root)
        panel = null
        panelRoot = null
        stats = null
    }

    private fun refresh() {
        val p = panel ?: return
        p.removeAllViews()
        fill(p)
    }

    private val statsTick =
        object : Runnable {
            override fun run() {
                updateStats()
                if (panel != null) main.postDelayed(this, STATS_MS)
            }
        }

    /** Panel tanpa blur (blur lintas jendela mati atau tidak didukung ROM). */
    private fun plainPanel(): Drawable =
        if (glass) GlassEdge(dp(PANEL_R).toFloat(), GLASS_NO_BLUR, dp(1).toFloat())
        else
            GradientDrawable().apply {
                cornerRadius = dp(PANEL_R).toFloat()
                setColor(GameBanner.PANEL)
                setStroke(dp(1), GameBanner.STROKE)
            }

    private var blurred = false

    private fun applyBlur(p: View) {
        blurred = false
        try {
            if (!wm.isCrossWindowBlurEnabled) return
            val blur = p.viewRootImpl?.createBackgroundBlurDrawable() ?: return
            blur.setBlurRadius(dp(if (glass) 24 else 36))
            blur.setCornerRadius(dp(PANEL_R).toFloat())
            blur.setColor(if (glass) GLASS_TINT else BLUR_TINT)
            val edge =
                if (glass) {
                    GlassEdge(dp(PANEL_R).toFloat(), Color.TRANSPARENT, dp(1).toFloat())
                } else {
                    GradientDrawable().apply {
                        cornerRadius = dp(PANEL_R).toFloat()
                        setColor(Color.TRANSPARENT)
                        setStroke(dp(1), GameBanner.STROKE)
                    }
                }
            p.background = LayerDrawable(arrayOf(blur, edge))
            blurred = true
        } catch (e: Throwable) {
            p.background = plainPanel()
        }
    }

    /** Kotak atau lingkaran yang tidak aktif di dalam panel. */
    private fun inner(radius: Int): Drawable =
        if (glass) GlassEdge(dp(radius).toFloat(), GLASS_TILE, dp(1) * 0.75f, sheen = false)
        else GradientDrawable().apply { cornerRadius = dp(radius).toFloat(); setColor(TILE_OFF) }

    private fun solid(radius: Int, color: Int): Drawable =
        GradientDrawable().apply { cornerRadius = dp(radius).toFloat(); setColor(color) }

    /** Bayangan tipis supaya tulisan tetap jelas di atas game yang terang. */
    private fun TextView.onGlass() {
        if (glass) setShadowLayer(dp(2).toFloat(), 0f, 0f, 0x99000000.toInt())
    }

    /**
     * Isi panel: judul game + lama main, statistik, pilihan performa (thermal), kisi alat. Tegak =
     * satu kolom; lanskap = dua kolom (info kiri, alat kanan) supaya muat tanpa digulir.
     */
    private fun fill(p: LinearLayout) {
        val landscape = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val wrap = LinearLayout.LayoutParams.WRAP_CONTENT
        val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        info.addView(header())
        info.addView(statsGrid(if (landscape) 2 else 4), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, wrap).apply { topMargin = dp(12) })
        updateStats()
        info.addView(sectionLabel(R.string.toolbox_perf))
        info.addView(thermalChips())
        val tools = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        tools.addView(sectionLabel(R.string.toolbox_tools))
        var row: LinearLayout? = null
        toolTiles().forEachIndexed { i, t ->
            if (i % TOOL_COLS == 0) {
                row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                tools.addView(row, LinearLayout.LayoutParams(wrap, wrap).apply { topMargin = dp(2) })
            }
            row?.addView(t, LinearLayout.LayoutParams(dp(TILE_W), wrap))
        }
        if (landscape) {
            p.orientation = LinearLayout.HORIZONTAL
            p.addView(info, LinearLayout.LayoutParams(dp(INFO_W), wrap))
            p.addView(tools, LinearLayout.LayoutParams(wrap, wrap).apply { marginStart = dp(16) })
        } else {
            p.orientation = LinearLayout.VERTICAL
            p.addView(info, LinearLayout.LayoutParams(dp(TILE_W * TOOL_COLS), wrap))
            p.addView(tools, LinearLayout.LayoutParams(wrap, wrap))
        }
    }

    /** Ubin alat; overlay, crosshair, sentuhan, dan thermal mengikuti profil game ini bila ada. */
    private fun toolTiles(): List<View> {
        val prefs = controller.prefs
        val tiles = ArrayList<View>()
        tiles += tile(R.drawable.ic_tb_lock, R.string.toolbox_gesture_lock, controller.gestureLocked, null) {
            val on = !controller.gestureLocked
            controller.setGestureLock(on)
            if (on) Toast.makeText(ctx, R.string.toolbox_gesture_locked, Toast.LENGTH_LONG).show()
            refresh()
        }
        tiles += tile(R.drawable.ic_tb_popup, R.string.toolbox_tile_popup, prefs.gameHideHeadsUp, null) {
            prefs.gameHideHeadsUp = !prefs.gameHideHeadsUp
            changed()
        }
        tiles += tile(R.drawable.ic_tb_brightness, R.string.toolbox_tile_brightness, prefs.gameLockBrightness, null) {
            prefs.gameLockBrightness = !prefs.gameLockBrightness
            changed()
        }
        tiles += tile(R.drawable.ic_tb_fps_overlay, R.string.toolbox_overlay, controller.gameOverlayOn, null) {
            controller.toggleGameOverlay()
            refresh()
        }
        tiles += tile(R.drawable.ic_tb_crosshair, R.string.toolbox_crosshair, controller.gameCrosshairOn, null) {
            controller.toggleGameCrosshair()
            refresh()
        }
        tiles += tile(R.drawable.ic_tb_move, R.string.toolbox_tile_move, false, null, enabled = controller.gameCrosshairOn) {
            hidePanel()
            if (controller.startCrosshairAdjust()) {
                Toast.makeText(ctx, R.string.toolbox_crosshair_move_hint, Toast.LENGTH_LONG).show()
            }
        }
        tiles += tile(R.drawable.ic_tb_touch, R.string.toolbox_tile_touch, controller.gameTouchOn, null) {
            controller.toggleGameTouch()
            refresh()
        }
        // Bypass cas: sakelar utama Bypass charging (sama dengan halaman Baterai dan tombol cepat dasbor).
        tiles += tile(R.drawable.ic_qt_bypass, R.string.toolbox_tile_bypass, prefs.bypassEnabled, bypassLabel()) {
            prefs.bypassEnabled = !prefs.bypassEnabled
            val msg = if (prefs.bypassEnabled) R.string.toolbox_bypass_toast_on else R.string.toolbox_bypass_toast_off
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            changed()
            // Penjaga bypass mengukur arus beberapa detik dulu (dicek -> aktif): perbarui statusnya.
            main.postDelayed({ if (panel != null) refresh() }, BYPASS_REFRESH_MS)
        }
        val tuning = controller.gameTuning
        val supported = controller.gameTuningSupported
        tiles += tile(R.drawable.ic_tb_resolution, R.string.toolbox_tile_res, tuning.res != 100, "${tuning.res}%", enabled = supported) {
            if (controller.cycleGameRes()) {
                Toast.makeText(ctx, ctx.getString(R.string.toolbox_res_restart, controller.gameTuning.res), Toast.LENGTH_LONG).show()
            }
            refresh()
        }
        tiles += tile(R.drawable.ic_tb_fps_cap, R.string.toolbox_tile_fps, tuning.fps != 0, fpsLabel(tuning.fps), enabled = supported) {
            controller.cycleGameFps()
            refresh()
        }
        tiles += tile(R.drawable.ic_tb_clean, R.string.toolbox_tile_clean, false, null) { cleanRam() }
        tiles += tile(R.drawable.ic_tb_screenshot, R.string.toolbox_screenshot, false, null) { screenshot() }
        return tiles
    }

    /** Status bypass di bawah ubinnya; null bila bypass (juga bypass karena panas) tidak dipakai. */
    private fun bypassLabel(): String? {
        if (!controller.prefs.bypassEnabled && !controller.hotBypassActive) return null
        if (!controller.plugged) return ctx.getString(R.string.toolbox_bypass_no_charger)
        return ctx.getString(
            when (controller.bypassGuard.state()) {
                BypassGuard.ACTIVE -> if (controller.hotBypassActive) R.string.toolbox_bypass_hot else R.string.toolbox_bypass_on
                BypassGuard.CHECKING -> R.string.toolbox_bypass_checking
                BypassGuard.NO_EFFECT, BypassGuard.WEAK_CHARGER -> R.string.toolbox_bypass_no_effect
                BypassGuard.LOW_BATTERY -> R.string.toolbox_bypass_low
                else -> R.string.toolbox_bypass_wait
            },
        )
    }

    private fun changed() {
        controller.applyAll()
        refresh()
    }

    /** Ikon game, nama, dan lama main. */
    private fun header(): View {
        val pkg = controller.gamePackage
        val pm = ctx.packageManager
        val r =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
        val icon =
            ImageView(ctx).apply {
                val d =
                    try {
                        if (pkg != null) pm.getApplicationIcon(pkg) else null
                    } catch (e: Exception) {
                        null
                    }
                if (d != null) setImageDrawable(d) else {
                    setImageResource(R.drawable.ic_tb_game)
                    setColorFilter(accent)
                }
                clipToOutline = true
                outlineProvider =
                    object : android.view.ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: android.graphics.Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                        }
                    }
            }
        r.addView(icon, LinearLayout.LayoutParams(dp(34), dp(34)))
        val label =
            try {
                if (pkg != null) pm.getApplicationLabel(pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))).toString()
                else ctx.getString(R.string.toolbox_title)
            } catch (e: Exception) {
                ctx.getString(R.string.toolbox_title)
            }
        r.addView(
            TextView(ctx).apply {
                text = label
                setTextColor(GameBanner.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                onGlass()
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(dp(10), 0, dp(10), 0)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        r.addView(
            TextView(ctx).apply {
                text = playedLabel()
                setTextColor(accent)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                onGlass()
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = solid(12, tint(accent, 0x26))
            },
        )
        return r
    }

    private fun playedLabel(): String {
        val start = controller.gameStartedAt
        val min = if (start == 0L) 0L else (SystemClock.elapsedRealtime() - start) / 60_000L
        return if (min >= 60) ctx.getString(R.string.toolbox_played_hm, min / 60, min % 60)
        else ctx.getString(R.string.toolbox_played_m, min)
    }

    private class Stats(val fps: TextView, val cpu: TextView, val temp: TextView, val level: TextView)

    private var stats: Stats? = null

    /** FPS, suhu CPU, suhu baterai, dan persen baterai (angka besar, keterangan kecil), [cols] kolom. */
    private fun statsGrid(cols: Int): View {
        val box =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(6), dp(8), dp(6), dp(8))
                background = inner(18)
            }
        var row: LinearLayout? = null
        var n = 0
        fun cell(label: Int): TextView {
            if (n % cols == 0) {
                row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                box.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            }
            n++
            val c = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(2), 0, dp(2)) }
            val v =
                TextView(ctx).apply {
                    setTextColor(GameBanner.TEXT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    onGlass()
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
            c.addView(v)
            c.addView(
                TextView(ctx).apply {
                    text = ctx.getString(label)
                    setTextColor(subtext())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    onGlass()
                },
            )
            row?.addView(c, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            return v
        }
        stats = Stats(cell(R.string.toolbox_stat_fps), cell(R.string.toolbox_stat_cpu), cell(R.string.toolbox_stat_temp), cell(R.string.toolbox_stat_level))
        return box
    }

    private fun subtext() = if (glass) 0xD9FFFFFF.toInt() else GameBanner.SUBTEXT

    private fun updateStats() {
        val s = stats ?: return
        s.fps.text = Readings.formatFps(Readings.parseFps(SysNodes.read(SysNodes.NODE_FPS)))
        s.cpu.text = Readings.formatTemp(controller.cpuTemp())
        s.temp.text = Readings.formatTemp(controller.batteryTemp)
        s.level.text = if (controller.batteryLevel < 0) "-" else "${controller.batteryLevel}%"
    }

    private fun sectionLabel(res: Int) =
        TextView(ctx).apply {
            text = ctx.getString(res)
            setTextColor(subtext())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            onGlass()
            setPadding(dp(4), dp(14), 0, dp(6))
        }

    /** Pilihan thermal seperti mode performa HyperOS: kapsul, yang aktif hijau. */
    private fun thermalChips(): View {
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val current = controller.gameThermalKey
        val keys = listOf(ThermalProfile.KEY_FOLLOW) + ThermalProfile.values().map { it.key }
        for (key in keys) {
            val on = key == current
            row.addView(
                TextView(ctx).apply {
                    text = if (key == ThermalProfile.KEY_FOLLOW) ctx.getString(R.string.toolbox_perf_follow) else thermalLabel(key)
                    setTextColor(if (on) onAccent else GameBanner.TEXT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    if (on) typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else onGlass()
                    setPadding(dp(14), dp(8), dp(14), dp(8))
                    background = if (on) solid(18, accent) else inner(18)
                    isClickable = true
                    setOnClickListener {
                        controller.setGameThermal(key)
                        refresh()
                    }
                },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) },
            )
        }
        return HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(row)
        }
    }

    /**
     * Ubin bulat gaya HyperOS: lingkaran ikon (aktif = hijau, ikon gelap), nama di bawah, dan nilai
     * kecil (mis. 80%) bila ada. Ubin nonaktif dibuat redup dan tidak bisa diketuk.
     */
    private fun tile(icon: Int, label: Int, active: Boolean, value: String?, enabled: Boolean = true, onClick: () -> Unit): View {
        val t =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(6), 0, dp(6))
                alpha = if (enabled) 1f else 0.38f
                isClickable = true
                setOnClickListener {
                    if (enabled) onClick() else Toast.makeText(ctx, disabledHint(icon), Toast.LENGTH_SHORT).show()
                }
            }
        val circle =
            FrameLayout(ctx).apply {
                background = if (active) solid(CIRCLE / 2, accent) else inner(CIRCLE / 2)
                val tv = TypedValue()
                if (ctx.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)) {
                    foreground = ctx.getDrawable(tv.resourceId)
                }
            }
        circle.addView(
            ImageView(ctx).apply {
                setImageResource(icon)
                setColorFilter(if (active) onAccent else GameBanner.TEXT)
            },
            FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER),
        )
        t.addView(circle, LinearLayout.LayoutParams(dp(CIRCLE), dp(CIRCLE)))
        t.addView(
            TextView(ctx).apply {
                text = ctx.getString(label)
                setTextColor(GameBanner.TEXT)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                onGlass()
                gravity = Gravity.CENTER
                maxLines = 2
                setPadding(dp(2), dp(5), dp(2), 0)
            },
        )
        if (value != null) {
            t.addView(
                TextView(ctx).apply {
                    text = value
                    setTextColor(accent)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                    onGlass()
                    gravity = Gravity.CENTER
                },
            )
        }
        return t
    }

    private fun disabledHint(icon: Int): Int =
        if (icon == R.drawable.ic_tb_move) R.string.toolbox_move_needs_crosshair else R.string.toolbox_not_game

    private fun fpsLabel(fps: Int): String = if (fps == 0) ctx.getString(R.string.tuning_fps_default) else fps.toString()

    private fun cleanRam() {
        val keep = controller.topPackage
        Toast.makeText(ctx, R.string.toolbox_cleaning, Toast.LENGTH_SHORT).show()
        Thread {
            val mb = try { RamCleaner.clean(ctx, keep) } catch (e: Exception) { 0L }
            main.post { Toast.makeText(ctx, ctx.getString(R.string.toolbox_cleaned, mb), Toast.LENGTH_SHORT).show() }
        }.start()
    }

    private fun screenshot() {
        hidePanel()
        main.postDelayed({
            val svc = IngresAccessibilityService.instance
            if (svc == null || !svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)) {
                Toast.makeText(ctx, R.string.toolbox_screenshot_failed, Toast.LENGTH_SHORT).show()
            }
        }, 400)
    }

    private fun thermalLabel(key: String): String {
        val p = ThermalProfile.fromKeyOrNull(key) ?: return ctx.getString(R.string.toolbox_thermal_follow)
        return ctx.getString(
            when (p) {
                ThermalProfile.HEMAT -> R.string.thermal_hemat
                ThermalProfile.HARIAN -> R.string.thermal_harian
                ThermalProfile.SEIMBANG -> R.string.thermal_seimbang
                ThermalProfile.GAMING -> R.string.thermal_gaming
                ThermalProfile.PERFORMA -> R.string.thermal_performa
            },
        )
    }

    private fun overlayParams(w: Int, h: Int) =
        WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = "IngresPartsToolbox"
            trusted()
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

    private fun remove(v: View) {
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup Game Toolbox", e)
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    private companion object {
        const val TAG = "IngresParts"
        const val STATS_MS = 1000L
        /** Terang tab bercahaya saat tidak disentuh. */
        const val GLOW_IDLE = 0.72f
        /** Jeda sebelum status bypass diperbarui setelah ubinnya diketuk. */
        const val BYPASS_REFRESH_MS = 6000L
        /** Lebar satu ubin (dp) dan jumlah kolom ubin alat. */
        const val TILE_W = 72
        const val TOOL_COLS = 4
        /** Lebar kolom info (judul, statistik, performa) saat lanskap (dp). */
        const val INFO_W = 216
        /** Lingkaran/kotak nonaktif: putih tipis di atas panel gelap. */
        const val TILE_OFF = 0x24FFFFFF
        /** Warna di atas blur (gelap transparan seperti panel HyperOS). */
        const val BLUR_TINT = 0x9915181A.toInt()
        /** Panel kaca: gelap secukupnya di atas blur supaya game di belakangnya tetap tampak. */
        const val GLASS_TINT = 0x730C1210
        /** Panel kaca tanpa blur: lebih pekat supaya tulisan tidak bercampur dengan game. */
        const val GLASS_NO_BLUR = 0xD9101614.toInt()
        const val GLASS_TILE = 0x1FFFFFFF
        const val PANEL_R = 28
        /** Garis tengah lingkaran ikon (dp). */
        const val CIRCLE = 46
    }
}

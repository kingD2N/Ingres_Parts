/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors
import org.ingres.parts.logic.BubbleEdgeStyle
import org.ingres.parts.logic.ToolboxPosition

/**
 * Panel kaca berisi aplikasi (yang terakhir dipakai di depan, tanpa launcher yang sedang dipakai);
 * diketuk = dibuka sebagai gelembung.
 * Dibuka dari garis tepi [BubbleEdge]. Dipanggil di thread utama.
 */
internal class BubblePanel(private val ctx: Context, private val prefs: PartsPrefs) {
    private class App(val pkg: String, val label: String, val info: ApplicationInfo) {
        @Volatile var icon: Drawable? = null
    }

    private val wm = ctx.getSystemService(WindowManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "IngresBubblePanel").apply { isDaemon = true } }
    private val adapter = Apps()
    private var root: View? = null

    fun show(side: String) {
        if (root != null) return
        val glass = prefs.toolboxGlass
        val pad = dp(14)
        val p =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(pad, pad, pad, dp(6))
                background = GlassEdge(dp(PANEL_R).toFloat(), SOLID, dp(1).toFloat())
                setOnTouchListener { _, ev ->
                    if (ev.action == MotionEvent.ACTION_OUTSIDE) hide()
                    false
                }
            }
        p.addView(text(R.string.bubble_panel_title, 16f, GameBanner.TEXT))
        p.addView(text(R.string.bubble_panel_hint, 12f, HINT).apply { setPadding(0, dp(2), 0, dp(8)) })
        val screen = wm.maximumWindowMetrics.bounds
        p.addView(
            GridView(ctx).apply {
                numColumns = COLS
                adapter = this@BubblePanel.adapter
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                isVerticalFadingEdgeEnabled = true
                setFadingEdgeLength(dp(20))
                setOnItemClickListener { _, _, i, _ -> open(this@BubblePanel.adapter.getItem(i)) }
            },
            LinearLayout.LayoutParams(dp(CELL_W * COLS), minOf(dp(GRID_H), (screen.height() * 0.62f).toInt())),
        )
        val lp =
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT,
            ).apply {
                title = "IngresPartsBubblePanel"
                trusted()
                gravity = (if (side == ToolboxPosition.START) Gravity.LEFT else Gravity.RIGHT) or Gravity.CENTER_VERTICAL
                x = dp(12)
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        try {
            wm.addView(p, lp)
            root = p
            p.alpha = 0f
            p.translationX = (if (side == ToolboxPosition.START) -dp(24) else dp(24)).toFloat()
            p.animate().alpha(1f).translationX(0f).setDuration(180L).start()
            if (glass) p.post { blur(p) }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuka panel gelembung", e)
            return
        }
        // Daftar terakhir langsung tampil, lalu diganti yang terbaru.
        worker.execute {
            val list = try { load() } catch (e: Exception) { Log.e(TAG, "Gagal membaca daftar aplikasi", e); return@execute }
            main.post { adapter.set(list) }
        }
    }

    fun hide() {
        val v = root ?: return
        root = null
        try {
            wm.removeViewImmediate(v)
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menutup panel gelembung", e)
        }
    }

    private fun open(app: App) {
        hide()
        BubbleLink.send(ctx, app.pkg) { code ->
            if (code != BubbleEdgeStyle.RESULT_OK) Toast.makeText(ctx, R.string.bubble_failed, Toast.LENGTH_SHORT).show()
        }
    }

    /** Aplikasi peluncur: yang dipakai 7 hari terakhir (terbaru dulu), sisanya menurut abjad. */
    private fun load(): List<App> {
        val pm = ctx.packageManager
        val used = HashMap<String, Long>()
        try {
            val now = System.currentTimeMillis()
            ctx.getSystemService(UsageStatsManager::class.java)
                ?.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - WEEK_MS, now)
                ?.forEach { if (it.totalTimeInForeground > 0) used[it.packageName] = maxOf(used[it.packageName] ?: 0L, it.lastTimeUsed) }
        } catch (e: Exception) {
            Log.w(TAG, "Pemakaian aplikasi tidak terbaca, daftar diurutkan menurut abjad", e)
        }
        // Layar utama tidak ada gunanya di gelembung, padahal selalu yang terakhir dipakai.
        val home =
            pm.resolveActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )?.activityInfo?.packageName
        val old = adapter.icons()
        return pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
            PackageManager.ResolveInfoFlags.of(0L),
        )
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != ctx.packageName && it.packageName != home }
            .map { ai -> App(ai.packageName, ai.loadLabel(pm).toString(), ai).also { it.icon = old[ai.packageName] } }
            .sortedWith(compareByDescending<App> { used[it.pkg] ?: 0L }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    private inner class Apps : BaseAdapter() {
        private var list: List<App> = emptyList()

        fun set(l: List<App>) {
            list = l
            notifyDataSetChanged()
        }

        fun icons(): Map<String, Drawable> = list.mapNotNull { a -> a.icon?.let { a.pkg to it } }.toMap()

        override fun getCount() = list.size

        override fun getItem(i: Int) = list[i]

        override fun getItemId(i: Int) = i.toLong()

        override fun getView(i: Int, old: View?, parent: ViewGroup): View {
            val app = list[i]
            val cell = old as? LinearLayout ?: cell()
            val image = cell.getChildAt(0) as ImageView
            (cell.getChildAt(1) as TextView).text = app.label
            cell.tag = app
            image.setImageDrawable(app.icon)
            if (app.icon == null) {
                worker.execute {
                    val icon = app.icon ?: try { app.info.loadIcon(ctx.packageManager) } catch (e: Exception) { null }
                    app.icon = icon
                    main.post { if (cell.tag === app) image.setImageDrawable(icon) }
                }
            }
            return cell
        }

        private fun cell() =
            LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(8), dp(4), dp(8))
                addView(ImageView(ctx), LinearLayout.LayoutParams(dp(46), dp(46)))
                addView(
                    TextView(ctx).apply {
                        setTextColor(GameBanner.TEXT)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        setShadowLayer(dp(2).toFloat(), 0f, 0f, SHADOW)
                        gravity = Gravity.CENTER_HORIZONTAL
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(5), 0, 0)
                    },
                )
            }
    }

    private fun text(id: Int, size: Float, color: Int) =
        TextView(ctx).apply {
            setText(id)
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            setShadowLayer(dp(2).toFloat(), 0f, 0f, SHADOW)
            maxWidth = dp(CELL_W * COLS)
        }

    /** Kaca buram bila blur lintas jendela aktif di ROM ini; selain itu latar gelap biasa. */
    private fun blur(p: View) {
        try {
            if (!wm.isCrossWindowBlurEnabled) return
            val b = p.viewRootImpl?.createBackgroundBlurDrawable() ?: return
            b.setBlurRadius(dp(24))
            b.setCornerRadius(dp(PANEL_R).toFloat())
            b.setColor(TINT)
            p.background = LayerDrawable(arrayOf(b, GlassEdge(dp(PANEL_R).toFloat(), Color.TRANSPARENT, dp(1).toFloat())))
        } catch (e: Throwable) {
            Log.w(TAG, "Panel gelembung tanpa blur", e)
        }
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()

    private companion object {
        const val TAG = "IngresParts"
        const val COLS = 4
        const val CELL_W = 74
        const val GRID_H = 440
        const val PANEL_R = 28
        const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
        /** Di atas blur, dan tanpa blur (lebih pekat); sama dengan panel Game Toolbox. */
        const val TINT = 0x800C1210.toInt()
        const val SOLID = 0xE6101614.toInt()
        const val HINT = 0xCCFFFFFF.toInt()
        const val SHADOW = 0x99000000.toInt()
    }
}

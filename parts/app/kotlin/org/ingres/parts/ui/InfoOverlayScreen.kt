/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.view.Gravity
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.ingres.parts.InfoOverlay
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.SysNodes
import org.ingres.parts.logic.InfoOverlayStyle

/** Keterangan baris Info Overlay di kelompok Layar. */
internal fun infoOverlaySummary(ctx: Context, controller: PartsController): String =
    ctx.getString(if (controller.prefs.infoOverlay) R.string.io_summary_on else R.string.io_summary_off) + " · " +
        ctx.getString(R.string.io_desc)

/**
 * Halaman Info Overlay: isi tiap baris, ukuran & warna per baris, posisi (hanya diatur di sini,
 * overlay tidak bisa digeser di layar), latar, interval, dan sensor suhu CPU. Selama halaman
 * terbuka overlay ditampilkan (pratinjau di layar) walau sakelarnya mati.
 */
@Composable
internal fun InfoOverlayScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    var on by remember { mutableStateOf(prefs.infoOverlay) }
    var style by remember { mutableStateOf(prefs.infoOverlayStyle) }
    var tick by remember { mutableIntStateOf(0) }
    var rowDialog by remember { mutableStateOf<String?>(null) }
    var intervalDialog by remember { mutableStateOf(false) }
    var sensorDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        controller.previewInfoOverlay(style)
        onDispose { controller.previewInfoOverlay(null) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tick++
        }
    }

    /** Ubah gaya; [persist] = simpan (slider menyimpan saat dilepas). */
    fun update(s: InfoOverlayStyle.Style, persist: Boolean = true) {
        style = s
        controller.previewInfoOverlay(s)
        if (persist) prefs.infoOverlayStyle = s
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.io_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { InfoPreview(style, tick.let { controller.infoOverlay.values() }) }
            item {
                Section(stringResource(R.string.io_title)) {
                    SwitchRow(stringResource(R.string.io_show), stringResource(R.string.io_show_desc), on) {
                        on = it
                        prefs.infoOverlay = it
                        controller.applyAll()
                    }
                    Text(
                        stringResource(R.string.io_preview_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
            item {
                Section(stringResource(R.string.io_section_items)) {
                    for (item in InfoOverlayStyle.ITEMS) {
                        ClickRow(itemLabel(item), rowLabel(style.rowOf(item))) { rowDialog = item }
                    }
                }
            }
            for (row in intArrayOf(InfoOverlayStyle.ROW_1, InfoOverlayStyle.ROW_2)) {
                item {
                    Section(stringResource(R.string.io_section_row, row)) {
                        if (style.itemsIn(row).isEmpty()) {
                            Text(
                                stringResource(R.string.io_row_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                        SliderRow(stringResource(R.string.io_size, style.sizeOf(row)), style.sizeOf(row), InfoOverlayStyle.SIZE_MIN, InfoOverlayStyle.SIZE_MAX,
                            { update(style.withSize(row, it), persist = false) }, { update(style) })
                        ColorRow(stringResource(R.string.io_row_color), style.colorOf(row)) { update(style.withColor(row, it)) }
                    }
                }
            }
            item {
                Section(stringResource(R.string.io_section_position)) {
                    PositionRows(style.anchor, style.x, style.y, InfoOverlayStyle.X_MAX,
                        { update(style.withAnchor(it)) },
                        { x, y -> update(style.withOffset(x, y), persist = false) },
                        { update(style) })
                    val d = InfoOverlayStyle.Style.DEFAULT
                    ClickRow(stringResource(R.string.io_position_reset), stringResource(R.string.io_position_reset_desc)) {
                        update(style.withAnchor(d.anchor).withOffset(d.x, d.y))
                    }
                }
            }
            item {
                Section(stringResource(R.string.io_section_position_land)) {
                    val land = style.land
                    Text(
                        stringResource(R.string.io_land_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    for ((mode, label) in listOf(
                        InfoOverlayStyle.LAND_OWN to R.string.io_land_own,
                        InfoOverlayStyle.LAND_SAME to R.string.io_land_same,
                        InfoOverlayStyle.LAND_HIDE to R.string.io_land_hide,
                    )) {
                        RadioRow(stringResource(label), null, land.mode == mode) { update(style.withLand(land.withMode(mode))) }
                    }
                    if (land.mode == InfoOverlayStyle.LAND_OWN) {
                        PositionRows(land.anchor, land.x, land.y, InfoOverlayStyle.LAND_X_MAX,
                            { update(style.withLand(style.land.withAnchor(it))) },
                            { x, y -> update(style.withLand(style.land.withOffset(x, y)), persist = false) },
                            { update(style) })
                        ClickRow(stringResource(R.string.io_position_reset), stringResource(R.string.io_land_reset_desc)) {
                            update(style.withLand(InfoOverlayStyle.Land.DEFAULT))
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.io_section_look)) {
                    SwitchRow(stringResource(R.string.io_auto_color), stringResource(R.string.io_auto_color_desc), style.autoColor) {
                        update(style.withAutoColor(it))
                    }
                    val bgText = if (style.bg == 0) stringResource(R.string.io_bg_clear) else stringResource(R.string.io_bg, style.bg)
                    SliderRow(bgText, style.bg, 0, InfoOverlayStyle.BG_MAX, { update(style.withBg(it), persist = false) }, { update(style) }, step = 10)
                    ClickRow(stringResource(R.string.io_interval), intervalLabel(style.intervalMs)) { intervalDialog = true }
                    SwitchRow(stringResource(R.string.io_hide_fs), stringResource(R.string.io_hide_fs_desc), style.hideFullscreen) {
                        update(style.withHideFullscreen(it))
                    }
                    ClickRow(stringResource(R.string.io_sensor), sensorLabel(style.zone)) { sensorDialog = true }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp)) {
                    OutlinedButton(
                        onClick = { update(InfoOverlayStyle.Style.DEFAULT) },
                        enabled = style != InfoOverlayStyle.Style.DEFAULT,
                    ) {
                        Text(stringResource(R.string.io_reset))
                    }
                }
            }
        }
    }

    rowDialog?.let { item ->
        ChoiceDialog(
            title = itemLabel(item),
            options =
                listOf(
                    InfoOverlayStyle.ROW_OFF.toString() to stringResource(R.string.io_row_off),
                    InfoOverlayStyle.ROW_1.toString() to stringResource(R.string.io_row_1),
                    InfoOverlayStyle.ROW_2.toString() to stringResource(R.string.io_row_2),
                ),
            selected = style.rowOf(item).toString(),
            onSelect = { update(style.withRow(item, it.toInt())) },
            onDismiss = { rowDialog = null },
        )
    }
    if (intervalDialog) {
        ChoiceDialog(
            title = stringResource(R.string.io_interval),
            options = InfoOverlayStyle.INTERVALS.map { it.toString() to intervalLabel(it) },
            selected = style.intervalMs.toString(),
            onSelect = { update(style.withInterval(it.toInt())) },
            onDismiss = { intervalDialog = false },
        )
    }
    if (sensorDialog) {
        var zones by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
        LaunchedEffect(Unit) { zones = withContext(Dispatchers.IO) { readZones() } }
        val list = zones
        val options = mutableListOf(InfoOverlayStyle.ZONE_HAL.toString() to stringResource(R.string.io_sensor_hal))
        list?.forEach { (zone, label) -> options += zone.toString() to label }
        ChoiceDialog(
            title =
                stringResource(R.string.io_sensor) +
                    when {
                        list == null -> "\n" + stringResource(R.string.io_sensor_loading)
                        list.isEmpty() -> "\n" + stringResource(R.string.io_sensor_none)
                        else -> ""
                    },
            options = options,
            selected = style.zone.toString(),
            onSelect = { update(style.withZone(it.toInt())) },
            onDismiss = { sensorDialog = false },
        )
    }
    // Simpan juga bila halaman ditutup tanpa melepas slider (mis. tombol kembali saat menggeser).
    DisposableEffect(Unit) { onDispose { prefs.infoOverlayStyle = style } }
}

/** Jangkar (kiri/tengah/kanan) dan jarak X/Y; dipakai posisi tegak dan posisi miring. */
@Composable
private fun PositionRows(anchor: Int, x: Int, y: Int, xMax: Int, onAnchor: (Int) -> Unit, onOffset: (Int, Int) -> Unit, onDone: () -> Unit) {
    for ((a, label) in listOf(
        InfoOverlayStyle.LEFT to R.string.io_anchor_left,
        InfoOverlayStyle.CENTER to R.string.io_anchor_center,
        InfoOverlayStyle.RIGHT to R.string.io_anchor_right,
    )) {
        RadioRow(stringResource(label), null, anchor == a) { onAnchor(a) }
    }
    val center = anchor == InfoOverlayStyle.CENTER
    val xText = stringResource(if (center) R.string.io_offset_x_center else R.string.io_offset_x_edge, x)
    SliderRow(xText, x, if (center) -xMax else 0, xMax, { onOffset(it, y) }, onDone)
    SliderRow(stringResource(R.string.io_offset_y, y), y, 0, InfoOverlayStyle.Y_MAX, { onOffset(x, it) }, onDone)
}

/** Semua thermal_zone yang terbaca: nomor -> "thermal_zoneN · nama · 37°C" (thread latar). */
private fun readZones(): List<Pair<Int, String>> {
    val out = ArrayList<Pair<Int, String>>()
    var missing = 0
    for (zone in 0..InfoOverlayStyle.ZONE_MAX) {
        val type = InfoOverlay.zoneType(zone)
        if (type == null) {
            // Nomor zone berurutan; berhenti setelah beberapa yang tidak ada.
            if (++missing >= 5) break
            continue
        }
        missing = 0
        val t = InfoOverlayStyle.parseZoneTemp(SysNodes.read(InfoOverlay.zonePath(zone)))
        out += zone to "thermal_zone$zone · $type · ${InfoOverlayStyle.formatTemp(t)}"
    }
    return out
}

/** Pratinjau teks overlay di kotak hitam (nilai asli dari overlay yang sedang berjalan). */
@Composable
private fun InfoPreview(style: InfoOverlayStyle.Style, values: InfoOverlay.Values) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(stringResource(R.string.io_preview), style = MaterialTheme.typography.labelMedium, color = Color(0xFFB0B8B4))
        AndroidView(
            factory = { ctx ->
                TextView(ctx).apply {
                    includeFontPadding = false
                    fontFeatureSettings = "tnum"
                }
            },
            update = { tv ->
                tv.gravity =
                    when (style.anchor) {
                        InfoOverlayStyle.LEFT -> Gravity.START
                        InfoOverlayStyle.CENTER -> Gravity.CENTER_HORIZONTAL
                        else -> Gravity.END
                    }
                tv.text = InfoOverlay.buildText(tv.context, style, values)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(top = 8.dp),
        )
    }
}

/** Pilihan warna siap pakai (bulatan, RGB). */
@Composable
internal fun ColorRow(title: String, selected: Int, colors: IntArray = InfoOverlayStyle.COLORS, onPick: (Int) -> Unit) {
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            for (c in colors) {
                val sel = selected == c
                Box(
                    Modifier.size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF000000.toInt() or c))
                        .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color(0x66000000), CircleShape)
                        .clickable { onPick(c) },
                )
            }
        }
    }
}

/** Judul dengan nilai + slider bilangan bulat; [onDone] dipanggil saat slider dilepas. */
@Composable
private fun SliderRow(text: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit, onDone: () -> Unit, step: Int = 1) {
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((Math.round(it / step) * step).coerceIn(min, max)) },
            onValueChangeFinished = onDone,
            valueRange = min.toFloat()..max.toFloat(),
            steps = if (step > 1) (max - min) / step - 1 else 0,
        )
    }
}

@Composable
private fun itemLabel(item: String): String =
    stringResource(
        when (item) {
            InfoOverlayStyle.CPU_TEMP -> R.string.io_item_cpu
            InfoOverlayStyle.BATT_TEMP -> R.string.io_item_bat
            InfoOverlayStyle.CURRENT -> R.string.io_item_ma
            InfoOverlayStyle.LEVEL -> R.string.io_item_lvl
            InfoOverlayStyle.NET -> R.string.io_item_net
            InfoOverlayStyle.RAM -> R.string.io_item_ram
            else -> R.string.io_item_fps
        },
    )

@Composable
private fun rowLabel(row: Int): String =
    stringResource(
        when (row) {
            InfoOverlayStyle.ROW_1 -> R.string.io_row_1
            InfoOverlayStyle.ROW_2 -> R.string.io_row_2
            else -> R.string.io_row_off
        },
    )

@Composable
private fun intervalLabel(ms: Int): String =
    stringResource(
        when (ms) {
            1000 -> R.string.io_iv_1000
            2000 -> R.string.io_iv_2000
            else -> R.string.io_iv_500
        },
    )

@Composable
private fun sensorLabel(zone: Int): String =
    if (zone < 0) stringResource(R.string.io_sensor_hal)
    else stringResource(R.string.io_sensor_zone, zone, remember(zone) { InfoOverlay.zoneType(zone) } ?: "-")

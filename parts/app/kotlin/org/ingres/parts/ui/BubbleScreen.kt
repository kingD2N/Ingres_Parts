/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.BubbleLink
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.BubbleEdgeStyle
import org.ingres.parts.logic.MonetPalette
import org.ingres.parts.logic.ToolboxPosition

/** Keterangan baris Gelembung di kelompok Layar. */
internal fun bubbleSummary(ctx: Context, controller: PartsController): String =
    ctx.getString(
        if (controller.prefs.bubbleEdge.on) R.string.bubble_summary_edge else R.string.bubble_summary,
        controller.prefs.bubbleCount,
    )

/** Halaman Gelembung: jumlah gelembung dan garis tepi yang membukanya. */
@Composable
internal fun BubbleScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = controller.prefs
    var count by remember { mutableIntStateOf(prefs.bubbleCount) }
    var style by remember { mutableStateOf(prefs.bubbleEdge) }
    var colorDialog by remember { mutableStateOf(false) }
    val canOpenApps = remember { BubbleLink.canOpenApps(context) }

    fun save() {
        prefs.bubbleEdge = style
        controller.previewBubbleEdge(null)
    }

    /** [persist] false = slider masih digeser (disimpan saat dilepas). */
    fun update(persist: Boolean = true, keepPos: Boolean = true, change: (BubbleEdgeStyle.Style) -> BubbleEdgeStyle.Style) {
        // Garis juga bisa dipindah langsung di layar selama halaman ini terbuka.
        style = change(if (keepPos) style.withPos(prefs.bubbleEdge.pos) else style)
        if (persist) save() else controller.previewBubbleEdge(style)
    }
    // Halaman ditutup saat slider masih digeser: pratinjau dilepas, setelan tersimpan yang dipakai.
    DisposableEffect(Unit) { onDispose { controller.previewBubbleEdge(null) } }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.bubble_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.bubble_section_count)) {
                    BubbleSlider(
                        if (count == BubbleEdgeStyle.COUNT_MIN) stringResource(R.string.bubble_count_default, count)
                        else stringResource(R.string.bubble_count, count),
                        stringResource(R.string.bubble_count_desc),
                        count, BubbleEdgeStyle.COUNT_MIN, BubbleEdgeStyle.COUNT_MAX, BubbleEdgeStyle.COUNT_STEP,
                        { count = BubbleEdgeStyle.normalizeCount(it) }, { BubbleLink.setCount(context, prefs, count) },
                    )
                    if (count > BubbleEdgeStyle.COUNT_MIN) Hint(stringResource(R.string.bubble_count_ram))
                }
            }
            item {
                Section(stringResource(R.string.bubble_section_edge)) {
                    SwitchRow(stringResource(R.string.bubble_edge), stringResource(R.string.bubble_edge_desc), style.on) { on ->
                        update { it.withOn(on) }
                    }
                    if (style.on) {
                        Hint(stringResource(if (canOpenApps) R.string.bubble_howto else R.string.bubble_howto_no_apps))
                        if (canOpenApps) {
                            ClickRow(stringResource(R.string.bubble_open_panel), stringResource(R.string.bubble_open_panel_desc)) {
                                controller.openBubblePanel()
                            }
                        }
                        SwitchRow(stringResource(R.string.bubble_hide_game), stringResource(R.string.bubble_hide_game_desc), style.hideInGame) { on ->
                            update { it.withHideInGame(on) }
                        }
                    }
                }
            }
            if (style.on) item {
                Section(stringResource(R.string.bubble_section_place)) {
                    RadioRow(stringResource(R.string.bubble_side_right), null, style.side == ToolboxPosition.END) {
                        update { it.withSide(ToolboxPosition.END) }
                    }
                    RadioRow(stringResource(R.string.bubble_side_left), null, style.side == ToolboxPosition.START) {
                        update { it.withSide(ToolboxPosition.START) }
                    }
                    BubbleSlider(stringResource(R.string.bubble_pos, style.pos / 10), null, style.pos / 10, 0, 100, 1,
                        { v -> update(persist = false, keepPos = false) { it.withPos(v * 10) } }, ::save)
                    BubbleSlider(stringResource(R.string.bubble_length, style.length), null,
                        style.length, BubbleEdgeStyle.LENGTH_MIN, BubbleEdgeStyle.LENGTH_MAX, 10,
                        { v -> update(persist = false) { it.withLength(v) } }, ::save)
                }
            }
            if (style.on) item {
                Section(stringResource(R.string.bubble_section_look)) {
                    ColorRow(stringResource(R.string.bubble_color), style.color, BubbleEdgeStyle.COLORS) { c -> update { it.withColor(c) } }
                    ClickRow(stringResource(R.string.sb_tint_custom), "#" + MonetPalette.hex(style.color)) { colorDialog = true }
                    BubbleSlider(stringResource(R.string.bubble_width, style.width), null,
                        style.width, BubbleEdgeStyle.WIDTH_MIN, BubbleEdgeStyle.WIDTH_MAX, 1,
                        { v -> update(persist = false) { it.withWidth(v) } }, ::save)
                    BubbleSlider(stringResource(R.string.bubble_alpha, style.alpha), null,
                        style.alpha, BubbleEdgeStyle.ALPHA_MIN, BubbleEdgeStyle.ALPHA_MAX, 10,
                        { v -> update(persist = false) { it.withAlpha(v) } }, ::save)
                    SwitchRow(stringResource(R.string.bubble_glow), stringResource(R.string.bubble_glow_desc), style.glow) { on ->
                        update { it.withGlow(on) }
                    }
                }
            }
        }
    }

    if (colorDialog) {
        ColorDialog(
            name = stringResource(R.string.bubble_color),
            start = 0xFF000000.toInt() or style.color,
            onApply = { c ->
                colorDialog = false
                update { it.withColor(c) }
            },
            onReset = null,
            onDismiss = { colorDialog = false },
        )
    }
}

@Composable
internal fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** Judul dengan nilai, keterangan, dan slider; [onDone] dipanggil saat slider dilepas. */
@Composable
internal fun BubbleSlider(text: String, desc: String?, value: Int, min: Int, max: Int, step: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (desc != null) TitleDesc(text, desc, Modifier.padding(top = 4.dp))
        else Text(text, style = MaterialTheme.typography.bodyLarge, color = titleColor())
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange((Math.round(it / step) * step).coerceIn(min, max)) },
            onValueChangeFinished = onDone,
            valueRange = min.toFloat()..max.toFloat(),
            steps = if (step > 1) (max - min) / step - 1 else 0,
        )
    }
}

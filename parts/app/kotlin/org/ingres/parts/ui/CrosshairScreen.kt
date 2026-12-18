/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.ingres.parts.CrosshairOverlay
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.Crosshair

/**
 * Pengaturan crosshair: [pkg] null = gaya umum (halaman Mode game), selain itu gaya game itu
 * (halaman Profil game). Game tanpa gaya khusus memakai gaya umum; memilih "Gaya khusus" menyalin
 * gaya umum lalu bisa diubah. Pratinjau kecil di atas, "Pratinjau di layar" menampilkan crosshair
 * asli di layar (ukuran dan posisi sebenarnya).
 */
@Composable
internal fun CrosshairScreen(controller: PartsController, pkg: String?, label: String?, onBack: () -> Unit) {
    val prefs = controller.prefs
    var own by remember(pkg) { mutableStateOf(pkg != null && prefs.hasOwnCrosshair(pkg)) }
    var style by remember(pkg) { mutableStateOf(prefs.crosshairStyleOf(pkg)) }
    var onScreen by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { controller.previewCrosshair(null) } }

    /** Ubah gaya; [persist] = simpan (slider baru menyimpan saat dilepas). */
    fun update(s: Crosshair.Style, persist: Boolean = true) {
        style = s
        if (onScreen) controller.previewCrosshair(s)
        if (persist) {
            prefs.setCrosshairStyle(pkg, s)
            controller.applyAll()
        }
    }

    val editable = pkg == null || own
    val title = if (label != null) stringResource(R.string.crosshair_title_game, label) else stringResource(R.string.crosshair_settings)
    Scaffold(topBar = { PartsTopBar(title, onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { CrosshairPreview(style) }
            if (pkg != null) {
                item {
                    Section(stringResource(R.string.crosshair_settings)) {
                        RadioRow(stringResource(R.string.crosshair_use_general), stringResource(R.string.crosshair_use_general_desc), !own) {
                            prefs.clearCrosshairStyle(pkg)
                            own = false
                            update(prefs.crosshairStyle, persist = false)
                            controller.applyAll()
                        }
                        RadioRow(stringResource(R.string.crosshair_style_own), stringResource(R.string.crosshair_use_own_desc), own) {
                            own = true
                            update(style)
                        }
                    }
                }
            }
            if (editable) {
                item {
                    Section(stringResource(R.string.crosshair_shape)) {
                        Row(
                            Modifier.segmentStart().fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            for (shape in Crosshair.SHAPES) {
                                ShapeTile(style.withShape(shape).withOpacity(Crosshair.OPACITY_MAX).withOffset(0, 0), shapeLabel(shape), style.shape == shape) {
                                    update(style.withShape(shape))
                                }
                            }
                        }
                    }
                }
                item {
                    Section(stringResource(R.string.crosshair_color)) {
                        Row(
                            Modifier.segmentStart().fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            for (c in Crosshair.COLORS) {
                                val selected = style.color == c
                                Box(
                                    Modifier.size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF000000.toInt() or c))
                                        .border(
                                            if (selected) 3.dp else 1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else Color(0x66000000),
                                            CircleShape,
                                        )
                                        .clickable { update(style.withColor(c)) },
                                )
                            }
                        }
                    }
                }
                item {
                    Section(stringResource(R.string.crosshair_size_label)) {
                        SliderRow(stringResource(R.string.crosshair_size, style.size), style.size, Crosshair.SIZE_MIN, Crosshair.SIZE_MAX,
                            { update(style.withSize(it), persist = false) }, { update(style) })
                        SliderRow(stringResource(R.string.crosshair_thickness, style.thickness), style.thickness, Crosshair.THICK_MIN, Crosshair.THICK_MAX,
                            { update(style.withThickness(it), persist = false) }, { update(style) })
                        if (Crosshair.usesGap(style.shape)) {
                            SliderRow(stringResource(R.string.crosshair_gap, style.gap), style.gap, Crosshair.GAP_MIN, Crosshair.GAP_MAX,
                                { update(style.withGap(it), persist = false) }, { update(style) })
                        }
                        SliderRow(stringResource(R.string.crosshair_opacity, style.opacity), style.opacity, Crosshair.OPACITY_MIN, Crosshair.OPACITY_MAX,
                            { update(style.withOpacity(it), persist = false) }, { update(style) }, step = 5)
                    }
                }
                item {
                    Section(stringResource(R.string.crosshair_look)) {
                        SwitchRow(stringResource(R.string.crosshair_outline), stringResource(R.string.crosshair_outline_desc), style.outline) {
                            update(style.withOutline(it))
                        }
                        if (Crosshair.usesDot(style.shape)) {
                            SwitchRow(stringResource(R.string.crosshair_dot), null, style.dot) { update(style.withDot(it)) }
                        }
                    }
                }
                item {
                    Section(stringResource(R.string.crosshair_position)) {
                        SliderRow(stringResource(R.string.crosshair_offset_x, style.offsetX), style.offsetX, -Crosshair.OFFSET_MAX, Crosshair.OFFSET_MAX,
                            { update(style.withOffset(it, style.offsetY), persist = false) }, { update(style) })
                        SliderRow(stringResource(R.string.crosshair_offset_y, style.offsetY), style.offsetY, -Crosshair.OFFSET_MAX, Crosshair.OFFSET_MAX,
                            { update(style.withOffset(style.offsetX, it), persist = false) }, { update(style) })
                        ClickRow(stringResource(R.string.crosshair_center), stringResource(R.string.crosshair_position_hint)) {
                            update(style.withOffset(0, 0))
                        }
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = {
                        onScreen = !onScreen
                        controller.previewCrosshair(if (onScreen) style else null)
                    }) {
                        Text(stringResource(if (onScreen) R.string.crosshair_preview_hide else R.string.crosshair_preview_screen))
                    }
                    if (editable) {
                        OutlinedButton(
                            onClick = { update(Crosshair.Style.DEFAULT) },
                            enabled = style != Crosshair.Style.DEFAULT,
                        ) {
                            Text(stringResource(R.string.crosshair_reset))
                        }
                    }
                }
            }
        }
    }
}

/** Pratinjau: latar terang ke gelap supaya terlihat crosshair di kedua jenis latar game. */
@Composable
private fun CrosshairPreview(style: Crosshair.Style) {
    val paints = rememberCrosshairPaints()
    val density = LocalDensity.current.density
    Box(
        Modifier.fillMaxWidth()
            .height(150.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFFCFD8DC), Color(0xFF7E8C6A), Color(0xFF1B2318)))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas {
                // Geser tidak ditampilkan di sini (kotak kecil); lihat "Pratinjau di layar".
                CrosshairOverlay.drawCrosshair(
                    it.nativeCanvas, size.width / 2f, size.height / 2f, style.withOffset(0, 0), density, paints[0], paints[1], paints[2],
                )
            }
        }
    }
}

@Composable
private fun ShapeTile(style: Crosshair.Style, label: String, selected: Boolean, onClick: () -> Unit) {
    val paints = rememberCrosshairPaints()
    // Ikon bentuk diperkecil supaya bentuk besar tetap muat di kotak 44 dp.
    val scale = LocalDensity.current.density * minOf(1f, 18f / Crosshair.geometry(style).extent)
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            Modifier.size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1B2318))
                .border(if (selected) 2.dp else 0.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(12.dp)),
        ) {
            drawIntoCanvas { CrosshairOverlay.drawCrosshair(it.nativeCanvas, size.width / 2f, size.height / 2f, style, scale, paints[0], paints[1], paints[2]) }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Kuas seperti di overlay: garis, garis tepi, dan isi titik. */
@Composable
private fun rememberCrosshairPaints(): List<Paint> =
    remember {
        listOf(
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT },
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.BUTT },
            Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL },
        )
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
private fun shapeLabel(shape: String): String =
    stringResource(
        when (shape) {
            Crosshair.DOT -> R.string.crosshair_shape_dot
            Crosshair.CIRCLE -> R.string.crosshair_shape_circle
            Crosshair.T -> R.string.crosshair_shape_t
            Crosshair.X -> R.string.crosshair_shape_x
            else -> R.string.crosshair_shape_plus
        },
    )

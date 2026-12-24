/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.MaterialColor
import org.ingres.parts.MonetColors
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.MonetPalette

/**
 * Warna Material You: sumber warna sistem (wallpaper atau warna pilihan), gaya palet, dan apakah
 * tampilan Ingres Parts ikut warna sistem. Menerapkan warna membuat SystemUI menyusun ulang
 * palet; halaman ini lalu dibuat ulang dengan warna baru.
 */
@Composable
internal fun MaterialColorScreen(controller: PartsController, onOpenPalette: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = controller.prefs
    val start = remember { MaterialColor.read(context) }
    // Monet yang dipakai: true = palet Ingres Parts, false = bawaan ROM.
    var ownPalette by remember { mutableStateOf(prefs.monetEnabled) }
    var color by remember { mutableStateOf(start.color) }
    var style by remember { mutableStateOf(start.style) }
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(start.color ?: MaterialColor.PRESETS[0], it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1].coerceIn(SAT_MIN, 1f)) }

    fun applyColor(c: Int) {
        color = c
        MaterialColor.applyColor(context, c, style)
    }

    fun custom(): Int = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, CUSTOM_VALUE))

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.mc_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { SystemPalettePreview() }
            if (MonetColors.isSupported(context)) {
                item {
                    Section(stringResource(R.string.mp_use)) {
                        MonetSourceRows(controller, ownPalette) { ownPalette = it }
                        ClickRow(stringResource(R.string.mp_title), stringResource(R.string.mp_desc), onOpenPalette)
                    }
                }
            }
            item {
                Section(stringResource(R.string.mc_source)) {
                    if (ownPalette && prefs.monetConfig.source == MonetPalette.SOURCE_NEON) {
                        Text(
                            stringResource(R.string.mp_covers),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    RadioRow(stringResource(R.string.mc_wallpaper), stringResource(R.string.mc_wallpaper_desc), color == null) {
                        color = null
                        MaterialColor.applyWallpaper(context, style)
                    }
                    RadioRow(stringResource(R.string.mc_custom), stringResource(R.string.mc_custom_desc), color != null) {
                        applyColor(color ?: custom())
                    }
                }
            }
            if (color != null) {
                item {
                    Section(stringResource(R.string.mc_pick)) {
                        Column(Modifier.segmentStart().fillMaxWidth().padding(vertical = 8.dp)) {
                            for (row in MaterialColor.PRESETS.toList().chunked(SWATCHES_PER_ROW)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                ) {
                                    for (c in row) Swatch(c, color == c) { applyColor(c) }
                                }
                            }
                        }
                    }
                }
                item {
                    Section(stringResource(R.string.mc_own)) {
                        Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Swatch(custom(), color == custom()) { applyColor(custom()) }
                                Text(
                                    stringResource(R.string.mc_own_desc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(stringResource(R.string.mc_hue), style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = hue,
                                onValueChange = { hue = it },
                                onValueChangeFinished = { applyColor(custom()) },
                                valueRange = 0f..359f,
                            )
                            Text(stringResource(R.string.mc_saturation), style = MaterialTheme.typography.bodyMedium)
                            Slider(
                                value = sat,
                                onValueChange = { sat = it },
                                onValueChangeFinished = { applyColor(custom()) },
                                valueRange = SAT_MIN..1f,
                            )
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.mc_style)) {
                    for (s in MaterialColor.STYLES) {
                        RadioRow(styleName(s), null, style == s) {
                            style = s
                            val c = color
                            if (c != null) MaterialColor.applyColor(context, c, s) else MaterialColor.applyWallpaper(context, s)
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.mc_app)) {
                    RadioRow(stringResource(R.string.mc_app_system), stringResource(R.string.mc_app_system_desc), UiTheme.followSystem) {
                        UiTheme.followSystem = true
                        prefs.uiColorSystem = true
                    }
                    RadioRow(stringResource(R.string.mc_app_green), stringResource(R.string.mc_app_green_desc), !UiTheme.followSystem) {
                        UiTheme.followSystem = false
                        prefs.uiColorSystem = false
                    }
                }
            }
        }
    }
}

/** Contoh warna sistem yang sedang dipakai (aksen, sekunder, tersier, netral). */
@Composable
private fun SystemPalettePreview() {
    val ids =
        listOf(
            android.R.color.system_accent1_200,
            android.R.color.system_accent1_600,
            android.R.color.system_accent2_400,
            android.R.color.system_accent3_400,
            android.R.color.system_neutral2_500,
        )
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        for (id in ids) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(colorResource(id)))
        }
    }
}

@Composable
private fun Swatch(argb: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(34.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.onSurface else Color(0x66000000),
                CircleShape,
            )
            .clickable(onClick = onClick),
    )
}

@Composable
internal fun styleName(style: String): String =
    stringResource(
        when (style) {
            "VIBRANT" -> R.string.mc_style_vibrant
            "EXPRESSIVE" -> R.string.mc_style_expressive
            "SPRITZ" -> R.string.mc_style_spritz
            "RAINBOW" -> R.string.mc_style_rainbow
            "FRUIT_SALAD" -> R.string.mc_style_fruit_salad
            "MONOCHROMATIC" -> R.string.mc_style_mono
            else -> R.string.mc_style_tonal
        },
    )

/** Keterangan singkat untuk halaman Layar & sentuhan. */
@Composable
internal fun materialColorSummary(state: MaterialColor.State): String =
    stringResource(
        R.string.mc_summary,
        stringResource(if (state.color == null) R.string.mc_wallpaper else R.string.mc_custom),
        styleName(state.style),
    )

private const val SWATCHES_PER_ROW = 8
private const val SAT_MIN = 0.2f
// Kecerahan warna benih kustom; palet Material You mengatur terang-gelapnya sendiri.
private const val CUSTOM_VALUE = 0.8f

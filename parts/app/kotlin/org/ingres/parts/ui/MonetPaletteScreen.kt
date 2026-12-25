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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.MonetColors
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.MonetPalette

/**
 * Pilihan sumber Monet: bawaan ROM (overlay Ingres Parts dilepas, warna diatur ROM sepenuhnya)
 * atau palet Ingres Parts. Dipakai di halaman Warna Material dan Palet kustom.
 */
@Composable
internal fun MonetSourceRows(controller: PartsController, own: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val conflict = remember { MonetColors.colorBlendrInstalled(context) }

    fun choose(v: Boolean) {
        if (v == own) return
        onChange(v)
        MonetColors.set(context, controller.prefs, v, controller.prefs.monetConfig)
    }
    RadioRow(stringResource(R.string.mp_use_rom), stringResource(R.string.mp_use_rom_desc), !own) { choose(false) }
    RadioRow(stringResource(R.string.mp_use_parts), stringResource(R.string.mp_use_parts_desc), own) { choose(true) }
    if (conflict) {
        Text(
            stringResource(R.string.mp_conflict),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/**
 * Halaman Palet kustom: templat neon atau warna Material, kepekatan, hitam pekat, dan 65 warna
 * yang bisa diubah satu per satu. Selama palet Ingres Parts dipakai, tiap perubahan langsung
 * dipasang ke sistem (halaman lalu dibuat ulang dengan warna baru); selama Monet bawaan ROM
 * dipakai perubahan hanya disimpan.
 */
@Composable
internal fun MonetPaletteScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = controller.prefs
    var config by remember { mutableStateOf(prefs.monetConfig) }
    var enabled by remember { mutableStateOf(prefs.monetEnabled) }
    var editing by remember { mutableStateOf<Int?>(null) }
    val palette = remember(config) { MonetColors.dark(context, prefs, config) }

    fun save(c: MonetPalette.Config) {
        config = c
        if (enabled) MonetColors.set(context, prefs, true, c) else prefs.monetConfig = c
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.mp_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.mp_use)) { MonetSourceRows(controller, enabled) { enabled = it } }
            }
            item {
                Section(stringResource(R.string.mp_source)) {
                    RadioRow(stringResource(R.string.mp_neon), stringResource(R.string.mp_neon_desc), config.source == MonetPalette.SOURCE_NEON) {
                        save(config.withNeon(config.hue))
                    }
                    if (config.source == MonetPalette.SOURCE_NEON) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            for (h in MonetPalette.NEON_HUES) HueDot(h, h == config.hue) { save(config.withNeon(h)) }
                        }
                    }
                    RadioRow(stringResource(R.string.mp_material), stringResource(R.string.mp_material_desc), config.source == MonetPalette.SOURCE_MATERIAL) {
                        save(config.withMaterial())
                    }
                }
            }
            item {
                Section(stringResource(R.string.mp_palette)) {
                    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            stringResource(R.string.mp_palette_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        for (group in MonetPalette.GROUPS.indices) {
                            PaletteRow(group, palette, config) { editing = it }
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.mp_tuning)) {
                    SwitchRow(stringResource(R.string.mp_black), stringResource(R.string.mp_black_desc), config.black) { save(config.withBlack(it)) }
                    SaturationRow(R.string.mp_sat_accent, config.accentSat, { config = config.withAccentSat(it) }) { save(config) }
                    SaturationRow(R.string.mp_sat_neutral, config.neutralSat, { config = config.withNeutralSat(it) }) { save(config) }
                }
            }
            if (config.customCount() > 0) {
                item {
                    OutlinedButton(onClick = { save(config.withoutCustom()) }, modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(stringResource(R.string.mp_reset_custom, config.customCount()))
                    }
                }
            }
        }
    }

    editing?.let { index ->
        ColorDialog(
            name = MonetPalette.shadeName(index),
            start = palette[index],
            onApply = {
                editing = null
                save(config.withCustom(index, it))
            },
            onReset =
                if (config.isCustom(index)) {
                    {
                        editing = null
                        save(config.withCustom(index, null))
                    }
                } else {
                    null
                },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun PaletteRow(group: Int, palette: IntArray, config: MonetPalette.Config, onPick: (Int) -> Unit) {
    val label =
        when (group) {
            0 -> R.string.mp_group_accent1
            1 -> R.string.mp_group_accent2
            2 -> R.string.mp_group_accent3
            3 -> R.string.mp_group_neutral1
            else -> R.string.mp_group_neutral2
        }
    Text(
        stringResource(label),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (tone in MonetPalette.TONES.indices) {
            val index = MonetPalette.index(group, tone)
            val color = palette[index]
            Box(
                Modifier.weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(color))
                    // Garis tipis: kotak hitam tetap terlihat di latar hitam.
                    .border(1.dp, Color(0x40808080), RoundedCornerShape(6.dp))
                    .clickable { onPick(index) },
                contentAlignment = Alignment.Center,
            ) {
                if (config.isCustom(index)) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (MonetPalette.lstar(color) > 55) Color.Black else Color.White))
                }
            }
        }
    }
}

@Composable
private fun HueDot(hue: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp)
            .clip(CircleShape)
            .background(Color(MonetPalette.hueColor(hue)))
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color(0x66808080), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Color.Black))
    }
}

@Composable
private fun SaturationRow(label: Int, value: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(stringResource(label, value), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(Math.round(it)) },
            onValueChangeFinished = onDone,
            valueRange = 0f..MonetPalette.SAT_MAX.toFloat(),
        )
    }
}

/** Ubah satu warna: kode RRGGBB atau tiga slider (rona, kepekatan, terang). */
@Composable
internal fun ColorDialog(name: String, start: Int, onApply: (Int) -> Unit, onReset: (() -> Unit)?, onDismiss: () -> Unit) {
    val hsv = remember { MonetPalette.toHsv(start) }
    var hue by remember { mutableFloatStateOf(hsv[0].toFloat()) }
    var sat by remember { mutableFloatStateOf(hsv[1].toFloat()) }
    var value by remember { mutableFloatStateOf(hsv[2].toFloat()) }
    var code by remember { mutableStateOf(MonetPalette.hex(start)) }
    val color = MonetPalette.parseHex(code)

    fun fromSliders() {
        code = MonetPalette.hex(MonetPalette.hsv(hue.toDouble(), sat.toDouble(), value.toDouble()))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            GlassDialogWindow()
            Column {
                Box(
                    Modifier.fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(color ?: start))
                        .border(1.dp, Color(0x66808080), RoundedCornerShape(12.dp)),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { text ->
                        code = text.trim().removePrefix("#").take(6).uppercase()
                        MonetPalette.parseHex(code)?.let { c ->
                            val x = MonetPalette.toHsv(c)
                            hue = x[0].toFloat()
                            sat = x[1].toFloat()
                            value = x[2].toFloat()
                        }
                    },
                    label = { Text(stringResource(R.string.mp_edit_code)) },
                    singleLine = true,
                    isError = color == null,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                )
                Text(stringResource(R.string.mc_hue), style = MaterialTheme.typography.bodyMedium)
                Slider(value = hue, onValueChange = { hue = it; fromSliders() }, valueRange = 0f..359f)
                Text(stringResource(R.string.mc_saturation), style = MaterialTheme.typography.bodyMedium)
                Slider(value = sat, onValueChange = { sat = it; fromSliders() })
                Text(stringResource(R.string.mp_edit_brightness), style = MaterialTheme.typography.bodyMedium)
                Slider(value = value, onValueChange = { value = it; fromSliders() })
            }
        },
        confirmButton = {
            TextButton(onClick = { color?.let(onApply) }, enabled = color != null) { Text(stringResource(R.string.mp_edit_apply)) }
        },
        dismissButton = {
            if (onReset != null) {
                TextButton(onClick = onReset) { Text(stringResource(R.string.mp_edit_reset)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
    )
}

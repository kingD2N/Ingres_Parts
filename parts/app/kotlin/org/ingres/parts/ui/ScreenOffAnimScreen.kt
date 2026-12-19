/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.RomAnimations

/**
 * Animasi layar mati: sumber (bawaan ROM atau Ingres Parts) dan gayanya. Animasinya digambar
 * mesin ROM sendiri (Lunaris/EvoX/RROS), Ingres Parts hanya mengisi setelan gayanya, jadi tidak
 * ada dua animasi yang bertumpuk. ROM tanpa mesin animasi: hanya keterangan.
 */
@Composable
internal fun ScreenOffAnimScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    val context = LocalContext.current
    val styles = remember { RomAnimations.screenOffStyles() }
    var source by remember { mutableStateOf(prefs.screenOffSource) }
    var style by remember { mutableIntStateOf(prefs.screenOffStyle) }

    fun pickSource(key: String) {
        source = key
        prefs.screenOffSource = key
        if (key == RomAnimations.SOURCE_PARTS && styles.none { it.id == style }) {
            // Belum ada pilihan: mulai dari gaya yang sedang dipakai ROM.
            val current = RomAnimations.currentScreenOff(context)
            style = if (styles.any { it.id == current }) current else styles.first().id
            prefs.screenOffStyle = style
        }
        controller.applyRomAnimations()
    }

    fun pick(id: Int) {
        style = id
        prefs.screenOffStyle = id
        controller.applyRomAnimations()
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.so_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(if (styles.isEmpty()) R.string.so_unsupported else R.string.so_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            if (styles.isNotEmpty()) {
                item {
                    Section(stringResource(R.string.so_section_source)) {
                        RadioRow(
                            stringResource(R.string.so_source_rom),
                            stringResource(R.string.so_source_rom_desc),
                            source == RomAnimations.SOURCE_ROM,
                        ) { pickSource(RomAnimations.SOURCE_ROM) }
                        RadioRow(
                            stringResource(R.string.so_source_parts),
                            stringResource(R.string.so_source_parts_desc),
                            source == RomAnimations.SOURCE_PARTS,
                        ) { pickSource(RomAnimations.SOURCE_PARTS) }
                    }
                }
                if (source == RomAnimations.SOURCE_PARTS) {
                    item {
                        Section(stringResource(R.string.so_section_style)) {
                            for (s in styles) {
                                RadioRow(stringResource(s.title), stringResource(s.desc), style == s.id) { pick(s.id) }
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { controller.tryScreenOff() },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(stringResource(R.string.so_try))
                    }
                }
            }
        }
    }
}

/** Keterangan animasi layar mati di halaman Tampilan. */
@Composable
internal fun screenOffSummary(controller: PartsController): String {
    val context = LocalContext.current
    if (RomAnimations.screenOffStyles().isEmpty()) return stringResource(R.string.so_summary_none)
    val prefs = controller.prefs
    val parts = prefs.screenOffSource == RomAnimations.SOURCE_PARTS
    val id = if (parts) prefs.screenOffStyle else RomAnimations.currentScreenOff(context)
    val name = RomAnimations.findScreenOff(id)?.let { stringResource(it.title) }
    return when {
        parts && name != null -> name
        name != null -> stringResource(R.string.so_summary_rom_style, name)
        else -> stringResource(R.string.so_summary_rom)
    }
}

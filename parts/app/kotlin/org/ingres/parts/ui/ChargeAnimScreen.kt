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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.RomAnimations
import org.ingres.parts.charging.ChargingStyles

/**
 * Pengaturan animasi charger: sumber animasi (bawaan ROM, Ingres Parts, atau mati), gaya Ingres
 * Parts (dari ResurrectedRemix OS) dengan pratinjau, dan apakah layar dinyalakan saat charger
 * dicolok ketika layar mati. Selain "Bawaan ROM", animasi cas ROM dimatikan supaya tidak
 * tampil bertumpuk (RomAnimations).
 */
@Composable
internal fun ChargeAnimScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    var source by remember { mutableStateOf(prefs.chargeAnimSource) }
    var style by remember { mutableStateOf(prefs.chargeAnimStyle) }
    var wake by remember { mutableStateOf(prefs.chargeAnimWake) }

    fun pickSource(key: String) {
        source = key
        prefs.chargeAnimSource = key
        if (key == RomAnimations.SOURCE_PARTS && style == ChargingStyles.NONE) {
            style = ChargingStyles.ALL.first().key
            prefs.chargeAnimStyle = style
        }
        controller.applyRomAnimations()
    }

    fun pick(key: String) {
        style = key
        prefs.chargeAnimStyle = key
        // Langsung diputar supaya terlihat hasilnya.
        controller.previewChargingAnimation(key)
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.charge_anim_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.charge_anim_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                Section(stringResource(R.string.charge_anim_section_source)) {
                    RadioRow(
                        stringResource(R.string.charge_anim_source_rom),
                        stringResource(R.string.charge_anim_source_rom_desc),
                        source == RomAnimations.SOURCE_ROM,
                    ) { pickSource(RomAnimations.SOURCE_ROM) }
                    RadioRow(
                        stringResource(R.string.charge_anim_source_parts),
                        stringResource(R.string.charge_anim_source_parts_desc),
                        source == RomAnimations.SOURCE_PARTS,
                    ) { pickSource(RomAnimations.SOURCE_PARTS) }
                    RadioRow(
                        stringResource(R.string.charge_anim_none),
                        stringResource(R.string.charge_anim_none_desc),
                        source == RomAnimations.SOURCE_OFF,
                    ) { pickSource(RomAnimations.SOURCE_OFF) }
                }
            }
            if (source == RomAnimations.SOURCE_PARTS) {
                item {
                    Section(stringResource(R.string.charge_anim_section_style)) {
                        for (s in ChargingStyles.ALL) {
                            RadioRow(stringResource(s.title), stringResource(s.source), style == s.key) { pick(s.key) }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = { controller.previewChargingAnimation(style) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(stringResource(R.string.charge_anim_preview))
                    }
                }
                item {
                    Section(stringResource(R.string.charge_anim_section_when)) {
                        SwitchRow(stringResource(R.string.charge_anim_wake), stringResource(R.string.charge_anim_wake_desc), wake) {
                            wake = it
                            prefs.chargeAnimWake = it
                        }
                    }
                }
            }
            if (source != RomAnimations.SOURCE_ROM) {
                item {
                    Text(
                        stringResource(R.string.charge_anim_rom_note),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

/** Keterangan animasi charger di halaman Baterai: sumber atau nama gaya. */
@Composable
internal fun chargeAnimSummary(source: String, key: String): String =
    when (source) {
        RomAnimations.SOURCE_ROM -> stringResource(R.string.charge_anim_source_rom)
        RomAnimations.SOURCE_OFF -> stringResource(R.string.charge_anim_none)
        else -> ChargingStyles.find(key)?.let { stringResource(it.title) } ?: stringResource(R.string.charge_anim_none)
    }

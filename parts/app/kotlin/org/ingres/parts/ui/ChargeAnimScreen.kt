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
import org.ingres.parts.charging.ChargingStyles

/**
 * Pengaturan animasi charger: pilih gaya (dari ResurrectedRemix OS), pratinjau di layar, dan
 * apakah layar dinyalakan saat charger dicolok ketika layar mati.
 */
@Composable
internal fun ChargeAnimScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    var style by remember { mutableStateOf(prefs.chargeAnimStyle) }
    var wake by remember { mutableStateOf(prefs.chargeAnimWake) }

    fun pick(key: String) {
        style = key
        prefs.chargeAnimStyle = key
        // Langsung diputar supaya terlihat hasilnya.
        if (key != ChargingStyles.NONE) controller.previewChargingAnimation(key)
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
                Section(stringResource(R.string.charge_anim_section_style)) {
                    RadioRow(stringResource(R.string.charge_anim_none), stringResource(R.string.charge_anim_none_desc), style == ChargingStyles.NONE) {
                        pick(ChargingStyles.NONE)
                    }
                    for (s in ChargingStyles.ALL) {
                        RadioRow(stringResource(s.title), stringResource(s.source), style == s.key) { pick(s.key) }
                    }
                }
            }
            if (style != ChargingStyles.NONE) {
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
        }
    }
}

/** Nama gaya animasi charger untuk keterangan di halaman Baterai. */
@Composable
internal fun chargeAnimName(key: String): String {
    val s = ChargingStyles.find(key) ?: return stringResource(R.string.charge_anim_none)
    return stringResource(s.title)
}

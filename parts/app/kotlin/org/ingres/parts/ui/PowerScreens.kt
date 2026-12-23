/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.Calibration
import org.ingres.parts.logic.IdleRules

/** Keterangan baris Kalibrasi baterai di kelompok Baterai. */
internal fun calibrationSummary(ctx: Context, controller: PartsController): String {
    val stage = controller.prefs.calibration.stage
    return if (Calibration.active(stage)) ctx.getString(R.string.calib_summary_running, stage, 3, ctx.getString(stageTitle(stage)))
    else ctx.getString(R.string.calib_summary_off)
}

private fun stageTitle(stage: Int): Int =
    when (stage) {
        Calibration.DRAIN -> R.string.calib_s2_title
        Calibration.RECHARGE -> R.string.calib_s3_title
        else -> R.string.calib_s1_title
    }

/** Halaman Kalibrasi baterai: langkah, status sekarang, tombol mulai/batal. */
@Composable
internal fun CalibrationScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            tick++
        }
    }
    // tick dibaca supaya status diperbarui tiap 2 detik.
    val state = tick.let { prefs.calibration }
    val running = Calibration.active(state.stage)
    val level = controller.batteryLevel
    var confirmCancel by remember { mutableStateOf(false) }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.calib_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.calib_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                Section(stringResource(R.string.calib_steps)) {
                    for (s in listOf(Calibration.CHARGE_FULL, Calibration.DRAIN, Calibration.RECHARGE)) {
                        val now = running && s == state.stage
                        val done = running && s < state.stage
                        Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                            val mark = if (done) "✓ " else if (now) "▶ " else ""
                            Text(
                                mark + stringResource(R.string.calib_step_n, s) + " · " + stringResource(stageTitle(s)),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (now) FontWeight.Bold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                stringResource(stepDesc(s), Calibration.LOW_LEVEL),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.calib_status)) {
                    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        val plugged = controller.plugged
                        val battery =
                            if (level >= 0) {
                                stringResource(
                                    R.string.calib_battery,
                                    level,
                                    stringResource(if (plugged) R.string.calib_plugged else R.string.calib_unplugged),
                                )
                            } else {
                                "—"
                            }
                        Text(battery, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text(
                            statusText(state, level, plugged, System.currentTimeMillis()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (!running) {
                            Button(onClick = { controller.startCalibration(); tick++ }) {
                                Text(stringResource(R.string.calib_start))
                            }
                        } else if (!confirmCancel) {
                            OutlinedButton(onClick = { confirmCancel = true }) {
                                Text(stringResource(R.string.calib_cancel))
                            }
                        } else {
                            Text(
                                stringResource(R.string.calib_cancel_confirm),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Spacer(Modifier.height(4.dp))
                            Button(onClick = { controller.cancelCalibration(); confirmCancel = false; tick++ }) {
                                Text(stringResource(R.string.calib_cancel_yes))
                            }
                            OutlinedButton(onClick = { confirmCancel = false }) {
                                Text(stringResource(R.string.calib_cancel_no))
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.calib_note, Calibration.MAX_MS / (24 * 3_600_000L)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

private fun stepDesc(stage: Int): Int =
    when (stage) {
        Calibration.DRAIN -> R.string.calib_s2_desc
        Calibration.RECHARGE -> R.string.calib_s3_desc
        else -> R.string.calib_s1_desc
    }

/** Apa yang harus dilakukan pengguna sekarang. */
@Composable
private fun statusText(state: Calibration.State, level: Int, plugged: Boolean, now: Long): String {
    if (!Calibration.active(state.stage)) return stringResource(R.string.calib_idle)
    val hold = Calibration.holdLeftMs(state, now)
    return when (state.stage) {
        Calibration.DRAIN ->
            if (plugged) stringResource(R.string.calib_do_unplug, Calibration.LOW_LEVEL)
            else stringResource(R.string.calib_do_drain, Calibration.LOW_LEVEL)
        else ->
            when {
                !plugged -> stringResource(R.string.calib_do_plug)
                hold >= 0 -> stringResource(R.string.calib_do_hold, ((hold + 59_999) / 60_000).toInt())
                // Argumen tidak dipakai; memaksa format supaya "%%" jadi "%".
                else -> stringResource(R.string.calib_do_charge, Calibration.LOW_LEVEL)
            }
    }
}

/** Alat > Hemat daya layar mati: lokasi & Bluetooth, rapikan RAM. */
@Composable
internal fun IdlePowerSection(controller: PartsController) {
    val prefs = controller.prefs
    val context = LocalContext.current
    var radios by remember { mutableStateOf(prefs.idleRadios) }
    var minutes by remember { mutableIntStateOf(prefs.idleRadiosMinutes) }
    var ram by remember { mutableStateOf(prefs.ramTidy) }
    var dialog by remember { mutableStateOf(false) }
    Section(stringResource(R.string.section_idle)) {
        SwitchRow(stringResource(R.string.idle_radios_title), stringResource(R.string.idle_radios_desc), radios) {
            radios = it
            prefs.idleRadios = it
            controller.idle.onSettingsChanged()
        }
        if (radios) {
            ClickRow(stringResource(R.string.idle_radios_after), stringResource(R.string.idle_minutes, minutes)) { dialog = true }
            if (dialog) {
                ChoiceDialog(
                    stringResource(R.string.idle_radios_after),
                    IdleRules.RADIO_DELAYS.map { it.toString() to context.getString(R.string.idle_minutes, it) },
                    minutes.toString(),
                    onSelect = { minutes = it.toInt(); prefs.idleRadiosMinutes = minutes },
                    onDismiss = { dialog = false },
                )
            }
        }
        val last = prefs.ramTidyLast
        val ramDesc =
            if (ram && last > 0) {
                stringResource(R.string.ram_tidy_desc) + "\n" +
                    stringResource(
                        R.string.ram_tidy_last,
                        DateUtils.formatDateTime(
                            context,
                            last,
                            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
                        ),
                    )
            } else {
                stringResource(R.string.ram_tidy_desc)
            }
        SwitchRow(stringResource(R.string.ram_tidy_title), ramDesc, ram) {
            ram = it
            prefs.ramTidy = it
        }
    }
}

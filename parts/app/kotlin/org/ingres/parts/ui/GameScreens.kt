/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.ingres.parts.ColorModeControl
import org.ingres.parts.GameModeControl
import org.ingres.parts.GameReport
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.ColorModes
import org.ingres.parts.logic.GameProfiles
import org.ingres.parts.logic.GameSession
import org.ingres.parts.logic.GameTuning
import org.ingres.parts.logic.ThermalProfile

/**
 * Profil satu game: thermal, sentuhan 480 Hz, overlay, crosshair, dan mode warna khusus game ini.
 * Isian "Ikut Mode game" memakai setelan di halaman Mode game (bawaan semua isian).
 */
@Composable
internal fun GameProfileScreen(
    controller: PartsController,
    pkg: String,
    label: String,
    onBack: () -> Unit,
    onOpenCrosshair: () -> Unit = {},
) {
    val prefs = controller.prefs
    val context = LocalContext.current
    var profile by remember(pkg) { mutableStateOf(prefs.gameProfile(pkg)) }
    val modes = remember { ColorModeControl.modes(context) }
    var tuning by remember(pkg) { mutableStateOf(prefs.gameTuning(pkg)) }
    val tuningSupported = remember(pkg) { GameModeControl.isGame(context, pkg) }
    var dialog by remember { mutableStateOf<String?>(null) }

    fun saveTuning(t: GameTuning.Tuning) {
        tuning = t
        controller.setGameTuning(pkg, t)
    }

    fun save(p: GameProfiles.Profile) {
        profile = p
        prefs.setGameProfile(pkg, p)
        controller.applyAll()
    }

    Scaffold(topBar = { PartsTopBar(label, onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.profile_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                Section(stringResource(R.string.game_thermal)) {
                    RadioRow(
                        stringResource(R.string.profile_follow_game),
                        stringResource(R.string.profile_now, thermalKeyLabel(prefs.thermalGame)),
                        profile.thermal == GameProfiles.THERMAL_GAME,
                    ) {
                        save(profile.withThermal(GameProfiles.THERMAL_GAME))
                    }
                    RadioRow(stringResource(R.string.game_thermal_follow), null, profile.thermal == ThermalProfile.KEY_FOLLOW) {
                        save(profile.withThermal(ThermalProfile.KEY_FOLLOW))
                    }
                    for (p in ThermalProfile.values()) {
                        RadioRow(thermalTitle(p), null, profile.thermal == p.key) { save(profile.withThermal(p.key)) }
                    }
                }
            }
            item {
                Section(stringResource(R.string.tuning_title)) {
                    Text(
                        stringResource(if (tuningSupported) R.string.tuning_desc else R.string.tuning_unsupported),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (tuningSupported) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    if (tuningSupported) {
                        ClickRow(stringResource(R.string.tuning_res), stringResource(R.string.tuning_res_value, tuning.res)) { dialog = DIALOG_RES }
                        ClickRow(
                            stringResource(R.string.tuning_fps),
                            if (tuning.fps == 0) stringResource(R.string.tuning_fps_value_default) else stringResource(R.string.tuning_fps_value, tuning.fps),
                        ) {
                            dialog = DIALOG_FPS
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.game_touch)) {
                    SwitchChoice(profile.touch, prefs.gameTouch) { save(profile.withTouch(it)) }
                }
            }
            item {
                Section(stringResource(R.string.game_overlay)) {
                    SwitchChoice(profile.overlay, prefs.gameOverlay) { save(profile.withOverlay(it)) }
                }
            }
            item {
                Section(stringResource(R.string.game_crosshair)) {
                    SwitchChoice(profile.crosshair, prefs.gameCrosshair) { save(profile.withCrosshair(it)) }
                    ClickRow(
                        stringResource(R.string.crosshair_settings),
                        stringResource(if (prefs.hasOwnCrosshair(pkg)) R.string.crosshair_style_own else R.string.crosshair_style_general),
                        onOpenCrosshair,
                    )
                }
            }
            if (modes.isNotEmpty()) {
                item {
                    Section(stringResource(R.string.game_color)) {
                        val follow = stringResource(R.string.color_follow)
                        RadioRow(
                            stringResource(R.string.profile_follow_game),
                            stringResource(R.string.profile_now, ColorModes.labelOf(modes, prefs.gameColorMode) ?: follow),
                            profile.color == GameProfiles.COLOR_GAME,
                        ) {
                            save(profile.withColor(GameProfiles.COLOR_GAME))
                        }
                        RadioRow(follow, null, profile.color == ColorModes.FOLLOW) { save(profile.withColor(ColorModes.FOLLOW)) }
                        for (m in modes) {
                            RadioRow(m.label, null, profile.color == m.value) { save(profile.withColor(m.value)) }
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = {
                        save(GameProfiles.Profile.DEFAULT)
                        if (!tuning.isDefault()) saveTuning(GameTuning.Tuning.DEFAULT)
                    },
                    enabled = !profile.isDefault(),
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text(stringResource(R.string.profile_reset))
                }
            }
        }
    }
    when (dialog) {
        DIALOG_RES ->
            ChoiceDialog(
                stringResource(R.string.tuning_res),
                GameTuning.RES.map {
                    it.toString() to
                        if (it == 100) stringResource(R.string.tuning_res_original, it) else stringResource(R.string.tuning_res_option, it)
                },
                tuning.res.toString(),
                onSelect = { saveTuning(tuning.withRes(it.toInt())) },
                onDismiss = { dialog = null },
            )
        DIALOG_FPS ->
            ChoiceDialog(
                stringResource(R.string.tuning_fps),
                GameTuning.FPS.map {
                    it.toString() to
                        if (it == 0) stringResource(R.string.tuning_fps_value_default) else stringResource(R.string.tuning_fps_value, it)
                },
                tuning.fps.toString(),
                onSelect = { saveTuning(tuning.withFps(it.toInt())) },
                onDismiss = { dialog = null },
            )
    }
}

private const val DIALOG_RES = "res"
private const val DIALOG_FPS = "fps"

/** Ikut Mode game (dengan nilainya sekarang) / Nyala / Mati. */
@Composable
private fun SwitchChoice(value: Int, game: Boolean, onSelect: (Int) -> Unit) {
    val on = stringResource(R.string.profile_on)
    val off = stringResource(R.string.profile_off)
    RadioRow(
        stringResource(R.string.profile_follow_game),
        stringResource(R.string.profile_now, if (game) on else off),
        value == GameProfiles.SWITCH_GAME,
    ) {
        onSelect(GameProfiles.SWITCH_GAME)
    }
    RadioRow(on, null, value == GameProfiles.ON) { onSelect(GameProfiles.ON) }
    RadioRow(off, null, value == GameProfiles.OFF) { onSelect(GameProfiles.OFF) }
}

@Composable
private fun thermalKeyLabel(key: String): String {
    val p = ThermalProfile.fromKeyOrNull(key) ?: return stringResource(R.string.game_thermal_follow)
    return thermalTitle(p)
}

private class ReportRow(val summary: GameSession.Summary, val label: String, val lines: List<String>)

/** Laporan sesi game tersimpan (10 terakhir), terbaru di atas. */
@Composable
internal fun GameReportsScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf<List<ReportRow>?>(null) }
    LaunchedEffect(reload) {
        rows =
            withContext(Dispatchers.IO) {
                GameSession.decodeList(controller.prefs.gameReports).map { r ->
                    ReportRow(r, GameReport.appLabel(context, r.pkg), GameReport.lines(context, r))
                }
            }
    }
    val fmt = remember { SimpleDateFormat("EEE dd/MM HH:mm", Locale.getDefault()) }
    val list = rows

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.reports_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.reports_recent)) {
                    if (list != null && list.isEmpty()) {
                        Text(
                            stringResource(R.string.reports_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                    if (list != null) {
                        for (row in list) {
                            Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(row.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    fmt.format(Date(row.summary.endedAt)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                for (line in row.lines) {
                                    Text(line, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
            if (!list.isNullOrEmpty()) {
                item {
                    OutlinedButton(
                        onClick = {
                            controller.prefs.gameReports = ""
                            reload++
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(stringResource(R.string.reports_clear))
                    }
                }
            }
        }
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ingres.parts.BugReport
import org.ingres.parts.ColorModeControl
import org.ingres.parts.NetCombo
import org.ingres.parts.ScreenOffDrain
import org.ingres.parts.SettingsBackup
import org.ingres.parts.logic.DailyUsage
import org.ingres.parts.logic.DrainReport
import org.ingres.parts.logic.HotBypass
import org.ingres.parts.logic.TempWarning
import androidx.compose.material3.Slider
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.BatteryInfo
import org.ingres.parts.logic.BypassGuard
import org.ingres.parts.logic.BatteryLog
import org.ingres.parts.logic.ColorModes
import org.ingres.parts.logic.TriggerAction

private const val TAG = "IngresParts"

/** Dialog pilihan tunggal. */
@Composable
internal fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            GlassDialogWindow()
            LazyColumn {
                items(options) { (key, label) ->
                    RadioRow(label, null, key == selected) {
                        onSelect(key)
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun triggerLabel(action: String): String =
    stringResource(
        when (action) {
            TriggerAction.VOLUME -> R.string.trigger_volume
            TriggerAction.OPEN_APP -> R.string.trigger_app
            TriggerAction.TORCH -> R.string.trigger_torch
            TriggerAction.CAMERA -> R.string.trigger_camera
            TriggerAction.SCREENSHOT -> R.string.trigger_screenshot
            TriggerAction.MEDIA -> R.string.trigger_media
            TriggerAction.RINGER -> R.string.trigger_ringer
            TriggerAction.LOCK -> R.string.trigger_lock
            else -> R.string.trigger_none
        },
    )

/** Nama aplikasi dari paket; paket kosong = "pilih aplikasi". */
@Composable
private fun appLabel(pkg: String): String {
    val context = LocalContext.current
    if (pkg.isEmpty()) return stringResource(R.string.trigger_app_pick)
    return remember(pkg) {
        try {
            val pm = context.packageManager
            pm.getApplicationInfo(pkg, android.content.pm.PackageManager.ApplicationInfoFlags.of(0L))
                .loadLabel(pm)
                .toString()
        } catch (e: Exception) {
            pkg
        }
    }
}

/** Deskripsi baris tombol: aksi, plus nama aplikasi untuk "Buka aplikasi". */
@Composable
private fun triggerDesc(action: String, pkg: String): String =
    if (action == TriggerAction.OPEN_APP) triggerLabel(action) + " · " + appLabel(pkg) else triggerLabel(action)

/**
 * Tombol bahu di luar game: aksi tombol atas, bawah, dan kombinasi keduanya.
 * @param onPickApp buka pemilih aplikasi untuk slot "upper" / "lower" / "combo"
 */
@Composable
internal fun TriggerActionRows(controller: PartsController, gameKeysOn: Boolean, onPickApp: (String) -> Unit, onOpenGlow: () -> Unit) {
    val prefs = controller.prefs
    var upper by remember { mutableStateOf(prefs.triggerUpper) }
    var lower by remember { mutableStateOf(prefs.triggerLower) }
    var combo by remember { mutableStateOf(prefs.triggerCombo) }
    var editing by remember { mutableStateOf<String?>(null) }
    Text(
        stringResource(R.string.trigger_outside_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
    )
    Text(
        stringResource(if (gameKeysOn) R.string.trigger_outside_desc else R.string.trigger_everywhere_desc),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    ClickRow(stringResource(R.string.trigger_upper), triggerDesc(upper, prefs.triggerApp("upper"))) { editing = "upper" }
    ClickRow(stringResource(R.string.trigger_lower), triggerDesc(lower, prefs.triggerApp("lower"))) { editing = "lower" }
    ClickRow(stringResource(R.string.trigger_combo), triggerDesc(combo, prefs.triggerApp("combo"))) { editing = "combo" }
    if (upper == TriggerAction.VOLUME || lower == TriggerAction.VOLUME) {
        Text(
            stringResource(R.string.trigger_volume_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    ClickRow(stringResource(R.string.glow_title), stringResource(R.string.glow_trigger_desc), onOpenGlow)
    val which = editing
    if (which != null) {
        // Volume (tekan/tahan) hanya untuk satu tombol, bukan kombinasi.
        val actions = if (which == "combo") TriggerAction.ALL.filter { it != TriggerAction.VOLUME } else TriggerAction.ALL.toList()
        ChoiceDialog(
            title =
                stringResource(
                    when (which) {
                        "upper" -> R.string.trigger_upper
                        "lower" -> R.string.trigger_lower
                        else -> R.string.trigger_combo
                    },
                ),
            options = actions.map { it to triggerLabel(it) },
            selected =
                when (which) {
                    "upper" -> upper
                    "lower" -> lower
                    else -> combo
                },
            onSelect = {
                when (which) {
                    "upper" -> {
                        upper = it; prefs.triggerUpper = it
                    }
                    "lower" -> {
                        lower = it; prefs.triggerLower = it
                    }
                    else -> {
                        combo = it; prefs.triggerCombo = it
                    }
                }
                controller.applyAll()
                // "Buka aplikasi" selalu minta pilih aplikasinya.
                if (it == TriggerAction.OPEN_APP) onPickApp(which)
            },
            onDismiss = { editing = null },
        )
    }
}

/** Tambahan Mode game: Game Toolbox, notifikasi pop-up, kunci kecerahan, mode warna saat game. */
@Composable
internal fun GameExtraRows(controller: PartsController, onOpenGlow: () -> Unit) {
    val prefs = controller.prefs
    val context = LocalContext.current
    var toolbox by remember { mutableStateOf(prefs.toolboxEnabled) }
    var headsUp by remember { mutableStateOf(prefs.gameHideHeadsUp) }
    var brightness by remember { mutableStateOf(prefs.gameLockBrightness) }
    var color by remember { mutableIntStateOf(prefs.gameColorMode) }
    var picking by remember { mutableStateOf(false) }
    val modes = remember { ColorModeControl.modes(context) }

    SwitchRow(stringResource(R.string.toolbox_title), stringResource(R.string.toolbox_desc), toolbox) {
        toolbox = it; prefs.toolboxEnabled = it; controller.applyAll()
    }
    if (toolbox) ClickRow(stringResource(R.string.glow_toolbox), stringResource(R.string.glow_toolbox_row), onOpenGlow)
    SwitchRow(stringResource(R.string.game_headsup), stringResource(R.string.game_headsup_desc), headsUp) {
        headsUp = it; prefs.gameHideHeadsUp = it; controller.applyAll()
    }
    SwitchRow(stringResource(R.string.game_brightness), stringResource(R.string.game_brightness_desc), brightness) {
        brightness = it; prefs.gameLockBrightness = it; controller.applyAll()
    }
    val shared = remember { controller.overrides.sharedWithGameSpace(prefs.games) }
    if (shared.isNotEmpty() && (headsUp || brightness)) {
        Text(
            stringResource(R.string.game_gamespace_note, shared.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
    if (modes.isNotEmpty()) {
        val follow = stringResource(R.string.color_follow)
        ClickRow(stringResource(R.string.game_color), ColorModes.labelOf(modes, color) ?: follow) { picking = true }
        if (picking) {
            val options = listOf(ColorModes.FOLLOW.toString() to follow) + modes.map { it.value.toString() to it.label }
            ChoiceDialog(
                title = stringResource(R.string.game_color),
                options = options,
                selected = color.toString(),
                onSelect = { color = it.toInt(); prefs.gameColorMode = color; controller.applyAll() },
                onDismiss = { picking = false },
            )
        }
    }
}

/** Mode warna layar (sama dengan Setelan > Tampilan > Warna). */
@Composable
internal fun ColorModeRow() {
    val context = LocalContext.current
    val modes = remember { ColorModeControl.modes(context) }
    if (modes.isEmpty()) return
    var current by remember { mutableIntStateOf(ColorModeControl.current(context)) }
    var picking by remember { mutableStateOf(false) }
    ClickRow(stringResource(R.string.color_mode), ColorModes.labelOf(modes, current) ?: "-") { picking = true }
    if (picking) {
        // Tetap terbuka saat mode ditekan, dengan warna contoh: kalau langsung tertutup, bedanya sulit
        // terlihat karena layar di belakang dialog gelap dan buram.
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.color_mode)) },
            text = {
                GlassDialogWindow()
                Column {
                    ColorSamples()
                    Text(
                        stringResource(R.string.color_mode_hint),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    LazyColumn {
                        items(modes) { mode ->
                            RadioRow(mode.label, colorModeDesc(mode.value), mode.value == current) {
                                ColorModeControl.set(context, mode.value)
                                current = ColorModeControl.current(context)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.close)) } },
        )
    }
}

/** Beda tiap mode menurut kalibrasi panel ingres (qdcm_calib_data: pemetaan gamut dan gamma). */
@Composable
private fun colorModeDesc(mode: Int): String? =
    when (mode) {
        256 -> stringResource(R.string.color_mode_256)
        257 -> stringResource(R.string.color_mode_257)
        258 -> stringResource(R.string.color_mode_258)
        267 -> stringResource(R.string.color_mode_267)
        268 -> stringResource(R.string.color_mode_268)
        269 -> stringResource(R.string.color_mode_269)
        else -> null
    }

/** Warna contoh: pelangi penuh, lalu kulit, langit, daun, dan jingga. */
@Composable
private fun ColorSamples() {
    Canvas(Modifier.fillMaxWidth().height(92.dp)) {
        val r = CornerRadius(12.dp.toPx())
        val gap = 6.dp.toPx()
        val top = size.height * 0.56f
        drawRoundRect(Brush.horizontalGradient(RAINBOW), size = Size(size.width, top - gap), cornerRadius = r)
        val w = (size.width - gap * (SAMPLES.size - 1)) / SAMPLES.size
        SAMPLES.forEachIndexed { i, c ->
            drawRoundRect(c, Offset(i * (w + gap), top), Size(w, size.height - top), r)
        }
    }
}

private val RAINBOW =
    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
private val SAMPLES =
    listOf(Color(0xFFE8B89A), Color(0xFFC68863), Color(0xFF5AA0E0), Color(0xFF4C9A3C), Color(0xFFF07C1E), Color(0xFFB0203A))

/** Cadangkan/pulihkan setelan dan laporan bug. */
@Composable
internal fun BackupReportSection(controller: PartsController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Bertahan saat halaman dimuat ulang sesudah pulih.
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val backupLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val done = withContext(Dispatchers.IO) { SettingsBackup.write(context, uri, controller.prefs) }
                status =
                    if (done == null) context.getString(R.string.backup_failed)
                    else context.getString(R.string.backup_done, backupSummary(context, done))
            }
        }
    val restoreLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val prefs = controller.prefs
                val tunings = prefs.gameTunings
                val combo = NetCombo.isOn(context, prefs)
                val size = screenSize(context)
                val done = withContext(Dispatchers.IO) { SettingsBackup.read(context, uri, prefs, size.width, size.height) }
                if (done == null) {
                    status = context.getString(R.string.restore_failed)
                } else {
                    status = context.getString(R.string.restore_done, backupSummary(context, done))
                    controller.applyRestored(tunings, combo)
                    UiTheme.photoVersion++
                    (context as? Activity)?.recreate()
                }
            }
        }

    Section(stringResource(R.string.section_backup)) {
        ClickRow(stringResource(R.string.backup_title), stringResource(R.string.backup_desc)) {
            backupLauncher.launch("ingres-parts-backup.txt")
        }
        ClickRow(stringResource(R.string.restore_title), stringResource(R.string.restore_desc)) {
            restoreLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
        }
        ClickRow(
            stringResource(R.string.report_title),
            stringResource(if (busy) R.string.report_busy else R.string.report_desc),
        ) {
            if (busy) return@ClickRow
            busy = true
            scope.launch {
                val uri = withContext(Dispatchers.IO) { BugReport.create(context, controller) }
                busy = false
                if (uri == null) {
                    status = context.getString(R.string.report_failed)
                } else {
                    status = context.getString(R.string.report_done, BugReport.FOLDER)
                    try {
                        context.startActivity(BugReport.shareIntent(context, uri))
                    } catch (e: Exception) {
                        Log.w(TAG, "Tidak ada aplikasi untuk berbagi", e)
                    }
                }
            }
        }
        status?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

/** Isi cadangan dalam satu baris, mis. "74 setelan, DPI per aplikasi (4), LED, foto latar". */
private fun backupSummary(ctx: Context, r: SettingsBackup.Result): String {
    val parts = mutableListOf(ctx.getString(R.string.backup_part_settings, r.settings))
    if (r.dpiApps >= 0) parts += ctx.getString(R.string.backup_part_dpi, r.dpiApps)
    if (r.perfApps >= 0) parts += ctx.getString(R.string.backup_part_perf, r.perfApps)
    if (r.leds) parts += ctx.getString(R.string.backup_part_leds)
    if (r.photo) parts += ctx.getString(R.string.backup_part_photo)
    return parts.joinToString(", ")
}

/** Satu sesi layar mati siap tampil: nama pelaku sudah dibaca di luar thread utama. */
private class DrainRow(val session: DrainReport.Session, val who: List<Pair<String, Double>>)

/** Halaman riwayat baterai: pemakaian saat layar mati, grafik 24 jam, dan sesi cas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BatteryHistoryScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    var samples by remember { mutableStateOf<List<BatteryLog.Sample>>(emptyList()) }
    var drains by remember { mutableStateOf<List<DrainRow>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var enabled by remember { mutableStateOf(controller.prefs.historyEnabled) }
    var drainAlert by remember { mutableStateOf(controller.prefs.drainAlertEnabled) }
    // Aplikasi pemakai baterai hari ini: (nama, mAh) dan total semua UID.
    var apps by remember { mutableStateOf<List<Pair<String, Double>>?>(null) }
    var appsTotal by remember { mutableStateOf(0.0) }
    LaunchedEffect(reload) {
        samples = withContext(Dispatchers.IO) { controller.history.snapshot() }
        withContext(Dispatchers.IO) {
            val u = controller.usage.readToday()
            appsTotal = u.values.sum()
            apps = DailyUsage.top(u, 6, 0.5).map { ScreenOffDrain.uidLabel(context, it.key) to it.value }
        }
        drains =
            withContext(Dispatchers.IO) {
                controller.drain.sessions().map { s ->
                    DrainRow(s, s.top.map { ScreenOffDrain.uidLabel(context, it.uid) to it.mah })
                }
            }
    }
    val sot = remember(samples) { ScreenTime.of(samples) }
    val sessions = remember(samples) { BatteryLog.sessions(samples) }
    val drain = remember(samples) { BatteryLog.idleDrainPerHour(samples) }
    val fmt = remember { SimpleDateFormat("EEE dd/MM HH:mm", Locale.getDefault()) }

    Scaffold(
        topBar = {
            PartsTopBar(stringResource(R.string.history_title), onBack)
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.sot_title)) {
                    InfoRow(stringResource(R.string.sot_today), hm(sot.today))
                    InfoRow(stringResource(R.string.sot_yesterday), hm(sot.yesterday))
                    if (sot.sinceUnplug >= 0) InfoRow(stringResource(R.string.sot_since_charge), hm(sot.sinceUnplug))
                    if (!sot.drainPerHour.isNaN()) {
                        InfoRow(
                            stringResource(R.string.sot_drain),
                            stringResource(R.string.sot_drain_value, String.format(Locale.getDefault(), "%.1f", sot.drainPerHour)),
                        )
                    }
                    Text(
                        stringResource(R.string.sot_week),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.segmentStart().padding(start = 16.dp, top = 8.dp),
                    )
                    WeekBars(sot.week, sot.weekStarts)
                }
            }
            item {
                Section(stringResource(R.string.apps_today_title)) {
                    val list = apps
                    if (list != null && list.isEmpty()) {
                        Text(
                            stringResource(R.string.apps_today_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    if (list != null) {
                        for ((name, mah) in list) {
                            val pct = if (appsTotal > 0) Math.round(mah * 100 / appsTotal).toInt() else 0
                            InfoRow(name, stringResource(R.string.apps_today_value, String.format(Locale.getDefault(), "%.0f", mah), pct))
                        }
                        if (list.isNotEmpty()) {
                            Text(
                                stringResource(R.string.apps_today_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.history_idle)) {
                    Text(
                        if (drain.isNaN()) stringResource(R.string.history_idle_wait)
                        else stringResource(R.string.history_idle_value, String.format(Locale.getDefault(), "%.1f", drain)),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
            item {
                Section(stringResource(R.string.drain_title)) {
                    if (drains.isEmpty()) {
                        Text(
                            stringResource(R.string.drain_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    for (d in drains.take(10)) {
                        val s = d.session
                        val minutes = (s.durationMs() / 60_000).toInt()
                        val boros = DrainReport.shouldAlert(s)
                        InfoRow(
                            fmt.format(Date(s.offAt)) + " · " + stringResource(R.string.duration_hm, minutes / 60, minutes % 60),
                            stringResource(
                                R.string.drain_session_value,
                                s.drop(),
                                String.format(Locale.getDefault(), "%.1f", s.perHour()),
                            ),
                        )
                        Text(
                            if (d.who.isEmpty()) stringResource(R.string.drain_session_no_who)
                            else stringResource(
                                R.string.drain_session_who,
                                d.who.joinToString(", ") {
                                    context.getString(R.string.drain_who_item, it.first, String.format(Locale.getDefault(), "%.0f", it.second))
                                },
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (boros) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                        )
                    }
                }
            }
            item {
                Section(stringResource(R.string.history_chart)) {
                    HistoryChart(samples)
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(stringResource(R.string.history_legend_level), color = LEVEL_COLOR, style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.history_legend_temp), color = TEMP_COLOR, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            item {
                Section(stringResource(R.string.history_sessions)) {
                    if (sessions.isEmpty()) {
                        Text(
                            stringResource(R.string.history_no_sessions),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                    for (s in sessions.take(20)) {
                        val minutes = (s.durationMs() / 60_000).toInt()
                        val temp = if (s.maxTemp10 == Int.MIN_VALUE) "-" else String.format(Locale.getDefault(), "%.1f°C", s.maxTemp10 / 10f)
                        InfoRow(
                            fmt.format(Date(s.start)),
                            stringResource(R.string.history_session_value, s.levelStart, s.levelEnd, minutes),
                        )
                        Text(
                            stringResource(R.string.history_session_detail, temp, s.maxCurrentMa),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                        )
                    }
                }
            }
            item {
                Section(stringResource(R.string.history_settings)) {
                    SwitchRow(stringResource(R.string.history_enable), stringResource(R.string.history_enable_desc), enabled) {
                        enabled = it; controller.prefs.historyEnabled = it
                    }
                    SwitchRow(stringResource(R.string.drain_alert_setting), stringResource(R.string.drain_alert_setting_desc), drainAlert) {
                        drainAlert = it; controller.prefs.drainAlertEnabled = it
                    }
                    OutlinedButton(
                        onClick = {
                            controller.history.clear()
                            controller.drain.clear()
                            reload++
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) { Text(stringResource(R.string.history_clear)) }
                }
            }
        }
    }
}

/** Waktu layar menyala dari riwayat baterai (BatteryLog). */
private class ScreenTime(
    val today: Long,
    val yesterday: Long,
    /** -1 = belum ada data cabut charger. */
    val sinceUnplug: Long,
    val drainPerHour: Double,
    val week: LongArray,
    val weekStarts: LongArray,
) {
    companion object {
        fun of(samples: List<BatteryLog.Sample>): ScreenTime {
            val tz = TimeZone.getDefault()
            val now = System.currentTimeMillis()
            val day = BatteryLog.dayStart(now, tz)
            val yesterday = BatteryLog.dayStart(day - 1, tz)
            val unplug = BatteryLog.lastUnplug(samples)
            val week = BatteryLog.screenOnPerDay(samples, now, tz, 7)
            val starts = LongArray(7)
            var d = day
            for (i in 6 downTo 0) {
                starts[i] = d
                d = BatteryLog.dayStart(d - 1, tz)
            }
            return ScreenTime(
                today = BatteryLog.screenOnMs(samples, day, now, now),
                yesterday = BatteryLog.screenOnMs(samples, yesterday, day, now),
                sinceUnplug = if (unplug > 0) BatteryLog.screenOnMs(samples, unplug, now, now) else -1,
                drainPerHour = BatteryLog.activeDrainPerHour(samples, if (unplug > 0) unplug else now - DAY_MS),
                week = week,
                weekStarts = starts,
            )
        }
    }
}

@Composable
private fun hm(ms: Long): String {
    val min = (ms / 60_000L).toInt()
    return stringResource(R.string.duration_hm, min / 60, min % 60)
}

/** Batang waktu layar menyala 7 hari (hari ini paling kanan), jam di atas batang. */
@Composable
private fun WeekBars(week: LongArray, starts: LongArray) {
    val fmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val maxMs = maxOf(week.maxOrNull() ?: 0L, 60 * 60_000L)
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (ms in week) {
                val h = ms / 3_600_000.0
                Text(
                    String.format(Locale.getDefault(), "%.1f", h),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
        Canvas(Modifier.fillMaxWidth().height(90.dp)) {
            val n = week.size
            val slot = size.width / n
            val bw = minOf(slot * 0.55f, 18.dp.toPx())
            for (i in 0 until n) {
                val cx = slot * i + slot / 2f
                drawRoundRect(track, Offset(cx - bw / 2, 0f), Size(bw, size.height), CornerRadius(bw / 2, bw / 2))
                val bh = size.height * (week[i].toFloat() / maxMs)
                if (bh > 0f) {
                    drawRoundRect(
                        if (i == n - 1) LEVEL_COLOR else LEVEL_COLOR.copy(alpha = 0.6f),
                        Offset(cx - bw / 2, size.height - bh),
                        Size(bw, bh),
                        CornerRadius(bw / 2, bw / 2),
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for (t in starts) {
                Text(
                    fmt.format(Date(t)),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(36.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private val LEVEL_COLOR = Color(0xFF7EDB7B)
private val TEMP_COLOR = Color(0xFFFFB74D)

/** Grafik 24 jam terakhir: persen baterai (0-100) dan suhu (20-50 °C). */
@Composable
private fun HistoryChart(samples: List<BatteryLog.Sample>) {
    val grid = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val now = System.currentTimeMillis()
            val from = now - DAY_MS
            for (i in 0..4) {
                val y = size.height * i / 4f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f)
            }
            val recent = samples.filter { it.time >= from }
            if (recent.size < 2) return@Canvas
            fun x(t: Long) = size.width * (t - from) / DAY_MS.toFloat()
            val level = Path()
            val temp = Path()
            var tempStarted = false
            recent.forEachIndexed { i, s ->
                val ly = size.height * (1f - s.level.coerceIn(0, 100) / 100f)
                if (i == 0) level.moveTo(x(s.time), ly) else level.lineTo(x(s.time), ly)
                if (s.temp10 != Int.MIN_VALUE) {
                    val c = (s.temp10 / 10f).coerceIn(20f, 50f)
                    val ty = size.height * (1f - (c - 20f) / 30f)
                    if (!tempStarted) {
                        temp.moveTo(x(s.time), ty)
                        tempStarted = true
                    } else {
                        temp.lineTo(x(s.time), ty)
                    }
                }
            }
            drawPath(level, LEVEL_COLOR, style = Stroke(width = 4f))
            drawPath(temp, TEMP_COLOR, style = Stroke(width = 3f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.history_24h_ago), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.history_now), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private const val DAY_MS = 24L * 60 * 60 * 1000

/** Status penjaga bypass (BypassGuard): berjalan, diperiksa, atau kenapa cas biasa dipakai. */
@Composable
internal fun BypassStatusRow(controller: PartsController, @Suppress("UNUSED_PARAMETER") tick: Int) {
    // tick hanya memicu gambar ulang supaya status terbaru dibaca.
    val g = controller.bypassGuard
    val ma = g.lastMa()
    val text =
        when (g.state()) {
            BypassGuard.CHECKING -> stringResource(R.string.bypass_checking)
            BypassGuard.ACTIVE ->
                when {
                    ma == BatteryInfo.UNKNOWN -> stringResource(R.string.bypass_active_unknown)
                    controller.hotBypassActive -> stringResource(R.string.bypass_active_hot, ma)
                    else -> stringResource(R.string.bypass_active, ma)
                }
            BypassGuard.NO_EFFECT -> stringResource(R.string.bypass_no_effect, ma)
            BypassGuard.WEAK_CHARGER -> stringResource(R.string.bypass_weak, ma)
            BypassGuard.LOW_BATTERY -> stringResource(R.string.bypass_low, controller.batteryLevel)
            else -> {
                val p = controller.prefs
                when {
                    !controller.plugged -> stringResource(R.string.bypass_wait_plug)
                    p.bypassEnabled && p.hotBypassEnabled -> stringResource(R.string.bypass_wait_game_or_hot, p.hotBypassTemp)
                    p.bypassEnabled -> stringResource(R.string.bypass_wait_game)
                    p.hotBypassEnabled -> stringResource(R.string.bypass_wait_hot, p.hotBypassTemp)
                    else -> stringResource(R.string.bypass_wait_game)
                }
            }
        }
    val warn = g.state() == BypassGuard.NO_EFFECT || g.state() == BypassGuard.WEAK_CHARGER
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/**
 * Baterai panas: bypass otomatis saat dicas (HotBypass) dan notifikasi peringatan suhu
 * (TempWarning). Status bypass ditampilkan di sini bila sakelar bypass utama mati.
 */
@Composable
internal fun HeatRows(controller: PartsController, tick: Int, showBypassStatus: Boolean) {
    val prefs = controller.prefs
    var hot by remember { mutableStateOf(prefs.hotBypassEnabled) }
    var hotTemp by remember { mutableIntStateOf(prefs.hotBypassTemp) }
    var warn by remember { mutableStateOf(prefs.tempWarnEnabled) }
    var warnTemp by remember { mutableIntStateOf(prefs.tempWarnTemp) }

    SwitchRow(
        stringResource(R.string.hot_bypass_title),
        stringResource(R.string.hot_bypass_desc, hotTemp, hotTemp - HotBypass.COOL_GAP),
        hot,
    ) {
        hot = it; prefs.hotBypassEnabled = it; controller.applyAll()
    }
    if (hot) {
        Text(
            stringResource(R.string.hot_bypass_temp, hotTemp),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Slider(
            value = hotTemp.toFloat(),
            onValueChange = { hotTemp = Math.round(it) },
            onValueChangeFinished = { prefs.hotBypassTemp = hotTemp; controller.applyAll() },
            valueRange = HotBypass.MIN_C.toFloat()..HotBypass.MAX_C.toFloat(),
            steps = HotBypass.MAX_C - HotBypass.MIN_C - 1,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        if (showBypassStatus) BypassStatusRow(controller, tick)
    }
    SwitchRow(
        stringResource(R.string.temp_warn_setting_title),
        stringResource(R.string.temp_warn_setting_desc),
        warn,
    ) {
        warn = it; prefs.tempWarnEnabled = it
    }
    if (warn) {
        Text(
            stringResource(R.string.temp_warn_setting_temp, warnTemp),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Slider(
            value = warnTemp.toFloat(),
            onValueChange = { warnTemp = Math.round(it) },
            onValueChangeFinished = { prefs.tempWarnTemp = warnTemp },
            valueRange = TempWarning.MIN_C.toFloat()..TempWarning.MAX_C.toFloat(),
            steps = TempWarning.MAX_C - TempWarning.MIN_C - 1,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.key
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.ingres.parts.BubbleLink
import org.ingres.parts.Notifier
import org.ingres.parts.BatteryReader
import org.ingres.parts.EntryPoints
import org.ingres.parts.JamesDspPreset
import org.ingres.parts.NetCombo
import org.ingres.parts.RomAnimations
import org.ingres.parts.PartsApplication
import org.ingres.parts.PartsController
import org.ingres.parts.GlassEffects
import org.ingres.parts.PerAppDpiStore
import org.ingres.parts.MaterialColor
import org.ingres.parts.MonetColors
import org.ingres.parts.R
import org.ingres.parts.SpeakerCleaner
import org.ingres.parts.StatusBarTwoRows
import org.ingres.parts.chargerKindRes
import org.ingres.parts.logic.BatteryInfo
import org.ingres.parts.logic.BreakReminder
import org.ingres.parts.logic.ChargeCurrent
import org.ingres.parts.logic.ChargePolicy
import org.ingres.parts.logic.CoolCharge
import org.ingres.parts.logic.GlassStyle
import org.ingres.parts.logic.PhotoBlur
import org.ingres.parts.logic.ThermalProfile

/** Halaman Ingres Parts, dibuka dari halaman utama Setelan. */
class PartsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as? PartsApplication
        val ready = app != null && app.isReady
        if (ready && app != null) UiTheme.load(this, app.parts.prefs)
        setContent {
            PartsTheme {
                SystemBars()
                GlassHost(if (ready && app != null) app.parts.prefs else null) {
                    if (!ready || app == null) NotReadyScreen()
                    else PartsNav(app.parts, app.speaker, intent?.getStringExtra(Notifier.EXTRA_SCREEN))
                }
            }
        }
    }
}

/** Ikon status bar putih di atas latar kaca (selalu gelap); tampilan Klasik mengikuti tema sistem. */
@Composable
private fun SystemBars() {
    val activity = LocalContext.current as? ComponentActivity ?: return
    val glass = UiTheme.isGlass
    LaunchedEffect(glass) {
        if (glass) {
            val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            activity.enableEdgeToEdge(dark, dark)
        } else {
            activity.enableEdgeToEdge()
        }
    }
}

@Composable
private fun PartsNav(controller: PartsController, speaker: SpeakerCleaner, startScreen: String?) {
    // Notifikasi boros saat layar mati membuka halaman Riwayat baterai langsung.
    // Notifikasi laporan sesi game membuka halaman Laporan sesi game.
    var screen by rememberSaveable {
        mutableStateOf(
            when (startScreen) {
                Notifier.SCREEN_HISTORY -> SCREEN_HISTORY
                Notifier.SCREEN_REPORTS -> SCREEN_REPORTS
                Notifier.SCREEN_CALIB -> SCREEN_CALIB
                else -> SCREEN_MAIN
            },
        )
    }
    // Kelompok yang terbuka di halaman utama (null = daftar kelompok). Kembali dari Riwayat baterai
    // (mis. dibuka dari notifikasi) masuk ke kelompok Baterai, dari Laporan sesi game ke Mode game.
    var group by rememberSaveable {
        mutableStateOf<String?>(
            when (startScreen) {
                Notifier.SCREEN_HISTORY -> GROUP_BATTERY
                Notifier.SCREEN_BATTERY -> GROUP_BATTERY
                Notifier.SCREEN_CALIB -> GROUP_BATTERY
                Notifier.SCREEN_REPORTS -> GROUP_GAME
                else -> null
            },
        )
    }
    var games by remember { mutableStateOf(controller.prefs.games) }
    var profiled by remember { mutableStateOf(controller.prefs.gameProfiles.keys) }
    var appSlot by rememberSaveable { mutableStateOf("upper") }
    // Game yang sedang diatur profilnya (halaman Profil game).
    var profilePkg by rememberSaveable { mutableStateOf("") }
    var profileLabel by rememberSaveable { mutableStateOf("") }
    // Halaman Crosshair: dari Mode game (gaya umum) atau dari Profil game (gaya game itu).
    var crosshairFromProfile by rememberSaveable { mutableStateOf(false) }
    // Pindah layar (pilih game, riwayat baterai, pilih aplikasi) bergeser halus seperti Setelan.
    AnimatedContent(
        targetState = screen,
        // Profil game -> daftar game = mundur, walau daftar game bukan halaman utama.
        transitionSpec = {
            pageTransform(
                forward =
                    targetState != SCREEN_MAIN &&
                        !(initialState == SCREEN_PROFILE && targetState == SCREEN_GAMES) &&
                        initialState != SCREEN_CROSSHAIR,
            )
        },
        label = "screen",
    ) { shown ->
    when (shown) {
        SCREEN_APP -> {
            BackHandler { screen = SCREEN_MAIN }
            val current = controller.prefs.triggerApp(appSlot)
            GamePickerScreen(
                selected = if (current.isEmpty()) emptySet() else setOf(current),
                onToggle = { pkg, _ ->
                    controller.prefs.setTriggerApp(appSlot, pkg)
                    screen = SCREEN_MAIN
                },
                onBack = { screen = SCREEN_MAIN },
                title = R.string.trigger_app_pick,
                single = true,
            )
        }
        SCREEN_GAMES -> {
            BackHandler { screen = SCREEN_MAIN }
            GamePickerScreen(
                selected = games,
                onToggle = { pkg, on ->
                    val next = if (on) games + pkg else games - pkg
                    controller.prefs.games = next
                    games = controller.prefs.games
                    controller.applyAll()
                },
                onBack = { screen = SCREEN_MAIN },
                profiled = profiled,
                onConfigure = { pkg, label ->
                    profilePkg = pkg
                    profileLabel = label
                    screen = SCREEN_PROFILE
                },
            )
        }
        SCREEN_PROFILE -> {
            val back = {
                profiled = controller.prefs.gameProfiles.keys
                screen = SCREEN_GAMES
            }
            BackHandler { back() }
            GameProfileScreen(
                controller,
                profilePkg,
                profileLabel,
                onBack = back,
                onOpenCrosshair = {
                    crosshairFromProfile = true
                    screen = SCREEN_CROSSHAIR
                },
            )
        }
        SCREEN_CROSSHAIR -> {
            val back = { screen = if (crosshairFromProfile) SCREEN_PROFILE else SCREEN_MAIN }
            BackHandler { back() }
            CrosshairScreen(
                controller,
                if (crosshairFromProfile) profilePkg else null,
                if (crosshairFromProfile) profileLabel else null,
                onBack = back,
            )
        }
        SCREEN_REPORTS -> {
            BackHandler { screen = SCREEN_MAIN }
            GameReportsScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_HISTORY -> {
            BackHandler { screen = SCREEN_MAIN }
            BatteryHistoryScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_CHARGE_ANIM -> {
            BackHandler { screen = SCREEN_MAIN }
            ChargeAnimScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_MATERIAL -> {
            BackHandler { screen = SCREEN_MAIN }
            MaterialColorScreen(controller, onOpenPalette = { screen = SCREEN_PALETTE }, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_PALETTE -> {
            BackHandler { screen = SCREEN_MATERIAL }
            MonetPaletteScreen(controller, onBack = { screen = SCREEN_MATERIAL })
        }
        SCREEN_SCREEN_OFF -> {
            BackHandler { screen = SCREEN_MAIN }
            ScreenOffAnimScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_CLEANER -> {
            BackHandler { screen = SCREEN_MAIN }
            CleanerScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_CALIB -> {
            BackHandler { screen = SCREEN_MAIN }
            CalibrationScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_INFO -> {
            BackHandler { screen = SCREEN_MAIN }
            InfoOverlayScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_STATUS_BAR -> {
            BackHandler { screen = SCREEN_MAIN }
            StatusBarRowsScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_PER_APP_DPI -> {
            BackHandler { screen = SCREEN_MAIN }
            PerAppDpiScreen(onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_GLASS -> GlassEffectsScreen(controller, onBack = { screen = SCREEN_MAIN })
        SCREEN_GLOW -> {
            BackHandler { screen = SCREEN_MAIN }
            GlowScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_BUBBLE -> {
            BackHandler { screen = SCREEN_MAIN }
            BubbleScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_FREEZE -> FreezeScreen(controller, onBack = { screen = SCREEN_MAIN })
        SCREEN_ABOUT -> {
            BackHandler { screen = SCREEN_MAIN }
            AboutScreen(onBack = { screen = SCREEN_MAIN })
        }
        SCREEN_LOOK -> {
            BackHandler { screen = SCREEN_MAIN }
            AppearanceScreen(controller, onBack = { screen = SCREEN_MAIN })
        }
        else -> {
            // Kembali dari kelompok ditangani MainScreen (gestur kembali prediktif).
            MainScreen(
                controller,
                speaker,
                games.size,
                openGroup = group,
                onOpenGroup = { group = it },
                onBack = { group = null },
                onOpenPicker = { screen = SCREEN_GAMES },
                onOpenHistory = { screen = SCREEN_HISTORY },
                onOpenReports = { screen = SCREEN_REPORTS },
                onOpenChargeAnim = { screen = SCREEN_CHARGE_ANIM },
                onOpenMaterialColor = { screen = SCREEN_MATERIAL },
                onOpenPalette = { screen = SCREEN_PALETTE },
                onOpenScreenOff = { screen = SCREEN_SCREEN_OFF },
                onOpenCleaner = { screen = SCREEN_CLEANER },
                onOpenCalibration = { screen = SCREEN_CALIB },
                onOpenInfoOverlay = { screen = SCREEN_INFO },
                onOpenStatusBar = { screen = SCREEN_STATUS_BAR },
                onOpenPerAppDpi = { screen = SCREEN_PER_APP_DPI },
                onOpenGlass = { screen = SCREEN_GLASS },
                onOpenAppearance = { screen = SCREEN_LOOK },
                onOpenFreeze = { screen = SCREEN_FREEZE },
                onOpenAbout = { screen = SCREEN_ABOUT },
                onOpenBubble = { screen = SCREEN_BUBBLE },
                onOpenGlow = { screen = SCREEN_GLOW },
                onOpenCrosshair = {
                    crosshairFromProfile = false
                    screen = SCREEN_CROSSHAIR
                },
                profileCount = profiled.count { it in games },
                onPickApp = {
                    appSlot = it
                    screen = SCREEN_APP
                },
            )
        }
    }
    }
}

private const val SCREEN_MAIN = "main"
private const val SCREEN_GAMES = "games"
private const val SCREEN_HISTORY = "history"
private const val SCREEN_APP = "app"
private const val SCREEN_PROFILE = "profile"
private const val SCREEN_REPORTS = "reports"
private const val SCREEN_CROSSHAIR = "crosshair"
private const val SCREEN_CHARGE_ANIM = "charge_anim"
private const val SCREEN_MATERIAL = "material_color"
private const val SCREEN_PALETTE = "monet_palette"
private const val SCREEN_SCREEN_OFF = "screen_off_anim"
private const val SCREEN_CLEANER = "cleaner"
private const val SCREEN_CALIB = "calibration"
private const val SCREEN_INFO = "info_overlay"
private const val SCREEN_STATUS_BAR = "status_bar"
private const val SCREEN_PER_APP_DPI = "per_app_dpi"
private const val SCREEN_LOOK = "appearance"
private const val SCREEN_FREEZE = "freeze"
private const val SCREEN_ABOUT = "about"
private const val SCREEN_BUBBLE = "bubble"
private const val SCREEN_GLOW = "glow"
private const val SCREEN_GLASS = "glass"

/** Entri pencarian fitur: judul, keterangan (untuk pencocokan), kelompok, dan halaman yang dibuka. */
private class SearchEntry(val title: Int, val group: String, val screen: String? = null, val desc: Int? = null)

private fun searchEntries(ctx: Context): List<SearchEntry> {
    val b = GROUP_BATTERY
    val g = GROUP_GAME
    val d = GROUP_DISPLAY
    val t = GROUP_TOOLS
    val list =
        mutableListOf(
            SearchEntry(R.string.section_battery_info, b, desc = R.string.info_health),
            SearchEntry(R.string.charge_optimal, b, desc = R.string.charge_optimal_desc),
            SearchEntry(R.string.charge_limit, b),
            SearchEntry(R.string.bypass_title, b, desc = R.string.bypass_desc),
            SearchEntry(R.string.power_limit_title, b, desc = R.string.power_limit_desc),
            SearchEntry(R.string.cool_title, b),
            SearchEntry(R.string.hot_bypass_title, b),
            SearchEntry(R.string.temp_warn_setting_title, b),
            SearchEntry(R.string.charge_notif_setting_title, b, desc = R.string.charge_notif_setting_desc),
            SearchEntry(R.string.history_title, b, SCREEN_HISTORY, R.string.history_link_desc),
            SearchEntry(R.string.calib_title, b, SCREEN_CALIB, R.string.calib_intro),
            SearchEntry(R.string.section_thermal, GROUP_THERMAL),
            SearchEntry(R.string.game_list, g, SCREEN_GAMES),
            SearchEntry(R.string.game_touch, g, desc = R.string.game_touch_desc),
            SearchEntry(R.string.game_overlay, g, desc = R.string.game_overlay_desc),
            SearchEntry(R.string.overlay_ping, g, desc = R.string.overlay_ping_desc),
            SearchEntry(R.string.game_crosshair, g, desc = R.string.game_crosshair_desc),
            SearchEntry(R.string.crosshair_settings, g, SCREEN_CROSSHAIR),
            SearchEntry(R.string.break_setting, g),
            SearchEntry(R.string.toolbox_title, g, desc = R.string.toolbox_desc),
            SearchEntry(R.string.game_headsup, g, desc = R.string.game_headsup_desc),
            SearchEntry(R.string.game_brightness, g, desc = R.string.game_brightness_desc),
            SearchEntry(R.string.game_report, g, desc = R.string.game_report_desc),
            SearchEntry(R.string.reports_title, g, SCREEN_REPORTS),
            SearchEntry(R.string.section_triggers, GROUP_TRIGGERS),
            SearchEntry(R.string.trigger_outside_title, GROUP_TRIGGERS),
            SearchEntry(R.string.glow_title, GROUP_TRIGGERS, SCREEN_GLOW, R.string.glow_trigger_desc),
            SearchEntry(R.string.look_title, d, SCREEN_LOOK, R.string.look_desc),
            SearchEntry(R.string.mc_title, d, SCREEN_MATERIAL),
            SearchEntry(R.string.so_title, d, SCREEN_SCREEN_OFF),
            SearchEntry(R.string.io_title, d, SCREEN_INFO, R.string.io_desc),
            SearchEntry(R.string.color_mode, d),
            SearchEntry(R.string.flat_title, d, desc = R.string.flat_desc),
            SearchEntry(R.string.touch_always_title, d, desc = R.string.touch_always_desc),
            SearchEntry(R.string.net_combo_title, t, desc = R.string.net_combo_desc),
            SearchEntry(R.string.idle_radios_title, t, desc = R.string.idle_radios_desc),
            SearchEntry(R.string.ram_tidy_title, t, desc = R.string.ram_tidy_desc),
            SearchEntry(R.string.freeze_title, t, SCREEN_FREEZE, R.string.freeze_intro),
            SearchEntry(R.string.cache_title, t, SCREEN_CLEANER),
            SearchEntry(R.string.clean_title, t, desc = R.string.clean_desc),
            SearchEntry(R.string.backup_title, t, desc = R.string.backup_desc),
            SearchEntry(R.string.restore_title, t),
            SearchEntry(R.string.report_title, t, desc = R.string.report_desc),
            SearchEntry(R.string.about_title, GROUP_MORE, SCREEN_ABOUT, R.string.about_license_own),
        )
    if (!RomAnimations.romHasChargeAnim) list += SearchEntry(R.string.charge_anim_title, b, SCREEN_CHARGE_ANIM)
    if (MonetColors.isSupported(ctx)) list += SearchEntry(R.string.mp_title, d, SCREEN_PALETTE, R.string.mp_desc)
    if (PerAppDpiStore.isSupported(ctx)) list += SearchEntry(R.string.dpi_title, d, SCREEN_PER_APP_DPI, R.string.dpi_desc)
    if (GlassEffects.isSupported) list += SearchEntry(R.string.gx_title, d, SCREEN_GLASS, R.string.gx_desc)
    if (BubbleLink.isSupported(ctx)) list += SearchEntry(R.string.bubble_title, d, SCREEN_BUBBLE, R.string.bubble_edge_desc)
    if (StatusBarTwoRows.isSupported(ctx)) list += SearchEntry(R.string.sb_title, d, SCREEN_STATUS_BAR, R.string.sb_desc)
    return list
}

// Kelompok halaman utama.
private const val GROUP_BATTERY = "battery"
private const val GROUP_THERMAL = "thermal"
private const val GROUP_GAME = "game"
private const val GROUP_TRIGGERS = "triggers"
private const val GROUP_DISPLAY = "display"
private const val GROUP_TOOLS = "tools"
private const val GROUP_MORE = "more"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(
    controller: PartsController,
    speaker: SpeakerCleaner,
    gameCount: Int,
    openGroup: String?,
    onOpenGroup: (String) -> Unit,
    onBack: () -> Unit,
    onOpenPicker: () -> Unit,
    onOpenHistory: () -> Unit,
    onPickApp: (String) -> Unit,
    onOpenReports: () -> Unit = {},
    profileCount: Int = 0,
    onOpenCrosshair: () -> Unit = {},
    onOpenChargeAnim: () -> Unit = {},
    onOpenMaterialColor: () -> Unit = {},
    onOpenPalette: () -> Unit = {},
    onOpenScreenOff: () -> Unit = {},
    onOpenCleaner: () -> Unit = {},
    onOpenCalibration: () -> Unit = {},
    onOpenInfoOverlay: () -> Unit = {},
    onOpenStatusBar: () -> Unit = {},
    onOpenPerAppDpi: () -> Unit = {},
    onOpenGlass: () -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenFreeze: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onOpenBubble: () -> Unit = {},
    onOpenGlow: () -> Unit = {},
) {
    val prefs = controller.prefs
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Pencarian fitur: indeks dibuat sekali (judul + keterangan + nama kelompok).
    val searchIndex =
        remember {
            searchEntries(context).map { e ->
                val text = listOfNotNull(context.getString(e.title), e.desc?.let { context.getString(it) }, context.getString(groupTitle(e.group)))
                e to text.joinToString(" ")
            }
        }

    var chargeMode by remember { mutableStateOf(prefs.chargeMode) }
    var chargeLimit by remember { mutableIntStateOf(prefs.chargeLimit) }
    var bypass by remember { mutableStateOf(prefs.bypassEnabled) }
    var bypassGameOnly by remember { mutableStateOf(prefs.bypassGameOnly) }
    var cool by remember { mutableStateOf(prefs.coolEnabled) }
    var coolTemp by remember { mutableIntStateOf(prefs.coolTemp) }
    var powerLimit by remember { mutableStateOf(prefs.powerLimitEnabled) }
    var powerWatts by remember { mutableIntStateOf(prefs.powerLimitWatts) }
    var chargeNotif by remember { mutableStateOf(prefs.chargeNotifEnabled) }
    var thermalBase by remember { mutableStateOf(prefs.thermalBase) }
    var thermalGame by remember { mutableStateOf(prefs.thermalGame) }
    var touch by remember { mutableStateOf(prefs.gameTouch) }
    var touchAlways by remember { mutableStateOf(prefs.touchAlways) }
    var overlay by remember { mutableStateOf(prefs.gameOverlay) }
    var ping by remember { mutableStateOf(prefs.overlayPing) }
    var crosshairOn by remember { mutableStateOf(prefs.gameCrosshair) }
    var breakMinutes by remember { mutableIntStateOf(prefs.breakMinutes) }
    var breakDialog by remember { mutableStateOf(false) }
    var gameReport by remember { mutableStateOf(prefs.gameReport) }
    var preview by remember { mutableStateOf(false) }
    var flat by remember { mutableStateOf(prefs.flatMode) }
    var gameKeys by remember { mutableStateOf(prefs.gameKeysEnabled) }
    val hasGameKeys = remember { EntryPoints.isInstalled(context, EntryPoints.GAMEKEYS_PKG) }
    var cleaning by remember { mutableStateOf(speaker.isRunning) }

    // Status baterai diperbarui tiap 2 detik selama halaman terbuka.
    var statusTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            statusTick++
        }
    }
    // Info baterai: node qcom-battery dibaca lewat ADSP, jadi di luar thread utama.
    var battInfo by remember { mutableStateOf<BatteryReader.Snapshot?>(null) }
    LaunchedEffect(controller) {
        while (true) {
            battInfo =
                withContext(Dispatchers.IO) {
                    try {
                        controller.battery.read()
                    } catch (e: Exception) {
                        Log.w(TAG, "Gagal membaca info baterai", e)
                        null
                    }
                }
            delay(2000)
        }
    }
    DisposableEffect(speaker) {
        speaker.onStateChanged = { cleaning = it }
        onDispose {
            speaker.onStateChanged = null
            // Tutup pratinjau; overlay mode game yang sedang aktif tetap tampil.
            controller.previewOverlay(false)
        }
    }

    fun applied() = controller.applyAll()

    // Buka/tutup kelompok bergeser halus seperti Setelan. Gestur kembali prediktif: halaman ikut
    // jari saat digeser dari tepi, dilepas = kembali, dibatalkan = halaman kembali ke tempatnya.
    val pages = remember { SeekableTransitionState(openGroup) }
    LaunchedEffect(openGroup) { pages.animateTo(openGroup) }
    val scope = rememberCoroutineScope()
    PredictiveBackHandler(enabled = openGroup != null) { progress ->
        try {
            progress.collect { event -> pages.seekTo(event.progress, targetState = null) }
            onBack()
        } catch (e: kotlinx.coroutines.CancellationException) {
            scope.launch { pages.animateTo(pages.currentState) }
            throw e
        }
    }
    // Posisi gulir halaman utama tetap saat kembali dari kelompok.
    val homeList = rememberLazyListState()
    rememberTransition(pages, label = "group").AnimatedContent(
        transitionSpec = { pageTransform(forward = targetState != null) },
    ) { group ->
    Scaffold(
        topBar = {
            // Halaman utama memakai judul besar gaya dasbor; bilah atas hanya di halaman kelompok.
            if (group != null) {
                PartsTopBar(stringResource(groupTitle(group)), onBack)
            }
        },
    ) { padding ->
      // Tiap kelompok mulai dari atas.
      key(group) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            state = if (group == null) homeList else rememberLazyListState(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (group == null) {
                // Halaman utama gaya dasbor (seperti Setelan RROS). statusTick dibaca supaya
                // baterai dan suhu ikut diperbarui tiap 2 detik.
                item { DashboardHeader(stringResource(R.string.app_name), onOpenAppearance) }
                item { FeatureSearchField(searchQuery) { searchQuery = it } }
                if (searchQuery.isNotBlank()) {
                    item {
                        val hits =
                            searchIndex.filter { searchMatches(searchQuery, it.second) }.map { (e, _) ->
                                SearchHit(context.getString(e.title), context.getString(groupTitle(e.group))) {
                                    searchQuery = ""
                                    when (e.screen) {
                                        SCREEN_HISTORY -> onOpenHistory()
                                        SCREEN_REPORTS -> onOpenReports()
                                        SCREEN_CHARGE_ANIM -> onOpenChargeAnim()
                                        SCREEN_MATERIAL -> onOpenMaterialColor()
                                        SCREEN_PALETTE -> onOpenPalette()
                                        SCREEN_SCREEN_OFF -> onOpenScreenOff()
                                        SCREEN_CLEANER -> onOpenCleaner()
                                        SCREEN_CALIB -> onOpenCalibration()
                                        SCREEN_INFO -> onOpenInfoOverlay()
                                        SCREEN_STATUS_BAR -> onOpenStatusBar()
                                        SCREEN_PER_APP_DPI -> onOpenPerAppDpi()
                                        SCREEN_GLASS -> onOpenGlass()
                                        SCREEN_LOOK -> onOpenAppearance()
                                        SCREEN_FREEZE -> onOpenFreeze()
                                        SCREEN_ABOUT -> onOpenAbout()
                                        SCREEN_BUBBLE -> onOpenBubble()
                                        SCREEN_GLOW -> onOpenGlow()
                                        SCREEN_CROSSHAIR -> onOpenCrosshair()
                                        SCREEN_GAMES -> onOpenPicker()
                                        else -> onOpenGroup(e.group)
                                    }
                                }
                            }
                        FeatureSearchResults(hits)
                    }
                } else {
                item {
                    val level = statusTick.let { controller.batteryLevel }
                    val thermalProfile = ThermalProfile.fromKeyOrNull(thermalBase) ?: ThermalProfile.HARIAN
                    val thermalName = thermalTitle(thermalProfile)
                    val tempC = battInfo?.tempC
                    // Nama seperti di Setelan > Tentang ponsel (mis. "Redmi K50 Gaming"), bukan
                    // nomor model 21121210G: nama perangkat, lalu nama pasar, lalu model.
                    val deviceName = remember {
                        android.provider.Settings.Global.getString(
                            context.contentResolver, android.provider.Settings.Global.DEVICE_NAME,
                        )?.takeIf { it.isNotBlank() }
                            ?: android.os.SystemProperties.get("ro.product.marketname").takeIf { it.isNotBlank() }
                            ?: android.os.Build.MODEL
                    }
                    DashboardHero(
                        title = deviceName,
                        subtitle = stringResource(R.string.dash_subtitle, android.os.Build.VERSION.RELEASE, android.os.Build.DEVICE),
                        batteryLabel = stringResource(R.string.dash_battery),
                        batteryValue = if (level >= 0) "$level%" else "—",
                        batteryFraction = if (level >= 0) level / 100f else 0f,
                        batteryState = if (level >= 0) stringResource(batteryStateRes(controller)) else "",
                        onBattery = { onOpenGroup(GROUP_BATTERY) },
                        tempLabel = stringResource(R.string.dash_temp),
                        tempValue = if (tempC != null) String.format(java.util.Locale.getDefault(), "%.1f°C", tempC) else "—",
                        tempFraction = if (tempC != null) (tempC - 20f) / 30f else 0f,
                        tempState = stringResource(R.string.group_thermal_desc, thermalName),
                        onTemp = { onOpenGroup(GROUP_THERMAL) },
                        toggles = listOf(
                            QuickToggle(R.drawable.ic_group_game, stringResource(R.string.qt_game), gameCount > 0, isSwitch = false) {
                                onOpenGroup(GROUP_GAME)
                            },
                            QuickToggle(R.drawable.ic_qt_bypass, stringResource(R.string.qt_bypass), bypass, isSwitch = true) {
                                bypass = !bypass; prefs.bypassEnabled = bypass; applied()
                            },
                            QuickToggle(R.drawable.ic_qt_cool, stringResource(R.string.qt_cool), cool, isSwitch = true) {
                                cool = !cool; prefs.coolEnabled = cool; applied()
                            },
                            QuickToggle(R.drawable.ic_qt_overlay, stringResource(R.string.qt_overlay), overlay, isSwitch = true) {
                                overlay = !overlay; prefs.gameOverlay = overlay; applied()
                            },
                        ),
                    )
                }
                item {
                    val level = statusTick.let { controller.batteryLevel }
                    val thermalProfile = ThermalProfile.fromKeyOrNull(thermalBase) ?: ThermalProfile.HARIAN
                    val thermalName = thermalTitle(thermalProfile)
                    DashboardGrid(
                        listOf(
                            DashTile(
                                R.drawable.ic_group_battery,
                                stringResource(R.string.group_battery),
                                stringResource(R.string.group_battery_desc),
                                TileArt.Bar(if (level >= 0) level / 100f else 0f),
                            ) { onOpenGroup(GROUP_BATTERY) },
                            DashTile(
                                R.drawable.ic_group_thermal,
                                stringResource(R.string.group_thermal),
                                stringResource(R.string.group_thermal_desc, thermalName),
                                TileArt.Dots(thermalProfile.ordinal + 1, ThermalProfile.values().size),
                            ) { onOpenGroup(GROUP_THERMAL) },
                            DashTile(
                                R.drawable.ic_group_game,
                                stringResource(R.string.group_game),
                                stringResource(R.string.group_game_desc, gameCount),
                                TileArt.Badge(stringResource(R.string.dash_games, gameCount)),
                            ) { onOpenGroup(GROUP_GAME) },
                            DashTile(
                                R.drawable.ic_group_triggers,
                                stringResource(R.string.group_triggers),
                                stringResource(R.string.group_triggers_desc),
                                TileArt.Pills(hasGameKeys && gameKeys),
                            ) { onOpenGroup(GROUP_TRIGGERS) },
                            DashTile(
                                R.drawable.ic_group_display,
                                stringResource(R.string.group_display),
                                stringResource(R.string.group_display_desc),
                                TileArt.Lines(if (flat) 0.8f else 0.4f, if (touchAlways) 0.9f else 0.5f),
                            ) { onOpenGroup(GROUP_DISPLAY) },
                            DashTile(
                                null,
                                stringResource(R.string.group_tools),
                                stringResource(R.string.group_tools_desc),
                                TileArt.Grid,
                            ) { onOpenGroup(GROUP_TOOLS) },
                        ),
                    )
                }
                item {
                    val more = remember { EntryPoints.FEATURES.filter { EntryPoints.intentFor(context, it) != null } }
                    if (more.isNotEmpty()) {
                        DashboardWideRow(
                            R.drawable.ic_group_more,
                            stringResource(R.string.group_more),
                            more.map { stringResource(it.title) }.joinToString(", "),
                        ) {
                            onOpenGroup(GROUP_MORE)
                        }
                    }
                }
                item {
                    val version = remember { partsVersion(context) }
                    DashboardWideRow(
                        R.drawable.ic_ui_about,
                        stringResource(R.string.about_title),
                        stringResource(R.string.about_version, version) + " · " + stringResource(R.string.about_by),
                        onOpenAbout,
                    )
                }
                }
            }

            if (group == GROUP_BATTERY) battInfo?.let { info ->
                item {
                    Section(stringResource(R.string.section_battery_info)) { BatteryInfoRows(info) }
                }
            }

            if (group == GROUP_BATTERY) item {
                Section(stringResource(R.string.section_battery)) {
                    BatteryStatus(controller, statusTick)
                    RadioRow(stringResource(R.string.charge_normal), stringResource(R.string.charge_normal_desc),
                        chargeMode == ChargePolicy.MODE_NORMAL) {
                        chargeMode = ChargePolicy.MODE_NORMAL; prefs.chargeMode = chargeMode; applied()
                    }
                    RadioRow(stringResource(R.string.charge_optimal), stringResource(R.string.charge_optimal_desc),
                        chargeMode == ChargePolicy.MODE_OPTIMAL80) {
                        chargeMode = ChargePolicy.MODE_OPTIMAL80; prefs.chargeMode = chargeMode; applied()
                    }
                    RadioRow(
                        stringResource(R.string.charge_limit),
                        stringResource(R.string.charge_limit_desc, chargeLimit, chargeLimit - ChargePolicy.RESUME_GAP),
                        chargeMode == ChargePolicy.MODE_LIMIT,
                    ) {
                        chargeMode = ChargePolicy.MODE_LIMIT; prefs.chargeMode = chargeMode; applied()
                    }
                    if (chargeMode == ChargePolicy.MODE_LIMIT) {
                        Slider(
                            value = chargeLimit.toFloat(),
                            onValueChange = { chargeLimit = (Math.round(it / 5f) * 5) },
                            onValueChangeFinished = { prefs.chargeLimit = chargeLimit; applied() },
                            valueRange = ChargePolicy.MIN_LIMIT.toFloat()..ChargePolicy.MAX_LIMIT.toFloat(),
                            steps = (ChargePolicy.MAX_LIMIT - ChargePolicy.MIN_LIMIT) / 5 - 1,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    SwitchRow(stringResource(R.string.bypass_title), stringResource(R.string.bypass_desc), bypass) {
                        bypass = it; prefs.bypassEnabled = it; applied()
                    }
                    if (bypass) {
                        SwitchRow(stringResource(R.string.bypass_game_only), null, bypassGameOnly) {
                            bypassGameOnly = it; prefs.bypassGameOnly = it; applied()
                        }
                        BypassStatusRow(controller, statusTick)
                    }
                    SwitchRow(
                        stringResource(R.string.power_limit_title),
                        stringResource(R.string.power_limit_desc),
                        powerLimit,
                    ) {
                        powerLimit = it; prefs.powerLimitEnabled = it; applied()
                    }
                    if (powerLimit) {
                        Text(
                            stringResource(R.string.power_limit_value, powerWatts, ChargeCurrent.powerCapMa(powerWatts)),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Slider(
                            value = powerWatts.toFloat(),
                            onValueChange = { powerWatts = ChargeCurrent.clampWatts(Math.round(it)) },
                            onValueChangeFinished = { prefs.powerLimitWatts = powerWatts; applied() },
                            valueRange = ChargeCurrent.MIN_W.toFloat()..ChargeCurrent.MAX_W.toFloat(),
                            steps = (ChargeCurrent.MAX_W - ChargeCurrent.MIN_W) / ChargeCurrent.STEP_W - 1,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    SwitchRow(
                        stringResource(R.string.cool_title),
                        stringResource(R.string.cool_desc, coolTemp, coolTemp + CoolCharge.VERY_HOT_STEP),
                        cool,
                    ) {
                        cool = it; prefs.coolEnabled = it; applied()
                    }
                    if (cool) {
                        Text(
                            stringResource(R.string.cool_temp, coolTemp),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Slider(
                            value = coolTemp.toFloat(),
                            onValueChange = { coolTemp = Math.round(it) },
                            onValueChangeFinished = { prefs.coolTemp = coolTemp; applied() },
                            valueRange = CoolCharge.MIN_TEMP.toFloat()..CoolCharge.MAX_TEMP.toFloat(),
                            steps = CoolCharge.MAX_TEMP - CoolCharge.MIN_TEMP - 1,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    HeatRows(controller, statusTick, showBypassStatus = !bypass)
                    SwitchRow(
                        stringResource(R.string.charge_notif_setting_title),
                        stringResource(R.string.charge_notif_setting_desc),
                        chargeNotif,
                    ) {
                        chargeNotif = it; prefs.chargeNotifEnabled = it; applied()
                    }
                    ClickRow(stringResource(R.string.history_title), stringResource(R.string.history_link_desc), onOpenHistory)
                    ClickRow(stringResource(R.string.calib_title), calibrationSummary(context, controller), onOpenCalibration)
                    if (!RomAnimations.romHasChargeAnim) {
                        ClickRow(stringResource(R.string.charge_anim_title), chargeAnimSummary(prefs.chargeAnimSource, prefs.chargeAnimStyle), onOpenChargeAnim)
                    }
                }
            }

            if (group == GROUP_THERMAL) item {
                Section(stringResource(R.string.section_thermal)) {
                    for (p in ThermalProfile.values()) {
                        RadioRow(thermalTitle(p), thermalDesc(p), thermalBase == p.key) {
                            thermalBase = p.key; prefs.thermalBase = p.key; applied()
                        }
                    }
                }
            }

            if (group == GROUP_GAME) item {
                Section(stringResource(R.string.section_game)) {
                    ClickRow(
                        stringResource(R.string.game_list),
                        if (profileCount > 0) stringResource(R.string.game_list_count_profiles, gameCount, profileCount)
                        else stringResource(R.string.game_list_count, gameCount),
                        onOpenPicker,
                    )
                    Text(
                        stringResource(R.string.game_thermal),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                    )
                    RadioRow(stringResource(R.string.game_thermal_follow), null, thermalGame == ThermalProfile.KEY_FOLLOW) {
                        thermalGame = ThermalProfile.KEY_FOLLOW; prefs.thermalGame = thermalGame; applied()
                    }
                    for (p in ThermalProfile.values()) {
                        RadioRow(thermalTitle(p), null, thermalGame == p.key) {
                            thermalGame = p.key; prefs.thermalGame = p.key; applied()
                        }
                    }
                    SwitchRow(stringResource(R.string.game_touch), stringResource(R.string.game_touch_desc), touch) {
                        touch = it; prefs.gameTouch = it; applied()
                    }
                    SwitchRow(stringResource(R.string.game_overlay), stringResource(R.string.game_overlay_desc), overlay) {
                        overlay = it; prefs.gameOverlay = it; applied()
                    }
                    SwitchRow(stringResource(R.string.overlay_ping), stringResource(R.string.overlay_ping_desc), ping) {
                        ping = it; prefs.overlayPing = it; applied()
                    }
                    OutlinedButton(
                        onClick = { preview = !preview; controller.previewOverlay(preview) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        Text(stringResource(if (preview) R.string.overlay_hide else R.string.overlay_preview))
                    }
                    SwitchRow(stringResource(R.string.game_crosshair), stringResource(R.string.game_crosshair_desc), crosshairOn) {
                        crosshairOn = it; prefs.gameCrosshair = it; applied()
                    }
                    ClickRow(stringResource(R.string.crosshair_settings), stringResource(R.string.crosshair_settings_desc), onOpenCrosshair)
                    ClickRow(
                        stringResource(R.string.break_setting),
                        if (breakMinutes == 0) stringResource(R.string.break_off) else stringResource(R.string.break_every, breakMinutes),
                    ) {
                        breakDialog = true
                    }
                    if (breakDialog) {
                        ChoiceDialog(
                            stringResource(R.string.break_setting),
                            BreakReminder.OPTIONS.map {
                                it.toString() to if (it == 0) stringResource(R.string.break_off) else stringResource(R.string.break_every, it)
                            },
                            breakMinutes.toString(),
                            onSelect = { breakMinutes = it.toInt(); prefs.breakMinutes = breakMinutes; applied() },
                            onDismiss = { breakDialog = false },
                        )
                    }
                    GameExtraRows(controller, onOpenGlow)
                    SwitchRow(stringResource(R.string.game_report), stringResource(R.string.game_report_desc), gameReport) {
                        gameReport = it; prefs.gameReport = it; applied()
                    }
                    ClickRow(stringResource(R.string.reports_title), stringResource(R.string.reports_link_desc), onOpenReports)
                }
            }

            if (group == GROUP_TRIGGERS) item {
                Section(stringResource(R.string.section_triggers)) {
                    if (hasGameKeys) {
                        SwitchRow(stringResource(R.string.triggers_title), stringResource(R.string.triggers_desc), gameKeys) {
                            gameKeys = it; prefs.gameKeysEnabled = it; applied()
                        }
                        if (gameKeys) {
                            Text(
                                stringResource(R.string.triggers_howto),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                        }
                    }
                    TriggerActionRows(controller, gameKeysOn = hasGameKeys && gameKeys, onPickApp = onPickApp, onOpenGlow = onOpenGlow)
                }
            }

            if (group == GROUP_DISPLAY) item {
                Section(stringResource(R.string.section_display)) {
                    ClickRow(stringResource(R.string.look_title), lookSummary(), onOpenAppearance)
                    ClickRow(
                        stringResource(R.string.mc_title),
                        materialColorSummary(remember { MaterialColor.read(context) }),
                        onOpenMaterialColor,
                    )
                    ClickRow(stringResource(R.string.so_title), screenOffSummary(controller), onOpenScreenOff)
                    if (GlassEffects.isSupported) {
                        ClickRow(stringResource(R.string.gx_title), glassEffectsSummary(controller), onOpenGlass)
                    }
                    ClickRow(stringResource(R.string.io_title), infoOverlaySummary(context, controller), onOpenInfoOverlay)
                    if (remember { BubbleLink.isSupported(context) }) {
                        ClickRow(stringResource(R.string.bubble_title), bubbleSummary(context, controller), onOpenBubble)
                    }
                    if (remember { PerAppDpiStore.isSupported(context) }) {
                        ClickRow(stringResource(R.string.dpi_title), stringResource(R.string.dpi_desc), onOpenPerAppDpi)
                    }
                    if (remember { StatusBarTwoRows.isSupported(context) }) {
                        ClickRow(stringResource(R.string.sb_title), statusBarRowsSummary(context, controller), onOpenStatusBar)
                    }
                    ColorModeRow()
                    SwitchRow(stringResource(R.string.flat_title), stringResource(R.string.flat_desc), flat) {
                        flat = it; prefs.flatMode = it; applied()
                    }
                    SwitchRow(stringResource(R.string.touch_always_title), stringResource(R.string.touch_always_desc), touchAlways) {
                        touchAlways = it; prefs.touchAlways = it; applied()
                    }
                }
            }

            if (group == GROUP_TOOLS) item {
                Section(stringResource(R.string.section_network)) {
                    var netCombo by remember { mutableStateOf(NetCombo.isOn(context, prefs)) }
                    SwitchRow(stringResource(R.string.net_combo_title), stringResource(R.string.net_combo_desc), netCombo) {
                        if (NetCombo.set(context, prefs, it)) netCombo = it
                    }
                }
            }

            if (group == GROUP_TOOLS) item { FreezeSection(controller, onOpenFreeze) }

            if (group == GROUP_TOOLS) item { IdlePowerSection(controller) }

            if (group == GROUP_TOOLS) item { CleanerSection(controller, onOpenCleaner) }

            if (group == GROUP_TOOLS) item {
                Section(stringResource(R.string.section_speaker)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(stringResource(R.string.clean_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.clean_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { if (cleaning) speaker.stop() else speaker.start() }) {
                            Text(stringResource(if (cleaning) R.string.clean_stop else R.string.clean_start))
                        }
                    }
                }
            }

            if (group == GROUP_TOOLS) item { BackupReportSection(controller) }

            if (group == GROUP_MORE) item {
                Section(stringResource(R.string.section_more)) {
                    for (feature in EntryPoints.FEATURES) {
                        val intent = remember(feature.pkg) { EntryPoints.intentFor(context, feature) }
                        if (intent != null) {
                            ClickRow(stringResource(feature.title), null) {
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Log.w(TAG, "Gagal membuka ${feature.pkg}", e)
                                }
                            }
                        }
                    }
                    if (remember { JamesDspPreset.available(context) }) {
                        ClickRow(stringResource(R.string.jdsp_preset), stringResource(R.string.jdsp_preset_desc)) {
                            if (!JamesDspPreset.open(context)) {
                                Toast.makeText(context, R.string.jdsp_preset_fail, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
      }
    }
    }
}

private fun groupTitle(group: String): Int =
    when (group) {
        GROUP_BATTERY -> R.string.group_battery
        GROUP_THERMAL -> R.string.group_thermal
        GROUP_GAME -> R.string.group_game
        GROUP_TRIGGERS -> R.string.group_triggers
        GROUP_DISPLAY -> R.string.group_display
        GROUP_TOOLS -> R.string.group_tools
        else -> R.string.group_more
    }

@Composable
private fun BatteryStatus(controller: PartsController, @Suppress("UNUSED_PARAMETER") tick: Int) {
    // tick hanya memicu gambar ulang supaya status terbaru dibaca.
    val level = controller.batteryLevel
    if (level < 0) return
    val state = batteryStateRes(controller)
    Text(
        stringResource(R.string.battery_status, level, stringResource(state)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

/** Teks keadaan cas sekarang (dipakai BatteryStatus dan kartu ringkasan dasbor). */
private fun batteryStateRes(controller: PartsController): Int = controller.chargeStatusRes()

@Composable
private fun BatteryInfoRows(info: BatteryReader.Snapshot) {
    val u = BatteryInfo.UNKNOWN
    val condition =
        stringResource(
            when (info.healthCode) {
                BatteryManager.BATTERY_HEALTH_GOOD -> R.string.health_good
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.health_overheat
                BatteryManager.BATTERY_HEALTH_COLD -> R.string.health_cold
                BatteryManager.BATTERY_HEALTH_DEAD -> R.string.health_dead
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.health_over_voltage
                BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> R.string.health_failure
                else -> R.string.health_unknown
            },
        )
    val health = if (info.healthPercent != u) "${info.healthPercent}% · $condition" else condition
    InfoRow(stringResource(R.string.info_health), health)
    if (info.fullMah != u) {
        val cap = if (info.designMah != u) "${info.fullMah} / ${info.designMah} mAh" else "${info.fullMah} mAh"
        InfoRow(stringResource(R.string.info_capacity), cap)
    }
    if (info.cycles != u) InfoRow(stringResource(R.string.info_cycles), info.cycles.toString())
    InfoRow(stringResource(R.string.info_temp), BatteryInfo.formatTempC(info.tempC))
    InfoRow(stringResource(R.string.info_voltage), BatteryInfo.formatVolts(info.voltageMv))
    if (info.currentMa != u) {
        val dir =
            stringResource(
                when {
                    Math.abs(info.currentMa) < BatteryInfo.IDLE_MA -> R.string.flow_idle
                    info.currentMa > 0 -> R.string.flow_in
                    else -> R.string.flow_out
                },
            )
        val sign = if (info.currentMa > 0) "+" else ""
        InfoRow(stringResource(R.string.info_current), "$sign${info.currentMa} mA · $dir")
        InfoRow(stringResource(R.string.info_power), BatteryInfo.formatWatts(info.watts))
    }
    val kind = chargerKindRes(info.chargerKind)
    val charger =
        if (info.chargerWatts != u) stringResource(R.string.charger_with_watts, stringResource(kind), info.chargerWatts)
        else stringResource(kind)
    InfoRow(stringResource(R.string.info_charger), charger)
    if (info.minutesToFull != u) {
        val label =
            if (info.targetPercent < 100) stringResource(R.string.info_time_target, info.targetPercent)
            else stringResource(R.string.info_time_full)
        InfoRow(label, stringResource(R.string.minutes_approx, info.minutesToFull))
    }
}

@Composable
internal fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun thermalTitle(p: ThermalProfile): String =
    stringResource(
        when (p) {
            ThermalProfile.HEMAT -> R.string.thermal_hemat
            ThermalProfile.HARIAN -> R.string.thermal_harian
            ThermalProfile.SEIMBANG -> R.string.thermal_seimbang
            ThermalProfile.GAMING -> R.string.thermal_gaming
            ThermalProfile.PERFORMA -> R.string.thermal_performa
        },
    )

@Composable
private fun thermalDesc(p: ThermalProfile): String =
    stringResource(
        when (p) {
            ThermalProfile.HEMAT -> R.string.thermal_hemat_desc
            ThermalProfile.HARIAN -> R.string.thermal_harian_desc
            ThermalProfile.SEIMBANG -> R.string.thermal_seimbang_desc
            ThermalProfile.GAMING -> R.string.thermal_gaming_desc
            ThermalProfile.PERFORMA -> R.string.thermal_performa_desc
        },
    )

/** Kelompok di halaman dalam: judul hijau + daftar bersegmen gaya Setelan RROS (Styling.kt). */
@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    SegmentedSection(title, content)
}

@Composable
internal fun RadioRow(title: String, desc: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.segmentStart()
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        TitleDesc(title, desc, Modifier.weight(1f))
    }
}

@Composable
internal fun SwitchRow(title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.segmentStart()
            .fillMaxWidth()
            .toggleable(value = checked, onValueChange = onChange, role = Role.Switch)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TitleDesc(title, desc, Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun ClickRow(title: String, desc: String?, onClick: () -> Unit) {
    Box(Modifier.segmentStart().fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        TitleDesc(title, desc, Modifier)
    }
}

@Composable
internal fun TitleDesc(title: String, desc: String?, modifier: Modifier) {
    Column(modifier) {
        // Judul dan keterangan hijau seperti Setelan RROS; putih di tampilan Kaca.
        Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor())
        if (desc != null) {
            Text(
                desc,
                style = MaterialTheme.typography.bodyMedium,
                color = bodyColor(),
            )
        }
    }
}

@Composable
private fun NotReadyScreen() {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), Alignment.Center) {
        Text(stringResource(R.string.not_ready), style = MaterialTheme.typography.bodyLarge)
    }
}

private const val TAG = "IngresParts"

// Skema hijau statis (latar ikon #2E7D32).
private val lightScheme =
    lightColorScheme(
        primary = Color(0xFF2E7D32),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFB7F1B0),
        onPrimaryContainer = Color(0xFF002204),
        surfaceVariant = Color(0xFFDEE5D8),
        onSurfaceVariant = Color(0xFF424940),
    )

private val darkScheme =
    darkColorScheme(
        primary = Color(0xFF7EDB7B),
        onPrimary = Color(0xFF00390A),
        primaryContainer = Color(0xFF005313),
        onPrimaryContainer = Color(0xFF99F894),
        surfaceVariant = Color(0xFF2A3128),
        onSurfaceVariant = Color(0xFFC2C9BD),
        // Latar hitam pekat seperti Setelan RROS (hemat daya di OLED).
        background = Color(0xFF000000),
        surface = Color(0xFF000000),
    )

/** Skema gelap dengan aksen [accent] (diambil dari foto latar). */
private fun accentScheme(accent: Int) =
    darkScheme.copy(
        primary = Color(accent),
        onPrimary = Color(PhotoBlur.onAccent(accent)),
        primaryContainer = Color(PhotoBlur.accentContainer(accent)),
        onPrimaryContainer = Color(accent),
        secondaryContainer = Color(PhotoBlur.accentContainer(accent)),
        onSecondaryContainer = Color(accent),
    )

@Composable
private fun PartsTheme(content: @Composable () -> Unit) {
    // Latar kaca selalu digelapkan, jadi warnanya selalu skema gelap.
    val glass = UiTheme.isGlass
    val dark = glass || isSystemInDarkTheme()
    val context = LocalContext.current
    val photoAccent = if (UiTheme.accentPhoto && UiTheme.style == GlassStyle.PHOTO) UiTheme.photoAccent else null
    val base =
        when {
            photoAccent != null -> accentScheme(photoAccent)
            // Latar tetap hitam pekat seperti Setelan RROS (hemat daya di OLED).
            UiTheme.followSystem && dark -> dynamicDarkColorScheme(context).copy(background = Color.Black, surface = Color.Black)
            UiTheme.followSystem -> dynamicLightColorScheme(context)
            dark -> darkScheme
            else -> lightScheme
        }
    val scheme =
        if (!glass) base
        else
            base.copy(
                // Halaman tembus pandang ke latar (GlassHost).
                background = Color.Transparent,
                onBackground = Color.White,
                onSurface = Color.White,
                onSurfaceVariant = Color(0xFFDDE3E0),
                outline = Color(0x8CFFFFFF),
                outlineVariant = Color(0x40FFFFFF),
                secondaryContainer = Color(0x3DFFFFFF),
                onSecondaryContainer = Color.White,
                // Dialog: kaca gelap bila halaman di belakangnya bisa diburamkan, selain itu pekat.
                surfaceContainerHigh = if (remember { blurEnabled(context) }) Color(0xC7161B19) else Color(0xFA161B19),
                surfaceContainerHighest = Color(0xFF3A413E),
            )
    MaterialTheme(colorScheme = scheme, content = content)
}

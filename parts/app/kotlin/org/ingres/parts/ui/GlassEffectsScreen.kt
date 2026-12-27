/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.PartsController
import org.ingres.parts.PerAppDpiStore
import org.ingres.parts.R
import org.ingres.parts.logic.GlassFx

/** Efek kaca sistem: dialog dan pop-up, serta aplikasi transparan (GlassEffects). */
@Composable
internal fun GlassEffectsScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    val context = LocalContext.current
    var dialogs by remember { mutableStateOf(prefs.glassDialogs) }
    var apps by remember { mutableStateOf(prefs.glassApps) }
    var picking by rememberSaveable { mutableStateOf(false) }

    fun saveDialogs() {
        prefs.glassDialogs = dialogs
        controller.applyGlass()
    }

    fun saveApps() {
        prefs.glassApps = apps
        controller.applyGlass()
    }

    if (picking) {
        BackHandler { picking = false }
        val all = apps.mode == GlassFx.Apps.MODE_ALL
        GamePickerScreen(
            selected = apps.list(),
            onToggle = { pkg, on ->
                apps = apps.toggle(pkg, on)
                saveApps()
                // Jendela yang sudah terbuka tidak berubah: aplikasinya ditutup.
                PerAppDpiStore.forceStop(context, pkg)
            },
            onBack = { picking = false },
            title = if (all) R.string.gx_apps_excluded else R.string.gx_apps_pick,
        )
        return
    }

    BackHandler { onBack() }
    Scaffold(topBar = { PartsTopBar(stringResource(R.string.gx_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.gx_intro),
                    style = MaterialTheme.typography.bodyMedium.onBackdrop(),
                    color = bodyColor(),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                Section(stringResource(R.string.gx_dialog_section)) {
                    RadioRow(stringResource(R.string.so_source_rom), stringResource(R.string.gx_dialog_rom_desc), !dialogs.on) {
                        dialogs = dialogs.withOn(false); saveDialogs()
                    }
                    RadioRow(stringResource(R.string.so_source_parts), stringResource(R.string.gx_dialog_parts_desc), dialogs.on) {
                        dialogs = dialogs.withOn(true); saveDialogs()
                    }
                    if (dialogs.on) {
                        BubbleSlider(
                            stringResource(R.string.gx_dialog_blur, dialogs.blur), stringResource(R.string.gx_dialog_blur_desc),
                            dialogs.blur, 0, GlassFx.BLUR_MAX, 1, { dialogs = dialogs.withBlur(it) }, ::saveDialogs,
                        )
                        BubbleSlider(
                            stringResource(R.string.gx_dialog_dim, dialogs.dim), null,
                            dialogs.dim, GlassFx.Dialogs.DIM_MIN, GlassFx.Dialogs.DIM_MAX, 1, { dialogs = dialogs.withDim(it) }, ::saveDialogs,
                        )
                        val shaped = dialogs.corner != GlassFx.Dialogs.CORNER_APP
                        SwitchRow(stringResource(R.string.gx_corner), stringResource(R.string.gx_corner_desc), shaped) {
                            dialogs = dialogs.withCorner(if (it) GlassFx.Dialogs.CORNER_START else GlassFx.Dialogs.CORNER_APP); saveDialogs()
                        }
                        if (shaped) {
                            BubbleSlider(
                                stringResource(R.string.gx_corner_value, dialogs.corner), stringResource(R.string.gx_corner_value_desc),
                                dialogs.corner, 0, GlassFx.Dialogs.CORNER_MAX, 1, { dialogs = dialogs.withCorner(it) }, ::saveDialogs,
                            )
                        }
                        SwitchRow(stringResource(R.string.gx_dialog_all), stringResource(R.string.gx_dialog_all_desc), dialogs.allApps) {
                            dialogs = dialogs.withAllApps(it); saveDialogs()
                        }
                        SwitchRow(stringResource(R.string.gx_popup), stringResource(R.string.gx_popup_desc), dialogs.popups) {
                            dialogs = dialogs.withPopups(it); saveDialogs()
                        }
                        SwitchRow(stringResource(R.string.gx_spring), stringResource(R.string.gx_spring_desc), dialogs.spring) {
                            dialogs = dialogs.withSpring(it); saveDialogs()
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.gx_apps_section)) {
                    RadioRow(stringResource(R.string.gx_apps_off), null, apps.mode == GlassFx.Apps.MODE_OFF) {
                        apps = apps.withMode(GlassFx.Apps.MODE_OFF); saveApps()
                    }
                    RadioRow(
                        stringResource(R.string.gx_apps_selected), stringResource(R.string.gx_apps_selected_desc),
                        apps.mode == GlassFx.Apps.MODE_SELECTED,
                    ) { apps = apps.withMode(GlassFx.Apps.MODE_SELECTED); saveApps() }
                    RadioRow(
                        stringResource(R.string.gx_apps_all), stringResource(R.string.gx_apps_all_desc),
                        apps.mode == GlassFx.Apps.MODE_ALL,
                    ) { apps = apps.withMode(GlassFx.Apps.MODE_ALL); saveApps() }
                    if (apps.mode != GlassFx.Apps.MODE_OFF) {
                        ClickRow(
                            stringResource(if (apps.mode == GlassFx.Apps.MODE_ALL) R.string.gx_apps_excluded else R.string.gx_apps_pick),
                            stringResource(R.string.gx_apps_count, apps.list().size),
                        ) { picking = true }
                        BubbleSlider(
                            stringResource(R.string.gx_apps_dim, apps.dim), stringResource(R.string.gx_apps_dim_desc),
                            apps.dim, 0, GlassFx.Apps.DIM_MAX, 1, { apps = apps.withDim(it) }, ::saveApps,
                        )
                        BubbleSlider(
                            stringResource(R.string.gx_apps_blur, apps.blur), null,
                            apps.blur, 0, GlassFx.BLUR_MAX, 1, { apps = apps.withBlur(it) }, ::saveApps,
                        )
                        BubbleSlider(
                            stringResource(R.string.gx_apps_card, apps.card), stringResource(R.string.gx_apps_card_desc),
                            apps.card, 0, 100, 1, { apps = apps.withCard(it) }, ::saveApps,
                        )
                    }
                }
            }
            if (apps.mode != GlassFx.Apps.MODE_OFF) {
                item {
                    Text(
                        stringResource(R.string.gx_apps_note),
                        style = MaterialTheme.typography.bodySmall.onBackdrop(),
                        color = bodyColor(),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                if (apps.mode == GlassFx.Apps.MODE_SELECTED && apps.selected.isNotEmpty()) {
                    item {
                        OutlinedButton(
                            onClick = { apps.selected.forEach { PerAppDpiStore.forceStop(context, it) } },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) { Text(stringResource(R.string.gx_apps_restart)) }
                    }
                }
            }
        }
    }
}

/** Keterangan di halaman Layar & sentuhan. */
@Composable
internal fun glassEffectsSummary(controller: PartsController): String {
    val dialogs = controller.prefs.glassDialogs.on
    val apps = controller.prefs.glassApps
    val parts = mutableListOf<String>()
    if (dialogs) parts += stringResource(R.string.gx_summary_dialogs)
    if (apps.mode == GlassFx.Apps.MODE_ALL) parts += stringResource(R.string.gx_summary_all)
    if (apps.mode == GlassFx.Apps.MODE_SELECTED) parts += stringResource(R.string.gx_summary_selected, apps.selected.size)
    return if (parts.isEmpty()) stringResource(R.string.gx_desc) else parts.joinToString(" · ")
}

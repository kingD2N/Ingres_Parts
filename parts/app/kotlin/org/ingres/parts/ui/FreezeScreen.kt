/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ingres.parts.AppFreezer
import org.ingres.parts.HomeShortcuts
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.FreezeList

private const val COLUMNS = 4

/** Kelompok Aplikasi di Alat: Bekukan aplikasi (membuka [FreezeScreen]). */
@Composable
internal fun FreezeSection(controller: PartsController, onOpen: () -> Unit) {
    val context = LocalContext.current
    val summary = remember { freezeSummary(context, controller) }
    Section(stringResource(R.string.section_apps)) {
        ClickRow(stringResource(R.string.freeze_title), summary, onOpen)
    }
}

private fun freezeSummary(ctx: Context, controller: PartsController): String {
    val pm = ctx.packageManager
    val list = controller.prefs.freezeList.keys.filter { AppFreezer.info(pm, it) != null }
    if (list.isEmpty()) return ctx.getString(R.string.freeze_summary_none)
    val s = ctx.getString(R.string.freeze_summary, list.count { AppFreezer.isFrozen(pm, it) }, list.size)
    return if (controller.prefs.freezeAuto) ctx.getString(R.string.freeze_summary_auto, s) else s
}

/** Satu aplikasi di daftar. */
internal class FreezeApp(val pkg: String, val label: String, val icon: ImageBitmap?, val frozen: Boolean, val locked: Boolean)

private fun loadIcon(pm: PackageManager, ai: ApplicationInfo, px: Int): ImageBitmap? =
    try {
        ai.loadIcon(pm).toBitmap(px, px).asImageBitmap()
    } catch (e: Exception) {
        null
    }

/** Lambat (label + ikon): panggil di luar thread utama. Aplikasi yang sudah dicopot dilewati. */
internal fun loadFreezeApps(ctx: Context, list: Map<String, Boolean>, px: Int): List<FreezeApp> {
    val pm = ctx.packageManager
    return list
        .mapNotNull { (pkg, locked) ->
            val ai = AppFreezer.info(pm, pkg) ?: return@mapNotNull null
            FreezeApp(pkg, ai.loadLabel(pm).toString(), loadIcon(pm, ai, px), AppFreezer.isFrozen(pm, pkg), locked)
        }
        .sortedBy { it.label.lowercase() }
}

/**
 * Bekukan aplikasi: kisi aplikasi pilihan (ketuk = aktifkan dan buka, tahan = pilihan lain), bekukan
 * semua, bekukan otomatis setelah layar mati, dan pintasan layar utama.
 */
@Composable
internal fun FreezeScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = controller.prefs
    val iconPx = with(LocalDensity.current) { 48.dp.roundToPx() }
    var apps by remember { mutableStateOf<List<FreezeApp>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf<FreezeApp?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }

    if (adding) {
        FreezeHomeScreen(controller) {
            adding = false
            reload++
        }
        return
    }
    if (picking) {
        FreezePicker(controller) {
            picking = false
            reload++
        }
        return
    }

    // Kembali dari aplikasi yang baru dibuka: statusnya sudah berubah menjadi aktif.
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(reload, focused) {
        apps = withContext(Dispatchers.IO) { loadFreezeApps(context, prefs.freezeList, iconPx) }
    }

    /** Jalankan [work] di luar thread utama, tampilkan hasilnya, lalu muat ulang daftar. */
    fun run(work: () -> String?) {
        if (busy) return
        busy = true
        scope.launch {
            status = withContext(Dispatchers.IO) { work() }
            busy = false
            reload++
        }
    }

    fun shortcut(add: () -> Boolean) {
        scope.launch {
            if (HomeShortcuts.prepare(context)) {
                status = context.getString(R.string.freeze_home_wait)
                delay(HomeShortcuts.ICON_SETTLE_MS)
            }
            status = if (add()) null else context.getString(R.string.freeze_no_shortcut)
        }
    }
    // Pintasan rusak dari versi sebelumnya diperbaiki begitu halaman ini dibuka.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { HomeShortcuts.repair(context) } }

    BackHandler { onBack() }
    Scaffold(topBar = { PartsTopBar(stringResource(R.string.freeze_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                val list = apps
                Section(stringResource(R.string.section_apps)) {
                    Text(
                        stringResource(R.string.freeze_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = bodyColor(),
                        modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    if (list != null) {
                        Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text(
                                stringResource(if (list.isEmpty()) R.string.freeze_empty else R.string.freeze_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = titleColor(),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            AppGrid(
                                list,
                                onOpen = {
                                    if (!AppFreezer.open(context, it.pkg)) {
                                        status = context.getString(R.string.freeze_cant_open)
                                        reload++
                                    }
                                },
                                onMenu = { menu = it },
                            )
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
                    if (!list.isNullOrEmpty()) {
                        Row(
                            Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Button(
                                enabled = !busy,
                                onClick = {
                                    run { context.getString(R.string.freeze_done, AppFreezer.freezeAll(context, prefs, auto = false)) }
                                },
                            ) {
                                Text(stringResource(R.string.freeze_all))
                            }
                            OutlinedButton(
                                enabled = !busy,
                                onClick = { run { context.getString(R.string.unfreeze_done, AppFreezer.unfreezeAll(context, prefs)) } },
                            ) {
                                Text(stringResource(R.string.unfreeze_all))
                            }
                        }
                    }
                    ClickRow(
                        stringResource(R.string.freeze_pick),
                        stringResource(R.string.freeze_pick_count, list?.size ?: prefs.freezeList.size),
                    ) {
                        picking = true
                    }
                }
            }
            item { AutoFreezeSection(controller) }
            item {
                Section(stringResource(R.string.section_freeze_home)) {
                    Text(
                        stringResource(R.string.freeze_home_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = bodyColor(),
                        modifier = Modifier.segmentStart().padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    if (!apps.isNullOrEmpty()) {
                        ClickRow(stringResource(R.string.freeze_home_many), stringResource(R.string.freeze_home_many_desc)) {
                            adding = true
                        }
                    }
                    ClickRow(stringResource(R.string.freeze_home_all), stringResource(R.string.freeze_home_all_desc)) {
                        shortcut { HomeShortcuts.addFreezeAll(context) }
                    }
                }
            }
        }
    }

    menu?.let { app ->
        AppMenu(
            app,
            onDismiss = { menu = null },
            onOpen = {
                if (!AppFreezer.open(context, app.pkg)) status = context.getString(R.string.freeze_cant_open)
                reload++
            },
            onFreeze = {
                run {
                    val ok = if (app.frozen) AppFreezer.unfreeze(context, app.pkg) else AppFreezer.freeze(context, app.pkg)
                    if (ok) null else context.getString(if (app.frozen) R.string.unfreeze_failed else R.string.freeze_failed, app.label)
                }
            },
            onLock = {
                prefs.freezeList = prefs.freezeList + (app.pkg to !app.locked)
                reload++
            },
            onHome = { shortcut { HomeShortcuts.addApp(context, app.pkg, app.label) } },
            onRemove = {
                run {
                    // Aplikasi yang keluar dari daftar tidak boleh tertinggal dalam keadaan beku.
                    if (AppFreezer.unfreeze(context, app.pkg)) {
                        prefs.freezeList = prefs.freezeList - app.pkg
                        null
                    } else {
                        context.getString(R.string.unfreeze_failed, app.label)
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGrid(apps: List<FreezeApp>, onOpen: (FreezeApp) -> Unit, onMenu: (FreezeApp) -> Unit) {
    val gray = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    for (line in apps.chunked(COLUMNS)) {
        Row(Modifier.fillMaxWidth()) {
            for (app in line) {
                val state = stringResource(if (app.frozen) R.string.freeze_state_frozen else R.string.freeze_state_active, app.label)
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .combinedClickable(role = Role.Button, onLongClick = { onMenu(app) }, onClick = { onOpen(app) })
                        .semantics(mergeDescendants = true) { contentDescription = state }
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        val dim = if (app.frozen) 0.55f else 1f
                        if (app.icon != null) {
                            Image(
                                app.icon,
                                contentDescription = null,
                                colorFilter = if (app.frozen) gray else null,
                                modifier = Modifier.size(48.dp).alpha(dim),
                            )
                        } else {
                            Spacer(Modifier.size(48.dp))
                        }
                        if (app.locked) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp).align(Alignment.BottomEnd),
                            )
                        }
                    }
                    Text(
                        app.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (app.frozen) bodyColor() else titleColor(),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            repeat(COLUMNS - line.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Menu tahan satu aplikasi. */
@Composable
private fun AppMenu(
    app: FreezeApp,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onFreeze: () -> Unit,
    onLock: () -> Unit,
    onHome: () -> Unit,
    onRemove: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            GlassDialogWindow()
            Column {
                @Composable
                fun Entry(title: Int, action: () -> Unit) {
                    Text(
                        stringResource(title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor(),
                        modifier =
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(role = Role.Button) {
                                    onDismiss()
                                    action()
                                }
                                .padding(horizontal = 8.dp, vertical = 14.dp),
                    )
                }
                Entry(R.string.freeze_open, onOpen)
                Entry(if (app.frozen) R.string.unfreeze_one else R.string.freeze_one, onFreeze)
                Entry(if (app.locked) R.string.freeze_unlock else R.string.freeze_lock, onLock)
                Entry(R.string.freeze_home, onHome)
                Entry(R.string.freeze_info) { appInfo(context, app.pkg) }
                Entry(R.string.freeze_remove, onRemove)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

private fun appInfo(ctx: Context, pkg: String) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
    } catch (e: Exception) {
        Log.w("IngresParts", "Info aplikasi tidak bisa dibuka", e)
    }
}

@Composable
private fun AutoFreezeSection(controller: PartsController) {
    val prefs = controller.prefs
    val context = LocalContext.current
    var auto by remember { mutableStateOf(prefs.freezeAuto) }
    var delay by remember { mutableIntStateOf(prefs.freezeDelay) }
    var skipBusy by remember { mutableStateOf(prefs.freezeSkipBusy) }
    var skipNotif by remember { mutableStateOf(prefs.freezeSkipNotif) }
    var skipCharging by remember { mutableStateOf(prefs.freezeSkipCharging) }
    var dialog by remember { mutableStateOf(false) }

    fun delayText(m: Int) = context.getString(if (m == 0) R.string.freeze_delay_now else R.string.idle_minutes, m)

    Section(stringResource(R.string.section_freeze_auto)) {
        SwitchRow(stringResource(R.string.freeze_auto), stringResource(R.string.freeze_auto_desc), auto) {
            auto = it
            prefs.freezeAuto = it
        }
        if (auto) {
            ClickRow(stringResource(R.string.freeze_delay), delayText(delay)) { dialog = true }
            SwitchRow(stringResource(R.string.freeze_skip_busy), stringResource(R.string.freeze_skip_busy_desc), skipBusy) {
                skipBusy = it
                prefs.freezeSkipBusy = it
            }
            SwitchRow(stringResource(R.string.freeze_skip_notif), stringResource(R.string.freeze_skip_notif_desc), skipNotif) {
                skipNotif = it
                prefs.freezeSkipNotif = it
            }
            SwitchRow(stringResource(R.string.freeze_skip_charging), null, skipCharging) {
                skipCharging = it
                prefs.freezeSkipCharging = it
            }
        }
    }
    if (dialog) {
        ChoiceDialog(
            stringResource(R.string.freeze_delay),
            FreezeList.DELAYS.map { it.toString() to delayText(it) },
            delay.toString(),
            onSelect = { delay = it.toInt(); prefs.freezeDelay = delay },
            onDismiss = { dialog = false },
        )
    }
}

/** Calon anggota daftar. [user] = punya ikon peluncur atau dipasang pengguna. */
private class Candidate(val ai: ApplicationInfo, val label: String, val user: Boolean)

/** Lambat: panggil di luar thread utama. Aplikasi wajib dan overlay tema tidak ikut. */
private fun loadCandidates(ctx: Context): List<Candidate> {
    val pm = ctx.packageManager
    val roles = AppFreezer.rolesInUse(ctx)
    val flags = PackageManager.MATCH_DISABLED_COMPONENTS.toLong()
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val withIcon =
        pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(flags)).mapNotNull { it.activityInfo?.packageName }.toSet()
    return pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(flags))
        .filter { !AppFreezer.isProtected(it, roles) && !it.isResourceOverlay }
        .map {
            val system = (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            Candidate(it, it.loadLabel(pm).toString(), !system || it.packageName in withIcon)
        }
}

/** Pilih aplikasi untuk daftar; yang dilepas dari daftar langsung diaktifkan lagi. */
@Composable
private fun FreezePicker(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = controller.prefs
    val iconPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    var list by remember { mutableStateOf(prefs.freezeList) }
    var query by rememberSaveable { mutableStateOf("") }
    var system by rememberSaveable { mutableStateOf(false) }
    // Urutan tetap selama halaman terbuka: yang sudah dipilih di atas, baris tidak melompat saat dicentang.
    val first = remember { prefs.freezeList.keys }
    val all by
        produceState<List<Candidate>?>(initialValue = null) {
            value =
                withContext(Dispatchers.IO) {
                    loadCandidates(context).sortedWith(compareBy({ it.ai.packageName !in first }, { it.label.lowercase() }))
                }
        }

    BackHandler { onBack() }
    Scaffold(topBar = { PartsTopBar(stringResource(R.string.freeze_pick), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).glassPanel(OutlinedTextFieldDefaults.shape),
            )
            val loaded = all
            if (loaded == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text(stringResource(R.string.apps_loading)) }
                return@Column
            }
            val q = query.trim()
            val shown =
                loaded.filter {
                    (system || it.user || it.ai.packageName in list) &&
                        (q.isEmpty() || it.label.contains(q, true) || it.ai.packageName.contains(q, true))
                }
            LazyColumn(Modifier.listPanel()) {
                item {
                    SwitchRow(stringResource(R.string.freeze_pick_system), stringResource(R.string.freeze_pick_system_desc), system) {
                        system = it
                    }
                }
                items(shown, key = { it.ai.packageName }) { c ->
                    val pkg = c.ai.packageName
                    val checked = pkg in list
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(value = checked, role = Role.Checkbox) { on ->
                                prefs.freezeList = if (on) prefs.freezeList + (pkg to false) else prefs.freezeList - pkg
                                list = prefs.freezeList
                                // Thread biasa: tetap selesai walau halaman langsung ditutup.
                                if (!on) Thread { AppFreezer.unfreeze(context, pkg) }.start()
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icon by
                            produceState<ImageBitmap?>(initialValue = null, pkg) {
                                value = withContext(Dispatchers.IO) { loadIcon(context.packageManager, c.ai, iconPx) }
                            }
                        Box(Modifier.size(40.dp)) { icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(40.dp)) } }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                pkg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                }
            }
        }
    }
}

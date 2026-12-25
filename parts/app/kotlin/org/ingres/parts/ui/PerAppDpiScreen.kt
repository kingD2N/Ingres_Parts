/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.ingres.parts.PerAppDpiStore
import org.ingres.parts.R
import org.ingres.parts.logic.PerAppDpi

private data class DpiApp(val pkg: String, val label: String, val icon: ImageBitmap?)

/**
 * DPI, lebar-dp minimal, dan skala font per aplikasi. Daftar aplikasi lalu panel atur; menyimpan
 * ke Settings.Secure lewat {@link PerAppDpiStore} dan menghentikan paksa aplikasinya. Paket tanpa
 * pengaturan tampil persis seperti bawaan ROM.
 */
@Composable
fun PerAppDpiScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val iconPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<DpiApp?>(null) }
    var map by remember { mutableStateOf(PerAppDpiStore.read(context)) }

    val apps by
        produceState<List<DpiApp>?>(initialValue = null) {
            value = withContext(Dispatchers.Default) { loadDpiApps(context.packageManager, iconPx) }
        }

    val target = editing
    if (target != null) {
        BackHandler { editing = null }
        DpiEditor(
            app = target,
            start = map[target.pkg] ?: PerAppDpi.Setting.NONE,
            onApply = {
                PerAppDpiStore.set(context, target.pkg, it)
                map = PerAppDpiStore.read(context)
                editing = null
            },
            onBack = { editing = null },
        )
        return
    }

    BackHandler { onBack() }
    Scaffold(topBar = { PartsTopBar(stringResource(R.string.dpi_title), onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                stringResource(R.string.dpi_desc),
                style = MaterialTheme.typography.bodyMedium.onBackdrop(),
                color = bodyColor(),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).glassPanel(OutlinedTextFieldDefaults.shape),
            )
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text(stringResource(R.string.apps_loading)) }
            } else {
                val q = query.trim()
                val shown =
                    list.filter { q.isEmpty() || it.label.contains(q, true) || it.pkg.contains(q, true) }
                        .sortedWith(compareBy({ it.pkg !in map.keys }, { it.label.lowercase() }))
                LazyColumn(Modifier.listPanel(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(shown, key = { it.pkg }) { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable { editing = app }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val icon = app.icon
                            if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(40.dp))
                            else Spacer(Modifier.size(40.dp))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val s = map[app.pkg]
                                Text(
                                    if (s != null) dpiSummary(context, s) else app.pkg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color =
                                        if (s != null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DpiEditor(
    app: DpiApp,
    start: PerAppDpi.Setting,
    onApply: (PerAppDpi.Setting) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var cur by remember(app.pkg) { mutableStateOf(start) }
    // Nilai awal saat sebuah pengaturan baru dinyalakan = nilai perangkat sekarang.
    val dm = context.resources.displayMetrics
    val cfg = context.resources.configuration
    val defDensity = remember { dm.densityDpi }
    val defSwDp = remember { if (cfg.smallestScreenWidthDp > 0) cfg.smallestScreenWidthDp else 360 }
    val defFont = remember { Math.round(cfg.fontScale * 100) }

    Scaffold(topBar = { PartsTopBar(app.label, onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Text(
                app.pkg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            TuneRow(
                label = stringResource(R.string.dpi_density),
                value = cur.density,
                shown = if (cur.density > 0) cur.density.toString() else stringResource(R.string.dpi_stock),
                min = PerAppDpi.DENSITY_MIN,
                max = PerAppDpi.DENSITY_MAX,
                step = PerAppDpi.DENSITY_STEP,
                onToggle = { cur = cur.withDensity(if (it) defDensity else 0) },
                onChange = { cur = cur.withDensity(it) },
            )
            TuneRow(
                label = stringResource(R.string.dpi_swdp),
                value = cur.swDp,
                shown = if (cur.swDp > 0) stringResource(R.string.dpi_dp, cur.swDp) else stringResource(R.string.dpi_stock),
                min = PerAppDpi.SWDP_MIN,
                max = PerAppDpi.SWDP_MAX,
                step = PerAppDpi.SWDP_STEP,
                onToggle = { cur = cur.withSwDp(if (it) defSwDp else 0) },
                onChange = { cur = cur.withSwDp(it) },
            )
            TuneRow(
                label = stringResource(R.string.dpi_font),
                value = cur.fontX100,
                shown = if (cur.fontX100 > 0) stringResource(R.string.dpi_pct, cur.fontX100) else stringResource(R.string.dpi_stock),
                min = PerAppDpi.FONT_MIN,
                max = PerAppDpi.FONT_MAX,
                step = PerAppDpi.FONT_STEP,
                onToggle = { cur = cur.withFont(if (it) (if (defFont > 0) defFont else 100) else 0) },
                onChange = { cur = cur.withFont(it) },
            )
            Text(
                stringResource(R.string.dpi_restart_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { cur = PerAppDpi.Setting.NONE }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.dpi_reset))
                }
                Button(onClick = { onApply(cur) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.dpi_apply))
                }
            }
        }
    }
}

@Composable
private fun TuneRow(
    label: String,
    value: Int,
    shown: String,
    min: Int,
    max: Int,
    step: Int,
    onToggle: (Boolean) -> Unit,
    onChange: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                Text(shown, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = value > 0, onCheckedChange = onToggle)
        }
        if (value > 0) {
            Slider(
                value = value.toFloat(),
                onValueChange = { onChange((Math.round(it / step) * step).coerceIn(min, max)) },
                valueRange = min.toFloat()..max.toFloat(),
                steps = (max - min) / step - 1,
            )
        }
    }
}

/** Ringkasan singkat untuk daftar dan dasbor, mis. "480 DPI · 360 dp · 110%". */
fun dpiSummary(context: android.content.Context, s: PerAppDpi.Setting): String {
    val parts = ArrayList<String>(3)
    if (s.density > 0) parts.add(context.getString(R.string.dpi_sum_density, s.density))
    if (s.swDp > 0) parts.add(context.getString(R.string.dpi_dp, s.swDp))
    if (s.fontX100 > 0) parts.add(context.getString(R.string.dpi_pct, s.fontX100))
    return if (parts.isEmpty()) context.getString(R.string.dpi_stock) else parts.joinToString(" · ")
}

private fun loadDpiApps(pm: PackageManager, iconPx: Int): List<DpiApp> {
    val out = LinkedHashMap<String, DpiApp>()
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val infos =
        try {
            pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0L))
        } catch (e: Exception) {
            Log.e("IngresParts", "Gagal membaca daftar aplikasi", e)
            emptyList()
        }
    for (ri in infos) {
        val ai = ri.activityInfo ?: continue
        val pkg = ai.packageName ?: continue
        if (out.containsKey(pkg)) continue
        try {
            out[pkg] =
                DpiApp(
                    pkg,
                    ai.applicationInfo.loadLabel(pm).toString(),
                    try {
                        ri.loadIcon(pm)?.toBitmap(iconPx, iconPx)?.asImageBitmap()
                    } catch (e: Exception) {
                        null
                    },
                )
        } catch (e: Exception) {
            Log.w("IngresParts", "Gagal memuat $pkg", e)
        }
    }
    return out.values.toList()
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.ingres.parts.HomeShortcuts
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.HomeQueue

private const val TICK_MS = 100L

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

/** Bagian antrean yang ditampilkan. */
private data class Step(val position: Int, val pkg: String?, val paused: Boolean)

/**
 * Tambah banyak aplikasi dari daftar Bekukan aplikasi ke layar utama. Launcher tetap meminta
 * konfirmasi per aplikasi; permintaan berikutnya dikirim sendiri setelah kotaknya tertutup
 * ([HomeQueue]).
 */
@Composable
internal fun FreezeHomeScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.activity() }
    val window = LocalWindowInfo.current
    val iconPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    var apps by remember { mutableStateOf<List<FreezeApp>?>(null) }
    var pinned by remember { mutableStateOf(emptySet<String>()) }
    var marked by remember { mutableStateOf(emptySet<String>()) }
    var queue by remember { mutableStateOf<HomeQueue?>(null) }
    var step by remember { mutableStateOf<Step?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        val (list, there) =
            withContext(Dispatchers.IO) {
                loadFreezeApps(context, controller.prefs.freezeList, iconPx) to HomeShortcuts.pinnedApps(context)
            }
        // Yang belum ada di layar utama di atas.
        apps = list.sortedBy { it.pkg in there }
        pinned = there
        marked = marked - there
    }

    // Masih terlihat = belum onStop: kotak konfirmasi hanya menutupi sebagian. Array: bukan untuk tampilan.
    val shown = remember { booleanArrayOf(true) }
    DisposableEffect(activity) {
        val watch = VisibleWatch(shown)
        activity?.registerActivityLifecycleCallbacks(watch)
        onDispose { activity?.unregisterActivityLifecycleCallbacks(watch) }
    }

    DisposableEffect(Unit) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context, intent: Intent) {
                    queue?.confirmed(intent.getStringExtra(HomeShortcuts.EXTRA_PKG).orEmpty(), SystemClock.uptimeMillis())
                }
            }
        context.registerReceiver(receiver, IntentFilter(HomeShortcuts.ACTION_PINNED), Context.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(queue) {
        val q = queue ?: return@LaunchedEffect
        val names = apps.orEmpty().associate { it.pkg to it.label }
        val before = pinned
        if (withContext(Dispatchers.IO) { HomeShortcuts.prepare(context) }) delay(HomeShortcuts.ICON_SETTLE_MS)
        while (true) {
            when (q.tick(SystemClock.uptimeMillis(), window.isWindowFocused, shown[0])) {
                HomeQueue.Act.REQUEST -> {
                    val pkg = q.current()
                    step = Step(q.position(), pkg, false)
                    q.requested(SystemClock.uptimeMillis(), pkg in before)
                    val ok = withContext(Dispatchers.IO) { HomeShortcuts.addApp(context, pkg, names[pkg] ?: pkg, notify = true) }
                    // Aplikasi yang baru saja dicopot, atau launcher menolak.
                    if (!ok) q.skip()
                }
                HomeQueue.Act.RETURN -> activity?.let { toFront(it) }
                HomeQueue.Act.DONE -> break
                else -> {}
            }
            step = Step(q.position(), q.current(), q.isPaused)
            delay(TICK_MS)
        }
        status = context.getString(R.string.freeze_home_result, q.added())
        step = null
        queue = null
        // Yang sudah terpasang dilepas tandanya; sisanya tetap tercentang bila antrean dihentikan.
        reload++
    }

    val running = queue
    fun close() {
        if (running != null) running.stop() else onBack()
    }

    BackHandler { close() }
    Scaffold(topBar = { PartsTopBar(stringResource(R.string.freeze_home_many), ::close) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { Text(stringResource(R.string.apps_loading)) }
                return@Column
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Section(stringResource(R.string.section_freeze_home)) {
                    Column(
                        Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (running != null) {
                            QueuePanel(running, step, list)
                        } else {
                            Text(
                                status ?: stringResource(R.string.freeze_home_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (status == null) bodyColor() else MaterialTheme.colorScheme.primary,
                            )
                            Button(
                                enabled = marked.isNotEmpty(),
                                onClick = {
                                    if (HomeShortcuts.isSupported(context)) {
                                        status = null
                                        queue = HomeQueue(list.map { it.pkg }.filter { it in marked })
                                    } else {
                                        status = context.getString(R.string.freeze_no_shortcut)
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.freeze_home_add, marked.size))
                            }
                        }
                    }
                }
            }
            if (running != null) return@Column
            // Tandai semua = semua yang belum ada; kalau sudah ada semua, semuanya (untuk memasang ulang).
            val fresh = list.map { it.pkg }.filter { it !in pinned }.toSet()
            val target = fresh.ifEmpty { list.map { it.pkg }.toSet() }
            val all = target.isNotEmpty() && marked.containsAll(target)
            LazyColumn(Modifier.listPanel()) {
                item {
                    MarkRow(
                        stringResource(R.string.freeze_home_mark_all),
                        if (fresh.isEmpty()) stringResource(R.string.freeze_home_mark_again)
                        else stringResource(R.string.freeze_home_mark_new, fresh.size),
                        all,
                    ) {
                        status = null
                        marked = if (it) marked + target else emptySet()
                    }
                }
                items(list, key = { it.pkg }) { app ->
                    MarkRow(
                        app.label,
                        if (app.pkg in pinned) stringResource(R.string.freeze_home_there) else null,
                        app.pkg in marked,
                        app,
                    ) {
                        status = null
                        marked = if (it) marked + app.pkg else marked - app.pkg
                    }
                }
            }
        }
    }
}

/** Kemajuan antrean; saat dibatalkan pengguna memilih coba lagi, lewati, atau berhenti. */
@Composable
private fun QueuePanel(queue: HomeQueue, step: Step?, list: List<FreezeApp>) {
    val label = list.firstOrNull { it.pkg == step?.pkg }?.label.orEmpty()
    if (step?.pkg == null) {
        Text(stringResource(R.string.freeze_home_wait), color = titleColor())
        return
    }
    Text(
        stringResource(R.string.freeze_home_step, step.position, queue.size(), label),
        style = MaterialTheme.typography.titleMedium,
        color = titleColor(),
    )
    LinearProgressIndicator(progress = { (step.position - 1f) / queue.size() }, modifier = Modifier.fillMaxWidth())
    Text(
        if (step.paused) stringResource(R.string.freeze_home_paused, label) else stringResource(R.string.freeze_home_confirm),
        style = MaterialTheme.typography.bodyMedium,
        color = if (step.paused) MaterialTheme.colorScheme.primary else bodyColor(),
    )
    if (step.paused) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = queue::retry) { Text(stringResource(R.string.freeze_home_retry)) }
            OutlinedButton(onClick = queue::skip) { Text(stringResource(R.string.freeze_home_skip)) }
        }
    }
    OutlinedButton(onClick = queue::stop) { Text(stringResource(R.string.freeze_home_stop)) }
}

/** Baris berkotak centang. [app] kosong = baris Tandai semua. */
@Composable
private fun MarkRow(title: String, note: String?, checked: Boolean, app: FreezeApp? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = if (app == null) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (app != null) {
            Box(Modifier.size(40.dp)) { app.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(40.dp)) } }
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (app == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                color = if (app == null) titleColor() else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Checkbox(checked = checked, onCheckedChange = null)
    }
}

/** Mengisi [shown] dengan status onStart/onStop activity. */
private class VisibleWatch(private val shown: BooleanArray) : Application.ActivityLifecycleCallbacks {
    override fun onActivityStarted(activity: Activity) {
        shown[0] = true
    }

    override fun onActivityStopped(activity: Activity) {
        shown[0] = false
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityResumed(activity: Activity) {}

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {}
}

/** Tampilkan lagi Ingres Parts setelah launcher pindah ke layar utama. */
private fun toFront(activity: Activity) {
    try {
        activity.getSystemService(ActivityManager::class.java)?.moveTaskToFront(activity.taskId, 0)
    } catch (e: Exception) {
        Log.w("IngresParts", "Tidak bisa kembali ke Ingres Parts", e)
    }
}

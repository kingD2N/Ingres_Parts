/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ingres.parts.CacheCleaner
import org.ingres.parts.DolbyReset
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.CacheClean

/** Daftar aplikasi yang tampil sebelum "Tampilkan semua". */
private const val CACHE_LIST_SHORT = 40

/**
 * Kelompok Pembersih di Alat: pembersih cache (membuka [CleanerScreen]) dan Reset Dolby
 * (hanya bila aplikasi Dolby ada).
 */
@Composable
internal fun CleanerSection(controller: PartsController, onOpenCleaner: () -> Unit) {
    val context = LocalContext.current
    val dolby = remember { DolbyReset.available(context) }
    Section(stringResource(R.string.section_cleaner)) {
        ClickRow(stringResource(R.string.cache_title), cacheSummary(context, controller)) { onOpenCleaner() }
        if (dolby) DolbyResetRow()
    }
}

/** Keterangan pembersih cache: jadwal dan hasil otomatis terakhir. */
private fun cacheSummary(ctx: Context, controller: PartsController): String {
    val prefs = controller.prefs
    val schedule = prefs.cacheSchedule
    if (schedule == CacheClean.OFF) return ctx.getString(R.string.cache_summary_off)
    val on = ctx.getString(R.string.cache_summary_on, ctx.getString(scheduleTitle(schedule)))
    val last = lastRun(ctx, controller) ?: return on
    return "$on\n$last"
}

private fun lastRun(ctx: Context, controller: PartsController): String? {
    val prefs = controller.prefs
    val t = prefs.cacheAutoLast
    if (t <= 0) return null
    val whenText =
        DateUtils.formatDateTime(
            ctx,
            t,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
        )
    return ctx.getString(
        R.string.cache_last,
        whenText,
        Formatter.formatShortFileSize(ctx, prefs.cacheAutoBytes),
        prefs.cacheAutoApps,
    )
}

private fun scheduleTitle(schedule: String): Int =
    when (schedule) {
        CacheClean.DAILY -> R.string.cache_auto_daily
        CacheClean.WEEKLY -> R.string.cache_auto_weekly
        else -> R.string.cache_auto_off
    }

/** Reset Dolby dengan konfirmasi; status tampil di keterangan baris. */
@Composable
private fun DolbyResetRow() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    ClickRow(
        stringResource(R.string.dolby_reset_title),
        if (busy) stringResource(R.string.dolby_reset_busy) else status ?: stringResource(R.string.dolby_reset_desc),
    ) {
        if (!busy) confirm = true
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.dolby_reset_confirm_title)) },
            text = { Text(stringResource(R.string.dolby_reset_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        busy = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { DolbyReset.run(context) }
                            busy = false
                            status = context.getString(if (ok) R.string.dolby_reset_done else R.string.dolby_reset_failed)
                        }
                    },
                ) { Text(stringResource(R.string.dolby_reset_action)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * Halaman Pembersih cache: total cache, Bersihkan semua, jadwal otomatis, dan daftar aplikasi
 * (ketuk satu aplikasi = bersihkan cache aplikasi itu saja, walau sedang dipakai).
 */
@Composable
internal fun CleanerScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = controller.prefs
    var entries by remember { mutableStateOf<List<CacheCleaner.Entry>?>(null) }
    var busy by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf<String?>(null) }
    var schedule by remember { mutableStateOf(prefs.cacheSchedule) }
    var showAll by remember { mutableStateOf(false) }

    suspend fun rescan() {
        entries = withContext(Dispatchers.IO) { CacheCleaner.scan(context) }
    }

    LaunchedEffect(Unit) {
        rescan()
        busy = false
    }

    fun size(bytes: Long): String = Formatter.formatShortFileSize(context, bytes)

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.cache_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.cache_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                Section(stringResource(R.string.cache_section_total)) {
                    val list = entries
                    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        val total =
                            when {
                                list == null -> stringResource(R.string.cache_scanning)
                                list.isEmpty() -> stringResource(R.string.cache_none)
                                else -> stringResource(R.string.cache_total, size(list.sumOf { it.bytes }), list.size)
                            }
                        Text(total, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        status?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            enabled = !busy && !list.isNullOrEmpty(),
                            onClick = {
                                val current = list ?: return@Button
                                busy = true
                                status = context.getString(R.string.cache_cleaning)
                                scope.launch {
                                    val r =
                                        withContext(Dispatchers.IO) {
                                            CacheCleaner.clearAll(context, auto = false, entries = current)
                                        }
                                    status = context.getString(R.string.cache_done, size(r.bytes), r.apps)
                                    rescan()
                                    busy = false
                                }
                            },
                        ) {
                            Text(stringResource(if (busy && list != null) R.string.cache_cleaning else R.string.cache_clear_all))
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.cache_section_auto)) {
                    for (k in CacheClean.SCHEDULES) {
                        RadioRow(stringResource(scheduleTitle(k)), null, schedule == k) {
                            schedule = k
                            prefs.cacheSchedule = k
                            controller.applyCacheSchedule()
                        }
                    }
                    Text(
                        stringResource(R.string.cache_auto_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    lastRun(context, controller)?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        )
                    }
                }
            }
            val list = entries
            if (!list.isNullOrEmpty()) {
                item {
                    Section(stringResource(R.string.cache_section_apps)) {
                        val shown = if (showAll) list else list.take(CACHE_LIST_SHORT)
                        for (e in shown) {
                            CacheRow(e.label, e.pkg, size(e.bytes)) {
                                if (busy) return@CacheRow
                                busy = true
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) { CacheCleaner.clear(context, e.pkg) }
                                    status =
                                        context.getString(
                                            if (ok) R.string.cache_app_cleared else R.string.cache_app_failed,
                                            e.label,
                                        )
                                    rescan()
                                    busy = false
                                }
                            }
                        }
                        if (!showAll && list.size > CACHE_LIST_SHORT) {
                            ClickRow(stringResource(R.string.cache_show_all, list.size), null) { showAll = true }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CacheRow(label: String, pkg: String, size: String, onClick: () -> Unit) {
    Box(Modifier.segmentStart().fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TitleDesc(label, pkg, Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(size, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

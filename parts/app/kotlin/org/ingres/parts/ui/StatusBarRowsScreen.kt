/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.StatusBarTwoRows
import org.ingres.parts.logic.StatusBarRows

/** Keterangan baris Status bar 2 baris di kelompok Layar. */
internal fun statusBarRowsSummary(ctx: Context, controller: PartsController): String =
    ctx.getString(if (controller.prefs.statusBarRows.on) R.string.io_summary_on else R.string.io_summary_off) + " · " +
        ctx.getString(R.string.sb_desc)

/**
 * Halaman Status bar 2 baris: susunan sisi kiri dan kanan, tukar baris, dan geser halus tiap
 * baris. Perubahan langsung terlihat di status bar.
 */
@Composable
internal fun StatusBarRowsScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = controller.prefs
    var style by remember { mutableStateOf(prefs.statusBarRows) }
    // Sisi yang susunannya sedang dipilih: true = kiri, false = kanan, null = tidak ada dialog.
    var dialogStart by remember { mutableStateOf<Boolean?>(null) }

    /** [persist] false = slider masih digeser (disimpan saat dilepas). */
    fun update(s: StatusBarRows.Style, persist: Boolean = true) {
        if (s == style && !persist) return
        style = s
        StatusBarTwoRows.set(context, prefs, s, persist)
    }
    DisposableEffect(Unit) { onDispose { if (prefs.statusBarRows != style) prefs.statusBarRows = style } }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.sb_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.sb_title)) {
                    SwitchRow(stringResource(R.string.sb_on), stringResource(R.string.sb_on_desc), style.on) { update(style.withOn(it)) }
                    SwitchRow(stringResource(R.string.sb_portrait), stringResource(R.string.sb_portrait_desc), style.portraitOnly) {
                        update(style.withPortraitOnly(it))
                    }
                }
            }
            item {
                Section(stringResource(R.string.sb_section_start)) {
                    ClickRow(stringResource(R.string.sb_layout), modeLabel(style.start)) { dialogStart = true }
                    if (style.start == StatusBarRows.TWO) {
                        SwitchRow(stringResource(R.string.sb_swap), stringResource(R.string.sb_swap_start_desc), style.startSwap) {
                            update(style.withStartSwap(it))
                        }
                    }
                    ShiftRows(style.start, style.start1, style.start2, { row, v -> update(style.withStartShift(row, v), persist = false) }, { update(style) })
                }
            }
            item {
                Section(stringResource(R.string.sb_section_end)) {
                    ClickRow(stringResource(R.string.sb_layout), modeLabel(style.end)) { dialogStart = false }
                    if (style.end == StatusBarRows.TWO) {
                        SwitchRow(stringResource(R.string.sb_swap), stringResource(R.string.sb_swap_end_desc), style.endSwap) {
                            update(style.withEndSwap(it))
                        }
                    }
                    ShiftRows(style.end, style.end1, style.end2, { row, v -> update(style.withEndShift(row, v), persist = false) }, { update(style) })
                }
            }
            item {
                Row(Modifier.padding(horizontal = 16.dp)) {
                    OutlinedButton(
                        onClick = { update(StatusBarRows.Style.DEFAULT.withOn(style.on)) },
                        enabled = style != StatusBarRows.Style.DEFAULT.withOn(style.on),
                    ) {
                        Text(stringResource(R.string.io_reset))
                    }
                }
            }
        }
    }

    dialogStart?.let { start ->
        ChoiceDialog(
            title = stringResource(if (start) R.string.sb_section_start else R.string.sb_section_end),
            options =
                listOf(StatusBarRows.TWO, StatusBarRows.TOP, StatusBarRows.CENTER, StatusBarRows.BOTTOM).map {
                    it.toString() to modeLabel(it)
                },
            selected = (if (start) style.start else style.end).toString(),
            onSelect = { update(if (start) style.withStart(it.toInt()) else style.withEnd(it.toInt())) },
            onDismiss = { dialogStart = null },
        )
    }
}

/** Slider geser halus untuk baris yang dipakai susunan [mode]. */
@Composable
private fun ShiftRows(mode: Int, shift1: Int, shift2: Int, onChange: (Int, Int) -> Unit, onDone: () -> Unit) {
    if (mode == StatusBarRows.TWO || mode == StatusBarRows.TOP) {
        ShiftRow(stringResource(R.string.sb_shift_top, shift1), shift1, { onChange(1, it) }, onDone)
    }
    if (mode == StatusBarRows.TWO || mode == StatusBarRows.BOTTOM) {
        ShiftRow(stringResource(R.string.sb_shift_bottom, shift2), shift2, { onChange(2, it) }, onDone)
    }
}

@Composable
private fun ShiftRow(text: String, value: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    val max = StatusBarRows.SHIFT_MAX
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(Math.round(it).coerceIn(-max, max)) },
            onValueChangeFinished = onDone,
            valueRange = -max.toFloat()..max.toFloat(),
        )
    }
}

@Composable
private fun modeLabel(mode: Int): String =
    stringResource(
        when (mode) {
            StatusBarRows.TWO -> R.string.sb_mode_two
            StatusBarRows.TOP -> R.string.sb_mode_top
            StatusBarRows.BOTTOM -> R.string.sb_mode_bottom
            else -> R.string.sb_mode_center
        },
    )

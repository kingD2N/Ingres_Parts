/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import org.ingres.parts.logic.MonetPalette
import org.ingres.parts.logic.StatusBarRows

/** Keterangan baris Status bar 2 baris di kelompok Layar. */
internal fun statusBarRowsSummary(ctx: Context, controller: PartsController): String {
    val on = controller.prefs.statusBarRows.on
    val state =
        when {
            StatusBarTwoRows.nativeKey(ctx) == null -> if (on) R.string.io_summary_on else R.string.io_summary_off
            on && !StatusBarTwoRows.isNativeOn(ctx) -> R.string.mp_use_parts
            else -> R.string.mp_use_rom
        }
    return ctx.getString(state) + " · " + ctx.getString(R.string.sb_desc)
}

/**
 * Halaman Status bar 2 baris: susunan sisi kiri dan kanan, tukar baris, dan geser halus tiap
 * baris. Perubahan langsung terlihat di status bar. Di ROM yang punya 2 baris sendiri, bagian atas
 * menjadi pilihan "Bawaan ROM" atau "Ingres Parts"; susunan kiri/kanan hanya tampil untuk pilihan
 * Ingres Parts, sedangkan ukuran dan warna jam berlaku untuk keduanya.
 */
@Composable
internal fun StatusBarRowsScreen(controller: PartsController, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = controller.prefs
    var style by remember { mutableStateOf(prefs.statusBarRows) }
    // Sisi yang susunannya sedang dipilih: true = kiri, false = kanan, null = tidak ada dialog.
    var dialogStart by remember { mutableStateOf<Boolean?>(null) }
    // Warna yang sedang diubah lewat kode/slider: true = jam, false = ikon dan teks.
    var colorDialog by remember { mutableStateOf<Boolean?>(null) }

    /** [persist] false = slider masih digeser (disimpan saat dilepas). */
    fun update(s: StatusBarRows.Style, persist: Boolean = true) {
        if (s == style && !persist) return
        style = s
        StatusBarTwoRows.set(context, prefs, s, persist)
    }
    DisposableEffect(Unit) { onDispose { if (prefs.statusBarRows != style) prefs.statusBarRows = style } }

    val nativeKey = remember { StatusBarTwoRows.nativeKey(context) }
    var nativeOn by remember { mutableStateOf(StatusBarTwoRows.isNativeOn(context)) }
    // Sakelar bawaan ROM bisa diubah dari menu ROM: yang terakhir dinyalakan yang dipakai.
    DisposableEffect(nativeKey) {
        val key = nativeKey
        fun sync() {
            nativeOn = StatusBarTwoRows.isNativeOn(context)
            if (key != null && nativeOn && style.on) {
                prefs.clearRomSaved(key)
                update(style.withOn(false))
            }
        }
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = sync()
            }
        if (key != null) {
            sync()
            context.contentResolver.registerContentObserver(Settings.System.getUriFor(key), false, observer)
        }
        onDispose { if (key != null) context.contentResolver.unregisterContentObserver(observer) }
    }
    // Susunan halaman ini yang dipakai; false hanya di ROM yang memakai 2 baris bawaannya.
    val parts = nativeKey == null || style.on

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.sb_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (nativeKey != null) {
                item {
                    Section(stringResource(R.string.sb_use)) {
                        RadioRow(stringResource(R.string.mp_use_rom), stringResource(R.string.sb_use_rom_desc), !parts) {
                            if (parts) style = StatusBarTwoRows.select(context, prefs, style, parts = false)
                        }
                        RadioRow(stringResource(R.string.mp_use_parts), stringResource(R.string.sb_use_parts_desc), parts) {
                            if (!parts) style = StatusBarTwoRows.select(context, prefs, style, parts = true)
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.sb_title)) {
                    if (nativeKey == null) {
                        SwitchRow(stringResource(R.string.sb_on), stringResource(R.string.sb_on_desc), style.on) { update(style.withOn(it)) }
                    } else if (!parts) {
                        SwitchRow(stringResource(R.string.sb_native_on), stringResource(R.string.sb_native_on_desc), nativeOn) {
                            nativeOn = it
                            StatusBarTwoRows.setNativeOn(context, prefs, it)
                        }
                    }
                    if (parts) {
                        SwitchRow(stringResource(R.string.sb_portrait), stringResource(R.string.sb_portrait_desc), style.portraitOnly) {
                            update(style.withPortraitOnly(it))
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.sb_section_clock)) {
                    ClockRow(style.clock, { update(style.withClock(it), persist = false) }, { update(style) })
                }
            }
            item {
                Section(stringResource(R.string.sb_section_color)) {
                    TintRows(R.string.sb_tint, R.string.sb_tint_desc, style.tint, StatusBarRows.COLORS[0], { update(style.withTint(it)) }) { colorDialog = false }
                    TintRows(R.string.sb_clock_tint, R.string.sb_clock_tint_desc, style.clockTint, StatusBarRows.COLORS[1], { update(style.withClockTint(it)) }) { colorDialog = true }
                }
            }
            if (parts) item {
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
            if (parts) item {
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

    colorDialog?.let { clock ->
        ColorDialog(
            name = stringResource(if (clock) R.string.sb_clock_tint else R.string.sb_tint),
            start = 0xFF000000.toInt() or (if (clock) style.clockTint else style.tint),
            onApply = {
                colorDialog = null
                val rgb = it and 0xFFFFFF
                update(if (clock) style.withClockTint(rgb) else style.withTint(rgb))
            },
            onReset = null,
            onDismiss = { colorDialog = null },
        )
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

/** Sakelar warna sendiri; saat menyala: bulatan warna siap pakai dan warna bebas (kode RRGGBB). */
@Composable
private fun TintRows(title: Int, desc: Int, value: Int, first: Int, onChange: (Int) -> Unit, onCustom: () -> Unit) {
    val on = value != StatusBarRows.TINT_OFF
    SwitchRow(stringResource(title), stringResource(desc), on) { onChange(if (it) first else StatusBarRows.TINT_OFF) }
    if (on) {
        ColorRow(stringResource(R.string.sb_tint_pick), value, StatusBarRows.COLORS) { onChange(it) }
        ClickRow(stringResource(R.string.sb_tint_custom), "#" + MonetPalette.hex(value), onCustom)
    }
}

/** Ukuran huruf jam, juga saat status bar 2 baris mati. */
@Composable
private fun ClockRow(value: Int, onChange: (Int) -> Unit, onDone: () -> Unit) {
    Column(Modifier.segmentStart().fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(stringResource(R.string.sb_clock_size, value), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.sb_clock_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(Math.round(it / StatusBarRows.CLOCK_STEP) * StatusBarRows.CLOCK_STEP) },
            onValueChangeFinished = onDone,
            valueRange = StatusBarRows.CLOCK_MIN.toFloat()..StatusBarRows.CLOCK_MAX.toFloat(),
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

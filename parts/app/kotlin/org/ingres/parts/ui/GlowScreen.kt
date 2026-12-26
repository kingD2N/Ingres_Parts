/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.ingres.parts.PartsController
import org.ingres.parts.R
import org.ingres.parts.logic.BubbleEdgeStyle
import org.ingres.parts.logic.GlowStyle
import org.ingres.parts.logic.MonetPalette
import org.ingres.parts.logic.TriggerAction

/** Efek cahaya di tepi layar: tombol bahu yang ditekan dan tab Game Toolbox. */
@Composable
internal fun GlowScreen(controller: PartsController, onBack: () -> Unit) {
    val prefs = controller.prefs
    var style by remember { mutableStateOf(prefs.glow) }
    var colorDialog by remember { mutableStateOf(false) }

    fun preview(vararg keys: Int) = keys.forEach { controller.triggerGlow.preview(style, it) }

    fun save() {
        prefs.glow = style
        controller.applyAll()
    }

    /** Ubah lalu simpan; [keys] = cahaya yang dinyalakan sebentar sebagai contoh. */
    fun set(next: GlowStyle, vararg keys: Int) {
        style = next
        save()
        preview(*keys)
    }

    Scaffold(topBar = { PartsTopBar(stringResource(R.string.glow_title), onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Section(stringResource(R.string.section_triggers)) {
                    SwitchRow(stringResource(R.string.glow_trigger), stringResource(R.string.glow_trigger_desc), style.trigger) {
                        set(style.withTrigger(it), *if (it) BOTH else NONE)
                    }
                    if (style.trigger) {
                        if (!controller.glowHasKeys) Hint(stringResource(R.string.glow_needs_action))
                        SwitchRow(stringResource(R.string.glow_lock), stringResource(R.string.glow_lock_desc), style.lock) {
                            set(style.withLock(it), *BOTH)
                        }
                        if (!style.lock) {
                            BubbleSlider(
                                stringResource(R.string.glow_upper, style.upper / 10), stringResource(R.string.glow_pos_desc),
                                style.upper / 10, 0, 100, 1,
                                { style = style.withUpper(it * 10); preview(TriggerAction.KEY_UPPER) }, ::save,
                            )
                            BubbleSlider(
                                stringResource(R.string.glow_lower, style.lower / 10), null,
                                style.lower / 10, 0, 100, 1,
                                { style = style.withLower(it * 10); preview(TriggerAction.KEY_LOWER) }, ::save,
                            )
                        }
                    }
                }
            }
            item {
                Section(stringResource(R.string.toolbox_title)) {
                    SwitchRow(stringResource(R.string.glow_toolbox), stringResource(R.string.glow_toolbox_desc), style.toolbox) {
                        set(style.withToolbox(it))
                    }
                }
            }
            if (style.trigger || style.toolbox) item {
                Section(stringResource(R.string.bubble_section_look)) {
                    ColorRow(stringResource(R.string.glow_color), style.color, BubbleEdgeStyle.COLORS) { set(style.withColor(it), *BOTH) }
                    ClickRow(stringResource(R.string.sb_tint_custom), "#" + MonetPalette.hex(style.color)) { colorDialog = true }
                    BubbleSlider(
                        stringResource(R.string.glow_length, style.length * 100 / GlowStyle.LENGTH_FULL), null,
                        style.length, GlowStyle.LENGTH_MIN, GlowStyle.LENGTH_MAX, 10,
                        { style = style.withLength(it); preview(*BOTH) }, ::save,
                    )
                    BubbleSlider(
                        stringResource(R.string.glow_alpha, style.alpha), null,
                        style.alpha, GlowStyle.ALPHA_MIN, GlowStyle.ALPHA_MAX, 10,
                        { style = style.withAlpha(it); preview(*BOTH) }, ::save,
                    )
                    ClickRow(stringResource(R.string.glow_test), stringResource(R.string.glow_test_desc)) { preview(*BOTH) }
                }
            }
        }
    }

    if (colorDialog) {
        ColorDialog(
            name = stringResource(R.string.glow_color),
            start = 0xFF000000.toInt() or style.color,
            onApply = {
                colorDialog = false
                set(style.withColor(it), *BOTH)
            },
            onReset = null,
            onDismiss = { colorDialog = false },
        )
    }
}

private val BOTH = intArrayOf(TriggerAction.KEY_UPPER, TriggerAction.KEY_LOWER)
private val NONE = intArrayOf()

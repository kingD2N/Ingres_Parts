/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.ingres.parts.R

// Halaman utama gaya dasbor (seperti Setelan RROS): kartu ringkasan dengan tombol bulat cepat,
// lalu kisi dua kolom untuk tiap kelompok. Hanya tampilan; semua aksi memakai pengaturan dan
// fungsi yang sama dengan halaman kelompok.

/** Tombol bulat di kartu ringkasan. [isSwitch] false = pintasan (membuka halaman). */
internal class QuickToggle(
    @DrawableRes val icon: Int,
    val label: String,
    val on: Boolean,
    val isSwitch: Boolean,
    val onClick: () -> Unit,
)

/** Hiasan kecil di kartu kelompok. */
internal sealed interface TileArt {
    class Bar(val fraction: Float) : TileArt
    class Dots(val filled: Int, val total: Int) : TileArt
    class Badge(val text: String) : TileArt
    class Lines(val first: Float, val second: Float) : TileArt
    class Pills(val on: Boolean) : TileArt
    object Grid : TileArt
}

/** Satu kartu kelompok di kisi halaman utama. [icon] null = ikon alat. */
internal class DashTile(
    @DrawableRes val icon: Int?,
    val title: String,
    val desc: String,
    val art: TileArt,
    val onClick: () -> Unit,
)

private val TileShape = RoundedCornerShape(26.dp)

@Composable
private fun accent(alpha: Float = 1f): Color = MaterialTheme.colorScheme.primary.copy(alpha = alpha)

/** Judul besar di atas halaman utama. */
@Composable
internal fun DashboardHeader(title: String, onAppearance: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_stat_parts),
            contentDescription = null,
            tint = accent(),
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineLarge.onBackdrop(),
            fontWeight = FontWeight.SemiBold,
            color = titleColor(),
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onAppearance, modifier = Modifier.glassPanel(CircleShape)) {
            Icon(
                painterResource(R.drawable.ic_ui_appearance),
                contentDescription = stringResource(R.string.look_title),
                tint = accent(),
            )
        }
    }
}

/** Kartu ringkasan: perangkat, baterai, suhu, dan tombol bulat cepat. */
@Composable
internal fun DashboardHero(
    title: String,
    subtitle: String,
    batteryLabel: String,
    batteryValue: String,
    batteryFraction: Float,
    batteryState: String,
    onBattery: () -> Unit,
    tempLabel: String,
    tempValue: String,
    tempFraction: Float,
    tempState: String,
    onTemp: () -> Unit,
    toggles: List<QuickToggle>,
) {
    val primary = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val glass = LocalBackdrop.current != null
    val back =
        if (glass) {
            Modifier.fillMaxWidth().glassPanel(TileShape).clip(TileShape)
        } else {
            Modifier.fillMaxWidth()
                .clip(TileShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(surface, surface, primary.copy(alpha = 0.22f)),
                        start = Offset(0f, Float.POSITIVE_INFINITY),
                        end = Offset(Float.POSITIVE_INFINITY, 0f),
                    ),
                )
        }
    Box(
        back
            .drawBehind {
                // Lengkung hiasan di pojok kanan bawah.
                val stroke = 22.dp.toPx()
                for (i in 0 until 3) {
                    val shift = i * stroke * 1.7f
                    drawArc(
                        color = primary.copy(alpha = 0.10f - i * 0.025f),
                        startAngle = 180f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(size.width * 0.55f + shift, size.height * 0.60f + shift),
                        size = Size(size.width, size.height),
                        style = Stroke(width = stroke),
                    )
                }
            }
            .then(if (glass) Modifier else Modifier.border(1.dp, accent(0.35f), TileShape)),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, accent(0.4f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_stat_parts),
                        contentDescription = null,
                        tint = accent(),
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = titleColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (glass) bodyColor() else accent(0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Row {
                HeroStat(batteryLabel, batteryValue, batteryFraction, batteryState, onBattery, Modifier.weight(1f))
                Spacer(Modifier.width(16.dp))
                HeroStat(tempLabel, tempValue, tempFraction, tempState, onTemp, Modifier.weight(1f))
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                for (t in toggles) QuickToggleButton(t)
            }
        }
    }
}

@Composable
private fun HeroStat(
    label: String,
    value: String,
    fraction: Float,
    state: String,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$label ›",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = titleColor(),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = titleColor())
        }
        Spacer(Modifier.height(8.dp))
        ProgressLine(fraction, 8)
        Spacer(Modifier.height(8.dp))
        Text(
            state,
            style = MaterialTheme.typography.bodyMedium,
            color = bodyColor(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProgressLine(fraction: Float, heightDp: Int) {
    Box(
        Modifier.fillMaxWidth()
            .height(heightDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
    ) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .clip(CircleShape)
                .background(accent()),
        )
    }
}

@Composable
private fun QuickToggleButton(t: QuickToggle) {
    val scheme = MaterialTheme.colorScheme
    val click =
        if (t.isSwitch) {
            Modifier.toggleable(value = t.on, role = Role.Switch, onValueChange = { t.onClick() })
        } else {
            Modifier.clickable(role = Role.Button, onClick = t.onClick)
        }
    Column(
        Modifier.width(78.dp).clip(RoundedCornerShape(16.dp)).then(click).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(56.dp)
                .clip(CircleShape)
                .background(if (t.on) scheme.primary else scheme.onSurface.copy(alpha = 0.08f))
                .border(1.dp, if (t.on) scheme.primary else scheme.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(t.icon),
                contentDescription = null,
                tint = if (t.on) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            t.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (t.on) scheme.primary else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** Kisi dua kolom; kartu dalam satu baris sama tinggi. */
@Composable
internal fun DashboardGrid(tiles: List<DashTile>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        for (pair in tiles.chunked(2)) {
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (tile in pair) DashTileCard(tile, Modifier.weight(1f).fillMaxHeight())
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun IconCircle(@DrawableRes icon: Int?) {
    Box(
        Modifier.size(48.dp).border(2.dp, accent(0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
        } else {
            Icon(Icons.Filled.Build, contentDescription = null, tint = accent(), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun DashTileCard(tile: DashTile, modifier: Modifier) {
    Column(
        modifier.cardPanel(TileShape, MaterialTheme.colorScheme.surface, accent(0.3f))
            .clickable(onClick = tile.onClick)
            .padding(16.dp),
    ) {
        IconCircle(tile.icon)
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.CenterStart) {
            TileArtView(tile.art)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            tile.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = titleColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            tile.desc,
            style = MaterialTheme.typography.bodySmall,
            color = bodyColor(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TileArtView(art: TileArt) {
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
    when (art) {
        is TileArt.Bar -> ProgressLine(art.fraction, 6)
        is TileArt.Lines ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ProgressLine(art.first, 4)
                ProgressLine(art.second, 4)
            }
        is TileArt.Dots ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until art.total) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(if (i < art.filled) accent() else dim))
                }
            }
        is TileArt.Badge ->
            Box(
                Modifier.clip(RoundedCornerShape(12.dp))
                    .background(accent(0.15f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(art.text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = accent())
            }
        is TileArt.Pills ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0 until 2) {
                    Box(
                        Modifier.width(28.dp).height(10.dp).clip(CircleShape)
                            .background(if (art.on) accent() else dim),
                    )
                }
            }
        TileArt.Grid ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (r in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (c in 0 until 3) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if ((r + c) % 2 == 0) accent() else dim))
                        }
                    }
                }
            }
    }
}

/** Baris lebar untuk "Fitur lain" (seperti baris Sistem di Setelan). */
@Composable
internal fun DashboardWideRow(@DrawableRes icon: Int, title: String, desc: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .cardPanel(TileShape, MaterialTheme.colorScheme.surface, accent(0.3f))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconCircle(icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = titleColor())
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = bodyColor(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = accent())
    }
}

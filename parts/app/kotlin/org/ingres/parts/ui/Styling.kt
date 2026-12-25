/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.ingres.parts.R

// Halaman dalam gaya Setelan RROS: bilah atas dengan tombol kembali bulat dan judul hijau,
// lalu tiap kelompok berupa daftar bersegmen (tiap baris kotak sendiri, sudut luar membulat).
// Hanya tampilan; isi dan aksi tiap baris tidak berubah. Di tampilan Kaca kotaknya digambar oleh
// GlassBrush (Glass.kt).

/** Penanda baris yang memulai segmen baru. Anak tanpa penanda ikut segmen sebelumnya. */
private const val SEGMENT_START = "ingres_segment_start"

internal fun Modifier.segmentStart(): Modifier = this.layoutId(SEGMENT_START)

/** Warna kotak segmen: abu gelap di atas latar hitam, varian permukaan di tema terang. */
@Composable
private fun segmentColor(): Color =
    if (isSystemInDarkTheme()) Color(0xFF161616) else MaterialTheme.colorScheme.surfaceVariant

/** Bilah atas halaman dalam: tombol kembali bulat + judul hijau. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PartsTopBar(title: String, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalBackdrop.current != null
    val circle = if (isSystemInDarkTheme()) Color(0xFF1C1C1C) else scheme.surfaceVariant
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.Medium, style = LocalTextStyle.current.onBackdrop()) },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier =
                    Modifier.padding(start = 4.dp).let {
                        if (glass) it.glassPanel(CircleShape) else it.background(circle, CircleShape)
                    },
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = scheme.background,
                titleContentColor = titleColor(),
                navigationIconContentColor = scheme.primary,
            ),
    )
}

/** Judul kelompok di atas daftar bersegmen. */
@Composable
internal fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium.onBackdrop(),
        fontWeight = FontWeight.Medium,
        color = titleColor(),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
    )
}

/** Batas tiap segmen hasil pengukuran terakhir (dibaca saat menggambar). */
private class SegmentBounds(val tops: IntArray, val bottoms: IntArray)

/**
 * Daftar bersegmen: anak ditumpuk ke bawah; anak bertanda [segmentStart] (dan anak pertama)
 * memulai kotak baru, anak lain (teks status, slider, tombol) ikut kotak sebelumnya.
 * Celah antarkotak 3 dp, sudut luar 24 dp, sudut dalam 6 dp.
 */
@Composable
internal fun SegmentedColumn(content: @Composable () -> Unit) {
    val color = segmentColor()
    // Tampilan Kaca: tiap kotak memperlihatkan latar di belakangnya dalam versi buram.
    val glass = rememberGlassBrush()
    // State: kalau batas segmen berubah, kotak digambar ulang walau tinggi total sama.
    val boundsState = remember { mutableStateOf(SegmentBounds(IntArray(0), IntArray(0))) }
    Layout(
        content = content,
        modifier =
            Modifier.fillMaxWidth().trackGlass(glass).drawBehind {
                val bounds = boundsState.value
                val n = bounds.tops.size
                val outer = 24.dp.toPx()
                val inner = 6.dp.toPx()
                for (i in 0 until n) {
                    val top = if (i == 0) outer else inner
                    val bottom = if (i == n - 1) outer else inner
                    val path = Path()
                    path.addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = bounds.tops[i].toFloat(),
                            right = size.width,
                            bottom = bounds.bottoms[i].toFloat(),
                            topLeftCornerRadius = CornerRadius(top, top),
                            topRightCornerRadius = CornerRadius(top, top),
                            bottomRightCornerRadius = CornerRadius(bottom, bottom),
                            bottomLeftCornerRadius = CornerRadius(bottom, bottom),
                        ),
                    )
                    if (glass != null) glass.draw(this, path, bounds.tops[i].toFloat(), bounds.bottoms[i].toFloat(), 1.dp.toPx())
                    else drawPath(path, color)
                }
            },
    ) { measurables, constraints ->
        val gap = 3.dp.roundToPx()
        val pad = 6.dp.roundToPx()
        val child = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(child) }
        val starts = measurables.mapIndexed { i, m -> i == 0 || m.layoutId == SEGMENT_START }
        val ys = IntArray(placeables.size)
        val tops = ArrayList<Int>()
        val bottoms = ArrayList<Int>()
        var y = 0
        for (i in placeables.indices) {
            if (starts[i]) {
                if (tops.isNotEmpty()) {
                    y += pad
                    bottoms.add(y)
                    y += gap
                }
                tops.add(y)
                y += pad
            }
            ys[i] = y
            y += placeables[i].height
        }
        if (tops.isNotEmpty()) {
            y += pad
            bottoms.add(y)
        }
        val newTops = tops.toIntArray()
        val newBottoms = bottoms.toIntArray()
        val old = boundsState.value
        if (!old.tops.contentEquals(newTops) || !old.bottoms.contentEquals(newBottoms)) {
            boundsState.value = SegmentBounds(newTops, newBottoms)
        }
        val width = constraints.maxWidth
        layout(width, y) {
            for (i in placeables.indices) placeables[i].placeRelative(0, ys[i])
        }
    }
}

/** Kelompok halaman dalam: judul hijau lalu daftar bersegmen. */
@Composable
internal fun SegmentedSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(title)
        SegmentedColumn(content)
    }
}

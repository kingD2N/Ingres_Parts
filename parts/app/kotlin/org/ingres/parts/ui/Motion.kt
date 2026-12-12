/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/**
 * Gerak pindah halaman seperti Setelan Android: halaman baru masuk dari kanan sambil muncul
 * perlahan, halaman lama bergeser sedikit ke kiri lalu memudar. Kembali = kebalikannya, halaman
 * yang ditutup tetap di atas sampai hilang. Kurva "emphasized" Material 3: cepat di awal, lalu
 * melambat halus di akhir.
 */
private val PageEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val PAGE_MS = 420

/** [forward] = membuka halaman (masuk), false = kembali. */
internal fun pageTransform(forward: Boolean): ContentTransform {
    val dir = if (forward) 1 else -1
    val enter =
        slideInHorizontally(tween(PAGE_MS, easing = PageEasing)) { w -> dir * w / 4 } +
            fadeIn(tween(PAGE_MS / 2, delayMillis = 40, easing = LinearEasing))
    val exit =
        slideOutHorizontally(tween(PAGE_MS, easing = PageEasing)) { w -> -dir * w / 4 } +
            fadeOut(tween(PAGE_MS / 3, easing = LinearEasing))
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        targetContentZIndex = if (forward) 1f else -1f,
        sizeTransform = SizeTransform(clip = false),
    )
}

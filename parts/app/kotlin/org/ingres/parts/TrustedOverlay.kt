/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts

import android.util.Log
import android.view.WindowManager

/**
 * Tandai jendela melayang sebagai tepercaya. Wajib untuk setiap jendela Ingres Parts yang tampil di atas
 * aplikasi lain: tanpa ini Android memberi tahu aplikasi di bawahnya bahwa layarnya tertutup, dan
 * halaman sensitif menolak sentuhan. Pemasang aplikasi Lunaris menolak semua tombolnya walau yang
 * menutupi hanya garis tipis di tepi; halaman pembayaran dan izin bisa berlaku sama.
 */
internal fun WindowManager.LayoutParams.trusted() {
    try {
        setTrustedOverlay()
    } catch (e: Throwable) {
        Log.w("IngresParts", "Jendela $title tidak bisa ditandai tepercaya", e)
    }
}

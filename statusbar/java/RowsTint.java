/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.ingres;

import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.view.View;

/**
 * Warna isi status bar: gambar tiap anak dikalikan dengan warna pilihan. Ikon putih (latar gelap)
 * menjadi warna itu, ikon hitam (latar terang) tetap hitam sehingga selalu terbaca, dan perpindahan
 * gelap-terang bawaan SystemUI tetap mulus. Kode pewarna ROM tidak disentuh, jadi berlaku juga
 * untuk ikon dan baterai versi Compose.
 */
final class RowsTint {
    private static int sIconRgb = StatusBarRows.TINT_OFF;
    private static int sClockRgb = StatusBarRows.TINT_OFF;
    private static Paint sIconPaint;
    private static Paint sClockPaint;

    private RowsTint() {}

    /** Kuas untuk jam atau isi lain; null = warna bawaan. Hanya dipakai di thread utama. */
    private static Paint paint(boolean clock) {
        int rgb = RowsState.tint(clock);
        if (rgb == StatusBarRows.TINT_OFF) return null;
        if (clock) {
            if (rgb != sClockRgb) {
                sClockPaint = make(rgb);
                sClockRgb = rgb;
            }
            return sClockPaint;
        }
        if (rgb != sIconRgb) {
            sIconPaint = make(rgb);
            sIconRgb = rgb;
        }
        return sIconPaint;
    }

    private static Paint make(int rgb) {
        ColorMatrix m = new ColorMatrix();
        m.setScale((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
        Paint p = new Paint();
        p.setColorFilter(new ColorMatrixColorFilter(m));
        return p;
    }

    /**
     * Siapkan lapisan berwarna sebelum [child] digambar induknya. Hasilnya untuk
     * {@link Canvas#restoreToCount}, atau -1 bila tidak diwarnai.
     */
    static int begin(Canvas canvas, View child, boolean clock) {
        Paint p = paint(clock);
        if (p == null || child.getWidth() == 0 || child.getHeight() == 0) return -1;
        // Batas lapisan dilebihkan: isi boleh melewati batas view (jam besar, ikon yang bergerak).
        float pad = child.getHeight();
        return canvas.saveLayer(child.getX() - pad, child.getY() - pad, child.getX() + child.getWidth() + pad,
                child.getY() + child.getHeight() + pad, p);
    }

    static void end(Canvas canvas, int save) {
        if (save >= 0) canvas.restoreToCount(save);
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.ingres;

import android.view.View;
import android.view.View.MeasureSpec;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/**
 * Menyusun anak sebuah LinearLayout mendatar menjadi dua baris tanpa memindahkan view ke induk
 * lain, sehingga kode SystemUI yang memegang view itu (jam, ikon, animasi) tidak terpengaruh.
 *
 * <p>Tiap anak diukur dengan tinggi biasanya lalu diletakkan dengan titik tengah di garis tengah
 * barisnya; boleh melewati batas induk (clipChildren mati) karena gambarnya sendiri lebih kecil.
 */
final class RowsEngine {
    /** Kelompok anak: dua baris sekaligus (mis. chip aktivitas), baris atas, baris bawah. */
    static final int BOTH = 0;
    static final int ROW_1 = 1;
    static final int ROW_2 = 2;

    interface Groups {
        int of(View child);
    }

    /** Lebar tiap kelompok hasil {@link #measure}. */
    final int[] widths = new int[3];
    private int mWidth;
    private int mHeight;

    int width() {
        return mWidth;
    }

    int height() {
        return mHeight;
    }

    void measure(ViewGroup parent, Groups groups, int widthSpec, int heightSpec) {
        widths[BOTH] = widths[ROW_1] = widths[ROW_2] = 0;
        int tallest = 0;
        // Yang memakai dua baris diukur dulu, sisanya berbagi lebar yang tersisa per baris.
        for (int group = BOTH; group <= ROW_2; group++) {
            for (int i = 0; i < parent.getChildCount(); i++) {
                View child = parent.getChildAt(i);
                if (child.getVisibility() == View.GONE || groups.of(child) != group) continue;
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                int used = widths[group] + (group == BOTH ? 0 : widths[BOTH]);
                int margins = lp.leftMargin + lp.rightMargin;
                // Lebar 0 + weight (statusIcons) = selebar isinya.
                int lpWidth = lp.width == 0 && lp.weight > 0 ? ViewGroup.LayoutParams.WRAP_CONTENT : lp.width;
                child.measure(
                        ViewGroup.getChildMeasureSpec(widthSpec,
                                parent.getPaddingLeft() + parent.getPaddingRight() + margins + used, lpWidth),
                        ViewGroup.getChildMeasureSpec(heightSpec,
                                parent.getPaddingTop() + parent.getPaddingBottom() + lp.topMargin + lp.bottomMargin,
                                lp.height));
                widths[group] += child.getMeasuredWidth() + margins;
                tallest = Math.max(tallest, child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin);
            }
        }
        int content = widths[BOTH] + Math.max(widths[ROW_1], widths[ROW_2]);
        mWidth = View.resolveSize(content + parent.getPaddingLeft() + parent.getPaddingRight(), widthSpec);
        mHeight = View.resolveSize(tallest + parent.getPaddingTop() + parent.getPaddingBottom(), heightSpec);
    }

    /**
     * @param alignEnd isi merapat ke ujung (sisi kanan status bar), bukan ke awal
     * @param shift1 geser garis tengah baris 1 (px), positif = ke bawah
     * @param shift2 geser garis tengah baris 2 (px)
     */
    void layout(ViewGroup parent, Groups groups, boolean alignEnd, int shift1, int shift2) {
        boolean rtl = parent.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int left = parent.getPaddingLeft();
        int right = parent.getWidth() - parent.getPaddingRight();
        int top = parent.getPaddingTop();
        int height = parent.getHeight() - top - parent.getPaddingBottom();
        int rows = Math.max(widths[ROW_1], widths[ROW_2]);
        boolean toRight = alignEnd != rtl;
        for (int group = BOTH; group <= ROW_2; group++) {
            int center;
            int x;
            if (group == BOTH) {
                center = top + height / 2;
                // Di sebelah dalam kedua baris (dekat lubang kamera).
                x = toRight ? right - rows - widths[BOTH] : left + rows;
            } else {
                center = top + StatusBarRows.rowCenter(height, group) + (group == ROW_1 ? shift1 : shift2);
                x = toRight ? right - widths[group] : left;
            }
            int count = parent.getChildCount();
            for (int n = 0; n < count; n++) {
                View child = parent.getChildAt(rtl ? count - 1 - n : n);
                if (child.getVisibility() == View.GONE || groups.of(child) != group) continue;
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                int w = child.getMeasuredWidth();
                int h = child.getMeasuredHeight();
                int y = center - h / 2;
                x += lp.leftMargin;
                child.layout(x, y, x + w, y + h);
                x += w + lp.rightMargin;
            }
        }
    }

    /** Geser semua anak (susunan 1 baris di atas / di bawah). */
    static void shiftAll(ViewGroup parent, int dy) {
        if (dy == 0) return;
        for (int i = 0; i < parent.getChildCount(); i++) {
            parent.getChildAt(i).offsetTopAndBottom(dy);
        }
    }

    /** Tinggi pasti dari spec induk (status bar selalu EXACTLY). */
    static int sizeOf(int spec) {
        return MeasureSpec.getMode(spec) == MeasureSpec.UNSPECIFIED ? 0 : MeasureSpec.getSize(spec);
    }
}

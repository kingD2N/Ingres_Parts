/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.ingres;

import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * Ukuran huruf satu jam status bar, dalam persen dari ukuran yang dipasang ROM. ROM memasang ulang
 * ukurannya sendiri saat ukuran font sistem berubah; ukuran itu lalu dipakai sebagai dasar baru.
 */
final class RowsClock {
    private final int mId;
    /** Ukuran dari ROM (px) dan ukuran yang terakhir kita pasang (0 = jam tidak disentuh). */
    private float mBase;
    private float mSet;

    RowsClock(int id) {
        mId = id;
    }

    /** Dipanggil sebelum [parent] mengukur isinya. 100% = tidak menyentuh jam. */
    void apply(ViewGroup parent) {
        int percent = RowsState.clockPercent();
        boolean stock = percent == StatusBarRows.CLOCK_DEFAULT;
        if (stock && mSet == 0) return;
        try {
            View view = parent.findViewById(mId);
            if (!(view instanceof TextView)) return;
            TextView clock = (TextView) view;
            float now = clock.getTextSize();
            if (mSet == 0 || now != mSet) mBase = now;
            float want = stock ? mBase : Math.round(mBase * percent / 100f);
            if (now != want) clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, want);
            mSet = stock ? 0 : want;
        } catch (RuntimeException e) {
            RowsState.fail("ukuran jam", e);
        }
    }
}

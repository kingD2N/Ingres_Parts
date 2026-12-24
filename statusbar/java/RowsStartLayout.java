/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.ingres;

import android.content.Context;
import android.content.res.Configuration;
import android.util.AttributeSet;
import android.view.View;
import android.widget.LinearLayout;

import com.android.systemui.res.R;

/**
 * Sisi kiri status bar (status_bar_start_side_except_heads_up). Dua baris: jam dan kecepatan
 * internet di atas; nama operator, logo, dan ikon notifikasi di bawah. Chip aktivitas (telepon,
 * timer, perekam) lebih tinggi dari satu baris, jadi diletakkan di sampingnya setinggi dua baris.
 * Setelan mati = LinearLayout biasa.
 */
public class RowsStartLayout extends LinearLayout {
    private final RowsEngine mEngine = new RowsEngine();
    private final RowsEngine.Groups mGroups = this::groupOf;
    /** Gaya yang dipakai pengukuran terakhir (null = bawaan), supaya onLayout selalu cocok. */
    private StatusBarRows.Style mStyle;
    private boolean mTwoRows;

    public RowsStartLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        RowsState.attach(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        RowsState.detach(this);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        requestLayout();
    }

    private int groupOf(View child) {
        int id = child.getId();
        if (id == R.id.ongoing_activity_chip_primary || id == R.id.ongoing_activity_chip_secondary
                || id == View.NO_ID) { // ComposeView chip aktivitas tidak punya id
            return RowsEngine.BOTH;
        }
        boolean top = id == R.id.clock || id == R.id.network_speed_left_container;
        boolean swap = mStyle != null && mStyle.startSwap;
        return top != swap ? RowsEngine.ROW_1 : RowsEngine.ROW_2;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        mStyle = RowsState.active(this);
        mTwoRows = mStyle != null && mStyle.start == StatusBarRows.TWO;
        if (mTwoRows) {
            try {
                mEngine.measure(this, mGroups, widthMeasureSpec, heightMeasureSpec);
                setMeasuredDimension(mEngine.width(), mEngine.height());
                return;
            } catch (RuntimeException e) {
                RowsState.fail("ukur kiri", e);
                mStyle = null;
                mTwoRows = false;
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        StatusBarRows.Style s = mStyle;
        if (s == null) {
            super.onLayout(changed, l, t, r, b);
            return;
        }
        float density = RowsState.density(this);
        if (mTwoRows) {
            mEngine.layout(this, mGroups, false, Math.round(s.start1 * density), Math.round(s.start2 * density));
        } else {
            super.onLayout(changed, l, t, r, b);
            RowsEngine.shiftAll(this, s.singleShift(s.start, b - t, density, s.start1, s.start2));
        }
    }
}

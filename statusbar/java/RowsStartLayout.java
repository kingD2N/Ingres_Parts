/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.ingres;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

/**
 * Sisi kiri status bar (status_bar_start_side_except_heads_up). Dua baris: jam dan kecepatan
 * internet di atas; nama operator, logo, dan ikon notifikasi di bawah. Chip aktivitas (telepon,
 * timer, perekam) dan pemantau trafik LineageOS (teksnya sudah dua baris) lebih tinggi dari satu
 * baris, jadi diletakkan di sampingnya setinggi dua baris. Setelan mati = LinearLayout biasa.
 */
public class RowsStartLayout extends LinearLayout {
    private final RowsEngine mEngine = new RowsEngine();
    private final RowsEngine.Groups mGroups = this::groupOf;
    /** Gaya yang dipakai pengukuran terakhir (null = bawaan), supaya onLayout selalu cocok. */
    private StatusBarRows.Style mStyle;
    private boolean mTwoRows;
    /** Android 17: wadah ikon notifikasi sedang berisi chip (keduanya tidak pernah tampil bersamaan). */
    private boolean mChipArea;
    private final RowsClock mClock = new RowsClock(RowsIds.CLOCK);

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

    /** Jam, atau pembungkusnya (PenguinOS menaruh jam di dalam kolom tanpa id). */
    private static boolean isClock(View child) {
        int id = child.getId();
        return id == RowsIds.CLOCK || id == View.NO_ID && child.findViewById(RowsIds.CLOCK) != null;
    }

    private static boolean isChip(View child) {
        int id = child.getId();
        if (id == RowsIds.CHIP_AREA) return chipIn(child);
        // ComposeView chip aktivitas tidak punya id.
        return id == RowsIds.CHIP_1 || id == RowsIds.CHIP_2 || id == RowsIds.CHIP_3 ||
                 id == View.NO_ID && !isClock(child);
    }

    /**
     * Android 17 bisa menaruh ComposeView chip (tanpa id) di dalam wadah ikon notifikasi. Chip yang
     * disembunyikan masih menyisakan jarak 4 dp, jadi lebar sekecil itu berarti tidak ada chip.
     */
    private static boolean chipIn(View area) {
        if (!(area instanceof ViewGroup)) return false;
        float min = 12 * RowsState.density(area);
        for (int i = 0; i < ((ViewGroup) area).getChildCount(); i++) {
            View v = ((ViewGroup) area).getChildAt(i);
            if (v.getId() == View.NO_ID && v.getVisibility() != GONE && v.getMeasuredWidth() > min) return true;
        }
        return false;
    }

    /** Chip aktivitas punya warna latarnya sendiri, jadi tidak ikut diwarnai. */
    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        int save = isChip(child) ? -1 : RowsTint.begin(canvas, child, isClock(child));
        boolean more = super.drawChild(canvas, child, drawingTime);
        RowsTint.end(canvas, save);
        return more;
    }

    private int groupOf(View child) {
        int id = child.getId();
        if (id == RowsIds.CHIP_AREA ? mChipArea : id == RowsIds.TRAFFIC_START || isChip(child)) return RowsEngine.BOTH;
        boolean top = id == RowsIds.NET_SPEED || id == RowsIds.WEATHER || isClock(child);
        boolean swap = mStyle != null && mStyle.startSwap;
        return top != swap ? RowsEngine.ROW_1 : RowsEngine.ROW_2;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        mClock.apply(this);
        mStyle = RowsState.active(this);
        mTwoRows = mStyle != null && mStyle.start == StatusBarRows.TWO;
        if (mTwoRows) {
            try {
                // Status bar 2 baris bawaan ROM (sedang mati) mencatat susunannya sendiri di sini.
                if (RowsIds.NATIVE_KEY != null) super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                View area = findViewById(RowsIds.CHIP_AREA);
                mChipArea = area != null && chipIn(area);
                mEngine.measure(this, mGroups, widthMeasureSpec, heightMeasureSpec);
                // Chip baru ketahuan muncul / hilang setelah isinya diukur.
                if (area != null && chipIn(area) != mChipArea) {
                    mChipArea = !mChipArea;
                    mEngine.measure(this, mGroups, widthMeasureSpec, heightMeasureSpec);
                }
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

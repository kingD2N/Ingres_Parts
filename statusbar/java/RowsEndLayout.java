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

import com.android.keyguard.AlphaOptimizedLinearLayout;

/**
 * Sisi kanan status bar (status_bar_end_side_content). Satu baris di atas / di bawah = seluruh
 * isinya digeser. Dua baris = system_icons diberi tinggi penuh dan membaginya sendiri
 * ({@link RowsSystemIcons}). Setelan mati = AlphaOptimizedLinearLayout biasa.
 */
public class RowsEndLayout extends AlphaOptimizedLinearLayout {
    private StatusBarRows.Style mStyle;
    private int mMode = StatusBarRows.CENTER;

    public RowsEndLayout(Context context, AttributeSet attrs) {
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

    /** Ikon status versi Compose dipakai ROM ini: system_icons disembunyikan. */
    private boolean composeIcons() {
        View icons = findViewById(RowsIds.SYSTEM_ICONS);
        return icons == null || icons.getVisibility() == GONE;
    }

    /**
     * system_icons mewarnai anaknya sendiri; foto pengguna di pengalih pengguna dan chip (ComposeView
     * tanpa id di samping system_icons) tidak diwarnai.
     */
    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        int id = child.getId();
        boolean skip = id == RowsIds.SYSTEM_ICONS || id == RowsIds.USER_SWITCHER
                || id == View.NO_ID && !composeIcons();
        int save = skip ? -1 : RowsTint.begin(canvas, child, false);
        boolean more = super.drawChild(canvas, child, drawingTime);
        RowsTint.end(canvas, save);
        return more;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        mStyle = RowsState.active(this);
        mMode = mStyle == null ? StatusBarRows.CENTER : mStyle.end;
        if (mMode == StatusBarRows.TWO) {
            // Ikon status versi Compose (system_icons disembunyikan) tidak bisa dibagi dua baris.
            if (composeIcons()) mMode = StatusBarRows.BOTTOM;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void measureChildWithMargins(View child, int parentWidthMeasureSpec, int widthUsed,
            int parentHeightMeasureSpec, int heightUsed) {
        int height = RowsEngine.sizeOf(parentHeightMeasureSpec) - getPaddingTop() - getPaddingBottom();
        if (mMode != StatusBarRows.TWO || child.getId() != RowsIds.SYSTEM_ICONS || height <= 0) {
            super.measureChildWithMargins(child, parentWidthMeasureSpec, widthUsed, parentHeightMeasureSpec, heightUsed);
            return;
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
        child.measure(
                getChildMeasureSpec(parentWidthMeasureSpec,
                        getPaddingLeft() + getPaddingRight() + lp.leftMargin + lp.rightMargin + widthUsed, lp.width),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        StatusBarRows.Style s = mStyle;
        if (s == null) return;
        RowsEngine.shiftAll(this, s.singleShift(mMode, b - t, RowsState.density(this), s.end1, s.end2));
    }
}

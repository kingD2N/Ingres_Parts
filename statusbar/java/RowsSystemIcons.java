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
import android.view.ViewParent;
import android.widget.LinearLayout;


/**
 * system_icons: ikon status di atas, baterai (dan jam kanan) di bawah. Layout ini juga dipakai
 * layar kunci; di sana, dan bila setelan mati, tetap LinearLayout biasa.
 */
public class RowsSystemIcons extends LinearLayout {
    private final RowsEngine mEngine = new RowsEngine();
    private final RowsEngine.Groups mGroups = this::groupOf;
    private StatusBarRows.Style mStyle;
    private boolean mInStatusBar;
    private final RowsClock mClock = new RowsClock(RowsIds.CLOCK_RIGHT);

    public RowsSystemIcons(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mInStatusBar = false;
        for (ViewParent p = getParent(); p instanceof View; p = p.getParent()) {
            if (p instanceof RowsEndLayout) {
                mInStatusBar = true;
                break;
            }
        }
        if (mInStatusBar) RowsState.attach(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        RowsState.detach(this);
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (mInStatusBar) requestLayout();
    }

    @Override
    protected boolean drawChild(Canvas canvas, View child, long drawingTime) {
        int save = mInStatusBar ? RowsTint.begin(canvas, child, child.getId() == RowsIds.RIGHT_CLOCK) : -1;
        boolean more = super.drawChild(canvas, child, drawingTime);
        RowsTint.end(canvas, save);
        return more;
    }

    private int groupOf(View child) {
        boolean top = child.getId() == RowsIds.STATUS_ICONS;
        boolean swap = mStyle != null && mStyle.endSwap;
        return top != swap ? RowsEngine.ROW_1 : RowsEngine.ROW_2;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (mInStatusBar) mClock.apply(this);
        mStyle = mInStatusBar ? RowsState.active(this) : null;
        if (mStyle != null && mStyle.end != StatusBarRows.TWO) mStyle = null;
        if (mStyle != null) {
            try {
                // Status bar 2 baris bawaan ROM (sedang mati) mencatat susunannya sendiri di sini.
                if (RowsIds.NATIVE_KEY != null) super.onMeasure(widthMeasureSpec, heightMeasureSpec);
                mEngine.measure(this, mGroups, widthMeasureSpec, heightMeasureSpec);
                setMeasuredDimension(mEngine.width(), mEngine.height());
                return;
            } catch (RuntimeException e) {
                RowsState.fail("ukur kanan", e);
                mStyle = null;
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
        mEngine.layout(this, mGroups, true, Math.round(s.end1 * density), Math.round(s.end2 * density));
    }
}

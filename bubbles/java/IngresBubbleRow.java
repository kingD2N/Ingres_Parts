/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.wm.shell.bubbles;

import android.animation.ValueAnimator;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.android.wm.shell.shared.bubbles.RelativeTouchListener;

/**
 * Baris gelembung yang lebih panjang dari layar: digeser dengan jari searah baris, meluncur saat
 * dilepas, dan gelembung yang baru dipilih selalu dibawa masuk layar. Selama semua gelembung muat,
 * kelas ini tidak mengubah apa pun. Semua dipanggil di thread utama Shell.
 */
final class IngresBubbleRow {
    private static final int UNDECIDED = 0;
    private static final int DRAG = 1;
    private static final int SCROLL = 2;

    /** Lama luncuran (ms) dan jaraknya: kecepatan (px/detik) x FLING. */
    private static final int FLING_MS = 450;
    private static final float FLING = 0.22f;

    /** Tampilan yang barisnya digeser; diisi BubbleStackView setiap menghitung posisi. */
    BubbleStackView mStack;

    /** Jarak geser dari gelembung pertama, dan geser terjauh (0 = semua muat), dalam px. */
    private float mOffset;
    private float mMax;
    private float mFirst;
    private float mLast;
    private float mSize;
    private boolean mVertical;
    /** RTL: gelembung pertama ada di kanan. */
    private boolean mReversed;

    private String mSelected;
    private int mMode;
    private float mDown;
    private float mStart;
    private ValueAnimator mFling;

    /** Tombol "+" (overflow) tidak bisa ditarik, tetapi barisnya tetap bisa digeser dari situ. */
    final RelativeTouchListener mOverflowTouch = new RelativeTouchListener() {
        @Override
        public boolean onDown(View v, MotionEvent ev) {
            IngresBubbleRow.this.onDown();
            return scrolls();
        }

        @Override
        public void onMove(View v, MotionEvent ev, float x, float y, float dx, float dy) {
            if (IngresBubbleRow.this.onMove(true, dx, dy)) mStack.ingresRowMoved();
        }

        @Override
        public void onUp(View v, MotionEvent ev, float x, float y, float dx, float dy, float velX,
                float velY) {
            IngresBubbleRow.this.onUp(velX, velY);
        }
    };

    /** Baris lebih panjang dari layar. */
    boolean scrolls() {
        return mMax > 0;
    }

    /** Gelembung dibuka lagi: mulai dari gelembung yang dipilih. */
    void reset() {
        cancelFling();
        mOffset = 0;
        mSelected = null;
    }

    /**
     * Awal baris (px).
     *
     * @param centered awal baris bawaan (di tengah layar), dipakai bila semua muat
     * @param total panjang seluruh baris
     * @param first tepi awal ruang yang tersedia
     * @param last tepi akhir ruang yang tersedia
     * @param pitch jarak antar gelembung
     */
    float start(float centered, float total, float first, float last, float pitch, float size,
            boolean vertical, boolean reversed, BubbleStackView.StackViewState state) {
        mMax = Math.max(0, total - (last - first));
        if (mMax <= 0) {
            mOffset = 0;
            mSelected = null;
            return centered;
        }
        mFirst = first;
        mLast = last;
        mSize = size;
        mVertical = vertical;
        mReversed = reversed;
        final BubbleViewProvider selected = mStack == null ? null : mStack.getExpandedBubble();
        if (selected != null && state.selectedIndex >= 0
                && !selected.getKey().equals(mSelected)) {
            mSelected = selected.getKey();
            reveal(state.selectedIndex * pitch, pitch / 2);
        }
        mOffset = clamp(mOffset);
        return reversed ? first - (mMax - mOffset) : first - mOffset;
    }

    /** Bawa gelembung di jarak {@code pos} ke dalam layar, tetangganya terlihat separuh. */
    private void reveal(float pos, float peek) {
        final float before = mOffset;
        final float view = mLast - mFirst;
        if (pos < mOffset) {
            mOffset = clamp(pos - peek);
        } else if (pos + mSize > mOffset + view) {
            mOffset = clamp(pos + mSize - view + peek);
        }
        if (mOffset != before) {
            cancelFling();
            // Gelembung lain ikut bergeser, setelah hitungan yang sedang berjalan selesai.
            mStack.post(mStack::ingresRowSettle);
        }
    }

    /** Segitiga penunjuk berhenti di tepi bila gelembung yang dipilih sedang di luar layar. */
    float clampPointer(float bubblePosition) {
        return scrolls() ? Math.max(mFirst, Math.min(mLast - mSize, bubblePosition)) : bubblePosition;
    }

    void onDown() {
        cancelFling();
        mMode = UNDECIDED;
    }

    /** @return true bila gerakan ini menggeser baris (bukan menarik gelembung keluar) */
    boolean onMove(boolean expanded, float dx, float dy) {
        if (!expanded || !scrolls()) return false;
        final float along = mVertical ? dy : dx;
        if (mMode == UNDECIDED) {
            mMode = Math.abs(along) >= Math.abs(mVertical ? dx : dy) ? SCROLL : DRAG;
            mDown = along;
            mStart = mOffset;
        }
        if (mMode != SCROLL) return false;
        mOffset = clamp(mStart - sign() * (along - mDown));
        return true;
    }

    /** @return true bila gerakan tadi menggeser baris; baris lalu meluncur sesuai kecepatan jari */
    boolean onUp(float velX, float velY) {
        if (mMode != SCROLL) return false;
        mMode = UNDECIDED;
        final float target = clamp(mOffset - sign() * (mVertical ? velY : velX) * FLING);
        if (Math.abs(target - mOffset) < 1) return true;
        final ValueAnimator a = ValueAnimator.ofFloat(mOffset, target);
        a.setDuration(FLING_MS);
        a.setInterpolator(new DecelerateInterpolator(2f));
        a.addUpdateListener(v -> {
            mOffset = clamp((float) v.getAnimatedValue());
            if (mStack != null) mStack.ingresRowMoved();
        });
        mFling = a;
        a.start();
        return true;
    }

    private float sign() {
        return mReversed && !mVertical ? -1 : 1;
    }

    private float clamp(float v) {
        return Math.max(0, Math.min(mMax, v));
    }

    private void cancelFling() {
        if (mFling != null) mFling.cancel();
        mFling = null;
    }
}

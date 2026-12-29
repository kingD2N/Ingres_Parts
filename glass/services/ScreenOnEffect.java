/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.display;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Handler;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;
import android.view.animation.DecelerateInterpolator;

import java.io.PrintWriter;

/**
 * Animasi layar hidup (Ingres Parts): gaya animasi layar mati diputar mundur di atas layar kunci.
 *
 * Sengaja terpisah dari ColorFade/ElectronBeam milik DisplayPowerState: alur layar hidup bawaan
 * tidak diubah dan tidak menunggu animasi ini. Kalau ada yang gagal, lapisannya langsung dibuang
 * dan layar menyala seperti biasa.
 *
 * Urutan (semua di thread DisplayPowerController):
 *   arm()    layar diminta menyala dari keadaan mati (bukan dari AOD atau sensor kedekatan)
 *   cover()  isi layar sudah digambar; ditangkap, lalu ditutup lapisan hitam
 *   play()   panel sudah menyala; animasi diputar. Isi layar diambil ulang beberapa kali, karena
 *            layar kunci biasanya masih memudar masuk dari hitam saat cover()
 *   cancel() layar diminta mati lagi
 *
 * Settings.Secure ingres_screen_on_animation: kosong/-1 = mati, 100 = sama dengan animasi layar
 * mati, 0..15 = nomor gaya Settings.System screen_off_animation.
 */
final class ScreenOnEffect {
    private static final String TAG = "IngresScreenOn";

    static final String SETTING = "ingres_screen_on_animation";
    private static final String SETTING_OFF_STYLE = "screen_off_animation";
    private static final int STYLE_NONE = -1;
    private static final int STYLE_SAME_AS_OFF = 100;

    private static final long DURATION_MS = 480;
    /** Panel tidak kunjung siap: lapisan hitam dibuang supaya layar tidak pernah tertahan gelap. */
    private static final long START_TIMEOUT_MS = 700;
    /** Animasi tidak selesai (mis. Choreographer berhenti): lapisannya dibuang paksa. */
    private static final long END_TIMEOUT_MS = 2000;
    /** Efek selesai di sini; sisanya memudar ke isi layar yang sebenarnya. */
    private static final float EFFECT_END = 0.85f;
    private static final float FADE_START = 0.72f;
    /** Jarak pengambilan ulang isi layar, sampai lapisannya mulai memudar. */
    private static final long REFRESH_MS = 60;

    /** Nomor gaya layar mati -> ScreenStateAnimator.MODE_*. */
    private static final int[] MODES = {
            ScreenStateAnimator.MODE_FADE,
            ScreenStateAnimator.MODE_COOL_DOWN,
            ScreenStateAnimator.MODE_SCALE_DOWN,
            ScreenStateAnimator.MODE_IRIS,
            ScreenStateAnimator.MODE_DESATURATE,
            ScreenStateAnimator.MODE_SHUTTER,
            ScreenStateAnimator.MODE_BLACKHOLE,
            ScreenStateAnimator.MODE_BURN,
            ScreenStateAnimator.MODE_PARTICLE,
            ScreenStateAnimator.MODE_SHATTER,
            ScreenStateAnimator.MODE_NEON,
            ScreenStateAnimator.MODE_HALFTONE,
            ScreenStateAnimator.MODE_FLASH,
            ScreenStateAnimator.MODE_THERMAL,
            ScreenStateAnimator.MODE_PEEL,
            ScreenStateAnimator.MODE_RIPPLE,
    };

    /** Lapisan hitam layar mati tidak ikut tertangkap hanya selama fitur ini dipakai. */
    private static volatile boolean sEnabled;

    private final Context mContext;
    private final Handler mHandler;
    private final int mDisplayId;
    private final boolean mSupported;
    private final Runnable mTimeout = this::onTimeout;

    private ElectronBeam mBeam;
    private ValueAnimator mAnimator;
    private boolean mArmed;
    private boolean mCovered;
    private int mMode = ScreenStateAnimator.MODE_FADE;
    private long mLastRefresh;
    private int mRefreshes;

    ScreenOnEffect(Context context, Handler handler, int displayId, boolean supported) {
        mContext = context;
        mHandler = handler;
        mDisplayId = displayId;
        mSupported = supported;
        refresh();
    }

    static boolean isEnabled() {
        return sEnabled;
    }

    void arm() {
        if (!mSupported || mArmed || mCovered) return;
        mArmed = refresh();
    }

    void cover() {
        if (!mArmed) return;
        mArmed = false;
        try {
            if (mBeam == null) mBeam = new ElectronBeam(mDisplayId);
            if (!mBeam.prepareOpening(mContext, mMode)) {
                mBeam.dismiss();
                return;
            }
            mBeam.draw(0f);
            mCovered = true;
            mHandler.postDelayed(mTimeout, START_TIMEOUT_MS);
        } catch (RuntimeException e) {
            fail("cover", e);
        }
    }

    void play() {
        if (!mCovered || mAnimator != null) return;
        mHandler.removeCallbacks(mTimeout);
        mHandler.postDelayed(mTimeout, END_TIMEOUT_MS);
        mRefreshes = 0;
        try {
            refreshContent();
        } catch (RuntimeException e) {
            fail("play", e);
            return;
        }
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator(1.2f));
        animator.addUpdateListener(a -> {
            if (a == mAnimator) drawFrame((float) a.getAnimatedValue());
        });
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (a == mAnimator) dismiss();
            }
        });
        mAnimator = animator;
        animator.start();
    }

    void cancel() {
        mArmed = false;
        dismiss();
        refresh();
    }

    void dump(PrintWriter pw) {
        pw.println("  ScreenOnEffect: enabled=" + sEnabled + " mode=" + mMode + " armed=" + mArmed
                + " covered=" + mCovered + " playing=" + (mAnimator != null)
                + " refreshes=" + mRefreshes);
    }

    /** Bila gagal, gambar sebelumnya tetap dipakai. */
    private void refreshContent() {
        if (mBeam.refreshOpening()) mRefreshes++;
        mLastRefresh = SystemClock.uptimeMillis();
    }

    private void drawFrame(float progress) {
        try {
            if (progress < FADE_START
                    && SystemClock.uptimeMillis() - mLastRefresh >= REFRESH_MS) {
                refreshContent();
            }
            mBeam.setOverlayAlpha(progress <= FADE_START ? 1f
                    : Math.max(0f, 1f - (progress - FADE_START) / (1f - FADE_START)));
            mBeam.draw(Math.min(1f, progress / EFFECT_END));
        } catch (RuntimeException e) {
            fail("draw", e);
        }
    }

    private void onTimeout() {
        Slog.w(TAG, "Animasi layar hidup dibatalkan, waktu habis");
        dismiss();
    }

    private void fail(String where, RuntimeException e) {
        Slog.e(TAG, "Animasi layar hidup gagal: " + where, e);
        dismiss();
    }

    private void dismiss() {
        mHandler.removeCallbacks(mTimeout);
        mCovered = false;
        final ValueAnimator animator = mAnimator;
        mAnimator = null;
        if (animator != null) animator.cancel();
        if (mBeam != null) {
            try {
                mBeam.dismiss();
            } catch (RuntimeException e) {
                Slog.e(TAG, "Lapisan layar hidup gagal dibuang", e);
                mBeam = null;
            }
        }
    }

    /** Baca setelan; true bila animasinya dipakai. */
    private boolean refresh() {
        int style = STYLE_NONE;
        if (mSupported) {
            try {
                style = Settings.Secure.getIntForUser(mContext.getContentResolver(), SETTING,
                        STYLE_NONE, UserHandle.USER_CURRENT);
                if (style == STYLE_SAME_AS_OFF) {
                    style = Settings.System.getIntForUser(mContext.getContentResolver(),
                            SETTING_OFF_STYLE, 0, UserHandle.USER_CURRENT);
                }
            } catch (RuntimeException e) {
                Slog.e(TAG, "Setelan tidak terbaca", e);
            }
            sEnabled = style >= 0 && style < MODES.length;
            if (sEnabled) mMode = MODES[style];
            return sEnabled;
        }
        return false;
    }
}

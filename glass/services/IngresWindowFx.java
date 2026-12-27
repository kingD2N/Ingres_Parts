/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.wm;

import static android.view.WindowManager.LayoutParams.TYPE_APPLICATION;
import static android.view.WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
import static android.view.WindowManager.LayoutParams.TYPE_SYSTEM_ALERT;
import static android.view.WindowManager.LayoutParams.TYPE_SYSTEM_DIALOG;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager.LayoutParams;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.LinearInterpolator;
import android.view.animation.Transformation;
import android.view.animation.TranslateAnimation;

import com.android.internal.policy.IngresGlassConfig;
import com.android.server.UiThread;

/**
 * Animasi pegas saat dialog muncul (Ingres Parts > Kaca & blur). Setelannya dibaca di thread UI dan
 * disimpan, karena {@link #entrance} dipanggil sambil memegang kunci window manager.
 */
final class IngresWindowFx {
    private static final String TAG = "IngresWindowFx";

    private static volatile boolean sSpring;

    private IngresWindowFx() {}

    /** Dari WindowManagerService.systemReady. */
    static void init(Context context) {
        UiThread.getHandler().post(() -> {
            try {
                final ContentResolver resolver = context.getContentResolver();
                resolver.registerContentObserver(
                        Settings.Secure.getUriFor(IngresGlassConfig.KEY_DIALOGS), false,
                        new ContentObserver(UiThread.getHandler()) {
                            @Override
                            public void onChange(boolean selfChange) {
                                load(resolver);
                            }
                        }, UserHandle.USER_ALL);
                load(resolver);
            } catch (RuntimeException e) {
                Slog.e(TAG, "Gagal menyiapkan animasi dialog", e);
            }
        });
    }

    private static void load(ContentResolver resolver) {
        sSpring = IngresGlassConfig.Dialogs.parse(Settings.Secure.getStringForUser(resolver,
                IngresGlassConfig.KEY_DIALOGS, UserHandle.USER_CURRENT)).spring;
    }

    /** Animasi masuk pengganti untuk dialog di tengah layar; jendela lain memakai {@code stock}. */
    static Animation entrance(LayoutParams attrs, Animation stock) {
        if (!sSpring || stock == null || !isCentredDialog(attrs) || slides(stock)) return stock;
        return new Spring();
    }

    static boolean isCentredDialog(LayoutParams attrs) {
        switch (attrs.type) {
            case TYPE_APPLICATION:
            case TYPE_APPLICATION_ATTACHED_DIALOG:
            case TYPE_SYSTEM_DIALOG:
            case TYPE_SYSTEM_ALERT:
                break;
            default:
                return false;
        }
        if (attrs.width == ViewGroup.LayoutParams.MATCH_PARENT
                && attrs.height == ViewGroup.LayoutParams.MATCH_PARENT) {
            return false;
        }
        final int vertical = attrs.gravity & Gravity.VERTICAL_GRAVITY_MASK;
        return vertical != Gravity.TOP && vertical != Gravity.BOTTOM;
    }

    /** Animasi geser (lembar bawah, panel samping) tidak diganti. */
    private static boolean slides(Animation a) {
        if (a instanceof TranslateAnimation) return true;
        if (a instanceof AnimationSet) {
            for (Animation child : ((AnimationSet) a).getAnimations()) {
                if (slides(child)) return true;
            }
        }
        return false;
    }

    /** Membesar melewati ukuran asli lalu mengendap, seperti pegas teredam. */
    static final class Spring extends Animation {
        private static final long DURATION_MS = 420;
        private static final float FADE_IN = 0.2f;
        private static final double DAMPING = 3.4;
        private static final double SWING = 2.4 * Math.PI;

        private float mCenterX;
        private float mCenterY;

        Spring() {
            setDuration(DURATION_MS);
            setInterpolator(new LinearInterpolator());
            setFillBefore(true);
        }

        @Override
        public void initialize(int width, int height, int parentWidth, int parentHeight) {
            super.initialize(width, height, parentWidth, parentHeight);
            mCenterX = width * 0.5f;
            mCenterY = height * 0.5f;
        }

        @Override
        protected void applyTransformation(float t, Transformation out) {
            out.setAlpha(Math.min(1f, t / FADE_IN));
            out.getMatrix().setScale(scale(t, 0.16f), scale(t, 0.22f), mCenterX, mCenterY);
        }

        /** 1 - depth di awal, tepat 1 di akhir. */
        static float scale(float t, float depth) {
            if (t >= 1f) return 1f;
            // (1 - t^2) menjamin berakhir tepat di 1 tanpa lompatan.
            return (float) (1.0 - depth * Math.exp(-DAMPING * t) * Math.cos(SWING * t) * (1.0 - t * t));
        }
    }
}

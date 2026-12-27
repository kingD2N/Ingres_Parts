/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.policy;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.util.Log;
import android.view.Window;
import android.view.WindowManager;

import com.android.internal.R;

import java.util.Locale;

/**
 * Efek kaca Ingres Parts yang berjalan di proses aplikasi: aplikasi transparan (wallpaper blur di
 * belakang aplikasi mode gelap) serta blur dan kaca di dialog. Semua fungsi aman: bila setelannya
 * mati atau ada yang gagal, jendela tidak diubah.
 *
 * @hide
 */
public final class IngresGlass {
    private static final String TAG = "IngresGlass";

    private IngresGlass() {}

    // ---- Aplikasi transparan ----

    /**
     * Dipanggil PhoneWindow.generateLayout untuk jendela utama yang tidak mengambang. Wallpaper
     * ditampilkan di belakang jendela, diburamkan dan diredupkan window manager; latar gelap di
     * dalam aplikasi dibuat tembus pandang oleh hwui (lihat DecorView.getIngresGlassType).
     *
     * @param background latar jendela dari tema
     * @return true bila jendela ini jadi transparan (latar tema harus dibuang)
     */
    static boolean applyToActivity(Window window, DecorView decor, Drawable background) {
        try {
            if (!isActivityWindow(window)) return false;
            final Context context = window.getContext();
            final IngresGlassConfig config = IngresGlassConfig.parse(
                    Settings.Secure.getString(context.getContentResolver(), IngresGlassConfig.KEY_APPS));
            if (config.mode == IngresGlassConfig.MODE_OFF
                    || !context.getResources().getConfiguration().isNightModeActive()
                    || !ActivityManager.isHighEndGfx()) {
                return false;
            }
            final WindowManager.LayoutParams attrs = window.getAttributes();
            // Launcher dan layar yang memang memperlihatkan wallpaper: jangan diubah.
            if ((attrs.flags & WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0) return false;

            final ApplicationInfo app = context.getApplicationInfo();
            final String pkg = context.getPackageName();
            final boolean skipInAll = app.category == ApplicationInfo.CATEGORY_GAME
                    || (app.flags & ApplicationInfo.FLAG_IS_GAME) != 0
                    || pkg.toLowerCase(Locale.ROOT).contains("camera");
            // Banyak aplikasi Compose menandai temanya terang padahal latarnya gelap di mode gelap.
            final boolean light = !isDarkFill(background) && isLightTheme(context);
            if (!config.matches(pkg, light, skipInAll)) return false;

            window.setFormat(PixelFormat.TRANSLUCENT);
            int flags = WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER
                    | WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            if (config.blurDp > 0) {
                flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
                attrs.setBlurBehindRadius(px(context, config.blurDp));
            }
            window.addFlags(flags);
            window.setDimAmount(config.dim / 100f);
            decor.setIngresGlass(config.card);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Aplikasi transparan dilewati", e);
            return false;
        }
    }

    /**
     * Jendela utama milik activity, bukan dialog. Tidak dilihat dari callback jendelanya: AppCompat
     * (dipakai sebagian besar aplikasi) menggantinya dengan pembungkus sebelum jendela disusun.
     */
    private static boolean isActivityWindow(Window window) {
        final Context context = window.getContext();
        return context instanceof Activity && ((Activity) context).getWindow() == window;
    }

    /**
     * Latar tema untuk jendela transparan. Warna gelap polos dipertahankan: hwui yang menghapusnya
     * dan mengingatnya sebagai warna halaman, supaya bilah yang sewarna ikut menyatu. Latar lain
     * (gambar, warna terang) dibuang.
     */
    static Drawable pageBackground(Drawable original) {
        return isDarkFill(original) ? original : new ColorDrawable(Color.TRANSPARENT);
    }

    private static boolean isDarkFill(Drawable d) {
        return d instanceof ColorDrawable
                && IngresGlassConfig.isDarkFill(((ColorDrawable) d).getColor());
    }

    private static boolean isLightTheme(Context context) {
        final TypedArray a = context.obtainStyledAttributes(R.styleable.Theme);
        try {
            return a.getBoolean(R.styleable.Theme_isLightTheme, false);
        } finally {
            a.recycle();
        }
    }

    // ---- Dialog dan pop-up ----

    private static IngresGlassConfig.Dialogs dialogs(Context context) {
        try {
            return IngresGlassConfig.Dialogs.parse(
                    Settings.Secure.getString(context.getContentResolver(), IngresGlassConfig.KEY_DIALOGS));
        } catch (RuntimeException e) {
            Log.w(TAG, "Setelan dialog tidak terbaca", e);
            return IngresGlassConfig.Dialogs.OFF;
        }
    }

    /**
     * Dipanggil Dialog.show tepat sebelum jendelanya ditambahkan: layar di belakang dialog
     * diburamkan dan tidak diredupkan terlalu gelap. Dialog yang tidak meredupkan layar (lembar
     * kecil, balon) dan yang sudah punya blur sendiri tidak diubah.
     */
    public static void applyToDialog(Context context, WindowManager.LayoutParams attrs) {
        final IngresGlassConfig.Dialogs fx = dialogs(context);
        if (!fx.on || "com.android.systemui".equals(context.getPackageName())) return;
        if ((attrs.flags & WindowManager.LayoutParams.FLAG_DIM_BEHIND) == 0
                || (attrs.flags & WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0) {
            return;
        }
        if (fx.blurDp > 0) {
            attrs.flags |= WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
            attrs.setBlurBehindRadius(px(context, fx.blurDp));
        }
        attrs.dimAmount = Math.min(attrs.dimAmount, fx.maxDim / 100f);
    }

    /** Permukaan dialog berkaca juga di aplikasi biasa. */
    public static boolean dialogsInAllApps(Context context) {
        final IngresGlassConfig.Dialogs fx = dialogs(context);
        return fx.on && fx.allApps;
    }

    public static boolean popups(Context context) {
        final IngresGlassConfig.Dialogs fx = dialogs(context);
        return fx.on && fx.popups;
    }

    private static int px(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }
}

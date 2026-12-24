/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.ingres;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;

import com.android.systemui.res.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Setelan status bar 2 baris dari Ingres Parts (Settings.Secure, pengguna 0), dipakai bersama
 * semua layout Rows*. Hanya dipakai di thread utama.
 *
 * <p>Pengaman: bila penyusunan 2 baris melempar galat, fitur ini dimatikan sampai SystemUI mulai
 * ulang dan status bar kembali memakai susunan bawaan, supaya SystemUI tidak crash berulang.
 */
final class RowsState {
    private static final String TAG = "IngresStatusBarRows";

    private static final Set<View> sViews = Collections.newSetFromMap(new WeakHashMap<>());
    private static volatile StatusBarRows.Style sStyle = StatusBarRows.Style.DEFAULT;
    private static boolean sLoaded;
    private static volatile boolean sFailed;

    private RowsState() {}

    static void attach(View view) {
        sViews.add(view);
        if (sLoaded) return;
        sLoaded = true;
        try {
            Context app = view.getContext().getApplicationContext();
            final ContentResolver cr = (app != null ? app : view.getContext()).getContentResolver();
            // Sumber daya ini juga jadi tanda bagi Ingres Parts bahwa ROM punya fitur ini.
            if (!view.getResources().getBoolean(R.bool.ingres_status_bar_rows)) return;
            cr.registerContentObserver(Settings.Secure.getUriFor(StatusBarRows.KEY), false,
                    new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange) {
                            reload(cr);
                        }
                    }, UserHandle.USER_ALL);
            sStyle = read(cr);
        } catch (RuntimeException e) {
            fail("setelan", e);
        }
    }

    static void detach(View view) {
        sViews.remove(view);
    }

    private static StatusBarRows.Style read(ContentResolver cr) {
        return StatusBarRows.Style.decode(
                Settings.Secure.getStringForUser(cr, StatusBarRows.KEY, UserHandle.USER_SYSTEM));
    }

    private static void reload(ContentResolver cr) {
        StatusBarRows.Style style = read(cr);
        if (style.equals(sStyle)) return;
        sStyle = style;
        for (View v : new ArrayList<>(sViews)) {
            if (v == null) continue;
            // Lewat antrean view-nya sendiri: status bar Android 17 bisa memakai thread UI terpisah.
            v.post(() -> {
                v.requestLayout();
                v.invalidate();
            });
        }
    }

    /** Gaya yang berlaku untuk [view] sekarang, atau null = susunan bawaan Android. */
    static StatusBarRows.Style active(View view) {
        if (sFailed || !sStyle.on) return null;
        boolean portrait = view.getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE;
        return sStyle.active(portrait) ? sStyle : null;
    }

    /** Ukuran huruf jam (persen); berlaku juga saat 2 baris mati. */
    static int clockPercent() {
        return sFailed ? StatusBarRows.CLOCK_DEFAULT : sStyle.clock;
    }

    /** Warna jam atau isi lain (RGB), {@link StatusBarRows#TINT_OFF} = bawaan; berlaku juga saat 2 baris mati. */
    static int tint(boolean clock) {
        return sFailed ? StatusBarRows.TINT_OFF : sStyle.tintOf(clock);
    }

    static float density(View view) {
        return view.getResources().getDisplayMetrics().density;
    }

    static void fail(String where, RuntimeException e) {
        Log.e(TAG, "Status bar 2 baris dimatikan (" + where + ")", e);
        sFailed = true;
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.wm;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;

import java.util.HashMap;

/**
 * DPI, lebar-dp minimal, dan skala font per aplikasi untuk Ingres Parts.
 *
 * <p>Ingres Parts (punya izin WRITE_SECURE_SETTINGS) menulis satu string ke
 * {@code Settings.Secure.ingres_per_app_dpi} dengan format:
 *
 * <pre>pkg=density:swdp:fontx100;pkg2=density:swdp:fontx100;...</pre>
 *
 * Tiap angka 0 berarti "ikut sistem". Nilai ini dibaca (dan di-cache, dengan observer) di sini,
 * lalu diterapkan ke override Configuration tiap aplikasi lewat
 * {@link ConfigurationContainer#applyAppSpecificDpi(int, int, int)}, dipanggil dari
 * {@link PackageConfigPersister#updateConfigIfNeeded} — jalur yang sama dengan bahasa & mode gelap
 * per aplikasi. Aplikasi tanpa entri mendapat 0/0/0, jadi sama persis seperti bawaan.
 */
final class PerAppDpi {
    private static final String TAG = "IngresPerAppDpi";
    static final String KEY = "ingres_per_app_dpi";

    static final int[] NONE = {0, 0, 0};

    private static volatile HashMap<String, int[]> sMap = new HashMap<>();
    private static volatile boolean sInit = false;

    private PerAppDpi() {}

    /** {density, swDp, fontScaleX100} untuk paket ini; {0,0,0} bila tak diatur. */
    static int[] get(Context ctx, String packageName) {
        if (!sInit) {
            init(ctx);
        }
        if (packageName == null) {
            return NONE;
        }
        final int[] v = sMap.get(packageName);
        return v != null ? v : NONE;
    }

    private static synchronized void init(Context ctx) {
        if (sInit || ctx == null) {
            return;
        }
        final ContentResolver cr = ctx.getContentResolver();
        load(cr);
        try {
            cr.registerContentObserver(Settings.Secure.getUriFor(KEY), false,
                    new ContentObserver(new Handler(Looper.getMainLooper())) {
                        @Override
                        public void onChange(boolean selfChange) {
                            load(cr);
                        }
                    }, UserHandle.USER_ALL);
        } catch (Exception e) {
            Slog.w(TAG, "Gagal mendaftarkan observer " + KEY, e);
        }
        sInit = true;
    }

    private static void load(ContentResolver cr) {
        final HashMap<String, int[]> map = new HashMap<>();
        try {
            final String s = Settings.Secure.getStringForUser(cr, KEY, UserHandle.USER_CURRENT);
            parse(s, map);
        } catch (Exception e) {
            Slog.w(TAG, "Gagal membaca " + KEY, e);
        }
        sMap = map;
    }

    /** Memisah format "pkg=d:sw:f;..." ke [map]. Entri tak valid dilewati. */
    static void parse(String s, HashMap<String, int[]> map) {
        if (s == null || s.isEmpty()) {
            return;
        }
        for (String entry : s.split(";")) {
            if (entry.isEmpty()) {
                continue;
            }
            final int eq = entry.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            final String pkg = entry.substring(0, eq);
            final String[] parts = entry.substring(eq + 1).split(":");
            final int d = num(parts, 0);
            final int sw = num(parts, 1);
            final int f = num(parts, 2);
            if (d > 0 || sw > 0 || f > 0) {
                map.put(pkg, new int[]{d, sw, f});
            }
        }
    }

    private static int num(String[] a, int i) {
        if (i >= a.length) {
            return 0;
        }
        try {
            final int v = Integer.parseInt(a[i].trim());
            return v > 0 ? v : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

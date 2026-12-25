/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.wm;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.database.ContentObserver;
import android.os.Build;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;

import com.android.internal.os.BackgroundThread;

import java.util.HashMap;

/**
 * DPI, lebar-dp minimal, dan skala font per aplikasi untuk Ingres Parts.
 *
 * <p>Ingres Parts menulis satu string ke {@code Settings.Secure.ingres_per_app_dpi}:
 *
 * <pre>pkg=density:swdp:fontx100;pkg2=density:swdp:fontx100;...</pre>
 *
 * Angka 0 = ikut sistem. Nilainya diterapkan saat konfigurasi akhir aplikasi dihitung:
 * activity ({@link ActivityRecord#resolveOverrideConfiguration}), proses
 * ({@link WindowProcessController#resolveOverrideConfiguration}), dan window context (dipakai mis.
 * isi web Chrome/WebView). Ukuran layar dalam dp ikut dihitung ulang supaya cocok dengan density
 * baru. Aplikasi tanpa entri tidak disentuh sama sekali.
 */
final class PerAppDpi {
    private static final String TAG = "IngresPerAppDpi";
    static final String KEY = "ingres_per_app_dpi";
    /** Berisi nomor build ROM ini; Ingres Parts hanya menampilkan menunya bila cocok. */
    static final String KEY_READY = "ingres_per_app_dpi_ready";

    private static final int MIN_DPI = 72;
    private static final int MAX_DPI = 1000;

    private static volatile HashMap<String, int[]> sMap = new HashMap<>();
    private static boolean sInit;

    private PerAppDpi() {}

    /**
     * Dipanggil sekali dari {@link ActivityTaskManagerService#retrieveSettings}: penyedia Settings
     * sudah siap dan kunci WM tidak sedang dipegang. Jangan dipanggil dari jalur konfigurasi,
     * karena proses sistem pertama didaftarkan sebelum Settings bisa dibaca.
     */
    static synchronized void init(Context ctx) {
        if (sInit) {
            return;
        }
        sInit = true;
        final ContentResolver cr = ctx.getContentResolver();
        try {
            cr.registerContentObserver(Settings.Secure.getUriFor(KEY), false,
                    new ContentObserver(BackgroundThread.getHandler()) {
                        @Override
                        public void onChange(boolean selfChange) {
                            load(cr);
                        }
                    }, UserHandle.USER_ALL);
        } catch (Exception e) {
            Slog.w(TAG, "Gagal mendaftarkan observer " + KEY, e);
        }
        load(cr);
        BackgroundThread.getHandler().post(() -> {
            try {
                Settings.Secure.putStringForUser(cr, KEY_READY, Build.VERSION.INCREMENTAL,
                        UserHandle.USER_SYSTEM);
            } catch (Exception e) {
                Slog.w(TAG, "Gagal menulis " + KEY_READY, e);
            }
        });
    }

    private static void load(ContentResolver cr) {
        try {
            setMap(Settings.Secure.getStringForUser(cr, KEY, UserHandle.USER_CURRENT));
            Slog.i(TAG, "Aktif untuk " + sMap.size() + " aplikasi");
        } catch (Exception e) {
            Slog.w(TAG, "Gagal membaca " + KEY, e);
        }
    }

    static void setMap(String raw) {
        final HashMap<String, int[]> map = new HashMap<>();
        parse(raw, map);
        sMap = map;
    }

    /** Memisah format "pkg=d:sw:f;..." ke [map]. Entri tak valid dilewati. */
    static void parse(String s, HashMap<String, int[]> map) {
        if (s == null || s.isEmpty()) {
            return;
        }
        for (String entry : s.split(";")) {
            final int eq = entry.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            final String[] parts = entry.substring(eq + 1).split(":");
            final int d = num(parts, 0);
            final int sw = num(parts, 1);
            final int f = num(parts, 2);
            if (d > 0 || sw > 0 || f > 0) {
                map.put(entry.substring(0, eq), new int[] {d, sw, f});
            }
        }
    }

    private static int num(String[] a, int i) {
        if (i >= a.length) {
            return 0;
        }
        try {
            return Math.max(0, Integer.parseInt(a[i].trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Menulis pilihan [packageName] ke [out].
     *
     * @param out konfigurasi override yang sedang disusun (kolom kosong = ikut [parent])
     * @param parent konfigurasi induk yang lengkap
     * @param display konfigurasi layar penuh, dasar menghitung density dari lebar-dp minimal
     */
    static void apply(String packageName, Configuration out, Configuration parent,
            Configuration display) {
        final int[] v = packageName != null ? sMap.get(packageName) : null;
        if (v == null) {
            return;
        }
        final int baseDpi = pick(out.densityDpi, parent.densityDpi);
        int dpi = v[0];
        if (dpi == 0 && v[1] > 0) {
            // Hanya lebar-dp minimal yang diatur: density menyesuaikan, sama seperti
            // "Lebar terkecil" di Opsi developer.
            dpi = Math.round(display.densityDpi * (display.smallestScreenWidthDp / (float) v[1]));
        }
        if (dpi > 0 && baseDpi > 0) {
            dpi = Math.max(MIN_DPI, Math.min(MAX_DPI, dpi));
            if (dpi != baseDpi) {
                final float k = baseDpi / (float) dpi;
                final int w = Math.round(pick(out.screenWidthDp, parent.screenWidthDp) * k);
                final int h = Math.round(pick(out.screenHeightDp, parent.screenHeightDp) * k);
                out.smallestScreenWidthDp = Math.round(
                        pick(out.smallestScreenWidthDp, parent.smallestScreenWidthDp) * k);
                out.screenWidthDp = w;
                out.screenHeightDp = h;
                out.screenLayout = Configuration.reduceScreenLayout(
                        Configuration.resetScreenLayout(
                                pick(out.screenLayout, parent.screenLayout)),
                        Math.max(w, h), Math.min(w, h));
                out.densityDpi = dpi;
            }
        }
        if (v[1] > 0) {
            out.smallestScreenWidthDp = v[1];
        }
        if (v[2] > 0) {
            out.fontScale = v[2] / 100f;
        }
    }

    /** Konfigurasi window context untuk proses [wpc]; objek yang sama bila aplikasinya tidak diatur. */
    static Configuration forProcess(WindowProcessController wpc, Configuration config) {
        final ApplicationInfo info = wpc.mInfo;
        if (info == null || !sMap.containsKey(info.packageName)) {
            return config;
        }
        final Configuration out = new Configuration(config);
        apply(info.packageName, out, config, config);
        return out;
    }

    private static int pick(int value, int fallback) {
        return value != 0 ? value : fallback;
    }
}

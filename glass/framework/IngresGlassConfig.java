/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.policy;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Setelan efek kaca Ingres Parts (tanpa ketergantungan Android, diuji di glass/test).
 *
 * <pre>
 * Settings.Secure ingres_glass_apps  = "mode;redup;blur;kartu;paket,paket;selalu,selalu"
 * Settings.Secure ingres_dialog_fx   = "nyala;blur;redup;semua;popup;pegas;sudut"
 * </pre>
 *
 * Kosong atau rusak = mati, jadi ROM tampil persis seperti bawaannya.
 *
 * @hide
 */
public final class IngresGlassConfig {
    /** Aplikasi transparan. */
    public static final String KEY_APPS = "ingres_glass_apps";
    /** Dialog dan pop-up. */
    public static final String KEY_DIALOGS = "ingres_dialog_fx";

    public static final int MODE_OFF = 0;
    /** Hanya aplikasi di daftar. */
    public static final int MODE_SELECTED = 1;
    /** Semua aplikasi bertema gelap, kecuali yang ada di daftar. */
    public static final int MODE_ALL = 2;

    public static final int MAX_DIM = 90;
    public static final int MAX_BLUR_DP = 60;

    /**
     * Nilai ForceDarkType khusus untuk hwui: GLASS_BASE + persen kepekatan kartu. Harus sama dengan
     * libs/hwui/IngresGlass.h (ForceDarkType di sana uint8_t, jadi paling besar 255).
     */
    public static final int GLASS_BASE = 100;

    /** Komponen warna paling terang yang dianggap gelap (0..255). Sama dengan kMaxDark di hwui. */
    public static final int MAX_DARK = 69;

    /** Tidak pernah dibuat transparan: menggambar jendelanya sendiri atau punya tema kaca sendiri. */
    private static final Set<String> NEVER =
            new LinkedHashSet<>(Arrays.asList("android", "com.android.systemui", "org.ingres.parts"));

    public final int mode;
    /** Peredup hitam di belakang aplikasi, 0..90 persen. */
    public final int dim;
    /** Blur wallpaper di belakang aplikasi, dp. */
    public final int blurDp;
    /** Kepekatan kartu dan panel gelap di dalam aplikasi, 0..100 persen. */
    public final int card;
    /** Mode pilihan: aplikasi yang transparan. Mode semua: aplikasi yang dikecualikan. */
    public final Set<String> packages;
    /** Mode semua: tetap transparan walau temanya terang (aplikasi yang menggambar gelap sendiri). */
    public final Set<String> always;

    private IngresGlassConfig(int mode, int dim, int blurDp, int card, Set<String> packages,
            Set<String> always) {
        this.mode = mode;
        this.dim = dim;
        this.blurDp = blurDp;
        this.card = card;
        this.packages = packages;
        this.always = always;
    }

    public static final IngresGlassConfig OFF =
            new IngresGlassConfig(MODE_OFF, 0, 0, 100, Collections.emptySet(), Collections.emptySet());

    public static IngresGlassConfig parse(String raw) {
        if (raw == null || raw.isEmpty()) return OFF;
        final String[] p = raw.split(";", -1);
        if (p.length < 4) return OFF;
        final int mode = num(p[0], MODE_OFF, MODE_ALL, MODE_OFF);
        if (mode == MODE_OFF) return OFF;
        return new IngresGlassConfig(mode, num(p[1], 0, MAX_DIM, 45), num(p[2], 0, MAX_BLUR_DP, 20),
                num(p[3], 0, 100, 40), names(p, 4), names(p, 5));
    }

    private static Set<String> names(String[] p, int i) {
        final Set<String> out = new LinkedHashSet<>();
        if (i >= p.length) return out;
        for (String s : p[i].split(",")) {
            final String name = s.trim();
            if (!name.isEmpty()) out.add(name);
        }
        return out;
    }

    /**
     * @param lightTheme tema dan latar jendelanya terang (biasanya aplikasi tanpa mode gelap)
     * @param skipInAll game atau kamera: menggambar seluruh layarnya sendiri
     */
    public boolean matches(String pkg, boolean lightTheme, boolean skipInAll) {
        if (mode == MODE_OFF || pkg == null || NEVER.contains(pkg)) return false;
        if (mode == MODE_SELECTED) return packages.contains(pkg);
        if (packages.contains(pkg)) return false;
        return always.contains(pkg) || (!lightTheme && !skipInAll);
    }

    public static int forceDarkType(int card) {
        return GLASS_BASE + Math.max(0, Math.min(100, card));
    }

    /** Warna polos dan gelap: hwui menghapusnya dan memakainya sebagai acuan warna halaman. */
    public static boolean isDarkFill(int argb) {
        return (argb >>> 24) == 0xFF && ((argb >> 16) & 0xFF) <= MAX_DARK
                && ((argb >> 8) & 0xFF) <= MAX_DARK && (argb & 0xFF) <= MAX_DARK;
    }

    private static int num(String s, int min, int max, int def) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(s.trim())));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** Efek dialog dan pop-up. */
    public static final class Dialogs {
        public static final Dialogs OFF = new Dialogs(false, 0, 100, false, false, false, -1);
        public static final int MAX_CORNER_DP = 40;

        public final boolean on;
        /** Blur layar di belakang dialog, dp (0 = tanpa). */
        public final int blurDp;
        /** Peredupan paling gelap di belakang dialog, persen. */
        public final int maxDim;
        /** Permukaan dialog berkaca juga di aplikasi biasa, bukan hanya aplikasi sistem. */
        public final boolean allApps;
        /** Menu pop-up ikut berkaca. */
        public final boolean popups;
        /** Dialog muncul dengan gerakan pegas. */
        public final boolean spring;
        /** Sudut permukaan dialog, dp (0 = kotak); -1 = bentuk dari aplikasinya. */
        public final int cornerDp;

        private Dialogs(boolean on, int blurDp, int maxDim, boolean allApps, boolean popups, boolean spring,
                int cornerDp) {
            this.on = on;
            this.blurDp = blurDp;
            this.maxDim = maxDim;
            this.allApps = allApps;
            this.popups = popups;
            this.spring = spring;
            this.cornerDp = cornerDp;
        }

        public static Dialogs parse(String raw) {
            if (raw == null || raw.isEmpty()) return OFF;
            final String[] p = raw.split(";", -1);
            if (p.length < 6 || !"1".equals(p[0].trim())) return OFF;
            return new Dialogs(true, num(p[1], 0, MAX_BLUR_DP, 20), num(p[2], 0, 100, 35),
                    "1".equals(p[3].trim()), "1".equals(p[4].trim()), "1".equals(p[5].trim()),
                    p.length > 6 ? num(p[6], -1, MAX_CORNER_DP, -1) : -1);
        }
    }
}

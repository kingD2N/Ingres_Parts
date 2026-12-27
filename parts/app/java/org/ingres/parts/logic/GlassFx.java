/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Setelan efek kaca sistem (dialog, aplikasi transparan). Formatnya dibaca framework:
 * glass/framework/IngresGlassConfig.java, keduanya harus sama.
 */
public final class GlassFx {
    public static final String KEY_APPS = "ingres_glass_apps";
    public static final String KEY_DIALOGS = "ingres_dialog_fx";
    public static final String KEY_SCREEN_ON = "ingres_screen_on_animation";

    /** Animasi layar hidup: mati, atau sama dengan gaya layar mati; selain itu nomor gaya. */
    public static final int SCREEN_ON_OFF = -1;
    public static final int SCREEN_ON_SAME = 100;

    public static final int BLUR_MAX = 60;

    private GlassFx() {}

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static int num(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** Dialog dan pop-up. */
    public static final class Dialogs {
        public static final int DIM_MIN = 10;
        public static final int DIM_MAX = 60;
        /** Sudut dari aplikasinya; angka lain = dp, 0 kotak. */
        public static final int CORNER_APP = -1;
        public static final int CORNER_MAX = 40;
        public static final int CORNER_START = 24;
        /** Bawaan ROM; angka lain dipakai saat pertama kali dinyalakan. */
        public static final Dialogs DEFAULT = new Dialogs(false, 20, 35, true, true, true, CORNER_APP);

        public final boolean on;
        public final int blur;
        public final int dim;
        public final boolean allApps;
        public final boolean popups;
        public final boolean spring;
        public final int corner;

        private Dialogs(boolean on, int blur, int dim, boolean allApps, boolean popups, boolean spring, int corner) {
            this.on = on;
            this.blur = clamp(blur, 0, BLUR_MAX);
            this.dim = clamp(dim, DIM_MIN, DIM_MAX);
            this.allApps = allApps;
            this.popups = popups;
            this.spring = spring;
            this.corner = clamp(corner, CORNER_APP, CORNER_MAX);
        }

        public Dialogs withOn(boolean v) {
            return new Dialogs(v, blur, dim, allApps, popups, spring, corner);
        }

        public Dialogs withBlur(int v) {
            return new Dialogs(on, v, dim, allApps, popups, spring, corner);
        }

        public Dialogs withDim(int v) {
            return new Dialogs(on, blur, v, allApps, popups, spring, corner);
        }

        public Dialogs withAllApps(boolean v) {
            return new Dialogs(on, blur, dim, v, popups, spring, corner);
        }

        public Dialogs withPopups(boolean v) {
            return new Dialogs(on, blur, dim, allApps, v, spring, corner);
        }

        public Dialogs withSpring(boolean v) {
            return new Dialogs(on, blur, dim, allApps, popups, v, corner);
        }

        public Dialogs withCorner(int v) {
            return new Dialogs(on, blur, dim, allApps, popups, spring, v);
        }

        public String encode() {
            return (on ? 1 : 0) + ";" + blur + ";" + dim + ";" + (allApps ? 1 : 0) + ";" + (popups ? 1 : 0)
                    + ";" + (spring ? 1 : 0) + ";" + corner;
        }

        public static Dialogs decode(String raw) {
            if (raw == null) return DEFAULT;
            String[] p = raw.split(";", -1);
            if (p.length < 6) return DEFAULT;
            return new Dialogs("1".equals(p[0]), num(p[1], DEFAULT.blur), num(p[2], DEFAULT.dim),
                    "1".equals(p[3]), "1".equals(p[4]), "1".equals(p[5]),
                    p.length > 6 ? num(p[6], CORNER_APP) : CORNER_APP);
        }

        /** Nilai untuk framework, null = bawaan ROM. */
        public String forSystem() {
            return on ? encode() : null;
        }
    }

    /** Aplikasi transparan. */
    public static final class Apps {
        public static final int MODE_OFF = 0;
        public static final int MODE_SELECTED = 1;
        public static final int MODE_ALL = 2;
        public static final int DIM_MAX = 90;
        public static final Apps DEFAULT =
                new Apps(MODE_OFF, 45, 20, 40, Collections.singleton("com.android.settings"), Collections.emptySet());

        public final int mode;
        /** Peredup di belakang aplikasi: 0 = wallpaper terang, 90 = hampir hitam. */
        public final int dim;
        public final int blur;
        /** Kepekatan kartu: 0 = bening, 100 = pekat seperti biasa. */
        public final int card;
        /** Aplikasi pilihan (MODE_SELECTED) dan yang dikecualikan (MODE_ALL). */
        public final Set<String> selected;
        public final Set<String> excluded;

        private Apps(int mode, int dim, int blur, int card, Collection<String> selected, Collection<String> excluded) {
            this.mode = clamp(mode, MODE_OFF, MODE_ALL);
            this.dim = clamp(dim, 0, DIM_MAX);
            this.blur = clamp(blur, 0, BLUR_MAX);
            this.card = clamp(card, 0, 100);
            this.selected = Collections.unmodifiableSet(new LinkedHashSet<>(selected));
            this.excluded = Collections.unmodifiableSet(new LinkedHashSet<>(excluded));
        }

        public Apps withMode(int v) {
            return new Apps(v, dim, blur, card, selected, excluded);
        }

        public Apps withDim(int v) {
            return new Apps(mode, v, blur, card, selected, excluded);
        }

        public Apps withBlur(int v) {
            return new Apps(mode, dim, v, card, selected, excluded);
        }

        public Apps withCard(int v) {
            return new Apps(mode, dim, blur, v, selected, excluded);
        }

        /** Daftar yang sedang dipakai mode ini. */
        public Set<String> list() {
            return mode == MODE_ALL ? excluded : selected;
        }

        public Apps toggle(String pkg, boolean on) {
            Set<String> next = new LinkedHashSet<>(list());
            if (on) next.add(pkg);
            else next.remove(pkg);
            return mode == MODE_ALL
                    ? new Apps(mode, dim, blur, card, selected, next)
                    : new Apps(mode, dim, blur, card, next, excluded);
        }

        public String encode() {
            return mode + ";" + dim + ";" + blur + ";" + card + ";" + String.join(",", selected) + ";"
                    + String.join(",", excluded);
        }

        public static Apps decode(String raw) {
            if (raw == null) return DEFAULT;
            String[] p = raw.split(";", -1);
            if (p.length < 6) return DEFAULT;
            return new Apps(num(p[0], MODE_OFF), num(p[1], DEFAULT.dim), num(p[2], DEFAULT.blur),
                    num(p[3], DEFAULT.card), names(p[4]), names(p[5]));
        }

        /** Nilai untuk framework, null = mati. */
        public String forSystem() {
            if (mode == MODE_OFF || (mode == MODE_SELECTED && selected.isEmpty())) return null;
            final String base = mode + ";" + dim + ";" + blur + ";" + card + ";" + String.join(",", list());
            // Aplikasi pilihan tetap transparan di mode semua, walau temanya mengaku terang.
            return mode == MODE_ALL ? base + ";" + String.join(",", selected) : base;
        }

        private static Set<String> names(String s) {
            Set<String> out = new LinkedHashSet<>();
            for (String n : s.split(",")) if (!n.trim().isEmpty()) out.add(n.trim());
            return out;
        }
    }
}

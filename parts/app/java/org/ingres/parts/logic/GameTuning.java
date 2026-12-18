/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.Map;
import java.util.TreeMap;

/**
 * Resolusi dan batas FPS per game lewat mode game Android (GameManager, mode CUSTOM): resolusi
 * diperkecil (skala kompatibilitas jendela, berlaku saat game dibuka ulang) dan FPS dibatasi lewat
 * frame rate override SurfaceFlinger (langsung berlaku). Hanya untuk app yang ditandai game oleh
 * pembuatnya (kategori game).
 *
 * <p>Disimpan satu string: {@code pkg=resolusi:fps;pkg2=...}; resolusi dalam persen, fps 0 = bawaan
 * game. Game dengan setelan bawaan tidak disimpan.
 */
public final class GameTuning {
    /** Pilihan resolusi (persen). */
    public static final int[] RES = {100, 90, 80, 70, 60, 50};
    /** Pilihan batas FPS; 0 = bawaan game. */
    public static final int[] FPS = {0, 30, 40, 60, 90, 120};

    private GameTuning() {}

    static boolean contains(int[] a, int v) {
        for (int x : a) {
            if (x == v) return true;
        }
        return false;
    }

    /** Pilihan berikutnya (berputar), untuk Game Toolbox. */
    static int next(int[] a, int v) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] == v) return a[(i + 1) % a.length];
        }
        return a[0];
    }

    public static final class Tuning {
        public static final Tuning DEFAULT = new Tuning(100, 0);

        public final int res;
        public final int fps;

        public Tuning(int res, int fps) {
            this.res = contains(RES, res) ? res : 100;
            this.fps = contains(FPS, fps) ? fps : 0;
        }

        public boolean isDefault() {
            return res == 100 && fps == 0;
        }

        /** Faktor skala GameModeConfiguration (0,5..1,0). */
        public float scale() {
            return res / 100f;
        }

        public Tuning withRes(int v) {
            return new Tuning(v, fps);
        }

        public Tuning withFps(int v) {
            return new Tuning(res, v);
        }

        public Tuning nextRes() {
            return new Tuning(next(RES, res), fps);
        }

        public Tuning nextFps() {
            return new Tuning(res, next(FPS, fps));
        }

        String encode() {
            return res + ":" + fps;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Tuning && ((Tuning) o).res == res && ((Tuning) o).fps == fps;
        }

        @Override
        public int hashCode() {
            return res * 1000 + fps;
        }
    }

    public static Map<String, Tuning> decode(String raw) {
        Map<String, Tuning> out = new TreeMap<>();
        if (raw == null) return out;
        for (String entry : raw.split(";")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String pkg = entry.substring(0, eq).trim();
            String[] f = entry.substring(eq + 1).trim().split(":", -1);
            if (!GameList.isValidPackage(pkg) || f.length != 2) continue;
            try {
                Tuning t = new Tuning(Integer.parseInt(f[0]), Integer.parseInt(f[1]));
                if (!t.isDefault()) out.put(pkg, t);
            } catch (NumberFormatException e) {
                // isian rusak: lewati
            }
        }
        return out;
    }

    public static String encode(Map<String, Tuning> map) {
        StringBuilder b = new StringBuilder();
        if (map == null) return "";
        for (Map.Entry<String, Tuning> e : new TreeMap<>(map).entrySet()) {
            Tuning t = e.getValue();
            if (t == null || t.isDefault() || !GameList.isValidPackage(e.getKey())) continue;
            if (b.length() > 0) b.append(';');
            b.append(e.getKey()).append('=').append(t.encode());
        }
        return b.toString();
    }

    public static Tuning get(Map<String, Tuning> map, String pkg) {
        Tuning t = map == null || pkg == null ? null : map.get(pkg);
        return t == null ? Tuning.DEFAULT : t;
    }
}

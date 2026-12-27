/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * DPI, lebar-dp minimal, dan skala font per aplikasi (seperti DPIs). Tiap aplikasi bisa punya
 * density, lebar layar terkecil (dp), dan ukuran huruf sendiri; 0 = ikut sistem.
 *
 * <p>Ini sisi penulis: halaman Ingres Parts menyimpan pilihan ke Settings.Secure dengan
 * {@link #encode(Map)} memakai format yang sama persis dengan pembaca di framework
 * (perappdpi/java/PerAppDpi.java, kelas com.android.server.wm.PerAppDpi):
 *
 * <pre>pkg=density:swdp:fontx100;pkg2=density:swdp:fontx100;...</pre>
 *
 * Entri yang semuanya 0 tidak ditulis (sama dengan bawaan). Jangan memakai API Android di sini
 * supaya bisa diuji sebagai logika murni.
 */
public final class PerAppDpi {
    /** Settings.Secure (pengguna sekarang) berisi {@link #encode(Map)}; kosong = tidak ada yang diatur. */
    public static final String KEY = "ingres_per_app_dpi";

    /** Settings.Secure yang diisi framework dengan nomor build-nya saat boot (tambalan terpasang). */
    public static final String KEY_READY = "ingres_per_app_dpi_ready";

    public static final int UNSET = 0;

    /** Kepadatan (DPI). */
    public static final int DENSITY_MIN = 96;
    public static final int DENSITY_MAX = 960;
    public static final int DENSITY_STEP = 10;

    /** Lebar layar terkecil (dp); mode tablet biasanya aktif di >= 600. */
    public static final int SWDP_MIN = 200;
    public static final int SWDP_MAX = 1600;
    public static final int SWDP_STEP = 10;

    /** Skala font dalam persen (100 = 1.0x). */
    public static final int FONT_MIN = 50;
    public static final int FONT_MAX = 300;
    public static final int FONT_STEP = 5;

    private PerAppDpi() {}

    /** 0 tetap 0 (ikut sistem); selain itu dibulatkan ke kelipatan [step] dan dibatasi [min,max]. */
    static int clampStep(int v, int min, int max, int step) {
        if (v <= 0) return UNSET;
        int r = Math.round(v / (float) step) * step;
        return r < min ? min : r > max ? max : r;
    }

    /** Satu aplikasi: density, lebar-dp minimal, skala font (persen). 0 di mana pun = ikut sistem. */
    public static final class Setting {
        public static final Setting NONE = new Setting(0, 0, 0);

        public final int density;
        public final int swDp;
        public final int fontX100;

        public Setting(int density, int swDp, int fontX100) {
            this.density = clampStep(density, DENSITY_MIN, DENSITY_MAX, DENSITY_STEP);
            this.swDp = clampStep(swDp, SWDP_MIN, SWDP_MAX, SWDP_STEP);
            this.fontX100 = clampStep(fontX100, FONT_MIN, FONT_MAX, FONT_STEP);
        }

        public Setting withDensity(int v) {
            return new Setting(v, swDp, fontX100);
        }

        public Setting withSwDp(int v) {
            return new Setting(density, v, fontX100);
        }

        public Setting withFont(int v) {
            return new Setting(density, swDp, v);
        }

        /** Tidak ada yang diatur: semua ikut sistem (tidak perlu ditulis). */
        public boolean isStock() {
            return density == UNSET && swDp == UNSET && fontX100 == UNSET;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Setting
                    && ((Setting) o).density == density
                    && ((Setting) o).swDp == swDp
                    && ((Setting) o).fontX100 == fontX100;
        }

        @Override
        public int hashCode() {
            return (density * 31 + swDp) * 31 + fontX100;
        }
    }

    /** Pilihan tiap paket; urutan dijaga. Paket tanpa entri = bawaan. */
    public static Map<String, Setting> decode(String raw) {
        LinkedHashMap<String, Setting> map = new LinkedHashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String entry : raw.split(";")) {
            if (entry.isEmpty()) continue;
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String pkg = entry.substring(0, eq).trim();
            if (pkg.isEmpty()) continue;
            String[] parts = entry.substring(eq + 1).split(":");
            Setting s = new Setting(num(parts, 0), num(parts, 1), num(parts, 2));
            if (!s.isStock()) map.put(pkg, s);
        }
        return map;
    }

    /** Menyusun kembali ke "pkg=d:sw:f;..."; entri bawaan dilewati. null bila tidak ada. */
    public static String encode(Map<String, Setting> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Setting> e : map.entrySet()) {
            Setting s = e.getValue();
            if (s == null || s.isStock() || e.getKey() == null || e.getKey().isEmpty()) continue;
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(s.density).append(':').append(s.swDp).append(':').append(s.fontX100);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** Menyetel satu paket (atau menghapus bila bawaan) di salinan map; mengembalikan map baru. */
    public static Map<String, Setting> put(Map<String, Setting> base, String pkg, Setting s) {
        LinkedHashMap<String, Setting> map = new LinkedHashMap<>(base);
        if (s == null || s.isStock()) map.remove(pkg);
        else map.put(pkg, s);
        return map;
    }

    /** Paket yang pilihannya berbeda di antara dua daftar (harus dimulai ulang). */
    public static Set<String> changed(Map<String, Setting> a, Map<String, Setting> b) {
        Set<String> out = new LinkedHashSet<>();
        for (Map.Entry<String, Setting> e : a.entrySet()) {
            if (!e.getValue().equals(b.get(e.getKey()))) out.add(e.getKey());
        }
        for (String k : b.keySet()) {
            if (!a.containsKey(k)) out.add(k);
        }
        return out;
    }

    private static int num(String[] a, int i) {
        if (i >= a.length) return 0;
        try {
            return Integer.parseInt(a[i].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

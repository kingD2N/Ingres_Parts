/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Palet Material You kustom: 5 kelompok x 13 tingkat (system_accent1_0 .. system_neutral2_1000)
 * yang bisa diubah satu per satu, lalu diturunkan menjadi warna peran sistem
 * (system_primary_dark, system_surface_container_dark, ...).
 *
 * <p>Semua warna ARGB buram. Tanpa API Android, diuji di HostTests.
 */
public final class MonetPalette {
    public static final String[] GROUPS = {"accent1", "accent2", "accent3", "neutral1", "neutral2"};
    public static final int[] TONES = {0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000};
    public static final int SIZE = GROUPS.length * TONES.length;

    /** Sumber: templat neon di atas hitam (warnanya bisa diganti), atau warna Material You. */
    public static final int SOURCE_NEON = 0;
    public static final int SOURCE_MATERIAL = 1;

    /** Rona templat (derajat); WHITE = tanpa warna. Urutan tampil di halaman palet. */
    public static final int GREEN = 120;
    public static final int WHITE = -1;
    public static final int[] NEON_HUES = {GREEN, 175, 210, 265, 320, 0, 28, 48, WHITE};

    /** Kejenuhan (persen). */
    public static final int SAT_MAX = 200;

    /** Templat hijau hitam; kosong di sini = hitam murni. Indeks = kelompok * 13 + tingkat. */
    private static final int[] NEON_GREEN = {
        0xFFFFFF, 0xFFFBFF, 0x1AFF00, 0xFFFFFF, 0xCDCDCD, 0x00BA00, 0x009F00, 0x008400, 0x006A02, 0x005200, 0, 0, 0,
        0xFFFFFF, 0xFFFBFF, 0x00FD00, 0x08EF00, 0x00D200, 0, 0, 0, 0, 0x202020, 0, 0, 0,
        0xFFFFFF, 0xFFFBFF, 0x009205, 0x1C9814, 0x0E7400, 0x00BF00, 0x03A300, 0x008800, 0x006E00, 0x007600, 0x008200, 0, 0,
        0xFFFFFF, 0x00CA00, 0x00CC00, 0x008F00, 0x007700, 0x919191, 0x777777, 0x5E5E5E, 0x474747, 0x303030, 0x0E0E0E, 0, 0,
        0xFFFFFF, 0xF9F9F9, 0x00E200, 0x00C600, 0x00B300, 0x919191, 0x007700, 0x5E5E5E, 0x474747, 0x303030, 0, 0, 0,
    };

    private MonetPalette() {}

    public static int index(int group, int tone) {
        return group * TONES.length + tone;
    }

    /** Nama sumber daya untuk [index]: "system_accent1_200". */
    public static String shadeName(int index) {
        return "system_" + GROUPS[index / TONES.length] + "_" + TONES[index % TONES.length];
    }

    static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }

    // ---- Pilihan pengguna ----

    public static final class Config {
        public static final Config DEFAULT = new Config(SOURCE_NEON, GREEN, 100, 100, true, null);

        public final int source;
        /** Rona templat neon (0-359), atau WHITE. */
        public final int hue;
        /** Kejenuhan aksen / latar dan teks (persen). */
        public final int accentSat;
        public final int neutralSat;
        /** Tema gelap memakai latar hitam murni. */
        public final boolean black;
        /** Warna yang diganti pengguna; 0 = ikut sumber. */
        private final int[] custom;

        public Config(int source, int hue, int accentSat, int neutralSat, boolean black, int[] custom) {
            this.source = source == SOURCE_MATERIAL ? SOURCE_MATERIAL : SOURCE_NEON;
            this.hue = hue < 0 ? WHITE : hue % 360;
            this.accentSat = clamp(Math.round(accentSat / 10f) * 10, 0, SAT_MAX);
            this.neutralSat = clamp(Math.round(neutralSat / 10f) * 10, 0, SAT_MAX);
            this.black = black;
            this.custom = custom != null && custom.length == SIZE ? custom.clone() : new int[SIZE];
        }

        public Config withNeon(int h) {
            return new Config(SOURCE_NEON, h, accentSat, neutralSat, black, custom);
        }

        public Config withMaterial() {
            return new Config(SOURCE_MATERIAL, hue, accentSat, neutralSat, black, custom);
        }

        public Config withAccentSat(int v) {
            return new Config(source, hue, v, neutralSat, black, custom);
        }

        public Config withNeutralSat(int v) {
            return new Config(source, hue, accentSat, v, black, custom);
        }

        public Config withBlack(boolean v) {
            return new Config(source, hue, accentSat, neutralSat, v, custom);
        }

        /** Ganti satu warna; [rgb] null = kembali ikut sumber. */
        public Config withCustom(int index, Integer rgb) {
            int[] c = custom.clone();
            c[index] = rgb == null ? 0 : opaque(rgb);
            return new Config(source, hue, accentSat, neutralSat, black, c);
        }

        public Config withoutCustom() {
            return new Config(source, hue, accentSat, neutralSat, black, null);
        }

        public boolean isCustom(int index) {
            return custom[index] != 0;
        }

        public int customCount() {
            int n = 0;
            for (int c : custom) if (c != 0) n++;
            return n;
        }

        public String encode() {
            StringBuilder s = new StringBuilder("src=" + source + ";hue=" + hue + ";as=" + accentSat + ";ns=" + neutralSat + ";k=" + (black ? 1 : 0));
            for (int i = 0; i < SIZE; i++) {
                if (custom[i] != 0) s.append(";c").append(i).append('=').append(hex(custom[i]));
            }
            return s.toString();
        }

        /** Kunci hilang, rusak, atau tidak dikenal memakai bawaan; tidak pernah melempar. */
        public static Config decode(String raw) {
            Config d = DEFAULT;
            if (raw == null) return d;
            int src = d.source, hue = d.hue, as = d.accentSat, ns = d.neutralSat;
            boolean k = d.black;
            int[] c = new int[SIZE];
            for (String part : raw.split(";")) {
                int eq = part.indexOf('=');
                if (eq <= 0) continue;
                String key = part.substring(0, eq).trim();
                String v = part.substring(eq + 1).trim();
                try {
                    switch (key) {
                        case "src": src = Integer.parseInt(v); break;
                        case "hue": hue = Integer.parseInt(v); break;
                        case "as": as = Integer.parseInt(v); break;
                        case "ns": ns = Integer.parseInt(v); break;
                        case "k": k = "1".equals(v); break;
                        default:
                            if (key.length() > 1 && key.charAt(0) == 'c') {
                                int i = Integer.parseInt(key.substring(1));
                                Integer rgb = parseHex(v);
                                if (i >= 0 && i < SIZE && rgb != null) c[i] = rgb;
                            }
                            break;
                    }
                } catch (NumberFormatException e) {
                    // Nilai rusak: tetap bawaan.
                }
            }
            return new Config(src, hue, as, ns, k, c);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Config && encode().equals(((Config) o).encode());
        }

        @Override
        public int hashCode() {
            return encode().hashCode();
        }
    }

    // ---- Warna ----

    static int opaque(int rgb) {
        return 0xFF000000 | rgb;
    }

    public static String hex(int argb) {
        return String.format(Locale.ROOT, "%06X", argb & 0xFFFFFF);
    }

    /** "#00CC00" / "00cc00" -> ARGB buram; null bila bukan 6 digit heksadesimal. */
    public static Integer parseHex(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.startsWith("#")) t = t.substring(1);
        if (!t.matches("[0-9A-Fa-f]{6}")) return null;
        return opaque(Integer.parseInt(t, 16));
    }

    private static double linear(int c8) {
        double c = c8 / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double luminance(int rgb) {
        return 0.2126 * linear(rgb >> 16 & 255) + 0.7152 * linear(rgb >> 8 & 255) + 0.0722 * linear(rgb & 255);
    }

    /** Kontras WCAG antara dua warna (1-21). */
    public static double contrast(int a, int b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** [on] selama terbaca di atas [bg]; kalau tidak, hitam atau putih, mana yang lebih jelas. */
    static int readable(int on, int bg) {
        if (contrast(on, bg) >= 3) return opaque(on);
        return contrast(0xFFFFFFFF, bg) >= contrast(0xFF000000, bg) ? 0xFFFFFFFF : 0xFF000000;
    }

    /** Terang warna menurut mata (CIE L*, 0-100). */
    public static double lstar(int rgb) {
        double y = luminance(rgb);
        return y <= 216.0 / 24389 ? y * 24389 / 27 : 116 * Math.cbrt(y) - 16;
    }

    /** HSV (rona derajat, s dan v 0-1) ke ARGB. */
    public static int hsv(double h, double s, double v) {
        double hh = ((h % 360) + 360) % 360 / 60;
        double c = v * s, x = c * (1 - Math.abs(hh % 2 - 1)), m = v - c;
        double r = 0, g = 0, b = 0;
        switch ((int) hh) {
            case 0: r = c; g = x; break;
            case 1: r = x; g = c; break;
            case 2: g = c; b = x; break;
            case 3: g = x; b = c; break;
            case 4: r = x; b = c; break;
            default: r = c; b = x; break;
        }
        return opaque((int) Math.round((r + m) * 255) << 16 | (int) Math.round((g + m) * 255) << 8 | (int) Math.round((b + m) * 255));
    }

    /** ARGB ke {rona, s, v}. */
    public static double[] toHsv(int rgb) {
        double r = (rgb >> 16 & 255) / 255.0, g = (rgb >> 8 & 255) / 255.0, b = (rgb & 255) / 255.0;
        double max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
        double h = d == 0 ? 0 : max == r ? 60 * (((g - b) / d + 6) % 6) : max == g ? 60 * ((b - r) / d + 2) : 60 * ((r - g) / d + 4);
        return new double[] {h, max == 0 ? 0 : d / max, max};
    }

    /**
     * Warna ber-rona [hue] seterang [rgb]: jenuh penuh selama bisa, dipucatkan bila warna itu
     * tidak bisa seterang itu (biru), supaya teks tetap terbaca seperti di templat hijau.
     */
    static int recolor(int rgb, int hue) {
        double target = lstar(rgb);
        if (lstar(hsv(hue, 1, 1)) >= target) {
            double lo = 0, hi = 1;
            for (int i = 0; i < 20; i++) {
                double mid = (lo + hi) / 2;
                if (lstar(hsv(hue, 1, mid)) < target) lo = mid; else hi = mid;
            }
            return hsv(hue, 1, hi);
        }
        double lo = 0, hi = 1;
        for (int i = 0; i < 20; i++) {
            double mid = (lo + hi) / 2;
            if (lstar(hsv(hue, mid, 1)) < target) hi = mid; else lo = mid;
        }
        return hsv(hue, lo, 1);
    }

    private static int gray(int rgb) {
        double t = lstar(rgb), lo = 0, hi = 1;
        for (int i = 0; i < 20; i++) {
            double mid = (lo + hi) / 2;
            if (lstar(hsv(0, 0, mid)) < t) lo = mid; else hi = mid;
        }
        return hsv(0, 0, hi);
    }

    /** Warna penuh untuk tombol pilihan rona (bulatan) dan benih tema terang. */
    public static int hueColor(int hue) {
        return hue < 0 ? 0xFFFFFFFF : hsv(hue, 1, 0.85);
    }

    /** Templat neon dengan rona [hue]; abu-abu, putih, dan hitamnya tidak berubah. */
    public static int[] neon(int hue) {
        int[] out = new int[SIZE];
        for (int i = 0; i < SIZE; i++) {
            int c = opaque(NEON_GREEN[i]);
            out[i] = hue == GREEN || toHsv(c)[1] < 0.1 ? c : hue < 0 ? gray(c) : recolor(c, hue);
        }
        return out;
    }

    private static int saturate(int rgb, int percent) {
        if (percent == 100) return opaque(rgb);
        double[] x = toHsv(rgb);
        return hsv(x[0], Math.min(1, x[1] * percent / 100.0), x[2]);
    }

    /** Palet akhir: [base] (65 warna sumber) + kejenuhan + warna yang diganti pengguna. */
    public static int[] build(int[] base, Config c) {
        int[] out = new int[SIZE];
        for (int i = 0; i < SIZE; i++) {
            out[i] = c.isCustom(i) ? c.custom[i] : saturate(base[i], i < 3 * TONES.length ? c.accentSat : c.neutralSat);
        }
        return out;
    }

    static int mix(int a, int b, double t) {
        int r = (int) Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = (int) Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return opaque(r << 16 | g << 8 | bl);
    }

    private static int shade(int[] p, int group, int tone) {
        return p[index(group, Arrays.binarySearch(TONES, tone))];
    }

    /** Netral 1 pada terang [l] (0 = hitam, 100 = putih), diantara dua tingkat terdekat. */
    private static int neutral(int[] p, double l) {
        double tone = 1000 - l * 10;
        for (int i = 1; i < TONES.length; i++) {
            if (tone <= TONES[i]) {
                double t = (tone - TONES[i - 1]) / (TONES[i] - TONES[i - 1]);
                return mix(p[index(3, i - 1)], p[index(3, i)], t);
            }
        }
        return p[index(3, TONES.length - 1)];
    }

    /**
     * Semua warna sistem berpasangan: *_dark dari [dark] dan *_light dari [light] (templat neon
     * hanya cocok di tema gelap, jadi tema terang memakai palet lain). Di Android 16+ nama peran
     * (materialColorPrimary) menunjuk ke pasangan ini sesuai tema yang aktif; tingkat palet tanpa
     * akhiran (system_accent1_200) ditulis terpisah oleh MonetColors.
     */
    public static Map<String, Integer> roles(int[] dark, int[] light, boolean black) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < SIZE; i++) {
            m.put(shadeName(i) + "_dark", dark[i]);
            m.put(shadeName(i) + "_light", light[i]);
        }
        String[] names = {"primary", "secondary", "tertiary"};
        for (int g = 0; g < 3; g++) {
            String n = names[g];
            pair(m, n, shade(dark, g, 200), shade(light, g, 600));
            on(m, "on_" + n, n, shade(dark, g, 800), shade(light, g, 0));
            pair(m, n + "_container", shade(dark, g, 700), shade(light, g, 100));
            on(m, "on_" + n + "_container", n + "_container", shade(dark, g, 100), shade(light, g, 900));
            pair(m, n + "_dim", shade(dark, g, 300), shade(light, g, 700));
            pair(m, n + "_fixed", shade(dark, g, 100), shade(light, g, 100));
            pair(m, n + "_fixed_dim", shade(dark, g, 200), shade(light, g, 200));
            on(m, "on_" + n + "_fixed", n + "_fixed", shade(dark, g, 900), shade(light, g, 900));
            on(m, "on_" + n + "_fixed_variant", n + "_fixed", shade(dark, g, 700), shade(light, g, 700));
            // Android 16 menyimpan warna "fixed" tanpa akhiran tema.
            for (String f : new String[] {n + "_fixed", n + "_fixed_dim", "on_" + n + "_fixed", "on_" + n + "_fixed_variant"}) {
                m.put("system_" + f, m.get("system_" + f + "_dark"));
            }
        }
        pair(m, "surface_tint", shade(dark, 0, 200), shade(light, 0, 600));
        pair(m, "control_activated", shade(dark, 0, 200), shade(light, 0, 600));
        pair(m, "control_normal", shade(dark, 4, 200), shade(light, 4, 700));
        pair(m, "outline", shade(dark, 4, 400), shade(light, 4, 500));
        pair(m, "outline_variant", shade(dark, 4, 700), shade(light, 4, 200));
        pair(m, "surface_variant", shade(dark, 4, 700), shade(light, 4, 100));
        pair(m, "inverse_surface", shade(dark, 3, 100), shade(light, 3, 800));
        on(m, "inverse_on_surface", "inverse_surface", shade(dark, 3, 800), shade(light, 3, 50));
        on(m, "inverse_primary", "inverse_surface", shade(dark, 0, 600), shade(light, 0, 200));

        // Permukaan. Hitam murni: latar dan wadah utama hitam, kartu dibedakan sampai netral 800.
        int top = shade(dark, 3, 800);
        int ink = 0xFF000000;
        String[] surfaces = {"background", "surface", "surface_dim", "surface_container_lowest", "surface_container_low",
            "surface_container", "surface_container_high", "surface_container_highest", "surface_bright"};
        double[] darkL = {6, 6, 6, 4, 10, 12, 17, 22, 24};
        double[] lightL = {98, 98, 87, 100, 96, 94, 92, 90, 98};
        double[] blackMix = {0, 0, 0, 0, 0.55, 0, 0.8, 1, 1};
        for (int i = 0; i < surfaces.length; i++) {
            pair(m, surfaces[i], black ? mix(ink, top, blackMix[i]) : neutral(dark, darkL[i]), neutral(light, lightL[i]));
        }
        // Pengaturan cepat dan beranda (Android 16).
        pair(m, "shade_active", shade(dark, 0, 200), shade(light, 0, 100));
        on(m, "on_shade_active", "shade_active", shade(dark, 0, 800), shade(light, 0, 900));
        on(m, "on_shade_active_variant", "shade_active", shade(dark, 0, 800), shade(light, 0, 700));
        pair(m, "shade_inactive", black ? top : neutral(dark, 20), neutral(light, 94));
        pair(m, "shade_disabled", black ? mix(ink, top, 0.55) : neutral(dark, 12), neutral(light, 87));
        // Teks: dibandingkan dengan wadah paling terang supaya terbaca di semua kartu.
        on(m, "on_surface", "surface_container_highest", shade(dark, 3, 50), shade(light, 3, 900));
        on(m, "on_background", "surface_container_highest", shade(dark, 3, 50), shade(light, 3, 900));
        on(m, "on_shade_inactive", "shade_inactive", shade(dark, 3, 50), shade(light, 3, 900));
        on(m, "on_surface_variant", "surface_container_highest", shade(dark, 4, 200), shade(light, 4, 700));
        on(m, "on_shade_inactive_variant", "shade_inactive", shade(dark, 4, 200), shade(light, 4, 700));
        pair(m, "under_surface", ink, neutral(light, 87));
        pair(m, "widget_background", black ? top : neutral(dark, 20), neutral(light, 95));
        pair(m, "overview_background", black ? ink : neutral(dark, 35), neutral(light, 80));
        // Ikon bertema, jam, dan warna merek Google.
        pair(m, "theme_app", shade(dark, 0, 700), shade(light, 0, 100));
        on(m, "on_theme_app", "theme_app", shade(dark, 0, 100), shade(light, 0, 700));
        pair(m, "theme_app_ring", shade(dark, 0, 300), shade(light, 0, 300));
        pair(m, "theme_notif", shade(dark, 2, 300), shade(light, 2, 200));
        pair(m, "clock_hour", shade(dark, 3, 50), shade(light, 1, 700));
        pair(m, "clock_minute", shade(dark, 0, 200), shade(light, 0, 600));
        pair(m, "clock_second", shade(dark, 2, 300), shade(light, 2, 600));
        pair(m, "weather_temp", shade(dark, 0, 200), shade(light, 0, 600));
        pair(m, "brand_a", shade(dark, 0, 300), shade(light, 0, 500));
        pair(m, "brand_b", shade(dark, 2, 300), shade(light, 1, 400));
        pair(m, "brand_c", shade(dark, 0, 500), shade(light, 0, 700));
        pair(m, "brand_d", shade(dark, 2, 100), shade(light, 2, 400));
        for (int g = 0; g < 3; g++) {
            pair(m, "palette_key_color_" + names[g], shade(dark, g, g == 1 ? 200 : 500), shade(light, g, 500));
        }
        return m;
    }

    private static void pair(Map<String, Integer> m, String name, int dark, int light) {
        m.put("system_" + name + "_dark", opaque(dark));
        m.put("system_" + name + "_light", opaque(light));
    }

    /** Warna teks atau ikon [name] di atas [bg] (sudah ada di [m]), dijaga tetap terbaca. */
    private static void on(Map<String, Integer> m, String name, String bg, int dark, int light) {
        pair(m, name, readable(dark, m.get("system_" + bg + "_dark")), readable(light, m.get("system_" + bg + "_light")));
    }
}

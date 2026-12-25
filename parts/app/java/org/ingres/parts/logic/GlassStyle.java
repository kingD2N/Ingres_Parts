/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Tampilan Ingres Parts: Klasik, Kaca, atau Kaca + foto. Kartu kaca = latar yang diburamkan, diberi
 * lapisan putih tipis; latar digelapkan supaya tulisan putih selalu terbaca.
 *
 * <p>Semua warna latar di sini berupa tingkat terang 0..1 (sRGB). Tanpa API Android, diuji di
 * HostTests.
 */
public final class GlassStyle {
    public static final String CLASSIC = "classic";
    public static final String GLASS = "glass";
    public static final String PHOTO = "photo";

    /** Buram kaca (dp). */
    public static final int BLUR_MIN = 0;
    public static final int BLUR_MAX = 40;
    /** Gelap latar (persen hitam). */
    public static final int DIM_MIN = 0;
    public static final int DIM_MAX = 80;
    /** Kepekatan kartu (persen putih). */
    public static final int CARD_MIN = 4;
    public static final int CARD_MAX = 28;

    /** Latar kartu paling terang: tulisan putih kontrasnya masih 7:1, aksen hijau 4:1. */
    static final double CARD_LIMIT = 0.34;
    /** Latar halaman paling terang (judul besar di luar kartu): kontras putih sekitar 3:1. */
    static final double PAGE_LIMIT = 0.58;

    private GlassStyle() {}

    public static final class Config {
        public static final Config DEFAULT = new Config(CLASSIC, 16, 35, 12);

        public final String style;
        public final int blur;
        public final int dim;
        public final int card;

        public Config(String style, int blur, int dim, int card) {
            this.style = normalize(style);
            this.blur = clamp(blur, BLUR_MIN, BLUR_MAX);
            this.dim = clamp(dim, DIM_MIN, DIM_MAX);
            this.card = clamp(card, CARD_MIN, CARD_MAX);
        }

        public Config withStyle(String v) {
            return new Config(v, blur, dim, card);
        }

        public Config withBlur(int v) {
            return new Config(style, v, dim, card);
        }

        public Config withDim(int v) {
            return new Config(style, blur, v, card);
        }

        public Config withCard(int v) {
            return new Config(style, blur, dim, v);
        }

        /** Slider kembali ke awal, gaya tetap. */
        public Config reset() {
            return DEFAULT.withStyle(style);
        }

        public String encode() {
            return style + ':' + blur + ':' + dim + ':' + card;
        }

        /** Teks rusak atau kosong = bawaan (Klasik). */
        public static Config decode(String raw) {
            if (raw == null) return DEFAULT;
            String[] p = raw.split(":");
            if (p.length < 4) return DEFAULT;
            try {
                return new Config(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
            } catch (NumberFormatException e) {
                return DEFAULT;
            }
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Config && ((Config) o).encode().equals(encode());
        }

        @Override
        public int hashCode() {
            return encode().hashCode();
        }
    }

    public static String normalize(String s) {
        return GLASS.equals(s) || PHOTO.equals(s) ? s : CLASSIC;
    }

    /** Gelap minimal (persen) supaya judul di luar kartu terbaca di atas latar seterang {@code bright}. */
    public static int minDim(double bright) {
        if (bright <= PAGE_LIMIT) return DIM_MIN;
        return clamp((int) Math.ceil((1 - PAGE_LIMIT / bright) * 100 - 1e-6), DIM_MIN, DIM_MAX);
    }

    /** Gelap yang dipakai: pilihan pengguna, tapi tidak kurang dari {@link #minDim}. */
    public static int effectiveDim(Config c, double bright) {
        return Math.max(c.dim, minDim(bright));
    }

    /**
     * Lapisan di atas latar buram untuk satu kartu, ARGB: gelap latar + gelap tambahan bila foto
     * terlalu terang + putih kepekatan kartu, digabung jadi satu warna supaya cukup sekali gambar.
     */
    public static int cardOverlay(Config c, double bright) {
        double k = c.card / 100.0;
        double d = effectiveDim(c, bright) / 100.0;
        double under = bright * (1 - d);
        // under * (1 - e) * (1 - k) + k <= CARD_LIMIT
        double room = (CARD_LIMIT - k) / (1 - k);
        double e = under > room ? 1 - room / under : 0;
        double keep = (1 - d) * (1 - e) * (1 - k);
        double a = 1 - keep;
        int gray = (int) Math.round(255 * k / a);
        return (int) Math.round(255 * a) << 24 | gray << 16 | gray << 8 | gray;
    }

    /** Terang hasil {@link #cardOverlay} di atas latar seterang {@code v}. */
    static double over(int overlay, double v) {
        double a = (overlay >>> 24) / 255.0;
        return v * (1 - a) + (overlay & 255) / 255.0 * a;
    }

    static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }
}

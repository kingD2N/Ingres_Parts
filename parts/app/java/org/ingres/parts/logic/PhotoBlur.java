/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Pengolah gambar latar kecil (seperempat layar): buram, tingkat terang, dan warna aksen. Dihitung
 * sekali saat foto atau tingkat buram berubah, bukan tiap frame. Piksel ARGB buram, tanpa API
 * Android, diuji di HostTests.
 */
public final class PhotoBlur {
    /** Kejenuhan kaca (buram membuat warna pucat). */
    private static final int SATURATE = 130;
    /** Titik terang tidak pernah diredam di bawah ini (foto gelap tetap punya kilau). */
    private static final double SPOT_MIN = 0.45;

    private PhotoBlur() {}

    /**
     * Buram kotak tiga kali (mendekati Gauss, sigma kira-kira {@code radius}) lalu warna dibuat
     * sedikit lebih jenuh. {@code src} tidak diubah.
     *
     * @param bright tingkat terang foto ({@link #bright}); bagian yang jauh lebih terang dari itu
     *     (bulan, lampu) diredam supaya tulisan di atasnya tetap terbaca, 1 = tidak diredam
     */
    public static int[] glass(int[] src, int w, int h, int radius, double bright) {
        int[] out = blur(src, w, h, radius);
        int cap = (int) Math.round(255 * Math.max(bright, SPOT_MIN));
        for (int i = 0; i < out.length; i++) out[i] = soften(saturate(out[i]), cap);
        return out;
    }

    /** Terang di atas {@code cap} tinggal seperlimanya; ronanya tetap. */
    private static int soften(int c, int cap) {
        int l = luma(c);
        if (l <= cap) return c;
        int to = cap + (l - cap) / 5;
        return 0xFF000000 | ((c >> 16) & 255) * to / l << 16 | ((c >> 8) & 255) * to / l << 8 | (c & 255) * to / l;
    }

    static int[] blur(int[] src, int w, int h, int radius) {
        int[] a = src.clone();
        if (radius <= 0 || w < 2 || h < 2) return a;
        int[] b = new int[a.length];
        for (int pass = 0; pass < 3; pass++) {
            box(a, b, w, h, radius);
            box(b, a, h, w, radius);
        }
        return a;
    }

    /** Buram mendatar + putar: hasil {@code dst} berukuran h x w. Tepi memakai piksel terluar. */
    private static void box(int[] src, int[] dst, int w, int h, int r) {
        int n = 2 * r + 1;
        int half = n / 2;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int first = src[row];
            int last = src[row + w - 1];
            int sr = ((first >> 16) & 255) * (r + 1);
            int sg = ((first >> 8) & 255) * (r + 1);
            int sb = (first & 255) * (r + 1);
            for (int i = 1; i <= r; i++) {
                int p = i < w ? src[row + i] : last;
                sr += (p >> 16) & 255;
                sg += (p >> 8) & 255;
                sb += p & 255;
            }
            for (int x = 0; x < w; x++) {
                dst[x * h + y] = 0xFF000000 | (sr + half) / n << 16 | (sg + half) / n << 8 | (sb + half) / n;
                int in = x + r + 1 < w ? src[row + x + r + 1] : last;
                int gone = x - r >= 0 ? src[row + x - r] : first;
                sr += ((in >> 16) & 255) - ((gone >> 16) & 255);
                sg += ((in >> 8) & 255) - ((gone >> 8) & 255);
                sb += (in & 255) - (gone & 255);
            }
        }
    }

    private static int saturate(int c) {
        int r = (c >> 16) & 255;
        int g = (c >> 8) & 255;
        int b = c & 255;
        int l = luma(c);
        return 0xFF000000 | mix(l, r) << 16 | mix(l, g) << 8 | mix(l, b);
    }

    private static int mix(int l, int v) {
        return GlassStyle.clamp(l + (v - l) * SATURATE / 100, 0, 255);
    }

    private static int luma(int c) {
        return (54 * ((c >> 16) & 255) + 183 * ((c >> 8) & 255) + 19 * (c & 255)) >> 8;
    }

    /** Terang bagian paling terang (persentil 95), 0..1: dipakai menentukan gelap minimal. */
    public static double bright(int[] px) {
        if (px.length == 0) return 0;
        int[] hist = new int[256];
        for (int c : px) hist[luma(c)]++;
        int left = px.length / 20;
        int v = 255;
        while (v > 0 && (left -= hist[v]) >= 0) v--;
        return v / 255.0;
    }

    /**
     * Warna aksen dari foto untuk tampilan gelap: rona yang paling banyak dan paling jenuh, dibuat
     * cukup terang untuk ikon dan sakelar. Null bila fotonya hampir tanpa warna.
     */
    public static Integer accent(int[] px) {
        double[] weight = new double[36];
        double total = 0;
        for (int c : px) {
            double[] hsv = MonetPalette.toHsv(c);
            // Bagian hampir hitam atau hampir putih tidak punya rona yang berarti.
            double w = hsv[1] * hsv[1] * hsv[2];
            if (hsv[1] < 0.18 || hsv[2] < 0.15) continue;
            weight[(int) (hsv[0] / 10) % 36] += w;
            total += w;
        }
        if (px.length == 0 || total / px.length < 0.004) return null;
        int best = 0;
        double top = -1;
        for (int i = 0; i < 36; i++) {
            double w = weight[i] + (weight[(i + 1) % 36] + weight[(i + 35) % 36]) * 0.6;
            if (w > top) {
                top = w;
                best = i;
            }
        }
        return accentOf(best * 10 + 5);
    }

    /** Warna terang untuk satu rona (derajat): L* sekitar 80 supaya terbaca di atas kaca gelap. */
    static int accentOf(int hue) {
        for (int s = 60; s >= 10; s -= 5) {
            int c = MonetPalette.hsv(hue, s / 100.0, 0.95);
            if (MonetPalette.lstar(c) >= 78) return c;
        }
        return MonetPalette.hsv(hue, 0.10, 1);
    }

    /** Warna tulisan di atas aksen: rona yang sama, hampir hitam. */
    public static int onAccent(int accent) {
        double[] hsv = MonetPalette.toHsv(accent);
        return MonetPalette.hsv(hsv[0], Math.min(1, hsv[1] + 0.3), 0.18);
    }

    /** Aksen gelap untuk latar komponen (jalur slider, tombol terpilih). */
    public static int accentContainer(int accent) {
        double[] hsv = MonetPalette.toHsv(accent);
        return MonetPalette.hsv(hsv[0], Math.min(0.55, hsv[1] + 0.1), 0.36);
    }
}

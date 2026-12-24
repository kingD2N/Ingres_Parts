/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Status bar 2 baris: susunan sisi kiri (jam, ikon notifikasi) dan sisi kanan (ikon status,
 * baterai) di status bar asli. Tinggi status bar tidak berubah; tinggi bawaan (setinggi lubang
 * kamera) dibagi dua baris. Ukuran jam dan warna isinya ikut di sini karena
 * memakai tambalan yang sama.
 *
 * <p>Dipakai dua pihak: halaman pengaturan Ingres Parts (menulis) dan tambalan SystemUI di
 * statusbar/ (membaca; patch.py menyalin berkas ini ke SystemUI dengan nama paket lain). Jangan
 * memakai API Android di sini.
 */
public final class StatusBarRows {
    /** Settings.Secure (pengguna 0) berisi {@link Style#encode()}; kosong = mati. */
    public static final String KEY = "ingres_status_bar_rows";

    /** Susunan satu sisi: 1 baris di tengah (bawaan Android), di atas, di bawah, atau 2 baris. */
    public static final int CENTER = 0;
    public static final int TOP = 1;
    public static final int BOTTOM = 2;
    public static final int TWO = 3;

    /** Batas geser halus tiap baris (dp); positif = ke bawah. */
    public static final int SHIFT_MAX = 12;

    /** Ukuran huruf jam status bar (persen dari ukuran bawaan ROM); berlaku juga saat 2 baris mati. */
    public static final int CLOCK_MIN = 70;
    public static final int CLOCK_MAX = 180;
    public static final int CLOCK_STEP = 5;
    public static final int CLOCK_DEFAULT = 100;

    /** Warna isi status bar (RGB); TINT_OFF = warna bawaan (jam: ikut warna yang lain). */
    public static final int TINT_OFF = -1;
    /** Warna siap pilih (RGB): hijau, cyan, biru, ungu, magenta, merah, oranye, kuning. */
    public static final int[] COLORS = {0x00E600, 0x00E5FF, 0x5C9DFF, 0xB388FF, 0xFF40FF, 0xFF5252, 0xFF9F1C, 0xFFEB3B};

    private StatusBarRows() {}

    static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }

    /** Garis tengah baris 1 atau 2 di ruang setinggi [height] px. */
    public static int rowCenter(int height, int row) {
        return row == 2 ? Math.round(height * 0.75f) : Math.round(height * 0.25f);
    }

    public static final class Style {
        /** Bawaan: kiri 2 baris, kanan 1 baris di bawah (atasnya kosong untuk Info Overlay). */
        public static final Style DEFAULT = new Style(false, TWO, BOTTOM, false, false, 0, 0, 0, 0, true, CLOCK_DEFAULT, TINT_OFF, TINT_OFF);

        public final boolean on;
        public final int start;
        public final int end;
        /** Tukar baris atas dan bawah (hanya berpengaruh pada sisi 2 baris). */
        public final boolean startSwap;
        public final boolean endSwap;
        public final int start1;
        public final int start2;
        public final int end1;
        public final int end2;
        /** Lanskap memakai 1 baris biasa (status bar lanskap lebih pendek). */
        public final boolean portraitOnly;
        /** Ukuran huruf jam (persen, kelipatan {@link #CLOCK_STEP}). */
        public final int clock;
        /** Warna ikon dan teks, atau {@link #TINT_OFF}. */
        public final int tint;
        /** Warna jam sendiri, atau {@link #TINT_OFF} = sama dengan {@link #tint}. */
        public final int clockTint;

        public Style(boolean on, int start, int end, boolean startSwap, boolean endSwap, int start1, int start2, int end1,
                int end2, boolean portraitOnly, int clock, int tint, int clockTint) {
            this.on = on;
            this.start = clamp(start, CENTER, TWO);
            this.end = clamp(end, CENTER, TWO);
            this.startSwap = startSwap;
            this.endSwap = endSwap;
            this.start1 = clamp(start1, -SHIFT_MAX, SHIFT_MAX);
            this.start2 = clamp(start2, -SHIFT_MAX, SHIFT_MAX);
            this.end1 = clamp(end1, -SHIFT_MAX, SHIFT_MAX);
            this.end2 = clamp(end2, -SHIFT_MAX, SHIFT_MAX);
            this.portraitOnly = portraitOnly;
            this.clock = clamp(Math.round(clock / (float) CLOCK_STEP) * CLOCK_STEP, CLOCK_MIN, CLOCK_MAX);
            this.tint = tint < 0 ? TINT_OFF : tint & 0xFFFFFF;
            this.clockTint = clockTint < 0 ? TINT_OFF : clockTint & 0xFFFFFF;
        }

        public Style withOn(boolean v) {
            return new Style(v, start, end, startSwap, endSwap, start1, start2, end1, end2, portraitOnly, clock, tint, clockTint);
        }

        public Style withStart(int v) {
            return new Style(on, v, end, startSwap, endSwap, start1, start2, end1, end2, portraitOnly, clock, tint, clockTint);
        }

        public Style withEnd(int v) {
            return new Style(on, start, v, startSwap, endSwap, start1, start2, end1, end2, portraitOnly, clock, tint, clockTint);
        }

        public Style withStartSwap(boolean v) {
            return new Style(on, start, end, v, endSwap, start1, start2, end1, end2, portraitOnly, clock, tint, clockTint);
        }

        public Style withEndSwap(boolean v) {
            return new Style(on, start, end, startSwap, v, start1, start2, end1, end2, portraitOnly, clock, tint, clockTint);
        }

        /** Geser baris [row] (1 atau 2) sisi kiri. */
        public Style withStartShift(int row, int v) {
            return new Style(on, start, end, startSwap, endSwap, row == 2 ? start1 : v, row == 2 ? v : start2, end1, end2, portraitOnly, clock, tint, clockTint);
        }

        /** Geser baris [row] (1 atau 2) sisi kanan. */
        public Style withEndShift(int row, int v) {
            return new Style(on, start, end, startSwap, endSwap, start1, start2, row == 2 ? end1 : v, row == 2 ? v : end2, portraitOnly, clock, tint, clockTint);
        }

        public Style withPortraitOnly(boolean v) {
            return new Style(on, start, end, startSwap, endSwap, start1, start2, end1, end2, v, clock, tint, clockTint);
        }

        /** Ukuran huruf jam (persen). */
        public Style withClock(int v) {
            return new Style(on, start, end, startSwap, endSwap, start1, start2, end1, end2, portraitOnly, v, tint, clockTint);
        }

        /** Warna ikon dan teks (RGB) atau {@link #TINT_OFF}. */
        public Style withTint(int v) {
            return new Style(on, start, end, startSwap, endSwap, start1, start2, end1, end2, portraitOnly, clock, v, clockTint);
        }

        public Style withClockTint(int v) {
            return new Style(on, start, end, startSwap, endSwap, start1, start2, end1, end2, portraitOnly, clock, tint, v);
        }

        /** Warna yang berlaku untuk jam atau isi lain; {@link #TINT_OFF} = bawaan. */
        public int tintOf(boolean forClock) {
            return forClock && clockTint != TINT_OFF ? clockTint : tint;
        }

        /** Tidak ada yang perlu disimpan: susunan, ukuran jam, dan warna semuanya bawaan. */
        public boolean isStock() {
            return !on && clock == CLOCK_DEFAULT && tint == TINT_OFF && clockTint == TINT_OFF;
        }

        /** Berlaku untuk orientasi sekarang. */
        public boolean active(boolean portrait) {
            return on && (portrait || !portraitOnly);
        }

        /** Berapa px isi sisi 1 baris digeser dari tengah ([density] = px per dp). */
        public int singleShift(int mode, int height, float density, int shift1, int shift2) {
            if (mode == TOP) return rowCenter(height, 1) - height / 2 + Math.round(shift1 * density);
            if (mode == BOTTOM) return rowCenter(height, 2) - height / 2 + Math.round(shift2 * density);
            return 0;
        }

        public String encode() {
            return "on=" + b(on) + ";s=" + start + ";e=" + end + ";ss=" + b(startSwap) + ";es=" + b(endSwap) + ";s1=" + start1
                    + ";s2=" + start2 + ";e1=" + end1 + ";e2=" + end2 + ";p=" + b(portraitOnly) + ";c=" + clock + ";t=" + tint + ";ct=" + clockTint;
        }

        private static int b(boolean v) {
            return v ? 1 : 0;
        }

        /** Kunci yang hilang, rusak, atau tidak dikenal memakai bawaan; tidak pernah melempar. */
        public static Style decode(String raw) {
            Style d = DEFAULT;
            if (raw == null) return d;
            boolean on = d.on, ss = d.startSwap, es = d.endSwap, p = d.portraitOnly;
            int s = d.start, e = d.end, s1 = d.start1, s2 = d.start2, e1 = d.end1, e2 = d.end2, c = d.clock, t = d.tint, ct = d.clockTint;
            for (String part : raw.split(";")) {
                int eq = part.indexOf('=');
                if (eq <= 0) continue;
                int v;
                try {
                    v = Integer.parseInt(part.substring(eq + 1).trim());
                } catch (NumberFormatException ex) {
                    continue;
                }
                switch (part.substring(0, eq).trim()) {
                    case "on": on = v == 1; break;
                    case "s": s = v; break;
                    case "e": e = v; break;
                    case "ss": ss = v == 1; break;
                    case "es": es = v == 1; break;
                    case "s1": s1 = v; break;
                    case "s2": s2 = v; break;
                    case "e1": e1 = v; break;
                    case "e2": e2 = v; break;
                    case "p": p = v == 1; break;
                    case "c": c = v; break;
                    case "t": t = v; break;
                    case "ct": ct = v; break;
                    default: break;
                }
            }
            return new Style(on, s, e, ss, es, s1, s2, e1, e2, p, c, t, ct);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Style && encode().equals(((Style) o).encode());
        }

        @Override
        public int hashCode() {
            return encode().hashCode();
        }
    }
}

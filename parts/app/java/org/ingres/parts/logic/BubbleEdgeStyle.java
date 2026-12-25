/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.HashMap;
import java.util.Map;

/**
 * Gelembung: jumlahnya dan garis tepi layar yang membukanya. Kunci dan aksi harus sama dengan
 * bubbles/java/IngresBubbles.java (tambalan SystemUI).
 *
 * <p>Gaya disimpan satu string {@code kunci=nilai;...}: kunci yang tidak dikenal diabaikan, kunci
 * yang hilang memakai bawaan.
 */
public final class BubbleEdgeStyle {
    /** Settings.Secure: jumlah gelembung (tidak ada = bawaan ROM). */
    public static final String KEY_MAX = "ingres_bubble_max";
    /** Settings.Secure, diisi SystemUI: nomor build, lalu ";app" bila aplikasi bisa jadi gelembung. */
    public static final String KEY_READY = "ingres_bubbles_ready";
    public static final String ACTION = "org.ingres.parts.action.BUBBLES";
    public static final String EXTRA_PACKAGE = "package";
    /** Jawaban SystemUI; 0 = tidak ada yang menjawab. */
    public static final int RESULT_NONE = 0;
    public static final int RESULT_OK = 1;
    public static final int RESULT_EMPTY = 2;
    public static final int RESULT_FAILED = 3;

    /** Jumlah gelembung; COUNT_MIN = bawaan ROM. */
    public static final int COUNT_MIN = 5;
    public static final int COUNT_MAX = 50;
    public static final int COUNT_STEP = 5;

    /** Panjang garis (dp). Android hanya mengecualikan 200dp per tepi dari gestur kembali. */
    public static final int LENGTH_MIN = 60;
    public static final int LENGTH_MAX = 200;
    /** Tebal garis (dp). */
    public static final int WIDTH_MIN = 2;
    public static final int WIDTH_MAX = 10;
    /** Kepekatan (persen). */
    public static final int ALPHA_MIN = 10;
    public static final int ALPHA_MAX = 100;

    /** Warna siap pilih (RGB): merah muda, hijau, putih, cyan, kuning, oranye. */
    public static final int[] COLORS = {0xFF6F9C, 0x4ADE2E, 0xFFFFFF, 0x00E5FF, 0xFFEB3B, 0xFF9F1C};

    /** Jari harus masuk sejauh ini (dp) supaya geseran dihitung. */
    public static final int TRIGGER_DP = 28;

    private BubbleEdgeStyle() {}

    static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }

    /** Dibulatkan ke kelipatan COUNT_STEP di dalam batas. */
    public static int normalizeCount(int v) {
        return clamp(Math.round(v / (float) COUNT_STEP) * COUNT_STEP, COUNT_MIN, COUNT_MAX);
    }

    /** Isi KEY_MAX, atau null (dihapus) untuk bawaan ROM. */
    public static String countValue(int count) {
        final int n = normalizeCount(count);
        return n == COUNT_MIN ? null : Integer.toString(n);
    }

    /** SystemUI ROM ini sudah ditambal (penanda dari ROM sebelumnya tidak dihitung). */
    public static boolean isReady(String marker, String incremental) {
        return marker != null && incremental != null && !incremental.isEmpty()
                && marker.startsWith(incremental + ";");
    }

    /** ROM ini bisa membuka aplikasi sebagai gelembung. */
    public static boolean canOpenApps(String marker) {
        return marker != null && marker.endsWith(";app");
    }

    /**
     * Jari sudah menggeser ke arah dalam layar.
     *
     * @param inward jarak ke dalam (px, negatif = ke luar)
     * @param along jarak searah garis (px)
     * @param armed sudah dihitung sebelumnya: baru batal bila jari kembali cukup jauh
     */
    public static boolean isSwipe(float inward, float along, float trigger, boolean armed) {
        if (armed) return inward >= trigger * 0.6f;
        return inward >= trigger && inward > Math.abs(along);
    }

    public static final class Style {
        /** Di bawah garis FileDock Lunaris (kanan, 35% dari atas, 96dp) supaya tidak bertumpuk. */
        public static final Style DEFAULT =
                new Style(false, ToolboxPosition.END, 600, 100, 4, COLORS[0], 80, true, true);

        public final boolean on;
        /** ToolboxPosition.START / END. */
        public final String side;
        /** Tinggi di layar, permil dari ruang gerak. */
        public final int pos;
        public final int length;
        public final int width;
        /** RGB tanpa alfa. */
        public final int color;
        public final int alpha;
        /** Cahaya lembut di sekitar garis. */
        public final boolean glow;
        /** Disembunyikan selama game di daftar terbuka. */
        public final boolean hideInGame;

        public Style(boolean on, String side, int pos, int length, int width, int color, int alpha,
                boolean glow, boolean hideInGame) {
            this.on = on;
            this.side = ToolboxPosition.normalizeSide(side);
            this.pos = ToolboxPosition.clampPermille(pos);
            this.length = clamp(length, LENGTH_MIN, LENGTH_MAX);
            this.width = clamp(width, WIDTH_MIN, WIDTH_MAX);
            this.color = color & 0xFFFFFF;
            this.alpha = clamp(alpha, ALPHA_MIN, ALPHA_MAX);
            this.glow = glow;
            this.hideInGame = hideInGame;
        }

        public Style withOn(boolean v) {
            return new Style(v, side, pos, length, width, color, alpha, glow, hideInGame);
        }

        public Style withSide(String v) {
            return new Style(on, v, pos, length, width, color, alpha, glow, hideInGame);
        }

        public Style withPos(int v) {
            return new Style(on, side, v, length, width, color, alpha, glow, hideInGame);
        }

        public Style withLength(int v) {
            return new Style(on, side, pos, v, width, color, alpha, glow, hideInGame);
        }

        public Style withWidth(int v) {
            return new Style(on, side, pos, length, v, color, alpha, glow, hideInGame);
        }

        public Style withColor(int v) {
            return new Style(on, side, pos, length, width, v, alpha, glow, hideInGame);
        }

        public Style withAlpha(int v) {
            return new Style(on, side, pos, length, width, color, v, glow, hideInGame);
        }

        public Style withGlow(boolean v) {
            return new Style(on, side, pos, length, width, color, alpha, v, hideInGame);
        }

        public Style withHideInGame(boolean v) {
            return new Style(on, side, pos, length, width, color, alpha, glow, v);
        }

        public String encode() {
            return "on=" + (on ? 1 : 0) + ";side=" + side + ";pos=" + pos + ";len=" + length
                    + ";w=" + width + ";rgb=" + String.format("%06X", color) + ";a=" + alpha
                    + ";glow=" + (glow ? 1 : 0) + ";game=" + (hideInGame ? 1 : 0);
        }

        public static Style decode(String s) {
            final Style d = DEFAULT;
            if (s == null || s.isEmpty()) return d;
            final Map<String, String> m = new HashMap<>();
            for (String part : s.split(";")) {
                final int eq = part.indexOf('=');
                if (eq > 0) m.put(part.substring(0, eq), part.substring(eq + 1));
            }
            return new Style(number(m, "on", d.on ? 1 : 0, 10) == 1,
                    m.containsKey("side") ? m.get("side") : d.side,
                    number(m, "pos", d.pos, 10), number(m, "len", d.length, 10),
                    number(m, "w", d.width, 10), number(m, "rgb", d.color, 16),
                    number(m, "a", d.alpha, 10), number(m, "glow", d.glow ? 1 : 0, 10) == 1,
                    number(m, "game", d.hideInGame ? 1 : 0, 10) == 1);
        }

        private static int number(Map<String, String> m, String key, int def, int radix) {
            final String v = m.get(key);
            if (v == null) return def;
            try {
                return Integer.parseInt(v, radix);
            } catch (NumberFormatException e) {
                return def;
            }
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

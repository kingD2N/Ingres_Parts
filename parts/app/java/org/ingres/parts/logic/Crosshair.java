/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Crosshair kustom: tanda bidik yang digambar overlay di tengah layar (bisa digeser) selama game.
 * Hanya gambar di atas game; game tidak dibaca atau diubah.
 *
 * <p>Gaya disimpan satu string {@code bentuk,ukuran,tebal,celah,RRGGBB,opasitas,tepi,titik,x,y}.
 * Gaya khusus per game: {@code pkg=gaya;pkg2=gaya}. Semua ukuran dalam dp.
 */
public final class Crosshair {
    /** Plus (+) dengan celah di tengah, gaya FPS umum; celah 0 = plus penuh. */
    public static final String PLUS = "plus";
    public static final String DOT = "dot";
    public static final String CIRCLE = "circle";
    /** T: plus tanpa lengan atas. */
    public static final String T = "t";
    /** Silang miring (x). */
    public static final String X = "x";
    public static final String[] SHAPES = {PLUS, DOT, CIRCLE, T, X};

    /** Warna siap pilih (RGB): hijau, merah, cyan, kuning, magenta, putih. */
    public static final int[] COLORS = {0x00FF00, 0xFF2D2D, 0x00E5FF, 0xFFEB3B, 0xFF40FF, 0xFFFFFF};

    public static final int SIZE_MIN = 3;
    public static final int SIZE_MAX = 40;
    public static final int THICK_MIN = 1;
    public static final int THICK_MAX = 6;
    public static final int GAP_MIN = 0;
    public static final int GAP_MAX = 20;
    public static final int OPACITY_MIN = 20;
    public static final int OPACITY_MAX = 100;
    /** Geser terjauh dari tengah layar (dp, tiap arah). */
    public static final int OFFSET_MAX = 300;
    /** Tebal garis tepi hitam di tiap sisi (dp). */
    public static final float OUTLINE = 1f;

    private Crosshair() {}

    static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }

    public static boolean isShape(String s) {
        for (String k : SHAPES) {
            if (k.equals(s)) return true;
        }
        return false;
    }

    /** Celah tengah berlaku untuk bentuk ini. */
    public static boolean usesGap(String shape) {
        return PLUS.equals(shape) || T.equals(shape) || X.equals(shape);
    }

    /** Pilihan titik tengah berlaku untuk bentuk ini (bentuk titik sudah berupa titik). */
    public static boolean usesDot(String shape) {
        return !DOT.equals(shape);
    }

    public static final class Style {
        public static final Style DEFAULT = new Style(PLUS, 8, 2, 4, 0x00FF00, 90, true, false, 0, 0);

        public final String shape;
        public final int size;
        public final int thickness;
        public final int gap;
        /** RGB tanpa alfa. */
        public final int color;
        /** Persen 20..100. */
        public final int opacity;
        /** Garis tepi hitam supaya terlihat di latar terang. */
        public final boolean outline;
        /** Titik di tengah. */
        public final boolean dot;
        /** Geser dari tengah layar (dp): kanan/bawah positif. */
        public final int offsetX;
        public final int offsetY;

        public Style(String shape, int size, int thickness, int gap, int color, int opacity,
                boolean outline, boolean dot, int offsetX, int offsetY) {
            this.shape = isShape(shape) ? shape : PLUS;
            this.size = clamp(size, SIZE_MIN, SIZE_MAX);
            this.thickness = clamp(thickness, THICK_MIN, THICK_MAX);
            this.gap = clamp(gap, GAP_MIN, GAP_MAX);
            this.color = color & 0xFFFFFF;
            this.opacity = clamp(opacity, OPACITY_MIN, OPACITY_MAX);
            this.outline = outline;
            this.dot = dot;
            this.offsetX = clamp(offsetX, -OFFSET_MAX, OFFSET_MAX);
            this.offsetY = clamp(offsetY, -OFFSET_MAX, OFFSET_MAX);
        }

        public Style withShape(String v) {
            return new Style(v, size, thickness, gap, color, opacity, outline, dot, offsetX, offsetY);
        }

        public Style withSize(int v) {
            return new Style(shape, v, thickness, gap, color, opacity, outline, dot, offsetX, offsetY);
        }

        public Style withThickness(int v) {
            return new Style(shape, size, v, gap, color, opacity, outline, dot, offsetX, offsetY);
        }

        public Style withGap(int v) {
            return new Style(shape, size, thickness, v, color, opacity, outline, dot, offsetX, offsetY);
        }

        public Style withColor(int v) {
            return new Style(shape, size, thickness, gap, v, opacity, outline, dot, offsetX, offsetY);
        }

        public Style withOpacity(int v) {
            return new Style(shape, size, thickness, gap, color, v, outline, dot, offsetX, offsetY);
        }

        public Style withOutline(boolean v) {
            return new Style(shape, size, thickness, gap, color, opacity, v, dot, offsetX, offsetY);
        }

        public Style withDot(boolean v) {
            return new Style(shape, size, thickness, gap, color, opacity, outline, v, offsetX, offsetY);
        }

        public Style withOffset(int x, int y) {
            return new Style(shape, size, thickness, gap, color, opacity, outline, dot, x, y);
        }

        /** Warna dengan alfa dari opasitas. */
        public int argb() {
            return (Math.round(opacity * 255f / 100f) << 24) | color;
        }

        /** Alfa garis tepi (0..255), sama dengan opasitas warna. */
        public int outlineAlpha() {
            return Math.round(opacity * 255f / 100f);
        }

        public String encode() {
            return shape + ',' + size + ',' + thickness + ',' + gap + ',' + String.format(Locale.ROOT, "%06X", color) + ',' + opacity
                    + ',' + (outline ? 1 : 0) + ',' + (dot ? 1 : 0) + ',' + offsetX + ',' + offsetY;
        }

        /** Gaya dari {@link #encode()}, null bila rusak. */
        public static Style decode(String raw) {
            if (raw == null) return null;
            String[] f = raw.trim().split(",", -1);
            if (f.length != 10 || !isShape(f[0])) return null;
            try {
                return new Style(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]), Integer.parseInt(f[3]),
                        Integer.parseInt(f[4], 16), Integer.parseInt(f[5]), "1".equals(f[6]), "1".equals(f[7]),
                        Integer.parseInt(f[8]), Integer.parseInt(f[9]));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        public static Style decodeOrDefault(String raw) {
            Style s = decode(raw);
            return s == null ? DEFAULT : s;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof Style)) return false;
            Style s = (Style) o;
            return shape.equals(s.shape) && size == s.size && thickness == s.thickness && gap == s.gap
                    && color == s.color && opacity == s.opacity && outline == s.outline && dot == s.dot
                    && offsetX == s.offsetX && offsetY == s.offsetY;
        }

        @Override
        public int hashCode() {
            return encode().hashCode();
        }
    }

    /** Gaya khusus per game dari string {@code pkg=gaya;...}. */
    public static Map<String, Style> decodeMap(String raw) {
        Map<String, Style> out = new TreeMap<>();
        if (raw == null) return out;
        for (String entry : raw.split(";")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String pkg = entry.substring(0, eq).trim();
            Style s = Style.decode(entry.substring(eq + 1));
            if (GameList.isValidPackage(pkg) && s != null) out.put(pkg, s);
        }
        return out;
    }

    public static String encodeMap(Map<String, Style> styles) {
        StringBuilder b = new StringBuilder();
        if (styles == null) return "";
        for (Map.Entry<String, Style> e : new TreeMap<>(styles).entrySet()) {
            if (e.getValue() == null || !GameList.isValidPackage(e.getKey())) continue;
            if (b.length() > 0) b.append(';');
            b.append(e.getKey()).append('=').append(e.getValue().encode());
        }
        return b.toString();
    }

    /** Gambar crosshair dalam dp, relatif ke titik tengah (sumbu y ke bawah). */
    public static final class Geometry {
        /** Garis: x1, y1, x2, y2 berurutan. */
        public final float[] lines;
        /** Jari-jari lingkaran, 0 = tanpa lingkaran. */
        public final float circle;
        /** Jari-jari titik tengah, 0 = tanpa titik. */
        public final float dot;
        /** Tebal garis dan lingkaran. */
        public final float stroke;
        /** Jarak terjauh dari tengah termasuk tebal garis dan garis tepi. */
        public final float extent;

        Geometry(float[] lines, float circle, float dot, float stroke) {
            this.lines = lines;
            this.circle = circle;
            this.dot = dot;
            this.stroke = stroke;
            float half = stroke / 2f + OUTLINE;
            float e = 0f;
            for (float v : lines) e = Math.max(e, Math.abs(v) + half);
            if (circle > 0) e = Math.max(e, circle + half);
            if (dot > 0) e = Math.max(e, dot + OUTLINE);
            this.extent = e;
        }
    }

    public static Geometry geometry(Style s) {
        float l = s.size;
        float t = s.thickness;
        float g = usesGap(s.shape) ? s.gap : 0f;
        float centerDot = s.dot && usesDot(s.shape) ? Math.max(1f, t * 0.8f) : 0f;
        switch (s.shape) {
            case DOT:
                return new Geometry(new float[0], 0f, Math.max(t * 0.75f, l / 4f), t);
            case CIRCLE:
                return new Geometry(new float[0], l, centerDot, t);
            case T:
                return new Geometry(new float[] {-g, 0, -g - l, 0, g, 0, g + l, 0, 0, g, 0, g + l}, 0f, centerDot, t);
            case X: {
                float d = (float) (1 / Math.sqrt(2));
                float a = g * d;
                float b = (g + l) * d;
                return new Geometry(new float[] {a, a, b, b, -a, a, -b, b, a, -a, b, -b, -a, -a, -b, -b}, 0f, centerDot, t);
            }
            default:
                return new Geometry(
                        new float[] {g, 0, g + l, 0, -g, 0, -g - l, 0, 0, g, 0, g + l, 0, -g, 0, -g - l}, 0f, centerDot, t);
        }
    }

    /** Sisi jendela overlay (px, persegi) yang memuat seluruh gambar. */
    public static int windowPx(Geometry g, float density, int minPx) {
        int px = (int) Math.ceil(2f * g.extent * density) + 2;
        return Math.max(px, minPx);
    }

    /** Geser (dp) dari posisi jendela (px dari tengah), dijepit ke batas. */
    public static int offsetDp(int px, float density) {
        return clamp(Math.round(px / density), -OFFSET_MAX, OFFSET_MAX);
    }
}

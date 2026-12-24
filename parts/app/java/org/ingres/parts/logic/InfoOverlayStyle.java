/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Info Overlay: teks kecil 1-2 baris di atas layar (bawaan di samping kanan status bar) berisi suhu
 * CPU, suhu baterai, arus, dan lainnya. Posisinya terkunci (tidak bisa disentuh atau digeser di
 * layar), diatur hanya dari Ingres Parts.
 *
 * <p>Gaya disimpan satu string {@code kunci=nilai;...} supaya setelan baru bisa ditambah tanpa
 * merusak setelan lama: kunci yang tidak dikenal diabaikan, kunci yang hilang memakai bawaan.
 */
public final class InfoOverlayStyle {
    /** Isi overlay, urutan di sini = urutan tampil dalam satu baris. */
    public static final String CPU_TEMP = "cpu";
    public static final String BATT_TEMP = "bat";
    public static final String CURRENT = "ma";
    public static final String LEVEL = "lvl";
    public static final String NET = "net";
    public static final String RAM = "ram";
    public static final String FPS = "fps";
    public static final String[] ITEMS = {CPU_TEMP, BATT_TEMP, CURRENT, LEVEL, NET, RAM, FPS};

    /** Baris tiap isi: 0 = tidak tampil. */
    public static final int ROW_OFF = 0;
    public static final int ROW_1 = 1;
    public static final int ROW_2 = 2;

    public static final int LEFT = 0;
    public static final int CENTER = 1;
    public static final int RIGHT = 2;

    /** Warna siap pilih (RGB): hijau, putih, cyan, kuning, oranye, magenta. */
    public static final int[] COLORS = {0x4ADE2E, 0xFFFFFF, 0x00E5FF, 0xFFEB3B, 0xFF9F1C, 0xFF40FF};

    /** Ukuran huruf (sp). */
    public static final int SIZE_MIN = 8;
    public static final int SIZE_MAX = 18;
    /** Jarak dari tepi kiri/kanan (atau geser dari tengah) dan dari atas layar (dp). */
    public static final int X_MAX = 300;
    public static final int Y_MAX = 400;
    /** Jarak kiri/kanan saat HP miring: layar lebih lebar, dari satu tepi harus bisa sampai tengah. */
    public static final int LAND_X_MAX = 450;

    /** Saat HP miring: posisi sendiri, sama dengan posisi tegak, atau disembunyikan. */
    public static final int LAND_OWN = 0;
    public static final int LAND_SAME = 1;
    public static final int LAND_HIDE = 2;

    /** Gelap latar (persen, kelipatan 10); 0 = transparan. */
    public static final int BG_MAX = 100;
    /** Interval pembaruan yang bisa dipilih (ms). */
    public static final int[] INTERVALS = {500, 1000, 2000};

    /** Sensor suhu CPU: nomor thermal_zone, atau ZONE_HAL = suhu CPU dari thermal HAL. */
    public static final int ZONE_HAL = -1;
    public static final int ZONE_MAX = 199;
    public static final int DEFAULT_ZONE = 31;

    /** Ambang warna otomatis suhu (derajat C) dan warnanya. */
    static final float[] HEAT_STEPS = {36f, 40f, 45f, 50f};
    static final int[] HEAT_COLORS = {0xA5E01A, 0xFFD43B, 0xFF9F1C, 0xFF3B30};

    private InfoOverlayStyle() {}

    static int clamp(int v, int min, int max) {
        return v < min ? min : v > max ? max : v;
    }

    public static int indexOf(String item) {
        for (int i = 0; i < ITEMS.length; i++) {
            if (ITEMS[i].equals(item)) return i;
        }
        return -1;
    }

    /** Batas kiri geser X: jangkar tengah boleh ke kiri (negatif), jangkar kiri/kanan dari tepi. */
    public static int xMin(int anchor) {
        return anchor == CENTER ? -X_MAX : 0;
    }

    public static int normalizeInterval(int ms) {
        for (int v : INTERVALS) {
            if (v == ms) return v;
        }
        return INTERVALS[0];
    }

    /** Posisi saat HP miring (lanskap), terpisah dari posisi tegak. */
    public static final class Land {
        /** Tengah atas: status bar miring kosong di tengah, jadi tidak menimpa jam dan ikon. */
        public static final Land DEFAULT = new Land(LAND_OWN, CENTER, 0, 0);

        public final int mode;
        public final int anchor;
        public final int x;
        public final int y;

        public Land(int mode, int anchor, int x, int y) {
            this.mode = clamp(mode, LAND_OWN, LAND_HIDE);
            this.anchor = clamp(anchor, LEFT, RIGHT);
            this.x = clamp(x, this.anchor == CENTER ? -LAND_X_MAX : 0, LAND_X_MAX);
            this.y = clamp(y, 0, Y_MAX);
        }

        public Land withMode(int v) {
            return new Land(v, anchor, x, y);
        }

        public Land withAnchor(int v) {
            return new Land(mode, v, x, y);
        }

        public Land withOffset(int nx, int ny) {
            return new Land(mode, anchor, nx, ny);
        }
    }

    public static final class Style {
        public static final Style DEFAULT =
                new Style(new int[] {ROW_1, ROW_1, ROW_1, ROW_OFF, ROW_OFF, ROW_OFF, ROW_OFF}, RIGHT, 20, 0,
                        11, COLORS[0], 10, COLORS[0], 0, 500, true, false, DEFAULT_ZONE, Land.DEFAULT);

        /** Baris tiap isi, sejajar dengan {@link #ITEMS}. */
        private final int[] rows;
        public final int anchor;
        public final int x;
        public final int y;
        public final int size1;
        /** RGB tanpa alfa. */
        public final int color1;
        public final int size2;
        public final int color2;
        public final int bg;
        public final int intervalMs;
        /** Warna suhu berubah menurut panasnya (hijau, kuning, oranye, merah). */
        public final boolean autoColor;
        /** Disembunyikan saat status bar disembunyikan aplikasi (layar penuh) dan saat game. */
        public final boolean hideFullscreen;
        public final int zone;
        /** Posisi saat HP miring. {@link #anchor}, {@link #x}, {@link #y} = posisi tegak. */
        public final Land land;

        public Style(int[] rows, int anchor, int x, int y, int size1, int color1, int size2, int color2, int bg,
                int intervalMs, boolean autoColor, boolean hideFullscreen, int zone, Land land) {
            int[] r = new int[ITEMS.length];
            for (int i = 0; i < r.length; i++) r[i] = rows != null && i < rows.length ? clamp(rows[i], ROW_OFF, ROW_2) : ROW_OFF;
            this.rows = r;
            this.anchor = clamp(anchor, LEFT, RIGHT);
            this.x = clamp(x, xMin(this.anchor), X_MAX);
            this.y = clamp(y, 0, Y_MAX);
            this.size1 = clamp(size1, SIZE_MIN, SIZE_MAX);
            this.color1 = color1 & 0xFFFFFF;
            this.size2 = clamp(size2, SIZE_MIN, SIZE_MAX);
            this.color2 = color2 & 0xFFFFFF;
            this.bg = clamp(Math.round(bg / 10f) * 10, 0, BG_MAX);
            this.intervalMs = normalizeInterval(intervalMs);
            this.autoColor = autoColor;
            this.hideFullscreen = hideFullscreen;
            this.zone = zone < 0 ? ZONE_HAL : Math.min(zone, ZONE_MAX);
            this.land = land;
        }

        private Style copy(int[] r, int a, int nx, int ny, int s1, int c1, int s2, int c2, int b, int iv, boolean ac, boolean fs, int z) {
            return new Style(r, a, nx, ny, s1, c1, s2, c2, b, iv, ac, fs, z, land);
        }

        public Style withLand(Land v) {
            return new Style(rows, anchor, x, y, size1, color1, size2, color2, bg, intervalMs, autoColor, hideFullscreen, zone, v);
        }

        private boolean own(boolean landscape) {
            return landscape && land.mode == LAND_OWN;
        }

        /** Jangkar dan jarak yang berlaku untuk arah layar sekarang. */
        public int anchorFor(boolean landscape) {
            return own(landscape) ? land.anchor : anchor;
        }

        public int xFor(boolean landscape) {
            return own(landscape) ? land.x : x;
        }

        public int yFor(boolean landscape) {
            return own(landscape) ? land.y : y;
        }

        public boolean hiddenIn(boolean landscape) {
            return landscape && land.mode == LAND_HIDE;
        }

        public int rowOf(String item) {
            int i = indexOf(item);
            return i < 0 ? ROW_OFF : rows[i];
        }

        public Style withRow(String item, int row) {
            int i = indexOf(item);
            if (i < 0) return this;
            int[] r = rows.clone();
            r[i] = row;
            return copy(r, anchor, x, y, size1, color1, size2, color2, bg, intervalMs, autoColor, hideFullscreen, zone);
        }

        /** Ganti jangkar; geser X dijepit ke batas jangkar baru. */
        public Style withAnchor(int v) {
            return copy(rows, v, x, y, size1, color1, size2, color2, bg, intervalMs, autoColor, hideFullscreen, zone);
        }

        public Style withOffset(int nx, int ny) {
            return copy(rows, anchor, nx, ny, size1, color1, size2, color2, bg, intervalMs, autoColor, hideFullscreen, zone);
        }

        /** Ukuran huruf baris [row] (1 atau 2). */
        public Style withSize(int row, int v) {
            return row == ROW_2
                    ? copy(rows, anchor, x, y, size1, color1, v, color2, bg, intervalMs, autoColor, hideFullscreen, zone)
                    : copy(rows, anchor, x, y, v, color1, size2, color2, bg, intervalMs, autoColor, hideFullscreen, zone);
        }

        /** Warna baris [row] (1 atau 2). */
        public Style withColor(int row, int v) {
            return row == ROW_2
                    ? copy(rows, anchor, x, y, size1, color1, size2, v, bg, intervalMs, autoColor, hideFullscreen, zone)
                    : copy(rows, anchor, x, y, size1, v, size2, color2, bg, intervalMs, autoColor, hideFullscreen, zone);
        }

        public int sizeOf(int row) {
            return row == ROW_2 ? size2 : size1;
        }

        public int colorOf(int row) {
            return row == ROW_2 ? color2 : color1;
        }

        public Style withBg(int v) {
            return copy(rows, anchor, x, y, size1, color1, size2, color2, v, intervalMs, autoColor, hideFullscreen, zone);
        }

        public Style withInterval(int v) {
            return copy(rows, anchor, x, y, size1, color1, size2, color2, bg, v, autoColor, hideFullscreen, zone);
        }

        public Style withAutoColor(boolean v) {
            return copy(rows, anchor, x, y, size1, color1, size2, color2, bg, intervalMs, v, hideFullscreen, zone);
        }

        public Style withHideFullscreen(boolean v) {
            return copy(rows, anchor, x, y, size1, color1, size2, color2, bg, intervalMs, autoColor, v, zone);
        }

        public Style withZone(int v) {
            return copy(rows, anchor, x, y, size1, color1, size2, color2, bg, intervalMs, autoColor, hideFullscreen, v);
        }

        /** Isi baris [row] sesuai urutan {@link #ITEMS}. */
        public List<String> itemsIn(int row) {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < ITEMS.length; i++) {
                if (rows[i] == row) out.add(ITEMS[i]);
            }
            return out;
        }

        /** Ada isi yang memakai [item] (dipakai untuk melewati pembacaan yang tidak perlu). */
        public boolean shows(String item) {
            return rowOf(item) != ROW_OFF;
        }

        public String encode() {
            StringBuilder r = new StringBuilder();
            for (int i = 0; i < ITEMS.length; i++) {
                if (i > 0) r.append(',');
                r.append(ITEMS[i]).append(':').append(rows[i]);
            }
            return "rows=" + r + ";a=" + anchor + ";x=" + x + ";y=" + y + ";s1=" + size1 + ";c1=" + hex(color1) + ";s2=" + size2
                    + ";c2=" + hex(color2) + ";bg=" + bg + ";iv=" + intervalMs + ";auto=" + (autoColor ? 1 : 0) + ";fs="
                    + (hideFullscreen ? 1 : 0) + ";z=" + zone + ";lm=" + land.mode + ";la=" + land.anchor + ";lx=" + land.x + ";ly=" + land.y;
        }

        private static String hex(int rgb) {
            return String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
        }

        /** Gaya dari {@link #encode()}; kunci hilang/rusak memakai bawaan. null = bukan gaya sama sekali. */
        public static Style decode(String raw) {
            if (raw == null || raw.trim().isEmpty() || !raw.contains("=")) return null;
            Style d = DEFAULT;
            int[] r = d.rows.clone();
            int a = d.anchor, nx = d.x, ny = d.y, s1 = d.size1, c1 = d.color1, s2 = d.size2, c2 = d.color2, b = d.bg;
            int iv = d.intervalMs, z = d.zone;
            boolean ac = d.autoColor, fs = d.hideFullscreen;
            int lm = d.land.mode, la = d.land.anchor, lx = d.land.x, ly = d.land.y;
            for (String part : raw.trim().split(";")) {
                int eq = part.indexOf('=');
                if (eq <= 0) continue;
                String k = part.substring(0, eq).trim();
                String v = part.substring(eq + 1).trim();
                try {
                    switch (k) {
                        case "rows":
                            for (String e : v.split(",")) {
                                int c = e.indexOf(':');
                                if (c <= 0) continue;
                                int i = indexOf(e.substring(0, c).trim());
                                if (i >= 0) r[i] = Integer.parseInt(e.substring(c + 1).trim());
                            }
                            break;
                        case "a": a = Integer.parseInt(v); break;
                        case "x": nx = Integer.parseInt(v); break;
                        case "y": ny = Integer.parseInt(v); break;
                        case "s1": s1 = Integer.parseInt(v); break;
                        case "c1": c1 = Integer.parseInt(v, 16); break;
                        case "s2": s2 = Integer.parseInt(v); break;
                        case "c2": c2 = Integer.parseInt(v, 16); break;
                        case "bg": b = Integer.parseInt(v); break;
                        case "iv": iv = Integer.parseInt(v); break;
                        case "auto": ac = "1".equals(v); break;
                        case "fs": fs = "1".equals(v); break;
                        case "z": z = Integer.parseInt(v); break;
                        case "lm": lm = Integer.parseInt(v); break;
                        case "la": la = Integer.parseInt(v); break;
                        case "lx": lx = Integer.parseInt(v); break;
                        case "ly": ly = Integer.parseInt(v); break;
                        default: break;
                    }
                } catch (NumberFormatException e) {
                    // Nilai rusak: tetap bawaan.
                }
            }
            return new Style(r, a, nx, ny, s1, c1, s2, c2, b, iv, ac, fs, z, new Land(lm, la, lx, ly));
        }

        public static Style decodeOrDefault(String raw) {
            Style s = decode(raw);
            return s == null ? DEFAULT : s;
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

    // ---- Pembacaan dan teks ----

    /**
     * Isi thermal_zoneN/temp: mili-derajat ("37400" -> 37.4), sebagian sensor desi-derajat
     * ("374" -> 37.4) atau derajat ("37"). NaN bila rusak atau di luar akal (sensor mati).
     */
    public static float parseZoneTemp(String raw) {
        if (raw == null) return Float.NaN;
        long v;
        try {
            v = Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
        long a = Math.abs(v);
        float c = a >= 1000 ? v / 1000f : a >= 200 ? v / 10f : v;
        return c > -40f && c < 150f ? c : Float.NaN;
    }

    /** 37.4 -> "37°C", NaN -> "--°C". */
    public static String formatTemp(float c) {
        return Float.isNaN(c) ? "--°C" : Math.round(c) + "°C";
    }

    /** Arus tanpa tanda (seperti Cool Tool): -101 -> "101mA"; Integer.MIN_VALUE = belum ada. */
    public static String formatCurrent(int ma) {
        return ma == Integer.MIN_VALUE ? "--mA" : Math.abs(ma) + "mA";
    }

    public static String formatLevel(int level) {
        return level < 0 ? "--%" : Math.min(level, 100) + "%";
    }

    /** Kecepatan jaringan 3 angka penting: "0.00 KB/s", "2.57 KB/s", "11.3 KB/s", "380 KB/s", "1.25 MB/s". */
    public static String formatSpeed(double bytesPerSec) {
        double v = Math.max(0, bytesPerSec) / 1024.0;
        String unit = "KB/s";
        if (v >= 999.5) {
            v /= 1024.0;
            unit = "MB/s";
        }
        String n = v < 9.995 ? String.format(Locale.ROOT, "%.2f", v)
                : v < 99.95 ? String.format(Locale.ROOT, "%.1f", v)
                : String.format(Locale.ROOT, "%.0f", v);
        return n + " " + unit;
    }

    /** Byte per detik dari dua hitungan TrafficStats; 0 bila hitungan direset atau belum ada. */
    public static double speed(long before, long now, long elapsedMs) {
        if (before < 0 || now < before || elapsedMs <= 0) return 0;
        return (now - before) * 1000.0 / elapsedMs;
    }

    /** RAM terpakai dalam persen: "RAM 62%". */
    public static String formatRam(long availBytes, long totalBytes) {
        if (totalBytes <= 0 || availBytes < 0) return "RAM --%";
        long used = Math.max(0, totalBytes - availBytes);
        return "RAM " + Math.round(used * 100.0 / totalBytes) + "%";
    }

    public static String formatFps(float fps) {
        return Readings.formatFps(fps) + " FPS";
    }

    /** Ikon di depan isi (tanpa ikon = ""). */
    public static String prefix(String item) {
        switch (item) {
            case CPU_TEMP: return "\uD83D\uDD25"; // api
            case BATT_TEMP: return "\uD83D\uDD0B"; // baterai
            case CURRENT: return "\u2022"; // titik
            default: return "";
        }
    }

    /** Isi yang berupa suhu (diwarnai otomatis). */
    public static boolean isTemp(String item) {
        return CPU_TEMP.equals(item) || BATT_TEMP.equals(item);
    }

    /** Warna suhu otomatis: di bawah 36 derajat = warna baris, makin panas makin merah. */
    public static int heatColor(float c, int base) {
        if (Float.isNaN(c)) return base & 0xFFFFFF;
        int color = base & 0xFFFFFF;
        for (int i = 0; i < HEAT_STEPS.length; i++) {
            if (c >= HEAT_STEPS[i]) color = HEAT_COLORS[i];
        }
        return color;
    }
}

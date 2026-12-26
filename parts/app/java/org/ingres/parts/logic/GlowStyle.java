/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.HashMap;
import java.util.Map;

/**
 * Efek cahaya di tepi layar (tanpa Android): di sebelah tombol bahu saat ditekan, dan sebagai tab Game
 * Toolbox. Disimpan satu string {@code kunci=nilai;...}; kunci yang hilang memakai bawaan.
 */
public final class GlowStyle {
    public static final int LEFT = 0;
    public static final int TOP = 1;
    public static final int RIGHT = 2;
    public static final int BOTTOM = 3;

    /** Panjang cahaya; LENGTH_FULL = sepanjang cahaya di sebelah tombol bahu bawaan HP. */
    public static final int LENGTH_MIN = 80;
    public static final int LENGTH_FULL = 200;
    public static final int LENGTH_MAX = 260;
    /** Terang (persen). */
    public static final int ALPHA_MIN = 20;
    public static final int ALPHA_MAX = 100;
    /** Seberapa jauh cahaya tab Game Toolbox masuk ke layar (dp). */
    public static final int DEPTH_DP = 24;

    /**
     * Letak tombol bahu POCO F4 GT: titik tengahnya dalam permil tinggi layar (2400 px) dari atas saat
     * HP tegak. Dihitung dari ukuran layar, bukan dp, supaya tidak bergeser saat DPI diganti.
     */
    public static final int DEVICE_UPPER = 250;
    public static final int DEVICE_LOWER = 750;
    /** Panjang cahaya di sebelah tombol: 540 dari 2400 px; dalamnya 66 px. */
    private static final int DEVICE_LENGTH = 225;
    private static final double DEVICE_DEPTH = 27.5;

    public static final GlowStyle DEFAULT =
            new GlowStyle(true, true, BubbleEdgeStyle.COLORS[0], LENGTH_FULL, 100, true, DEVICE_UPPER, DEVICE_LOWER);

    /** Saat tombol bahu ditekan. */
    public final boolean trigger;
    /** Tab Game Toolbox bercahaya; mati = tab kecil seperti dulu. */
    public final boolean toolbox;
    /** RGB tanpa alfa. */
    public final int color;
    public final int length;
    public final int alpha;
    /** Terkunci di letak tombol bahu HP ini; mati = memakai upper dan lower. */
    public final boolean lock;
    /** Titik tengah tombol bahu atas dan bawah atur sendiri, permil dari atas saat HP tegak. */
    public final int upper;
    public final int lower;

    public GlowStyle(boolean trigger, boolean toolbox, int color, int length, int alpha, boolean lock,
            int upper, int lower) {
        this.trigger = trigger;
        this.toolbox = toolbox;
        this.color = color & 0xFFFFFF;
        this.length = BubbleEdgeStyle.clamp(length, LENGTH_MIN, LENGTH_MAX);
        this.alpha = BubbleEdgeStyle.clamp(alpha, ALPHA_MIN, ALPHA_MAX);
        this.lock = lock;
        this.upper = ToolboxPosition.clampPermille(upper);
        this.lower = ToolboxPosition.clampPermille(lower);
    }

    public GlowStyle withTrigger(boolean v) {
        return new GlowStyle(v, toolbox, color, length, alpha, lock, upper, lower);
    }

    public GlowStyle withToolbox(boolean v) {
        return new GlowStyle(trigger, v, color, length, alpha, lock, upper, lower);
    }

    public GlowStyle withColor(int v) {
        return new GlowStyle(trigger, toolbox, v, length, alpha, lock, upper, lower);
    }

    public GlowStyle withLength(int v) {
        return new GlowStyle(trigger, toolbox, color, v, alpha, lock, upper, lower);
    }

    public GlowStyle withAlpha(int v) {
        return new GlowStyle(trigger, toolbox, color, length, v, lock, upper, lower);
    }

    public GlowStyle withLock(boolean v) {
        return new GlowStyle(trigger, toolbox, color, length, alpha, v, upper, lower);
    }

    public GlowStyle withUpper(int v) {
        return new GlowStyle(trigger, toolbox, color, length, alpha, lock, v, lower);
    }

    public GlowStyle withLower(int v) {
        return new GlowStyle(trigger, toolbox, color, length, alpha, lock, upper, v);
    }

    /** Titik tengah tombol [key] (TriggerAction.KEY_UPPER / KEY_LOWER). */
    public int pos(int key) {
        if (key == TriggerAction.KEY_UPPER) return lock ? DEVICE_UPPER : upper;
        return lock ? DEVICE_LOWER : lower;
    }

    /** Tab Game Toolbox lebih pendek supaya tidak banyak menutupi game (dp). */
    public int toolboxLength() {
        return length * 3 / 5;
    }

    public String encode() {
        return "trig=" + (trigger ? 1 : 0) + ";tool=" + (toolbox ? 1 : 0) + ";rgb=" + String.format("%06X", color)
                + ";len=" + length + ";a=" + alpha + ";lock=" + (lock ? 1 : 0) + ";up=" + upper + ";low=" + lower;
    }

    public static GlowStyle decode(String s) {
        final GlowStyle d = DEFAULT;
        if (s == null || s.isEmpty()) return d;
        final Map<String, String> m = new HashMap<>();
        for (String part : s.split(";")) {
            final int eq = part.indexOf('=');
            if (eq > 0) m.put(part.substring(0, eq), part.substring(eq + 1));
        }
        return new GlowStyle(BubbleEdgeStyle.Style.number(m, "trig", d.trigger ? 1 : 0, 10) == 1,
                BubbleEdgeStyle.Style.number(m, "tool", d.toolbox ? 1 : 0, 10) == 1,
                BubbleEdgeStyle.Style.number(m, "rgb", d.color, 16), BubbleEdgeStyle.Style.number(m, "len", d.length, 10),
                BubbleEdgeStyle.Style.number(m, "a", d.alpha, 10),
                BubbleEdgeStyle.Style.number(m, "lock", d.lock ? 1 : 0, 10) == 1, BubbleEdgeStyle.Style.number(m, "up", d.upper, 10),
                BubbleEdgeStyle.Style.number(m, "low", d.lower, 10));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof GlowStyle && encode().equals(((GlowStyle) o).encode());
    }

    @Override
    public int hashCode() {
        return encode().hashCode();
    }

    /** Letak jendela cahaya di layar (px) dan tepi yang ditempelinya. */
    public static final class Place {
        public final int edge;
        public final int x;
        public final int y;
        public final int w;
        public final int h;

        Place(int edge, int x, int y, int w, int h) {
            this.edge = edge;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        @Override
        public String toString() {
            return edge + ":" + x + "," + y + " " + w + "x" + h;
        }
    }

    /**
     * Cahaya tombol [key] pada putaran sekarang. Lebar dan tinggi boleh tertukar: saat layar baru saja
     * diputar, ukuran dan putarannya tidak selalu berganti bersamaan.
     */
    public Place placeKey(int key, int rotation, int w, int h) {
        final int tall = Math.max(w, h);
        final int narrow = Math.min(w, h);
        final boolean upright = rotation % 2 == 0;
        return place(rotation, upright ? narrow : tall, upright ? tall : narrow, pos(key),
                (int) Math.round(tall * (double) DEVICE_LENGTH * length / (1000.0 * LENGTH_FULL)),
                (int) Math.round(tall * DEVICE_DEPTH / 1000.0));
    }

    /**
     * Tombol bahu ada di sisi kanan HP saat tegak. Saat layar diputar, sisi itu pindah: kanan, atas,
     * kiri, bawah untuk putaran 0, 90, 180, 270 derajat.
     *
     * @param rotation Surface.ROTATION_* (0..3)
     * @param screenW lebar layar pada putaran sekarang (px)
     * @param permille titik tengah tombol dari atas saat HP tegak
     */
    public static Place place(int rotation, int screenW, int screenH, int permille, int length, int depth) {
        final int side = rotation % 2 == 0 ? screenH : screenW;
        final int len = Math.min(length, side);
        final int center = (int) Math.round(side * ToolboxPosition.clampPermille(permille) / 1000.0);
        final int start = BubbleEdgeStyle.clamp(center - len / 2, 0, side - len);
        final int mirrored = side - start - len;
        switch (rotation) {
            case 1:
                return new Place(TOP, start, 0, len, depth);
            case 2:
                return new Place(LEFT, 0, mirrored, depth, len);
            case 3:
                return new Place(BOTTOM, mirrored, screenH - depth, len, depth);
            default:
                return new Place(RIGHT, screenW - depth, start, depth, len);
        }
    }
}

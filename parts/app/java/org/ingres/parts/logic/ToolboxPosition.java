/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Posisi tab Game Toolbox yang bisa digeser: menempel ke tepi kiri ("start") atau kanan ("end"),
 * dan tinggi disimpan sebagai permil (0..1000) dari ruang gerak (tinggi layar - tinggi tab),
 * supaya tetap pas saat layar diputar (potret/lanskap).
 */
public final class ToolboxPosition {
    public static final String START = "start";
    public static final String END = "end";
    /** Sepertiga dari atas, sama dengan posisi lama sebelum tab bisa digeser. */
    public static final int DEFAULT_PERMILLE = 333;

    private ToolboxPosition() {}

    public static String normalizeSide(String side) {
        return START.equals(side) ? START : END;
    }

    public static int clampPermille(int p) {
        return Math.max(0, Math.min(1000, p));
    }

    /** Tepi terdekat dari titik tengah tab saat dilepas. */
    public static String sideFor(int centerX, int screenW) {
        return centerX < screenW / 2 ? START : END;
    }

    /** y (px dari atas layar) -> permil. */
    public static int toPermille(int y, int screenH, int viewH) {
        int range = screenH - viewH;
        if (range <= 0) return 0;
        return clampPermille((int) Math.round(y * 1000.0 / range));
    }

    /** permil -> y (px dari atas layar), selalu di dalam layar. */
    public static int toY(int permille, int screenH, int viewH) {
        int range = Math.max(0, screenH - viewH);
        return (int) Math.round(range * clampPermille(permille) / 1000.0);
    }

    /** Jari sudah bergeser melewati batas sentuh: dianggap menggeser, bukan mengetuk. */
    public static boolean isDrag(float dx, float dy, int slop) {
        return dx * dx + dy * dy > (float) slop * slop;
    }
}

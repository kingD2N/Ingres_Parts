/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Posisi overlay FPS yang bisa digeser bebas. x dan y disimpan sebagai permil (0..1000) dari
 * ruang gerak (lebar/tinggi layar - ukuran overlay), supaya tetap di dalam layar saat layar
 * diputar (potret/lanskap). UNSET = belum pernah digeser: posisi bawaan di pojok kiri atas.
 */
public final class OverlayPosition {
    public static final int UNSET = -1;

    private OverlayPosition() {}

    /** Nilai negatif = UNSET, lebih dari 1000 dijepit. */
    public static int normalize(int permille) {
        return permille < 0 ? UNSET : Math.min(1000, permille);
    }

    public static boolean isSet(int x, int y) {
        return x >= 0 && y >= 0;
    }

    /** px (dari kiri/atas layar) -> permil. */
    public static int toPermille(int px, int screen, int view) {
        return ToolboxPosition.toPermille(px, screen, view);
    }

    /** permil -> px (dari kiri/atas layar), selalu di dalam layar. */
    public static int toPx(int permille, int screen, int view) {
        return ToolboxPosition.toY(permille, screen, view);
    }

    /** Posisi selama digeser, dijepit supaya overlay tidak keluar layar. */
    public static int clampPx(int px, int screen, int view) {
        return Math.max(0, Math.min(Math.max(0, screen - view), px));
    }

    /** Jari sudah bergeser melewati batas sentuh: dianggap menggeser, bukan mengetuk. */
    public static boolean isDrag(float dx, float dy, int slop) {
        return ToolboxPosition.isDrag(dx, dy, slop);
    }
}

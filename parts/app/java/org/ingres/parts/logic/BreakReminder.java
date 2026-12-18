/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Pengingat istirahat: setiap sekian menit main game (sesi game yang sama, dihitung sejak game
 * dibuka; layar mati = sesi selesai) muncul banner kecil berisi lama main, suhu, dan baterai.
 */
public final class BreakReminder {
    /** Pilihan selang (menit); 0 = mati. */
    public static final int[] OPTIONS = {0, 30, 45, 60, 90, 120};

    private BreakReminder() {}

    public static int normalize(int minutes) {
        for (int m : OPTIONS) {
            if (m == minutes) return m;
        }
        return 0;
    }

    /**
     * Jeda (ms) sampai pengingat berikutnya untuk sesi yang mulai di {@code startMs}; -1 bila
     * pengingat mati. Pengingat jatuh tepat di kelipatan selang sejak sesi mulai.
     */
    public static long delayMs(long startMs, long nowMs, int minutes) {
        if (normalize(minutes) == 0) return -1;
        long every = minutes * 60_000L;
        long played = Math.max(0, nowMs - startMs);
        long next = (played / every + 1) * every;
        return next - played;
    }

    /** Lama main dalam jam dan menit: {jam, menit}. */
    public static int[] hoursMinutes(long playedMs) {
        long min = Math.max(0, playedMs) / 60_000L;
        return new int[] {(int) (min / 60), (int) (min % 60)};
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Aturan hemat daya saat layar mati (tanpa Android):
 * - Lokasi & Bluetooth dimatikan setelah layar mati sekian menit, dinyalakan lagi saat layar
 *   menyala. Bluetooth tidak dimatikan selama ada perangkat tersambung (earphone, jam tangan).
 * - Rapikan RAM: bila memori tersedia rendah setelah layar mati, Android diminta menjalankan
 *   perawatan memorinya sendiri (memadatkan memori aplikasi), paling sering sekali tiap COOLDOWN_MS.
 */
public final class IdleRules {
    /** Pilihan jeda (menit) sebelum lokasi & Bluetooth dimatikan. */
    public static final int[] RADIO_DELAYS = {15, 30, 60};
    public static final int DEFAULT_RADIO_DELAY = 30;

    /** Rapikan RAM dicek setelah layar mati selama ini. */
    public static final long RAM_DELAY_MS = 10 * 60_000L;
    public static final long RAM_COOLDOWN_MS = 2 * 3_600_000L;
    /** Memori tersedia di bawah persen ini dianggap rendah. */
    public static final int RAM_LOW_PERCENT = 20;

    private IdleRules() {}

    public static int normalizeRadioDelay(int minutes) {
        for (int d : RADIO_DELAYS) if (d == minutes) return d;
        return DEFAULT_RADIO_DELAY;
    }

    /**
     * @param lowMemory tanda lowMemory dari ActivityManager.MemoryInfo
     * @param lastAt waktu dinding (ms) terakhir dirapikan, 0 = belum pernah
     */
    public static boolean shouldTidyRam(long availBytes, long totalBytes, boolean lowMemory, long lastAt, long now) {
        if (lastAt > 0 && now >= lastAt && now - lastAt < RAM_COOLDOWN_MS) return false;
        if (lowMemory) return true;
        if (availBytes < 0 || totalBytes <= 0) return false;
        return availBytes * 100 < totalBytes * RAM_LOW_PERCENT;
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Peringatan suhu baterai: sekali saat baterai mencapai batas, lalu baru boleh lagi setelah turun
 * {@link #REARM_GAP} derajat di bawah batas (tidak mengulang notifikasi selama tetap panas).
 */
public final class TempWarning {
    public static final int MIN_C = 40;
    public static final int MAX_C = 50;
    public static final int DEFAULT_C = 45;
    public static final int REARM_GAP = 3;

    private boolean warned;

    public static int clamp(int c) {
        return Math.max(MIN_C, Math.min(MAX_C, c));
    }

    /**
     * @param tempC suhu baterai (derajat C), NaN = tidak terbaca
     * @return true = kirim peringatan sekarang
     */
    public boolean update(boolean enabled, float tempC, int thresholdC) {
        if (!enabled) {
            warned = false;
            return false;
        }
        if (Float.isNaN(tempC)) return false;
        int t = clamp(thresholdC);
        if (warned) {
            if (tempC <= t - REARM_GAP) warned = false;
            return false;
        }
        if (tempC >= t) {
            warned = true;
            return true;
        }
        return false;
    }
}

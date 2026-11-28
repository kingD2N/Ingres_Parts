/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Bypass saat baterai panas: selama dicas dan baterai mencapai batas suhu, HP memakai daya charger
 * dan baterai istirahat (bypass, dijaga BypassGuard). Cas biasa lagi setelah baterai turun
 * {@link #COOL_GAP} derajat, paling cepat {@link #MIN_HOLD_MS} setelah mulai, supaya tidak
 * bolak-balik di sekitar batas.
 */
public final class HotBypass {
    public static final int MIN_C = 38;
    public static final int MAX_C = 46;
    public static final int DEFAULT_C = 42;
    public static final int COOL_GAP = 3;
    public static final long MIN_HOLD_MS = 120_000L;

    private boolean hot;
    private long since;

    public static int clamp(int c) {
        return Math.max(MIN_C, Math.min(MAX_C, c));
    }

    /**
     * @param tempC suhu baterai (derajat C), NaN = tidak terbaca (keadaan dipertahankan)
     * @return bypass karena panas berlaku sekarang
     */
    public boolean update(boolean enabled, boolean plugged, float tempC, int thresholdC, long now) {
        if (!enabled || !plugged) {
            hot = false;
            return false;
        }
        if (Float.isNaN(tempC)) return hot;
        int t = clamp(thresholdC);
        if (!hot) {
            if (tempC >= t) {
                hot = true;
                since = now;
            }
        } else if (tempC <= t - COOL_GAP && now - since >= MIN_HOLD_MS) {
            hot = false;
        }
        return hot;
    }

    public boolean active() {
        return hot;
    }
}

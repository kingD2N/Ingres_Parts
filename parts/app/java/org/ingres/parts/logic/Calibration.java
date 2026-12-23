/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Kalibrasi baterai terpandu (tanpa Android): cas sampai 100% lalu biarkan tetap dicas sebentar,
 * pakai sampai baterai rendah, lalu cas lagi sampai 100% tanpa dicabut. Tujuannya pengukur baterai
 * (fuel gauge) mempelajari ulang batas penuh dan kosong, supaya persen baterai akurat lagi
 * (mis. setelah ganti ROM).
 *
 * Selama kalibrasi batas cas dan bypass ditunda (baterai harus bisa sampai 100%); cas dingin,
 * batas daya, dan bypass baterai panas tetap berlaku demi keamanan. Kalibrasi berhenti sendiri bila
 * tidak selesai dalam MAX_MS supaya batas cas tidak tertunda selamanya.
 */
public final class Calibration {
    public static final int OFF = 0;
    /** Tahap 1: cas sampai 100% lalu tetap dicas HOLD_MS. */
    public static final int CHARGE_FULL = 1;
    /** Tahap 2: pakai sampai LOW_LEVEL% atau kurang. */
    public static final int DRAIN = 2;
    /** Tahap 3: cas sampai 100% tanpa dicabut, lalu tetap dicas HOLD_MS. */
    public static final int RECHARGE = 3;

    public static final int LOW_LEVEL = 5;
    public static final long HOLD_MS = 30 * 60_000L;
    public static final long MAX_MS = 4 * 24 * 3_600_000L;

    public static final int EV_NONE = 0;
    /** Pindah ke tahap berikutnya. */
    public static final int EV_NEXT = 1;
    public static final int EV_DONE = 2;
    /** Dihentikan karena terlalu lama. */
    public static final int EV_EXPIRED = 3;

    private Calibration() {}

    public static final class State {
        public final int stage;
        /** Waktu dinding (ms) kalibrasi dimulai. */
        public final long startedAt;
        /** Waktu dinding (ms) baterai mencapai 100% sambil dicas di tahap ini, 0 = belum. */
        public final long fullSince;

        public State(int stage, long startedAt, long fullSince) {
            this.stage = normalizeStage(stage);
            this.startedAt = startedAt;
            this.fullSince = this.stage == OFF ? 0 : fullSince;
        }
    }

    public static final class Step {
        public final State state;
        public final int event;

        Step(State state, int event) {
            this.state = state;
            this.event = event;
        }
    }

    public static int normalizeStage(int stage) {
        return stage == CHARGE_FULL || stage == DRAIN || stage == RECHARGE ? stage : OFF;
    }

    public static boolean active(int stage) {
        return normalizeStage(stage) != OFF;
    }

    public static State start(long now) {
        return new State(CHARGE_FULL, now, 0);
    }

    /**
     * @param level persen baterai, negatif = tidak diketahui
     * @param now waktu dinding (ms)
     */
    public static Step step(State s, int level, boolean plugged, long now) {
        if (s.stage == OFF) return new Step(s, EV_NONE);
        if (now - s.startedAt > MAX_MS) return new Step(new State(OFF, 0, 0), EV_EXPIRED);
        if (level < 0) return new Step(s, EV_NONE);
        switch (s.stage) {
            case CHARGE_FULL:
            case RECHARGE: {
                if (!plugged || level < 100) {
                    return new Step(new State(s.stage, s.startedAt, 0), EV_NONE);
                }
                // Jam mundur (diubah pengguna): hitung ulang dari sekarang.
                if (s.fullSince <= 0 || now < s.fullSince) return new Step(new State(s.stage, s.startedAt, now), EV_NONE);
                if (now - s.fullSince < HOLD_MS) return new Step(s, EV_NONE);
                if (s.stage == RECHARGE) return new Step(new State(OFF, 0, 0), EV_DONE);
                return new Step(new State(DRAIN, s.startedAt, 0), EV_NEXT);
            }
            case DRAIN:
                if (level <= LOW_LEVEL) return new Step(new State(RECHARGE, s.startedAt, 0), EV_NEXT);
                return new Step(s, EV_NONE);
            default:
                return new Step(s, EV_NONE);
        }
    }

    /** Sisa waktu tahan (ms) di tahap cas, -1 bila tidak sedang menahan di 100%. */
    public static long holdLeftMs(State s, long now) {
        if ((s.stage != CHARGE_FULL && s.stage != RECHARGE) || s.fullSince <= 0) return -1;
        return Math.max(0, HOLD_MS - (now - s.fullSince));
    }
}

/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Penjaga bypass charging: memastikan bypass benar-benar berjalan, bukan hanya diminta.
 *
 * <p>Di ingres bypass = arus cas baterai (FCC) 0 lewat battery/constant_charge_current: input
 * charger tetap menyala, HP memakai daya charger, baterai diam. Setelah FCC 0 ditulis, arus baterai
 * diukur tiap {@link #CHECK_TICK_MS} selama memeriksa, lalu tiap {@link #TICK_MS}:
 *
 * <ul>
 *   <li>MEMERIKSA: dua sampel berturut-turut dengan arus baterai di dalam ±{@link #IDLE_MA} = AKTIF.
 *       Baterai masih terisi = FCC 0 langsung ditulis ulang, sampai {@link #CHECK_REWRITES} kali
 *       (uji Lunaris 23/12/2026: saat charge pump PD PPS 17 V sedang mengisi, tulisan FCC 0 pertama
 *       diabaikan, tulisan kedua sedetik kemudian membuat baterai diam). Masih terisi
 *       {@link #CHECK_MS} setelah tulisan terakhir = TIDAK_BERPENGARUH (cas biasa dipakai lagi).
 *   <li>AKTIF: baterai terisi lagi dua sampel berturut-turut (firmware/thermal ROM mengembalikan
 *       arusnya) = FCC 0 ditulis ulang.
 *   <li>Baterai terpakai lebih dari {@link #DRAIN_MA} selama {@link #WEAK_CONFIRM} sampel = charger
 *       kurang kuat untuk menghidupi HP: CHARGER_LEMAH, cas biasa dipakai lagi supaya baterai tidak
 *       terkuras di charger.
 *   <li>Baterai {@link #LOW_LEVEL}% atau kurang: BATERAI_RENDAH, dicas biasa sampai
 *       {@link #RESUME_LEVEL}%.
 * </ul>
 *
 * TIDAK_BERPENGARUH dan CHARGER_LEMAH bertahan sampai charger dicabut atau bypass tidak diminta lagi.
 * Arus positif = mengisi baterai (lihat BatteryInfo.signedMa).
 */
public final class BypassGuard {
    public static final int OFF = 0;
    public static final int CHECKING = 1;
    public static final int ACTIVE = 2;
    public static final int NO_EFFECT = 3;
    public static final int WEAK_CHARGER = 4;
    public static final int LOW_BATTERY = 5;

    /** Arus baterai dalam rentang ini (mA) = baterai diam. */
    public static final int IDLE_MA = 150;
    /** Lebih rendah dari ini (mA) = baterai ikut terpakai. */
    public static final int DRAIN_MA = -300;
    public static final int LOW_LEVEL = 15;
    public static final int RESUME_LEVEL = 20;
    public static final long TICK_MS = 5_000L;
    /** Jarak sampel selama memeriksa: tulis ulang FCC 0 cepat bila diabaikan. */
    public static final long CHECK_TICK_MS = 2_000L;
    /** Batas tulis ulang FCC 0 selama memeriksa. */
    public static final int CHECK_REWRITES = 3;
    /** Batas waktu pemeriksaan sebelum FCC 0 ditulis ulang / dinyatakan tidak berpengaruh. */
    public static final long CHECK_MS = 15_000L;
    /** Sampel berturut-turut untuk memastikan diam / terisi lagi. */
    public static final int CONFIRM = 2;
    /** Sampel berturut-turut baterai terpakai sebelum charger dianggap lemah (sekitar 30 detik). */
    public static final int WEAK_CONFIRM = 6;

    private int state = OFF;
    private boolean low;
    private long since;
    private int idleHits;
    private int chargeHits;
    private int drainHits;
    private int lastMa = BatteryInfo.UNKNOWN;
    private int rewrites;

    /**
     * Keadaan berubah: setelan, game, charger, atau level baterai. Tidak mengambil sampel arus.
     *
     * @param wanted bypass diminta (sakelar menyala dan, bila dipilih, sedang main game)
     * @param level persen baterai, negatif = belum diketahui
     * @return FCC 0 dipakai sekarang
     */
    public boolean update(boolean wanted, boolean plugged, int level, long now) {
        if (!wanted || !plugged) {
            state = OFF;
            low = false;
            lastMa = BatteryInfo.UNKNOWN;
            return false;
        }
        if (level >= 0) {
            if (level <= LOW_LEVEL) low = true;
            else if (level >= RESUME_LEVEL) low = false;
        }
        if (low) {
            state = LOW_BATTERY;
            return false;
        }
        if (state == NO_EFFECT || state == WEAK_CHARGER) return false;
        if (state == OFF || state == LOW_BATTERY) {
            state = CHECKING;
            since = now;
            idleHits = 0;
            chargeHits = 0;
            drainHits = 0;
            rewrites = 0;
        }
        return true;
    }

    /**
     * Sampel arus baterai, tiap {@link #TICK_MS} selama {@link #bypassing()}.
     *
     * @param currentMa arus baterai (mA, positif = mengisi), BatteryInfo.UNKNOWN bila tidak terbaca
     * @return true = tulis ulang FCC 0 sekarang (walau nilainya sama)
     */
    public boolean sample(int currentMa, long now) {
        if (!bypassing()) return false;
        lastMa = currentMa;
        if (currentMa == BatteryInfo.UNKNOWN) {
            // Tidak bisa diukur: anggap berjalan setelah batas waktu, tanpa bisa memastikan.
            if (state == CHECKING && now - since >= CHECK_MS) state = ACTIVE;
            return false;
        }
        if (currentMa < DRAIN_MA) {
            if (++drainHits >= WEAK_CONFIRM) {
                state = WEAK_CHARGER;
                return false;
            }
        } else {
            drainHits = 0;
        }
        if (currentMa > IDLE_MA) {
            chargeHits++;
            idleHits = 0;
        } else {
            chargeHits = 0;
            if (currentMa >= -IDLE_MA) idleHits++;
            else idleHits = 0;
        }

        if (state == CHECKING) {
            if (idleHits >= CONFIRM) {
                state = ACTIVE;
            } else if (chargeHits > 0 && rewrites < CHECK_REWRITES) {
                // FCC 0 diabaikan (charge pump masih mengisi): tulis ulang sekarang.
                chargeHits = 0;
                since = now;
                rewrites++;
                return true;
            } else if (now - since >= CHECK_MS) {
                if (chargeHits > 0) {
                    state = NO_EFFECT;
                } else {
                    // Diam bergantian dengan sedikit terpakai (beban game naik turun): berjalan.
                    state = ACTIVE;
                }
            }
            return false;
        }
        // AKTIF: baterai terisi lagi = ada yang mengembalikan arus cas.
        if (chargeHits >= CONFIRM) {
            chargeHits = 0;
            rewrites++;
            return true;
        }
        return false;
    }

    /** Jarak ke sampel berikutnya. */
    public long tickMs() {
        return state == CHECKING ? CHECK_TICK_MS : TICK_MS;
    }

    /** FCC 0 sedang dipakai (diperiksa atau sudah berjalan). */
    public boolean bypassing() {
        return state == CHECKING || state == ACTIVE;
    }

    public int state() {
        return state;
    }

    /** Arus baterai sampel terakhir (mA), BatteryInfo.UNKNOWN bila belum ada. */
    public int lastMa() {
        return lastMa;
    }

    /** Berapa kali FCC 0 ditulis ulang sejak bypass terakhir dimulai. */
    public int rewrites() {
        return rewrites;
    }

    public static String name(int state) {
        switch (state) {
            case CHECKING: return "checking";
            case ACTIVE: return "active";
            case NO_EFFECT: return "no-effect";
            case WEAK_CHARGER: return "weak-charger";
            case LOW_BATTERY: return "low-battery";
            default: return "off";
        }
    }
}

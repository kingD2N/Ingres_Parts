/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Pembersih cache aplikasi (Alat): jadwal otomatis dan pemilihan aplikasi yang dibersihkan.
 * Pembersihan otomatis lewat JobScheduler hanya saat HP diam (layar mati cukup lama), sedang dicas,
 * dan baterai tidak lemah, lalu berhenti begitu HP dipakai lagi; jadi tidak mengganggu pemakaian
 * atau game. Aplikasi yang sedang dipakai (terlihat, musik, panggilan, layanan latar depan) selalu
 * dilewati, kecuali dipilih sendiri satu per satu dari daftar.
 */
public final class CacheClean {
    public static final String OFF = "off";
    public static final String DAILY = "daily";
    public static final String WEEKLY = "weekly";
    public static final String[] SCHEDULES = {OFF, DAILY, WEEKLY};

    public static final long DAY_MS = 24L * 60 * 60 * 1000;

    /** Cache lebih kecil dari ini tidak dibersihkan otomatis (tidak sepadan dengan kerjanya). */
    public static final long AUTO_MIN_BYTES = 1L << 20;

    /** Daftar di layar: cache lebih kecil dari ini tidak ditampilkan. */
    public static final long LIST_MIN_BYTES = 64L << 10;

    private CacheClean() {}

    public static String normalize(String s) {
        for (String k : SCHEDULES) {
            if (k.equals(s)) return k;
        }
        return OFF;
    }

    /** Jarak job berkala (ms), 0 = jadwal mati. */
    public static long intervalMs(String s) {
        switch (normalize(s)) {
            case DAILY:
                return DAY_MS;
            case WEEKLY:
                return 7 * DAY_MS;
            default:
                return 0;
        }
    }

    /**
     * Kelonggaran job (ms): JobScheduler boleh menjalankannya di paruh akhir periode, kapan saja
     * syaratnya (diam + dicas) terpenuhi, biasanya malam hari saat HP dicas.
     */
    public static long flexMs(String s) {
        return intervalMs(s) / 2;
    }

    /**
     * @param cacheBytes ukuran cache aplikasi
     * @param inUse aplikasi sedang dipakai (terlihat atau terasa: musik, panggilan, layanan latar depan)
     * @param auto pembersihan otomatis terjadwal (cache kecil dilewati)
     */
    public static boolean shouldClean(long cacheBytes, boolean inUse, boolean auto) {
        if (inUse || cacheBytes <= 0) return false;
        return !auto || cacheBytes >= AUTO_MIN_BYTES;
    }
}

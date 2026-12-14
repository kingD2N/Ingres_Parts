/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Laporan sesi game: satu sesi = satu game dari dibuka sampai ditutup. Keluar sebentar (mis. balas
 * chat) lalu kembali ke game yang sama dalam {@link #GRACE_MS} tetap satu sesi; waktu di luar game
 * tidak dihitung. Sampel diambil tiap {@link #SAMPLE_MS} selama game di depan.
 *
 * <p>Tidak thread-safe: panggil dari satu thread saja.
 */
public final class GameSession {
    /** Kembali ke game yang sama dalam waktu ini = sesi yang sama. */
    public static final long GRACE_MS = 60_000L;
    /** Sesi lebih pendek dari ini tidak dilaporkan. */
    public static final long MIN_REPORT_MS = 2 * 60_000L;
    /** Laju baterai per jam hanya ditampilkan untuk sesi minimal sepanjang ini. */
    public static final long MIN_RATE_MS = 10 * 60_000L;
    public static final long SAMPLE_MS = 2_000L;
    /** 6 jam sampel; lewat dari itu sampel FPS tidak ditambah lagi (rata-rata tetap dihitung). */
    public static final int MAX_SAMPLES = 10_800;
    /** FPS di bawah ini = tidak ada frame (layar diam/mati), tidak dihitung. */
    public static final float MIN_FPS = 1f;
    /** Laporan yang disimpan. */
    public static final int KEEP = 10;
    public static final int NO_PING = -1;

    private final String pkg;
    private long activeMs;
    private long resumedAt;
    private long pausedAt;
    private boolean running;
    private String profile;

    private float[] fps = new float[256];
    private int fpsCount;
    private double fpsSum;
    private long fpsTotal;
    private float fpsMax = Float.NaN;
    private float cpuMax = Float.NaN;
    private float batMax = Float.NaN;
    private long pingSum;
    private int pingCount;
    private int startLevel = -1;
    private int endLevel = -1;
    private boolean charged;

    /** Sesi mulai berjalan pada {@code now} (jam monoton, ms). */
    public GameSession(String pkg, long now, String profile) {
        this.pkg = pkg;
        this.profile = profile;
        this.resumedAt = now;
        this.running = true;
    }

    public String pkg() {
        return pkg;
    }

    public boolean isRunning() {
        return running;
    }

    public void pause(long now) {
        if (!running) return;
        activeMs += Math.max(0L, now - resumedAt);
        pausedAt = now;
        running = false;
    }

    /** Masih sesi yang sama: sedang berjalan, atau dijeda belum lewat {@link #GRACE_MS}. */
    public boolean canResume(long now) {
        return running || now - pausedAt <= GRACE_MS;
    }

    public void resume(long now) {
        if (running) return;
        resumedAt = now;
        running = true;
    }

    /** Lama main (tanpa waktu di luar game). */
    public long activeMs(long now) {
        return activeMs + (running ? Math.max(0L, now - resumedAt) : 0L);
    }

    /** Profil thermal yang berlaku (yang terakhir dicatat). */
    public void setProfile(String key) {
        if (key != null) profile = key;
    }

    /** Level baterai (persen) selama game di depan; dicas sekali saja = persen terpakai tidak dihitung. */
    public void battery(int level, boolean plugged) {
        if (!running) return;
        if (plugged) charged = true;
        if (level < 0 || level > 100) return;
        if (startLevel < 0) startLevel = level;
        endLevel = level;
    }

    /**
     * Satu sampel. NaN = tidak terbaca; ping {@link #NO_PING} = tidak diukur. Diabaikan saat sesi
     * dijeda (di luar game).
     */
    public void sample(float fpsNow, float cpu, float bat, int pingMs) {
        if (!running) return;
        if (!Float.isNaN(fpsNow) && fpsNow >= MIN_FPS) {
            fpsSum += fpsNow;
            fpsTotal++;
            if (Float.isNaN(fpsMax) || fpsNow > fpsMax) fpsMax = fpsNow;
            if (fpsCount < MAX_SAMPLES) {
                if (fpsCount == fps.length) fps = Arrays.copyOf(fps, Math.min(MAX_SAMPLES, fps.length * 2));
                fps[fpsCount++] = fpsNow;
            }
        }
        cpuMax = max(cpuMax, cpu);
        batMax = max(batMax, bat);
        if (pingMs >= 0) {
            pingSum += pingMs;
            pingCount++;
        }
    }

    private static float max(float cur, float v) {
        if (Float.isNaN(v) || v <= -40f || v >= 150f) return cur;
        return Float.isNaN(cur) || v > cur ? v : cur;
    }

    /** Tutup sesi dan buat ringkasannya. {@code wallNow} = jam dinding (untuk daftar laporan). */
    public Summary finish(long now, long wallNow) {
        pause(now);
        float avg = fpsTotal == 0 ? Float.NaN : (float) (fpsSum / fpsTotal);
        int ping = pingCount == 0 ? NO_PING : (int) Math.round((double) pingSum / pingCount);
        return new Summary(
                pkg, wallNow, activeMs, avg, lowPercent(fps, fpsCount, 0.01f), fpsMax, cpuMax, batMax,
                startLevel, endLevel, charged, ping, profile);
    }

    /**
     * Rata-rata {@code pct} sampel terendah (minimal satu sampel), mis. 0.01 = "1% terendah".
     * NaN bila tidak ada sampel.
     */
    public static float lowPercent(float[] values, int count, float pct) {
        if (values == null || count <= 0) return Float.NaN;
        int n = Math.min(count, values.length);
        float[] sorted = Arrays.copyOf(values, n);
        Arrays.sort(sorted);
        int k = Math.max(1, (int) Math.ceil(n * pct));
        double sum = 0;
        for (int i = 0; i < k; i++) sum += sorted[i];
        return (float) (sum / k);
    }

    /** Ringkasan satu sesi; satu baris per laporan saat disimpan. */
    public static final class Summary {
        public final String pkg;
        /** Jam dinding (ms) saat sesi selesai. */
        public final long endedAt;
        public final long durationMs;
        public final float avgFps;
        public final float lowFps;
        public final float maxFps;
        public final float cpuMax;
        public final float batMax;
        public final int startLevel;
        public final int endLevel;
        public final boolean charged;
        /** Ping rata-rata (ms), {@link #NO_PING} = tidak diukur. */
        public final int pingMs;
        /** Kunci profil thermal (ThermalProfile), bisa null. */
        public final String profile;

        public Summary(
                String pkg, long endedAt, long durationMs, float avgFps, float lowFps, float maxFps,
                float cpuMax, float batMax, int startLevel, int endLevel, boolean charged, int pingMs,
                String profile) {
            this.pkg = pkg;
            this.endedAt = endedAt;
            this.durationMs = durationMs;
            this.avgFps = avgFps;
            this.lowFps = lowFps;
            this.maxFps = maxFps;
            this.cpuMax = cpuMax;
            this.batMax = batMax;
            this.startLevel = startLevel;
            this.endLevel = endLevel;
            this.charged = charged;
            this.pingMs = pingMs;
            this.profile = profile;
        }

        /** Persen baterai terpakai, -1 bila sempat dicas atau level tidak terbaca. */
        public int batteryUsed() {
            if (charged || startLevel < 0 || endLevel < 0) return -1;
            return Math.max(0, startLevel - endLevel);
        }

        /** Persen per jam, NaN bila sesi terlalu singkat atau persen terpakai tidak diketahui. */
        public double perHour() {
            int used = batteryUsed();
            if (used < 0 || durationMs < MIN_RATE_MS) return Double.NaN;
            return used * 3_600_000.0 / durationMs;
        }

        /** Layak dilaporkan: cukup lama. */
        public boolean worthReporting() {
            return durationMs >= MIN_REPORT_MS && GameList.isValidPackage(pkg);
        }

        public String encode() {
            return pkg + ',' + endedAt + ',' + durationMs + ',' + f(avgFps) + ',' + f(lowFps) + ',' + f(maxFps)
                    + ',' + f(cpuMax) + ',' + f(batMax) + ',' + startLevel + ',' + endLevel + ',' + (charged ? 1 : 0)
                    + ',' + pingMs + ',' + (profile == null ? "" : profile);
        }

        private static String f(float v) {
            return Float.isNaN(v) ? "-" : String.format(Locale.ROOT, "%.1f", v);
        }

        private static float pf(String s) {
            return "-".equals(s) ? Float.NaN : Float.parseFloat(s);
        }

        /** null bila baris rusak. */
        public static Summary decode(String line) {
            if (line == null) return null;
            String[] p = line.trim().split(",", -1);
            if (p.length != 13 || !GameList.isValidPackage(p[0])) return null;
            try {
                return new Summary(
                        p[0], Long.parseLong(p[1]), Long.parseLong(p[2]), pf(p[3]), pf(p[4]), pf(p[5]), pf(p[6]),
                        pf(p[7]), Integer.parseInt(p[8]), Integer.parseInt(p[9]), "1".equals(p[10]),
                        Integer.parseInt(p[11]), p[12].isEmpty() ? null : p[12]);
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    /** Laporan tersimpan (satu per baris, terbaru dulu). */
    public static List<Summary> decodeList(String text) {
        List<Summary> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            if (line.trim().isEmpty()) continue;
            Summary s = Summary.decode(line);
            if (s != null) out.add(s);
        }
        return out;
    }

    /** Tambah laporan terbaru di depan, simpan paling banyak {@link #KEEP}. */
    public static String prepend(String text, Summary s) {
        List<Summary> list = decodeList(text);
        list.add(0, s);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < list.size() && i < KEEP; i++) {
            if (i > 0) b.append('\n');
            b.append(list.get(i).encode());
        }
        return b.toString();
    }
}

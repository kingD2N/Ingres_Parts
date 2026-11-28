/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Boros saat layar mati: satu sesi = dari layar mati sampai menyala lagi, tanpa dicas. Pelaku =
 * selisih daya terpakai per UID (BatteryUsageStats, mAh) antara saat layar mati dan menyala.
 *
 * <p>Satu baris per sesi: {@code offAt,onAt,levelOff,levelOn;uid:mAh|uid:mAh}.
 */
public final class DrainReport {
    /** Sesi lebih pendek dari ini tidak dicatat (layar dimatikan sebentar). */
    public static final long MIN_SESSION_MS = 30 * 60_000L;
    /** Peringatan hanya untuk sesi minimal sejam dengan turun minimal 3%. */
    public static final long ALERT_MIN_MS = 60 * 60_000L;
    public static final int ALERT_MIN_DROP = 3;
    /** Lebih dari ini persen per jam saat layar mati = boros. */
    public static final double ALERT_PER_HOUR = 2.0;
    /** Pelaku di bawah ini (mAh) tidak disebut. */
    public static final double MIN_MAH = 1.0;
    public static final int TOP = 3;
    public static final int KEEP = 20;

    private DrainReport() {}

    public static final class Entry {
        public final int uid;
        public final double mah;

        public Entry(int uid, double mah) {
            this.uid = uid;
            this.mah = mah;
        }
    }

    public static final class Session {
        public final long offAt;
        public final long onAt;
        public final int levelOff;
        public final int levelOn;
        public final List<Entry> top;

        public Session(long offAt, long onAt, int levelOff, int levelOn, List<Entry> top) {
            this.offAt = offAt;
            this.onAt = onAt;
            this.levelOff = levelOff;
            this.levelOn = levelOn;
            this.top = top == null ? Collections.<Entry>emptyList() : top;
        }

        public long durationMs() {
            return Math.max(0L, onAt - offAt);
        }

        public int drop() {
            return Math.max(0, levelOff - levelOn);
        }

        /** Persen per jam, NaN bila terlalu singkat. */
        public double perHour() {
            long d = durationMs();
            if (d <= 0) return Double.NaN;
            return drop() * 3_600_000.0 / d;
        }

        public String encode() {
            StringBuilder b = new StringBuilder();
            b.append(offAt).append(',').append(onAt).append(',').append(levelOff).append(',').append(levelOn).append(';');
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) b.append('|');
                Entry e = top.get(i);
                b.append(e.uid).append(':').append(Math.round(e.mah * 10) / 10.0);
            }
            return b.toString();
        }

        /** null bila baris rusak. */
        public static Session decode(String line) {
            if (line == null) return null;
            try {
                int semi = line.indexOf(';');
                String head = semi < 0 ? line : line.substring(0, semi);
                String[] h = head.split(",");
                if (h.length != 4) return null;
                List<Entry> top = new ArrayList<>();
                if (semi >= 0 && semi + 1 < line.length()) {
                    for (String p : line.substring(semi + 1).split("\\|")) {
                        int c = p.indexOf(':');
                        if (c <= 0) continue;
                        top.add(new Entry(Integer.parseInt(p.substring(0, c)), Double.parseDouble(p.substring(c + 1))));
                    }
                }
                return new Session(
                        Long.parseLong(h[0]), Long.parseLong(h[1]), Integer.parseInt(h[2]), Integer.parseInt(h[3]), top);
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    /** Sesi layak dicatat: cukup lama, level terbaca, tidak naik (tidak dicas). */
    public static boolean worthKeeping(Session s) {
        return s.durationMs() >= MIN_SESSION_MS && s.levelOff >= 0 && s.levelOn >= 0 && s.levelOn <= s.levelOff;
    }

    public static boolean shouldAlert(Session s) {
        return s.durationMs() >= ALERT_MIN_MS && s.drop() >= ALERT_MIN_DROP && s.perHour() >= ALERT_PER_HOUR;
    }

    /** Pelaku terbesar: selisih mAh per UID (setelah - sebelum), terbesar dulu. */
    public static List<Entry> top(Map<Integer, Double> before, Map<Integer, Double> after, int n) {
        List<Entry> out = new ArrayList<>();
        if (before == null || after == null) return out;
        for (Map.Entry<Integer, Double> e : after.entrySet()) {
            Double b = before.get(e.getKey());
            double d = e.getValue() - (b == null ? 0.0 : b);
            if (d >= MIN_MAH) out.add(new Entry(e.getKey(), d));
        }
        Collections.sort(out, (a, b) -> Double.compare(b.mah, a.mah));
        return out.size() > n ? new ArrayList<>(out.subList(0, n)) : out;
    }

    /** Daftar tersimpan (satu sesi per baris, terbaru dulu). */
    public static List<Session> decodeList(String text) {
        List<Session> out = new ArrayList<>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            Session s = decodeLine(line.trim());
            if (s != null) out.add(s);
        }
        return out;
    }

    private static Session decodeLine(String line) {
        return line.isEmpty() ? null : Session.decode(line);
    }

    /** Tambah sesi terbaru di depan, simpan paling banyak KEEP. */
    public static String prepend(String text, Session s) {
        List<Session> list = decodeList(text);
        list.add(0, s);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < list.size() && i < KEEP; i++) {
            if (i > 0) b.append('\n');
            b.append(list.get(i).encode());
        }
        return b.toString();
    }
}

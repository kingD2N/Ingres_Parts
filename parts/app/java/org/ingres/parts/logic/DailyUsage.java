/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Pemakaian baterai per aplikasi hari ini. BatteryUsageStats hanya memberi angka kumulatif sejak
 * statistik direset (biasanya saat cas penuh dicabut), jadi dihitung sendiri: bacaan pertama tiap
 * hari jadi titik awal, dan bila angka sebuah UID turun (statistik direset) pemakaian sebelumnya
 * disimpan dulu lalu hitungan mulai lagi dari 0.
 *
 * <p>Status disimpan satu string: {@code hari|uid:awal:simpan:terakhir,...}; hari = yyyymmdd.
 */
public final class DailyUsage {
    /** Angka turun lebih dari ini (mAh) dianggap reset statistik. */
    static final double RESET_EPS = 0.01;

    private DailyUsage() {}

    static final class Entry {
        double base;
        double acc;
        double last;

        Entry(double base, double acc, double last) {
            this.base = base;
            this.acc = acc;
            this.last = last;
        }

        double today() {
            return acc + Math.max(0, last - base);
        }
    }

    public static final class State {
        public final int day;
        final Map<Integer, Entry> map;

        State(int day, Map<Integer, Entry> map) {
            this.day = day;
            this.map = map;
        }
    }

    /** Masukkan bacaan baru (mAh kumulatif per UID) pada hari {@code day}. */
    public static State update(State s, int day, Map<Integer, Double> current) {
        if (current == null) return s;
        if (s == null || s.day != day) {
            // Hari baru: bacaan ini jadi titik awal.
            Map<Integer, Entry> m = new TreeMap<>();
            for (Map.Entry<Integer, Double> e : current.entrySet()) {
                double v = e.getValue();
                m.put(e.getKey(), new Entry(v, 0, v));
            }
            return new State(day, m);
        }
        Map<Integer, Entry> m = new TreeMap<>();
        for (Map.Entry<Integer, Entry> e : s.map.entrySet()) {
            Entry o = e.getValue();
            m.put(e.getKey(), new Entry(o.base, o.acc, o.last));
        }
        for (Map.Entry<Integer, Double> e : current.entrySet()) {
            double v = e.getValue();
            Entry o = m.get(e.getKey());
            if (o == null) {
                // UID baru hari ini: belum memakai apa pun sejak reset, jadi awalnya 0.
                m.put(e.getKey(), new Entry(0, 0, v));
            } else if (v < o.last - RESET_EPS) {
                // Statistik direset: simpan pemakaian sampai bacaan terakhir, mulai lagi dari 0.
                o.acc += Math.max(0, o.last - o.base);
                o.base = 0;
                o.last = v;
            } else {
                o.last = Math.max(o.last, v);
            }
        }
        return new State(day, m);
    }

    /** Pemakaian hari ini per UID (mAh), hanya yang lebih dari 0. */
    public static Map<Integer, Double> today(State s) {
        Map<Integer, Double> out = new HashMap<>();
        if (s == null) return out;
        for (Map.Entry<Integer, Entry> e : s.map.entrySet()) {
            double v = e.getValue().today();
            if (v > 0) out.put(e.getKey(), v);
        }
        return out;
    }

    /** UID dengan pemakaian terbesar (paling banyak {@code n}, minimal {@code minMah}), terbesar dulu. */
    public static List<Map.Entry<Integer, Double>> top(Map<Integer, Double> usage, int n, double minMah) {
        List<Map.Entry<Integer, Double>> list = new ArrayList<>();
        for (Map.Entry<Integer, Double> e : usage.entrySet()) {
            if (e.getValue() >= minMah) list.add(e);
        }
        Collections.sort(list, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        return list.size() > n ? new ArrayList<>(list.subList(0, n)) : list;
    }

    public static String encode(State s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder().append(s.day).append('|');
        boolean first = true;
        for (Map.Entry<Integer, Entry> e : s.map.entrySet()) {
            Entry v = e.getValue();
            if (!first) b.append(',');
            first = false;
            b.append(e.getKey()).append(':').append(round(v.base)).append(':').append(round(v.acc)).append(':').append(round(v.last));
        }
        return b.toString();
    }

    /** null bila kosong atau rusak. */
    public static State decode(String raw) {
        if (raw == null) return null;
        int bar = raw.indexOf('|');
        if (bar <= 0) return null;
        try {
            int day = Integer.parseInt(raw.substring(0, bar));
            Map<Integer, Entry> m = new TreeMap<>();
            String rest = raw.substring(bar + 1);
            if (!rest.isEmpty()) {
                for (String item : rest.split(",")) {
                    String[] f = item.split(":");
                    if (f.length != 4) continue;
                    m.put(Integer.parseInt(f[0]),
                            new Entry(Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3])));
                }
            }
            return new State(day, m);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String round(double v) {
        return String.valueOf(Math.round(v * 100) / 100.0);
    }
}

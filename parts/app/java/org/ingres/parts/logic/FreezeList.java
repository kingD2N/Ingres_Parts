/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Bekukan aplikasi (tanpa Android): daftar aplikasi pilihan pengguna, aplikasi yang tidak pernah
 * boleh dibekukan, dan aturan bekukan otomatis setelah layar mati.
 *
 * <p>Daftar disimpan satu string: {@code pkg=0;pkg2=1}, 1 = dikunci (dilewati "Bekukan semua" dan
 * bekukan otomatis, masih bisa dibekukan satu per satu).
 */
public final class FreezeList {
    /** Pilihan jeda (menit) setelah layar mati; 0 = langsung. */
    public static final int[] DELAYS = {0, 1, 5, 10, 30};
    public static final int DEFAULT_DELAY = 1;
    /** "Langsung" tetap memberi jeda sebentar, kalau layar mati tidak sengaja. */
    public static final long MIN_DELAY_MS = 5_000L;

    /** Dibekukan = HP tidak bisa dipakai, tidak bisa menelepon, atau tidak bisa boot dengan benar. */
    private static final Set<String> NEVER = new HashSet<>();

    static {
        Collections.addAll(NEVER,
                "android",
                "com.android.systemui",
                "com.android.settings",
                "com.android.shell",
                "com.android.phone",
                "com.android.server.telecom",
                "com.android.bluetooth",
                "com.google.android.bluetooth",
                "com.android.permissioncontroller",
                "com.google.android.permissioncontroller",
                "com.android.packageinstaller",
                "com.google.android.packageinstaller",
                "com.android.networkstack",
                "com.google.android.networkstack",
                "com.android.networkstack.process",
                "com.android.keychain",
                "com.android.certinstaller",
                "com.android.externalstorage",
                "com.android.documentsui",
                "com.google.android.documentsui",
                "com.android.webview",
                "com.google.android.webview",
                "com.google.android.gms",
                "com.google.android.gsf",
                "org.ingres.parts",
                "org.ingres.perf",
                "org.ingres.gamekeys",
                "org.lineageos.leds");
    }

    private FreezeList() {}

    /**
     * @param uid uid aplikasi (tanpa nomor pengguna); di bawah 10000 = bagian inti Android
     * @param inUse peran yang sedang dipakai sistem: launcher, keyboard, telepon, WebView, admin perangkat
     */
    public static boolean isProtected(String pkg, int uid, Set<String> inUse) {
        return pkg == null || pkg.isEmpty() || uid % 100_000 < 10_000 || NEVER.contains(pkg)
                || pkg.startsWith("com.android.providers.") || pkg.startsWith("com.google.android.providers.")
                || inUse.contains(pkg);
    }

    /** Paket ke tanda kunci, urut nama paket. Bagian yang rusak dilewati. */
    public static TreeMap<String, Boolean> decode(String raw) {
        TreeMap<String, Boolean> out = new TreeMap<>();
        if (raw == null) return out;
        for (String part : raw.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String pkg = part.substring(0, eq);
            if (pkg.matches("[A-Za-z0-9_.]+")) out.put(pkg, part.substring(eq + 1).equals("1"));
        }
        return out;
    }

    public static String encode(Map<String, Boolean> list) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Boolean> e : new TreeMap<>(list).entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(e.getValue() ? '1' : '0');
        }
        return sb.toString();
    }

    public static int normalizeDelay(int minutes) {
        for (int d : DELAYS) if (d == minutes) return d;
        return DEFAULT_DELAY;
    }

    public static long delayMs(int minutes) {
        return Math.max(MIN_DELAY_MS, normalizeDelay(minutes) * 60_000L);
    }

    /** Aplikasi yang dibekukan otomatis; urutan sesuai daftar. */
    public static boolean shouldFreeze(boolean locked, boolean auto, boolean busy, boolean notifying) {
        if (locked) return false;
        return !auto || !(busy || notifying);
    }
}

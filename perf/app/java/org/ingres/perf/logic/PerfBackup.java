/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.perf.logic;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Isi cadangan CPU/GPU per aplikasi: baris "#enabled=1" (sakelar utama) lalu profil seperti
 * {@link ProfileCodec#encodeAll}. Dibaca dan ditulis Ingres Parts lewat BackupProvider.
 */
public final class PerfBackup {
    private static final String ENABLED = "#enabled=";

    public final boolean enabled;
    public final Map<String, Profile> profiles;

    private PerfBackup(boolean enabled, Map<String, Profile> profiles) {
        this.enabled = enabled;
        this.profiles = profiles;
    }

    public static String encode(boolean enabled, Map<String, Profile> profiles) {
        return ENABLED + (enabled ? '1' : '0') + '\n' + ProfileCodec.encodeAll(profiles);
    }

    /** null bila bukan cadangan CPU/GPU per aplikasi. */
    public static PerfBackup decode(String s) {
        if (s == null || !s.startsWith(ENABLED)) return null;
        boolean on = !s.startsWith(ENABLED + '0');
        int nl = s.indexOf('\n');
        return new PerfBackup(on, nl < 0 ? new LinkedHashMap<>() : ProfileCodec.decodeAll(s.substring(nl + 1)));
    }

    /** Aplikasi di cadangan yang belum terpasang (pulih sesudah clean flash). */
    public static Set<String> missing(Map<String, Profile> profiles, Predicate<String> isInstalled) {
        Set<String> out = new LinkedHashSet<>();
        for (String k : profiles.keySet()) {
            if (!ProfileCodec.DEFAULT_KEY.equals(k) && !isInstalled.test(k)) out.add(k);
        }
        return out;
    }

    /**
     * Profil yang disimpan: {@code current} ditambah profil dari {@code stored} milik aplikasi yang
     * masih ditunggu ({@code pending}), supaya tidak hilang sebelum aplikasinya dipasang.
     */
    public static Map<String, Profile> keep(
            Map<String, Profile> current, Map<String, Profile> stored, Set<String> pending) {
        Map<String, Profile> out = new LinkedHashMap<>(current);
        for (String k : pending) {
            Profile p = stored.get(k);
            if (p != null && !out.containsKey(k)) out.put(k, p);
        }
        return out;
    }
}

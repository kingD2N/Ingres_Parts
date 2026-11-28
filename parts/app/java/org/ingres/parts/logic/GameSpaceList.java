/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Daftar game milik Game Space (io.chaldeaprjkt.gamespace) di Settings.System
 * "gamespace_game_list": "paket=mode;paket=mode" (mode boleh tidak ada).
 *
 * Game Space bawaan EvoX juga mematikan notifikasi pop-up dan kecerahan otomatis untuk
 * game di daftarnya, dengan mencatat nilai lama lalu mengembalikannya sendiri. Bila Ingres
 * Parts ikut mengganti setelan yang sama, urutan pengembalian bisa membuat nilai 0 tertinggal.
 */
public final class GameSpaceList {
    public static final String SETTING = "gamespace_game_list";
    public static final String PKG = "io.chaldeaprjkt.gamespace";

    private GameSpaceList() {}

    public static Set<String> parse(String value) {
        Set<String> out = new LinkedHashSet<>();
        if (value == null) return out;
        for (String entry : value.split(";")) {
            String e = entry.trim();
            if (e.isEmpty()) continue;
            int eq = e.indexOf('=');
            String pkg = (eq >= 0 ? e.substring(0, eq) : e).trim();
            if (!pkg.isEmpty()) out.add(pkg);
        }
        return out;
    }

    public static boolean contains(String value, String pkg) {
        return pkg != null && !pkg.isEmpty() && parse(value).contains(pkg);
    }
}

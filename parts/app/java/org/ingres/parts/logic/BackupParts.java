/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bagian cadangan di luar setelan Ingres Parts sendiri. Di file ditulis sebagai kunci teks biasa
 * (BackupCodec) berawalan {@link #PREFIX}; versi lama Ingres Parts mengabaikannya, dan file dari
 * versi lama yang tidak memuatnya tetap bisa dipulihkan.
 */
public final class BackupParts {
    public static final String PREFIX = "ext.";

    /** DPI per aplikasi (PerAppDpi.encode; kosong = tidak ada yang diatur). */
    public static final String DPI = PREFIX + "dpi";
    /** CPU/GPU per aplikasi (org.ingres.perf). */
    public static final String PERF = PREFIX + "perf";
    /** LED (org.lineageos.leds). */
    public static final String LEDS = PREFIX + "leds";
    /** Warna Material sistem. */
    public static final String MATERIAL = PREFIX + "material";
    /** Foto latar Ingres Parts (JPEG, base64). */
    public static final String PHOTO = PREFIX + "photo";

    /** Batas ukuran file cadangan yang dibaca (foto latar paling banyak beberapa MB). */
    public static final int MAX_BYTES = 32 * 1024 * 1024;

    private BackupParts() {}

    /** Kunci yang boleh dibaca: setelan Ingres Parts ditambah semua bagian di atas. */
    public static Map<String, Character> allowed(Map<String, Character> settings) {
        Map<String, Character> out = new LinkedHashMap<>(settings);
        for (String k : new String[] {DPI, PERF, LEDS, MATERIAL, PHOTO}) out.put(k, 's');
        return out;
    }

    /** Setelan Ingres Parts saja, tanpa bagian lain. */
    public static Map<String, Object> settingsOnly(Map<String, Object> all) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : all.entrySet()) {
            if (!e.getKey().startsWith(PREFIX)) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Isi satu bagian, null bila tidak ada di file. */
    public static String part(Map<String, Object> all, String key) {
        Object v = all.get(key);
        return v instanceof String ? (String) v : null;
    }
}

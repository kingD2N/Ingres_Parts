/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Kunci gestur Game Toolbox. Gestur kembali dimatikan dengan lebar tepi 0 (skala inset
 * back_gesture_inset_scale_left/right = 0), beranda/aplikasi terbaru/tarik notifikasi lewat
 * StatusBarManager.disable. Nilai skala asli disimpan sebagai teks "kiri;kanan" supaya bisa
 * dikembalikan persis, juga setelah app sempat mati di tengah game.
 */
public final class GestureLock {
    /** Skala inset selama dikunci: lebar tepi 0, gestur kembali tidak bisa dimulai. */
    public static final float LOCKED_SCALE = 0f;
    /** Tidak sedang dikunci (tidak ada nilai asli tersimpan). */
    public static final String NONE = "";
    /** Setelan asli kosong (sistem memakai bawaan). */
    private static final String UNSET = "-";

    private GestureLock() {}

    public static String encode(String left, String right) {
        return orUnset(left) + ";" + orUnset(right);
    }

    /** @return {kiri, kanan} (null = kosongkan setelan), atau null bila tidak ada yang disimpan. */
    public static String[] decode(String saved) {
        if (saved == null || saved.isEmpty()) return null;
        int i = saved.indexOf(';');
        if (i < 0) return null;
        return new String[] {orNull(saved.substring(0, i)), orNull(saved.substring(i + 1))};
    }

    private static String orUnset(String v) {
        return v == null || v.isEmpty() || v.indexOf(';') >= 0 ? UNSET : v;
    }

    private static String orNull(String v) {
        return UNSET.equals(v) || v.isEmpty() ? null : v;
    }
}

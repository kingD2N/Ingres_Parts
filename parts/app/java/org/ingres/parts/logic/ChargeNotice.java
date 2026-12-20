/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Notifikasi pengisian (gaya RROS). Selama charger tersambung ada notifikasi tetap berisi persen
 * (bilah progres), perkiraan waktu penuh, daya dan suhu. Saat baterai mencapai tujuan (100%,
 * Optimal 80, atau batas kustom) diganti notifikasi "Cas selesai", sekali per colokan. Kelas ini
 * hanya memutuskan apa yang tampil; teks dan notifikasinya diurus ChargeNotifier.
 *
 * <p>Batas cas memutus input charger (input_suspend); saat diputus/disambung lagi charger bisa
 * tampak dicabut sesaat. Cabutan seperti itu (transientUnplug) tidak mengakhiri colokan.
 */
public final class ChargeNotice {
    /** Tidak ada notifikasi (tidak dicolok atau dimatikan). */
    public static final int NONE = 0;
    /** Notifikasi tetap "sedang dicas". */
    public static final int CHARGING = 1;
    /** Baru mencapai tujuan: kirim notifikasi Cas selesai (sekali per colokan). */
    public static final int DONE_NEW = 2;
    /** Sudah selesai di colokan ini: tidak ada yang dikirim lagi sampai dicabut. */
    public static final int DONE = 3;

    private boolean active;
    private boolean done;
    private int doneTarget;
    private int startLevel = -1;
    private long startMs;
    private int doneLevel = -1;
    private long doneMs;

    /**
     * @param enabled sakelar notifikasi pengisian
     * @param plugged charger tersambung
     * @param transientUnplug charger tampak tercabut karena input_suspend baru diubah (bukan pengguna)
     * @param level persen baterai, negatif = belum diketahui
     * @param target tujuan pengisian (BatteryInfo.chargeTarget)
     * @param held cas ditahan batas kustom (input_suspend)
     * @param bypass bypass berjalan: baterai sengaja tidak dicas, tidak pernah "selesai"
     * @return NONE, CHARGING, DONE_NEW, atau DONE
     */
    public int update(
            boolean enabled,
            boolean plugged,
            boolean transientUnplug,
            int level,
            int target,
            boolean held,
            boolean bypass,
            long nowMs) {
        if (!enabled) {
            reset();
            return NONE;
        }
        if (!plugged) {
            if (active && transientUnplug) return done ? DONE : CHARGING;
            reset();
            return NONE;
        }
        if (!active) {
            active = true;
            done = false;
            startLevel = level;
            startMs = nowMs;
        } else if (startLevel < 0) {
            startLevel = level;
        }
        if (done) {
            if (target == doneTarget) return DONE;
            // Tujuan diubah (mode/batas cas) selagi masih dicolok: hitung lagi dari sini.
            done = false;
        }
        if (!bypass && level >= 0 && (level >= target || held)) {
            done = true;
            doneTarget = target;
            doneLevel = level;
            doneMs = nowMs;
            return DONE_NEW;
        }
        return CHARGING;
    }

    /** Colokan sedang berjalan (ada notifikasi yang mungkin tampil). */
    public boolean active() {
        return active;
    }

    /** Persen saat dicolok, -1 bila tidak diketahui. */
    public int startLevel() {
        return startLevel;
    }

    /** Persen saat selesai, -1 bila belum selesai. */
    public int doneLevel() {
        return done ? doneLevel : -1;
    }

    /** Lama mengisi sampai selesai (menit, minimal 1), 0 bila belum selesai. */
    public int chargedMinutes() {
        if (!done) return 0;
        return (int) Math.max(1, (doneMs - startMs + 30_000) / 60_000);
    }

    /** Baterai bertambah selama colokan ini sampai selesai. */
    public boolean charged() {
        return done && startLevel >= 0 && doneLevel > startLevel;
    }

    private void reset() {
        active = false;
        done = false;
        startLevel = -1;
        doneLevel = -1;
    }
}

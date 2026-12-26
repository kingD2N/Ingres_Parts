/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

import java.util.ArrayList;
import java.util.List;

/**
 * Antrean "tambah banyak pintasan ke layar utama" (tanpa Android).
 *
 * <p>Launcher menampilkan satu kotak konfirmasi per pintasan, dan permintaan baru menutup kotak yang
 * masih terbuka. Jadi permintaan berikutnya baru dikirim setelah kotak sebelumnya selesai: jendela
 * Ingres Parts mendapat fokus lagi. Disetujui = ada kabar dari sistem ({@link #confirmed}); fokus
 * kembali tanpa kabar = dibatalkan, antrean berhenti sebentar sampai pengguna memilih.
 */
public final class HomeQueue {
    public enum Act {
        /** Tunggu. */
        WAIT,
        /** Minta pintasan {@link #current()}, lalu panggil {@link #requested}. */
        REQUEST,
        /** Launcher pindah ke layar utama setelah setuju: tampilkan lagi Ingres Parts. */
        RETURN,
        /** Dibatalkan atau tidak ada kotak konfirmasi: tunggu {@link #skip}, {@link #retry} atau {@link #stop}. */
        PAUSED,
        DONE
    }

    /** Fokus harus bertahan segini setelah kotak konfirmasi tertutup (kabar sistem bisa menyusul). */
    static final long SETTLE_MS = 600;
    /** Launcher yang langsung memasang tanpa kotak konfirmasi. */
    static final long NO_DIALOG_OK_MS = 1500;
    /** Tidak ada kotak konfirmasi dan tidak ada kabar. */
    static final long NO_DIALOG_MS = 6000;
    /** Sudah disetujui tetapi Ingres Parts masih tertutup layar utama. */
    static final long HOME_MS = 1200;

    private final List<String> items;
    private int index;
    private int added;
    private boolean waiting;
    private boolean paused;
    private boolean again;
    private boolean ok;
    private boolean left;
    private boolean returned;
    private long since;
    private long okAt;
    private long focusAt = -1;

    public HomeQueue(List<String> items) {
        this.items = new ArrayList<>(items);
    }

    public int size() {
        return items.size();
    }

    /** Jumlah yang disetujui. */
    public int added() {
        return added;
    }

    /** Urutan yang sedang diproses, mulai 1. */
    public int position() {
        return Math.min(index + 1, items.size());
    }

    public String current() {
        return index < items.size() ? items.get(index) : null;
    }

    public boolean isPaused() {
        return paused;
    }

    /**
     * @param focused jendela Ingres Parts mendapat fokus
     * @param visible Ingres Parts masih terlihat (kotak konfirmasi hanya menutupi sebagian)
     */
    public Act tick(long now, boolean focused, boolean visible) {
        if (index >= items.size()) return Act.DONE;
        if (paused) return Act.PAUSED;
        if (!waiting) return focused ? Act.REQUEST : Act.WAIT;
        if (!focused) {
            left = true;
            focusAt = -1;
            // Pintasan lama dikabari sebelum kotaknya muncul (again): layar jangan direbut.
            if (ok && !again && !visible && !returned && now - okAt >= HOME_MS) {
                returned = true;
                return Act.RETURN;
            }
            return Act.WAIT;
        }
        if (focusAt < 0) focusAt = now;
        if (left ? now - focusAt < SETTLE_MS : now - since < (ok && !again ? NO_DIALOG_OK_MS : NO_DIALOG_MS)) return Act.WAIT;
        if (!ok) {
            paused = true;
            return Act.PAUSED;
        }
        next();
        return index >= items.size() ? Act.DONE : Act.REQUEST;
    }

    /**
     * Permintaan {@link #current()} dikirim.
     *
     * @param again pintasannya sudah pernah dipasang; sistem mengabari sebelum kotaknya muncul
     */
    public void requested(long now, boolean again) {
        reset();
        waiting = true;
        since = now;
        this.again = again;
    }

    /** Kabar dari sistem: launcher menyetujui pintasan [id]. Kabar untuk pintasan lain diabaikan. */
    public void confirmed(String id, long now) {
        if (!waiting || ok || !id.equals(current())) return;
        ok = true;
        okAt = now;
        added++;
        paused = false;
    }

    /** Lewati yang sekarang. */
    public void skip() {
        if (index < items.size()) next();
    }

    /** Minta lagi yang sekarang. */
    public void retry() {
        reset();
    }

    public void stop() {
        index = items.size();
        reset();
    }

    private void next() {
        index++;
        reset();
    }

    private void reset() {
        waiting = false;
        paused = false;
        again = false;
        ok = false;
        left = false;
        returned = false;
        focusAt = -1;
    }
}

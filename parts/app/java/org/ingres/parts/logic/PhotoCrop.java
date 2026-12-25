/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package org.ingres.parts.logic;

/**
 * Posisi foto latar: zoom 1 = foto pas menutup layar, titik tengah layar dalam pecahan ukuran foto.
 * Layar selalu tertutup foto (tidak ada tepi kosong). Tanpa API Android, diuji di HostTests.
 */
public final class PhotoCrop {
    public static final float ZOOM_MAX = 5f;
    public static final PhotoCrop DEFAULT = new PhotoCrop(1f, 0.5f, 0.5f);

    public final float zoom;
    public final float cx;
    public final float cy;

    public PhotoCrop(float zoom, float cx, float cy) {
        this.zoom = zoom >= 1f ? Math.min(zoom, ZOOM_MAX) : 1f;
        this.cx = unit(cx);
        this.cy = unit(cy);
    }

    private static float unit(float v) {
        return v >= 0f && v <= 1f ? v : v > 1f ? 1f : v < 0f ? 0f : 0.5f;
    }

    /** Piksel layar per piksel foto. */
    private float scale(int iw, int ih, int vw, int vh) {
        return Math.max((float) vw / iw, (float) vh / ih) * zoom;
    }

    /** Titik tengah digeser masuk supaya tepi foto tidak pernah lebih dalam dari tepi layar. */
    public PhotoCrop fit(int iw, int ih, int vw, int vh) {
        float s = scale(iw, ih, vw, vh);
        float hx = Math.min(0.5f, vw / s / iw / 2f);
        float hy = Math.min(0.5f, vh / s / ih / 2f);
        return new PhotoCrop(zoom, Math.max(hx, Math.min(1f - hx, cx)), Math.max(hy, Math.min(1f - hy, cy)));
    }

    /** Bagian foto yang terlihat: kiri, atas, kanan, bawah (piksel foto). */
    public float[] rect(int iw, int ih, int vw, int vh) {
        PhotoCrop c = fit(iw, ih, vw, vh);
        float s = c.scale(iw, ih, vw, vh);
        float w = Math.min(iw, vw / s);
        float h = Math.min(ih, vh / s);
        float l = Math.max(0f, Math.min(iw - w, c.cx * iw - w / 2f));
        float t = Math.max(0f, Math.min(ih - h, c.cy * ih - h / 2f));
        return new float[] {l, t, l + w, t + h};
    }

    /**
     * Gerakan dua jari: geser ({@code dx}, {@code dy}) piksel layar dan perbesar {@code factor}
     * dengan titik di antara jari ({@code px}, {@code py}) tetap di tempatnya.
     */
    public PhotoCrop gesture(float dx, float dy, float factor, float px, float py, int iw, int ih, int vw, int vh) {
        float s = scale(iw, ih, vw, vh);
        float ax = cx * iw + (px - vw / 2f) / s;
        float ay = cy * ih + (py - vh / 2f) / s;
        PhotoCrop z = new PhotoCrop(zoom * factor, cx, cy);
        float s2 = z.scale(iw, ih, vw, vh);
        float nx = ax - (px + dx - vw / 2f) / s2;
        float ny = ay - (py + dy - vh / 2f) / s2;
        return new PhotoCrop(z.zoom, nx / iw, ny / ih).fit(iw, ih, vw, vh);
    }

    public String encode() {
        return Math.round(zoom * 1000) + ":" + Math.round(cx * 10000) + ":" + Math.round(cy * 10000);
    }

    public static PhotoCrop decode(String raw) {
        if (raw == null) return DEFAULT;
        String[] p = raw.split(":");
        if (p.length < 3) return DEFAULT;
        try {
            return new PhotoCrop(Integer.parseInt(p[0]) / 1000f, Integer.parseInt(p[1]) / 10000f, Integer.parseInt(p[2]) / 10000f);
        } catch (NumberFormatException e) {
            return DEFAULT;
        }
    }
}

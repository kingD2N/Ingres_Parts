/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <algorithm>
#include <cstdint>

/**
 * Aplikasi transparan (Ingres Parts): isian gelap dan pekat yang besar (latar halaman, panel, kartu)
 * dibuat tembus pandang saat display list disinkronkan. Teks, ikon, gambar, warna terang, dan
 * bidang kecil seperti tombol tidak disentuh. Aktif hanya bila ForceDarkType jendela >= kGlassBase
 * (lihat com.android.internal.policy.IngresGlassConfig).
 */
namespace android::uirenderer {

struct IngresGlass {
    static constexpr int kGlassBase = 100;
    static constexpr int kGlassLast = kGlassBase + 100;

    // Ukuran jendela dan RenderNode yang sedang digambar, piksel.
    float windowWidth;
    float windowHeight;
    float nodeWidth;
    float nodeHeight;
    // Kepekatan kartu, 0..1.
    float card;

    static bool isGlass(int forceDarkType) {
        return forceDarkType >= kGlassBase && forceDarkType <= kGlassLast;
    }

    /**
     * Pengali alpha untuk isian berukuran w x h, atau -1 bila isiannya dibiarkan.
     */
    float alphaFor(float r, float g, float b, float a, float w, float h) const {
        if (windowWidth <= 0 || windowHeight <= 0) return -1;
        // Hanya warna pekat; lapisan yang sudah tembus pandang (scrim) tetap.
        if (a < 0.98f) return -1;
        // Hanya warna gelap. Warna terang dan aksen tetap pekat supaya terbaca.
        if (std::max(r, std::max(g, b)) > 0.27f) return -1;
        const float fw = w / windowWidth;
        const float fh = h / windowHeight;
        // Tombol, chip, ikon, garis pemisah.
        if (fw < 0.35f || fh < 0.02f) return -1;
        // Latar halaman: hilang. Warna dasarnya dari peredup di belakang jendela, jadi latar yang
        // bertumpuk (jendela, fragment, daftar) tidak saling menggelapkan.
        if (fw > 0.9f && fh > 0.6f) return 0;
        // Laci samping.
        if (fh > 0.6f) return std::max(card, 0.8f);
        if (fw > 0.97f) {
            // Selebar layar: bilah atas/bawah, atau lembar yang menutupi isi di belakangnya.
            return fh < 0.16f ? std::min(card + 0.25f, 1.0f) : std::max(card, 0.75f);
        }
        return card;
    }
};

}  // namespace android::uirenderer

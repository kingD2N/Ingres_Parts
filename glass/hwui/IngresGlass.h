/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

#pragma once

#include <algorithm>
#include <cmath>
#include <cstdint>

/**
 * Aplikasi transparan (Ingres Parts): isian gelap dan pekat yang besar (latar halaman, panel, kartu)
 * dibuat tembus pandang saat display list disinkronkan. Teks, ikon, gambar, warna terang, dan
 * bidang kecil seperti tombol tidak disentuh. Aktif hanya bila ForceDarkType jendela >= kGlassBase
 * (lihat com.android.internal.policy.IngresGlassConfig).
 *
 * Isian yang diubah digambar dengan SkBlendMode::kSrc: isi aplikasi di bawahnya diganti, bukan
 * ditumpuk. Jadi panel tetap menutupi tulisan yang digulir di belakangnya seperti aslinya, dan yang
 * terlihat lewat kaca hanya wallpaper di belakang jendela.
 */
namespace android::uirenderer {

struct IngresGlass {
    static constexpr int kGlassBase = 100;
    static constexpr int kGlassLast = kGlassBase + 100;

    /** Warna paling terang yang dianggap gelap. Sama dengan IngresGlassConfig.MAX_DARK / 255. */
    static constexpr float kMaxDark = 69 / 255.0f;

    // Ukuran jendela dan RenderNode yang sedang digambar, piksel.
    float windowWidth;
    float windowHeight;
    float nodeWidth;
    float nodeHeight;
    // Kepekatan kartu, 0..1.
    float card;
    // Penanda jendela, untuk mengingat warna halamannya.
    const void* window = nullptr;

    static bool isGlass(int forceDarkType) {
        return forceDarkType >= kGlassBase && forceDarkType <= kGlassLast;
    }

    /** Warna latar halaman terakhir tiap jendela. Hanya dipakai di RenderThread. */
    struct Page {
        const void* window = nullptr;
        float r = -1, g = -1, b = -1;

        bool sameAs(float r2, float g2, float b2) const {
            return r >= 0 && std::fabs(r - r2) < 0.012f && std::fabs(g - g2) < 0.012f &&
                   std::fabs(b - b2) < 0.012f;
        }
    };

    static Page& pageOf(const void* window) {
        static Page sPages[8];
        static int sNext = 0;
        for (Page& page : sPages) {
            if (page.window == window) return page;
        }
        Page& page = sPages[sNext];
        sNext = (sNext + 1) % 8;
        page = Page{window};
        return page;
    }

    /**
     * Pengali alpha untuk isian berukuran w x h, atau -1 bila isiannya dibiarkan.
     */
    float alphaFor(float r, float g, float b, float a, float w, float h) const {
        if (windowWidth <= 0 || windowHeight <= 0) return -1;
        // Hanya warna pekat; lapisan yang sudah tembus pandang (scrim) tetap.
        if (a < 0.98f) return -1;
        // Hanya warna gelap. Warna terang dan aksen tetap pekat supaya terbaca.
        if (std::max(r, std::max(g, b)) > kMaxDark) return -1;
        const float fw = w / windowWidth;
        const float fh = h / windowHeight;
        // Tombol, chip, ikon, garis pemisah.
        if (fw < 0.35f || fh < 0.02f) return -1;
        Page& page = pageOf(window);
        // Latar halaman: hilang, warna dasarnya dari peredup di belakang jendela.
        if (fw > 0.97f && fh > 0.6f) {
            page.r = r;
            page.g = g;
            page.b = b;
            return 0;
        }
        // Bilah atau judul berwarna sama dengan halaman: menyatu dengan halaman seperti aslinya.
        if (page.sameAs(r, g, b)) return 0;
        // Laci samping dan lembar yang menutupi isi lain sedikit lebih pekat dari kartu.
        if (fw <= 0.9f && fh > 0.6f) return std::max(card, 0.6f);
        if (fw > 0.97f && fh >= 0.16f) return std::max(card, 0.5f);
        return card;
    }
};

}  // namespace android::uirenderer

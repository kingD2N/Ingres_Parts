// g++ -std=c++17 -Wall -Wextra -Werror -I../hwui IngresGlassTest.cpp && ./a.out
#include <cassert>
#include <cmath>
#include <cstdio>
#include "IngresGlass.h"
using android::uirenderer::IngresGlass;
static bool eq(float a, float b) { return std::fabs(a - b) < 1e-4f; }
int main() {
    int w1, w2, w3;
    const IngresGlass g{1080, 2400, 1080, 2400, 0.4f, &w1};
    const float d = 0.07f;  // #121212, warna halaman
    const float n = 0.13f;  // #212121, bilah berwarna lain
    // Warna halaman belum dikenal: bilah diperlakukan seperti kartu.
    assert(eq(g.alphaFor(d, d, d, 1, 1080, 220), .4f));
    assert(eq(g.alphaFor(d, d, d, 1, 1080, 2400), 0));        // latar halaman
    assert(eq(g.alphaFor(d, d, d, 1, 1080, 2200), 0));        // latar daftar
    assert(eq(g.alphaFor(d, d, d, 1, 1080, 220), 0));         // bilah atas sewarna halaman
    assert(eq(g.alphaFor(d, d, d, 1, 1080, 70), 0));          // judul kelompok (Vector)
    assert(eq(g.alphaFor(d + .008f, d, d, 1, 1080, 70), 0));  // beda pembulatan warna
    assert(eq(g.alphaFor(n, n, n, 1, 1080, 220), .4f));       // bilah bawah berwarna lain
    assert(eq(g.alphaFor(n, n, n, 1, 1024, 130), .4f));       // kartu
    assert(eq(g.alphaFor(n, n, n, 1, 1024, 1900), .4f));      // kartu panjang bukan halaman
    assert(eq(g.alphaFor(n, n, n, 1, 1024, 130), .4f));       // kartu lain tidak ikut hilang
    assert(eq(g.alphaFor(n, n, n, 1, 1080, 1100), .5f));      // lembar bawah
    assert(eq(g.alphaFor(n, n, n, 1, 860, 2400), .4f));       // laci
    assert(g.alphaFor(n, n, n, 1, 30, 2400) < 0);             // garis tegak, penggulir
    assert(g.alphaFor(d, d, d, 1, 340, 100) < 0);             // tombol
    assert(g.alphaFor(d, d, d, 1, 1080, 3) < 0);              // garis
    assert(g.alphaFor(1, 1, 1, 1, 1080, 2400) < 0);           // latar terang
    assert(g.alphaFor(0, .45f, 0, 1, 900, 200) < 0);          // tombol hijau terang
    assert(g.alphaFor(0, 0, 0, .6f, 1080, 2400) < 0);         // scrim
    // Tiap jendela punya warna halaman sendiri.
    const IngresGlass g2{1080, 2400, 1080, 2400, 0.4f, &w2};
    assert(eq(g2.alphaFor(d, d, d, 1, 1080, 220), .4f));
    assert(eq(g2.alphaFor(n, n, n, 1, 1080, 2400), 0));
    assert(eq(g2.alphaFor(n, n, n, 1, 1080, 220), 0));
    assert(eq(g.alphaFor(n, n, n, 1, 1080, 220), .4f));
    // Halaman berganti warna: yang terakhir yang dipakai.
    assert(eq(g2.alphaFor(d, d, d, 1, 1080, 2400), 0));
    assert(eq(g2.alphaFor(n, n, n, 1, 1080, 220), .4f));
    // Banyak jendela: yang lama dilupakan, tidak ada yang tertukar.
    char many[20];
    for (char& c : many) {
        const IngresGlass x{1080, 2400, 1080, 2400, 0.4f, &c};
        assert(eq(x.alphaFor(d, d, d, 1, 1080, 220), .4f));
        assert(eq(x.alphaFor(d, d, d, 1, 1080, 2400), 0));
        assert(eq(x.alphaFor(d, d, d, 1, 1080, 220), 0));
    }
    // Tata letak lebar (aplikasi Claude satu layar penuh, DPI kecil): bilah menu 140 px di kiri,
    // area isi 940 px, panel 919 px. Ukuran dan warna dari tangkapan layar HP.
    const float pg = 11 / 255.0f, pn = 28 / 255.0f;
    int w4, w5;
    const IngresGlass c{1080, 2400, 1080, 2400, 0.4f, &w4};
    assert(eq(c.alphaFor(pg, pg, pg, 1, 1080, 2400), 0));
    assert(eq(c.alphaFor(pg, pg, pg, 1, 140, 2400), 0));
    assert(eq(c.alphaFor(pg, pg, pg, 1, 940, 2400), 0));
    assert(eq(c.alphaFor(pg, pg, pg, 1, 919, 286), 0));
    assert(eq(c.alphaFor(pn, pn, pn, 1, 919, 2092), .4f));
    assert(eq(c.alphaFor(pn, pn, pn, 1, 140, 2400), .4f));    // bilah menu berwarna lain
    // Penutup sudut panel 48 px sewarna halaman ikut hilang; tombol membulat dan warna lain tidak.
    assert(eq(c.alphaFor(pg, pg, pg, 1, 48, 48, true), 0) && c.alphaFor(pg, pg, pg, 1, 48, 48) < 0);
    assert(c.alphaFor(pn, pn, pn, 1, 48, 48, true) < 0 && c.alphaFor(0, 0, 0, 1, 48, 48, true) < 0);
    assert(eq(c.alphaForMask(pg, pg, pg, 1), 0) && c.alphaForMask(pg, pg, pg, .5f) < 0);
    assert(c.alphaForMask(1, 1, 1, 1) < 0 && c.alphaForMask(pn, pn, pn, 1) < 0);
    // Halaman hitam murni: potongan hitam kecil (kode QR, ikon) dibiarkan.
    int w6;
    const IngresGlass k{1080, 2400, 1080, 2400, 0.4f, &w6};
    assert(k.alphaForMask(0, 0, 0, 1) < 0 && eq(k.alphaFor(0, 0, 0, 1, 1080, 2400), 0));
    assert(k.alphaFor(0, 0, 0, 1, 12, 12, true) < 0 && k.alphaForMask(0, 0, 0, 1) < 0);
    assert(eq(k.alphaFor(n, n, n, 1, 1024, 130), .4f));
    // Mendatar dan hitam murni (video, foto layar penuh): tetap hitam, isinya juga tidak disentuh.
    // Diputar tegak lagi: kembali tembus pandang walau latarnya belum digambar ulang.
    const IngresGlass kl{2400, 1080, 2400, 1080, 0.4f, &w6};
    assert(kl.alphaFor(0, 0, 0, 1, 2400, 1080) < 0 && kl.alphaFor(n, n, n, 1, 2300, 130) < 0);
    assert(kl.alphaFor(0, 0, 0, 1, 2400, 200) < 0);
    assert(eq(k.alphaFor(n, n, n, 1, 1024, 130), .4f) && eq(k.alphaFor(0, 0, 0, 1, 1080, 200), 0));
    // Mendatar dengan halaman abu-abu gelap: tetap berkaca.
    assert(eq(kl.alphaFor(d, d, d, 1, 2400, 1080), 0) && eq(kl.alphaFor(n, n, n, 1, 2300, 130), .4f));
    // Sama, tapi tidak ada isian selebar jendela: area isi jadi acuan halaman.
    const IngresGlass e{1080, 2400, 1080, 2400, 0.4f, &w5};
    assert(eq(e.alphaFor(pn, pn, pn, 1, 919, 2092), .4f));    // panel saja belum dianggap halaman
    assert(eq(e.alphaFor(pg, pg, pg, 1, 940, 2400), 0));
    assert(eq(e.alphaFor(pg, pg, pg, 1, 140, 2400), 0));
    assert(eq(e.alphaFor(pn, pn, pn, 1, 919, 2092), .4f));
    const IngresGlass z{0, 0, 0, 0, .4f, &w3};
    assert(z.alphaFor(d, d, d, 1, 1080, 2400) < 0);
    const IngresGlass p{1080, 2400, 1080, 2400, 1.0f, &w3};
    assert(eq(p.alphaFor(n, n, n, 1, 1080, 220), 1));
    assert(!IngresGlass::isGlass(0) && !IngresGlass::isGlass(1) && !IngresGlass::isGlass(2));
    assert(IngresGlass::isGlass(100) && IngresGlass::isGlass(200) && !IngresGlass::isGlass(201));
    puts("alpha LULUS");
}

#include <cassert>
#include <cmath>
#include <cstdio>
#include "IngresGlass.h"
using android::uirenderer::IngresGlass;
static bool eq(float a, float b) { return std::fabs(a - b) < 1e-4f; }
int main() {
  IngresGlass g{1080, 2400, 1080, 2400, 0.4f};
  float d = 0.07f;                                  // #121212
  assert(eq(g.alphaFor(d,d,d,1,1080,2400), 0));     // latar halaman
  assert(eq(g.alphaFor(d,d,d,1,1080,2200), 0));     // latar daftar
  assert(eq(g.alphaFor(.12f,.12f,.12f,1,1024,130), .4f)); // kartu Setelan
  assert(eq(g.alphaFor(d,d,d,1,1080,220), .65f));   // bilah atas
  assert(eq(g.alphaFor(d,d,d,1,1080,1100), .75f));  // lembar bawah
  assert(eq(g.alphaFor(d,d,d,1,860,2400), .8f));    // laci
  assert(g.alphaFor(d,d,d,1,340,100) < 0);          // tombol
  assert(g.alphaFor(d,d,d,1,1080,3) < 0);           // garis
  assert(g.alphaFor(1,1,1,1,1080,2400) < 0);        // latar terang
  assert(g.alphaFor(0,.45f,0,1,900,200) < 0);       // tombol hijau terang
  assert(g.alphaFor(0,0,0,.6f,1080,2400) < 0);      // scrim
  IngresGlass z{0, 0, 0, 0, .4f}; assert(z.alphaFor(d,d,d,1,1080,2400) < 0);
  IngresGlass p{1080, 2400, 1080, 2400, 1.0f}; assert(eq(p.alphaFor(d,d,d,1,1080,220), 1));
  assert(!IngresGlass::isGlass(0) && !IngresGlass::isGlass(1) && !IngresGlass::isGlass(2) && IngresGlass::isGlass(100) && IngresGlass::isGlass(200) && !IngresGlass::isGlass(201));
  puts("alpha LULUS"); }

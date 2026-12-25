/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.wm;

import android.content.res.Configuration;

/**
 * Uji hitungan PerAppDpi dengan kelas Configuration asli, tanpa HP:
 *
 * <pre>
 * javac -cp android-all-16-robolectric.jar -d out perappdpi/java/PerAppDpi.java perappdpi/test/PerAppDpiTest.java
 * java -cp out:android-all-16-robolectric.jar com.android.server.wm.PerAppDpiTest
 * </pre>
 */
public final class PerAppDpiTest {
    private static int sCount;

    private static void check(boolean ok, String what) {
        sCount++;
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    /** Layar ingres 1080x2400 di 440 dpi. */
    private static Configuration screen(boolean landscape) {
        final Configuration c = new Configuration();
        c.densityDpi = 440;
        c.smallestScreenWidthDp = 393;
        c.screenWidthDp = landscape ? 873 : 393;
        c.screenHeightDp = landscape ? 393 : 873;
        c.orientation = landscape
                ? Configuration.ORIENTATION_LANDSCAPE : Configuration.ORIENTATION_PORTRAIT;
        c.fontScale = 1f;
        c.screenLayout = Configuration.SCREENLAYOUT_LAYOUTDIR_LTR
                | Configuration.SCREENLAYOUT_LONG_YES | Configuration.SCREENLAYOUT_SIZE_NORMAL;
        return c;
    }

    /** Konfigurasi yang akhirnya dilihat aplikasi. */
    private static Configuration seen(String pkg, Configuration parent, int times) {
        final Configuration out = new Configuration();
        out.unset();
        for (int i = 0; i < times; i++) {
            PerAppDpi.apply(pkg, out, parent, screen(false));
        }
        final Configuration full = new Configuration(parent);
        full.updateFrom(out);
        return full;
    }

    public static void main(String[] args) {
        PerAppDpi.setMap("a=240:600:110;b=0:600:0;c=0:0:150;d=560:0:0;rusak;=1:2:3;e=0:0:0");
        final Configuration p = screen(false);

        check(seen("lain", p, 1).equals(p), "tanpa entri = bawaan");
        check(seen(null, p, 1).equals(p), "paket null = bawaan");
        check(seen("e", p, 1).equals(p), "entri 0:0:0 = bawaan");

        Configuration c = seen("a", p, 1);
        check(c.densityDpi == 240 && c.screenWidthDp == 721 && c.smallestScreenWidthDp == 600,
                "density + lebar-dp: " + c);
        check(Math.abs(c.fontScale - 1.1f) < 0.001f, "skala font");
        check((c.screenLayout & Configuration.SCREENLAYOUT_SIZE_MASK)
                == Configuration.SCREENLAYOUT_SIZE_XLARGE, "ukuran layar ikut naik");
        check((c.screenLayout & Configuration.SCREENLAYOUT_LAYOUTDIR_MASK)
                == Configuration.SCREENLAYOUT_LAYOUTDIR_LTR, "arah teks tetap");
        check(c.orientation == p.orientation, "orientasi tetap");
        check(seen("a", p, 3).equals(c), "diterapkan berulang = sama");

        c = seen("b", p, 1);
        check(c.densityDpi == 288 && c.smallestScreenWidthDp == 600
                && Math.abs(c.screenWidthDp - 600) <= 1, "hanya lebar-dp: density menyesuaikan " + c);
        check(seen("b", p, 3).equals(c), "hanya lebar-dp berulang = sama");
        c = seen("b", screen(true), 1);
        check(c.densityDpi == 288 && c.screenWidthDp > c.screenHeightDp, "mendatar tetap 288");

        c = seen("c", p, 1);
        check(c.densityDpi == 440 && c.screenWidthDp == 393 && c.fontScale == 1.5f, "hanya font");

        c = seen("d", p, 1);
        check(c.densityDpi == 560 && c.screenWidthDp == 309 && c.smallestScreenWidthDp == 309,
                "density naik: dp turun " + c);

        PerAppDpi.setMap(null);
        check(seen("a", p, 1).equals(p), "setelan dihapus = bawaan");
        System.out.println("PerAppDpi: " + sCount + " uji lulus");
    }
}

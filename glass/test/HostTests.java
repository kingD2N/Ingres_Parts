/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.policy;

import org.ingres.parts.logic.GlassFx;

/**
 * Uji setelan efek kaca, termasuk kecocokan format dengan yang ditulis Ingres Parts:
 * javac -d out framework/IngresGlassConfig.java ../parts/app/java/org/ingres/parts/logic/GlassFx.java
 * test/HostTests.java
 */
public final class HostTests {
    private static int sChecks;

    private static void check(boolean ok, String name) {
        sChecks++;
        if (!ok) throw new AssertionError(name);
    }

    public static void main(String[] args) {
        for (String bad : new String[] {null, "", "x", "0;45;20;40;a.b", "1;2", ";;;;", "9999999999999;1;1;1;a"}) {
            check(!IngresGlassConfig.parse(bad).matches("a.b", false, false), "mati: " + bad);
        }
        IngresGlassConfig c = IngresGlassConfig.parse("1;45;20;40;com.android.settings, a.b,,");
        check(c.mode == 1 && c.dim == 45 && c.blurDp == 20 && c.card == 40 && c.packages.size() == 2, "baca");
        check(c.matches("com.android.settings", false, false) && c.matches("a.b", true, true), "pilihan");
        check(!c.matches("lain", false, false) && !c.matches(null, false, false), "bukan pilihan");
        c = IngresGlassConfig.parse("2;500;-3;x;a.b");
        check(c.dim == 90 && c.blurDp == 0 && c.card == 40, "batas dan nilai rusak");
        check(c.matches("lain", false, false) && !c.matches("a.b", false, false), "semua kecuali");
        check(!c.matches("lain", true, false) && !c.matches("lain", false, true), "terang dan game dilewati");
        for (String never : new String[] {"android", "com.android.systemui", "org.ingres.parts"}) {
            check(!c.matches(never, false, false), "tidak pernah: " + never);
            check(!IngresGlassConfig.parse("1;1;1;1;" + never).matches(never, false, false), "tidak pernah: " + never);
        }
        check(IngresGlassConfig.parse("2;45;20;40").matches("x", false, false), "tanpa daftar");
        c = IngresGlassConfig.parse("2;45;20;40;a.b,c.d; e.f,c.d,");
        check(c.matches("e.f", true, false) && c.matches("e.f", true, true) && !c.matches("lain", true, false), "selalu ikut");
        check(!c.matches("c.d", false, false) && !c.matches("a.b", true, false), "dikecualikan menang");
        check(!IngresGlassConfig.parse("2;1;1;1;;com.android.systemui").matches("com.android.systemui", false, false)
                && IngresGlassConfig.parse("2;1;1;1;;x").packages.isEmpty(), "selalu ikut: batas");
        check(IngresGlassConfig.forceDarkType(0) == 100 && IngresGlassConfig.forceDarkType(140) == 200
                && IngresGlassConfig.forceDarkType(-5) == 100, "nilai hwui");

        check(IngresGlassConfig.isDarkFill(0xFF000000) && IngresGlassConfig.isDarkFill(0xFF454545)
                && !IngresGlassConfig.isDarkFill(0xFF464545) && !IngresGlassConfig.isDarkFill(0xFE000000)
                && !IngresGlassConfig.isDarkFill(0) && !IngresGlassConfig.isDarkFill(0xFFFFFFFF), "latar gelap polos");

        for (String bad : new String[] {null, "", "0;20;35;1;1;1", "1;20", "x;20;35;1;1;1"}) {
            check(!IngresGlassConfig.Dialogs.parse(bad).on && !IngresGlassConfig.Dialogs.parse(bad).spring, "dialog mati");
        }
        IngresGlassConfig.Dialogs d = IngresGlassConfig.Dialogs.parse("1;24;30;1;0;1");
        check(d.on && d.blurDp == 24 && d.maxDim == 30 && d.allApps && !d.popups && d.spring, "dialog");
        d = IngresGlassConfig.Dialogs.parse("1;900;900;0;1;0");
        check(d.blurDp == 60 && d.maxDim == 100 && !d.allApps && d.popups && !d.spring, "dialog batas");

        check(d.cornerDp == -1 && IngresGlassConfig.Dialogs.parse("1;24;30;1;0;1;0").cornerDp == 0
                && IngresGlassConfig.Dialogs.parse("1;24;30;1;0;1;99").cornerDp == 40
                && IngresGlassConfig.Dialogs.parse("1;24;30;1;0;1;x").cornerDp == -1, "sudut dialog");

        // Yang ditulis Ingres Parts harus terbaca sama.
        for (int corner : new int[] {-1, 0, 24, 40}) {
            GlassFx.Dialogs w = GlassFx.Dialogs.DEFAULT.withOn(true).withCorner(corner).withBlur(5).withSpring(false);
            check(IngresGlassConfig.Dialogs.parse(w.forSystem()).cornerDp == corner
                    && GlassFx.Dialogs.decode(w.encode()).corner == corner, "sudut dari Ingres Parts " + corner);
        }
        check(GlassFx.Dialogs.decode("1;14;31;1;1;1").corner == -1 && GlassFx.Dialogs.decode("1;14;31;1;1;1").blur == 14
                && GlassFx.Dialogs.CORNER_MAX == IngresGlassConfig.Dialogs.MAX_CORNER_DP, "setelan lama tetap terbaca");
        check(GlassFx.KEY_APPS.equals(IngresGlassConfig.KEY_APPS) && GlassFx.KEY_DIALOGS.equals(IngresGlassConfig.KEY_DIALOGS), "kunci");
        check(GlassFx.Apps.MODE_SELECTED == IngresGlassConfig.MODE_SELECTED && GlassFx.Apps.MODE_ALL == IngresGlassConfig.MODE_ALL
                && GlassFx.Apps.DIM_MAX == IngresGlassConfig.MAX_DIM && GlassFx.BLUR_MAX == IngresGlassConfig.MAX_BLUR_DP, "batas sama");
        d = IngresGlassConfig.Dialogs.parse(GlassFx.Dialogs.DEFAULT.withOn(true).withBlur(33).withDim(44).withPopups(false).forSystem());
        check(d.on && d.blurDp == 33 && d.maxDim == 44 && d.allApps && !d.popups && d.spring, "dialog dari Ingres Parts");
        check(!IngresGlassConfig.Dialogs.parse(GlassFx.Dialogs.DEFAULT.forSystem()).on, "dialog mati dari Ingres Parts");
        GlassFx.Apps a = GlassFx.Apps.DEFAULT.withMode(GlassFx.Apps.MODE_SELECTED).withDim(50).withBlur(12).withCard(70).toggle("a.b", true);
        c = IngresGlassConfig.parse(a.forSystem());
        check(c.dim == 50 && c.blurDp == 12 && c.card == 70 && c.packages.equals(a.selected) && c.matches("a.b", false, false), "aplikasi dari Ingres Parts");
        c = IngresGlassConfig.parse(a.withMode(GlassFx.Apps.MODE_ALL).toggle("x.y", true).forSystem());
        check(c.mode == 2 && !c.matches("x.y", false, false) && c.matches("a.b", false, false), "semua kecuali dari Ingres Parts");
        check(c.matches("a.b", true, false) && !c.matches("lain", true, false) && c.always.equals(a.selected), "pilihan ikut di mode semua");
        System.out.println("ALL PASS (" + sChecks + ")");
    }
}

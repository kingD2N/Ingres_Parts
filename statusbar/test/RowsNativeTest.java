/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 *
 * Uji Robolectric untuk ROM yang punya status bar 2 baris sendiri (RROS): kelas Rows* hasil
 * patch.py dengan DualRowLayout asli ROM. Tidak ikut build ROM.
 */

package com.android.systemui.statusbar.ingres;

import static org.junit.Assert.*;
import android.graphics.Rect;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import com.android.systemui.res.R;
import com.android.systemui.rr.statusbar.DualRowLayout;
import java.util.*;
import org.junit.*;

public class RowsNativeTest extends RowsTest {
    @Before public void siap() throws Exception {
        setStatic("sNative", false); Settings.System.putString(a.getContentResolver(), RowsIds.NATIVE_KEY, "0");
    }
    /** Yang dilakukan PhoneStatusBarView RROS saat sakelar 2 barisnya berubah. */
    void bawaan(boolean nyala, boolean kunci) {
        if (kunci) Settings.System.putString(a.getContentResolver(), RowsIds.NATIVE_KEY, nyala ? "1" : "0");
        ((DualRowLayout) start).setRows(R.id.clock, false); ((DualRowLayout) icons).setRows(R.id.statusIcons, true);
        ((DualRowLayout) start).setDualRows(nyala, false, false, 0); ((DualRowLayout) icons).setDualRows(nyala, false, false, 0);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) icons.getLayoutParams(); lp.height = nyala ? MP : sp(22); icons.setLayoutParams(lp); flush();
    }
    /** Ganti start/icons dengan DualRowLayout murni (tanpa tambalan) sebagai pembanding. */
    List<String> murni(boolean nyala) {
        build(true, false); LinearLayout s = new DualRowLayout(a, null), i = new DualRowLayout(a, null);
        pindah(start, s); pindah(icons, i); start = s; icons = i; bawaan(nyala, false); return all();
    }
    void pindah(LinearLayout dari, LinearLayout ke) {
        ke.setId(dari.getId()); ke.setClipChildren(dari.getClipChildren()); ke.setGravity(dari.getGravity()); ViewGroup p = (ViewGroup) dari.getParent(); int n = p.indexOfChild(dari); ViewGroup.LayoutParams lp = dari.getLayoutParams(); p.removeView(dari);
        while (dari.getChildCount() > 0) { View v = dari.getChildAt(0); ViewGroup.LayoutParams l = v.getLayoutParams(); dari.removeViewAt(0); ke.addView(v, l); } p.addView(ke, n, lp);
    }
    @Test public void bawaanRomUtuh() {
        List<String> mati = murni(false), dua = murni(true); assertNotEquals(mati, dua);
        build(true, false); bawaan(false, true); assertEquals(mati, all()); bawaan(true, true); assertEquals(dua, all());
        assertEquals(0, ((DualRowLayout) start).getRow(0));
    }
    @Test public void bawaanRomMenangLaluIngresParts() {
        List<String> dua = murni(true); build(true, false); bawaan(true, true); set(on.withEnd(StatusBarRows.TWO)); assertEquals("bawaan ROM menyala = susunan ROM", dua, all());
        for (boolean kunciDulu : new boolean[]{true, false}) {
            if (kunciDulu) { Settings.System.putString(a.getContentResolver(), RowsIds.NATIVE_KEY, "0"); flush(); bawaan(false, false); }
            else { bawaan(true, true); assertEquals(dua, all()); bawaan(false, false); Settings.System.putString(a.getContentResolver(), RowsIds.NATIVE_KEY, "0"); flush(); }
            near(24, at(clock).centerY(), "jam"); near(71, at(notif).centerY(), "notif"); near(24, at(status).centerY(), "ikon"); near(71, at(battery).centerY(), "baterai");
            assertEquals("catatan baris bawaan ikut mati", -1, ((DualRowLayout) start).getRow(0)); assertEquals(-1, ((DualRowLayout) icons).getRow(0));
        }
        set(null); List<String> satu = all(); assertEquals(murni(false), satu);
    }
}

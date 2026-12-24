/*
 * SPDX-FileCopyrightText: 2026 kingD2N
 * SPDX-License-Identifier: Apache-2.0
 *
 * Uji Robolectric (framework Android 16 asli) untuk susunan status bar 2 baris; tidak ikut build ROM.
 */

package com.android.systemui.statusbar.ingres;

import static org.junit.Assert.*;
import android.app.Activity;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.*;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import com.android.keyguard.AlphaOptimizedLinearLayout;
import com.android.systemui.res.R;
import java.lang.reflect.Field;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36, qualifiers = "w393dp-h873dp-port-440dpi", manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RowsTest {
    static final int W = 1080, H = 94;
    Activity a;
    FrameLayout root; LinearLayout start, end, icons;
    TextView clock, operator, notif, status, battery, chip;
    boolean boom;

    static void setStatic(String f, Object v) throws Exception { Field x = RowsState.class.getDeclaredField(f); x.setAccessible(true); x.set(null, v); }
    @Before public void setUp() throws Exception {
        int id = Resources.getSystem().getIdentifier("config_allowAllRotations", "bool", "android");
        for (String n : new String[]{"config_enableAutoPowerModes","config_unplugTurnsOnScreen","config_sms_capable","config_voice_capable","config_allowAllRotations"}) {
            int i = Resources.getSystem().getIdentifier(n, "bool", "android"); if (i != 0 && Resources.getSystem().getBoolean(i)) { id = i; break; } }
        assertTrue(Resources.getSystem().getBoolean(id));
        R.bool.ingres_status_bar_rows = id;
        setStatic("sLoaded", false); setStatic("sFailed", false); setStatic("sStyle", StatusBarRows.Style.DEFAULT);
        a = Robolectric.buildActivity(Activity.class).setup().get();
        Settings.Secure.putString(a.getContentResolver(), StatusBarRows.KEY, null);
    }
    TextView text(int id, String s, float sp, int color) { TextView t = new TextView(a) { @Override protected void onMeasure(int w, int h) { if (boom) throw new IllegalStateException("uji"); super.onMeasure(w, h); } };
        t.setId(id); t.setText(s); t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); t.setSingleLine(true); t.setTextColor(color); t.setGravity(Gravity.CENTER_VERTICAL); return t; }
    static LinearLayout.LayoutParams ll(int w, int h) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.gravity = Gravity.CENTER_VERTICAL; return p; }
    static final int MP = -1, WC = -2;
    int sp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, a.getResources().getDisplayMetrics())); }

    void build(boolean custom, boolean withChip) {
        int G = 0xFF22DD22;
        root = new FrameLayout(a); root.setClipChildren(false); root.setBackgroundColor(Color.BLACK);
        LinearLayout contents = new LinearLayout(a); contents.setClipChildren(false); contents.setPadding(40, 0, 40, 0);
        root.addView(contents, new FrameLayout.LayoutParams(MP, MP));
        FrameLayout sc = new FrameLayout(a), sct = new FrameLayout(a), ec = new FrameLayout(a);
        sc.setClipChildren(false); sct.setClipChildren(false); ec.setClipChildren(false);
        start = custom ? new RowsStartLayout(a, null) : new LinearLayout(a); start.setId(R.id.start); start.setClipChildren(false);
        end = custom ? new RowsEndLayout(a, null) : new AlphaOptimizedLinearLayout(a, null); end.setId(R.id.end); end.setClipChildren(false); end.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        icons = custom ? new RowsSystemIcons(a, null) : new LinearLayout(a); icons.setId(R.id.system_icons); icons.setGravity(Gravity.CENTER_VERTICAL);
        operator = text(R.id.operator, "D2N ", 12, G); start.addView(operator, new LinearLayout.LayoutParams(WC, MP));
        clock = text(R.id.clock, "23.07.15 24/12/26", 14, G); clock.setMinHeight(sp(22)); start.addView(clock, ll(WC, WC));
        FrameLayout nsl = new FrameLayout(a); nsl.setId(R.id.network_speed_left_container); start.addView(nsl, new LinearLayout.LayoutParams(WC, MP));
        View c2 = new View(a); c2.setId(R.id.ongoing_activity_chip_secondary); c2.setVisibility(View.GONE); start.addView(c2, new LinearLayout.LayoutParams(WC, WC));
        chip = text(View.NO_ID, withChip ? " 02:15 " : "", 13, 0xFFFFFFFF); chip.setBackgroundColor(0xFF1E6F3A); chip.setHeight(withChip ? sp(24) : 0); start.addView(chip, ll(WC, WC));
        notif = text(R.id.notification_icon_area, "\u25CF \u25A0 \u25B2", 12, G); start.addView(notif, new LinearLayout.LayoutParams(WC, MP));
        FrameLayout.LayoutParams sp1 = new FrameLayout.LayoutParams(WC, MP); sp1.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        sct.addView(start, new FrameLayout.LayoutParams(sp1)); sc.addView(sct, new FrameLayout.LayoutParams(sp1));
        contents.addView(sc, new LinearLayout.LayoutParams(0, MP, 1));
        Space cut = new Space(a); contents.addView(cut, new LinearLayout.LayoutParams(56, MP));
        status = text(R.id.statusIcons, "2.57 KB/s \u2195 \u25E2", 12, G); LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, WC, 1); icons.addView(status, wp);
        battery = text(R.id.battery, " 84%", 13, G); icons.addView(battery, new LinearLayout.LayoutParams(WC, WC));
        LinearLayout rc = new LinearLayout(a); rc.setId(R.id.right_clock); icons.addView(rc, new LinearLayout.LayoutParams(WC, MP));
        end.addView(icons, ll(WC, sp(22)));
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(WC, MP); ep.gravity = Gravity.END; ec.addView(end, ep);
        contents.addView(ec, new LinearLayout.LayoutParams(0, MP, 1));
        FrameLayout host = new FrameLayout(a); host.addView(root, new FrameLayout.LayoutParams(W, H)); a.setContentView(host);
        flush();
    }
    void flush() { shadowOf(Looper.getMainLooper()).idle(); root.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); root.layout(0, 0, W, H); }
    void set(StatusBarRows.Style s) { Settings.Secure.putString(a.getContentResolver(), StatusBarRows.KEY, s == null ? null : s.encode()); flush(); }
    Rect at(View v) { int x = 0, y = 0; for (View p = v; p != root; p = (View) p.getParent()) { x += p.getLeft(); y += p.getTop(); } return new Rect(x, y, x + v.getWidth(), y + v.getHeight()); }
    List<String> all() { List<String> o = new ArrayList<>(); for (View v : new View[]{operator, clock, chip, notif, status, battery, start, end, icons}) o.add(at(v).toString()); return o; }
    static void near(int e, int x, String m) { assertTrue(m + ": harap " + e + " dapat " + x, Math.abs(e - x) <= 1); }
    void shot(String n) throws Exception { Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); root.draw(new Canvas(b)); try (java.io.FileOutputStream f = new java.io.FileOutputStream(System.getProperty("java.io.tmpdir") + "/" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, f); } }
    final StatusBarRows.Style on = StatusBarRows.Style.DEFAULT.withOn(true);

    @Test public void matiSamaPersisBawaan() throws Exception {
        for (boolean c : new boolean[]{false, true}) { build(false, c); List<String> x = all(); if (!c) shot("0-bawaan"); build(true, c); assertEquals(x, all()); }
    }
    @Test public void bawaanDuaBaris() throws Exception {
        build(true, false); List<String> off = all(); set(on); shot("1-kiri2-kananbawah");
        near(24, at(clock).centerY(), "jam"); near(71, at(notif).centerY(), "notif"); near(71, at(operator).centerY(), "operator");
        assertEquals(40, at(clock).left); assertEquals(40, at(operator).left); assertEquals(at(operator).right, at(notif).left);
        near(71, at(status).centerY(), "ikon status"); near(71, at(battery).centerY(), "baterai"); assertEquals(W - 40, at(battery).right);
        assertTrue(at(status).right <= at(battery).left);
        set(null); assertEquals("kembali ke bawaan", off, all());
    }
    @Test public void kananDuaBaris() throws Exception {
        build(true, false); set(on.withEnd(StatusBarRows.TWO)); shot("2-dua-dua");
        near(24, at(status).centerY(), "ikon"); near(71, at(battery).centerY(), "baterai"); assertEquals(W - 40, at(status).right); assertEquals(W - 40, at(battery).right);
        set(on.withEnd(StatusBarRows.TWO).withEndSwap(true).withStartSwap(true)); shot("3-tukar");
        near(71, at(status).centerY(), "ikon tukar"); near(24, at(battery).centerY(), "baterai tukar"); near(71, at(clock).centerY(), "jam tukar"); near(24, at(notif).centerY(), "notif tukar");
    }
    @Test public void satuBarisAtasBawahTengah() {
        build(true, false); List<String> off = all();
        set(on.withStart(StatusBarRows.CENTER).withEnd(StatusBarRows.CENTER)); assertEquals(off, all());
        set(on.withStart(StatusBarRows.TOP).withEnd(StatusBarRows.TOP)); near(24, at(clock).centerY(), "atas"); near(24, at(notif).centerY(), "atas"); near(24, at(battery).centerY(), "atas");
        set(on.withStart(StatusBarRows.BOTTOM)); near(71, at(clock).centerY(), "bawah");
    }
    @Test public void geserHalus() {
        build(true, false); set(on); int c = at(clock).centerY(), n = at(notif).centerY(), b = at(battery).centerY();
        set(on.withStartShift(1, 4).withStartShift(2, -2).withEndShift(2, -4)); near(c + 11, at(clock).centerY(), "s1"); near(n - 6, at(notif).centerY(), "s2"); near(b - 11, at(battery).centerY(), "e2");
    }
    @Test public void chipDiSampingDuaBaris() throws Exception {
        build(true, true); set(on); shot("4-chip"); near(47, at(chip).centerY(), "chip"); assertTrue(at(chip).left >= at(clock).right && at(chip).left >= at(notif).right); assertTrue(at(chip).right <= (W - 56) / 2 + 1);
    }
    @Test public void isiPanjangTidakMeluber() {
        build(true, true); set(on.withEnd(StatusBarRows.TWO)); notif.setText("\u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF \u25CF"); status.setText("0000000000000000000000000000000000000000"); flush();
        assertTrue(at(notif).right <= (W - 56) / 2); assertTrue(at(chip).right <= (W - 56) / 2); assertTrue(at(status).left >= (W + 56) / 2); assertEquals(W - 40, at(status).right);
    }
    @Test @Config(qualifiers = "w873dp-h393dp-land-440dpi") public void lanskap() {
        build(true, false); List<String> off = all(); set(on); assertEquals(off, all()); set(on.withPortraitOnly(false)); near(24, at(clock).centerY(), "lanskap 2 baris");
    }
    @Test public void kananKeKiri() {
        a.getApplicationInfo().flags |= android.content.pm.ApplicationInfo.FLAG_SUPPORTS_RTL; build(true, true); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); assertEquals(View.LAYOUT_DIRECTION_RTL, start.getLayoutDirection()); set(on.withEnd(StatusBarRows.TWO));
        assertEquals(W - 40, at(clock).right); assertEquals(W - 40, at(operator).right); assertTrue(at(notif).right <= at(operator).left); assertTrue(at(chip).right <= at(clock).left); assertEquals(40, at(status).left); assertEquals(40, at(battery).left);
    }
    @Test public void galatKembaliKeBawaan() throws Exception {
        build(true, false); List<String> off = all(); set(on); assertNotEquals(off, all());
        boom = true; for (View v : new View[]{clock, status, start, icons, end}) v.requestLayout();
        try { flush(); fail("harus melempar dari anak"); } catch (IllegalStateException e) { }
        boom = false; for (View v : new View[]{operator, clock, chip, notif, status, battery, start, icons, end}) v.requestLayout(); flush();
        assertEquals("setelah galat memakai susunan bawaan", off, all());
        set(on.withEnd(StatusBarRows.TWO)); for (View v : new View[]{start, icons, end}) v.requestLayout(); flush(); assertEquals(off, all());
    }
    @Test public void layarKunciTidakBerubah() {
        build(true, false); set(on.withEnd(StatusBarRows.TWO)); LinearLayout plain = new LinearLayout(a), rows = new RowsSystemIcons(a, null); int[][] r = new int[2][]; int k = 0;
        for (LinearLayout p : new LinearLayout[]{plain, rows}) { p.setGravity(Gravity.CENTER_VERTICAL); TextView x = text(R.id.statusIcons, "abc", 12, 0), y = text(R.id.battery, "84%", 13, 0); p.addView(x, new LinearLayout.LayoutParams(0, WC, 1)); p.addView(y, new LinearLayout.LayoutParams(WC, WC));
            a.addContentView(p, new ViewGroup.LayoutParams(WC, 60)); shadowOf(Looper.getMainLooper()).idle(); p.measure(View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(60, View.MeasureSpec.EXACTLY)); p.layout(0, 0, p.getMeasuredWidth(), 60);
            r[k++] = new int[]{p.getWidth(), x.getLeft(), x.getTop(), x.getRight(), y.getLeft(), y.getTop(), y.getRight()}; }
        assertArrayEquals(r[0], r[1]);
    }
}

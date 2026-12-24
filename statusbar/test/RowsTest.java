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
    TextView clock, operator, notif, status, battery, chip, clockRight;
    boolean boom, a17, kolom;
    FrameLayout wadah; TextView trafik;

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
        clock = text(R.id.clock, "23.07.15 24/12/26", 14, G); clock.setMinHeight(sp(22));
        // PenguinOS membungkus jam dalam kolom tanpa id.
        if (kolom) { LinearLayout k = new LinearLayout(a); k.setOrientation(LinearLayout.VERTICAL); k.setGravity(Gravity.CENTER_VERTICAL); k.addView(clock, new LinearLayout.LayoutParams(WC, WC)); start.addView(k, new LinearLayout.LayoutParams(WC, MP)); }
        else start.addView(clock, ll(WC, WC));
        FrameLayout nsl = new FrameLayout(a); nsl.setId(R.id.network_speed_left_container); start.addView(nsl, new LinearLayout.LayoutParams(WC, MP));
        View c2 = new View(a); c2.setId(R.id.ongoing_activity_chip_secondary); c2.setVisibility(View.GONE); start.addView(c2, new LinearLayout.LayoutParams(WC, WC));
        chip = text(View.NO_ID, withChip ? " 02:15 " : "", 13, 0xFFFFFFFF); chip.setBackgroundColor(0xFF1E6F3A); chip.setHeight(withChip ? sp(24) : 0);
        notif = text(R.id.notification_icon_area, "\u25CF \u25A0 \u25B2", 12, G);
        wadah = null; trafik = null;
        if (a17) { // Android 17: chip dan ikon notifikasi satu wadah, trafik LineageOS setelahnya.
            wadah = new FrameLayout(a); wadah.setId(R.id.start_side_notif_and_chip_container); if (withChip) notif.setVisibility(View.GONE);
            wadah.addView(chip, new FrameLayout.LayoutParams(WC, WC, Gravity.CENTER_VERTICAL)); wadah.addView(notif, new FrameLayout.LayoutParams(WC, MP)); start.addView(wadah, new LinearLayout.LayoutParams(WC, MP));
            trafik = text(R.id.network_traffic_holder_start, "12\nKB/s", 7, G); trafik.setSingleLine(false); start.addView(trafik, new LinearLayout.LayoutParams(WC, WC));
        } else { start.addView(chip, ll(WC, WC)); start.addView(notif, new LinearLayout.LayoutParams(WC, MP)); }
        FrameLayout.LayoutParams sp1 = new FrameLayout.LayoutParams(WC, MP); sp1.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        sct.addView(start, new FrameLayout.LayoutParams(sp1)); sc.addView(sct, new FrameLayout.LayoutParams(sp1));
        contents.addView(sc, new LinearLayout.LayoutParams(0, MP, 1));
        Space cut = new Space(a); contents.addView(cut, new LinearLayout.LayoutParams(56, MP));
        status = text(R.id.statusIcons, "2.57 KB/s \u2195 \u25E2", 12, G); LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, WC, 1); icons.addView(status, wp);
        battery = text(R.id.battery, " 84%", 13, G); icons.addView(battery, new LinearLayout.LayoutParams(WC, WC));
        LinearLayout rc = new LinearLayout(a); rc.setId(R.id.right_clock_layout); clockRight = text(R.id.clock_right, "", 14, G); rc.addView(clockRight, new LinearLayout.LayoutParams(WC, WC)); icons.addView(rc, new LinearLayout.LayoutParams(WC, MP));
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
    /** Warna paling terang di kotak view (isi digambar di atas hitam). */
    int terang(View v) { return terang(v, 0); }
    int terang(View v, int dari) { Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); root.draw(new Canvas(b)); Rect r = at(v); int best = 0xFF000000, max = -1; for (int y = Math.max(dari, r.top); y < Math.min(H, r.bottom); y++) for (int x = r.left; x < r.right; x++) { int c = b.getPixel(x, y), t = Color.red(c) + Color.green(c) + Color.blue(c); if (t > max) { max = t; best = c; } } return best; }
    @Test public void warnaIsi() throws Exception {
        build(true, true); for (TextView t : new TextView[]{operator, clock, notif, status, battery}) t.setTextColor(0xFFFFFFFF);
        set(null); List<String> tata = all(); assertEquals(0xFFFFFFFF, terang(clock)); assertEquals(0xFFFFFFFF, terang(battery));
        set(StatusBarRows.Style.DEFAULT.withTint(0x00CC00)); assertEquals("tata letak tidak berubah", tata, all());
        for (View v : new View[]{operator, clock, status, battery}) assertEquals(0xFF00CC00, terang(v)); set(on.withTint(0x00CC00)); assertEquals(0xFF00CC00, terang(notif, 50)); assertEquals("chip tidak diwarnai", 0xFFFFFFFF, terang(chip));
        set(on.withTint(0x00CC00).withClockTint(0x00E5FF).withClock(140)); shot("7-warna"); assertEquals(0xFF00E5FF, terang(clock)); assertEquals(0xFF00CC00, terang(notif, 50)); assertEquals(0xFF00CC00, terang(status));
        set(on.withClockTint(0xFF5252)); assertEquals(0xFFFF5252, terang(clock)); assertEquals(0xFFFFFFFF, terang(notif, 50));
        // Latar terang: SystemUI menghitamkan ikon, warnanya tetap hitam.
        set(on.withTint(0x00CC00)); notif.setTextColor(0xFF000000); root.setBackgroundColor(0xFFFFFFFF); Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); root.draw(new Canvas(b)); Rect r = at(notif); int gelap = 255; for (int y = r.top; y < Math.min(H, r.bottom); y++) for (int x = r.left; x < r.right; x++) gelap = Math.min(gelap, Color.green(b.getPixel(x, y))); assertEquals(0, gelap);
        root.setBackgroundColor(Color.BLACK); notif.setTextColor(0xFFFFFFFF); set(on); assertEquals(0xFFFFFFFF, terang(notif, 50));
    }
    @Test public void ukuranJam() throws Exception {
        build(true, false); List<String> off = all(); float asli = clock.getTextSize(); int lebar = clock.getWidth();
        set(on.withClock(150)); shot("5-jam-150"); assertEquals(Math.round(asli * 1.5f), clock.getTextSize(), 0f); assertTrue(clock.getWidth() > lebar * 1.35);
        near(24, at(clock).centerY(), "jam besar"); near(71, at(notif).centerY(), "notif tetap"); assertEquals(Math.round(asli * 1.5f), clockRight.getTextSize(), 0f);
        flush(); assertEquals("tidak menumpuk", Math.round(asli * 1.5f), clock.getTextSize(), 0f);
        set(on.withClock(70)); assertEquals(Math.round(asli * 0.7f), clock.getTextSize(), 0f);
        // ROM memasang ukuran baru (ukuran font sistem berubah): persennya ikut ukuran baru.
        clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, 50f); flush(); assertEquals(35f, clock.getTextSize(), 0f);
        set(on); assertEquals(50f, clock.getTextSize(), 0f); clock.setTextSize(TypedValue.COMPLEX_UNIT_PX, asli); set(null); assertEquals("kembali ke bawaan", off, all());
    }
    @Test public void ukuranJamTanpaDuaBaris() throws Exception {
        build(true, false); float asli = clock.getTextSize(); int y = at(clock).centerY(); set(StatusBarRows.Style.DEFAULT.withClock(130)); shot("6-jam-130-satu-baris");
        assertEquals(Math.round(asli * 1.3f), clock.getTextSize(), 0f); near(y, at(clock).centerY(), "tetap satu baris"); near(y, at(notif).centerY(), "notif satu baris");
        set(null); assertEquals(asli, clock.getTextSize(), 0f);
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
    @Test public void android17MatiSamaPersisBawaan() {
        a17 = true; for (boolean k : new boolean[]{false, true}) for (boolean c : new boolean[]{false, true}) { kolom = k; build(false, c); List<String> x = all(); x.add(at(trafik).toString()); build(true, c); List<String> y = all(); y.add(at(trafik).toString()); assertEquals(x, y); }
    }
    @Test public void android17DuaBaris() throws Exception {
        a17 = true; for (boolean k : new boolean[]{false, true}) { kolom = k; build(true, false); List<String> off = all(); set(on.withEnd(StatusBarRows.TWO)); shot(k ? "9-a17-kolom" : "8-a17");
            near(24, at(clock).centerY(), "jam"); near(71, at(notif).centerY(), "notif"); near(71, at(operator).centerY(), "operator"); near(24, at(status).centerY(), "ikon"); near(71, at(battery).centerY(), "baterai");
            assertEquals(40, at(clock).left); assertEquals(at(operator).right, at(notif).left); near(47, at(trafik).centerY(), "trafik dua baris"); assertTrue(at(trafik).left >= at(clock).right && at(trafik).left >= at(notif).right);
            set(on.withStartSwap(true)); near(71, at(clock).centerY(), "tukar"); near(24, at(notif).centerY(), "tukar"); set(null); assertEquals(off, all()); }
    }
    @Test public void android17ChipMunculHilang() throws Exception {
        a17 = true; build(true, false); for (TextView t : new TextView[]{operator, clock, notif, trafik}) t.setTextColor(0xFFFFFFFF); set(on.withTint(0x00CC00).withClockTint(0x00E5FF)); near(71, at(notif).centerY(), "notif"); assertEquals(0xFF00CC00, terang(notif, 50)); assertEquals(0xFF00CC00, terang(trafik)); assertEquals(0xFF00E5FF, terang(clock));
        // Chip tersembunyi menyisakan 4 dp: tetap dianggap tidak ada.
        chip.setWidth(11); flush(); near(71, at(notif).centerY(), "chip tersembunyi"); chip.setWidth(0);
        chip.setText(" 02:15 "); chip.setHeight(sp(24)); chip.setMaxWidth(9999); chip.setMinWidth(0); notif.setVisibility(View.GONE); flush(); shot("10-a17-chip");
        near(47, at(chip).centerY(), "chip setinggi dua baris"); assertTrue(at(chip).left >= at(clock).right); near(24, at(clock).centerY(), "jam"); assertEquals("chip tidak diwarnai", 0xFFFFFFFF, terang(chip));
        chip.setText(""); chip.setHeight(0); notif.setVisibility(View.VISIBLE); flush(); near(71, at(notif).centerY(), "notif kembali"); assertEquals(0xFF00CC00, terang(notif, 50));
    }
}

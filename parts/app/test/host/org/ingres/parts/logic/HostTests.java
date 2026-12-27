package org.ingres.parts.logic;

import java.util.Arrays;
import java.util.Set;

/**
 * Tes logika murni Ingres Parts (tanpa Android). Jalankan:
 *   javac -d out $(find app/java app/test -name "*.java")
 *   java -cp out org.ingres.parts.logic.HostTests
 */
public class HostTests {
    private static int pass = 0;

    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError("GAGAL: " + name);
        pass++;
    }

    public static void main(String[] args) {
        charge();
        thermal();
        readings();
        games();
        tone();
        battery();
        cool();
        services();
        power();
        triggers();
        batteryLog();
        backup();
        backupParts();
        colorModes();
        gestures();
        gameSpace();
        toolboxPosition();
        overlayPosition();
        gestureLock();
        gameSession();
        gameProfiles();
        crosshair();
        gameTuning();
        screenTime();
        dailyUsage();
        breakReminder();
        bypassGuard();
        hotBypass();
        tempWarning();
        drainReport();
        chargeNotice();
        cacheClean();
        calibration();
        idleRules();
        infoOverlay();
        statusBarRows();
        perAppDpi();
        monetPalette();
        glassStyle();
        photoBlur();
        photoCrop();
        freezeList();
        homeQueue();
        glowStyle();
        bubbleEdge();
        glassFx();
        System.out.println("ALL PASS (" + pass + ")");
    }

    private static void charge() {
        String L = ChargePolicy.MODE_LIMIT;
        // Batas 80: berhenti di 80, lanjut lagi di 75.
        check(ChargePolicy.decide(L, 80, 80, true, false, false).suspendInput, "limit: berhenti tepat di batas");
        check(ChargePolicy.decide(L, 80, 85, true, false, false).suspendInput, "limit: di atas batas berhenti");
        check(!ChargePolicy.decide(L, 80, 79, true, false, false).suspendInput, "limit: di bawah batas tetap cas");
        check(ChargePolicy.decide(L, 80, 78, true, true, false).suspendInput, "limit: histeresis tahan suspend");
        check(!ChargePolicy.decide(L, 80, 75, true, true, false).suspendInput, "limit: lanjut cas di batas-5");
        check(!ChargePolicy.decide(L, 80, 60, false, true, false).suspendInput, "limit: turun jauh -> lepas suspend");
        check(ChargePolicy.decide(L, 80, -1, true, true, false).suspendInput, "limit: level tak diketahui -> tetap");
        // Batas dijepit ke 50..95.
        check(ChargePolicy.decide(L, 10, 50, true, false, false).suspendInput, "limit: dijepit ke 50");
        check(ChargePolicy.decide(L, 100, 95, true, false, false).suspendInput, "limit: dijepit ke 95, berhenti di 95");
        check(!ChargePolicy.decide(L, 100, 94, true, false, false).suspendInput, "limit: dijepit ke 95, 94 tetap cas");
        check(ChargePolicy.clampLimit(100) == 95 && ChargePolicy.clampLimit(10) == 50, "clampLimit");
        // Mode lain tidak pernah suspend.
        check(!ChargePolicy.decide(ChargePolicy.MODE_NORMAL, 80, 100, true, true, false).suspendInput, "normal: tanpa suspend");
        ChargePolicy.State opt = ChargePolicy.decide(ChargePolicy.MODE_OPTIMAL80, 80, 100, true, false, false);
        check(opt.nightCharging && !opt.suspendInput, "optimal80: night_charging");
        check(!ChargePolicy.decide(L, 80, 90, true, false, false).nightCharging, "limit: night mati");
        check(ChargePolicy.normalizeMode("ngawur").equals(ChargePolicy.MODE_NORMAL), "mode tak dikenal -> normal");
        check(ChargePolicy.normalizeMode(null).equals(ChargePolicy.MODE_NORMAL), "mode null -> normal");
        // Bypass hanya saat charger tersambung, dan mengalahkan suspend.
        ChargePolicy.State by = ChargePolicy.decide(L, 80, 90, true, true, true);
        check(by.bypass && !by.suspendInput, "bypass: input tetap menyala");
        check(!ChargePolicy.decide(L, 80, 90, false, false, true).bypass, "bypass: butuh charger");
        check(ChargePolicy.decide(L, 80, 90, true, false, false).equals(ChargePolicy.decide(L, 80, 90, true, false, false)), "State.equals");
    }

    private static void thermal() {
        check(ThermalProfile.fromKey(null) == ThermalProfile.SEIMBANG, "thermal: null -> seimbang");
        check(ThermalProfile.fromKey("xx") == ThermalProfile.SEIMBANG, "thermal: tak dikenal -> seimbang");
        check(ThermalProfile.SEIMBANG.sconfig == ThermalProfile.ROM_DEFAULT_SCONFIG, "thermal: seimbang = bawaan ROM");
        check(ThermalProfile.HEMAT.sconfig == 11 && ThermalProfile.HARIAN.sconfig == 0, "thermal: class0/normal");
        check(ThermalProfile.GAMING.sconfig == 13 && ThermalProfile.PERFORMA.sconfig == 10, "thermal: tgame/nolimits");
        check(ThermalProfile.isKnownSconfig(20) && !ThermalProfile.isKnownSconfig(99), "thermal: sconfig dikenal");
        check(ThermalProfile.effective("hemat", false, "gaming") == ThermalProfile.HEMAT, "thermal: tanpa game pakai utama");
        check(ThermalProfile.effective("hemat", true, "gaming") == ThermalProfile.GAMING, "thermal: game pakai profil game");
        check(ThermalProfile.effective("harian", true, ThermalProfile.KEY_FOLLOW) == ThermalProfile.HARIAN, "thermal: game ikut utama");
        check(ThermalProfile.fromKeyOrNull(ThermalProfile.KEY_FOLLOW) == null, "thermal: ikut bukan profil");
        Set<String> keys = new java.util.HashSet<>();
        for (ThermalProfile p : ThermalProfile.values()) keys.add(p.key);
        check(keys.size() == ThermalProfile.values().length, "thermal: kunci unik");
    }

    private static void readings() {
        check(Readings.parseFps("fps: 59.4 duration:1000000 frame_count:60") == 59.4f, "fps: urai");
        check(Readings.parseFps("fps: 120 duration:1") == 120f, "fps: bulat");
        check(Float.isNaN(Readings.parseFps("fps information not available")), "fps: tidak tersedia");
        check(Float.isNaN(Readings.parseFps(null)), "fps: null");
        check(Readings.formatFps(59.6f).equals("60") && Readings.formatFps(Float.NaN).equals("-"), "fps: format");
        check(Readings.formatPing("WIFI", 23).equals("WIFI 23ms"), "ping: format");
        check(Readings.formatPing("DATA", 1500).equals("DATA >999ms"), "ping: lewat 999");
        check(Readings.formatPing("WIFI", -1).equals("WIFI -"), "ping: gagal");
        check(Readings.formatPing(null, 20).equals("NET -"), "ping: tanpa jaringan");
        int CPU = 0;
        float t = Readings.pickCpuTemp(new String[] {"cpu-0-0", "cpu_therm", "battery"}, new int[] {CPU, 99, 2},
                new float[] {70f, 42f, 33f}, CPU);
        check(t == 42f, "suhu: pakai cpu_therm");
        t = Readings.pickCpuTemp(new String[] {"cpu-0-0", "cpu-1-0", "battery"}, new int[] {CPU, CPU, 2},
                new float[] {40f, 50f, 33f}, CPU);
        check(t == 45f, "suhu: rata-rata CPU");
        check(Float.isNaN(Readings.pickCpuTemp(new String[] {"x"}, new int[] {5}, new float[] {30f}, CPU)), "suhu: tanpa CPU");
        check(Float.isNaN(Readings.pickCpuTemp(new String[] {"cpu_therm"}, new int[] {CPU}, new float[] {Float.NaN}, CPU)), "suhu: NaN");
        check(Readings.formatTemp(41.6f).equals("42°C") && Readings.formatTemp(Float.NaN).equals("-"), "suhu: format");
    }

    private static void games() {
        Set<String> s = GameList.decode("com.mobile.legends, com.tencent.ig,,bad,1x.y,com.a.b");
        check(s.equals(new java.util.TreeSet<>(Arrays.asList("com.a.b", "com.mobile.legends", "com.tencent.ig"))), "game: urai");
        check(GameList.encode(s).equals("com.a.b,com.mobile.legends,com.tencent.ig"), "game: simpan");
        check(GameList.decode(null).isEmpty() && GameList.decode("").isEmpty(), "game: kosong");
        check(!GameList.isValidPackage("a.b,c") && !GameList.isValidPackage("a..b") && GameList.isValidPackage("a_1.b2"), "game: validasi paket");
    }

    private static void tone() {
        short[] s = Tone.oneSecond(Tone.SAMPLE_RATE, Tone.FREQUENCY_HZ, 1f);
        check(s.length == Tone.SAMPLE_RATE, "nada: satu detik");
        check(s[0] == 0, "nada: mulai dari nol");
        // Siklus utuh: sampel sesudah ujung kembali ke awal gelombang (tanpa klik).
        double next = Math.sin(2.0 * Math.PI * Tone.FREQUENCY_HZ * Tone.SAMPLE_RATE / Tone.SAMPLE_RATE);
        check(Math.abs(next) < 1e-9, "nada: siklus utuh");
        short max = 0;
        for (short v : s) max = (short) Math.max(max, v);
        check(max > 32000, "nada: amplitudo penuh");
        check(Tone.oneSecond(1000, 10, 2f)[25] == Short.MAX_VALUE, "nada: amplitudo dijepit");
        boolean threw = false;
        try {
            Tone.oneSecond(0, 10, 1f);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check(threw, "nada: parameter salah ditolak");
    }
    private static void battery() {
        int U = BatteryInfo.UNKNOWN;
        check(BatteryInfo.parseInt(" 4700000\n") == 4700000 && BatteryInfo.parseInt("x") == U
                && BatteryInfo.parseInt(null) == U && BatteryInfo.parseInt("") == U, "baterai: urai angka");
        check(BatteryInfo.toMah(4700000) == 4700 && BatteryInfo.toMah(4700) == 4700 && BatteryInfo.toMah(0) == U
                && BatteryInfo.toMah(U) == U, "baterai: uAh ke mAh");
        // ingres: dua sel seri. charge_full per rangkaian (2384 mAh), desain jumlah dua sel (4700 mAh).
        check(BatteryInfo.fullMah(2384000, 4700000, 7560) == 4768, "baterai: 2 sel seri -> kapasitas x2");
        check(BatteryInfo.healthPercent(2384000, 4700000, 7560) == 100, "baterai: 2 sel seri sehat (bukan 51%)");
        check(BatteryInfo.healthPercent(1900000, 4700000, 7700) == 81, "baterai: 2 sel seri aus");
        check(BatteryInfo.fullMah(4512000, 4700000, 7560) == 4512, "baterai: desain sudah per rangkaian, tidak dikali");
        // Satu sel (atau tegangan tak diketahui): apa adanya.
        check(BatteryInfo.healthPercent(4512000, 4700000, 3850) == 96, "baterai: 1 sel full/design");
        check(BatteryInfo.healthPercent(2384000, 4700000, U) == 51, "baterai: tegangan tak diketahui, apa adanya");
        check(BatteryInfo.healthPercent(4800000, 4700000, 3850) == 100, "baterai: full>design dibatasi 100");
        check(BatteryInfo.healthPercent(U, 4700000, 7560) == U && BatteryInfo.healthPercent(2384000, U, 7560) == U, "baterai: SOH tak diketahui");
        check(BatteryInfo.fullMah(U, 4700000, 7560) == U, "baterai: full tak diketahui");
        check(BatteryInfo.cycles(120, 5) == 120 && BatteryInfo.cycles(U, 1401) == 1401 && BatteryInfo.cycles(-1, U) == U
                && BatteryInfo.cycles(U, 1192000) == U && BatteryInfo.cycles(U, U) == U, "baterai: siklus");
        // Tanda arus dipelajari saat charger tercabut.
        check(BatteryInfo.learnDischargeSign(-800000, false) == -1, "arus: belajar tanda negatif");
        check(BatteryInfo.learnDischargeSign(800000, false) == 1, "arus: belajar tanda positif");
        check(BatteryInfo.learnDischargeSign(800000, true) == 0 && BatteryInfo.learnDischargeSign(20000, false) == 0
                && BatteryInfo.learnDischargeSign(U, false) == 0, "arus: tidak belajar");
        check(BatteryInfo.signedMa(-1500000, 0) == -1500 && BatteryInfo.signedMa(2000000, 0) == 2000, "arus: konvensi Android");
        check(BatteryInfo.signedMa(1500000, 1) == -1500 && BatteryInfo.signedMa(-2000000, 1) == 2000, "arus: kernel terbalik");
        check(BatteryInfo.signedMa(U, 1) == U, "arus: tak diketahui");
        check(Math.abs(BatteryInfo.watts(4000, -2500) - 10f) < 1e-4 && Float.isNaN(BatteryInfo.watts(U, 100)), "daya");
        check(BatteryInfo.chargerKind(false, "PD") == BatteryInfo.KIND_NONE, "charger: tidak tersambung");
        check(BatteryInfo.chargerKind(true, "PD_PPS\n") == BatteryInfo.KIND_PPS && BatteryInfo.chargerKind(true, "pd") == BatteryInfo.KIND_PD
                && BatteryInfo.chargerKind(true, "HVDCP_3P5") == BatteryInfo.KIND_QC && BatteryInfo.chargerKind(true, "DCP") == BatteryInfo.KIND_STANDARD
                && BatteryInfo.chargerKind(true, "SDP") == BatteryInfo.KIND_USB && BatteryInfo.chargerKind(true, "USB_FLOAT") == BatteryInfo.KIND_UNKNOWN
                && BatteryInfo.chargerKind(true, null) == BatteryInfo.KIND_UNKNOWN, "charger: jenis");
        check(BatteryInfo.chargerWatts(true, 120) == 120 && BatteryInfo.chargerWatts(false, 120) == U
                && BatteryInfo.chargerWatts(true, 0) == U && BatteryInfo.chargerWatts(true, 9999) == U, "charger: watt");
        check(BatteryInfo.formatVolts(4321).equals("4.32 V") && BatteryInfo.formatVolts(U).equals("-"), "format volt");
        check(BatteryInfo.formatWatts(12.34f).equals("12.3 W") && BatteryInfo.formatWatts(Float.NaN).equals("-"), "format watt");
        check(BatteryInfo.formatTempC(BatteryInfo.tempC(364)).equals("36.4°C") && BatteryInfo.formatTempC(BatteryInfo.tempC(U)).equals("-"), "format suhu");
        check(BatteryInfo.minutesLeft(90_000) == 2 && BatteryInfo.minutesLeft(1) == 1 && BatteryInfo.minutesLeft(-1) == U, "sisa waktu cas");
        check(BatteryInfo.chargeTarget(ChargePolicy.MODE_NORMAL, 85) == 100
                && BatteryInfo.chargeTarget(ChargePolicy.MODE_OPTIMAL80, 85) == 80
                && BatteryInfo.chargeTarget(ChargePolicy.MODE_LIMIT, 85) == 85
                && BatteryInfo.chargeTarget(ChargePolicy.MODE_LIMIT, 20) == ChargePolicy.MIN_LIMIT, "target cas per mode");
        check(BatteryInfo.minutesToFull(20, 265) == 20 && BatteryInfo.minutesToFull(20, U) == 20, "penuh: perkiraan Android saat mengisi");
        check(BatteryInfo.minutesToFull(20, 12) == U && BatteryInfo.minutesToFull(20, -300) == U, "penuh: disembunyikan saat bypass/terpakai");
        // ingres: 1956 mAh per rangkaian seri; 50% -> 85% = 684,6 mAh, di 6000 mA = 6,8 menit
        check(BatteryInfo.minutesToTarget(50, 85, 1956, 6000) == 7, "sampai batas: 50->85% di 6 A");
        check(BatteryInfo.minutesToTarget(84, 85, 1956, 265) == 5, "sampai batas: 1% di 265 mA");
        check(BatteryInfo.minutesToTarget(85, 85, 1956, 2000) == U && BatteryInfo.minutesToTarget(90, 85, 1956, 2000) == U, "sampai batas: sudah di batas");
        check(BatteryInfo.minutesToTarget(70, 85, 1956, 10) == U && BatteryInfo.minutesToTarget(70, 85, 1956, -500) == U
                && BatteryInfo.minutesToTarget(70, 85, 1956, U) == U, "sampai batas: ditahan/bypass/terpakai");
        check(BatteryInfo.minutesToTarget(70, 85, U, 2000) == U && BatteryInfo.minutesToTarget(-1, 85, 1956, 2000) == U, "sampai batas: angka tidak ada");
        check(BatteryInfo.minutesToTarget(50, 95, 1956, 31) == U, "sampai batas: lebih dari sehari");
    }
    private static void cool() {
        int N = CoolCharge.NORMAL, H = CoolCharge.HOT, V = CoolCharge.VERY_HOT;
        check(CoolCharge.decide(true, true, 39.9f, 40, N) == N, "dingin: di bawah batas normal");
        check(CoolCharge.decide(true, true, 40f, 40, N) == H, "dingin: tepat batas -> panas");
        check(CoolCharge.decide(true, true, 44f, 40, N) == V, "dingin: batas+4 -> sangat panas");
        check(CoolCharge.decide(true, true, 44f, 40, H) == V, "dingin: panas naik ke sangat panas");
        check(CoolCharge.decide(true, true, 42.5f, 40, V) == V, "dingin: histeresis sangat panas");
        check(CoolCharge.decide(true, true, 41.9f, 40, V) == H, "dingin: sangat panas turun ke panas");
        check(CoolCharge.decide(true, true, 39f, 40, V) == H, "dingin: sangat panas di bawah batas tetap panas");
        check(CoolCharge.decide(true, true, 38.5f, 40, H) == H, "dingin: histeresis panas");
        check(CoolCharge.decide(true, true, 38f, 40, H) == N, "dingin: batas-2 kembali normal");
        check(CoolCharge.decide(false, true, 50f, 40, V) == N, "dingin: mati -> normal");
        check(CoolCharge.decide(true, false, 50f, 40, V) == N, "dingin: tanpa charger -> normal");
        check(CoolCharge.decide(true, true, Float.NaN, 40, H) == H && CoolCharge.decide(true, true, Float.NaN, 40, 7) == N,
                "dingin: suhu tak diketahui pertahankan tingkat");
        check(CoolCharge.decide(true, true, 36f, 20, N) == H, "dingin: batas dijepit ke 36");
        check(CoolCharge.clampTemp(99) == CoolCharge.MAX_TEMP && CoolCharge.clampTemp(40) == 40, "dingin: clampTemp");
        check(CoolCharge.fccUa(H) == 3_000_000 && CoolCharge.fccUa(V) == 1_500_000 && CoolCharge.fccUa(N) == -1, "dingin: arus");
    }
    private static void services() {
        String gk = "org.ingres.gamekeys/org.ingres.gamekeys.service.AccessibilityService";
        String other = "com.x/com.x.A11y";
        check(ServiceList.set(null, gk, true).equals(gk) && ServiceList.set("null", gk, true).equals(gk)
                && ServiceList.set("", gk, true).equals(gk), "a11y: nyalakan dari kosong");
        check(ServiceList.set(other, gk, true).equals(other + ":" + gk), "a11y: tambah di akhir");
        check(ServiceList.set(other + ":" + gk, gk, true).equals(other + ":" + gk), "a11y: tidak dobel");
        check(ServiceList.set(gk + ":" + other + ":" + gk, gk, false).equals(other), "a11y: matikan semua salinan");
        check(ServiceList.set("org.ingres.gamekeys/.service.AccessibilityService:" + other, gk, false).equals(other), "a11y: bentuk singkat");
        check(ServiceList.set(gk, gk, false).equals(""), "a11y: kosong setelah dimatikan");
        check(ServiceList.set(other + "::" + other, gk, false).equals(other), "a11y: rapikan daftar");
        check(ServiceList.contains("a/b.C:org.ingres.gamekeys/.service.AccessibilityService", gk)
                && !ServiceList.contains(other, gk) && !ServiceList.contains(null, gk), "a11y: contains");
    }
    private static void power() {
        int N = ChargeCurrent.NO_LIMIT;
        check(ChargeCurrent.powerCapUa(true, 60) == 6_000_000 && ChargeCurrent.powerCapMa(60) == 6000, "daya: 60 W = 6000 mA");
        check(ChargeCurrent.powerCapUa(false, 60) == N, "daya: mati = tanpa batas");
        check(ChargeCurrent.DEFAULT_W == 100 && ChargeCurrent.powerCapMa(ChargeCurrent.DEFAULT_W) == 10000, "daya: bawaan 100 W = 10000 mA");
        check(ChargeCurrent.clampWatts(5) == 20 && ChargeCurrent.clampWatts(500) == 100 && ChargeCurrent.clampWatts(64) == 60, "daya: jepit & langkah 10");
        check(ChargeCurrent.target(true, false, N, 6_000_000).equals("6000000"), "fcc: batas daya saja");
        check(ChargeCurrent.target(true, false, 3_000_000, 6_000_000).equals("3000000"), "fcc: cas dingin lebih ketat");
        check(ChargeCurrent.target(true, false, 3_000_000, 2_000_000).equals("2000000"), "fcc: batas daya lebih ketat");
        check(ChargeCurrent.target(true, true, 3_000_000, 2_000_000).equals("0"), "fcc: bypass menang");
        check(ChargeCurrent.target(false, false, 3_000_000, 6_000_000) == null, "fcc: tanpa charger dilepas");
        check(ChargeCurrent.target(true, false, N, N) == null, "fcc: tanpa batas dilepas");
    }
    private static void triggers() {
        String T = TriggerAction.TORCH, N = TriggerAction.NONE;
        check(TriggerAction.forKey(TriggerAction.KEY_UPPER, false, T, N).equals(T), "bahu: atas -> senter");
        check(TriggerAction.forKey(TriggerAction.KEY_LOWER, false, T, TriggerAction.MEDIA).equals(TriggerAction.MEDIA), "bahu: bawah -> media");
        check(TriggerAction.forKey(TriggerAction.KEY_UPPER, true, T, T).equals(N), "bahu: di game diserahkan ke GameKeys");
        check(TriggerAction.forKey(25, false, T, T).equals(N), "bahu: tombol lain (volume) tidak disentuh");
        check(TriggerAction.forKey(TriggerAction.KEY_UPPER, false, "ngawur", N).equals(N) && TriggerAction.normalize(null).equals(N), "bahu: aksi tak dikenal");
        check(TriggerAction.isTriggerKey(131) && TriggerAction.isTriggerKey(132) && !TriggerAction.isTriggerKey(133), "bahu: kode tombol");
        check(TriggerAction.volumeStream(2) == TriggerAction.STREAM_CALL, "bahu: telepon seluler -> volume panggilan");
        check(TriggerAction.volumeStream(3) == TriggerAction.STREAM_CALL, "bahu: WhatsApp -> volume panggilan");
        check(TriggerAction.volumeStream(0) == TriggerAction.STREAM_MEDIA && TriggerAction.volumeStream(1) == TriggerAction.STREAM_MEDIA, "bahu: di luar telepon -> volume media");
    }

    private static BatteryLog.Sample smp(long min, int lvl, int t, int ma, boolean plug, boolean scr) {
        return new BatteryLog.Sample(min * 60_000L, lvl, t, ma, plug, scr);
    }

    private static void batteryLog() {
        BatteryLog.Sample a = smp(1, 50, 365, -300, false, true);
        check(BatteryLog.Sample.decode(a.encode()).encode().equals(a.encode()), "riwayat: simpan/baca baris");
        check(BatteryLog.Sample.decode("1,2,3") == null && BatteryLog.Sample.decode("x,1,1,1,1,1") == null && BatteryLog.Sample.decode(null) == null, "riwayat: baris rusak");
        java.util.List<BatteryLog.Sample> l = new java.util.ArrayList<>();
        l.add(smp(0, 40, 330, -200, false, true));
        l.add(smp(1, 40, 340, 4000, true, true));
        l.add(smp(20, 70, 420, 5000, true, false));
        l.add(smp(40, 90, 400, 1500, true, false));
        l.add(smp(41, 90, 390, -100, false, false));
        l.add(smp(100, 85, 330, 4000, true, true));   // sesi 1 menit: dibuang
        l.add(smp(101, 86, 330, 4000, true, true));
        l.add(smp(102, 86, 330, -100, false, true));
        java.util.List<BatteryLog.Session> ss = BatteryLog.sessions(l);
        check(ss.size() == 1, "riwayat: satu sesi (sesi pendek dibuang)");
        BatteryLog.Session s0 = ss.get(0);
        check(s0.levelStart == 40 && s0.levelEnd == 90 && s0.maxTemp10 == 420 && s0.maxCurrentMa == 5000, "riwayat: isi sesi");
        check(s0.durationMs() == 39 * 60_000L, "riwayat: durasi sesi");
        // Jeda panjang memutus sesi.
        java.util.List<BatteryLog.Sample> g = new java.util.ArrayList<>();
        g.add(smp(0, 10, 300, 3000, true, true));
        g.add(smp(10, 30, 300, 3000, true, true));
        g.add(smp(500, 60, 300, 3000, true, true));
        g.add(smp(510, 80, 300, 3000, true, true));
        check(BatteryLog.sessions(g).size() == 2 && BatteryLog.sessions(g).get(0).levelStart == 60, "riwayat: jeda memutus sesi, terbaru di depan");
        // Pemakaian layar mati: 4% dalam 2 jam = 2%/jam.
        java.util.List<BatteryLog.Sample> d = new java.util.ArrayList<>();
        d.add(smp(0, 80, 300, -50, false, false));
        d.add(smp(60, 78, 300, -50, false, false));
        d.add(smp(120, 76, 300, -50, false, false));
        d.add(smp(130, 70, 300, -900, false, true));  // layar nyala: tidak dihitung
        check(Math.abs(BatteryLog.idleDrainPerHour(d) - 2.0) < 1e-9, "riwayat: pemakaian layar mati");
        java.util.List<BatteryLog.Sample> few = new java.util.ArrayList<>();
        few.add(smp(0, 80, 300, -50, false, false));
        few.add(smp(10, 80, 300, -50, false, false));
        check(Double.isNaN(BatteryLog.idleDrainPerHour(few)), "riwayat: data layar mati belum cukup");
        long now = 10L * 24 * 60 * 60 * 1000;
        java.util.List<BatteryLog.Sample> t = new java.util.ArrayList<>();
        t.add(new BatteryLog.Sample(now - BatteryLog.KEEP_MS - 1, 1, 1, 1, false, false));
        t.add(new BatteryLog.Sample(now - 1000, 1, 1, 1, false, false));
        check(BatteryLog.trim(t, now).size() == 1, "riwayat: buang sampel lama");
    }

    private static void backup() {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("cool_charge", true);
        m.put("cool_charge_temp", 42);
        m.put("games", "com.a.b,com.c.d");
        m.put("note", "baris1\nbaris2 \\ akhir".replace("\\n", "\n"));
        String txt = BackupCodec.encode(m);
        check(txt.startsWith(BackupCodec.HEADER), "cadangan: kepala file");
        java.util.Map<String, Character> allow = new java.util.HashMap<>();
        allow.put("cool_charge", 'b');
        allow.put("cool_charge_temp", 'i');
        allow.put("games", 's');
        allow.put("note", 's');
        java.util.Map<String, Object> back = BackupCodec.decode(txt, allow);
        check(back.equals(m), "cadangan: simpan lalu pulihkan sama");
        allow.remove("note");
        check(!BackupCodec.decode(txt, allow).containsKey("note"), "cadangan: kunci tak dikenal diabaikan");
        allow.put("cool_charge", 'i');
        check(!BackupCodec.decode(txt, allow).containsKey("cool_charge"), "cadangan: tipe salah diabaikan");
        check(BackupCodec.decode("bukan cadangan", allow) == null, "cadangan: file lain ditolak");
        check(BackupCodec.decode(BackupCodec.HEADER + "\r\ni:cool_charge_temp=40\r\ni:x=\n".replace("\\r","\r"), allow) != null, "cadangan: baris CRLF");
    }

    /** Bagian di luar setelan Ingres Parts: DPI, CPU/GPU, LED, warna, foto. */
    private static void backupParts() {
        java.util.Map<String, Character> allow = new java.util.HashMap<>();
        allow.put("games", 's');
        java.util.Map<String, Character> all = BackupParts.allowed(allow);
        check(all.size() == 6 && all.get(BackupParts.DPI) == 's' && all.get("games") == 's' && allow.size() == 1, "cadangan: kunci bagian lain");
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("games", "a.b");
        m.put(BackupParts.DPI, "com.android.chrome=280:600:100;a.b=0:0:110");
        m.put(BackupParts.PERF, "#enabled=1\ncom.x=c0max=1804800;gmax=500\n");
        m.put(BackupParts.PHOTO, "/9j/4AAQ+w==");
        String txt = BackupCodec.encode(m);
        java.util.Map<String, Object> back = BackupCodec.decode(txt, all);
        check(back.equals(m), "cadangan: semua bagian utuh");
        check(BackupParts.settingsOnly(back).size() == 1 && back.size() == 4, "cadangan: setelan saja");
        check(BackupParts.part(back, BackupParts.LEDS) == null, "cadangan: bagian tidak ada = null");
        check("com.android.chrome=280:600:100;a.b=0:0:110".equals(PerAppDpi.encode(PerAppDpi.decode(BackupParts.part(back, BackupParts.DPI)))), "cadangan: DPI utuh");
        check(BackupCodec.decode(txt, allow).size() == 1, "cadangan: versi lama mengabaikan bagian baru");
        // DPI kosong tetap tertulis: pulih = hapus semua.
        m.put(BackupParts.DPI, "");
        check("".equals(BackupParts.part(BackupCodec.decode(BackupCodec.encode(m), all), BackupParts.DPI)), "cadangan: DPI kosong");
        java.util.Map<String, PerAppDpi.Setting> a = PerAppDpi.decode("x=280:0:0;y=300:0:0;z=0:0:110");
        java.util.Map<String, PerAppDpi.Setting> b = PerAppDpi.decode("x=280:0:0;y=320:0:0;w=0:600:0");
        check(PerAppDpi.changed(a, b).equals(new java.util.HashSet<>(java.util.Arrays.asList("y", "z", "w"))), "DPI: paket yang berubah");
        check(PerAppDpi.changed(a, a).isEmpty(), "DPI: tidak ada yang berubah");
    }

    private static void colorModes() {
        java.util.List<ColorModes.Mode> m = ColorModes.available(new int[] {258, 256, 257, 269}, new String[] {"Vivid", "Saturated", "Standard", "Original"}, new int[] {256, 258, 269});
        check(m.size() == 3 && m.get(0).label.equals("Vivid") && m.get(2).value == 269, "warna: hanya mode yang tersedia");
        check("Saturated".equals(ColorModes.labelOf(m, 256)) && ColorModes.labelOf(m, 999) == null, "warna: label");
        check(ColorModes.available(null, null, null).isEmpty(), "warna: tanpa data");
    }
    private static void hotBypass() {
        HotBypass h = new HotBypass();
        long M = HotBypass.MIN_HOLD_MS;
        check(!h.update(true, true, 41.9f, 42, 0), "hb: di bawah batas");
        check(h.update(true, true, 42.0f, 42, 1000), "hb: sampai batas");
        check(h.update(true, true, 38.5f, 42, 2000), "hb: belum 3 derajat turun");
        check(h.update(true, true, 39.0f, 42, 1000 + M - 1), "hb: belum 2 menit");
        check(!h.update(true, true, 39.0f, 42, 1000 + M), "hb: dingin lagi");
        check(h.update(true, true, 45f, 42, 0) && h.update(true, true, Float.NaN, 42, 5000), "hb: suhu tak terbaca tetap");
        check(!h.update(true, false, 45f, 42, 6000), "hb: dicabut");
        check(!h.update(false, true, 45f, 42, 7000), "hb: mati");
        check(HotBypass.clamp(10) == HotBypass.MIN_C && HotBypass.clamp(99) == HotBypass.MAX_C, "hb: batas dijepit");
    }

    private static void tempWarning() {
        TempWarning w = new TempWarning();
        check(!w.update(true, 44.9f, 45), "tw: belum");
        check(w.update(true, 45.0f, 45), "tw: peringatan");
        check(!w.update(true, 47f, 45), "tw: tidak mengulang");
        check(!w.update(true, 42.5f, 45), "tw: belum turun 3");
        check(!w.update(true, 42.0f, 45), "tw: rearm");
        check(w.update(true, 45.5f, 45), "tw: peringatan lagi");
        check(!w.update(true, Float.NaN, 45), "tw: tak terbaca");
        check(!w.update(false, 50f, 45) && w.update(true, 50f, 45), "tw: dimatikan lalu nyala");
    }

    private static void chargeNotice() {
        final int N = ChargeNotice.NONE, C = ChargeNotice.CHARGING, DN = ChargeNotice.DONE_NEW, D = ChargeNotice.DONE;
        ChargeNotice n = new ChargeNotice();
        check(n.update(true, false, false, 40, 100, false, false, 0) == N && !n.active(), "cn: tidak dicolok");
        check(n.update(true, true, false, 40, 100, false, false, 0) == C && n.active() && n.startLevel() == 40, "cn: dicolok");
        check(n.update(true, true, false, 99, 100, false, false, 60_000) == C, "cn: 99% masih mengisi");
        check(n.update(true, true, false, 100, 100, false, false, 3_600_000) == DN, "cn: penuh sekali");
        check(n.charged() && n.doneLevel() == 100 && n.chargedMinutes() == 60, "cn: ringkasan 40->100 60 menit");
        check(n.update(true, true, false, 100, 100, false, false, 3_700_000) == D, "cn: tidak mengulang");
        check(n.update(true, true, false, 99, 100, false, false, 3_800_000) == D, "cn: turun 99 tetap selesai");
        check(n.update(true, false, false, 99, 100, false, false, 3_900_000) == N && !n.active(), "cn: dicabut");
        check(n.update(true, true, false, 100, 100, false, false, 4_000_000) == DN && !n.charged(), "cn: colok di 100%");
        n.update(true, false, false, 100, 100, false, false, 0);

        // Batas kustom 80: ditahan input_suspend, cabutan sesaat bukan cabutan pengguna.
        check(n.update(true, true, false, 70, 80, false, false, 0) == C, "cn: batas mengisi");
        check(n.update(true, true, false, 80, 80, true, false, 600_000) == DN && n.chargedMinutes() == 10, "cn: batas tercapai");
        check(n.update(true, false, true, 80, 80, true, false, 610_000) == D && n.active(), "cn: cabutan sesaat");
        check(n.update(true, true, false, 76, 80, true, false, 900_000) == D, "cn: turun dalam jeda");
        check(n.update(true, true, false, 75, 80, false, false, 1_000_000) == D, "cn: cas lanjut tanpa notifikasi lagi");
        check(n.update(true, true, false, 80, 80, true, false, 1_200_000) == D, "cn: batas lagi tidak mengulang");
        check(n.update(true, true, false, 80, 100, false, false, 1_300_000) == C, "cn: tujuan dinaikkan, mengisi lagi");
        check(n.update(true, true, false, 100, 100, false, false, 2_000_000) == DN, "cn: tujuan baru tercapai");
        n.update(true, false, false, 100, 100, false, false, 0);

        // Cabutan sesaat sebelum selesai tetap mengisi; cabutan lain mengakhiri.
        check(n.update(true, true, false, 50, 80, false, false, 0) == C, "cn: mulai");
        check(n.update(true, false, true, 50, 80, false, false, 1000) == C, "cn: sesaat tetap mengisi");
        check(n.update(true, false, false, 50, 80, false, false, 20_000) == N, "cn: cabut sungguhan");
        check(n.update(true, false, true, 50, 80, false, false, 21_000) == N, "cn: sesaat tanpa colokan");

        // Bypass tidak pernah selesai; Optimal 80; level belum diketahui; sakelar mati.
        check(n.update(true, true, false, 90, 80, false, true, 0) == C, "cn: bypass di atas tujuan");
        check(n.update(true, true, false, 90, 80, false, false, 1000) == DN, "cn: bypass berhenti, sudah lewat tujuan");
        n.update(true, false, false, 0, 80, false, false, 0);
        check(n.update(true, true, false, -1, 100, false, false, 0) == C && n.startLevel() == -1, "cn: level belum ada");
        check(n.update(true, true, false, 30, 100, false, false, 1000) == C && n.startLevel() == 30, "cn: level datang");
        check(n.update(false, true, false, 30, 100, false, false, 2000) == N && !n.active(), "cn: dimatikan");
        check(n.update(true, true, false, 31, 100, false, false, 3000) == C && n.startLevel() == 31, "cn: dinyalakan lagi");
    }

    private static void cacheClean() {
        check(CacheClean.normalize(null).equals(CacheClean.OFF), "cache: null = mati");
        check(CacheClean.normalize("weekly").equals(CacheClean.WEEKLY), "cache: mingguan dikenali");
        check(CacheClean.normalize("hourly").equals(CacheClean.OFF), "cache: nilai asing = mati");
        check(CacheClean.intervalMs(CacheClean.OFF) == 0, "cache: mati tanpa job");
        check(CacheClean.intervalMs(CacheClean.DAILY) == CacheClean.DAY_MS, "cache: harian 24 jam");
        check(CacheClean.intervalMs(CacheClean.WEEKLY) == 7 * CacheClean.DAY_MS, "cache: mingguan 7 hari");
        check(CacheClean.flexMs(CacheClean.DAILY) == CacheClean.DAY_MS / 2, "cache: kelonggaran setengah periode");
        // JobScheduler: kelonggaran minimal 5 menit dan tidak melebihi periode.
        for (String k : CacheClean.SCHEDULES) {
            long iv = CacheClean.intervalMs(k);
            if (iv > 0) check(CacheClean.flexMs(k) >= 5 * 60 * 1000 && CacheClean.flexMs(k) <= iv, "cache: kelonggaran sah " + k);
        }
        check(!CacheClean.shouldClean(50L << 20, true, false), "cache: aplikasi dipakai dilewati");
        check(!CacheClean.shouldClean(0, false, false), "cache: kosong dilewati");
        check(CacheClean.shouldClean(100, false, false), "cache: manual walau kecil");
        check(!CacheClean.shouldClean(100, false, true), "cache: otomatis lewati yang kecil");
        check(CacheClean.shouldClean(CacheClean.AUTO_MIN_BYTES, false, true), "cache: otomatis mulai 1 MiB");
        check(!CacheClean.shouldClean(5L << 20, true, true), "cache: otomatis tidak sentuh yang dipakai");
    }

    private static void drainReport() {
        long H = 3_600_000L;
        DrainReport.Session s = new DrainReport.Session(1_000L, 1_000L + 4 * H, 80, 70, null);
        check(Math.abs(s.perHour() - 2.5) < 1e-9 && s.drop() == 10, "dr: per jam");
        check(DrainReport.worthKeeping(s) && DrainReport.shouldAlert(s), "dr: boros");
        DrainReport.Session ok = new DrainReport.Session(0, 8 * H, 90, 85, null);
        check(DrainReport.worthKeeping(ok) && !DrainReport.shouldAlert(ok), "dr: normal");
        check(!DrainReport.worthKeeping(new DrainReport.Session(0, 10 * 60_000L, 50, 49, null)), "dr: terlalu singkat");
        check(!DrainReport.worthKeeping(new DrainReport.Session(0, 2 * H, 50, 60, null)), "dr: naik = dicas");
        check(!DrainReport.shouldAlert(new DrainReport.Session(0, 50 * 60_000L, 50, 45, null)), "dr: kurang sejam");

        java.util.Map<Integer, Double> before = new java.util.HashMap<>();
        java.util.Map<Integer, Double> after = new java.util.HashMap<>();
        before.put(10100, 10.0); after.put(10100, 55.5);
        before.put(1000, 100.0); after.put(1000, 130.0);
        after.put(10200, 12.0);
        before.put(10300, 5.0); after.put(10300, 5.4);
        after.put(10400, 8.0);
        after.put(10500, 3.0);
        java.util.List<DrainReport.Entry> top = DrainReport.top(before, after, 3);
        check(top.size() == 3 && top.get(0).uid == 10100 && top.get(1).uid == 1000 && top.get(2).uid == 10200, "dr: urutan pelaku");
        check(Math.abs(top.get(0).mah - 45.5) < 1e-9, "dr: selisih mAh");
        check(DrainReport.top(null, after, 3).isEmpty(), "dr: tanpa snapshot");

        DrainReport.Session withTop = new DrainReport.Session(5, 5 + 2 * H, 60, 55, top);
        DrainReport.Session back = DrainReport.Session.decode(withTop.encode());
        check(back != null && back.levelOff == 60 && back.top.size() == 3 && back.top.get(0).uid == 10100, "dr: encode/decode");
        check(DrainReport.Session.decode("rusak") == null && DrainReport.Session.decode("1,2,3,4;x") != null, "dr: baris rusak");
        String text = "";
        for (int i = 0; i < DrainReport.KEEP + 5; i++) text = DrainReport.prepend(text, new DrainReport.Session(i, i + H, 50, 49, null));
        java.util.List<DrainReport.Session> list = DrainReport.decodeList(text);
        check(list.size() == DrainReport.KEEP && list.get(0).offAt == DrainReport.KEEP + 4, "dr: simpan terbaru");
    }

    private static void bypassGuard() {
        long T = BypassGuard.TICK_MS;
        // Berjalan: dua sampel diam berturut-turut.
        BypassGuard g = new BypassGuard();
        check(g.update(true, true, 60, 0) && g.state() == BypassGuard.CHECKING, "bg: mulai memeriksa");
        check(!g.sample(40, T), "bg: sampel diam 1");
        check(g.state() == BypassGuard.CHECKING, "bg: belum pasti");
        g.sample(-60, 2 * T);
        check(g.state() == BypassGuard.ACTIVE && g.bypassing(), "bg: aktif");
        check(g.update(true, true, 61, 3 * T) && g.state() == BypassGuard.ACTIVE, "bg: update tidak mengulang");
        // Firmware mengembalikan arus: dua sampel terisi = tulis ulang.
        check(!g.sample(1200, 4 * T), "bg: terisi 1 belum tulis ulang");
        check(g.sample(1300, 5 * T), "bg: terisi 2 tulis ulang");
        check(g.rewrites() == 1 && g.state() == BypassGuard.ACTIVE, "bg: tetap aktif");
        // Charger lemah: 6 sampel terkuras.
        for (int i = 0; i < 5; i++) g.sample(-900, (6 + i) * T);
        check(g.state() == BypassGuard.ACTIVE, "bg: belum lemah");
        g.sample(-900, 11 * T);
        check(g.state() == BypassGuard.WEAK_CHARGER && !g.bypassing(), "bg: charger lemah");
        check(!g.update(true, true, 60, 12 * T), "bg: lemah bertahan");
        check(!g.update(true, false, 60, 13 * T) && g.state() == BypassGuard.OFF, "bg: dicabut reset");
        check(g.update(true, true, 60, 14 * T) && g.state() == BypassGuard.CHECKING, "bg: colok lagi periksa lagi");

        // Tidak berpengaruh: tetap terisi, ditulis ulang langsung sampai CHECK_REWRITES kali, lalu
        // menyerah CHECK_MS setelah tulisan terakhir.
        long C = BypassGuard.CHECK_TICK_MS;
        BypassGuard n = new BypassGuard();
        n.update(true, true, 50, 0);
        check(n.tickMs() == C, "bg: memeriksa sampel cepat");
        int w = 0;
        long t = 0;
        for (int i = 0; i < BypassGuard.CHECK_REWRITES + 1; i++) {
            t += C;
            if (n.sample(2000, t)) w++;
        }
        check(w == BypassGuard.CHECK_REWRITES && n.state() == BypassGuard.CHECKING, "bg: tulis ulang langsung, terbatas");
        t += BypassGuard.CHECK_MS;
        check(!n.sample(2000, t) && n.state() == BypassGuard.NO_EFFECT, "bg: tidak berpengaruh");
        check(!n.update(true, true, 50, t + T), "bg: tidak berpengaruh bertahan");
        check(!n.update(false, true, 50, t + 2 * T) && n.update(true, true, 50, t + 3 * T), "bg: dimatikan lalu dicoba lagi");

        // Uji Lunaris 23/12/2026: tulisan FCC 0 pertama diabaikan charge pump, tulisan ulang berhasil.
        BypassGuard p = new BypassGuard();
        p.update(true, true, 70, 0);
        check(p.sample(4300, C), "bg: masih terisi langsung tulis ulang");
        p.sample(9, 2 * C);
        p.sample(9, 3 * C);
        check(p.state() == BypassGuard.ACTIVE && p.rewrites() == 1 && p.tickMs() == T, "bg: aktif setelah tulis ulang");

        // Baterai rendah: cas dulu sampai 20%.
        BypassGuard l = new BypassGuard();
        check(!l.update(true, true, 15, 0) && l.state() == BypassGuard.LOW_BATTERY, "bg: 15% dicas");
        check(!l.update(true, true, 19, T), "bg: 19% masih dicas");
        check(l.update(true, true, 20, 2 * T) && l.state() == BypassGuard.CHECKING, "bg: 20% bypass lagi");
        check(!l.update(true, true, -1, 3 * T) == false, "bg: level belum diketahui tetap");

        // Arus tidak terbaca: dianggap berjalan setelah batas waktu.
        BypassGuard u = new BypassGuard();
        u.update(true, true, 70, 0);
        u.sample(BatteryInfo.UNKNOWN, T);
        check(u.state() == BypassGuard.CHECKING, "bg: tak terbaca menunggu");
        u.sample(BatteryInfo.UNKNOWN, BypassGuard.CHECK_MS);
        check(u.state() == BypassGuard.ACTIVE, "bg: tak terbaca dianggap aktif");
        check(!new BypassGuard().update(false, true, 70, 0), "bg: tidak diminta");
        check(!new BypassGuard().sample(0, 0), "bg: sampel saat mati");
    }

    private static void toolboxPosition() {
        check(ToolboxPosition.sideFor(100, 2400).equals(ToolboxPosition.START), "tb: kiri");
        check(ToolboxPosition.sideFor(2300, 2400).equals(ToolboxPosition.END), "tb: kanan");
        check(ToolboxPosition.normalizeSide(null).equals(ToolboxPosition.END), "tb: bawaan kanan");
        check(ToolboxPosition.toPermille(0, 1080, 198) == 0, "tb: atas");
        check(ToolboxPosition.toPermille(882, 1080, 198) == 1000, "tb: bawah");
        check(ToolboxPosition.toPermille(5000, 1080, 198) == 1000, "tb: lewat bawah dijepit");
        check(ToolboxPosition.toPermille(-50, 1080, 198) == 0, "tb: lewat atas dijepit");
        check(ToolboxPosition.toY(500, 1080, 198) == 441, "tb: tengah");
        // Diputar: permil sama, y menyesuaikan tinggi layar.
        int p = ToolboxPosition.toPermille(441, 1080, 198);
        check(ToolboxPosition.toY(p, 2400, 198) == 1101, "tb: rotasi");
        check(ToolboxPosition.toY(2000, 1080, 198) == 882, "tb: permil dijepit");
        check(!ToolboxPosition.isDrag(3, 4, 8) && ToolboxPosition.isDrag(6, 8, 8), "tb: batas geser");
    }

    private static void gestureLock() {
        check(GestureLock.decode(GestureLock.NONE) == null, "gl: tidak dikunci");
        check(GestureLock.decode(null) == null, "gl: null");
        String[] a = GestureLock.decode(GestureLock.encode("1.2", "0.8"));
        check(a != null && "1.2".equals(a[0]) && "0.8".equals(a[1]), "gl: nilai asli kembali persis");
        String[] b = GestureLock.decode(GestureLock.encode(null, ""));
        check(b != null && b[0] == null && b[1] == null, "gl: setelan kosong dikosongkan lagi");
        check(!GestureLock.encode(null, null).isEmpty(), "gl: tersimpan walau kosong");
        String[] c = GestureLock.decode(GestureLock.encode("a;b", "1"));
        check(c != null && c[0] == null && "1".equals(c[1]), "gl: nilai aneh diabaikan");
        check(GestureLock.decode("rusak") == null, "gl: teks rusak");
    }

    private static void gameSession() {
        GameSession s = new GameSession("com.game.a", 0L, "gaming");
        s.battery(80, false);
        for (int i = 0; i < 99; i++) s.sample(120f, 60f, 35f, 30);
        s.sample(30f, 78f, 41f, 50);
        s.sample(0f, Float.NaN, Float.NaN, GameSession.NO_PING); // tanpa frame: diabaikan
        // Keluar game 30 detik lalu kembali: waktu di luar tidak dihitung, sampel diabaikan.
        s.pause(300_000L);
        s.sample(10f, 99f, 50f, 999);
        s.battery(50, true);
        check(!s.isRunning() && s.activeMs(400_000L) == 300_000L, "gs: jeda tidak dihitung");
        check(s.canResume(360_000L) && !s.canResume(360_001L), "gs: kembali dalam semenit = sesi sama");
        s.resume(330_000L);
        s.battery(70, false);
        GameSession.Summary r = s.finish(630_000L, 1_700_000_000_000L);
        check(r.durationMs == 600_000L, "gs: durasi 10 menit");
        check(Math.abs(r.avgFps - 119.1f) < 0.01f, "gs: rata-rata fps");
        check(r.lowFps == 30f, "gs: 1% terendah = sampel terendah");
        check(r.maxFps == 120f, "gs: fps maks");
        check(r.cpuMax == 78f && r.batMax == 41f, "gs: suhu maks tanpa sampel saat jeda");
        check(r.pingMs == 30, "gs: ping rata-rata dibulatkan");
        check(r.batteryUsed() == 10 && Math.abs(r.perHour() - 60.0) < 1e-9, "gs: baterai terpakai & per jam");
        check(r.worthReporting(), "gs: 10 menit dilaporkan");
        GameSession.Summary d = GameSession.Summary.decode(r.encode());
        check(d != null && d.pkg.equals("com.game.a") && d.durationMs == r.durationMs && d.lowFps == 30f
                && d.pingMs == 30 && "gaming".equals(d.profile) && d.endedAt == 1_700_000_000_000L, "gs: encode/decode");
        // Sempat dicas: persen terpakai tidak dihitung.
        GameSession c = new GameSession("com.game.b", 0L, null);
        c.battery(50, false);
        c.battery(55, true);
        GameSession.Summary rc = c.finish(60_000L, 1L);
        check(rc.batteryUsed() == -1 && Double.isNaN(rc.perHour()), "gs: dicas = tidak dihitung");
        check(!rc.worthReporting(), "gs: 1 menit tidak dilaporkan");
        check(Float.isNaN(rc.avgFps) && Float.isNaN(rc.lowFps) && rc.pingMs == GameSession.NO_PING, "gs: tanpa sampel");
        GameSession.Summary rd = GameSession.Summary.decode(rc.encode());
        check(rd != null && Float.isNaN(rd.avgFps) && rd.charged && rd.profile == null, "gs: NaN & tanpa profil tersimpan");
        check(GameSession.Summary.decode("rusak") == null && GameSession.Summary.decode(null) == null, "gs: baris rusak");
        // 1% terendah dari 300 sampel = rata-rata 3 terendah.
        float[] v = new float[300];
        for (int i = 0; i < v.length; i++) v[i] = 100f;
        v[10] = 10f; v[20] = 20f; v[30] = 30f; v[40] = 40f;
        check(GameSession.lowPercent(v, 300, 0.01f) == 20f, "gs: 1% dari 300 sampel");
        check(Float.isNaN(GameSession.lowPercent(v, 0, 0.01f)), "gs: tanpa sampel = NaN");
        // Daftar: terbaru dulu, paling banyak KEEP.
        String list = "";
        for (int i = 0; i < GameSession.KEEP + 3; i++) {
            list = GameSession.prepend(list, new GameSession.Summary("com.game.a", i, 180_000L, 60f, 50f, 60f, 70f,
                    35f, 90, 85, false, 20, "gaming"));
        }
        java.util.List<GameSession.Summary> all = GameSession.decodeList(list + "\nrusak\n");
        check(all.size() == GameSession.KEEP && all.get(0).endedAt == GameSession.KEEP + 2, "gs: daftar terbaru dulu");
        // Sampel maksimum dibatasi tanpa error, rata-rata tetap dari semua sampel.
        GameSession big = new GameSession("com.game.c", 0L, "gaming");
        for (int i = 0; i < GameSession.MAX_SAMPLES + 100; i++) big.sample(60f, 50f, 30f, GameSession.NO_PING);
        GameSession.Summary rb = big.finish(1L, 1L);
        check(rb.avgFps == 60f && rb.lowFps == 60f, "gs: sampel lewat batas aman");
    }

    private static void gameProfiles() {
        GameProfiles.Profile def = GameProfiles.Profile.DEFAULT;
        check(def.isDefault(), "gp: bawaan");
        check(GameProfiles.get(null, "com.game.a") == def, "gp: tanpa profil = bawaan");
        GameProfiles.Profile p = def.withThermal("performa").withColor(ColorModes.FOLLOW).withTouch(GameProfiles.OFF);
        java.util.Map<String, GameProfiles.Profile> m = new java.util.TreeMap<>();
        m.put("com.game.a", p);
        m.put("com.game.b", def); // bawaan tidak disimpan
        m.put("bukan paket", p.withOverlay(GameProfiles.ON));
        String enc = GameProfiles.encode(m);
        check(enc.equals("com.game.a=performa:-1:0:-1"), "gp: encode " + enc);
        java.util.Map<String, GameProfiles.Profile> d = GameProfiles.decode(enc + ";com.game.c=xx:-9:7:1;rusak;=a:1:1:1;com.game.d=gaming:a:1:1");
        check(d.size() == 2 && p.equals(d.get("com.game.a")), "gp: decode");
        GameProfiles.Profile c = d.get("com.game.c");
        check(c != null && GameProfiles.THERMAL_GAME.equals(c.thermal) && c.color == GameProfiles.COLOR_GAME
                && c.touch == GameProfiles.SWITCH_GAME && c.overlay == GameProfiles.ON, "gp: isian aneh dirapikan");
        check(GameProfiles.thermalKey(def, "gaming").equals("gaming"), "gp: thermal ikut mode game");
        check(GameProfiles.thermalKey(p, "gaming").equals("performa"), "gp: thermal per game");
        check(GameProfiles.thermalKey(def.withThermal(ThermalProfile.KEY_FOLLOW), "gaming").equals(ThermalProfile.KEY_FOLLOW),
                "gp: thermal ikut profil utama");
        check(ThermalProfile.effective("harian", true, GameProfiles.thermalKey(p, "gaming")) == ThermalProfile.PERFORMA,
                "gp: profil efektif");
        check(GameProfiles.colorMode(def, 3) == 3 && GameProfiles.colorMode(p, 3) == ColorModes.FOLLOW, "gp: warna");
        check(GameProfiles.flag(GameProfiles.SWITCH_GAME, true) && !GameProfiles.flag(GameProfiles.OFF, true)
                && GameProfiles.flag(GameProfiles.ON, false), "gp: sakelar");
        check(GameProfiles.toggled(GameProfiles.ON) == GameProfiles.OFF && GameProfiles.toggled(GameProfiles.OFF) == GameProfiles.ON
                && GameProfiles.toggled(GameProfiles.SWITCH_GAME) == GameProfiles.SWITCH_GAME, "gp: balik sakelar");
        check(GameProfiles.decode(null).isEmpty() && GameProfiles.encode(null).isEmpty(), "gp: kosong");
        // Isian crosshair (ke-5): hanya ditulis bila bukan ikut Mode game; format lama tetap terbaca.
        GameProfiles.Profile x = def.withCrosshair(GameProfiles.ON);
        check(!x.isDefault() && !x.equals(def), "gp: crosshair bukan bawaan");
        java.util.Map<String, GameProfiles.Profile> mx = new java.util.TreeMap<>();
        mx.put("com.game.x", x);
        mx.put("com.game.a", p);
        String ex = GameProfiles.encode(mx);
        check(ex.equals("com.game.a=performa:-1:0:-1;com.game.x=game:-2:-1:-1:1"), "gp: encode crosshair " + ex);
        java.util.Map<String, GameProfiles.Profile> dx = GameProfiles.decode(ex + ";com.game.y=game:-2:-1:-1:9;com.game.z=game:-2:-1:-1:0:0");
        check(dx.size() == 2 && x.equals(dx.get("com.game.x")) && p.equals(dx.get("com.game.a")), "gp: decode crosshair");
        check(dx.get("com.game.a").crosshair == GameProfiles.SWITCH_GAME, "gp: format lama = crosshair ikut mode game");
        check(x.withThermal("gaming").crosshair == GameProfiles.ON && p.withCrosshair(GameProfiles.OFF).touch == GameProfiles.OFF,
                "gp: with* membawa crosshair");
    }

    private static void gameTuning() {
        GameTuning.Tuning d = GameTuning.Tuning.DEFAULT;
        check(d.isDefault() && d.scale() == 1f, "gt: bawaan");
        GameTuning.Tuning t = d.withRes(70).withFps(60);
        check(!t.isDefault() && Math.abs(t.scale() - 0.7f) < 1e-6 && t.fps == 60, "gt: nilai");
        check(d.withRes(55).res == 100 && d.withFps(144).fps == 0, "gt: nilai tak dikenal -> bawaan");
        check(d.nextRes().res == 90 && d.withRes(50).nextRes().res == 100, "gt: resolusi berputar");
        check(d.nextFps().fps == 30 && d.withFps(120).nextFps().fps == 0, "gt: fps berputar");
        java.util.Map<String, GameTuning.Tuning> m = new java.util.TreeMap<>();
        m.put("com.game.a", t);
        m.put("com.game.b", d);
        m.put("bukan paket", t);
        String enc = GameTuning.encode(m);
        check(enc.equals("com.game.a=70:60"), "gt: encode " + enc);
        java.util.Map<String, GameTuning.Tuning> back = GameTuning.decode(enc + ";com.game.c=100:0;com.game.d=x:1;rusak;com.game.e=55:144");
        check(back.size() == 1 && t.equals(back.get("com.game.a")), "gt: decode");
        check(GameTuning.get(back, "com.game.z") == d && GameTuning.get(null, null) == d, "gt: tanpa setelan = bawaan");
    }

    private static void screenTime() {
        java.util.TimeZone tz = java.util.TimeZone.getTimeZone("Asia/Makassar");
        long day = BatteryLog.dayStart(1_766_000_000_000L, tz);
        long h = 3_600_000L;
        java.util.List<BatteryLog.Sample> s = new java.util.ArrayList<>();
        // Kemarin 22:00-23:00 nyala, hari ini 07:00-08:30 nyala, 12:00 nyala sampai sekarang (13:00).
        s.add(new BatteryLog.Sample(day - 2 * h, 90, 300, 0, false, true));
        s.add(new BatteryLog.Sample(day - h, 85, 300, 0, false, false));
        s.add(new BatteryLog.Sample(day + h, 84, 300, 0, false, false)); // selang 2 jam, layar mati
        s.add(new BatteryLog.Sample(day + 7 * h, 80, 300, 0, false, true));
        s.add(new BatteryLog.Sample(day + 8 * h + h / 2, 70, 300, 0, false, false));
        s.add(new BatteryLog.Sample(day + 12 * h, 68, 300, 0, false, true));
        long now = day + 13 * h;
        check(BatteryLog.screenOnMs(s, day, now, now) == 2 * h + h / 2, "st: hari ini 2,5 jam");
        long[] per = BatteryLog.screenOnPerDay(s, now, tz, 3);
        check(per.length == 3 && per[2] == 2 * h + h / 2 && per[1] == h && per[0] == 0, "st: per hari");
        // Selang lebih dari 3 jam (HP mati) tidak dihitung walau layar nyala.
        java.util.List<BatteryLog.Sample> g = new java.util.ArrayList<>();
        g.add(new BatteryLog.Sample(day, 50, 300, 0, false, true));
        g.add(new BatteryLog.Sample(day + 5 * h, 50, 300, 0, false, true));
        check(BatteryLog.screenOnMs(g, day, day + 5 * h, day + 5 * h) == 0, "st: selang putus");
        check(BatteryLog.dayStart(day + 23 * h, tz) == day, "st: awal hari");
        java.util.List<BatteryLog.Sample> c = new java.util.ArrayList<>();
        c.add(new BatteryLog.Sample(day, 40, 300, 1000, true, true));
        c.add(new BatteryLog.Sample(day + h, 100, 300, 0, true, false));
        c.add(new BatteryLog.Sample(day + 2 * h, 100, 300, 0, false, true));
        c.add(new BatteryLog.Sample(day + 3 * h, 90, 300, 0, false, true));
        check(BatteryLog.lastUnplug(c) == day + 2 * h && BatteryLog.lastUnplug(s) == -1, "st: cabut charger terakhir");
        check(Math.abs(BatteryLog.activeDrainPerHour(c, day + 2 * h) - 10.0) < 1e-9, "st: %/jam layar nyala");
        check(Double.isNaN(BatteryLog.activeDrainPerHour(c, day + 3 * h)), "st: data kurang");
    }

    private static void dailyUsage() {
        java.util.Map<Integer, Double> r1 = new java.util.HashMap<>();
        r1.put(10100, 100.0);
        r1.put(10200, 50.0);
        DailyUsage.State st = DailyUsage.update(null, 20261218, r1);
        check(DailyUsage.today(st).isEmpty(), "du: titik awal hari");
        java.util.Map<Integer, Double> r2 = new java.util.HashMap<>();
        r2.put(10100, 130.0);
        r2.put(10200, 50.0);
        r2.put(10300, 12.0); // UID baru hari ini
        st = DailyUsage.update(st, 20261218, r2);
        java.util.Map<Integer, Double> t = DailyUsage.today(st);
        check(t.get(10100) == 30.0 && !t.containsKey(10200) && t.get(10300) == 12.0, "du: selisih hari ini " + t);
        // Statistik direset (cas penuh dicabut): angka turun, pemakaian lama disimpan.
        java.util.Map<Integer, Double> r3 = new java.util.HashMap<>();
        r3.put(10100, 5.0);
        r3.put(10300, 1.0);
        st = DailyUsage.update(st, 20261218, r3);
        t = DailyUsage.today(st);
        check(t.get(10100) == 35.0 && t.get(10300) == 13.0, "du: reset statistik " + t);
        DailyUsage.State back = DailyUsage.decode(DailyUsage.encode(st));
        check(back != null && back.day == 20261218 && DailyUsage.today(back).equals(t), "du: encode/decode " + DailyUsage.encode(st));
        // Hari berganti: mulai dari 0 lagi.
        st = DailyUsage.update(st, 20261219, r3);
        check(DailyUsage.today(st).isEmpty() && st.day == 20261219, "du: hari baru");
        java.util.List<java.util.Map.Entry<Integer, Double>> top = DailyUsage.top(t, 1, 0.5);
        check(top.size() == 1 && top.get(0).getKey() == 10100, "du: terbesar");
        check(DailyUsage.decode("rusak") == null && DailyUsage.decode(null) == null && DailyUsage.encode(null).isEmpty(), "du: rusak");
        check(DailyUsage.update(st, 20261219, null) == st, "du: bacaan gagal diabaikan");
    }

    private static void breakReminder() {
        check(BreakReminder.normalize(45) == 45 && BreakReminder.normalize(50) == 0, "br: pilihan");
        check(BreakReminder.delayMs(0, 0, 0) == -1, "br: mati");
        check(BreakReminder.delayMs(0, 0, 60) == 3_600_000L, "br: pertama 60 menit");
        check(BreakReminder.delayMs(0, 3_600_000L + 1000, 60) == 3_600_000L - 1000, "br: berikutnya di kelipatan");
        int[] hm = BreakReminder.hoursMinutes(95 * 60_000L);
        check(hm[0] == 1 && hm[1] == 35, "br: jam menit");
    }

    private static void crosshair() {
        Crosshair.Style d = Crosshair.Style.DEFAULT;
        check(Crosshair.Style.decode(d.encode()).equals(d), "ch: encode/decode bawaan " + d.encode());
        check(d.encode().equals("plus,8,2,4,00FF00,90,1,0,0,0"), "ch: format " + d.encode());
        Crosshair.Style s = d.withShape(Crosshair.CIRCLE).withSize(99).withThickness(0).withGap(-3).withColor(0xFFFF2D2D)
                .withOpacity(5).withOutline(false).withDot(true).withOffset(-999, 120);
        check(s.size == Crosshair.SIZE_MAX && s.thickness == Crosshair.THICK_MIN && s.gap == Crosshair.GAP_MIN
                && s.color == 0xFF2D2D && s.opacity == Crosshair.OPACITY_MIN && s.offsetX == -Crosshair.OFFSET_MAX
                && s.offsetY == 120 && !s.outline && s.dot, "ch: nilai dijepit");
        check(Crosshair.Style.decode(s.encode()).equals(s), "ch: encode/decode isian lain");
        check(Crosshair.Style.decode("segi,8,2,4,00FF00,90,1,0,0,0") == null && Crosshair.Style.decode("plus,8,2") == null
                && Crosshair.Style.decode("plus,a,2,4,00FF00,90,1,0,0,0") == null && Crosshair.Style.decode(null) == null,
                "ch: gaya rusak = null");
        check(Crosshair.Style.decodeOrDefault("rusak") == d, "ch: rusak -> bawaan");
        check(d.withShape("ngawur").shape.equals(Crosshair.PLUS), "ch: bentuk tak dikenal -> plus");
        check((d.argb() >>> 24) == 230 && (d.argb() & 0xFFFFFF) == 0x00FF00, "ch: argb");
        check((d.withOpacity(100).argb() >>> 24) == 255 && d.withOpacity(100).outlineAlpha() == 255, "ch: argb penuh");
        // Peta gaya per game.
        java.util.Map<String, Crosshair.Style> m = new java.util.TreeMap<>();
        m.put("com.game.b", s);
        m.put("com.game.a", d);
        m.put("bukan paket", d);
        String enc = Crosshair.encodeMap(m);
        check(enc.equals("com.game.a=" + d.encode() + ";com.game.b=" + s.encode()), "ch: encode peta " + enc);
        java.util.Map<String, Crosshair.Style> back = Crosshair.decodeMap(enc + ";com.game.c=rusak;=x;rusak");
        check(back.size() == 2 && back.get("com.game.b").equals(s), "ch: decode peta");
        check(Crosshair.decodeMap(null).isEmpty() && Crosshair.encodeMap(null).isEmpty(), "ch: peta kosong");
        // Geometri plus: 4 lengan dari celah 4 sampai 12, tebal 2 -> batas 12 + 1 + 1 (tepi).
        Crosshair.Geometry g = Crosshair.geometry(d);
        check(g.lines.length == 16 && g.circle == 0f && g.dot == 0f && g.stroke == 2f, "ch: plus 4 lengan");
        check(g.lines[0] == 4f && g.lines[2] == 12f && g.lines[13] == -4f && g.lines[15] == -12f, "ch: plus celah & panjang");
        check(g.extent == 14f, "ch: plus batas " + g.extent);
        check(Crosshair.windowPx(g, 3f, 0) == 86 && Crosshair.windowPx(g, 3f, 300) == 300, "ch: ukuran jendela");
        Crosshair.Geometry t = Crosshair.geometry(d.withShape(Crosshair.T));
        boolean up = false;
        for (int i = 1; i < t.lines.length; i += 2) up |= t.lines[i] < 0;
        check(t.lines.length == 12 && !up, "ch: T tanpa lengan atas");
        Crosshair.Geometry c = Crosshair.geometry(d.withShape(Crosshair.CIRCLE).withDot(true));
        check(c.lines.length == 0 && c.circle == 8f && c.dot > 0f && c.extent == 10f, "ch: lingkaran + titik");
        Crosshair.Geometry o = Crosshair.geometry(d.withShape(Crosshair.DOT).withDot(true).withSize(40));
        check(o.lines.length == 0 && o.circle == 0f && o.dot == 10f && o.extent == 11f, "ch: titik");
        Crosshair.Geometry xx = Crosshair.geometry(d.withShape(Crosshair.X).withGap(0));
        check(xx.lines.length == 16 && Math.abs(xx.lines[2] - 8f / (float) Math.sqrt(2)) < 1e-4, "ch: silang miring");
        check(!Crosshair.usesGap(Crosshair.CIRCLE) && Crosshair.usesGap(Crosshair.T) && !Crosshair.usesDot(Crosshair.DOT),
                "ch: isian yang berlaku");
        check(Crosshair.offsetDp(150, 3f) == 50 && Crosshair.offsetDp(-5000, 3f) == -Crosshair.OFFSET_MAX, "ch: geser dp");
    }

    private static void overlayPosition() {
        check(OverlayPosition.normalize(-5) == OverlayPosition.UNSET, "ov: negatif = bawaan");
        check(OverlayPosition.normalize(2000) == 1000, "ov: permil dijepit");
        check(!OverlayPosition.isSet(OverlayPosition.UNSET, 500), "ov: x belum diset");
        check(OverlayPosition.isSet(0, 0), "ov: pojok kiri atas sah");
        check(OverlayPosition.clampPx(-10, 1080, 300) == 0, "ov: lewat kiri dijepit");
        check(OverlayPosition.clampPx(2000, 1080, 300) == 780, "ov: lewat kanan dijepit");
        check(OverlayPosition.clampPx(400, 1080, 300) == 400, "ov: di dalam layar tetap");
        check(OverlayPosition.toPermille(780, 1080, 300) == 1000, "ov: kanan penuh");
        // Diputar: overlay di kanan bawah potret tetap di kanan bawah lanskap.
        int px = OverlayPosition.toPermille(780, 1080, 300);
        int py = OverlayPosition.toPermille(2340, 2400, 60);
        check(OverlayPosition.toPx(px, 2400, 300) == 2100, "ov: rotasi x");
        check(OverlayPosition.toPx(py, 1080, 60) == 1020, "ov: rotasi y");
        check(OverlayPosition.isDrag(6, 8, 8) && !OverlayPosition.isDrag(3, 4, 8), "ov: batas geser");
    }

    private static void gameSpace() {
        String v = "com.miHoYo.GenshinImpact=0;com.tencent.ig=2;;com.dts.freefireth";
        check(GameSpaceList.contains(v, "com.tencent.ig"), "gs: paket dengan mode");
        check(GameSpaceList.contains(v, "com.dts.freefireth"), "gs: paket tanpa mode");
        check(!GameSpaceList.contains(v, "com.tencent"), "gs: bukan awalan");
        check(!GameSpaceList.contains(null, "com.tencent.ig"), "gs: setelan kosong");
        check(!GameSpaceList.contains(v, ""), "gs: paket kosong");
        check(GameSpaceList.parse("").isEmpty(), "gs: string kosong");
        check(GameSpaceList.parse(" a=1 ; b ").size() == 2, "gs: spasi");
    }

    private static void gestures() {
        int U = TriggerAction.KEY_UPPER, L = TriggerAction.KEY_LOWER;
        TriggerGesture.Event tapU = ev(TriggerGesture.TAP, U), tapL = ev(TriggerGesture.TAP, L);
        TriggerGesture.Event holdU = ev(TriggerGesture.HOLD, U), combo = ev(TriggerGesture.COMBO, 0);
        check(TriggerAction.usesHold(TriggerAction.VOLUME) && !TriggerAction.usesHold(TriggerAction.TORCH), "gerak: volume pakai tahan");
        check(TriggerAction.normalize("volume").equals(TriggerAction.VOLUME) && TriggerAction.normalize("app").equals(TriggerAction.OPEN_APP), "gerak: aksi baru dikenal");

        // Tanpa kombinasi dan tanpa tahan: langsung saat ditekan.
        TriggerGesture g = new TriggerGesture();
        g.configure(false, false, false);
        check(g.onDown(U, 0).equals(java.util.List.of(tapU)), "gerak: tap langsung");
        check(g.onUp(U, 50).isEmpty() && g.nextTickAt() == -1, "gerak: lepas tanpa kejadian lagi");

        // Volume: tekan singkat = TAP saat dilepas, tahan = HOLD lalu berulang.
        g.configure(false, true, false);
        check(g.onDown(U, 1000).isEmpty() && g.nextTickAt() == 1000 + TriggerGesture.HOLD_MS, "gerak: volume menunggu");
        check(g.onUp(U, 1200).equals(java.util.List.of(tapU)), "gerak: volume tekan singkat = naik");
        g.onDown(U, 2000);
        check(g.tick(2000 + TriggerGesture.HOLD_MS).equals(java.util.List.of(holdU)), "gerak: tahan = turun");
        check(g.tick(2000 + TriggerGesture.HOLD_MS + 100).isEmpty(), "gerak: belum waktunya ulang");
        check(g.tick(2000 + TriggerGesture.HOLD_MS + TriggerGesture.REPEAT_MS).equals(java.util.List.of(holdU)), "gerak: tahan berulang");
        check(g.onUp(U, 3000).isEmpty(), "gerak: lepas setelah tahan tidak menaikkan");

        // Kombinasi: dua tombol dalam jendela = COMBO saja.
        g.reset();
        g.configure(true, false, false);
        check(g.onDown(U, 5000).isEmpty(), "gerak: kombinasi menunggu tombol kedua");
        check(g.onDown(L, 5000 + 100).equals(java.util.List.of(combo)), "gerak: kombinasi terdeteksi");
        check(g.tick(6000).isEmpty() && g.onUp(U, 6000).isEmpty() && g.onUp(L, 6010).isEmpty(), "gerak: setelah kombinasi tidak ada tap");
        // Tombol kedua terlambat: tap pertama jalan, tombol kedua diabaikan.
        g.onDown(U, 7000);
        check(g.tick(7000 + TriggerGesture.COMBO_MS).equals(java.util.List.of(tapU)), "gerak: tanpa tombol kedua = tap");
        check(g.onDown(L, 7300).isEmpty() && g.onUp(L, 7400).isEmpty(), "gerak: tombol kedua terlambat diabaikan");
        g.onUp(U, 7500);
        // Dilepas sebelum jendela habis = tap saat dilepas.
        g.onDown(L, 8000);
        check(g.onUp(L, 8050).equals(java.util.List.of(tapL)), "gerak: tekan cepat saat kombinasi aktif");
        // Kombinasi + volume di tombol atas.
        g.configure(true, true, false);
        g.onDown(U, 9000);
        check(g.onDown(L, 9050).equals(java.util.List.of(combo)), "gerak: kombinasi menang atas volume");
        g.onUp(U, 9500); g.onUp(L, 9500);
        g.onDown(U, 10000);
        check(g.tick(10000 + TriggerGesture.COMBO_MS).isEmpty(), "gerak: volume tidak tap setelah jendela kombinasi");
        check(g.tick(10000 + TriggerGesture.HOLD_MS).equals(java.util.List.of(holdU)), "gerak: volume tahan dengan kombinasi aktif");
        check(g.onDown(U, 10500).isEmpty(), "gerak: ulangan tombol diabaikan");
    }


    private static void calibration() {
        long t = 1_000_000_000L;
        Calibration.State s = Calibration.start(t);
        check(s.stage == Calibration.CHARGE_FULL && Calibration.active(s.stage), "kalibrasi: mulai di tahap cas");
        Calibration.Step st = Calibration.step(s, 90, true, t + 1000);
        check(st.event == Calibration.EV_NONE && st.state.fullSince == 0, "kalibrasi: belum 100");
        st = Calibration.step(st.state, 100, true, t + 2000);
        check(st.state.fullSince == t + 2000, "kalibrasi: 100 sambil dicas mulai tahan");
        check(Calibration.holdLeftMs(st.state, t + 2000) == Calibration.HOLD_MS, "kalibrasi: sisa tahan penuh");
        Calibration.Step mid = Calibration.step(st.state, 100, false, t + 3000);
        check(mid.state.fullSince == 0 && mid.state.stage == Calibration.CHARGE_FULL, "kalibrasi: dicabut saat tahan -> ulang tahan");
        st = Calibration.step(st.state, 100, true, t + 2000 + Calibration.HOLD_MS - 1);
        check(st.event == Calibration.EV_NONE, "kalibrasi: tahan belum cukup");
        st = Calibration.step(st.state, 100, true, t + 2000 + Calibration.HOLD_MS);
        check(st.event == Calibration.EV_NEXT && st.state.stage == Calibration.DRAIN, "kalibrasi: lanjut ke pakai sampai rendah");
        check(Calibration.holdLeftMs(st.state, t) == -1, "kalibrasi: tahap pakai tanpa tahan");
        long t2 = t + 2000 + Calibration.HOLD_MS;
        check(Calibration.step(st.state, 30, false, t2 + 1).event == Calibration.EV_NONE, "kalibrasi: 30% belum rendah");
        check(Calibration.step(st.state, -1, false, t2 + 1).event == Calibration.EV_NONE, "kalibrasi: level tak diketahui diam");
        st = Calibration.step(st.state, Calibration.LOW_LEVEL, false, t2 + 2);
        check(st.event == Calibration.EV_NEXT && st.state.stage == Calibration.RECHARGE, "kalibrasi: rendah -> cas lagi");
        st = Calibration.step(st.state, 100, true, t2 + 10);
        st = Calibration.step(st.state, 100, true, t2 + 10 + Calibration.HOLD_MS);
        check(st.event == Calibration.EV_DONE && st.state.stage == Calibration.OFF, "kalibrasi: selesai");
        Calibration.Step ex = Calibration.step(Calibration.start(t), 50, true, t + Calibration.MAX_MS + 1);
        check(ex.event == Calibration.EV_EXPIRED && !Calibration.active(ex.state.stage), "kalibrasi: berhenti bila terlalu lama");
        Calibration.State back = new Calibration.State(Calibration.CHARGE_FULL, t, t + 5000);
        check(Calibration.step(back, 100, true, t + 4000).state.fullSince == t + 4000, "kalibrasi: jam mundur hitung ulang");
        check(Calibration.normalizeStage(9) == Calibration.OFF && new Calibration.State(0, 1, 5).fullSince == 0, "kalibrasi: tahap tak dikenal -> mati");
    }

    private static void idleRules() {
        long gb = 1L << 30;
        check(IdleRules.normalizeRadioDelay(15) == 15 && IdleRules.normalizeRadioDelay(7) == IdleRules.DEFAULT_RADIO_DELAY, "idle: jeda dinormalkan");
        check(IdleRules.shouldTidyRam(gb, 12 * gb, false, 0, 100), "idle: RAM < 20% dirapikan");
        check(!IdleRules.shouldTidyRam(4 * gb, 12 * gb, false, 0, 100), "idle: RAM cukup tidak dirapikan");
        check(IdleRules.shouldTidyRam(6 * gb, 12 * gb, true, 0, 100), "idle: lowMemory dirapikan");
        long now = 10 * IdleRules.RAM_COOLDOWN_MS;
        check(!IdleRules.shouldTidyRam(gb, 12 * gb, true, now - 1000, now), "idle: jeda antar rapikan");
        check(IdleRules.shouldTidyRam(gb, 12 * gb, false, now - IdleRules.RAM_COOLDOWN_MS, now), "idle: jeda habis");
        check(IdleRules.shouldTidyRam(gb, 12 * gb, false, now + 5000, now), "idle: jam mundur tidak mengunci");
        check(!IdleRules.shouldTidyRam(-1, 12 * gb, false, 0, now), "idle: memori tak diketahui");
    }

    private static TriggerGesture.Event ev(int type, int key) {
        TriggerGesture g = new TriggerGesture();
        g.configure(false, false, false);
        if (type == TriggerGesture.TAP) return g.onDown(key, 0).get(0);
        if (type == TriggerGesture.COMBO) {
            g.configure(true, false, false);
            g.onDown(TriggerAction.KEY_UPPER, 0);
            return g.onDown(TriggerAction.KEY_LOWER, 1).get(0);
        }
        g.configure(false, true, true);
        g.onDown(key, 0);
        return g.tick(TriggerGesture.HOLD_MS).get(0);
    }

    private static void infoOverlay() {
        InfoOverlayStyle.Style d = InfoOverlayStyle.Style.DEFAULT;
        check(InfoOverlayStyle.Style.decode(d.encode()).equals(d), "io: encode/decode bawaan " + d.encode());
        check(d.itemsIn(InfoOverlayStyle.ROW_1).equals(Arrays.asList("cpu", "bat", "ma")) && d.itemsIn(InfoOverlayStyle.ROW_2).isEmpty(),
                "io: bawaan seperti Cool Tool (suhu CPU, suhu baterai, arus di baris 1)");
        check(d.anchor == InfoOverlayStyle.RIGHT && d.y == 0 && d.bg == 0 && d.intervalMs == 500 && d.autoColor && d.zone == 31,
                "io: bawaan kanan atas, transparan, 0,5 dtk, zone 31");
        InfoOverlayStyle.Style s = d.withRow("net", 2).withRow("lvl", 2).withRow("ma", 0).withAnchor(InfoOverlayStyle.LEFT)
                .withOffset(-50, 999).withSize(2, 99).withColor(2, 0xFF00E5FF).withBg(47).withInterval(700).withZone(-9)
                .withHideFullscreen(true).withAutoColor(false);
        check(s.itemsIn(2).equals(Arrays.asList("lvl", "net")) && s.itemsIn(1).equals(Arrays.asList("cpu", "bat")),
                "io: isi per baris, urutan tetap");
        check(s.x == 0 && s.y == InfoOverlayStyle.Y_MAX && s.size2 == InfoOverlayStyle.SIZE_MAX && s.color2 == 0x00E5FF
                && s.bg == 50 && s.intervalMs == 500 && s.zone == InfoOverlayStyle.ZONE_HAL && s.hideFullscreen && !s.autoColor,
                "io: nilai dijepit/dirapikan");
        check(InfoOverlayStyle.Style.decode(s.encode()).equals(s), "io: encode/decode isian lain");
        check(d.withAnchor(InfoOverlayStyle.CENTER).withOffset(-40, 0).x == -40 && d.withAnchor(InfoOverlayStyle.CENTER).withOffset(-40, 0)
                .withAnchor(InfoOverlayStyle.RIGHT).x == 0, "io: geser negatif hanya untuk tengah");
        check(InfoOverlayStyle.Style.decode("a=0;x=abc;s1=12;kunci_baru=5").equals(d.withAnchor(0).withSize(1, 12)),
                "io: kunci rusak/baru diabaikan");
        check(InfoOverlayStyle.Style.decode(null) == null && InfoOverlayStyle.Style.decode("") == null
                && InfoOverlayStyle.Style.decodeOrDefault("rusak").equals(d), "io: string kosong/rusak");
        check(InfoOverlayStyle.Style.decode("rows=cpu:1,zzz:2,fps:7").rowOf("fps") == 2 && d.rowOf("zzz") == 0, "io: baris dijepit, isi asing");
        InfoOverlayStyle.Style tegak = d.withAnchor(InfoOverlayStyle.LEFT).withOffset(15, 30);
        check(d.land.mode == InfoOverlayStyle.LAND_OWN && tegak.anchorFor(false) == InfoOverlayStyle.LEFT && tegak.xFor(false) == 15 && tegak.yFor(false) == 30
                && tegak.anchorFor(true) == InfoOverlayStyle.CENTER && tegak.xFor(true) == 0 && tegak.yFor(true) == 0, "io: posisi tegak dan miring terpisah");
        InfoOverlayStyle.Style miring = tegak.withLand(tegak.land.withAnchor(InfoOverlayStyle.RIGHT).withOffset(999, 40));
        check(miring.xFor(true) == InfoOverlayStyle.LAND_X_MAX && miring.yFor(true) == 40 && miring.xFor(false) == 15 && !miring.equals(tegak)
                && InfoOverlayStyle.Style.decode(miring.encode()).equals(miring), "io: posisi miring tersimpan " + miring.encode());
        InfoOverlayStyle.Style sama = miring.withLand(miring.land.withMode(InfoOverlayStyle.LAND_SAME));
        check(sama.anchorFor(true) == InfoOverlayStyle.LEFT && sama.xFor(true) == 15 && sama.yFor(true) == 30 && !sama.hiddenIn(true), "io: miring sama dengan tegak");
        InfoOverlayStyle.Style umpet = miring.withLand(miring.land.withMode(InfoOverlayStyle.LAND_HIDE));
        check(umpet.hiddenIn(true) && !umpet.hiddenIn(false) && umpet.withSize(1, 14).withBg(50).hiddenIn(true), "io: sembunyi saat miring, tidak hilang saat setelan lain diubah");
        check(InfoOverlayStyle.Style.decode("rows=cpu:1;a=2;x=20;y=0;s1=11").land.anchor == InfoOverlayStyle.CENTER, "io: setelan lama mendapat posisi miring bawaan");
        check(InfoOverlayStyle.parseZoneTemp("37400") == 37.4f && InfoOverlayStyle.parseZoneTemp(" 374\n") == 37.4f
                && InfoOverlayStyle.parseZoneTemp("37") == 37f, "io: suhu mili/desi/derajat");
        check(Float.isNaN(InfoOverlayStyle.parseZoneTemp("-273000")) && Float.isNaN(InfoOverlayStyle.parseZoneTemp("x"))
                && Float.isNaN(InfoOverlayStyle.parseZoneTemp(null)), "io: suhu rusak");
        check(InfoOverlayStyle.formatTemp(37.4f).equals("37°C") && InfoOverlayStyle.formatTemp(Float.NaN).equals("--°C"), "io: teks suhu");
        check(InfoOverlayStyle.formatCurrent(-101).equals("101mA") && InfoOverlayStyle.formatCurrent(Integer.MIN_VALUE).equals("--mA"),
                "io: teks arus");
        check(InfoOverlayStyle.formatSpeed(0).equals("0.00 KB/s") && InfoOverlayStyle.formatSpeed(2.57 * 1024).equals("2.57 KB/s")
                && InfoOverlayStyle.formatSpeed(11.3 * 1024).equals("11.3 KB/s") && InfoOverlayStyle.formatSpeed(380 * 1024).equals("380 KB/s")
                && InfoOverlayStyle.formatSpeed(1.25 * 1024 * 1024).equals("1.25 MB/s"), "io: teks kecepatan");
        check(InfoOverlayStyle.speed(1000, 3000, 500) == 4000 && InfoOverlayStyle.speed(5000, 100, 500) == 0
                && InfoOverlayStyle.speed(-1, 100, 500) == 0, "io: kecepatan dari hitungan");
        check(InfoOverlayStyle.formatRam(4L << 30, 10L << 30).equals("RAM 60%") && InfoOverlayStyle.formatLevel(84).equals("84%")
                && InfoOverlayStyle.formatFps(59.6f).equals("60 FPS"), "io: teks RAM/level/FPS");
        check(InfoOverlayStyle.heatColor(34f, 0x4ADE2E) == 0x4ADE2E && InfoOverlayStyle.heatColor(37f, 0x4ADE2E) == 0xA5E01A
                && InfoOverlayStyle.heatColor(47f, 0x4ADE2E) == 0xFF9F1C && InfoOverlayStyle.heatColor(55f, 0) == 0xFF3B30
                && InfoOverlayStyle.heatColor(Float.NaN, 0xFFFFFF) == 0xFFFFFF, "io: warna panas");
        check(InfoOverlayStyle.prefix("cpu").equals("\uD83D\uDD25") && InfoOverlayStyle.prefix("net").isEmpty(), "io: ikon");
    }

    private static void statusBarRows() {
        StatusBarRows.Style d = StatusBarRows.Style.DEFAULT;
        check(!d.on && d.start == StatusBarRows.TWO && d.end == StatusBarRows.BOTTOM && d.portraitOnly, "sb: bawaan mati, kiri 2 baris, kanan bawah");
        check(StatusBarRows.Style.decode(null).equals(d) && StatusBarRows.Style.decode("").equals(d) && StatusBarRows.Style.decode("x;;=;s=abc").equals(d), "sb: kosong/rusak = bawaan");
        StatusBarRows.Style s = d.withOn(true).withStart(9).withEnd(-1).withStartSwap(true).withEndSwap(true).withStartShift(1, 99).withStartShift(2, -99)
                .withEndShift(1, 3).withEndShift(2, -4).withPortraitOnly(false);
        check(s.start == StatusBarRows.TWO && s.end == StatusBarRows.CENTER && s.start1 == 12 && s.start2 == -12 && s.end1 == 3 && s.end2 == -4, "sb: nilai dijepit");
        check(StatusBarRows.Style.decode(s.encode()).equals(s) && !s.equals(d), "sb: encode/decode " + s.encode());
        check(StatusBarRows.rowCenter(94, 1) == 24 && StatusBarRows.rowCenter(94, 2) == 71, "sb: garis tengah baris");
        check(d.singleShift(StatusBarRows.BOTTOM, 94, 2.75f, 0, 0) == 24 && d.singleShift(StatusBarRows.TOP, 94, 2.75f, 0, 0) == -23
                && d.singleShift(StatusBarRows.CENTER, 94, 2.75f, 5, 5) == 0 && d.singleShift(StatusBarRows.BOTTOM, 94, 2.75f, 9, -4) == 13, "sb: geser 1 baris");
        check(d.clock == 100 && d.isStock() && !d.withClock(130).isStock() && !d.withOn(true).isStock() && d.withClock(133).clock == 135 && d.withClock(5).clock == 70
                && d.withClock(999).clock == 180 && StatusBarRows.Style.decode(d.withClock(130).encode()).clock == 130 && !d.withClock(130).on
                && d.withClock(130).withStart(1).withOn(true).clock == 130, "sb: ukuran jam");
        StatusBarRows.Style lama = StatusBarRows.Style.decode("on=1;s=3;e=0");
        check(lama.clock == 100 && lama.tint == StatusBarRows.TINT_OFF && lama.clockTint == StatusBarRows.TINT_OFF, "sb: setelan lama = jam 100%, warna bawaan");
        StatusBarRows.Style w = d.withTint(0x00CC00);
        check(!w.isStock() && w.tintOf(false) == 0x00CC00 && w.tintOf(true) == 0x00CC00 && w.withClockTint(0).tintOf(true) == 0 && w.withClockTint(0).tintOf(false) == 0x00CC00
                && d.withClockTint(0xFFFFFF).tintOf(false) == StatusBarRows.TINT_OFF && !d.withClockTint(0xFFFFFF).isStock(), "sb: warna isi dan jam");
        check(StatusBarRows.Style.decode(w.withClockTint(0x123456).withClock(120).withOn(true).encode()).equals(w.withClockTint(0x123456).withClock(120).withOn(true))
                && w.withTint(StatusBarRows.TINT_OFF).equals(d) && w.withStart(1).withPortraitOnly(false).tint == 0x00CC00, "sb: warna tersimpan");
        check(!d.active(true) && d.withOn(true).active(true) && !d.withOn(true).active(false) && s.active(false), "sb: hanya potret");
    }

    private static void perAppDpi() {
        // Bawaan/rusak = kosong.
        check(PerAppDpi.decode(null).isEmpty() && PerAppDpi.decode("").isEmpty()
                && PerAppDpi.decode(";;x;=5;foo").isEmpty(), "dpi: kosong/rusak = kosong");
        // Jepit ke kelipatan + batas; 0 tetap ikut sistem.
        PerAppDpi.Setting s = new PerAppDpi.Setting(443, 601, 112);
        check(s.density == 440 && s.swDp == 600 && s.fontX100 == 110, "dpi: dibulatkan ke langkah");
        check(new PerAppDpi.Setting(5, 5, 5).density == PerAppDpi.DENSITY_MIN
                && new PerAppDpi.Setting(9999, 9999, 9999).fontX100 == PerAppDpi.FONT_MAX
                && new PerAppDpi.Setting(0, 0, 0).isStock() && PerAppDpi.Setting.NONE.isStock(), "dpi: batas & bawaan");
        // Salah satu diatur = bukan bawaan.
        check(!new PerAppDpi.Setting(440, 0, 0).isStock() && !new PerAppDpi.Setting(0, 0, 150).isStock(), "dpi: satu nilai saja = aktif");
        // encode melewati entri bawaan dan null bila kosong.
        java.util.LinkedHashMap<String, PerAppDpi.Setting> m = new java.util.LinkedHashMap<>();
        m.put("a", PerAppDpi.Setting.NONE);
        check(PerAppDpi.encode(m) == null, "dpi: semua bawaan = null");
        m.put("com.x", new PerAppDpi.Setting(480, 0, 0));
        m.put("com.y", new PerAppDpi.Setting(0, 720, 130));
        String enc = PerAppDpi.encode(m);
        check(enc.equals("com.x=480:0:0;com.y=0:720:130"), "dpi: encode = " + enc);
        // Putaran penuh encode -> decode.
        java.util.Map<String, PerAppDpi.Setting> back = PerAppDpi.decode(enc);
        check(back.size() == 2 && back.get("com.x").equals(new PerAppDpi.Setting(480, 0, 0))
                && back.get("com.y").equals(new PerAppDpi.Setting(0, 720, 130)), "dpi: putar balik");
        // Format framework: "pkg=d:sw:f", 0 = ikut sistem, entri semua-0 dibuang.
        check(PerAppDpi.decode("p1=440:0:0;p2=0:0:0;p3=0:600:0").size() == 2, "dpi: entri semua-0 dibuang");
        // put menyetel/menghapus.
        java.util.Map<String, PerAppDpi.Setting> p = PerAppDpi.put(back, "com.x", PerAppDpi.Setting.NONE);
        check(!p.containsKey("com.x") && p.size() == 1, "dpi: put bawaan = hapus");
        check(PerAppDpi.put(back, "com.z", new PerAppDpi.Setting(320, 0, 0)).size() == 3, "dpi: put baru");
    }

    private static void monetPalette() {
        MonetPalette.Config d = MonetPalette.Config.DEFAULT;
        check(MonetPalette.SIZE == 65 && MonetPalette.shadeName(0).equals("system_accent1_0") && MonetPalette.shadeName(64).equals("system_neutral2_1000")
                && MonetPalette.shadeName(MonetPalette.index(3, 4)).equals("system_neutral1_200"), "mp: nama tingkat");
        check(MonetPalette.Config.decode(null).equals(d) && MonetPalette.Config.decode("a=b;c999=FFFFFF;c3=zz;hue=x").equals(d), "mp: kosong/rusak = bawaan");
        MonetPalette.Config c = d.withNeon(210).withAccentSat(154).withNeutralSat(999).withBlack(false).withCustom(5, 0x123456).withCustom(64, 0);
        check(c.accentSat == 150 && c.neutralSat == 200 && c.customCount() == 2 && c.isCustom(5) && MonetPalette.Config.decode(c.encode()).equals(c), "mp: encode/decode " + c.encode());
        check(c.withCustom(5, null).customCount() == 1 && c.withoutCustom().customCount() == 0 && c.withMaterial().source == MonetPalette.SOURCE_MATERIAL, "mp: kembalikan warna");
        int[] g = MonetPalette.neon(MonetPalette.GREEN);
        check(g[MonetPalette.index(3, 2)] == 0xFF00CC00 && g[MonetPalette.index(0, 4)] == 0xFFCDCDCD && g[MonetPalette.index(0, 12)] == 0xFF000000, "mp: templat hijau");
        boolean same = true, terang = true;
        for (int hue : MonetPalette.NEON_HUES) {
            int[] n = MonetPalette.neon(hue);
            for (int i = 0; i < 65; i++) {
                if (Math.abs(MonetPalette.lstar(n[i]) - MonetPalette.lstar(g[i])) > 1.5) terang = false;
                if (MonetPalette.toHsv(g[i])[1] < 0.1 && n[i] != g[i]) same = false;
            }
        }
        check(terang, "mp: semua rona seterang templat hijau (teks tetap terbaca)");
        check(same, "mp: abu-abu dan hitam tidak ikut berubah");
        check(MonetPalette.toHsv(MonetPalette.neon(MonetPalette.WHITE)[MonetPalette.index(3, 2)])[1] < 0.02, "mp: putih tanpa warna");
        check(Math.abs(MonetPalette.toHsv(MonetPalette.neon(210)[MonetPalette.index(1, 4)])[0] - 210) < 2, "mp: rona biru");
        int[] b = MonetPalette.build(g, d.withAccentSat(0).withCustom(0, 0xABCDEF));
        check(b[0] == 0xFFABCDEF && MonetPalette.toHsv(b[2])[1] == 0 && b[MonetPalette.index(3, 2)] == 0xFF00CC00, "mp: jenuh aksen saja + warna pengguna");
        check(MonetPalette.parseHex("#00cc00") == 0xFF00CC00 && MonetPalette.parseHex("00CC0") == null && MonetPalette.parseHex(null) == null
                && MonetPalette.hex(0xFF00CC00).equals("00CC00"), "mp: heksadesimal");
        java.util.Map<String, Integer> r = MonetPalette.roles(g, g, true);
        check(r.get("system_primary_dark") == 0xFFCDCDCD && r.get("system_on_surface_dark") == 0xFF00CC00 && r.get("system_on_surface_variant_dark") == 0xFF00B300
                && r.get("system_primary_container_dark") == 0xFF005200 && r.get("system_outline_dark") == 0xFF007700, "mp: peran gelap seperti contoh");
        check(r.get("system_surface_dark") == 0xFF000000 && r.get("system_surface_container_dark") == 0xFF000000 && r.get("system_surface_container_low_dark") == 0xFF080808
                && r.get("system_surface_container_highest_dark") == 0xFF0E0E0E, "mp: hitam pekat");
        boolean opaque = true;
        for (Integer v : r.values()) if (v >>> 24 != 255) opaque = false;
        check(opaque && r.size() > 250 && r.containsKey("system_accent1_200_dark") && !r.containsKey("system_accent1_200") && r.containsKey("system_primary_fixed"), "mp: semua buram, " + r.size() + " warna");
        String[][] teks = {{"on_primary", "primary"}, {"on_primary_container", "primary_container"}, {"on_secondary_container", "secondary_container"}, {"on_tertiary", "tertiary"},
            {"on_tertiary_container", "tertiary_container"}, {"on_surface", "surface"}, {"on_surface", "surface_container_highest"}, {"on_surface_variant", "surface_container_highest"},
            {"on_shade_active", "shade_active"}, {"on_shade_inactive", "shade_inactive"}, {"on_shade_inactive_variant", "shade_inactive"}, {"inverse_on_surface", "inverse_surface"},
            {"inverse_primary", "inverse_surface"}, {"on_theme_app", "theme_app"}, {"on_primary_fixed_variant", "primary_fixed"}};
        double min = 99;
        java.util.Random rnd = new java.util.Random(7);
        for (int k = 0; k < 400; k++) {
            int[] n = MonetPalette.neon(MonetPalette.NEON_HUES[k % MonetPalette.NEON_HUES.length]);
            // Separuh percobaan: pengguna mengubah warna secara acak.
            if (k >= 200) for (int z = 0; z < 20; z++) n[rnd.nextInt(65)] = 0xFF000000 | rnd.nextInt(0x1000000);
            java.util.Map<String, Integer> t = MonetPalette.roles(n, n, k % 2 == 0);
            for (String[] x : teks) for (String mode : new String[] {"_dark", "_light"}) {
                // Latar paling dalam hanya dijamin untuk templat gelapnya sendiri, bukan warna acak.
                if (x[1].equals("surface") && (k >= 200 || mode.equals("_light"))) continue;
                min = Math.min(min, MonetPalette.contrast(t.get("system_" + x[0] + mode), t.get("system_" + x[1] + mode)));
            }
        }
        check(min >= 3, "mp: teks selalu terbaca di atas latarnya, kontras terendah " + min);
        check(MonetPalette.readable(0xFF008200, 0xFF0E7400) == 0xFFFFFFFF && MonetPalette.readable(0xFF00CC00, 0xFF000000) == 0xFF00CC00, "mp: warna asli dipakai selama terbaca");
        int[] ramp = new int[65];
        for (int i = 0; i < 65; i++) { int v = 255 - 255 * MonetPalette.TONES[i % 13] / 1000; ramp[i] = 0xFF000000 | v << 16 | v << 8 | v; }
        java.util.Map<String, Integer> q = MonetPalette.roles(ramp, ramp, false);
        String[] up = {"surface_container_lowest", "surface", "surface_container_low", "surface_container", "surface_container_high", "surface_container_highest", "surface_bright"};
        boolean naik = true;
        for (int i = 1; i < up.length; i++) if (MonetPalette.lstar(q.get("system_" + up[i] + "_dark")) <= MonetPalette.lstar(q.get("system_" + up[i - 1] + "_dark"))) naik = false;
        check(naik && MonetPalette.lstar(q.get("system_surface_light")) > 90, "mp: permukaan gelap makin terang berurutan");
    }

    private static void glassStyle() {
        GlassStyle.Config d = GlassStyle.Config.DEFAULT;
        check(d.style.equals(GlassStyle.CLASSIC), "kaca: bawaan tetap Klasik");
        GlassStyle.Config c = new GlassStyle.Config(GlassStyle.PHOTO, 20, 40, 15);
        check(GlassStyle.Config.decode(c.encode()).equals(c) && c.encode().equals("photo:20:40:15"), "kaca: simpan dan baca");
        for (String bad : new String[] {null, "", "photo", "photo:a:1:2", "photo:1:2"}) check(GlassStyle.Config.decode(bad).equals(d), "kaca: teks rusak = bawaan");
        GlassStyle.Config j = GlassStyle.Config.decode("aneh:999:-5:99");
        check(j.style.equals(GlassStyle.CLASSIC) && j.blur == 40 && j.dim == 0 && j.card == 28, "kaca: nilai dijepit");
        check(c.reset().style.equals(GlassStyle.PHOTO) && c.reset().blur == d.blur && c.reset().dim == d.dim, "kaca: kembali ke awal, gaya tetap");
        check(GlassStyle.minDim(0.3) == 0 && GlassStyle.minDim(0.58) == 0 && GlassStyle.minDim(1) == 42, "kaca: gelap minimal hanya untuk foto terang");
        check(GlassStyle.effectiveDim(c.withDim(0), 1) == 42 && GlassStyle.effectiveDim(c, 0.2) == 40, "kaca: pilihan pengguna dipakai bila cukup gelap");
        // Semua kombinasi slider dan terang foto: tulisan putih di kartu minimal 7:1, aksen hijau minimal 3,5:1.
        double putih = 99, aksen = 99, judul = 99;
        for (int b = 0; b <= 100; b += 5) for (int dim = 0; dim <= 80; dim += 10) for (int card = 4; card <= 28; card += 4) {
            GlassStyle.Config x = new GlassStyle.Config(GlassStyle.PHOTO, 16, dim, card);
            int g = (int) Math.round(255 * GlassStyle.over(GlassStyle.cardOverlay(x, b / 100.0), b / 100.0));
            int bg = 0xFF000000 | g << 16 | g << 8 | g;
            putih = Math.min(putih, MonetPalette.contrast(0xFFFFFFFF, bg));
            aksen = Math.min(aksen, MonetPalette.contrast(0xFF7EDB7B, bg));
            int p = (int) Math.round(255 * b / 100.0 * (1 - GlassStyle.effectiveDim(x, b / 100.0) / 100.0));
            judul = Math.min(judul, MonetPalette.contrast(0xFFFFFFFF, 0xFF000000 | p << 16 | p << 8 | p));
        }
        check(putih >= 7 && aksen >= 3.5 && judul >= 3, "kaca: selalu terbaca, putih " + putih + " aksen " + aksen + " judul " + judul);
        // Foto gelap: kartu lebih terang dari latarnya (kesan kaca).
        double latar = 0.2 * (1 - 0.35);
        check(GlassStyle.over(GlassStyle.cardOverlay(d, 0.2), 0.2) > latar + 0.05, "kaca: kartu tampak di atas foto gelap");
    }

    private static void photoBlur() {
        int w = 40, h = 30;
        int[] src = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) src[y * w + x] = x < w / 2 ? 0xFF000000 : 0xFFFFFFFF;
        int[] same = PhotoBlur.blur(src, w, h, 0);
        check(Arrays.equals(same, src) && same != src, "blur: 0 = gambar asli");
        int[] b = PhotoBlur.blur(src, w, h, 3);
        boolean naik = true, baris = true;
        for (int y = 0; y < h; y++) for (int x = 1; x < w; x++) {
            if ((b[y * w + x] & 255) < (b[y * w + x - 1] & 255)) naik = false;
            if (b[y * w + x] != b[x]) baris = false;
        }
        int tengah = b[5 * w + w / 2] & 255;
        check(naik && baris && tengah > 110 && tengah < 160 && (b[0] & 255) == 0 && (b[w - 1] & 255) == 255, "blur: tepi jadi halus, ujung tetap");
        int[] rata = new int[w * h];
        Arrays.fill(rata, 0xFF336699);
        check(Arrays.equals(PhotoBlur.blur(rata, w, h, 25), rata), "blur: warna rata tidak berubah walau radius besar");
        // Gambar tidak persegi: titik putih tetap di tempatnya (arah tidak tertukar).
        int[] titik = new int[w * h];
        Arrays.fill(titik, 0xFF000000);
        titik[7 * w + 31] = 0xFFFFFFFF;
        int[] t = PhotoBlur.blur(titik, w, h, 1);
        int max = 0;
        for (int i = 1; i < t.length; i++) if ((t[i] & 255) > (t[max] & 255)) max = i;
        check(max == 7 * w + 31, "blur: posisi tidak bergeser");
        check(PhotoBlur.bright(rata) > 0.35 && PhotoBlur.bright(rata) < 0.42 && PhotoBlur.bright(src) == 1 && PhotoBlur.bright(new int[0]) == 0, "blur: terang foto");
        titik[0] = 0xFFFFFFFF;
        check(PhotoBlur.bright(titik) == 0, "blur: beberapa titik terang diabaikan");

        // Bulan di foto malam: bagian terang diredam, bagian lain dan ronanya tidak berubah.
        int[] malam = new int[w * h];
        Arrays.fill(malam, 0xFF202030);
        for (int y = 5; y < 12; y++) for (int x = 5; x < 12; x++) malam[y * w + x] = 0xFFFFE0B0;
        int[] g1 = PhotoBlur.glass(malam, w, h, 0, 1), g2 = PhotoBlur.glass(malam, w, h, 0, PhotoBlur.bright(malam));
        double[] hu1 = MonetPalette.toHsv(g1[8 * w + 8]), hu2 = MonetPalette.toHsv(g2[8 * w + 8]);
        check(PhotoBlur.bright(malam) < 0.2 && g1[0] == g2[0] && hu2[2] < 0.65 && hu1[2] > 0.95 && Math.abs(hu1[0] - hu2[0]) < 3, "blur: titik terang diredam, " + hu2[2]);

        check(PhotoBlur.accent(src) == null && PhotoBlur.accent(new int[0]) == null, "aksen: foto hitam putih = tidak ada");
        int[] foto = new int[1000];
        for (int i = 0; i < 1000; i++) foto[i] = i < 600 ? 0xFF808080 : i < 900 ? 0xFF1E6FD0 : 0xFFB04030;
        double[] a = MonetPalette.toHsv(PhotoBlur.accent(foto));
        check(a[0] > 200 && a[0] < 225, "aksen: rona yang paling banyak, " + a[0]);
        boolean ok = true;
        for (int hue = 0; hue < 360; hue += 5) {
            int c = PhotoBlur.accentOf(hue);
            if (MonetPalette.contrast(PhotoBlur.onAccent(c), c) < 7 || MonetPalette.contrast(c, PhotoBlur.accentContainer(c)) < 3
                    || MonetPalette.lstar(c) < 75) ok = false;
        }
        check(ok, "aksen: semua rona terang dan tulisannya terbaca");
    }

    private static void photoCrop() {
        int vw = 1080, vh = 2400;
        for (int[] im : new int[][] {{4000, 3000}, {3000, 4000}, {1080, 2400}, {500, 5000}, {300, 300}}) {
            float[] r = PhotoCrop.DEFAULT.rect(im[0], im[1], vw, vh);
            float ratio = (r[2] - r[0]) / (r[3] - r[1]);
            check(r[0] >= 0 && r[1] >= 0 && r[2] <= im[0] + 0.01f && r[3] <= im[1] + 0.01f && Math.abs(ratio - vw / (float) vh) < 0.002f, "posisi: foto menutup layar tanpa gepeng");
        }
        float[] m = PhotoCrop.DEFAULT.rect(4000, 3000, vw, vh);
        check(Math.abs((m[0] + m[2]) / 2 - 2000) < 1 && m[1] == 0 && Math.abs(m[3] - 3000) < 0.01f, "posisi: awal di tengah");
        // Digeser sejauh apa pun, tepi foto berhenti di tepi layar.
        PhotoCrop kiri = PhotoCrop.DEFAULT.gesture(99999, 99999, 1, 0, 0, 4000, 3000, vw, vh);
        check(kiri.rect(4000, 3000, vw, vh)[0] < 0.5f, "posisi: berhenti di tepi kiri foto");
        // Diperbesar: titik di bawah jari tetap.
        PhotoCrop a = new PhotoCrop(1.5f, 0.5f, 0.5f);
        float px = 700, py = 900;
        float[] r1 = a.rect(4000, 3000, vw, vh);
        float[] r2 = a.gesture(0, 0, 1.6f, px, py, 4000, 3000, vw, vh).rect(4000, 3000, vw, vh);
        float x1 = r1[0] + (r1[2] - r1[0]) * px / vw, x2 = r2[0] + (r2[2] - r2[0]) * px / vw;
        float y1 = r1[1] + (r1[3] - r1[1]) * py / vh, y2 = r2[1] + (r2[3] - r2[1]) * py / vh;
        check(Math.abs(x1 - x2) < 1.5f && Math.abs(y1 - y2) < 1.5f, "posisi: titik di antara jari tetap saat diperbesar");
        PhotoCrop z = a.gesture(0, 0, 100, px, py, 4000, 3000, vw, vh);
        check(z.zoom == PhotoCrop.ZOOM_MAX && a.gesture(0, 0, 0.01f, px, py, 4000, 3000, vw, vh).zoom == 1f, "posisi: batas perbesaran");
        PhotoCrop b = PhotoCrop.decode(z.encode());
        check(Math.abs(b.zoom - z.zoom) < 0.01f && Math.abs(b.cx - z.cx) < 0.001f && Math.abs(b.cy - z.cy) < 0.001f
                && PhotoCrop.decode("x:1:2").zoom == 1f && PhotoCrop.decode(null) == PhotoCrop.DEFAULT, "posisi: simpan dan baca");
    }

    private static void freezeList() {
        java.util.TreeMap<String, Boolean> m = FreezeList.decode("com.b=1;com.a=0;;rusak;=1;com.c d=1;com.d=x");
        check(m.toString().equals("{com.a=false, com.b=true, com.d=false}") && FreezeList.encode(m).equals("com.a=0;com.b=1;com.d=0"), "beku: simpan dan baca");
        check(FreezeList.decode(null).isEmpty() && FreezeList.decode("").isEmpty() && FreezeList.encode(m).equals(FreezeList.encode(FreezeList.decode(FreezeList.encode(m)))), "beku: daftar kosong");
        Set<String> peran = Set.of("com.launcher", "com.keyboard");
        for (String p : new String[] {"android", "com.android.systemui", "com.google.android.gms", "com.android.providers.telephony", "org.ingres.parts", "com.launcher", "com.keyboard", "", null})
            check(FreezeList.isProtected(p, 10123, peran), "beku: wajib tidak boleh dibekukan " + p);
        check(FreezeList.isProtected("com.apa.saja", 1000, peran) && FreezeList.isProtected("com.apa.saja", 1001027, peran), "beku: uid sistem");
        check(!FreezeList.isProtected("com.shopee.id", 10321, peran) && !FreezeList.isProtected("com.android.printspooler", 10050, peran)
                && !FreezeList.isProtected("com.google.android.youtube", 1010321, peran), "beku: aplikasi biasa boleh");
        check(FreezeList.normalizeDelay(7) == 1 && FreezeList.normalizeDelay(0) == 0 && FreezeList.delayMs(0) == 5000 && FreezeList.delayMs(5) == 300000 && FreezeList.delayMs(-3) == 60000, "beku: jeda");
        check(!FreezeList.shouldFreeze(true, false, false, false) && !FreezeList.shouldFreeze(true, true, false, false), "beku: yang dikunci dilewati");
        check(FreezeList.shouldFreeze(false, false, true, true), "beku: tombol Bekukan semua tidak melewati apa pun selain kunci");
        check(FreezeList.shouldFreeze(false, true, false, false) && !FreezeList.shouldFreeze(false, true, true, false) && !FreezeList.shouldFreeze(false, true, false, true), "beku: otomatis melewati yang dipakai dan bernotifikasi");
    }

    private static void homeQueue() {
        HomeQueue.Act W = HomeQueue.Act.WAIT, R = HomeQueue.Act.REQUEST, P = HomeQueue.Act.PAUSED, D = HomeQueue.Act.DONE;
        // Alur biasa: kotak muncul, disetujui, fokus kembali, lanjut ke berikutnya.
        HomeQueue q = new HomeQueue(java.util.List.of("a", "b", "c"));
        check(q.tick(0, true, true) == R && "a".equals(q.current()) && q.position() == 1, "layar utama: mulai dari yang pertama");
        q.requested(0, false);
        check(q.tick(100, true, true) == W && q.tick(300, false, true) == W && q.tick(9000, false, true) == W, "layar utama: menunggu selama kotak terbuka");
        q.confirmed("a", 9100);
        check(q.tick(9200, false, true) == W && q.tick(9300, true, true) == W && q.tick(9950, true, true) == R && "b".equals(q.current()) && q.added() == 1, "layar utama: lanjut setelah kotak tertutup");
        // Dibatalkan: berhenti sampai dipilih, kotak berikutnya tidak muncul sendiri.
        q.requested(10000, false);
        q.tick(10300, false, true);
        check(q.tick(12000, true, true) == W && q.tick(12700, true, true) == P && q.tick(99000, true, true) == P && q.isPaused(), "layar utama: batal = berhenti dulu");
        q.retry();
        check(q.tick(99100, true, true) == R && "b".equals(q.current()), "layar utama: coba lagi");
        q.requested(99100, false);
        q.tick(99400, false, true);
        q.tick(99500, true, true);
        check(q.tick(100200, true, true) == P, "layar utama: batal kedua kali");
        q.confirmed("b", 100300);
        check(!q.isPaused() && q.tick(100400, true, true) == R && "c".equals(q.current()) && q.added() == 2, "layar utama: kabar terlambat tetap dihitung");
        // Launcher pindah ke layar utama setelah setuju: minta tampil lagi, sekali saja.
        q.requested(200000, false);
        check(q.tick(200300, false, false) == W && q.tick(209000, false, false) == W, "layar utama: kotak satu layar penuh tidak direbut");
        q.confirmed("a", 209100);
        check(q.added() == 2, "layar utama: kabar pintasan lain diabaikan");
        q.confirmed("c", 209200);
        q.confirmed("c", 209300);
        check(q.added() == 3 && q.tick(209500, false, false) == W && q.tick(210500, false, false) == HomeQueue.Act.RETURN && q.tick(211000, false, false) == W, "layar utama: kembali sekali");
        check(q.tick(211100, true, true) == W && q.tick(211800, true, true) == D && q.tick(211900, true, true) == D && q.current() == null, "layar utama: selesai");
        // Pintasan lama: kabar datang sebelum kotak muncul, jadi kotaknya tetap ditunggu.
        q = new HomeQueue(java.util.List.of("a", "b"));
        q.requested(0, true);
        q.confirmed("a", 10);
        check(q.tick(100, true, true) == W && q.tick(3000, true, true) == W && q.tick(3400, false, false) == W && q.tick(5000, false, false) == W, "layar utama: pintasan lama menunggu kotaknya, tidak merebut layar");
        check(q.tick(6000, true, true) == W && q.tick(6700, true, true) == R && "b".equals(q.current()), "layar utama: pintasan lama lanjut");
        // Launcher tanpa kotak konfirmasi, dan launcher yang tidak menanggapi.
        q.requested(7000, false);
        q.confirmed("b", 7100);
        check(q.tick(7200, true, true) == W && q.tick(8600, true, true) == D && q.added() == 2, "layar utama: launcher tanpa kotak");
        q = new HomeQueue(java.util.List.of("a", "b"));
        q.requested(0, false);
        check(q.tick(3000, true, true) == W && q.tick(6100, true, true) == P, "layar utama: tidak ada tanggapan");
        q.skip();
        check(q.tick(6200, false, true) == W && q.tick(6300, true, true) == R && "b".equals(q.current()), "layar utama: lewati, tunggu fokus");
        q.stop();
        check(q.tick(6400, true, true) == D && q.added() == 0 && q.position() == 2, "layar utama: berhenti");
        check(new HomeQueue(java.util.List.of()).tick(0, true, true) == D, "layar utama: kosong");
    }

    private static void glowStyle() {
        GlowStyle d = GlowStyle.DEFAULT;
        check(GlowStyle.decode(d.encode()).equals(d) && GlowStyle.decode(null) == d && GlowStyle.decode("") == d, "cahaya: simpan dan baca");
        GlowStyle g = d.withTrigger(false).withToolbox(false).withColor(0xFF4ADE2E).withLength(999).withAlpha(1).withLock(false).withUpper(-5).withLower(2000);
        check(g.encode().equals("trig=0;tool=0;rgb=4ADE2E;len=260;a=20;lock=0;up=0;low=1000") && GlowStyle.decode(g.encode()).equals(g), "cahaya: nilai dibatasi");
        check(GlowStyle.decode("rgb=zz;len=x;baru=1").equals(d) && d.toolboxLength() == 120, "cahaya: isi rusak memakai bawaan");
        check(d.pos(TriggerAction.KEY_UPPER) == 250 && d.pos(TriggerAction.KEY_LOWER) == 750, "cahaya: letak tombol");
        // Terkunci di tombol bahu HP: letak atur sendiri tidak dipakai, tetapi tetap tersimpan.
        GlowStyle own = d.withUpper(100).withLower(900);
        check(own.pos(TriggerAction.KEY_UPPER) == 250 && own.pos(TriggerAction.KEY_LOWER) == 750, "cahaya: terkunci di tombol HP");
        check(own.withLock(false).pos(TriggerAction.KEY_UPPER) == 100 && own.withLock(false).pos(TriggerAction.KEY_LOWER) == 900, "cahaya: atur sendiri");
        check(GlowStyle.decode("trig=1;up=100;low=900").lock, "cahaya: simpanan lama ikut terkunci");
        // Di semua putaran cahayanya menempel ke bagian layar yang sama, walau ukuran layar belum ikut berganti.
        for (int key : new int[] {TriggerAction.KEY_UPPER, TriggerAction.KEY_LOWER}) {
            int top = key == TriggerAction.KEY_UPPER ? 330 : 1530;
            for (int rot = 0; rot < 4; rot++) {
                for (boolean swap : new boolean[] {false, true}) {
                    GlowStyle.Place at = d.placeKey(key, rot, swap ? 2400 : 1080, swap ? 1080 : 2400);
                    int along = rot == 0 ? at.y : rot == 1 ? at.x : rot == 2 ? 2400 - at.y - at.h : 2400 - at.x - at.w;
                    check(along == top && Math.max(at.w, at.h) == 540 && Math.min(at.w, at.h) == 66 && at.edge == new int[] {2, 1, 0, 3}[rot],
                            "cahaya: menempel di tombol, putaran " + rot);
                }
            }
        }
        // Tegak: sisi kanan, tombol atas di 25%.
        check(GlowStyle.place(0, 1080, 2400, 250, 540, 60).toString().equals("2:1020,330 60x540"), "cahaya: tegak");
        // Miring: sisi yang sama jadi atas (tombol atas di kiri) atau bawah (tombol atas di kanan).
        check(GlowStyle.place(1, 2400, 1080, 250, 540, 60).toString().equals("1:330,0 540x60"), "cahaya: miring kiri");
        check(GlowStyle.place(3, 2400, 1080, 250, 540, 60).toString().equals("3:1530,1020 540x60"), "cahaya: miring kanan");
        check(GlowStyle.place(2, 1080, 2400, 250, 540, 60).toString().equals("0:0,1530 60x540"), "cahaya: terbalik");
        check(GlowStyle.place(0, 1080, 2400, 0, 540, 60).y == 0 && GlowStyle.place(0, 1080, 2400, 1000, 540, 60).y == 1860, "cahaya: tetap di dalam layar");
        check(GlowStyle.place(1, 400, 300, 500, 540, 60).toString().equals("1:0,0 400x60"), "cahaya: layar kecil");
    }

    private static void glassFx() {
        GlassFx.Dialogs d = GlassFx.Dialogs.DEFAULT;
        check(!d.on && d.forSystem() == null && GlassFx.Dialogs.decode(null) == d && GlassFx.Dialogs.decode("1;2") == d, "kaca: dialog bawaan mati");
        d = d.withOn(true).withBlur(99).withDim(1).withAllApps(false).withPopups(false);
        check("1;60;10;0;0;1;-1".equals(d.forSystem()) && GlassFx.Dialogs.decode(d.encode()).encode().equals(d.encode()), "kaca: dialog simpan dan baca");
        check("0;60;10;0;0;1;-1".equals(d.withOn(false).encode()) && d.withOn(false).forSystem() == null, "kaca: dialog mati, angka tetap tersimpan");
        check("1;20;35;1;1;1;-1".equals(GlassFx.Dialogs.decode("1;x;;1;1;1").encode()), "kaca: dialog isi rusak");

        GlassFx.Apps a = GlassFx.Apps.DEFAULT;
        check(a.mode == GlassFx.Apps.MODE_OFF && a.forSystem() == null && GlassFx.Apps.decode("") == a, "kaca: aplikasi bawaan mati");
        a = a.withMode(GlassFx.Apps.MODE_SELECTED).toggle("a.b", true);
        check("1;45;20;40;com.android.settings,a.b".equals(a.forSystem()), "kaca: aplikasi pilihan");
        check(a.toggle("a.b", false).toggle("com.android.settings", false).forSystem() == null, "kaca: tanpa pilihan = mati");
        // Dua daftar terpisah: pilihan tidak berubah jadi pengecualian.
        GlassFx.Apps all = a.withMode(GlassFx.Apps.MODE_ALL).toggle("c.d", true).withDim(200).withBlur(-1).withCard(101);
        check("2;90;0;100;c.d;com.android.settings,a.b".equals(all.forSystem()) && all.selected.equals(a.selected), "kaca: semua kecuali");
        check(GlassFx.Apps.decode(all.encode()).encode().equals(all.encode()), "kaca: aplikasi simpan dan baca");
        check(GlassFx.Apps.decode(all.encode()).withMode(1).forSystem().endsWith(";com.android.settings,a.b"), "kaca: kembali ke pilihan");
        check("2;90;0;100;;com.android.settings,a.b".equals(all.toggle("c.d", false).forSystem()), "kaca: semua tanpa pengecualian");
    }

    private static void bubbleEdge() {
        BubbleEdgeStyle.Style d = BubbleEdgeStyle.Style.DEFAULT;
        check(BubbleEdgeStyle.Style.decode(d.encode()).equals(d) && BubbleEdgeStyle.Style.decode(null) == d && !d.on, "gelembung: bawaan mati, simpan dan baca");
        BubbleEdgeStyle.Style g = d.withOn(true).withSide("start").withPos(5000).withLength(999).withWidth(0).withColor(0xFF00E5FF).withAlpha(0).withGlow(false).withHideInGame(false);
        check(g.encode().equals("on=1;side=start;pos=1000;len=200;w=2;rgb=00E5FF;a=10;glow=0;game=0") && BubbleEdgeStyle.Style.decode(g.encode()).equals(g), "gelembung: nilai dibatasi");
        check(BubbleEdgeStyle.Style.decode("on=1;pos=x;baru=9;rgb=zz").equals(d.withOn(true)), "gelembung: isi rusak memakai bawaan");
        check(BubbleEdgeStyle.normalizeCount(0) == 5 && BubbleEdgeStyle.normalizeCount(12) == 10 && BubbleEdgeStyle.normalizeCount(13) == 15 && BubbleEdgeStyle.normalizeCount(99) == 50, "gelembung: jumlah 5-50");
        check(BubbleEdgeStyle.countValue(5) == null && "10".equals(BubbleEdgeStyle.countValue(10)) && "50".equals(BubbleEdgeStyle.countValue(50)), "gelembung: 5 = bawaan ROM");
        check(BubbleEdgeStyle.isReady("123;app", "123") && BubbleEdgeStyle.isReady("123;", "123") && !BubbleEdgeStyle.isReady("1234;app", "123")
                && !BubbleEdgeStyle.isReady(null, "123") && !BubbleEdgeStyle.isReady(";app", ""), "gelembung: penanda ROM");
        check(BubbleEdgeStyle.canOpenApps("123;app") && !BubbleEdgeStyle.canOpenApps("123;") && !BubbleEdgeStyle.canOpenApps(null), "gelembung: aplikasi boleh jadi gelembung");
        check(BubbleEdgeStyle.isSwipe(80, 20, 77, false) && !BubbleEdgeStyle.isSwipe(70, 0, 77, false) && !BubbleEdgeStyle.isSwipe(80, 200, 77, false)
                && !BubbleEdgeStyle.isSwipe(-80, 0, 77, false), "gelembung: geser ke dalam");
        check(BubbleEdgeStyle.isSwipe(50, 300, 77, true) && !BubbleEdgeStyle.isSwipe(40, 0, 77, true), "gelembung: batal bila jari kembali");
    }
}

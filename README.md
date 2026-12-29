# Ingres Parts

Aplikasi pengaturan bawaan untuk **POCO F4 GT / Redmi K50 Gaming (ingres)** di ROM berbasis AOSP
(LineageOS dan turunannya, AOSPA, dll), Android 16 dan 17. Muncul sebagai entri **Ingres Parts**
di halaman utama Setelan.

Repo ini juga berisi **CPU/GPU per Aplikasi** (IngresPerf), dulu repo `CPU_GPU_perAPP_ingres`.
Sekarang menjadi bagian dari Ingres Parts dan dibuka dari menu **Fitur lain**.

Dibuat oleh [kingD2N](https://github.com/kingD2N). Diuji di Evolution X (Android 17).

## Fitur

Halaman utama berisi ringkasan (status baterai, suhu, arus, profil thermal) dan tujuh kelompok:
**Baterai**, **Performa & thermal**, **Mode game**, **Tombol bahu**, **Layar & sentuhan**, **Alat**
(Wi-Fi + Data seluler, bekukan aplikasi, hemat daya layar mati, pembersih cache, speaker, cadangan, laporan bug), dan **Fitur lain** (hanya tampil bila ada aplikasinya). Tiap
kelompok halaman sendiri; tombol kembali menuju daftar kelompok.
Kolom **Cari fitur** di halaman utama mencari judul, keterangan, dan nama kelompok tiap fitur (kata boleh diacak, huruf besar/kecil diabaikan); ketuk hasil = buka kelompok atau halamannya.

| Fitur | Node | Keterangan |
|---|---|---|
| Info baterai: kesehatan, kapasitas, siklus, suhu, tegangan, arus, daya, charger | `power_supply/battery` (`charge_full`, `charge_full_design`, `cycle_count`), `qcom-battery/real_type`, `power_max` | baterai ingres dua sel seri: kapasitas penuh dikali 2 sebelum dibandingkan dengan desain 4700 mAh; diperbarui tiap 2 detik selama halaman terbuka; arah arus dipelajari saat charger dicabut; waktu cas: mode Normal pakai perkiraan Android sampai 100%, Optimal 80% / Batas kustom dihitung sampai batasnya dari arus sekarang (`charge_full` dan `current_now` sama-sama per rangkaian seri), disembunyikan saat baterai tidak diisi (bypass / ditahan) |
| Batas cas: Normal / Optimal 80% / Batas 50–95% | `qcom-battery/night_charging`, `input_suspend` | batas kustom lanjut cas lagi 5% di bawah batas |
| Bypass charging (eksperimen) | `power_supply/battery/constant_charge_current` | HP memakai daya charger tanpa mengisi baterai; bisa hanya saat main game. Penjaga bypass (`BypassGuard`) mengukur arus baterai tiap 2 detik saat memeriksa, lalu tiap 5 detik: diam (±150 mA) = berjalan; saat memeriksa masih terisi = FCC 0 langsung ditulis ulang, maks. 3 kali (charge pump PD PPS 17 V mengabaikan tulisan pertama, uji Lunaris 23/12/2026); terisi lagi saat berjalan = FCC 0 ditulis ulang (`sys.ingres.parts.fcc_apply`); tetap terisi = tidak berpengaruh; terkuras < -300 mA selama 30 detik = charger kurang kuat; baterai ≤15% dicas biasa sampai 20%. Status tampil di bawah sakelar |
| Batasi daya cas cepat | `power_supply/battery/constant_charge_current` | slider 20–100 W (bawaan 100 W); perkiraan 100 mA arus baterai per watt charger (100 W = 10000 mA, baterai dua sel seri); digabung dengan cas dingin, yang paling ketat yang berlaku; dilepas (`-1`) saat charger dicabut. Kernel ingres kingD2N (ROM dan MIX) juga mengunci FCC maks 10 A ≈ 100 W: `-1` menjadi 10 A, parameter `/sys/module/qti_battery_charger_main/parameters/fcc_cap_ua` (0 = tanpa kunci) |
| Cas dingin | `power_supply/battery/constant_charge_current` | arus cas dibatasi 3 A saat baterai mencapai batas suhu (36–45°C, bawaan 40), 1,5 A di batas+4°C; dilepas (`-1`) di batas−2°C atau saat charger dicabut |
| Bypass saat baterai panas | bypass (FCC 0) + `BypassGuard` | saat dicas dan baterai mencapai batas (38–46°C, bawaan 42) HP memakai daya charger, baterai istirahat sampai turun 3°C (minimal 2 menit); `HotBypass` |
| Peringatan suhu baterai | notifikasi (channel "Peringatan baterai") | sekali saat baterai mencapai batas (40–50°C, bawaan 45), lagi setelah turun 3°C; menyebut daya cas (W), aplikasi di layar, suhu CPU, atau layar mati; `TempWarning` |
| Notifikasi pengisian | notifikasi tetap (channel "Status pengisian", tanpa suara) + notifikasi Cas selesai (channel "Peringatan baterai") | gaya RROS: selama dicas tampil persen sebagai bilah progres, perkiraan waktu penuh (atau sampai batas cas), daya (W), suhu dan jenis charger, diperbarui saat persen berubah dan tiap 30 detik; saat baterai 100%, mencapai batas kustom, atau ditahan Optimal 80 diganti "Cas selesai" (dicas berapa persen dalam berapa lama) sekali per colokan; bypass tidak pernah "selesai"; cabutan sesaat karena batas cas memutus input (15 detik setelah `input_suspend` diubah) tidak dihitung; semua dihapus saat charger dicabut; sakelar di Baterai; `ChargeNotice` |
| Boros saat layar mati | `BatteryUsageStats` (izin `BATTERY_STATS`) | sesi layar mati ≥30 menit tanpa dicas dicatat di Riwayat baterai: turun berapa persen, %/jam, dan 3 aplikasi yang paling banyak memakai daya (selisih mAh per UID antara layar mati dan menyala); notifikasi bila >2%/jam selama ≥1 jam; `DrainReport` |
| Profil thermal: Hemat / Harian / Seimbang / Gaming / Performa | `thermal_message/sconfig` (11 / 0 / 20 / 13 / 10) | Seimbang = bawaan ROM (20), tidak ditulis bila tidak diubah |
| Mode game: daftar game, thermal khusus game, sentuhan 480 Hz, overlay FPS & suhu | `touch_dev/bump_sample_rate`, `sde-crtc-0/measured_fps` | aktif saat game di daftar terbuka di layar depan; overlay FPS bisa digeser ke mana saja, posisinya disimpan sebagai permil layar (`OverlayPosition`) supaya pas saat diputar |
| Ping di overlay FPS | koneksi TCP ke `1.1.1.1:443` (cadangan `8.8.8.8:443`) tiap 2 detik, `ConnectivityManager` | jenis jaringan (WIFI/DATA/VPN/LAN) + lama koneksi, mis. `WIFI 23ms`; hanya selama overlay tampil dan sakelarnya menyala (bawaan nyala); bukan ping ke server game; sekitar 0,5 MB/jam; izin biasa `INTERNET` & `ACCESS_NETWORK_STATE` |
| Profil per game | setelan (`game_profiles`) | ikon ⚙ di Daftar game: thermal, sentuhan 480 Hz, overlay, crosshair, dan mode warna khusus game itu; bawaan tiap isian "Ikut Mode game"; pindah langsung dari game satu ke game lain ikut ganti profil; Game Toolbox mengubah isian profil game itu bila ada; `GameProfiles` |
| Crosshair kustom | overlay kecil di tengah layar (`CrosshairOverlay`), jendela *trusted overlay* tanpa sentuhan (izin `INTERNAL_SYSTEM_WINDOW`, app platform) jadi sentuhan tetap tembus ke game | Mode game → Crosshair: bentuk plus/titik/lingkaran/T/silang, warna, ukuran, tebal, celah, opasitas, garis tepi hitam, titik tengah, geser posisi; per game lewat ⚙ Profil game (nyala/mati + gaya khusus game itu); di dalam game Game Toolbox → Geser crosshair (geser lalu ketuk untuk menyimpan ke game itu); hanya gambar, game tidak disentuh; `Crosshair` |
| Resolusi & batas FPS per game | `GameManager` mode CUSTOM (`updateCustomGameModeConfiguration` + `setGameMode`, izin `MANAGE_GAME_MODE`) | ⚙ Profil game atau ubin Game Toolbox: resolusi 100/90/80/70/60/50% (skala kompatibilitas jendela, berlaku setelah game dibuka ulang) dan batas FPS bawaan/30/40/60/90/120 (frame rate override SurfaceFlinger, langsung berlaku); hanya untuk app berkategori game (`appCategory="game"`/`isGame`), selain itu tertulis tidak didukung; ditulis ulang setelah boot; `GameTuning`, `GameModeControl` |
| Pengingat istirahat | banner gaya HyperOS (`GameBanner`, trusted overlay tanpa sentuhan) | Mode game → Pengingat istirahat: mati/30/45/60/90/120 menit; tiap kelipatan selang sejak game dibuka muncul banner lama main, persen dan suhu baterai selama 7 detik; layar mati/keluar game = hitungan ulang; `BreakReminder` |
| Laporan sesi game | notifikasi (channel "Laporan sesi game", tanpa suara) + Riwayat sesi game (10 terakhir) | sampel tiap 2 detik selama game di depan: FPS rata-rata, 1% terendah, maks; suhu maks CPU & baterai; baterai terpakai (dan %/jam untuk sesi ≥10 menit, tidak dihitung bila sempat dicas); ping rata-rata bila diukur; profil thermal. Keluar sebentar lalu kembali ke game yang sama dalam 1 menit = sesi yang sama; sesi <2 menit tidak dilaporkan; `GameSession` |
| Sentuhan 480 Hz di semua aplikasi | `touch_dev/bump_sample_rate` | pengganti "High touch polling rate" di Setelan |
| Tombol bahu (GameKeys) | `sys.ingres.parts.gamekeys` → `stop`/`start gamekeyd` | tampil bila GameKeys terpasang; dimatikan = layanan aksesibilitas GameKeys dimatikan dan prosesnya dihentikan dulu, lalu gamekeyd dihentikan (sentuhan tidak lagi lewat gamekeyd); cara pakai di halaman |
| Game Toolbox | overlay (tab di tepi, bisa digeser, menempel ke tepi kiri/kanan terdekat; posisi disimpan sebagai permil tinggi layar supaya pas saat diputar) | panel kaca gaya HyperOS Game Turbo: game di belakangnya diburamkan (`BackgroundBlurDrawable`, bila blur lintas jendela aktif; bila mati, mis. Penghemat baterai atau AOSPA/PenguinOS, panel lebih pekat tanpa buram), tepi terang (`GlassEdge`), serasi dengan tampilan Kaca dan bisa dikembalikan ke panel gelap lama di Tampilan Ingres Parts → Panel kaca, ikon & nama game + lama main, statistik FPS/CPU/suhu & persen baterai (tiap detik), pilihan performa (thermal) berbentuk kapsul, kisi ubin bulat (aktif hijau): kunci gestur, blok pop-up, kunci kecerahan, overlay FPS, crosshair, posisi bidik, sentuhan 480 Hz, bypass cas (sakelar utama Bypass charging, statusnya di bawah ubin: aktif/dicek/tanpa charger/tak berefek), resolusi, batas FPS, bersihkan RAM, screenshot; tegak satu kolom, lanskap dua kolom. Kunci gestur (hanya sesi game itu): gestur kembali lewat `back_gesture_inset_scale_left/right` = 0 (nilai asli disimpan dan dikembalikan), beranda/terbaru/tombol navigasi/tarik notifikasi lewat `StatusBarManager.disable` (izin `STATUS_BAR`, lepas sendiri bila app mati). Ikon: Material Icons (Google, Apache-2.0) |
| Mode game: sembunyikan notifikasi pop-up, kunci kecerahan, mode warna saat game | `heads_up_notifications_enabled`, `screen_brightness_mode`, `ColorDisplayManager` | nilai asli disimpan dan dikembalikan saat keluar game (juga bila app sempat mati), hanya bila nilainya masih buatan Ingres Parts; game yang juga ada di daftar Game Space (`gamespace_game_list`) diserahkan ke Game Space supaya urutan pengembalian tidak meninggalkan nilai 0 |
| Aksi tombol bahu | `xm_gamekey` → `KEYCODE_F1`/`F2` lewat layanan aksesibilitas | volume media (tekan = naik, tahan = terus turun), buka aplikasi pilihan, senter, kamera, screenshot, putar/jeda, bunyi/getar, kunci layar; aksi terpisah untuk tombol atas, bawah, dan kedua tombol bersamaan (selisih ≤150 ms, logika di `TriggerGesture`); di game dari daftar tombol milik GameKeys bila sakelar GameKeys menyala, dan menjalankan aksi juga di dalam game bila GameKeys dimatikan (aplikasi GameKeys tidak menyaring tombol, dan hanya membaca game yang dibuka saat jendela berganti, jadi gamekeyd tidak dinyalakan/dimatikan per game); layanan aksesibilitas menyala bawaan (selalu menyala bila Game Toolbox atau aksi tombol bahu dipakai); bila dimatikan/dinyalakan di Setelan > Aksesibilitas, pilihan itu diikuti |
| Efek cahaya | overlay di tepi layar (`TriggerGlow`, `EdgeGlowView`), jendela *trusted overlay* tanpa sentuhan; tombolnya dibaca dari `KEYCODE_F1`/`F2` lewat layanan aksesibilitas | Tombol bahu → Efek cahaya: tepi layar di sebelah tombol menyala selama tombol bahu ditekan, terkunci di letak tombol POCO F4 GT (`GlowStyle.DEVICE_UPPER`/`DEVICE_LOWER`, permil tinggi layar, jadi tidak bergeser saat DPI diganti) dan ikut pindah sisi saat layar diputar di game; matikan "Pas di tombol POCO F4 GT" untuk mengatur letaknya sendiri dengan slider. Tab Game Toolbox memakai cahaya yang sama dan makin terang saat disentuh; warna, panjang, dan terangnya bisa diatur. Keduanya bisa dimatikan sendiri-sendiri |
| Mode warna | mode QDCM (Setelan > Tampilan > Warna) | sama dengan Setelan, ditambah mode khusus saat main game. Dialognya tetap terbuka dan menampilkan warna contoh. Menurut kalibrasi panel: Saturated dan Standard tanpa pemetaan gamut (hanya beda gamma tipis), Vivid/Original/P3 saling mirip, sRGB paling kalem |
| Warna Material | `Settings.Secure` `theme_customization_overlay_packages` (sama dengan Wallpaper & gaya, dibaca ThemeOverlayController SystemUI; izin `WRITE_SECURE_SETTINGS`) | Layar & sentuhan → Warna Material: warna sistem dari wallpaper atau warna pilihan (16 warna siap pakai + rona/kepekatan kustom), gaya palet (Tonal, Cerah, Ekspresif, Lembut, Pelangi, Salad buah, Monokrom); kunci font/bentuk/ikon di setelan itu tidak disentuh. Tampilan Ingres Parts ikut warna sistem (bawaan) atau hijau Ingres klasik |
| Tampilan Ingres Parts: Klasik / Kaca / Kaca + foto | setelan `ui_glass`; foto disalin ke penyimpanan aplikasi (`UiPhoto`) | ikon palet di halaman utama, atau Layar & sentuhan → Tampilan Ingres Parts. **Klasik** (bawaan) = tampilan hitam seperti semula. **Kaca** = latar berwarna aksen. **Kaca + foto** = foto dari galeri (pemilih foto Android, tanpa izin penyimpanan), bisa digeser dan diperbesar (`PhotoCrop`). Berlaku di semua halaman dan dialog Ingres Parts; aplikasi lain di Fitur lain (LED, CPU/GPU per Aplikasi, JamesDSP) punya tampilannya sendiri. Slider: buram kaca 0-40, gelapkan latar 0-80%, kepekatan kartu 4-28%. Foto diburamkan **sekali** di seperempat ukuran layar saat foto atau slider berubah (`PhotoBlur`), lalu tiap kartu hanya menggambar bagian gambar itu yang ada di belakangnya (`GlassBrush`), jadi tidak ada blur per frame saat halaman digulir. Tulisan dijaga terbaca (`GlassStyle`): foto terang digelapkan otomatis, kontras tulisan putih di kartu minimal 7:1 terhadap terang foto. Warna aksen: ikut sistem, hijau Ingres, atau diambil dari foto. Foto tidak ikut Cadangan setelan |
| Info Overlay | jendela `TYPE_APPLICATION_OVERLAY` tanpa sentuhan (*trusted overlay*, di bawah status bar & panel notifikasi); suhu dari `/sys/devices/virtual/thermal/thermal_zoneN/temp` (sepolicy `sysfs_thermal` baca saja, cadangan thermal HAL), arus `current_now`, `TrafficStats`, `ActivityManager.MemoryInfo`, `measured_fps` | Layar & sentuhan → Info Overlay (pengganti Cool Tool tanpa iklan): 1-2 baris teks di atas layar, bawaan baris 1 = 🔥suhu CPU (thermal_zone31) 🔋suhu baterai •arus mA di kanan atas, latar transparan, 0,5 detik. Isi tiap baris dipilih (persen baterai, kecepatan internet, RAM, FPS), ukuran & warna per baris, warna suhu otomatis, latar gelap 0-100%, sembunyikan di layar penuh & game. Posisi terkunci: tidak bisa disentuh/digeser di layar, hanya diatur di halamannya (kiri/tengah/kanan atas + jarak X/Y dp); posisi miring (lanskap) terpisah dari posisi tegak: posisi sendiri (bawaan tengah atas), sama dengan tegak, atau disembunyikan; selama halaman terbuka overlay tampil sebagai pratinjau. Pembacaan di thread latar, berhenti saat layar mati; `InfoOverlayStyle` |
| Status bar 2 baris | tambalan SystemUI `statusbar/patch.py pasang\|lepas <SystemUI>` (dipanggil skrip build ROM), setelan `Settings.Secure ingres_status_bar_rows` | Layar & sentuhan → Status bar 2 baris (tampil hanya di ROM yang SystemUI-nya ditambal: semua ROM A16 & A17 di menu server; di RROS, yang sudah punya status bar 2 baris sendiri, bagian atas halaman menjadi pilihan "Bawaan ROM" atau "Ingres Parts": kelas `Rows*` diturunkan dari `DualRowLayout` RROS sehingga bawaannya utuh, memilih Ingres Parts mematikan `use_dual_statusbar_mod` dan mengembalikannya saat kembali ke bawaan, dan sakelar bawaan yang menyala selalu didahulukan): kiri = jam & kecepatan internet di atas, operator/logo/ikon notifikasi di bawah (chip aktivitas dan pemantau trafik LineageOS di sampingnya setinggi dua baris); kanan = 2 baris atau 1 baris di atas/tengah/bawah (bawaan bawah, atasnya untuk Info Overlay); tukar baris, geser halus per baris, hanya potret. Di halaman yang sama (berlaku juga saat 2 baris mati): ukuran huruf jam 70-180% (`RowsClock`), warna ikon dan teks sendiri, dan warna jam berbeda (`RowsTint`: gambar dikalikan warna pilihan, jadi ikon hitam di latar terang tetap hitam; chip aktivitas dan layar kunci tidak ikut). Tidak ada view yang dipindah: tiga LinearLayout diganti kelas `Rows*` yang menyusun anaknya jadi 2 baris; view yang hanya ada di sebagian ROM ditulis `patch.py` ke `RowsIds.java` sesuai layout ROM itu, dan susunan yang tidak dikenali dilewati tanpa menggagalkan build; setelan mati = susunan asli, galat saat mengukur = kembali ke susunan asli. Darurat: `settings delete secure ingres_status_bar_rows`. Uji tata letak: `statusbar/test/RowsTest.java` dan `RowsNativeTest.java` (RROS); logika bersama `StatusBarRows` |
| Gelembung | tambalan framework `bubbles/patch.py pasang\|lepas <frameworks/base>` (dipanggil skrip build ROM), setelan `Settings.Secure ingres_bubble_max` | Layar & sentuhan → Gelembung (tampil hanya di ROM yang framework-nya ditambal, semua ROM A16 & A17 di menu server; `BUBBLES=0` = build tanpa tambalan: SystemUI menulis nomor build ke `ingres_bubbles_ready` saat mulai). Jumlah gelembung 5-50 (5 = bawaan ROM; aslinya dibatasi yang muat selebar layar); baris yang lebih panjang dari layar digeser ke samping (`IngresBubbleRow`; lanskap ke atas/bawah), menarik gelembung ke bawah tetap menutupnya, gelembung yang baru dipilih dibawa masuk layar. `RecentTasks`: aplikasi di gelembung tidak ikut dihitung di batas 48 aplikasi terbuka, kalau tidak gelembung lama ditutup sistem. Garis tepi (`BubbleEdge`, bawaan mati): geser ke dalam = buka/tutup gelembung, geser lalu tahan atau belum ada gelembung = panel aplikasi (`BubblePanel`, urut pemakaian terakhir, tanpa launcher yang sedang dipakai), tekan lama lalu geser = pindahkan; panjang maksimal 200dp karena hanya itu yang dikecualikan Android dari gestur kembali. SystemUI menerima perintahnya lewat siaran `org.ingres.parts.action.BUBBLES` yang hanya bisa dikirim pemegang `STATUS_BAR_SERVICE`. Jangkar diperiksa semua dulu; bila ada yang tidak dikenali tidak satu berkas pun diubah dan build tetap jalan. Darurat: `settings delete secure ingres_bubble_max` Semua jendela melayang Ingres Parts wajib ditandai `trusted()` (`TrustedOverlay.kt`): tanpa itu pemasang aplikasi Lunaris dan halaman pembayaran menolak sentuhan karena merasa layarnya tertutup |
| DPI per aplikasi | tambalan framework `perappdpi/patch.py pasang\|lepas <frameworks/base>` (dipanggil skrip build ROM), setelan `Settings.Secure ingres_per_app_dpi` | Layar & sentuhan → DPI per aplikasi (tampil hanya di ROM yang framework-nya ditambal: framework menulis nomor build ke `ingres_per_app_dpi_ready` saat boot): kepadatan (DPI), lebar-dp minimal, dan skala font 50-300% tiap aplikasi; 0 = ikut sistem. Hanya lebar-dp yang diatur = density menyesuaikan, seperti "Lebar terkecil" di Opsi developer; keduanya diatur = density dari DPI, tata letak (mis. tablet di ≥ 600) dari lebar-dp. Kelas `com.android.server.wm.PerAppDpi` menerapkannya di akhir `resolveOverrideConfiguration` milik `ActivityRecord` dan `WindowProcessController`, dan di window context (isi web Chrome/WebView); ukuran layar dalam dp ikut dihitung ulang. Setelan dimuat dari `ActivityTaskManagerService.retrieveSettings`, bukan dari jalur konfigurasi, karena proses sistem pertama didaftarkan sebelum Settings siap. Aplikasi tanpa entri tidak disentuh. Aplikasi yang membaca density langsung dari `Display.getMetrics` tetap melihat density layar. Setelah disimpan, aplikasinya dihentikan paksa supaya langsung berlaku. Jangkar diperiksa semua dulu; bila ada yang tidak dikenali tidak satu berkas pun diubah dan build tetap jalan. Darurat: `settings delete secure ingres_per_app_dpi`, lalu tutup paksa aplikasinya. Uji: `perappdpi/test/PerAppDpiTest.java`; format setelan `logic/PerAppDpi.java` |
| Palet kustom (Monet) | fabricated overlay `org.ingres.parts:ingres_monet` di atas `android:color/system_*_light` / `_dark` (`OverlayManager`, izin `CHANGE_OVERLAY_PACKAGES` + daftar privapp di addons) | Layar & sentuhan → Warna Material → Monet yang dipakai: Bawaan ROM (awal; overlay dilepas, menu Monet ROM bekerja seperti biasa) atau Ingres Parts → Palet kustom (pengganti ColorBlendr untuk warna sistem): templat neon di atas hitam (9 rona, bawaan hijau hitam) atau ikut Warna Material, kepekatan aksen dan netral, hitam pekat, 65 warna bisa diubah satu per satu (ketuk kotak, kode RRGGBB atau slider). Tema terang memakai palet biasa serona. Teks dijaga kontras minimal 3:1. Tingkat palet tanpa akhiran juga ditulis (nilai terang dan gelap) supaya menang atas overlay tema hitam ROM. Sisa overlay ColorBlendr dimatikan otomatis bila aplikasinya sudah dicopot. SystemUI menaikkan overlay warnanya saat boot dan saat wallpaper berubah; `MonetColors` memeriksa urutan overlay lewat siaran `OVERLAY_CHANGED` dan menaikkan palet ini lagi (paling banyak 5 kali per menit). Tidak ada tema per aplikasi. Darurat: `cmd overlay disable org.ingres.parts:ingres_monet` (setelannya ikut mati). Logika `MonetPalette` |
| Riwayat baterai | file di penyimpanan app (7 hari); `BatteryUsageStats` | waktu layar menyala (hari ini, kemarin, sejak charger dicabut, %/jam saat layar nyala, batang 7 hari), aplikasi pemakai baterai hari ini (selisih per UID sejak bacaan pertama hari itu, tahan reset statistik; `DailyUsage`), sesi cas (persen, durasi, suhu & arus maks), grafik 24 jam, pemakaian saat layar mati |
| Kalibrasi baterai | batas cas & bypass (lihat di atas) | Baterai → Kalibrasi baterai: 3 tahap dengan notifikasi tiap tahap: cas sampai 100% lalu tetap dicolok 30 menit → pakai sampai ≤5% → cas sampai 100% tanpa dicabut + 30 menit. Selama kalibrasi batas cas dan bypass biasa ditunda (cas dingin, batas daya, bypass panas tetap); berhenti sendiri setelah 4 hari; tahap disimpan (tahan reboot); `Calibration` |
| Animasi charger | jendela `TYPE_NAVIGATION_BAR_PANEL` (izin `STATUS_BAR_SERVICE`, *trusted overlay*, tanpa sentuhan) seperti riak charger SystemUI | Baterai → Animasi charger: diputar sekali saat charger dicolok (`ACTION_POWER_CONNECTED`), juga di layar kunci; layar dinyalakan bila mati (bisa dimatikan); dilewati selama game; label daya dari watt maksimum charger. Gaya dari ResurrectedRemix OS (`charging/`, Apache-2.0, kode gambar tidak diubah): Gelembung HyperOS, Kebangkitan neon, Defibrilator, Cincin denyut, Petir, Kapsul One UI, Bola OriginOS, SuperCharge, dan tiga gaya BlissRoms. Sumber: Bawaan ROM (bawaan), Ingres Parts, atau Mati. Selain Bawaan ROM, animasi cas ROM dimatikan supaya tidak bertumpuk (`RomAnimations`, `Settings.System`: Lunaris `charging_animation`=0 juga untuk "91% ⚡" dari Notifier, semua ROM A17 lewat tambalan SystemUI `chargeanim/patch.py pasang\|lepas <frameworks/base>` yang dipanggil skrip build (EvoX: `fix_charge_anim_switch` di build-evox.sh), `charging_animation_enabled`=0, RROS `rr_charging_animation`=none); nilai asli disimpan dan dikembalikan saat kembali ke Bawaan ROM. ROM A16 yang animasi cas bawaannya belum bisa dimatikan (AxionOS, AlphaDroid; device tree mengisi `sys.ingres.parts.rom_charge_anim=1`): menu ini disembunyikan dan sumbernya selalu Bawaan ROM |
| Animasi layar mati | `Settings.System` `screen_off_animation` (mesin animasi ROM di system_server) | Layar & sentuhan → Animasi layar mati: Bawaan ROM (ikuti Pengaturan ROM) atau Ingres Parts (gaya dipilih di sini). Hanya satu mesin animasi, jadi tidak pernah bertumpuk. Lunaris/EvoX/crDroid/DerpFest: 16 gaya (0–15, `DisplayPowerController`/`ElectronBeam`); PenguinOS 7, Infinity X 6, AlphaDroid & Mist 3 gaya pertama (`sys.ingres.parts.screen_off_styles` di device tree); RROS: 11 gaya RR (100–110, `ScreenOffShaders`) + 7 gaya upstream, acak gaya (`rr_screen_off_shuffle`) dimatikan; ROM lain: tidak tersedia. Tombol Coba mematikan layar (`goToSleep`, izin `DEVICE_POWER`) |
| Kaca & blur sistem | tambalan framework `glass/patch.py pasang\|lepas <frameworks/base>` (dipanggil skrip build ROM, `GLASS_FX=0` = tanpa), setelan `Settings.Secure` `ingres_dialog_fx` dan `ingres_glass_apps` | **EvoX Android 17 dan Lunaris Android 16.** Layar & sentuhan → Kaca & blur sistem (tampil hanya di ROM yang framework-nya ditambal). **Dialog dan pop-up**: Bawaan ROM atau Ingres Parts: layar di belakang dialog blur dan redup, permukaan kaca `AxDialogBlurController` milik ROM juga di aplikasi biasa dan menu pop-up, muncul membal (`IngresWindowFx`), sudut dialog bisa diatur 0 (kotak) sampai 40 dp atau ikut aplikasinya (`IngresGlass.roundSurface`; lembar selebar layar, dialog Compose, dan toast tidak diubah). **Aplikasi transparan**: Mati, Aplikasi pilihan, atau Semua aplikasi gelap (kecuali game, kamera, dan yang dikecualikan): jendela aplikasi memperlihatkan wallpaper yang diburamkan dan diredupkan (`IngresGlass`), latar gelapnya dihapus dan kartunya dibuat tembus pandang di hwui (`IngresGlass.h`). Bilah dan judul yang sewarna dengan halaman ikut menyatu; panel tetap menutupi tulisan yang digulir di belakangnya (`SkBlendMode::kSrc`), yang tembus hanya wallpaper. Daftar yang ditarik melewati ujungnya direnggangkan langsung di tempat, tidak lewat lapisan terpisah, karena di lapisan itu latar gelap aplikasi ikut terlihat dan seluruh daftar tampak hitam sebentar. Tata letak lebar (bilah menu di samping, mis. DPI kecil) juga dikenali. Mode semua melewati aplikasi yang tema dan latar jendelanya terang; bila aplikasinya ternyata gelap (sering di aplikasi Compose), centang di Aplikasi pilihan supaya selalu ikut. Jendela aplikasi dikenali dari activity-nya, bukan dari callback jendela, karena AppCompat menggantinya. Mendatar dengan latar hitam murni (video, foto layar penuh) dibiarkan hitam. Di gelembung, latar wadahnya (SystemUI) ikut dibuat tembus pandang supaya aplikasi tidak hitam selama animasi buka dan tutup. Hanya mode gelap, berlaku saat aplikasi dibuka lagi; game, Flutter, dan halaman web tetap pekat |
| Animasi layar hidup | `glass/services/ScreenOnEffect.java`, setelan `Settings.Secure ingres_screen_on_animation` | **EvoX Android 17 dan Lunaris Android 16.** Layar & sentuhan → Animasi layar mati → Saat layar hidup: Bawaan ROM, Sama dengan layar mati, atau gaya lain (16 gaya layar mati diputar mundur, 0,48 detik). Isi layar diambil ulang tiap 60 ms selama efek, karena layar kunci sering masih memudar masuk dari hitam. Dilewati saat bangun dari AOD atau sensor kedekatan; bila gagal atau terlambat, lapisannya dibuang dan layar menyala seperti biasa |
| Cadangan setelan | satu file teks pilihan pengguna (`SettingsBackup`, `BackupCodec`, `BackupParts`) | Alat → Cadangkan/Pulihkan setelan (mis. sebelum clean flash): semua setelan Ingres Parts, DPI per aplikasi (`ingres_per_app_dpi`), CPU/GPU per aplikasi dan LED (lewat `BackupProvider` di `org.ingres.perf` dan `org.lineageos.leds`, izin signature `STATUS_BAR_SERVICE`), warna Material, dan foto latar (base64). Langsung berlaku tanpa reboot; aplikasi yang DPI-nya berubah ditutup. Profil CPU/GPU untuk aplikasi yang belum terpasang disimpan sampai aplikasinya dipasang. File dari versi lama tetap bisa dipulihkan. Tidak ikut: posisi tombol GameKeys, Dolby, dan JamesDSP (aplikasi terpisah), pintasan layar utama, serta catatan (riwayat baterai, laporan game). Setelan baru wajib ditambahkan ke `PartsPrefs.BACKUP_TYPES` |
| Laporkan bug | `Download/IngresParts/*.zip` | info ROM, setelan, baterai, getprop, logcat (izin READ_LOGS) |
| Mode warna Flat | `disp-DSI-0/disp_param` = `6 1` | ditulis ulang saat layar menyala (panel ingres tidak mendukung DC dimming) |
| Pembersih speaker | speaker bawaan | nada 165 Hz 30 detik, volume dikembalikan sesudahnya |
| Wi-Fi + Data seluler | `Settings.Global` `mobile_data_always_on=1` + `network_avoid_bad_wifi=1` (izin `WRITE_SECURE_SETTINGS`) | Alat → Jaringan: data seluler tetap tersambung saat Wi-Fi aktif dan langsung mengambil alih bila Wi-Fi tanpa internet/buruk. Bukan penggabungan kecepatan (satu koneksi tetap lewat satu jaringan). Pintar: data siaga hanya saat layar menyala (layar mati → `mobile_data_always_on=0`, hemat baterai). Pilihan disimpan di setelan Ingres Parts dan diterapkan lagi saat boot; mati = bawaan Android; `NetCombo` |
| Hemat daya layar mati | `LocationManager.setLocationEnabledForUser` (`WRITE_SECURE_SETTINGS`), `BluetoothAdapter.disable/enable` (`BLUETOOTH_CONNECT` + `BLUETOOTH_PRIVILEGED`), `IActivityManager.performIdleMaintenance` (`SET_ACTIVITY_WATCHER`) | Alat → Hemat daya layar mati, keduanya mati bawaan. **Lokasi & Bluetooth mati otomatis** setelah layar mati 15/30/60 menit (AlarmManager), dinyalakan lagi saat layar menyala; hanya yang dimatikan Ingres Parts yang dinyalakan lagi; Bluetooth dibiarkan bila ada perangkat tersambung (profil audio atau GATT). **Rapikan RAM**: 10 menit setelah layar mati, bila RAM tersedia < 20% atau `lowMemory`, Android menjalankan perawatan memorinya sendiri (pemadatan proses, sama seperti saat Doze), maks. sekali tiap 2 jam; `IdleRules` |
| Notifikasi JamesDSP | `INotificationManager.updateNotificationChannelForPackage` (`STATUS_BAR_SERVICE`) | ROM dengan JamesDSP (Lunaris): kanal `service_status` ("Pemroses audio aktif") dimatikan **sekali** saat Ingres Parts mulai / layar menyala sampai berhasil, seperti dimatikan pengguna (dikunci, Android tidak menaikkannya lagi). JamesDSP tetap jalan; peringatan JamesDSP lain tetap muncul; bila pengguna menyalakan kanalnya lagi, dibiarkan; `JamesDspNotification` |
| Pembersih cache aplikasi | `StorageStatsManager` (izin `PACKAGE_USAGE_STATS`), `PackageManager.deleteApplicationCacheFiles` (izin `INTERNAL_DELETE_CACHE_FILES`, signature: tanpa izin ini Android 16/17 diam-diam mengabaikan hapus cache) | Alat → Pembersih cache aplikasi: total cache, daftar aplikasi terbesar dulu (ketuk = bersihkan aplikasi itu saja), Bersihkan semua (aplikasi yang sedang dipakai dilewati: terlihat, musik, panggilan, layanan latar depan). Jadwal otomatis Mati (bawaan) / Harian / Mingguan lewat JobScheduler: hanya saat HP diam, dicas, dan baterai tidak lemah, thread prioritas latar, berhenti begitu HP dipakai lagi; cache < 1 MB dilewati; hasil terakhir tampil di Alat. Data, login, dan unduhan aplikasi tidak tersentuh; `CacheClean` |
| Bekukan aplikasi | `PackageManager.setApplicationEnabledSetting` (`DISABLED_USER`, izin `CHANGE_COMPONENT_ENABLED_STATE`), `ShortcutManager.requestPinShortcut`, `AlarmManager` | Alat → Bekukan aplikasi (fungsi seperti Hail, kode sendiri, tanpa root): aplikasi pilihan dinonaktifkan seperti tombol Nonaktifkan di info aplikasi, jadi tidak berjalan, tidak memakai baterai, dan tidak mengirim notifikasi; data dan login tetap. Kisi ikon: abu-abu = beku, ketuk = aktifkan lalu buka, tahan = bekukan/aktifkan, kunci, tambah ke layar utama, info aplikasi, hapus dari daftar (selalu diaktifkan dulu). Bekukan semua / Aktifkan semua; yang dikunci dilewati. **Otomatis** (mati bawaan) langsung/1/5/10/30 menit setelah layar mati, bisa melewati aplikasi yang sedang dipakai (musik, panggilan, layanan latar depan, yang terakhir dibuka), yang punya notifikasi (`ACCESS_NOTIFICATIONS`), atau selama dicas. **Pintasan layar utama** milik Ingres Parts (`FreezeShortcutActivity`), karena ikon aplikasi beku hilang dari launcher; ada juga pintasan Bekukan semua. **Tambah banyak aplikasi** (Layar utama): tandai sebagian atau semua; launcher tetap meminta konfirmasi per aplikasi, permintaan berikutnya dikirim sendiri setelah kotaknya tertutup, dan antrean berhenti bila satu dibatalkan (`HomeQueue`, `FreezeHomeScreen`, izin `REORDER_TASKS` untuk kembali bila launcher pindah ke layar utama). Tidak bisa dibekukan: bagian inti Android (uid < 10000), aplikasi persistent, Play Services, dan launcher, keyboard, telepon, WebView, admin perangkat yang sedang dipakai; diperiksa lagi setiap kali membekukan. Darurat: Setelan → Aplikasi → aplikasinya → Aktifkan, atau `pm enable <paket>`; `FreezeList`, `AppFreezer` Pintasan layar utama: Android mencatat pemilik pintasan dari ikon peluncur aplikasinya, dan tanpa ikon sebagian launcher (Smart Launcher) menampilkan pintasan rusak; karena itu ikon Ingres Parts (`activity-alias` `.HomeIcon`, mati bawaan) dinyalakan saat pintasan pertama dibuat, dan pintasan lama tanpa pemilik diperbaiki otomatis (`HomeShortcuts.repair`) |
| CPU/GPU per Aplikasi | `cpufreq/policy0,4,7`, `kgsl-3d0/devfreq` | profil frekuensi CPU/GPU dan governor per aplikasi (lihat di bawah) |
| Tentang Ingres Parts | `versionName` di `parts/app/AndroidManifest.xml` | baris paling bawah halaman utama: versi (tanggal pembaruan), yang baru, info HP dan ROM yang bisa disalin untuk laporan (tanpa nomor seri, IMEI, atau akun), tautan grup Telegram, kode sumber, laporan masalah, donasi, dan lisensi. Setiap pembaruan fitur: ubah `versionName` dan `about_news_*` di `about_strings.xml` |
| Fitur lain | LED, Dolby, JamesDSP, preset suara ingres | pintasan, hanya yang terpasang |

Bahasa: Indonesia dan Inggris (mengikuti bahasa HP).

## Pasang

1. Tambahkan ke local manifest:

   ```xml
   <project path="packages/apps/IngresParts" name="kingD2N/Ingres_Parts" remote="github" revision="main" />
   ```

   (`remote="github"` = `https://github.com`; sesuaikan dengan nama remote di manifest kamu.)

2. `device.mk` (`INGRES_PARTS` diset **sebelum** inherit sm8450-common, lihat langkah 4):

   ```make
   INGRES_PARTS := true
   $(call inherit-product, device/xiaomi/sm8450-common/common.mk)
   ...
   $(call inherit-product, packages/apps/IngresParts/ingres_parts.mk)
   ```

3. `BoardConfig.mk` (paling bawah):

   ```make
   -include packages/apps/IngresParts/BoardConfigParts.mk
   ```

4. Disarankan, di `device/xiaomi/sm8450-common/common.mk` (LineageOS): sakelar "High touch polling rate"
   di Setelan dihilangkan, supaya sentuhan hanya diatur dari Ingres Parts dan tidak saling menimpa.

   ```make
   ifneq ($(INGRES_PARTS),true)
   $(call soong_config_set, XIAOMI_TOUCH, HIGH_TOUCH_POLLING_PATH, /sys/devices/virtual/touch/touch_dev/bump_sample_rate)
   endif
   ```

5. Build ROM seperti biasa.

Sakelar, diisi di `device.mk` **dan** `BoardConfig.mk` sebelum include:

| Sakelar | Bawaan | Arti |
|---|---|---|
| `INGRES_PARTS_APP` | `true` | aplikasi Ingres Parts; `false` = hanya CPU/GPU per Aplikasi |
| `INGRES_PARTS_PERF` | `true` | CPU/GPU per Aplikasi |
| `INGRES_PARTS_PATH` | `packages/apps/IngresParts` | lokasi repo ini di source |

### Pembaruan dari CPU_GPU_perAPP_ingres

- Path di manifest jadi `packages/apps/IngresParts` (repo lama otomatis diarahkan GitHub ke nama baru).
- `ingres_perf.mk` → `ingres_parts.mk`, `BoardConfigPerf.mk` → `BoardConfigParts.mk`, `INGRES_PERF_PATH` → `INGRES_PARTS_PATH`.
- Profil CPU/GPU yang sudah tersimpan di HP tetap terpakai (nama paket `org.ingres.perf` tidak berubah).
- Entri Setelan > Sistem > CPU/GPU per Aplikasi disembunyikan selama Ingres Parts terpasang; bukanya dari Ingres Parts > Fitur lain.

## Cara kerja

- App `IngresParts` (`org.ingres.parts`) dan `IngresPerf` (`org.ingres.perf`) bersertifikat platform,
  di `system_ext/priv-app`. Keduanya tidak menulis sysfs sendiri: app mengisi properti
  `sys.ingres.parts.*` / `sys.ingres.perf.*`, lalu `init` (`init/*.rc`) yang menulis node.
- Sampling sentuh (driver Goodix Berlin): `bump_sample_rate` 1 = 480 Hz, 0 = 240 Hz. Node ini tidak
  bisa dibaca, jadi nilainya ditentukan penuh dari setelan Ingres Parts.
- Bypass: arus cas (FCC) diisi 0. Saat selesai, FCC dilepas dengan `-1`. Driver `qti_battery_charger`
  meneruskannya ke ADSP sebagai `UINT_MAX` (tanpa batas), jadi pengisian berikutnya tidak terbatasi.
  Menulis angka arus biasa justru menjadi batas tetap sampai reboot.
- Sakelar cas lain di kernel ingres (dicek di `qti_battery_charger*.c`) tidak cocok untuk bypass:
  `qcom-battery/charging_enabled` menulis 0 ke `BATT_CHG_CTRL_LIM`, yang di ADSP Xiaomi berarti
  level thermal 0 (cas penuh), bukan arus 0; `night_charging` hanya menahan di 80%; `input_suspend`
  memutus charger sehingga baterai terpakai. Jadi bypass tetap FCC 0, dijaga `BypassGuard`.
- Mode game memakai aplikasi yang **difokuskan**: jendela mengambang atau split screen di atas game
  dianggap keluar dari game.
- FPS di overlay dan laporan sesi = frame yang benar-benar dikirim ke panel (`measured_fps`, rata-rata
  per detik dari driver), jadi "1% terendah" di laporan adalah rata-rata 1% sampel 2 detik terendah,
  bukan frame time per frame.

### CPU/GPU per Aplikasi

- Profil per aplikasi: frekuensi min/max tiap cluster CPU (little/big/prime), governor CPU, dan min/max GPU.
  Profil **Default** diterapkan ~20 detik setelah boot dan saat aplikasi di depan tidak punya profil.
- Kolom bisa dibiarkan **Tidak diatur** (mengikuti sistem). Nilai sebelumnya dipulihkan saat keluar dari aplikasi berprofil.
- `init.ingres_perf.rc` menulis dengan urutan aman (kernel menolak min > max): governor, lantai min, max, min.
- Node: CPU `cpufreq/policy0` (little), `policy4` (big), `policy7` (prime), GPU `/sys/class/kgsl/kgsl-3d0/devfreq/`.
  Cocok untuk SM8450/SM8475; untuk SoC lain sesuaikan `perf/app/java/org/ingres/perf/logic/PerfNodes.java`
  dan `init/init.ingres_perf.rc`.

## SELinux

`BoardConfigParts.mk` menyesuaikan diri dengan source ROM:

| Folder | Dipasang bila | Isi |
|---|---|---|
| `sepolicy/parts/private` | selalu | properti `sys.ingres.parts.*`, init menulis `sysfs_thermal` |
| `sepolicy/parts/private-a17`, `sepolicy/perf/private-a17` | Android 17 | properti untuk `platform_app_36` |
| `sepolicy/parts/vendor` (+`-a17`) | tipe `vendor_sysfs_battery_supply` & `vendor_sysfs_graphics` ada | baterai, overlay FPS, `disp_param` di AOSPA |
| `sepolicy/parts/vendor-touch` | tipe `vendor_sysfs_touch` ada | sentuhan 480/240 Hz |
| `sepolicy/parts/vendor-touch-genfs` | `bump_sample_rate` belum diberi label di `device/xiaomi` (mis. AOSPA) | label `vendor_sysfs_touch` |
| `sepolicy/parts/vendor-displayfeature` | tipe `vendor_sysfs_displayfeature` ada (LineageOS) | mode Flat |
| `sepolicy/perf/private` | CPU/GPU per Aplikasi aktif | properti `sys.ingres.perf.*`, init menulis cpufreq |
| `sepolicy/perf/vendor` (+`-a17`) | tipe `vendor_sysfs_kgsl` ada | GPU |

Android 17 dikenali dari `platform_app_36` di `system/sepolicy`. Bila sebuah tipe tidak ada, build tetap
jalan dan muncul peringatan `IngresParts: ...` di log.

## Integrasi dengan aplikasi lain (opsional)

Menu **Fitur lain** membuka aplikasi ini bila terpasang:

- LED: `org.lineageos.leds/.MainActivity`
- CPU/GPU per Aplikasi: `org.ingres.perf/.ui.PerfActivity` (repo ini)
- Dolby: `org.lunaris.dolby/.ui.DolbyActivity`
  (akses notifikasi Dolby diberikan otomatis tiap boot bila mati; ROM bisa mematikannya dengan
  `sys.ingres.parts.dolby_listener=0` di system.prop, mis. Infinity X)
- JamesDSP: `james.dsp/me.timschneeberger.rootlessjamesdsp.activity.MainActivity` (ROM tanpa Dolby,
  mis. Lunaris A16; ikon peluncurnya dibuang saat build ROM)

**Pasang preset suara ingres** tampil bila JamesDSP terpasang dan ROM memasang
`/product/etc/jamesdsp/ingres-preset.tar`. Preset dibuka di JamesDSP lewat `JamesDspPresetProvider`
(tidak diekspor, izin baca diberikan lewat intent); pilih "Impor dan aktifkan". Sebelumnya buka menu
⋮ → Preset di JamesDSP sekali: folder Presets baru dibuat di situ, tanpa itu impor gagal. JamesDSP tidak punya
cara mengatur nilai bawaan dari luar, jadi preset dipasang sekali dengan satu ketukan ini.

Bila aplikasi itu memindahkan ikon peluncur / entri Setelannya ke activity-alias bernama
`LauncherEntry` / `SettingsEntry` (lihat `parts/app/kotlin/org/ingres/parts/EntryPoints.kt`), Ingres Parts
menyembunyikan entri ganda itu supaya semua fitur ada di satu menu. IngresPerf di repo ini sudah memakai alias.

## Hindari bentrok

- Jangan dipasang bersamaan dengan paket `vendor/ingres/addons` yang `INGRES_ADDONS_PARTS` / `INGRES_ADDONS_PERF`-nya menyala; isinya sama.
- Modul KernelSU/Magisk yang menulis `sconfig` (mis. DThermal) menimpa profil thermal; yang terus menulis `scaling_max_freq` menimpa profil CPU. Matikan salah satunya.
- AOSPA: XiaomiParts punya "profil thermal per aplikasi" (mati bawaan). Biarkan mati.
- Bila langkah 4 dilewati, sakelar "High touch polling rate" di Setelan ikut mengatur node sentuhan yang sama.

## Cek di HP (terminal root)

```sh
getprop | grep -e ingres.parts -e ingres.perf
dumpsys jobscheduler org.ingres.parts | grep -A3 "JOB #"   # jadwal pembersih cache
cat /sys/devices/virtual/thermal/thermal_message/sconfig
cat /sys/class/qcom-battery/night_charging /sys/class/qcom-battery/input_suspend
dmesg | grep "report rate switch" | tail -2      # 480HZ / 240HZ
dmesg | grep avc | grep -e ingres -e init | tail
```

## Tes logika (di PC)

```sh
javac -d /tmp/parts $(find parts/app/java parts/app/test -name "*.java") && java -cp /tmp/parts org.ingres.parts.logic.HostTests
javac -d /tmp/perf $(find perf/app/java perf/app/test -name "*.java") && java -cp /tmp/perf org.ingres.perf.logic.HostTests
```

## Lisensi

Apache-2.0

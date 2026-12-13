# SmartHub — Honda Vario 125 Old (KZR)

Catatan tujuan, rancangan awal, keputusan sementara, dan pekerjaan yang belum
diverifikasi untuk proyek SmartHub. Dokumen ini menjadi ringkasan konteks
proyek, bukan instruksi pemasangan final.

## Panduan dan progres

- [RULEBOOK_GLOBAL.md](./RULEBOOK_GLOBAL.md): aturan kerja lintas proyek
  SmartHub.
- [ROADMAP.md](./ROADMAP.md): acuan aktif tahapan software/hardware,
  ketergantungan, gerbang, dan cara mencatat hasil. Jika urutan catatan lama
  berbeda, gunakan roadmap ini.
- [HARDWARE_PLAN.md](./HARDWARE_PLAN.md): inventaris dan rencana komponen
  dasar di sekitar ESP32-S3, tanpa penetapan wiring kendaraan.
- [SmartHub_Relay/README.md](./SmartHub_Relay/README.md): relay cloud satu
  perangkat untuk telemetri baca-saja; belum dideploy atau diverifikasi pada
  perangkat. Lokasi yang tersedia berasal dari ponsel, bukan GPS motor.
- [TUTORIAL.md](./TUTORIAL.md): panduan bertahap untuk pemula; kerjakan hanya
  tahap yang sedang dibahas.
- [PROGRESS.md](./PROGRESS.md): log keputusan, pekerjaan selesai, dan langkah
  berikutnya.

Roadmap menentukan scope aktif. Sasaran lama atau rencana jangka panjang di
README ini bukan persetujuan untuk mengimplementasikan fitur tersebut.

## Status terkini — 12 Desember 2026

- Baseline P0 BLE/Wi-Fi/HTTPS lulus untuk uji meja yang tercatat; ini bukan
  validasi jangka panjang.
- Target build ESP-IDF terpisah dengan Secure Boot v2 dan enkripsi NVS/flash
  berhasil dibangun. Target ini belum di-flash; tidak ada eFuse yang diubah.
  Atas keputusan pengguna, subtahap identitas persisten secure kini **di-hold**
  karena kompleksitasnya belum sebanding dengan kebutuhan prototipe dan tidak
  ada board uji atau recovery yang terbukti. Target tersebut hanya arsip build;
  jangan flash atau mengubah eFuse. Lihat
  [README target secure build](./SmartHub_TFT_BLE/idf_secure/README.md).
- Tahap software berikutnya adalah S3: verifikasi kualitas alur Android yang
  sudah ada pada baseline, tanpa memperluas ke cloud atau kendali kendaraan.
  Urutan detail ada di [ROADMAP.md](./ROADMAP.md).
- Rute Google dilaporkan berhasil di aplikasi Android dan payload BLE
  dilaporkan diterima ESP32. Modul TFT MSP3520 ILI9488 SPI 480 x 320 telah
  menjalani uji tampilan dasar di meja; pengguna melaporkan layar dan halaman/
  demo berhasil. Satu rute Android juga diterima melalui BLE dan dilaporkan
  tampil di TFT. Pemetaan touch lima titik dan swipe kiri/kanan antarhalaman
  berhasil diuji. Pemetaan tersimpan sebagai konstanta firmware, bukan NVS.
  Tegangan VCC saat uji belum dicatat; penggunaan kendaraan dan konsumsi daya
  belum diuji.
  Multimeter terakhir tercatat belum tersedia pada
  11 Desember; pengukuran konsumsi daya belum dilakukan.
- Relay cloud belum dideploy. Kontrol kendaraan tetap nonaktif dan belum
  menjadi bagian implementasi yang tervalidasi.

Pada build Android terbaru, perangkat BLE yang telah terhubung aman diingat
secara terenkripsi untuk percobaan reconnect saat aplikasi dibuka kembali.
Jika izin Bluetooth dipulihkan, aplikasi mencoba lagi saat kembali aktif atau
izin diberikan di menu BLE. Disconnect atau Cancel reconnect menghapus pilihan
tersebut. Pengujian ponsel telah mencakup buka ulang aplikasi, pemulihan izin
lewat pengaturan, Bluetooth off/on, Disconnect dan Cancel; jarak fisik serta
ketahanan jangka panjang belum diuji. Fitur ini tidak menjamin koneksi saat
aplikasi dihentikan atau berjalan lama di background.

Pada build Android terbaru, ringkasan Wi-Fi menunjukkan
umur laporan ESP32 atau hasil pemeriksaan LAN. Indikator tidak lagi dianggap
terkini setelah 60 detik tanpa laporan/pemeriksaan baru; ini bukan pemeriksaan
otomatis dan tidak menjamin jaringan masih tersedia dalam interval tersebut.

## 1. Tujuan proyek

Proyek ini ditujukan untuk Honda Vario 125 Old (KZR) dan mencakup:

1. Memasang fusebox eksternal 6 slot untuk membagi suplai aksesori.
2. Menyelidiki dan menangani lampu/speedometer yang kadang berkedip saat
   mesin hidup.
3. Tujuan jangka panjang yang belum diimplementasikan: kontrol jarak jauh
   berbasis ESP32 untuk:
   - Mengaktifkan atau mematikan kontak/ACC.
   - Menjalankan starter dari jarak jauh tanpa seseorang menarik tuas rem.
   - Menyediakan fungsi immobilizer.
4. Memasang display di area kokpit, terpisah secara fisik dari unit ESP32.
5. Membuat aplikasi Android untuk mengontrol sistem.
6. Mengembangkan aplikasi Android yang menjalankan integrasi Maps, Spotify,
   dan notifikasi WhatsApp di ponsel; ESP32/display menjadi antarmuka
   tambahan untuk informasi dan kontrol yang dipilih.

## 2. Kondisi kendaraan dan gejala yang dilaporkan

- Kendaraan: Honda Vario 125 Old, kode KZR.
- Aki yang disebut: Yuasa GTZ6V, 12V, sekitar 5Ah; kondisi dan spesifikasinya
  perlu dikonfirmasi pada unit aktual.
- Lampu speedometer, lampu utama, dan lampu senja kadang berkedip saat mesin
  hidup. Kedip tidak tampak saat hanya kunci kontak ON.
- Ketika lampu jauh dinyalakan, lampu utama tidak berkedip, tetapi lampu
  senja dan speedometer masih dapat berkedip.
- Pada beberapa kejadian, setelah mesin dimatikan dengan menurunkan standar
  samping lalu dinyalakan lagi, kedip menghilang. Gejala tidak selalu muncul.
- Sumber kedip belum ditemukan.
- Tegangan saat starter pernah diingat berada sekitar 9–11V, tetapi belum
  diukur ulang atau dicatat.

Kedip perlu dibedakan dari kebutuhan catu daya ESP32. DC-DC untuk ESP32
tidak otomatis memperbaiki lampu bawaan. Pemeriksaan aki, sistem pengisian,
ground, konektor, dan jalur lampu masih diperlukan sebelum menyimpulkan
penyebabnya.

## 3. Fusebox eksternal

### Tujuan dan rancangan pengguna

- Fusebox eksternal 6 slot, tipe yang sama atau sejenis dengan fusebox OEM.
- Fusebox tidak memiliki busbar internal.
- Setiap slot ditujukan sebagai cabang suplai aksesori tersendiri, dengan
  sekring untuk melindungi cabang tersebut.
- Rancangan awal pengguna: slot 1 sebagai sekring utama dari aki, lalu
  keluarannya dijumper untuk memberi suplai ke sisi input slot 2–6.

### Hal yang harus dipastikan sebelum pemasangan

- Pastikan terminal sisi input dan output setiap slot berdasarkan diagram
  fusebox atau pengujian kontinuitas saat belum tersambung ke aki.
- Tentukan apakah slot 1 memang akan menjadi sekring utama untuk arus
  gabungan semua slot, atau gunakan sekring utama inline dekat aki lalu
  distribusikan suplai yang sudah terlindungi ke sisi input keenam slot.
- Jangan menjumper sisi keluaran antarsekring.
- Rating sekring utama harus sesuai kabel suplai dan arus total yang
  direncanakan. Rating sekring cabang harus sesuai beban serta kabel
  cabangnya.
- Fusebox hanya membagi dan melindungi suplai; fusebox tidak menstabilkan
  tegangan.
- Susunan final dan nilai sekring belum ditetapkan.

## 4. Catu daya ESP32 dan display

Keputusan sementara untuk menyederhanakan rancangan:

- ESP32 dan display memakai satu DC-DC otomotif 12V ke 5V, jika kapasitas
  arusnya cukup untuk beban gabungan.
- Display terpisah secara fisik dari ESP32, tetapi dikendalikan oleh ESP32.
- Daya display tidak diambil dari GPIO atau pin 3,3V ESP32.
- Output 5V hanya boleh masuk ke pin VIN/5V board ESP32 yang benar dan input
  daya display yang sudah diverifikasi.
- Ground DC-DC, ESP32, dan display harus memiliki referensi bersama agar
  komunikasi sinyal berfungsi.

Tegangan aki berubah saat mesin hidup dan dapat turun sesaat ketika starter
bekerja. DC-DC hanya mempertahankan 5V selama input masih berada dalam
rentang kerjanya. Modul harus dipilih berdasarkan spesifikasi aktual:

- Rentang input minimum dan maksimum.
- Proteksi lonjakan serta polaritas terbalik untuk penggunaan otomotif.
- Arus output kontinu yang mencukupi beban gabungan ESP32 dan display.
- Konsumsi saat kendaraan mati, bila sistem perlu standby.

MP1584EN pernah diusulkan sebagai kandidat, tetapi belum dipastikan layak
untuk lonjakan kendaraan. Tegangan 9–11V saat starter masih berupa ingatan,
bukan hasil ukur terverifikasi. Bank kapasitor 18.800uF dan rangkaian
pre-charge yang sempat diusulkan juga belum menjadi keputusan final.

### Spesifikasi modul yang diberikan

- Board pengendali: ESP32-S3-WROOM-1-N16R8, flash 16MB, PSRAM 8MB, USB-serial
  CH343P, dua port USB-C, dan LED RGB WS2812. Detail board carrier tetap
  perlu dicocokkan dengan produk fisik.
- Produk display disebut sebagai "ESP32 Arduino LVGL Smart Display 3.5",
  320 x 480, tegangan kerja 4.75–5.25V. Spesifikasi yang dikirim juga
  menyebut Wi-Fi/Bluetooth, memori, CPU ESP32, dan port USB. Ini memberi
  indikasi produk tersebut mungkin merupakan board display dengan ESP32
  sendiri; produk ini berbeda dari kandidat panel TFT pasif di bawah.
- Panel yang kini dinyatakan tersedia: TFT 3.5 inci ILI9488, 480 x 320,
  antarmuka SPI 4-wire, resistive touch. Foto belakang tampak bertanda
  `3.5 TFT SPI 480X320 V1.0`; kemasan menyebut MSP3520. Uji tampilan dasar
  dan halaman/demo dilaporkan berhasil di meja. Manual menyebut VCC modul
  3.3–5V; logika sinyal 3.3V. Tegangan VCC yang digunakan saat uji belum
  dicatat. Satu rute Android diterima melalui BLE dan dilaporkan tampil.
  Pemetaan touch lima titik serta swipe halaman telah diuji; penggunaan
  kendaraan belum diuji.
- Arus display menurut informasi produk: 180mA pada 5V saat backlight off,
  310mA pada 5V saat backlight maksimum, dan 6mA pada 5V saat deep sleep,
  merujuk pada listing smart display sebelumnya. Jangan menganggap angka
  tersebut berlaku untuk kandidat panel ILI9488 yang baru.
- DC-DC yang dimiliki/direncanakan: modul LM2596 adjustable dengan voltmeter.
  Informasi produk menyebut input 4–40V, output 1.3–37V, dan maksimum 2A.
  Angka tersebut belum memverifikasi ketahanan terhadap transien otomotif,
  kemampuan arus kontinu modul aktual, atau akurasi voltmeternya.
- Tautan produk yang sedang dipertimbangkan:
  - [LM2596-S dengan voltmeter, judul listing 3A/10W](https://shopee.co.id/LM2596-S-DC-DC-Step-Down-Buck-Converter-Built-in-Voltmeter-3A-10W-i.138926279.24959426541?extraParams=%7B%22display_model_id%22%3A184880903035%2C%22model_selection_logic%22%3A3%7D&image_ids=sg-11134201-7rbkf-lqp00me7bm5e84).
  - [TFT ILI9488 3.5 inci, 480 x 320, SPI](https://shopee.co.id/LCD-3.5-Touch-Screen-ILI9488-Inch-480x320-TFT-Display-SPI-i.29614947.23510912248), listing rujukan yang cocok dengan spesifikasi panel yang kini tersedia; varian fisik dan batas listrik tetap perlu dicocokkan.
  - [ESP32-S3 DevKit-C N16R8](https://shopee.co.id/ESP32-S3-DevKit-C-ESP32-S3-N16R8-Development-Board-WiFi-Bluetooth-i.1555409167.53807075175).
- Catatan historis 2 Desember 2026 menyebut kandidat DSP-0110 ST7793 yang
  diperkirakan tiba berikutnya. Kandidat itu berbeda dari panel ILI9488 yang
  tampak pada foto 12 Desember; belum dipastikan apakah kandidat DSP-0110
  pernah menjadi barang yang sama atau terpisah:
  - Display DSP-0110: 3.5 inci, ST7793, 240 x 400, resistive touch,
    MicroSD, disebut kompatibel Arduino UNO/Mega dan menyebut library
    MCUFRIEND_kbv/Adafruit TFTLCD. Gambar produk terbaru menyebut modul
    3.6 inci dan memperlihatkan pin LCD_D0–LCD_D7 serta LCD_WR/RD/RS/CS/RST,
    yang menunjukkan bus LCD paralel 8-bit. Pengguna mengklarifikasi bahwa
    sebutan 3.5 dan 3.6 inci merupakan variasi ukuran untuk produk ini.
  - Gambar pinout tambahan yang dikirim menunjukkan shield TFT touch 2.4 inci,
    bukan ukuran 3.5 inci yang disebut untuk DSP-0110. Tabel pinnya
    mengindikasikan LCD memakai bus paralel 8-bit (LCD_D0–LCD_D7, LCD_WR,
    LCD_RD, LCD_RS, LCD_CS, LCD_RST); pin SD_SS/DI/DO/SCK adalah SPI untuk
    kartu MicroSD, bukan bukti bahwa LCD-nya SPI. Gambar ini mungkin produk
    atau varian yang berbeda; cocokkan dengan barang fisik sebelum wiring.
    Tabel pada gambar juga belum menjelaskan pin/kontrol touch.
  - Diagram koneksi terbaru menunjukkan contoh pemakaian dengan board
    ESP32-WROOM-32 (ESP32 generasi klasik), bukan ESP32-S3. Nomor GPIO pada
    diagram tidak boleh disalin langsung ke board S3; pin harus dipetakan
    ulang dan diperiksa.
  - Pengguna mengonfirmasi pesanan ESP32-S3 DevKitC-1 WROOM-1 N16R8 dengan
    varian ESP-0117 (tanpa port antena eksternal). Listing juga mencampur
    varian N8R2 dan N16R8; varian yang dipilih adalah N16R8.
- Display ST7793 DSP-0110 berbeda dari TFT ILI9488 SPI yang disebut
  sebelumnya. Gambar listing terbaru menunjukkan bus LCD paralel 8-bit,
  bukan SPI; pastikan board fisiknya cocok dengan gambar sebelum wiring.
- Gambar shield 2.4 inci yang dikirim kemudian juga tidak cocok dengan
  spesifikasi DSP-0110 3.5 inci. Jangan menganggap gambar pinout itu milik
  modul yang dimiliki sampai bentuk dan label fisiknya cocok.
- Halaman Shopee tidak dapat diverifikasi langsung melalui pembaca web;
  penilaian tautan berdasarkan nama/spesifikasi yang dikirim pengguna.
  Pastikan varian produk dan pinout pada listing cocok sebelum checkout.
- Rekomendasi pembelian sementara:
  - ESP32-S3 DevKit-C N16R8: cocok sebagai kandidat controller prototipe,
    setelah varian N16R8 dan pinout dikonfirmasi.
    Menurut spesifikasi yang dikirim, chip ESP32-S3 mendukung antarmuka LCD
    paralel; ini berpotensi mengendalikan LCD paralel 8-bit, tetapi pin yang
    tersedia di DevKit, library ST7793, dan level logika tetap harus
    diverifikasi.
  - Antena: pesanan ESP-0117 (tanpa konektor eksternal) sesuai untuk
    percobaan awal bila board berada di boks plastik dan ponsel dekat.
    Tempatkan antena PCB jauh dari logam sebisa mungkin.
  - TFT ILI9488 SPI: kandidat sebelumnya yang sesuai dengan rencana SPI,
    tetapi berbeda dari DSP-0110 yang pada catatan 2 Desember diperkirakan
    tiba berikutnya.
  - TFT DSP-0110 ST7793: perlu diperiksa sebelum diputuskan cocok. Jika
    antarmukanya paralel seperti shield Arduino, wiring dan level logikanya
    lebih rumit daripada SPI dan mungkin memerlukan banyak GPIO/level shifter.
  - LM2596-S: boleh untuk pengujian meja. Klaim "3A/10W" tidak konsisten
    (3A pada 5V adalah 15W); anggap kemampuan kontinu belum terverifikasi.
    Voltmeter LED juga dapat menarik arus saat kendaraan mati. Jangan
    menjadikannya regulator permanen motor tanpa proteksi otomotif yang
    memadai dan data konsumsi standby.
- Rekomendasi penempatan sementara: satu ESP32-S3 dan rangkaian daya/kontrol
  berada di boks kontrol dekat aki; panel TFT dipasang di kokpit. Panel TFT
  pasif tidak membutuhkan ESP32 kedua.
- Antarmuka display aktual harus diketahui sebelum memilih kabel/pin. Jika
  SPI, kabel ke kokpit harus diuji pada panjang sebenarnya dengan clock
  rendah dan dijauhkan dari kabel starter/arus besar. Jika paralel, desain
  wiring/pinout berbeda dan perlu ditinjau sebelum digunakan.
- Pada gambar shield 2.4 inci, antarmuka LCD tampak paralel 8-bit; antarmuka
  kartu SD-nya SPI. Keduanya adalah bus berbeda.
- Gambar terbaru untuk display 3.6 inci juga menunjukkan LCD paralel 8-bit
  dan SPI terpisah untuk kartu SD. Listing yang dibahas menyebut ukuran 3.5
  inci; pastikan varian aktual dari label dan ukuran modul.
- Pengguna mengklarifikasi bahwa label 3.5 dan 3.6 inci adalah variasi
  ukuran untuk produk layar yang sama.
- Diagram koneksi penjual memakai ESP32-WROOM-32 klasik, bukan
  ESP32-S3-DevKitC-1. Diagram hanya referensi topologi; GPIO perlu dipetakan
  ulang untuk board S3. Pastikan juga aturan pemilihan suplai 3.3V/5V pada
  modul sebelum memberi daya; jangan menghubungkan kedua rail bersamaan
  kecuali petunjuk modul secara eksplisit memerlukannya.

LM2596 dapat dipakai untuk pembelajaran/uji meja setelah output disetel dan
diverifikasi. Jangan menganggap spesifikasi input "4–40V" saja membuktikan
modul aman dipasang permanen di motor; proteksi lonjakan kendaraan dan
karakteristik modul aktual masih harus diperiksa.

## 5. Rancangan kontrol dan komponen awal

Komponen berikut pernah muncul dalam rancangan konsep; semuanya masih perlu
diverifikasi berdasarkan datasheet, kebutuhan beban, dan rangkaian motor:

- ESP32-S3-WROOM-1-N16R8.
- TFT 3.5 inci ILI9488, SPI, 480 x 320.
- Sensor getar SW-420.
- Relay latching ACC 12V.
- Relay immobilizer pada jalur yang harus diidentifikasi dan diverifikasi.
- Relay starter.
- Buzzer aktif 12V SFM-27.
- MP1584EN, NTC 5D-11, dioda 1N5822, TVS SMBJ16CA, dan empat kapasitor
  4700uF/35V sebagai usulan awal pengondisian daya.

Daftar tersebut bukan BOM final. Khususnya, NTC yang dibiarkan serial,
kapasitor bank besar, rating relay, proteksi lonjakan, jalur ground, serta
komponen modul aftermarket tidak boleh diasumsikan aman tanpa pemeriksaan
datasheet dan pengujian.

### Tujuan remote start

- Remote start harus dapat diminta tanpa seseorang berada di motor untuk
  menarik tuas rem.
- Pengguna menetapkan standar samping harus naik.
- Kontak/ACC dan immobilizer juga dikendalikan oleh sistem.

Logika keselamatan dan interlock remote masih harus dirancang serta diuji.
Perlu ditentukan kondisi aman, cara mendeteksi status motor, batas durasi
starter, perilaku saat ESP32 reset, dan cara mempertahankan fungsi OEM.
Jangan memasang berdasarkan warna kabel atau pinout konsep yang belum
diverifikasi pada varian motor aktual.

## 6. Display dan aplikasi Android

- Display berada di kokpit dan terpisah dari unit ESP32.
- Panel yang kini dinyatakan tersedia adalah TFT pasif ILI9488 3.5 inci,
  480 x 320, SPI 4-wire dengan resistive touch. Spesifikasi dan foto belakang
  cocok dengan modul MSP3520; uji tampilan dasar dan halaman/demo dilaporkan
  berhasil di meja. Satu rute Android juga dilaporkan tampil setelah diterima
  melalui BLE. Pemetaan koordinat touch dan swipe kiri/kanan untuk berpindah
  halaman juga telah diuji di meja.
- Pada catatan 2 Desember, pengguna melaporkan kandidat display DSP-0110
  dengan ST7793, resolusi 240 x 400, resistive touch, dan MicroSD.
  Gambar listing menunjukkan
  LCD_D0–LCD_D7 dan pin kontrol LCD, sehingga bus LCD tampak paralel 8-bit;
  pin SD_* adalah SPI untuk kartu SD. Pengguna mengklarifikasi bahwa sebutan
  3.5 dan 3.6 inci adalah variasi ukuran untuk produk yang sama.
- Gambar pinout yang dikirim kemudian menunjukkan produk 2.4 inci dengan
  bus LCD paralel 8-bit dan SPI terpisah untuk kartu SD. Gambar tersebut
  tidak cocok dengan spesifikasi 3.5 inci DSP-0110; pastikan apakah gambar
  itu milik produk/varian yang sama sebelum digunakan.
- Diagram koneksi yang dikirim menunjukkan contoh ESP32-WROOM-32 klasik,
  bukan ESP32-S3. Jangan menyalin nomor GPIO diagram ke DevKitC-1; pin perlu
  dipetakan ulang. Manual MSP3520 menyatakan VCC modul menerima 3.3–5V;
  sinyal logika ESP32 tetap 3.3V. Tegangan VCC yang dipakai saat uji dasar
  belum dicatat.
- Gambar penjual menunjukkan bus LCD paralel 8-bit; pinout persis, tegangan
  logika, cara membaca touch, dan dukungan library ESP32 harus tetap
  diperiksa pada modul fisik sebelum menentukan koneksi.
- Rekomendasi awal adalah satu MCU ESP32-S3 pada boks kontrol dekat aki dan
  panel display di kokpit. Jangan menempatkan panel layar di dalam boks
  kontrol apabila layar memang perlu terlihat dari pengendara.
- Ponsel Android menjadi pemroses utama untuk Maps/navigasi, cuaca, Spotify,
  lirik jika tersedia dari sumber yang sah, baterai dan status jaringan
  ponsel, serta notifikasi WhatsApp sesuai izin Android.
- ESP32-S3 menerima informasi pilihan dari ponsel melalui BLE dan
  menggambarnya di TFT. ESP32 juga membaca status motor dari sensor/rangkaian
  yang dirancang aman; data motor dapat ditampilkan di TFT dan dikirim balik
  ke aplikasi Android melalui BLE.
- Fitur tampilan yang diinginkan pengguna: cuaca, navigasi, lirik lagu
  Spotify, baterai dan sinyal/status jaringan ponsel, serta status motor
  seperti tegangan aki dan indikator lain yang kelak disepakati.
- Lirik Spotify belum dapat dijamin tersedia melalui API/media session
  Android; mungkin memerlukan sumber lirik berlisensi dan izin yang sesuai.
  Jangan mengandalkan scraping atau API internal yang tidak didukung.
- Informasi sinyal seluler rinci dapat dibatasi oleh izin dan versi Android;
  status koneksi/jaringan lebih mudah diandalkan daripada angka sinyal yang
  selalu tersedia.
- Semua informasi tidak harus tampil sekaligus. Gunakan halaman/elemen
  ringkas; prioritaskan navigasi dan peringatan motor saat berkendara.
  Lirik penuh dapat mengalihkan perhatian, jadi sebaiknya menjadi fitur
  opsional dan bukan fokus layar saat motor bergerak.
- Rancangan halaman yang diinginkan pengguna:
  1. Halaman utama Maps dengan petunjuk belok/jarak, garis rute sederhana
     dan POI, pop-up notifikasi, serta kontrol media di bawah.
  2. Halaman monitor status ponsel dan motor, serta cuaca.
  3. Halaman Spotify penuh dengan lirik.
  Perpindahan halaman memakai swipe kiri/kanan. Pemetaan dari lima titik
  kalibrasi diterapkan pada firmware; perpindahan antarhalaman telah diuji di
  meja. Swipe pendek dan gerak vertikal tidak dimaksudkan untuk mengganti
  halaman. Pengujian ini bukan persetujuan untuk berinteraksi saat berkendara.
- Bar status yang tetap terlihat di setiap halaman perlu menunjukkan status
  BLE ke ponsel (tersambung/menghubungkan/terputus) dan jaringan ponsel.
  Bedakan Wi-Fi, data seluler, dan offline; ikon Wi-Fi saja tidak memastikan
  internet tersedia. Jika BLE terputus, tandai data ponsel yang sudah usang
  agar tidak terlihat seolah-olah masih live.
- ESP32 menggunakan Wi-Fi mode station untuk bergabung ke router/hotspot.
  Kredensial dikirim sekali dari aplikasi melalui BLE terenkripsi, lalu
  disimpan di NVS agar firmware dapat menyambung ulang setelah restart.
  Implementasi NVS prototipe ini belum mengaktifkan enkripsi flash/NVS;
  jangan menganggap kredensial di perangkat terlindungi dari pembacaan fisik.
- Wi-Fi persisten belum berarti kendali jarak jauh. HTTPS prototipe hanya
  tersedia di jaringan lokal dan sesi awalnya diberikan melalui BLE. Jika
  motor jauh dari cakupan Wi-Fi, diperlukan koneksi internet di motor
  (misalnya modem seluler) serta relay/backend terautentikasi yang dapat
  diakses aplikasi. Jangan membuka port router langsung ke ESP32.
- Sebelum kendali motor jarak jauh dirancang, tentukan identitas perangkat,
  autentikasi dan otorisasi per perintah, perlindungan replay, status offline,
  serta keamanan penyimpanan kredensial. Kendali starter/immobilizer tetap
  harus memiliki interlock keselamatan independen dari konektivitas.
- Pop-up notifikasi sebaiknya ringkas dan tidak menutupi arah navigasi.
  Sumber lirik harus tersedia secara sah; saat berkendara, pertimbangkan
  menampilkan lirik berjalan/secukupnya agar perhatian tetap pada jalan.
- Pengukuran tegangan aki motor harus memakai rangkaian sensing otomotif
  yang terlindungi. Jangan sambungkan aki 12V langsung ke GPIO ESP32.
- Arah terbaru yang diminta pengguna: pencarian Google Places, rute Google,
  dan polyline ringkas pada TFT tanpa peta atau POI OSM. Pengguna menyatakan
  telah mendapat izin Google untuk mengirim polyline ke TFT kendaraan; rincian
  dan syarat izin itu belum diverifikasi dalam proyek. Periksa dan patuhi
  [ketentuan Google Maps Platform](https://cloud.google.com/maps-platform/terms)
  serta izin yang berlaku sebelum penggunaan.
- Build prototipe berikutnya mencari tempat otomatis melalui Google Places
  setelah jeda mengetik dan menghitung rute melalui Google Routes. Android menampilkan teks,
  bukan peta; firmware baru menggambar snapshot garis rute dengan atribusi
  Google Maps dan tanpa POI. Ini bukan navigasi berkelanjutan, dan rute yang
  disederhanakan dapat kehilangan detail. Belum diuji layanan atau perangkat.
  Kode lama OSM/OSRM masih ada tetapi tidak dipakai pada layar navigasi baru.
- Prototipe perlu `MAPS_DEMO_KEY` di file `SmartHub_Apps/local.properties`
  (file tersebut diabaikan Git). Jangan kirim atau commit key. Demo Key dapat
  diuji tanpa kartu/billing, memiliki kuota terbatas, dan bukan untuk produksi.
  Aturannya: `MAPS_DEMO_KEY=...` pada file lokal tersebut.
  Nilai key tertanam dalam APK Android dan dapat diekstrak; gunakan hanya Demo
  Key, bukan key produksi berbayar.
  Pencarian mengirim teks tujuan dan, bila tersedia, lokasi ponsel terbaru
  yang dibulatkan dua desimal ke Google; perhitungan rute juga mengirim lokasi
  presisi dan tujuan atau Place ID. Permintaan otomatis memakai kuota API.
  Rute roda dua masih beta; hasil harus diverifikasi dan bukan panduan
  berkendara yang dijamin. Demo Key tidak menyediakan Google Map Tiles.
- ILI9488 hanya menampilkan piksel; ia tidak memahami data peta vektor.
  ESP32 harus mengubah data garis/rute menjadi piksel yang digambar di layar.
- Mirroring tampilan ponsel atau menyalin data peta vektor internal Google
  Maps tidak otomatis tersedia melalui BLE/API; metode dan sumber peta harus
  dipilih secara sah dan sesuai ketentuan penyedianya.

## 7. Pemetaan pin dan diagram lama

Diagram awal pernah mencantumkan GPIO untuk ADC aki, sense kunci, sensor
getar, relay, buzzer, dan SPI TFT. Pemetaan tersebut belum final dan memiliki
referensi komponen/pin yang perlu direkonsiliasi. Jangan gunakan daftar GPIO
atau diagram lama sebagai panduan wiring sebelum diperiksa terhadap board
ESP32-S3 yang benar dan skema driver aktual.

## 8. Tahap berikutnya

S3 software-only menjadi fokus berikutnya: periksa build dan tes Android, lalu
verifikasi reliabilitas fitur yang sudah ada. S1 secure persistence tetap
di-hold; pengukuran daya menunggu alat yang sesuai, cloud belum dipilih untuk
deployment, dan kendali kendaraan tetap di luar lingkup. ROADMAP.md adalah
acuan urutan dan gerbang terkini.

## 9. Status

Dokumen ini merangkum tujuan dan diskusi awal proyek. Belum ada skema final,
BOM final, nilai sekring final, pengukuran kelistrikan terverifikasi, atau
persetujuan untuk memasang rangkaian pada motor.

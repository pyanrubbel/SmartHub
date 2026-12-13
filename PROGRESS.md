# Log Progres SmartHub

Urutan tahap aktif dan gerbang terbaru: [ROADMAP.md](./ROADMAP.md). Entri
bertanggal di bawah adalah riwayat pada saat masing-masing entri dibuat.

Log ini mencatat keputusan dan tahapan proyek. Catatan yang belum diuji
ditandai sebagai perkiraan atau belum diverifikasi.

## 2026-12-02 — Konteks awal dan rencana tutorial

### Tujuan yang dicatat

- Fusebox eksternal 6 slot untuk aksesori.
- Menyelidiki lampu speedometer, lampu utama, dan lampu senja yang kadang
  berkedip saat mesin hidup.
- ESP32 untuk kontrol kontak/ACC, remote starter, dan immobilizer.
- Display di kokpit yang secara fisik terpisah dari ESP32.
- Aplikasi Android untuk kontrol; Maps, Spotify, dan notifikasi menjadi
  target fitur.

### Keputusan sementara

- Fusebox eksternal tidak memiliki busbar internal.
- Pengguna bermaksud memakai slot 1 sebagai sekring utama dan menjumper
  suplai ke sisi input slot 2–6; terminal serta rating belum diverifikasi.
- ESP32 dan display dapat menggunakan satu DC-DC 12V ke 5V jika modul dan
  kapasitas arusnya sesuai.
- Jalur display harus memiliki ground bersama dengan ESP32 untuk sinyal SPI.
- Catu DC-DC ESP32 tidak dianggap sebagai perbaikan otomatis untuk kedip
  lampu bawaan.

### Belum diverifikasi

- Kondisi aki dan tegangan minimum nyata saat starter.
- Penyebab kedip lampu.
- Model DC-DC, board ESP32, dan modul display yang akan dipakai.
- Terminal fusebox, ukuran kabel, dan rating sekring.
- Rancangan final remote start, interlock, dan immobilizer.

### Status saat catatan ini dibuat

Tahap identifikasi catu daya masih aktif. Belum ada penyambungan atau
pengujian perangkat keras yang dicatat.

## 2026-12-02 — Spesifikasi perangkat diberikan

### Informasi awal yang diterima

- Board pengendali: ESP32-S3-WROOM-1-N16R8, flash 16MB, PSRAM 8MB, CH343P,
  dua USB-C, dan LED RGB WS2812.
- Listing display awal disebut sebagai ESP32 Arduino LVGL Smart Display 3.5
  dan mencantumkan ESP32, Wi-Fi/Bluetooth, serta USB. Ini mungkin produk
  berbeda dari kandidat panel TFT pasif yang dikirim kemudian.
- DC-DC: modul LM2596 adjustable dengan voltmeter; penjual menyebut input
  4–40V, output 1.3–37V, dan maksimum 2A.
- Angka arus dan kemampuan modul adalah spesifikasi penjual, belum diukur
  atau dikonfirmasi terhadap perangkat fisik.

### Kandidat display terbaru

- TFT 3.5 inci, resolusi 480 x 320, ILI9488.
- SPI 4-wire dan resistive touch.
- Listing menyebut tegangan kerja 4.75–5.25V.
- Pengguna mempertimbangkan panel ini, tetapi model fisik dan label pin
  belum diperiksa.

### Penilaian sementara

- Kandidat terbaru tampak seperti panel TFT pasif; jika benar, cukup gunakan
  satu ESP32-S3 utama.
- Panel direkomendasikan di kokpit; ESP32, DC-DC, dan rangkaian kontrol
  direkomendasikan di boks kontrol dekat aki.
- Kabel SPI harus diuji pada panjang sebenarnya, dimulai dengan clock rendah,
  dan dijauhkan dari kabel starter/arus besar.
- Spesifikasi arus dari listing display awal tidak boleh dianggap berlaku
  untuk kandidat ILI9488 terbaru.
- Klaim input 4–40V pada LM2596 tidak membuktikan ketahanan terhadap
  transien kelistrikan motor.
- Arus aktual, touch controller, tegangan logika, dan label pin belum
  diverifikasi.
- Pengguna mengirim tiga kandidat produk Shopee: LM2596-S dengan voltmeter,
  panel TFT ILI9488 3.5 inci, dan ESP32-S3 DevKit-C N16R8.
- Halaman produk tidak dapat diverifikasi langsung; rekomendasi dibuat dari
  nama dan spesifikasi yang dikirim pengguna.
- LM2596-S hanya direkomendasikan untuk uji meja sementara. Judul 3A/10W
  tidak konsisten dan bukan bukti ketahanan automotive/load-dump.
- TFT dan ESP32 cocok sebagai kandidat prototipe bila varian, pinout,
  tegangan logika, dan touch controller dikonfirmasi sebelum wiring.
- Pengguna kemudian melaporkan display DSP-0110 ST7793 240 x 400, resistive
  touch dan MicroSD akan tiba besok. Listing menyebut library MCUFRIEND_kbv
  dan kompatibilitas UNO/Mega. Gambar produk yang dikirim kemudian
  menunjukkan pin LCD_D0–LCD_D7 dan pin kontrol LCD, yang mengindikasikan
  bus paralel 8-bit; pin SD_* adalah SPI untuk kartu SD.
- Gambar pinout tambahan yang dikirim menunjukkan shield TFT touch 2.4 inci
  dengan jalur LCD paralel 8-bit serta jalur SPI untuk kartu SD. Ukuran dan
  pinout ini tidak cocok dengan spesifikasi DSP-0110 3.5 inci yang disebut
  sebelumnya; belum diketahui apakah gambar tersebut untuk produk/varian
  yang sama. Jangan gunakan pinout gambar itu sampai cocok dengan barang
  fisik. Tabel gambar juga belum menunjukkan detail touch.
- Dua gambar produk berikutnya menampilkan layar touch berlabel 3.6 inci
  dengan pinout LCD paralel 8-bit dan jalur SPI kartu SD. Pengguna
  mengklarifikasi bahwa sebutan 3.5 dan 3.6 inci adalah variasi ukuran untuk
  produk yang sama.
- Diagram wiring terbaru memakai board ESP32-WROOM-32 klasik, bukan
  ESP32-S3-DevKitC-1 yang akan digunakan. Diagram GPIO hanya menjadi
  referensi; nomor pin harus dipetakan ulang. Aturan pemilihan suplai 3.3V
  atau 5V modul perlu dipastikan sebelum memberi daya.
- Pengguna mengonfirmasi pesanan ESP32-S3 DevKitC-1 WROOM-1 N16R8 dengan
  varian ESP-0117 (tanpa port antena eksternal).
- Spesifikasi yang dikirim menyebut ESP32-S3 memiliki antarmuka LCD paralel
  8–16 bit, sehingga chip berpotensi mengendalikan TFT paralel 8-bit.
  Kompatibilitas library ST7793, GPIO yang diekspos DevKit, dan level logika
  masih harus diperiksa.
- Rekomendasi penggunaan untuk ESP-0117: pasang board di boks plastik dan
  usahakan antena PCB tidak tertutup atau menempel pada logam.
- Kandidat ST7793 berbeda dari ILI9488 SPI yang pernah dibahas; jangan
  mengikuti wiring SPI sebelum label dan antarmuka fisiknya diperiksa.

### Tahap aktif

**Tahap 1 — Identifikasi panel dan catu daya.**

Belum ada perangkat yang disambungkan ke aki atau diuji di meja.
Langkah berikutnya: identifikasi terminal fisik LM2596 serta label pin panel
TFT dan board ESP32 sebelum pengujian daya.

## 2026-12-02 — Peran Android, ESP32, dan TFT diperjelas

### Keputusan arsitektur

- Ponsel Android menjadi pemroses utama untuk Maps/navigasi, cuaca, Spotify,
  status ponsel (baterai dan jaringan sesuai izin), serta notifikasi WhatsApp.
- BLE direncanakan dua arah: ponsel mengirim informasi/pilihan media ke
  ESP32; ESP32 mengirim status motor yang dibaca sensor kembali ke ponsel.
- ESP32 menggambar informasi pada TFT. Gambar terbaru untuk display ST7793
  menunjukkan bus LCD paralel 8-bit, bukan SPI; koneksi fisik tetap harus
  diverifikasi.
- TFT adalah layar tambahan; bukan perangkat yang menjalankan Android.
- Pengguna memilih halaman Maps berupa petunjuk belok/jarak, garis rute
  sederhana, dan POI. Aplikasi Android menyiapkan data ringkas; ESP32
  menggambar rute/simbol pada TFT. Ini bukan mirroring penuh Maps.
- Kategori POI awal yang dipilih: SPBU dan minimarket. Penyedia/sumber data,
  izin/API, format data, dan kinerja BLE masih perlu dievaluasi.
- ILI9488 menerima hasil gambar/piksel melalui pengendali layar; ia tidak
  mengolah data peta vektor dengan sendirinya.
- Pengguna menegaskan lingkup tampilan awal juga mencakup cuaca, lirik
  Spotify, baterai dan sinyal/status ponsel, serta status motor seperti
  tegangan aki dan indikator lain.
- Lirik bergantung pada sumber berlisensi yang dapat diakses aplikasi;
  ketersediaannya tidak dijamin oleh Spotify API/media session. Pembacaan
  sinyal seluler rinci dapat dibatasi izin dan versi Android.
- Pembacaan tegangan motor memerlukan rangkaian sensing yang terlindungi;
  aki 12V tidak boleh masuk langsung ke GPIO ESP32.
- Semua informasi tidak harus tampil sekaligus. Rencana UI perlu
  memprioritaskan navigasi/peringatan saat berkendara; lirik penuh bersifat
  opsional karena potensi mengalihkan perhatian.
- Pengguna menetapkan rancangan tiga halaman dengan perpindahan swipe:
  (1) Maps sebagai halaman utama, pop-up notifikasi, kontrol media di bawah;
  (2) monitor status ponsel dan motor serta cuaca; (3) Spotify penuh dengan
  lirik.
- Pengguna juga meminta indikator konektivitas yang tampak terus: status BLE
  ke ponsel serta status Wi-Fi/jaringan. Usulan bar status membedakan Wi-Fi,
  data seluler, dan offline; saat BLE terputus, data ponsel lama harus
  ditandai sebagai tidak aktual.
- Panel touch disebut resistif; pin/controller dan kalibrasinya belum
  diverifikasi. Gesture swipe harus memiliki ambang gerak agar tidak mudah
  terpicu oleh tap. Pop-up tidak boleh menutupi arahan Maps; interaksi saat
  berkendara perlu diminimalkan.

### Pertanyaan desain yang masih terbuka

- Sumber/API peta apa yang dapat menyediakan rute, SPBU, dan minimarket
  dengan izin yang sesuai?
- Bagaimana membagi halaman agar cuaca, navigasi, lirik/media, status ponsel,
  dan status motor tetap terbaca pada resolusi 240 x 400?
- Sumber lirik dan data cuaca apa yang sah, tersedia, dan sesuai kebutuhan?
- Status motor tambahan apa yang ingin dipantau selain tegangan aki?

### Format catatan lanjutan

Tambahkan entri baru dengan format:

```text
## YYYY-MM-DD — Nama tahap
Status: belum mulai / sedang dikerjakan / selesai / terhambat
Yang dilakukan:
Hasil pengukuran atau pengamatan:
Keputusan:
Langkah berikutnya:
```

## 2026-12-03 — Arah implementasi SmartHub dikunci
Status: desain target disepakati; integrasi TFT dan kontrol motor belum diuji.

### Keputusan terbaru

- Layar target adalah TFT ILI9488 SPI, 480 x 320. Keputusan ini
  menggantikan kandidat ST7793 240 x 400 yang pernah dibahas; jangan
  mencampur pinout atau asumsi antarmuka kedua layar.
- Target tetap mencakup keyless, immobilizer, dan remote starter. Fitur
  tersebut tidak dihapus, tetapi kontrol motor tetap nonaktif sampai
  interlock dan perilaku gagal aman dirancang serta divalidasi. Jangan
  melewati interlock OEM; sistem tidak boleh memutus mesin saat berjalan.
- BLE challenge-response/HMAC dapat mencegah replay bila nonce dan
  freshness dikelola benar, tetapi BLE/RSSI saja tidak mencegah relay
  attack. Jangan memberi label anti-relay tanpa distance-bounding yang
  didukung perangkat; pertahankan kunci dan immobilizer OEM sebagai lapisan
  keamanan.
- Tanpa billing Google, prototipe peta memakai data OpenStreetMap, tile
  OpenFreeMap, dan routing OSRM. OSRM publik memakai profil mobil, bukan
  profil motor khusus, dan tidak memiliki jaminan ketersediaan. Ini bukan
  panduan berkendara terjamin.
- Arsitektur tampilan: Android meminta data/rute dan mengirim data ringkas;
  ESP32-S3 menggambar peta pada TFT. Peta/tile melalui Wi-Fi/hotspot; BLE
  hanya untuk data ringkas seperti instruksi dan status. Peta di TFT belum
  diimplementasikan.

### Kandidat pembagian GPIO (belum final untuk wiring)

SPI bersama: SCK GPIO12, MOSI GPIO11, MISO GPIO13. Kandidat sinyal layar:
CS GPIO10, DC GPIO9, RST GPIO14, backlight melalui driver di GPIO21.
Kandidat CS microSD GPIO7, CS touch GPIO6, IRQ touch GPIO5; ADC aki GPIO1;
input kunci GPIO2; input getar GPIO4.

Ini hanya alokasi awal untuk board ESP32-S3 DevKitC-1 N16R8 dan perlu
dicocokkan dengan pin fisik TFT/board sebelum disambungkan. GPIO1 dan GPIO2
memiliki fungsi terpisah; jangan gunakan pin ADC yang sama untuk status
kunci. GPIO tidak tahan tegangan aki. Pin aktuator motor belum ditetapkan.

### Kalkulasi awal (teoretis, harus diukur)

- Pembagi 220 kOhm / 47 kOhm: rasio V_ADC/V_batt = 47/267 = 0,17603;
  resistansi sumber ekuivalen sekitar 38,7 kOhm.
- Arus pembagi sekitar 47,9 uA pada 12,8 V dan 54,3 uA pada 14,5 V.
  Pada skala ADC ideal 0-3,1 V / 12-bit, 11,2-14,5 V aki menjadi
  kira-kira 1,97-2,55 V ADC. Angka kode ADC harus dikalibrasi terhadap
  multimeter; angka ideal bukan jaminan akurasi.
- Target arus parkir 197 uA setara 4,73 mAh/hari atau sekitar 142 mAh/30
  hari; pembagian nominal 5 Ah menghasilkan sekitar 1.058 hari, tetapi
  bukan estimasi waktu pakai nyata karena aki perlu cadangan starter,
  self-discharge, dan rugi rangkaian.
- Modem kontinu 15-30 mA menggunakan 360-720 mAh/hari; kapasitas nominal
  5 Ah dibagi arus menghasilkan sekitar 14-7 hari (waktu nyata lebih
  pendek). Divider saja memakai sekitar seperempat anggaran 197 uA.
- ESP32-S3 deep sleep mematikan radio Wi-Fi/Bluetooth; BLE advertising
  tidak berjalan dalam deep sleep. Arus keseluruhan harus diukur untuk
  setiap mode (parkir, BLE aktif, berkendara, layar mati/menyala).
- Frame RGB565 480 x 320 berukuran 307.200 byte (sekitar 300 KiB); dua
  framebuffer sekitar 600 KiB. Pada SPI 20 MHz, transfer penuh teoritis
  0,123 detik/frame atau 8,1 fps sebelum overhead; gunakan redraw parsial.

### Tahap berikutnya

1. Konfirmasi model fisik ILI9488 SPI, touch, microSD, tegangan logika,
   board dan label pin; jangan wiring berdasar gambar shield Mega.
2. Uji layar dan antarmuka SPI di meja, terpisah dari sistem kelistrikan
   motor.
3. Implementasikan transfer data/rute dan render peta OSM/OSRM ke TFT;
   uji stabilitas Wi-Fi/hotspot dan respons.
4. Kalibrasi sensing aki serta ukur arus total dengan alat ukur.
5. Rancang keyless dan interlock sebagai subsistem terpisah; remote starter
   baru dievaluasi setelah pengaman OEM dan kondisi fail-safe tervalidasi.

Perubahan aplikasi Android terakhir menambahkan pencarian tujuan dan
perhitungan rute OSRM, termasuk fallback lokasi GPS/jaringan dan penolakan
lokasi yang terlalu kasar. Build dan unit test berhasil, tetapi GPS nyata
belum diverifikasi di lapangan.

## 2026-12-03 — Tahap 1: protokol data BLE
Status: implementasi software selesai; transfer dengan perangkat fisik belum
diverifikasi.

### Yang diterapkan

- Kontrak BLE v1 menggunakan service UUID
  `7f510001-1b15-4f4d-8a4c-a8bbde0b0c01`, karakteristik tulis ponsel-ke-ESP32
  `7f510002-1b15-4f4d-8a4c-a8bbde0b0c01`, dan karakteristik notifikasi
  ESP32-ke-ponsel `7f510003-1b15-4f4d-8a4c-a8bbde0b0c01`.
- Setiap frame memakai header 8 byte (`SH`, versi, tipe, ID 16-bit,
  indeks/jumlah fragmen) dan CRC-32 IEEE little-endian pada fragmen terakhir.
  Batas payload satu pesan 3.000 byte; batas tulis mengikuti MTU hasil
  negosiasi Android.
- Tipe pesan: rute `1`, media `2`, notifikasi `3`, status ESP32 `16`,
  permintaan status `17`, ACK `126`, dan error `127`.
- Android kini mengelola koneksi GATT, notifikasi, MTU, antrean/fragmentasi,
  dan ACK/error. UI menyediakan tombol kirim rute hasil OSRM, info media,
  ringkasan notifikasi, serta tiga pesan demo.
- ESP32-S3 menyiarkan `SmartHub-S3`, menyusun ulang fragmen, memeriksa CRC,
  menerima hanya pesan rute/media/notifikasi berbentuk objek JSON, dan
  mengirim ACK/status. Tipe lain—termasuk perintah kendaraan—ditolak.
- Firmware tidak mengaktifkan aktuator atau kontrol motor. Payload notifikasi
  tidak dicetak ke serial monitor; yang dicatat hanya jenis dan panjangnya.

### Verifikasi dan batasan

- `testDebugUnitTest` dan `assembleDebug` Android berhasil setelah integrasi.
- Sketch berhasil dikompilasi menggunakan Arduino ESP32 core 4.0.0 dengan
  FQBN `esp32:esp32:esp32s3:FlashSize=16M,PSRAM=opi`. Pemakaian hasil build:
  612.504 byte flash dan 28.188 byte global RAM.
- Pengguna berhasil mengunggah sketch melalui USB native di COM6. Log
  mengonfirmasi ESP32-S3 QFN56 revisi 0.2 dengan PSRAM 8 MB, seluruh data
  firmware tertulis dan hash terverifikasi.
- Pengguna mengonfirmasi koneksi BLE fisik dan penerimaan tiga pesan demo
  dari Android: rute 180 byte, media 67 byte, dan notifikasi 71 byte.
  Firmware hanya mencetak payload rute/media; isi notifikasi sengaja tidak
  dicetak. Ini membuktikan penerimaan fragmen, CRC, dan bentuk objek JSON.
- Pengguna mengonfirmasi aplikasi menerima ACK/status ESP32; jalur komunikasi
  BLE dua arah untuk tahap demo terverifikasi.
- Firmware demo awal `SmartHub_S3_Check` belum mewajibkan pairing/enkripsi.
  Sketch terintegrasi `SmartHub_TFT_BLE` kini mewajibkan bonding, LE Secure
  Connections, dan pairing MITM dengan passkey acak; implementasi baru belum
  diuji pada perangkat fisik.
- Firmware memeriksa pembungkus objek JSON, bukan memvalidasi setiap skema
  atau menggambar isi ke TFT. Rendering rute dan navigasi layar tetap tahap
  selanjutnya.

### Langkah berikutnya

1. Implementasikan uji pola warna dan teks pada TFT ILI9488 SPI di meja.
2. Tampilkan data demo rute/media yang diterima BLE pada TFT; jangan pakai
   wiring sampai label pin panel dan board fisik dicocokkan.
3. Uji pairing passkey dan pengiriman data terenkripsi dengan ESP32/ponsel;
   gunakan firmware terintegrasi, bukan firmware demo lama.

## 2026-12-03 — Kerangka UI TFT
Status: kerangka layar dibuat; belum dikompilasi atau diuji di hardware.

### Yang dibuat

- Sketch terpisah `SmartHub_TFT_Skeleton/SmartHub_TFT_Skeleton.ino` untuk
  menjaga firmware BLE yang sudah teruji tetap tidak berubah.
- Layout awal landscape 480 x 320 dengan halaman navigasi, status, dan media.
- Perintah Serial Monitor `1`, `2`, dan `3` untuk melihat pratinjau halaman
  setelah layar tersedia.
- Data pada layar masih berupa placeholder/demo. Belum ada BLE, pembacaan
  touch, atau kontrol microSD di sketch ini.

### Catatan hardware

- Foto listing menunjukkan header touch resistif, SPI layar, serta VCC/GND;
  identifikasi model fisik dan tegangan tetap perlu diperiksa saat barang tiba.
- Foto-foto penjual yang dikirim menunjukkan tampilan/orientasi header yang
  berbeda. Urutan dan fungsi pin belum ditetapkan; jangan gunakan interpretasi
  pinout dari foto sebelum label pada unit fisik atau dokumentasi model yang
  tepat dapat dicocokkan.
- Belum ada pin GPIO yang dikunci dalam sketch. Jangan pakai pin contoh
  ESP32 klasik pada panduan penjual tanpa pencocokan dengan ESP32-S3.
- Perlu memilih konfigurasi ILI9488 untuk TFT_eSPI dengan pin ESP32-S3 yang
  sudah diperiksa, lalu menguji layar di meja sebelum menggabungkannya dengan
  firmware BLE.

## 2026-12-03 — Integrasi software UI dan BLE
Status: sketch terintegrasi berhasil dikompilasi dan di-flash; uji fungsi
hardware masih berlangsung.

### Yang diterapkan

- Sketch baru `SmartHub_TFT_BLE/SmartHub_TFT_BLE.ino` menggabungkan BLE v1
  yang sudah diuji dengan tampilan navigasi, status, dan media. Firmware
  `SmartHub_S3_Check` yang teruji tidak diubah.
- Payload rute, media, dan notifikasi divalidasi sebagai JSON dan diteruskan
  dari callback BLE ke task layar melalui antrean FreeRTOS; callback tidak
  menggambar langsung ke TFT.
- BLE kini meminta bonding, LE Secure Connections, dan MITM memakai passkey
  acak. Firmware menampilkan passkey di Serial Monitor, menolak write yang
  tidak terautentikasi, dan hanya mengirim ACK/status ke koneksi terautentikasi.
- Aplikasi Android memulai pairing dan baru menghubungkan GATT setelah bond
  berhasil. Saat pairing, passkey dibaca dari Serial Monitor ESP32.
- Kontrak pesan BLE tipe 4 dan 5 membawa baterai/jaringan ponsel serta
  ringkasan cuaca. Aplikasi mengirimnya otomatis saat koneksi aman aktif.
- ESP32 memvalidasi rentang data ponsel/cuaca dan menampilkan status pada
  halaman status. Data lama ditandai saat BLE offline.
- Geometri polyline OSRM sekarang didekode dan disederhanakan hingga 64 titik
  untuk digambar sebagai garis rute pada panel navigasi.
- Halaman navigasi menampilkan instruksi/jarak manuver dan sisa rute; halaman
  media menampilkan judul/detail; notifikasi tampil sementara sebagai banner.
- Perintah Serial Monitor `1`, `2`, `3` memilih halaman; `D` memuat data demo
  lokal untuk rute, status ponsel/cuaca, dan media tanpa memerlukan koneksi BLE.
- Error antrean layar penuh menggunakan kode BLE 6, yang kini dijelaskan oleh
  aplikasi Android.

### Batasan dan validasi

- Sketch memerlukan library TFT_eSPI dan ArduinoJson. Konfigurasi TFT_eSPI
  memakai ILI9488 dan kandidat GPIO hanya untuk pemeriksaan kompilasi; itu
  bukan instruksi wiring atau pin final. Versi yang dipakai: TFT_eSPI 2.5.43
  dan ArduinoJson 7.4.3.
- Kompilasi Arduino berhasil dengan ESP32 core 4.0.0 dan target
  `esp32:esp32:esp32s3:FlashSize=16M,PSRAM=opi`: flash 678.544 byte (51%);
  global RAM 30.396 byte (9%). Pin pada konfigurasi kompilasi bersifat
  sementara dan tidak membuktikan koneksi fisik.
- `testDebugUnitTest` aplikasi Android berhasil.
- Tes protokol BLE kini juga memeriksa payload status ponsel dan cuaca tetap
  utuh setelah difragmentasi dan dirakit kembali pada batas write 20 byte.
- Pin fisik panel, tegangan, touch, dan backlight belum diverifikasi karena
  layar belum diterima. Touch, microSD, peta tile, posisi/heading kendaraan,
  dan kontrol motor belum diimplementasikan pada sketch ini.
- Peta sekarang berupa garis poliline, belum tile OSM, posisi kendaraan/heading,
  atau POI SPBU/minimarket. Lirik, touch, microSD, dan telemetry motor tetap
  menunggu sumber/driver/sensor yang tepat.
- Firmware sudah di-flash dan diverifikasi, tetapi pairing passkey, transfer
  data baru, rendering TFT, dan stabilitas fisik belum diuji pada ESP32/layar.

## 2026-12-03 — Upload ESP32 dan pemeriksaan Android
Status: firmware berhasil di-flash; aplikasi Android berhasil dibangun dan
dipasang.

- Arduino CLI mengidentifikasi board sebagai ESP32-S3 QFN56 revisi 0.2 dengan
  PSRAM 8 MB pada COM6 setelah board dimasukkan ke mode bootloader.
- Sketch terintegrasi dikompilasi: 678.544 byte flash (51%), 30.396 byte RAM
  global (9%). Upload bootloader, partisi, boot_app0, dan sketch berhasil;
  hash data yang ditulis terverifikasi dan board di-reset setelah upload.
- `testDebugUnitTest` dan `assembleDebug` Android berhasil. APK debug berhasil
  dipasang di ponsel Android CPH2565 (Android 15), dan proses aplikasi berjalan
  tanpa crash AndroidRuntime yang terlihat. Namun aplikasi berada di belakang
  aplikasi lain, sehingga interaksi UI dan pairing BLE belum diuji.
- Belum ada hasil verifikasi pairing passkey, pengiriman data runtime, atau
  gambar pada TFT fisik.

## 2026-12-03 — Perbaikan pencarian BLE Android
Status: APK perbaikan berhasil dibangun dan dipasang; pemindaian nyata menunggu
dicoba ulang dari layar aplikasi.

- Laporan pengujian: ESP32 berulang kali tidak muncul pada pencarian aplikasi.
- Akar masalah potensial di Android: hasil scan yang nama perangkatnya kosong
  atau tidak diawali `SmartHub` langsung dibuang, meski UUID service BLE cocok.
- Pemindaian kini menerima perangkat yang mengiklankan UUID service SmartHub
  atau nama berawalan `SmartHub`, berjalan pada mode low latency selama 10
  detik, dan membedakan tidak adanya hasil BLE dari hasil perangkat yang tidak
  cocok.
- `testDebugUnitTest` dan `assembleDebug` berhasil; APK terpasang kembali pada
  CPH2565. Izin `BLUETOOTH_SCAN` dan `BLUETOOTH_CONNECT` terkonfirmasi aktif.
- Belum dapat dipastikan apakah ESP32 sedang mengiklankan BLE; hasil scan baru
  perlu diperiksa ulang saat SmartHub dibuka di ponsel.

## 2026-12-03 — Mitigasi panic startup ESP32
Status: firmware mitigasi berhasil dikompilasi, di-flash, dan diverifikasi;
startup BLE serta visibilitas perangkat telah dikonfirmasi.

- Firmware sebelumnya mengalami `StoreProhibited` dengan `EXCVADDR 0x10`.
  Backtrace mengarah ke jalur TFT_eSPI, tetapi ELF yang tersedia tidak cocok
  dengan firmware penyebab panic sehingga lokasi tepatnya belum dipastikan.
- Karena panel dan wiring belum diverifikasi, objek TFT kini dibuat hanya jika
  `TFT_HARDWARE_ENABLED` diaktifkan; inisialisasi TFT sementara dilewati.
  BLE dimulai lebih dahulu dan renderer aman saat TFT belum aktif.
- Build berhasil: 634.896 byte flash (48%) dan 29.820 byte RAM global (9%).
- Firmware diunggah ke ESP32-S3 pada COM6; bootloader, partisi, boot_app0, dan
  sketch berhasil diverifikasi hash-nya.
- Setelah reset, yang tertangkap hanya log ROM. Pemeriksaan opsi board
  menunjukkan USB CDC saat boot nonaktif pada build tersebut, jadi log ini belum
  membuktikan aplikasi crash maupun BLE gagal.
- USB CDC saat boot diaktifkan untuk diagnostik. Build berhasil: 649.496 byte
  flash (49%) dan 30.220 byte RAM global (9%); seluruh binary di-flash ke COM6
  dan hash-nya diverifikasi.
- Log serial mengonfirmasi setup selesai, BLE beriklan dengan nama
  `SmartHub-S3` dan UUID service SmartHub, serta inisialisasi TFT dilewati.
- Pengguna mengonfirmasi `SmartHub-S3` muncul pada pemindaian Android.
- Pairing/passkey dan pertukaran data belum diuji. TFT tetap dinonaktifkan sampai
  panel dan wiring diverifikasi.

## 2026-12-04 — Diagnostik pairing BLE aman
Status: pairing BLE aman, status ponsel, dan transfer demo terverifikasi pada
firmware normal; TFT masih dilewati sampai panel/wiring terverifikasi.

- Log awal menunjukkan Android membuat link terenkripsi/bonded tanpa MITM
  (`mitm=0`), sehingga firmware menolak akses yang memerlukan autentikasi.
- Android sebelumnya menandai GATT “terhubung” setelah service discovery dan
  negosiasi MTU, sebelum write ke karakteristik `WriteAuthenticated` membuktikan
  autentikasi. Status kini menunggu write probe aman berhasil dan menampilkan
  kegagalan eksplisit jika ditolak.
- Backtrace yang cocok dengan ELF menunjukkan `ArduinoJson` dipanggil langsung
  dari callback `nimble_host` dan menghabiskan stack task BLE. Pemrosesan pesan
  lengkap kini diantrikan ke loop utama; respons ACK/status juga dikirim lewat
  antrean agar parsing dan notifikasi tidak berjalan di task BLE.
- Android hanya memulai bonding; firmware tidak lagi memulai prosedur pairing
  kedua pada callback connect. Callback GATT lama diabaikan dan aplikasi hanya
  menyatakan koneksi aman setelah probe tulis terproteksi berhasil.
- Android `testDebugUnitTest` dan `assembleDebug` lulus; APK debug final
  dipasang di CPH2565.
- Firmware normal berhasil dikompilasi, di-flash ke COM6, dan diverifikasi.
  Build normal memakai passkey acak serta mempertahankan bond antar-boot;
  mode passkey tetap dan penghapusan bond hanya digunakan sementara saat
  diagnosis, tidak aktif pada firmware yang sekarang terpasang.
- Uji runtime pada firmware normal mengonfirmasi status “Terhubung aman dengan
  SmartHub BLE v1”, enkripsi, MITM, bond, dan key 16 byte; status ponsel mendapat
  ACK. Pengguna juga mengonfirmasi ACK setelah mengirim tiga pesan demo.
- ESP32 tidak mengalami panic selama uji akhir yang teramati. TFT tetap
  dinonaktifkan sampai panel dan wiring diverifikasi.

## 2026-12-05 — Uji rute nyata Android ke ESP32
Status: transfer rute melalui BLE aman terverifikasi; rendering TFT menunggu
panel fisik.

- Pengguna mengirim rute dari aplikasi Android dan mengonfirmasi ACK.
- Log serial ESP32 menunjukkan pesan navigasi (`type=1`) diterima, termasuk
  pesan berukuran 1.341 byte (`id=14` dan `id=15`). Payload demo rute/media/
  notifikasi juga diterima; status ponsel dan cuaca turut muncul di log.
- Hasil ini mengonfirmasi alur Android → BLE terenkripsi → ESP32 untuk data
  rute nyata, bukan hanya payload demo. Tampilan rute di layar belum diuji.
- Langkah berikutnya: setelah panel diterima, cocokkan label pin dan controller
  pada unit fisik; uji pola warna/teks TFT secara terpisah sebelum
  mengintegrasikannya dengan firmware BLE.
- Panel kini sudah diterima. Foto sisi belakang menunjukkan PCB merah berlabel
  `3.5" TFT SPI 480x320 V1.0`, header TFT/touch, dan empat pad microSD terpisah.
  Label controller serta toleransi tegangan logika belum dapat dipastikan dari
  foto ini. Panel dilaporkan belum disambungkan atau diberi daya; tunggu foto
  sisi depan dan verifikasi tegangan sebelum membuat sambungan.
- Foto sisi depan kini juga diterima dan konsisten dengan modul TFT 3.5 inci
  pada PCB tersebut. Pengujian awal akan memakai layar saja; touch dan microSD
  tetap dilepas sampai display dasar berhasil diuji.
- Panduan penjual memetakan sinyal ke GPIO ESP32 klasik (mis. SCK 18, MOSI 23,
  MISO 19, CS 5); angka tersebut tidak disalin ke ESP32-S3. Kandidat S3 tetap
  SCK 12, MOSI 11, MISO 13, CS 10, DC 9, RESET 14; touch CS 6.
- Ditambahkan konfigurasi TFT_eSPI khusus proyek untuk driver ILI9488 dan
  kandidat pin ESP32-S3, serta compile-time guard agar build tidak diam-diam
  memakai driver lain. Build ESP32-S3 berhasil; dependency file memastikan
  library memakai `SmartHub_TFT_BLE/User_Setup.h`, bukan konfigurasi global
  ILI9341. Hardware TFT tetap belum diaktifkan dan belum di-flash.
- Pengguna mengonfirmasi daya/pin: TFT VCC→5V, GND→GND, CS→GPIO10,
  RESET→GPIO14, D/C→GPIO9, SDI→GPIO11, SCK→GPIO12, LED→3V3. SDO, touch, dan
  microSD belum dipakai pada uji awal.
- Uji awal dengan TFT aktif membuat layar putih dan ESP32 reboot berulang.
  Serial menunjukkan `StoreProhibited`, `EXCVADDR=0x10`, saat `TFT_eSPI::init`.
  Backtrace dari ELF yang cocok menunjuk `TFT_eSPI::begin_tft_write()` pada
  penulisan register SPI, bukan BLE atau pemrosesan payload.
- Simbolisasi/disassembly menunjukkan konfigurasi default library mencoba
  menulis ke alamat `0x10` yang tidak valid pada ESP32 core 4.0.0. Opsi
  `USE_FSPI_PORT` mengarahkan register akses ke GPSPI2 yang valid. Build TFT
  dengan opsi ini berhasil dan disassembly terverifikasi, tetapi belum
  di-flash/dijalankan.
- Firmware TFT-off berhasil dibangun dan di-flash kembali dengan verifikasi
  hash saat TFT dilepas. Sumber saat ini juga mempertahankan TFT nonaktif;
  panel belum tersambung dan belum diberi daya. Uji ulang menunggu konfirmasi
  sambungan fisik.

## 2026-12-06 — Uji awal panel TFT dan perbaikan FSPI
Status: panel SPI awal, UI demo, dan pengiriman BLE aman ke tampilan TFT
berhasil diverifikasi di meja.

- Setelah pengguna memasang TFT saat USB dicabut, build dengan `USE_FSPI_PORT`
  dikompilasi dan di-flash ke COM6; semua bagian flash lolos verifikasi hash.
- Serial boot mengonfirmasi `Initializing TFT` lalu
  `TFT UI ready. Serial: 1/2/3 pages, D demo data.` Tidak ada panic pada log
  uji ini.
- Pengguna mengonfirmasi layar menampilkan halaman Navigasi dengan status BLE
  offline, preview rute OSM dan sisa rute. Ini membuktikan pengendali layar
  dan SPI dasar bekerja setelah pemilihan port FSPI diperbaiki.
- TFT kini aktif pada firmware yang terpasang, SPI ditetapkan 10 MHz; touch,
  SDO, dan microSD tetap belum disambungkan/digunakan. Pengujian ini hanya
  melalui USB meja, bukan suplai kendaraan.
- Uji halaman Status/Media berhasil. Saat uji pertama, perintah `D` memicu
  stack canary di `loopTask`; backtrace menunjuk `loadDemoData()` yang
  menempatkan beberapa `UiEvent` besar sekaligus di stack saat `snprintf`
  berjalan.
- `loadDemoData()` diperbaiki agar satu `UiEvent` statis dipakai ulang.
  Build perbaikan lulus; setelah perintah halaman Status + `D`, pengguna
  mengonfirmasi baterai demo 85%, motor “Tidak dikendalikan”, Wi-Fi tersedia,
  dan cuaca cerah berawan tampil. Tidak ada reboot selama uji serial tersebut.
- Firmware perbaikan TFT aktif di-flash dan diverifikasi. Pengguna lalu
  mengonfirmasi koneksi BLE aman dan ACK berhasil; TFT menampilkan instruksi
  “Belok kiri”, rute contoh, sisa 1,8 km / 6 menit, dan judul “Lagu Contoh”.
- Panel ILI9488 SPI kini berfungsi untuk halaman awal, data demo, dan data
  Android lewat BLE. Touch resistif, microSD, dan suplai kendaraan belum diuji;
  tetap gunakan USB meja sampai sistem daya otomotif dan perlindungannya
  diverifikasi.

## 2026-12-07 — Touch SPI mandiri tanpa splitter
Status: TFT/BLE stabil; touch belum terdeteksi dan controller/wiring fisik
masih perlu diverifikasi.

- Pengguna tidak memiliki breadboard atau kabel Y untuk membagi jalur SPI TFT.
  Karena itu touch tidak memakai jalur SCK/MOSI/MISO TFT; firmware menyiapkan
  bus SPI kedua (HSPI/GPSPI3) pada GPIO khusus.
- Peta touch yang disiapkan: `T_CLK→GPIO18`, `T_OUT/T_DO→GPIO17`,
  `T_DIN→GPIO16`, `T_CS→GPIO15`; `T_IRQ` dibiarkan tidak tersambung. Jalur TFT
  yang sudah berfungsi tidak perlu diubah.
- Firmware memakai pembacaan raw resistive-touch berprotokol XPT2046-compatible.
  IC touch belum dapat diidentifikasi dari marking fisik, sehingga kompatibilitas
  protokol belum terkonfirmasi.
- Jalur touch dilaporkan tersambung sesuai label dan kencang, dan pengguna
  menekan dengan stylus bawaan. Bus SPI kedua berhasil diinisialisasi, tetapi
  raw read tidak mendeteksi tekanan; sampel berada sekitar x=150–288,
  y=3340–3496, tekanan 14–42.
- Bit-bang GPIO lambat pada pin yang sama juga dicoba. Nilainya x=0, y=4095,
  tekanan 0–23 dan tidak berubah saat stylus ditekan. Hasil ini menunjukkan
  belum ada respons touch yang dapat dipakai; penyebab pastinya belum pasti
  tanpa identifikasi controller atau pemeriksaan visual/elektrik lebih lanjut.
- Diagnostik touch kini dinonaktifkan agar tidak membebani firmware normal.
  Firmware TFT/BLE stabil berhasil dikompilasi dan di-flash kembali dengan
  verifikasi; boot terakhir mengonfirmasi `TFT UI ready` tanpa panic.
- MicroSD, IRQ touch, kalibrasi koordinat, gesture/swipe, dan daya kendaraan
  tetap di luar pengujian ini.
- Pengguna memberikan kode `KMRTM35018-SPI` dan spesifikasi
  `3.5" TFT SPI 480x320 V1.0, ILI9488`; ini mengidentifikasi modul/PCB, bukan
  marking IC touch. Pengguna kemudian mengidentifikasi controller touch
  sebagai XPT2046; sumber identifikasi (marking IC atau dokumentasi penjual)
  belum disebutkan.
- Diagnostik sebelumnya sudah menggunakan protokol XPT2046-compatible, tetapi
  tidak mendapat respons yang berubah saat stylus ditekan. Identifikasi ini
  mengurangi kemungkinan salah protokol, tetapi belum membuktikan pinout,
  wiring, catu controller, atau rangkaian touch pada modul berfungsi.
- Foto terbaru memperlihatkan header touch terpisah dengan label `IRQ`, `OUT`,
  `DIN`, `CS`, dan `CLK`. Secara visual kabel tampak mengikuti pemetaan
  `OUT→GPIO17`, `DIN→GPIO16`, `CS→GPIO15`, dan `CLK→GPIO18`; `IRQ` tampak
  tidak tersambung. Ini pemeriksaan visual saja—foto tidak membuktikan
  kontinuitas konektor atau kualitas kontak listrik.
- Karena peta kabel tampak sesuai dan pembacaan tetap gagal, langkah berikutnya
  adalah diagnostik XPT2046 minimal yang melaporkan raw X/Y/Z1/Z2 dengan
  transaksi SPI terpisah. Jangan pindah kabel atau memakai pin TFT/microSD
  sebelum hasil tersebut dibandingkan.

## 2026-12-07 — Roadmap lanjutan dan catatan penting
Status: BLE aman serta tampilan TFT dasar sudah terbukti; roadmap berikut
disusun berurutan berdasarkan ketergantungan dan risiko.

### Baseline yang sudah terbukti

- ESP32-S3 dan Android dapat terhubung lewat BLE terenkripsi dengan MITM dan
  bonding; aplikasi menunggu secure probe dan pesan mendapat ACK.
- TFT ILI9488 SPI 480x320 menampilkan UI. Konfigurasi `USE_FSPI_PORT` wajib
  dipertahankan untuk menghindari akses register SPI invalid pada setup ini.
- Halaman Status/Media dan demo data tampil; payload BLE contoh rute/media
  dapat dirender. Demo lokal menggunakan `UiEvent` statis untuk menghindari
  kehabisan stack.
- Pengujian terbaru dilakukan di meja melalui USB. Belum ada validasi daya
  otomotif atau pemasangan di kendaraan.

### Tahapan berikutnya

1. **Kalibrasi touch setelah raw response terdeteksi.**
   - Controller kini dilaporkan XPT2046; `KMRTM35018-SPI` tetap kode
     modul/PCB, bukan marking controller.
   - Diagnostik raw XPT2046 kini membuktikan respons saat disentuh pada
     pemetaan GPIO15–18. Polling diagnostik dinonaktifkan kembali setelah uji.
     Kalibrasi koordinat, orientasi, dan ambang tap belum dilakukan.
   - Cocokkan label `T_CLK`, `T_DO/T_OUT`, `T_DIN/T_IN`, dan `T_CS` dengan
     pin ESP32 serta pastikan GND bersama. Foto wiring cocok secara visual;
     jangan pindah kabel sebelum kalibrasi menunjukkan alasan yang jelas.
   - Lanjut hanya setelah protokol dikenali dan raw X/Y/tekanan berubah
     konsisten saat disentuh. Setelah itu kalibrasi beberapa titik, debounce,
     lalu baru uji tap/swipe dan pergantian halaman.
   - Jangan menambah wiring touch/microSD tanpa board mati; TFT utama jangan
     diubah karena sudah berfungsi.

2. **Validasi data Android nyata pada layar.**
   - Uji satu rute tujuan nyata dari aplikasi hingga instruksi, jarak, sisa
     rute, dan garis geometri muncul di TFT; uji update rute dan BLE reconnect.
   - Uji media dari Android, notifikasi dan durasi popup, status ponsel,
     cuaca, ACK, serta perilaku data usang ketika BLE terputus.
   - Pastikan popup tidak menutupi instruksi belok; minimalkan interaksi
     berkendara dan jangan tampilkan lirik penuh sebagai prioritas utama.

3. **Rapikan pengalaman UI dan kontrak data.**
   - Tentukan tata letak tiga halaman: Navigasi, Status/cuaca, dan Media.
     Indikator BLE/jaringan selalu terlihat; data lama harus jelas ditandai.
   - Tampilkan pesan kosong, offline, timeout, dan data tidak tersedia secara
     eksplisit; batasi panjang teks dan uji orientasi/warna/kontras.
   - Touch/swipe menjadi sarana navigasi hanya setelah touch terkalibrasi.
     Serial preview tetap alat diagnostik, bukan kontrol final kendaraan.

4. **Tentukan cakupan peta sebelum menambah beban perangkat.**
   - Versi sekarang mengirim data navigasi ringkas melalui BLE dan menggambar
     preview rute; ini bukan mirroring penuh Google Maps.
   - OSRM publik memakai profil mobil dan tidak memberi jaminan layanan;
     rute/ETA bukan petunjuk berkendara terjamin. OSM/OSRM dan sumber tile
     perlu mengikuti lisensi, batas penggunaan, konektivitas, dan kebutuhan
     cache/offline.
   - POI SPBU/minimarket, tile map penuh, cache microSD, dan navigasi offline
     adalah fitur lanjutan/opsional, bukan prasyarat UI saat ini.

5. **Baru setelah UI stabil, rancang catu daya dan sensor kendaraan.**
   - Ukur konsumsi ESP32, panel/backlight, dan arus standby pada setiap mode.
     Tentukan batas tegangan baterai dan apakah layar/radio dimatikan saat
     parkir.
   - Pilih DC-DC otomotif berdasarkan proteksi polaritas/transien, rentang
     input aktual, arus kontinu, panas, dan arus tanpa beban. LM2596 meja yang
     ada belum terbukti aman untuk dipasang permanen di motor.
   - Sensing tegangan aki memerlukan pembagi/proteksi yang dihitung, diukur,
     dan dikalibrasi dengan multimeter. Jangan pernah menghubungkan 12V
     langsung ke GPIO; nilai pembagi 220k/47k saat ini masih kalkulasi awal.

6. **Kontrol kendaraan tetap tahap paling akhir dan terpisah.**
   - Keyless, immobilizer, ACC, dan remote starter belum diimplementasikan
     atau diuji. Pertahankan OEM key/immobilizer dan jangan mem-bypass
     interlock pabrikan.
   - Sebelum aktuator apa pun dipertimbangkan, harus ada analisis bahaya,
     kondisi gagal-aman, review teknisi otomotif yang kompeten, dan uji meja
     tanpa kendaraan bergerak. Sistem tidak boleh mematikan mesin saat
     berkendara atau menyalakan starter bila kondisi keselamatan tidak pasti.

7. **Uji ketahanan sebelum pemakaian harian.**
   - Uji lama di meja, reset/reconnect BLE, paket hilang/duplikat, suhu,
     getaran, gangguan listrik, penurunan tegangan, dan beban arus.
   - Lakukan inspeksi pemasangan, sekering/kabel, strain relief, enclosure,
     panas, air/debu, serta EMI sebelum uji kendaraan bertahap dan terawasi.

### Catatan yang perlu disimpan untuk setiap uji

- Tanggal, board/versi firmware, opsi build, APK, dan hasil flash/tes.
- Foto pinout fisik serta tabel koneksi aktual; bedakan **sudah diuji**
  dari **kandidat**. TFT yang bekerja: VCC 5V, GND, CS10, RESET14, D/C9,
  SDI11, SCK12, LED 3V3; TFT SDO belum dipakai. Peta touch GPIO15–18 kini
  menghasilkan respons raw, tetapi koordinat belum dikalibrasi.
- Kondisi pengujian: USB atau suplai lain, tegangan/arus terukur, backlight,
  jarak BLE, dan apakah ada reset/panic.
- Hasil yang terlihat, ACK/error, ukuran payload, dan apakah data nyata atau
  demo. Jangan mencatat isi privat notifikasi pengguna di log.
- Keputusan sumber data/API beserta lisensi, batas pemakaian, kebutuhan
  internet, dan perilaku saat offline.

## 2026-12-07 — Respons raw XPT2046 terverifikasi
Status: controller touch merespons stylus; kalibrasi/UI touch belum dikerjakan.

- Firmware diagnostik raw XPT2046 dibangun dengan `USE_FSPI_PORT` dan
  di-flash ke COM6 dengan verifikasi hash.
- Nilai idle stabil di sekitar X=1190–1230, Y=2690–2790, Z1≈0,
  Z2≈4080–4095, tekanan≈0–22.
- Saat stylus ditekan, raw X/Y berubah nyata dan tekanan terukur sekitar
  770–2530; setelah dilepas, pembacaan kembali ke pola idle. Ini mengonfirmasi
  controller, jalur data, dan pembacaan raw berfungsi pada wiring saat ini.
- Satu build diagnostik pertama sempat panic TFT karena flag `USE_FSPI_PORT`
  tidak ikut pada command compile manual. Build diperbaiki dengan flag itu,
  di-flash ulang, dan pembacaan serial berikutnya berjalan tanpa panic.
- Polling touch diagnostik sudah dinonaktifkan kembali di sumber. Langkah
  berikutnya firmware normal dikompilasi ulang dan di-flash dengan
  `USE_FSPI_PORT`; verifikasi hash berhasil dan serial boot mengonfirmasi
  `TFT UI ready` tanpa panic.
- Langkah selanjutnya ialah kalibrasi koordinat lima titik serta uji orientasi
  dan respons tap. Belum ada kalibrasi atau input touch UI aktif; jangan
  mengubah pinout.

## 2026-12-07 — Uji kalibrasi tertunda
Status: belum terkalibrasi; layar dilaporkan gelap/tidak menyala.

- Firmware uji lima titik di-flash dan mencetak lima sampel yang tidak
  konsisten; pengguna menyatakan layar blank dan tidak mengetuk tanda silang.
  Sampel tersebut tidak sah dan tidak digunakan untuk kalibrasi.
- Firmware normal di-flash kembali dengan verifikasi hash; diagnostik dan
  mode kalibrasi dinonaktifkan. Serial menunjukkan `TFT UI ready` tanpa panic,
  tetapi ini tidak membuktikan panel menampilkan gambar atau backlight menyala.
- Setelah pemeriksaan serial yang me-restart ESP32, pengguna melaporkan layar
  gelap/tidak menyala. Periksa dulu daya dan sambungan backlight dengan USB
  dicabut sebelum mengulangi uji kalibrasi; penyebab belum diketahui.
- Pengguna melaporkan lampu ESP32 menyala, tidak melihat kabel daya/backlight
  yang longgar, dan layar tetap gelap setelah pemasangan ulang kabel LED.
  Tidak tersedia multimeter; foto terbaru diperlukan untuk pemeriksaan visual.
- Pengguna melaporkan layar masih gelap tanpa gambar samar saat disinari,
  setelah memasang ulang VCC/GND pada pin semula serta mengganti kabel LED.
  Belum ada pengukuran tegangan, sehingga penyebab belum dapat ditetapkan.
- Pengguna menambahkan kronologi penting: panel sempat menyala pada awal sesi,
  lalu makin redup dan akhirnya mati. Ini membuat jalur daya/backlight,
  kontak, atau kerusakan backlight menjadi kemungkinan yang perlu diperiksa;
  belum ada pengukuran dan penyebab tidak dapat dipastikan dari gejala saja.
  Hentikan siklus daya berulang sampai daya panel/backlight diperiksa.

## 2026-12-07 — Ketahanan BLE saat koneksi terputus
Status: perubahan kode selesai dan teruji; belum di-flash atau diuji reconnect
secara fisik karena panel masih dilaporkan gelap.

- Firmware sekarang menyimpan connection handle pada pesan BLE yang selesai
  dirakit, membuang pesan antrean dari koneksi yang sudah tidak aktif, serta
  mengosongkan fragmen masuk dan membebaskan pesan antrean saat disconnect.
  Tujuannya mencegah payload parsial atau pesan lama diproses pada sesi baru.
- Tes protokol Android menambahkan cakupan payload maksimum 3000 byte pada MTU
  default, penolakan payload di atas batas, dan pemulihan reassembler setelah
  transfer terputus lalu di-reset.
- Tes terarah `SmartHubBleProtocolTest` lulus; firmware ESP32-S3 juga berhasil
  dikompilasi dengan `USE_FSPI_PORT`.
- Firmware belum di-flash dan Android belum diuji reconnect langsung. Panel
  tidak dinyalakan kembali demi menghindari pengujian daya berulang sebelum
  kondisi backlight diperiksa.

## 2026-12-07 — Tampilan data saat BLE offline
Status: implementasi dikompilasi; belum diverifikasi pada panel atau perangkat.

- Halaman navigasi dan media menyembunyikan data ponsel ketika BLE tidak
  terautentikasi dan menampilkan status offline; popup notifikasi non-demo
  juga tidak ditampilkan dalam keadaan tersebut. Data demo tetap dapat dilihat.
- Pada sesi BLE baru yang terautentikasi, data UI sesi sebelumnya dihapus
  sebelum pesan baru diproses. Pesan dan event yang masuk antrean diberi
  generasi koneksi dan event sesi lain dibuang agar data lama tidak muncul
  kembali akibat penggunaan ulang connection handle.
- Build firmware ESP32-S3 dengan `USE_FSPI_PORT` berhasil. Tes protokol
  Android yang sudah ada lulus, tetapi tidak menguji logika UI firmware ini.
  Belum dilakukan pengujian offline/reconnect aktual maupun pemeriksaan
  tampilan; firmware belum di-flash selama masalah layar belum diperiksa.

## 2026-12-07 — Pemulihan kegagalan setup BLE Android
Status: APK debug berhasil dibangun; perlu uji perangkat.

- Kegagalan discovery layanan, validasi characteristic, atau setup notifikasi
  kini menutup GATT aktif, membersihkan antrean/status koneksi, dan menampilkan
  penyebab kegagalan agar pengguna dapat mencoba lagi.
- Callback setup disinkronkan dengan penggantian koneksi agar callback koneksi
  lama tidak menutup atau mengubah status koneksi baru.
- `testDebugUnitTest` dan `assembleDebug` berhasil; tes yang tersedia tidak
  menyimulasikan kegagalan GATT Android. Perilaku saat kegagalan tersebut
  belum diuji pada ponsel.
- Pengguna mengizinkan flash. Sebelum menyalakan ESP32 untuk itu, panel yang
  sempat meredup lalu mati perlu dilepas sepenuhnya saat USB dicabut.
- Pengguna mengonfirmasi panel dilepas seluruhnya dan hanya ESP32 terhubung
  melalui USB. Firmware BLE terbaru di-flash ke COM6 dengan verifikasi hash.
  Boot serial menampilkan `BLE advertising` dan `TFT UI ready` tanpa panic;
  pesan TFT hanya menandakan inisialisasi software, bukan uji panel.
- `adb devices` tidak menemukan perangkat Android. APK belum dipasang, dan
  uji perangkat saat itu masih tertunda.
- Android kemudian tersambung melalui ADB dan APK debug dipasang dengan
  `adb install -r`, tanpa menghapus data aplikasi. Pengguna melaporkan
  koneksi aman, konfirmasi pesan contoh, putus-sambung, dan pengiriman contoh
  setelah reconnect berhasil. Kasus kegagalan GATT, fragmen terputus di tengah
  transfer, dan tampilan offline pada panel belum diuji pada perangkat.

## 2026-12-07 — Penguatan Android tanpa LCD
Status: APK debug terpasang, tes otomatis lulus; uji layanan nyata masih perlu
interaksi pengguna.

- Saat tujuan diubah atau perhitungan rute baru dimulai, hasil rute lama
  dibersihkan di aplikasi agar tidak dikirim sebagai rute untuk tujuan baru.
  Prototipe tetap memakai ringkasan rute awal, bukan navigasi live.
- Data cuaca menolak prakiraan dengan jumlah jam/probabilitas yang berbeda,
  probabilitas hilang, null, non-integer, atau di luar 0–100, waktu tidak
  valid, dan suhu di luar rentang protokol. Data hujan hilang tidak lagi
  digantikan dengan 0%. Memulai permintaan baru membersihkan cuaca lama di
  aplikasi; cuaca yang sudah dikirim ke ESP32 belum memiliki perintah hapus
  individual dalam protokol dan masih perlu penanganan masa berlaku.
- Preview notifikasi/Spotify dibersihkan saat notifikasinya dihapus atau
  listener terputus; notifikasi aktif dibaca ulang saat listener tersambung.
  Menghapus notifikasi lama tidak menghapus preview baru yang berbeda.
- Tes JVM: 12 lulus, termasuk protokol BLE dan lifecycle preview. Tes Android
  pada ponsel: tiga tes parsing cuaca lulus. APK terbaru dipasang via ADB
  tanpa menghapus data aplikasi.
- Belum diuji end-to-end dengan cuaca, rute, WhatsApp atau Spotify nyata
  setelah perubahan ini. Pengujian tampilan LCD/touch, sensor dan daya motor,
  serta aktuator kendaraan tetap tertunda. Jangan simpulkan seluruh
  masterplan selesai dari hasil tes ini.
- Pengguna melaporkan Maps meminta GPS dengan detail tinggi; pesan persis dan
  hasil setelah pemeriksaan izin/lokasi presisi belum diperoleh. Perhitungan
  rute nyata pada versi ini masih belum terverifikasi.

## 2026-12-09 — Poin 1: Dashboard diagnostik Android tanpa LCD
Status: dashboard dan alur Android tanpa LCD tervalidasi pengguna; cuaca usang
ditandai setelah 60 menit pada firmware, build lulus, tetapi belum di-flash atau
diverifikasi pada layar.

- Aplikasi Android menambahkan kartu diagnostik lokal untuk status BLE/ESP32,
  MTU, ACK/error, lokasi/rute, cuaca, dan riwayat singkat. Riwayat dibatasi
  20 entri dalam memori; konten pesan, payload, alamat, dan koordinat tidak
  dicatat.
- `testDebugUnitTest` dan `assembleDebug` lulus. APK debug berhasil dipasang
  pada CPH2565 (Android 15); `connectedDebugAndroidTest` untuk `WeatherParsingTest`
  juga lulus.
- Setelah tes perangkat, pemeriksaan paket mendapati aplikasi tidak terpasang.
  Tidak ditemukan `FATAL EXCEPTION` AndroidRuntime pada log yang diperiksa.
  APK dipasang ulang dan `pm path` mengonfirmasi paket kembali terpasang.
- Setelah pemasangan ulang, pengguna mengonfirmasi kartu “Diagnostik tanpa LCD”
  terlihat. Pengguna menjalankan “Cari ESP32”, melihat `SmartHub-S3`,
  menghubungkan perangkat dengan MTU tampil, lalu mengirim tiga pesan contoh
  dan mengonfirmasi semua diterima serta ACK terlihat. Poin dashboard diagnostik
  tanpa LCD selesai.
- Dengan izin pengguna, rute OSM berhasil dihitung menggunakan lokasi presisi
  dan tujuan uji; instruksi/hasil rute tampil. Alamat dan koordinat tidak
  dicatat. Rute belum dikirim ke ESP32, dan cuaca belum diuji.
- Uji pengiriman rute berikutnya gagal dengan pesan “message exceed protocol
  limit”: OSRM memberikan geometri penuh yang payload JSON-nya melampaui batas
  BLE 3.000 byte. Firmware hanya dapat menampilkan hingga 64 titik rute.
- Perbaikan Android membatasi polyline BLE menjadi maksimal 64 titik yang
  terpilih merata dengan titik awal/akhir tetap, sebelum serialisasi payload;
  ringkasan rute tidak diubah. Tes polyline standar, rute panjang, dan rute
  pendek serta `testDebugUnitTest` dan `assembleDebug` lulus. Perbaikan belum
  diuji ulang pada ponsel. APK terbaru kini sudah dipasang (tanpa menghapus
  data); pengguna menjalankan ulang perhitungan dan mengonfirmasi rute berhasil.
  Pengguna kemudian mengirim ulang rute via BLE dan mengonfirmasi ACK diterima.
  Pengiriman panjang kini terverifikasi bekerja; tampilan rute di TFT belum
  diverifikasi karena panel tidak digunakan.
- Uji cuaca memakai lokasi kasar berhasil memperbarui data dari Open-Meteo.
  Saat BLE tersambung, pengguna juga mengonfirmasi ACK pengiriman ringkasan
  cuaca ke ESP32. Lokasi dan isi data tidak dicatat.
- Uji putus-sambung pada versi APK terbaru: pengguna mengonfirmasi status
  `Terputus/offline` dan event disconnect di riwayat; setelah scan, `SmartHub-S3`
  tersambung kembali, status aman/ESP32 serta MTU tampil, tanpa error.
- Uji media nyata: pengguna mengonfirmasi judul/metadata Spotify tampil dan
  mengirim info media ke ESP32 dengan ACK. Isi metadata tidak dicatat.
- Uji pratinjau notifikasi lokal: pengguna mengonfirmasi notifikasi uji
  non-pribadi dikenali sebagai WhatsApp dan muncul di kartu. Ringkasan belum
  dikirim ke ESP32.
- Pengguna lalu mengizinkan pengiriman ringkasan notifikasi uji non-pribadi
  ke ESP32; ACK diterima. Konten notifikasi tidak dicatat.
- Uji lifecycle notifikasi di perangkat: setelah notifikasi uji di-dismiss,
  kartu SmartHub ikut mengosongkan preview. Tidak ada notifikasi lain dihapus.
- Saat BLE tersambung, pengguna memilih mempertahankan pengiriman status ponsel
  otomatis dan mengonfirmasi baterai/jaringan tampil serta ACK `Status ponsel
  diterima`. Nilai spesifik tidak dicatat.
- Atas pilihan pengguna, firmware kini menandai cuaca yang belum diperbarui
  selama 60 menit dengan label peringatan `DATA USANG >60m`, sambil
  mempertahankan nilai suhu/peluang hujan yang terakhir diterima. Pembaruan
  cuaca baru menghapus tanda usang; sesi BLE aman baru mengosongkan data lama.
  Build ESP32-S3 lulus (program 53%, global RAM 9%). Firmware tidak di-flash
  dan tampilan belum diverifikasi karena panel tetap tidak digunakan.

## 2026-12-09 — Integrasi prototipe Google Routes tanpa billing
Status: rute live berhasil dihitung dan dikirim ke ESP32; tampilan TFT belum
diverifikasi secara visual.

- Alur navigasi Android dialihkan dari Nominatim/OSRM ke Google Routes API
  `computeRoutes`, memakai mode `TWO_WHEELER`, instruksi Indonesia, polyline,
  jarak, dan durasi. Hasil tetap dapat dikirim ke ESP32 melalui BLE, dengan
  label sumber Google Maps.
- Key dibaca dari `MAPS_DEMO_KEY` pada `SmartHub_Apps/local.properties`,
  yang diabaikan Git. Jika belum disetel, aplikasi menampilkan error eksplisit
  dan tidak kembali diam-diam ke OSM. Demo Key dapat dipakai untuk prototipe
  tanpa kartu/billing, tetapi kuotanya terbatas dan tidak cocok untuk produksi.
- UI menjelaskan bahwa saat tombol hitung rute ditekan, lokasi presisi dan
  tujuan dikirim ke Google, serta mode roda dua masih beta. Belum ada request
  lokasi/tujuan yang dicatat.
- Tes parser rute (hasil normal, rute kosong, polyline hilang), `testDebugUnitTest`,
  dan `assembleDebug` lulus. APK debug dipasang dan keberadaan paket diverifikasi
  pada CPH2565 (Android 15).
- Dengan persetujuan pengguna, satu rute dihitung live dan pengguna melaporkan
  berhasil. Pengguna lalu mengirim rute ke ESP32 dan mengonfirmasi ACK diterima.
  Firmware memvalidasi payload serta memasukkan event UI ke antrean; ACK tidak
  membuktikan gambar rute tampil pada TFT. Alamat dan koordinat tidak dicatat.
- Setelah firmware baru di-flash dan ESP32 restart, pengguna menyambungkan BLE
  kembali, mengirim ulang rute yang sama, dan mengonfirmasi ACK diterima lagi.
  Tidak perlu request Google baru. Fungsi `drawNavigationPage` memang memanggil
  `drawRoutePreview` untuk menggambar polyline, tetapi tampilannya belum diuji
  pada panel fisik.
- Google Map Tiles belum terintegrasi pada TFT. Jangan gabungkan hasil Google
  Routes dengan peta non-Google; pengiriman tile merupakan tahap terpisah.
- Pengguna memberikan key melalui chat; nilainya dimasukkan ke `local.properties`
  tanpa dicatat di dokumen. Tes dan build ulang dengan konfigurasi itu lulus.
- Label preview firmware yang masih bertuliskan `RUTE OSRM` diperbarui menjadi
  `RUTE GOOGLE`. Build ESP32-S3 lulus (713.812 byte program, 54%; 31.708 byte
  global RAM, 9%). Setelah persetujuan pengguna, firmware di-flash ke ESP32-S3
  melalui COM6; hash verifikasi seluruh image cocok dan board di-reset.
  TFT belum diuji visual.

## Pemisahan Google dan rute OSM untuk TFT
Status: implementasi serta build lokal lulus; belum ada request layanan OSM live
dan firmware belum di-flash.

- Google Routes kini hanya menampilkan ringkasan teks di Android. Tombol BLE
  Google dihapus agar polyline/data Google tidak masuk ke peta TFT kustom.
- Jalur terpisah menghitung tujuan memakai Nominatim + OSRM, lalu mencari
  `amenity=fuel` dan `shop=convenience` di Overpass. Query kandidat memakai
  radius 112 m di sekitar sampel geometri rute (maksimal 500); aplikasi lalu
  menyaring pusat marker agar jaraknya tetap maksimal 100 m dari rute. Rute
  lebih dari 50 km ditolak untuk mengendalikan beban layanan publik.
- Kandidat POI node/way dideduplikasi, pusat marker way diperiksa terhadap
  koridor, lalu dipilih maksimal dua yang terdekat per kategori. Hanya marker
  dikirim ke TFT, tanpa nama; fuel dan minimarket memakai simbol berbeda.
- Payload BLE kini berisi sumber `OpenStreetMap/OSRM` dan maksimal empat POI.
  Android memeriksa batas byte UTF-8 semua teks sesuai buffer firmware,
  rentang bilangan firmware, dan maksimum dua POI per kategori sebelum antre
  kirim. Firmware juga menolak sumber navigasi lain, memvalidasi
  kategori/koordinat serta batas kategori, lalu menggambar marker pada preview.
  Atribusi OpenStreetMap dan OSRM disediakan pada UI TFT.
- Aplikasi menyatakan bahwa lokasi, tujuan, rute, dan query POI dikirim ke
  layanan publik. Aplikasi membatasi Nominatim lokal satu request per detik.
  OSRM publik memakai profil mobil, bukan sepeda motor; rute/ETA tidak dijamin.
- Tes unit Android dan `assembleDebug` lulus. Firmware ESP32-S3 berhasil
  dikompilasi (694.560 byte program, 52%; 31.676 byte global RAM, 9%).
- Belum melakukan hit live, install APK, atau flash firmware untuk fitur ini.
  Verifikasi tampilan marker masih perlu dilakukan secara terpisah dengan
  persetujuan untuk request lokasi dan persetujuan flash.
- Tes unit Android dan `assembleDebug` lokal lulus setelah validasi payload
  lintas-field diperketat; APK tidak dipasang ke perangkat.
- Pesan serial setelah penggambaran TFT diperjelas: `TFT UI ready` sebelumnya
  hanya menandakan fungsi inisialisasi/gambar selesai dipanggil, bukan konfirmasi
  panel merespons. Firmware sekarang menyatakan bahwa panel tidak dapat
  dikonfirmasi melalui SPI.
- Popup notifikasi saat halaman Navigasi kini memakai banner ringkas di area
  preview peta, bukan menutupi instruksi belok; isi notifikasi meminta pengguna
  memeriksanya saat berhenti. Tampilan fisik belum dapat diverifikasi.

## 2026-12-10 — Pemeriksaan ulang ESP32 dan LCD
Status: pemeriksaan berhenti pada diagnosis lokal; belum ada perubahan kabel atau
firmware oleh asisten, dan tidak ada flash.

- ESP32 tanpa LCD dilaporkan boot normal. Dengan LCD tersambung, serial mencapai
  pesan inisialisasi/gambar TFT tanpa restart, tetapi panel tetap gelap dan tidak
  menampilkan gambar samar.
- Pengguna menelusuri jalur utama: VCC→5V, GND→GND, LED→3V3, SCK→GPIO12,
  SDI→GPIO11, D/C→GPIO9, RESET→GPIO14, CS→GPIO10. Kabel TOUCH dilepas dan
  kontak sinyal dipasang ulang; hasil tidak berubah.
- LED dicoba pada pin lain berlabel 3V3 dan GND pada pin GND lain tanpa
  perubahan. Tidak ada pin 5V/VBUS alternatif. Pemeriksaan ini tidak mengukur
  tegangan aktual dan tidak membuktikan modul LCD rusak.
- Kalibrasi touch dan uji rute Android belum dilakukan. Kalibrasi memerlukan
  panel yang terlihat dan sentuhan pengguna; pengujian Android/live memerlukan
  persetujuan serta perangkat. Keduanya tetap menunggu.

## 2026-12-10 — Tes lokal parser cuaca
Status: tes parser dan build APK debug berhasil; belum dipasang atau diuji pada
ponsel, dan belum ada request cuaca live.

- Ditambahkan tes JVM untuk parsing kondisi/suhu dan pemilihan peluang hujan
  pada jam terdekat, array hourly kosong/tidak sejajar, peluang hujan null,
  non-integer/di luar rentang, suhu di luar rentang, serta timestamp current dan
  forecast yang tidak valid.
- `:app:testDebugUnitTest` dan `:app:assembleDebug` lulus. Tidak ada perubahan
  pada parser produksi karena kasus yang diuji sesuai validasi yang sudah ada.
- Tes menggunakan fixture lokal; tidak mengakses jaringan, ponsel, port serial,
  atau ESP32. APK debug hanya dibangun, bukan dipasang.

## 2026-12-10 — Audit status Android dan firmware lokal
Status: perbaikan diagnostik Android teruji; firmware ditinjau dan berhasil
dikompilasi lokal tanpa flash. Validasi layar/perangkat tetap tertunda.

- Kartu diagnostik Android sebelumnya hanya mengambil kategori `Maps`, sehingga
  hasil/error rute `OSM` dan event lokasi kategori `Navigation` tidak terlihat
  pada ringkasan. Kini ringkasan memilih event rute/lokasi terbaru dari ketiga
  kategori dan menampilkan nama kategorinya.
- Tes unit mencakup pemilihan event `OSM` dan `Navigation`. `:app:testDebugUnitTest`
  dan `:app:assembleDebug` lulus; APK debug hanya dibangun, bukan dipasang.
- Audit firmware memastikan data navigasi/media disembunyikan saat BLE offline,
  halaman status menandai data offline/lama, serta cuaca ditandai usang setelah
  60 menit selama sesi terautentikasi. Event UI dari koneksi lama dibuang
  berdasarkan generasi koneksi. Tidak ditemukan perubahan firmware lokal yang
  diperlukan pada jalur status tersebut.
- Kompilasi lokal Arduino CLI berhasil untuk ESP32-S3 (694.560 byte program,
  52%; 31.676 byte RAM global, 9%). Tidak ada akses serial atau flash.
- Pengujian end-to-end masih memerlukan ponsel/LCD dan tetap ditahan; hasil
  kompilasi tidak membuktikan tampilan panel.

## 2026-12-11 — Penyegaran beranda Android
Status: APK dibangun, tes unit lulus, dan aplikasi dibuka di CPH2565; pencarian
Wi-Fi nyata belum diuji.

- Beranda menghapus judul/penjelasan beranda serta judul “Status SmartHub”,
  menggabungkan BLE, Wi-Fi, cuaca, dan lokasi ke satu kartu, dan menambahkan
  logo SmartHub pada app bar serta ikon launcher.
- Ikon BLE dan Wi-Fi sekarang membuka panel terkait dan langsung memulai
  pencarian. BLE menggunakan nama perangkat terhubung; Wi-Fi menampilkan SSID
  kredensial ESP32 yang tersimpan secara terenkripsi.
- Pemindaian jaringan sekitar menggunakan `WifiManager`; Android memerlukan
  izin lokasi yang sesuai, `NEARBY_WIFI_DEVICES` pada versi API terkait,
  Wi-Fi ponsel aktif, dan layanan lokasi aktif. Hasil hanya ditampilkan setelah
  scan baru berhasil; throttling/kegagalan scan diberi pesan, bukan memakai
  hasil lama seolah-olah baru. Jaringan terbuka/tidak didukung tidak dapat
  dipilih untuk provisioning ESP32.
- Ringkasan cuaca menampilkan suhu/kondisi; nama lokasi diambil melalui reverse
  geocoding Photon dan waktu ditampilkan relatif (mis. “11 menit lalu”).
  Tombol terpisah memperbarui cuaca dan lokasi. Nama Wi-Fi/perangkat atau
  lokasi nyata belum diuji secara visual setelah perubahan.
- `testDebugUnitTest` dan `assembleDebug` berhasil. APK debug dipasang dan
  `MainActivity` berjalan di CPH2565. Uji startup awal menemukan crash MapLibre
  saat peta mencoba membuat bounds dari satu titik; kamera sekarang memakai
  zoom titik tunggal. Setelah APK dibangun dan dipasang ulang, proses tetap
  berjalan, layar utama berada di foreground, dan logcat terisolasi tidak
  menunjukkan fatal exception.
- Pencarian Wi-Fi nyata belum diuji. Firmware ESP32 tidak diubah atau di-flash.

## 2026-12-10 — Kandidat integrasi modul tambahan
Status: dicatat untuk perencanaan; modul belum diidentifikasi, disambungkan,
atau diuji.

- Pengguna melaporkan memiliki RFID reader, sensor getaran, dan satu atau
  beberapa modul step-down; salah satu modul step-down mungkin memiliki konektor
  USB-C. Merek, model, label pin, rentang input, tegangan output, dan kemampuan
  proteksi belum diketahui.
- Kandidat fungsi: RFID untuk identifikasi/status saja dan sensor getaran untuk
  deteksi gerakan serta notifikasi. Keduanya belum disetujui untuk mengendalikan
  kontak, starter, atau immobilizer kendaraan.
- Jangan menghubungkan step-down USB-C ke aki atau ESP32 sebelum fungsi port,
  spesifikasi tegangan, dan proteksi modul dipastikan. Perencanaan sambungan
  menunggu identifikasi modul serta kondisi LCD/catu daya yang jelas.

## 2026-12-10 — Arah kerja jangka panjang dan gerbang keselamatan
Status: catatan roadmap; belum menjadi izin untuk menyambungkan hardware,
mengubah kelistrikan motor, melakukan flash, atau mengaktifkan aktuator.

Fokus yang diminta pengguna: siapkan semua barang sampai siap diuji terlebih
dahulu; setelah itu lanjutkan integrasi aplikasi–ESP32, keamanan, koneksi
Wi-Fi, akses jarak jauh, persiapan firmware/menu Android dan ESP32, kolaborasi
dengan kelistrikan motor, serta pengembangan jangka panjang. Pengguna juga
meminta perhatian pada keselamatan sistem mikrokontroler. Wi-Fi diarahkan ke
jaringan terdekat yang dipercaya/diprovisikan, bukan memilih jaringan terbuka
secara otomatis.

### Urutan pekerjaan yang direncanakan

1. **Siapkan inventaris dan syarat pengujian.**
   - Identifikasi model, label pin, rentang tegangan/arus, dan datasheet ESP32,
     LCD/touch, RFID reader, sensor getaran, step-down USB-C, fusebox, dan
     komponen lain yang benar-benar tersedia.
   - Pastikan fungsi port USB-C dan spesifikasi/proteksi step-down; jangan
     menebak input/output dari bentuk konektornya.
   - Catat alat yang tersedia untuk uji meja, termasuk multimeter dan catu daya
     yang sesuai. Jika pengukuran/proteksi yang dibutuhkan tidak tersedia,
     tunda penyambungan atau minta bantuan teknisi.
   - **Gerbang:** setiap modul yang hendak disambungkan memiliki pinout dan
     batas listrik yang diketahui.

2. **Pulihkan dan tetapkan baseline meja.**
   - Selesaikan diagnosis kondisi panel yang terakhir dilaporkan gelap; riwayat
     pernah mencatat TFT menampilkan UI, jadi kondisi aktual perlu dikonfirmasi.
   - Uji ESP32, TFT, dan daya secara terpisah di meja dengan konfigurasi yang
     tervalidasi. Jangan sambungkan ke kelistrikan motor pada tahap ini.
   - **Gerbang:** boot stabil, layar dapat diverifikasi secara visual, dan
     tegangan/arus sesuai spesifikasi.

3. **Siapkan firmware dasar dan antarmuka.**
   - Pertahankan BLE aman, penanganan disconnect/reconnect, batas payload,
     validasi input, watchdog/brownout handling yang sesuai, dan status error
     yang eksplisit.
   - Rancang menu Android dan menu ESP32: navigasi, status/diagnostik, media,
     sensor, konektivitas, serta keadaan offline/error. Kontrol berisiko tidak
     ditampilkan sebagai fitur aktif sebelum desain dan review keselamatannya
     selesai.
   - **Gerbang:** fungsi dasar lulus tes lokal dan uji meja tanpa aktuator.

4. **Integrasikan RFID dan sensor getaran sebagai input pemantauan.**
   - Mulai dari pembacaan/diagnostik lokal; kemudian kirim status minimal ke
     Android melalui BLE dan uji notifikasi saat kendaraan diam.
   - RFID UID bukan kredensial kuat jika berdiri sendiri. Sensor getaran perlu
     penyaringan dan pengujian false-positive.
   - Tidak menghubungkan sensor tersebut ke jalur starter, kontak, atau
     immobilizer pada tahap ini.

5. **Rancang Wi-Fi dan akses jarak jauh dengan model ancaman.**
   - Wi-Fi hanya memakai jaringan yang diprovisikan dan dipercaya pengguna;
     jangan otomatis memilih jaringan terdekat atau jaringan terbuka.
   - Untuk akses dari luar jaringan lokal, evaluasi relay/backend terautentikasi
     dengan TLS, identitas unik per perangkat, pencabutan kredensial, dan
     pembatasan perintah. Jangan mengekspos port ESP32 langsung ke internet.
   - Dahulukan telemetri dan notifikasi. Tinjau privasi lokasi, kehilangan
     jaringan, replay/perintah berulang, serta recovery sebelum fitur jarak
     jauh apa pun diaktifkan.
   - **Gerbang:** threat model, autentikasi, otorisasi, logging minim data,
     dan perilaku gagal-aman ditinjau sebelum uji jarak jauh.

6. **Validasi app–ESP dan menu di meja.**
   - Uji alur Android ↔ BLE/Wi-Fi ↔ ESP32, status ACK/error, reconnect,
     kehilangan daya/jaringan, dan tampilan offline pada kedua antarmuka.
   - Lakukan uji lama serta gangguan terkontrol tanpa menghubungkan aktuator
     kendaraan.

7. **Kolaborasi dengan kelistrikan motor hanya setelah gerbang meja lulus.**
   - Minta review teknisi otomotif untuk sekring, kabel, ground, transien,
     proteksi polaritas, panas, dan DC-DC otomotif sebelum pemasangan.
   - Mulai dari pemantauan non-invasif. Jangan mengubah atau mem-bypass
     rangkaian/interlock OEM. Pengguna menyatakan syarat standar samping dan
     rem merupakan tanggung jawab tersendiri; SmartHub tidak akan menggantikan
     atau menonaktifkan fungsi keselamatan bawaan tersebut.
   - **Gerbang:** inspeksi teknisi dan pengujian stasioner/terawasi sebelum
     penggunaan kendaraan.

8. **Fitur jangka panjang dan deployment.**
   - Tambahkan hanya komponen yang model dan batas listriknya sudah diketahui;
     evaluasi sensor/telemetri, alarm, serta ekspansi peta sebagai tahap
     terpisah.
   - Fitur yang dapat menggerakkan kendaraan atau mengubah sistem starter/
     immobilizer tidak termasuk dalam pekerjaan awal ini dan memerlukan review
     keselamatan serta profesional terpisah sebelum dipertimbangkan.

**Langkah terdekat:** inventaris model dan spesifikasi komponen, lalu pastikan
alat/syarat uji meja tersedia. Sampai gerbang itu terpenuhi, tidak ada
penyambungan ke motor, akses Wi-Fi jarak jauh, atau flash hardware.

## 2026-12-10 — Inventaris awal kesiapan uji meja
Status: dimulai dari catatan yang tersedia; belum ada pemeriksaan fisik baru.

### Sudah tercatat

- ESP32-S3 DevKitC-1 WROOM-1 N16R8/ESP-0117 telah dipakai pada proyek;
  pin TFT dalam konfigurasi firmware adalah MOSI 11, SCLK 12, CS 10, D/C 9,
  RESET 14, MISO 13. TFT memakai 5V dan LED pernah dipasang ke 3V3 menurut
  catatan pengguna. Kondisi fisik saat ini belum diperiksa ulang.
- TFT ILI9488 SPI 480 x 320 pernah menampilkan UI, tetapi laporan terbaru
  menyebut panel gelap. Penyebab dan tegangan aktual belum diketahui.
- Touch kompatibel XPT2046 pernah memberi respons raw pada GPIO 15–18;
  kalibrasi koordinat belum selesai.
- LM2596-S dengan voltmeter pernah dicatat sebagai modul/kandidat uji meja;
  spesifikasi listing tidak membuktikan kemampuan kontinu atau proteksi
  otomotif. Modul MP1584 dan board USB-C TP4056 yang disebut pengguna dicatat
  terpisah di bawah; TP4056 bukan regulator buck 12 V ke 5 V.
- Pengguna mengidentifikasi RFID sebagai modul RC522 13,56 MHz SPI dengan
  kartu dan keychain. Chip MFRC522 mendukung SPI/I2C/UART dan datasheet NXP
  menyebut catu chip 2,5–3,6 V; regulator dan level logika breakout fisik
  belum diperiksa. Lihat [datasheet MFRC522 NXP](https://www.nxp.com/docs/en/data-sheet/MFRC522.pdf).
- Sensor getaran diidentifikasi sebagai modul SW-420. Board vendor/versi,
  tegangan suplai, level output, dan polaritas output masih perlu dicocokkan
  dengan modul fisik.
- Step-down yang disebut pengguna adalah MP1584 Mini Buck, dengan klaim modul
  input 4,5–28 V, output 0,8–20 V, 3 A. Datasheet IC MP1584 mencantumkan
  rentang IC 4,5–28 V; hal itu tidak membuktikan kemampuan kontinu, proteksi
  transien, atau kelayakan modul breakout untuk kendaraan. Lihat
  [datasheet MP1584EN MPS](https://www.monolithicpower.com/en/documentview/productdocument/index/version/2/document_type/Datasheet/lang/en/sku/MP1584EN-LF-Z/).
- Pengguna mengidentifikasi modul USB-C pada foto sebagai TP4056.
- Foto sisi atas modul USB-C kemudian diterima. Terlihat konektor USB-C dan
  tulisan yang tampak seperti `B+`, `B-`, serta `OUT+/-`; ini mengarah pada
  papan charger baterai satu sel dengan proteksi, tetapi foto tidak cukup
  untuk memastikan varian breakout. IC TP4056 adalah charger linear CC/CV
  untuk satu sel Li-ion dengan tegangan akhir 4,2 V, bukan buck 12 V ke 5 V
  atau regulator 5 V. Lihat
  [datasheet TP4056](https://datasheet.lcsc.com/datasheet/pdf/d328ee101cbb1f3719611cd61db479c2.pdf).
  Jangan sambungkan ke aki motor atau gunakan sebagai suplai ESP32; fungsi
  USB-C dan terminal OUT modul fisik tetap perlu dicocokkan.

### Masih perlu dikonfirmasi sebelum uji

- Foto dekat label/pin RFID, SW-420, dan MP1584, serta sisi belakang TP4056;
  cocokkan marking IC dan terminal fisik dengan keterangan penjual.
- Untuk TP4056, verifikasi jenis baterai yang didukung dan fungsi terminal
  OUT pada varian board sebelum penggunaan; jangan mengasumsikan output 5 V.
- Pengguna menyatakan alat uji tersedia tetapi tidak memiliki multimeter;
  suplai yang disebut tersedia adalah port USB laptop. Rating arus port tidak
  diketahui dan catu daya meja terukur belum dilaporkan. Pengujian output
  step-down tetap tertahan sampai tegangan dapat diukur dengan aman.
- Pengguna kemudian mengonfirmasi modul-modul tersebut sudah di tangan. Info
  model masih berdasarkan keterangan penjual, belum dibandingkan dengan label
  aktual pada setiap board.
- Pengguna mengonfirmasi identifikasi/deskripsi modul sudah sesuai dengan
  barang yang dimiliki. Foto yang diperiksa hanya sisi atas board TP4056;
  label/pin RFID, SW-420, MP1584 dan sisi belakang TP4056 belum diverifikasi
  secara visual.
- Model fusebox, terminal, rating sekring, kabel, dan konektor aktual belum
  terinventarisasi lengkap.
- Pengguna mengonfirmasi layar masih gelap dan ESP32 masih tersambung. Kondisi
  panel/kabel belum diperiksa ulang oleh asisten; tidak ada akses serial,
  perubahan wiring, atau flash pada tahap inventaris.

### Catatan pin budget awal — belum menjadi wiring

- TFT firmware memakai SPI MOSI 11, MISO 13, SCLK 12, CS 10, serta D/C 9 dan
  RESET 14. Touch diagnostik memakai SPI bit-bang terpisah pada GPIO 15–18.
- RC522 memakai antarmuka SPI menurut identifikasi modul. Secara protokol,
  bus SPI bisa dipakai bersama bila setiap perangkat memiliki CS terpisah,
  tetapi library RC522 harus memakai SPI controller/pin yang sama dengan
  konfigurasi TFT. Kecocokan itu belum diuji; belum ada GPIO CS/RESET RFID
  yang ditetapkan.
- SW-420 kemungkinan memberi output digital, tetapi pin dan level logika modul
  fisik belum diverifikasi. Belum ada GPIO atau interrupt yang ditetapkan.
- Jangan menetapkan pin baru sebelum label board fisik dan sisa GPIO yang aman
  dicocokkan; jangan menambah wiring saat board menyala.

**Gerbang berikutnya:** cocokkan marking/pin modul, identifikasi port USB-C,
dan pastikan alat ukur yang sesuai tersedia. Karena multimeter tidak tersedia
dan LCD dilaporkan gelap, uji tegangan atau integrasi sensor masih tertahan.
Jangan menyalakan modul yang tegangan, polaritas, dan pinout-nya belum pasti.

### Urutan uji meja setelah prasyarat terpenuhi

1. **Baseline ESP32/TFT terlebih dahulu.** Jangan menambah beban sensor saat
   panel masih gelap. Lulus bila boot stabil, TFT dapat dilihat menyala,
   tegangan rail sesuai spesifikasi, dan tidak ada restart/panic.
2. **Uji MP1584 secara terpisah dari ESP32 dan motor.** Perlu sumber meja yang
   sesuai batas input dan multimeter untuk mengukur setpoint/output sebelum
   beban. Uji meja tidak mengesahkan modul untuk transien kelistrikan motor.
3. **Uji RC522 sebagai pembaca saja.** Setelah tegangan/logika breakout
   dikonfirmasi, verifikasi pembacaan kartu/keychain berulang melalui SPI;
   gunakan identifikasi tag hanya untuk demo/status, bukan autentikasi motor.
4. **Uji SW-420 sebagai input saja.** Setelah output dipastikan aman untuk GPIO,
   amati keadaan diam dan getaran ringan terkontrol; nilai false-positive dan
   debounce sebelum event ditampilkan/dikirim.
5. **TP4056 tidak dimasukkan ke jalur suplai SmartHub.** Uji fungsi charger
   hanya dengan baterai satu sel yang kompatibel, setelah varian board dan
   proteksinya diketahui; ini bukan prasyarat untuk menguji ESP32.
6. **Integrasi BLE/menu dilakukan setelah pembacaan sensor stabil.** Uji ACK,
   reconnect, data invalid, dan keadaan offline tanpa aktuator kendaraan.

Tidak ada langkah di atas yang dilakukan pada perangkat saat ini; tahap ini
hanya menetapkan kesiapan dan kriteria lulus.

## 2026-12-10 — Arah kerja software-first
Status: arahan terbaru pengguna; software menjadi fokus aktif, hardware hanya
menjadi catatan batasan dan belum perlu menunggu semua barang siap.

### Kerangka arsitektur software

- **Android UI:** pisahkan menu menjadi Beranda/Status (BLE, diagnostik,
  telepon/cuaca), Navigasi, dan Media (notifikasi/Spotify). Menu keamanan dan
  konektivitas dapat ditambahkan setelah protokolnya dirancang. Kontrol motor
  tetap nonaktif dan tidak menjadi bagian menu operasional awal.
- **Android state/domain:** UI membaca state bertipe untuk koneksi, ACK/error,
  rute, media, status ponsel, cuaca, dan event sensor. Parsing/validasi tetap
  terpisah dari Composable agar dapat diuji dengan fixture tanpa hardware.
- **Transport Android:** BLE aman yang sudah ada menjadi jalur awal. Wi-Fi
  menjadi transport terpisah setelah desain koneksi dan identitas perangkat
  disetujui; jangan mengikat state UI langsung ke detail transport.
- **Firmware ESP32:** pisahkan penerimaan BLE dan validasi payload, state/event
  aplikasi, antrean UI, renderer TFT, serta adapter sensor. Data yang invalid
  tidak boleh mencapai renderer atau fungsi lain.
- **Menu ESP32:** pertahankan halaman Navigasi, Status, dan Media. Tambahkan
  status koneksi, data lama, serta error sebagai state UI. Touch belum menjadi
  input operasional; kontrol serial tetap diagnostik.
- **Event sensor masa depan:** bentuk event untuk identifikasi RFID dan status
  getaran tanpa menyimpan UID mentah sebagai kredensial atau memicu aktuator.
  Sediakan fake input untuk tes software sebelum driver hardware diaktifkan.

### Urutan deliverable software

1. **Menu Android** dengan tab Beranda/Status, Navigasi, dan Media; pisahkan
   konten yang kini berada pada satu layar panjang, sambil mempertahankan status
   koneksi dan pesan error yang jelas.
2. **State dan kontrak event sensor** yang dapat dites lokal, tanpa pin GPIO
   atau asumsi tegangan. Uji batas data, data usang, dan event berulang.
3. **Menu/state firmware** untuk event sensor, konektivitas, dan kondisi offline;
   pertahankan kompatibilitas BLE saat ini sampai versi kontrak baru diuji.
4. **Model keamanan app–ESP:** pairing terenkripsi yang sudah tersedia,
   identitas per perangkat, perintah allowlist, perlindungan replay, pencabutan
   akses, serta log minim data. Tahap awal berfokus pada status/telemetri.
5. **Wi-Fi dan akses jarak jauh:** hanya jaringan yang secara eksplisit
   diprovisikan/dipercaya. Untuk akses luar jaringan, evaluasi relay/backend
   terautentikasi dan TLS; tidak membuka port ESP32 langsung ke internet.
   Mulai dari pemantauan, bukan kendali aktuator.
6. **Tes software otomatis:** parser, state transition, timeout, ACK/error,
   event palsu, reconnect, dan keamanan kontrak memakai fixture/mock; kompilasi
   Android/firmware lokal boleh dilakukan tanpa perangkat.
7. **Integrasi hardware kemudian:** gunakan daftar pin dan modul di inventaris
   sebagai referensi, bukan asumsi. Pengujian fisik dilakukan hanya setelah
   otorisasi dan syarat listriknya terpenuhi.

Fitur Wi-Fi tidak akan memilih jaringan terbuka hanya karena sinyalnya paling
dekat. RFID UID tidak dianggap autentikasi kuat. Permintaan pengguna untuk
menangani sendiri syarat standar samping/rem dicatat, tetapi SmartHub tidak
akan mengubah atau mem-bypass interlock OEM, dan fitur remote-start/
immobilizer tidak termasuk deliverable software awal.

**Pekerjaan software berikutnya:** mulai dari pemisahan menu Android berdasarkan
konten yang sudah ada, lalu uji dengan build/tes lokal. Perubahan ini tidak
memerlukan ESP32, LCD, atau ponsel.

### Implementasi menu Android — awal

- `MainActivity` kini mengelompokkan konten menjadi tab Status, Navigasi, dan
  Media. Tab membawa pengguna ke bagian terkait pada daftar yang sama; semua
  bagian tetap berada dalam komposisi agar state kartu yang sudah ada tidak
  hilang saat berpindah menu.
- Seluruh kartu lama dipertahankan. Status motor dan tombol kontrol tetap
  informatif/nonaktif; tidak ada fungsi kendali kendaraan baru.
- `:app:testDebugUnitTest` dan `:app:assembleDebug` lulus tanpa peringatan
  deprecation dari tab API. APK hanya dibangun; tidak dipasang atau diuji
  visual pada ponsel.
- Tidak ada akses ESP32, LCD, port serial, wiring, atau flash.

### Tinjauan batas keamanan BLE untuk pekerjaan berikutnya

- Firmware meminta passkey acak, kemampuan `DisplayOnly`, dan autentikasi;
  status koneksi baru dianggap sah setelah koneksi terenkripsi, authenticated,
  bonded, dan key size 16 byte. Android juga menunggu secure GATT write probe
  sebelum menandai perangkat terhubung.
- CRC32 dan message ID pada framing hanya membantu deteksi korupsi/urutan
  fragmen; keduanya bukan tanda tangan, otorisasi, atau perlindungan replay
  aplikasi. Saat ini payload digunakan untuk tampilan/telemetri, bukan aktuator.
- Pada saat tinjauan ini ditulis, Wi-Fi belum diimplementasikan; provisioning
  dan status LAN read-only kemudian ditambahkan pada bagian berikut. Backend
  relay dan akses dari luar LAN tetap tidak dipilih. Kredensial jaringan tidak
  boleh dicetak ke log.
- Tidak ada pengujian perangkat dalam tinjauan ini. Pengendalian starter,
  kontak, atau immobilizer tetap di luar pekerjaan software awal; interlock OEM
  tidak akan diubah atau dilewati.

### Arah akses Wi-Fi lokal — dipilih

- Target awal adalah ponsel dan ESP32 yang berada pada jaringan Wi-Fi lokal
  tepercaya yang sama. Ini bukan akses dari luar jaringan; VPN atau relay/cloud
  tidak dipilih dan tidak akan ditambahkan.
- Provisioning harus menggunakan SSID yang dipilih pemilik melalui BLE yang
  sudah terautentikasi. Firmware tidak boleh memilih jaringan terbuka/terdekat
  secara otomatis, dan kredensial tidak boleh dicetak ke log.
- Transport status LAN harus memakai TLS dengan identitas perangkat yang
  dipasangkan melalui BLE. Jangan membuat endpoint status HTTP tanpa TLS,
  membuka port ke internet, atau menggunakan port forwarding/UPnP.
- Endpoint Wi-Fi awal hanya boleh memberikan status/telemetri read-only.
  Aplikasi tetap dapat memakai BLE bila Wi-Fi tidak tersedia. Tidak ada
  command starter, kontak, atau immobilizer.
- Provisioning SSID/password melalui pesan BLE baru dan tampilan status Wi-Fi
  kini diimplementasikan di aplikasi dan firmware. Input divalidasi (SSID
  1–32 byte; password 8–63 byte), password dikirim hanya saat koneksi BLE aman,
  tidak dicatat, dan `WiFi.persistent(false)` mencegah penyimpanan konfigurasi
  oleh ESP32; kredensial harus dikirim ulang setelah reboot.
- Firmware hanya bergabung ke SSID yang dipilih pengguna dalam mode station.
  Status read-only yang dikirim kembali adalah belum dikonfigurasi,
  menghubungkan, terhubung, gagal, atau menyambung ulang.
- Android dan firmware kini menyediakan API HTTPS lokal read-only pada
  `GET /v1/status` port 443. API hanya mengembalikan RSSI dan uptime; token
  bearer acak dan sertifikat TLS sementara dibuat saat server berjalan, lalu
  fingerprint/token diterima Android melalui BLE terenkripsi dan
  terautentikasi. Android memvalidasi IP privat, mem-pin fingerprint, dan
  menghapus sesi saat GATT ditutup. API tidak menerima perintah kendali.
- Aplikasi meminta izin runtime `ACCESS_LOCAL_NETWORK` untuk Android API 37.
  ESP32 harus berada di Wi-Fi yang sama dengan ponsel; alamat API diterima
  melalui BLE, jadi discovery otomatis dan akses dari luar LAN belum tersedia.
- Firmware memakai lebih dari slot OTA 1.310.720 byte sebelumnya. Build yang
  berhasil memakai layout `default_16MB` dan board ESP32-S3 N16R8:
  `arduino-cli compile --fqbn esp32:esp32:esp32s3:FlashSize=16M,PSRAM=opi --build-property build.partitions=default_16MB --build-property upload.maximum_size=6553600 SmartHub_TFT_BLE`.
  Hasil build terakhir: 1.402.728 dari 6.553.600 byte ruang aplikasi (21%)
  dan 55.232 byte RAM global (16%).
- `:app:testDebugUnitTest` dan `:app:assembleDebug` lulus; build Android
  terakhir selesai sukses.
- Pada tahap catatan ini firmware belum di-flash dan Wi-Fi belum diuji pada
  perangkat. Kredensial tidak disimpan permanen; sebelum penyimpanan diaktifkan,
  perlu perlindungan perangkat yang nyata—NVS biasa tidak boleh dianggap
  terenkripsi.
- Hasil kompilasi bukan bukti bahwa pairing, TLS, permission, atau GET LAN
  berfungsi di perangkat. Jangan membuka port ESP32 ke internet.

## 2026-12-10 — Flash firmware dan instalasi APK atas permintaan
Status: upload firmware terverifikasi dan APK terpasang; alur Wi-Fi/HTTPS belum
diuji end-to-end pada perangkat.

- ESP32 yang terdeteksi pada COM6 teridentifikasi sebagai ESP32-S3 QFN56 rev
  0.2 dengan PSRAM 8 MB. Firmware dibangun untuk konfigurasi FlashSize=16M dan
  partisi `default_16MB`, lalu di-flash melalui Arduino CLI. Hash bootloader,
  tabel partisi, boot_app0, dan aplikasi diverifikasi oleh esptool; board
  melakukan hard reset setelah upload.
- APK debug terbaru dipasang menggunakan `adb install -r` pada perangkat
  Android CPH2565. `adb shell pm path` mengonfirmasi paket
  `com.pyanrubbel.smarthub` telah terpasang. Aplikasi belum dibuka setelah
  instalasi dan izin jaringan lokal belum diminta.
- Ini mengonfirmasi transfer flash dan instalasi paket, bukan fungsi runtime
  BLE/Wi-Fi/TLS. Tidak ada kredensial Wi-Fi yang dimasukkan; endpoint HTTPS
  belum diuji. Tampilan LCD tidak diperiksa secara visual dan kabel tidak
  diubah.

## 2026-12-10 — Perapihan menu Android
Status: navigasi UI diperbarui, tes/build lulus, APK desain baru dipasang.

- Layar utama kini memakai navigasi bawah Beranda, Navigasi, dan Media;
  pengguna melihat satu bagian pada satu waktu. Isi tiap halaman tetap berada
  dalam komposisi agar state rute, media, koneksi, dan formulir tidak hilang
  ketika berpindah menu.
- Menu overflow tiga titik di kanan atas membuka halaman Diagnostik &
  Pengujian. Informasi MTU, ACK/error, riwayat lokal, dan tombol pesan contoh
  tidak lagi memenuhi layar utama.
- Form Wi-Fi disembunyikan di balik tombol Atur jaringan Wi-Fi sampai diperlukan.
  Tombol motor ACC/starter/alarm/immobilizer yang nonaktif dihapus; halaman
  Status sekarang menyatakan bahwa data sensor kendaraan belum tersedia dan
  SmartHub tidak mengendalikan aktuator tersebut.
- Pencarian BLE tetap tersedia di Beranda. Navigasi menu tidak memutus GATT;
  koneksi dibersihkan ketika layar aplikasi benar-benar dilepas.
- `:app:testDebugUnitTest` dan `:app:assembleDebug` lulus. APK hasil desain
  baru dipasang ulang ke CPH2565 dan paket dikonfirmasi melalui ADB. Layar
  belum dibuka untuk pemeriksaan visual setelah instalasi.

## 2026-12-10 — Peta, lokasi, dan sinkronisasi LAN
Status: implementasi Android dan firmware berhasil dikompilasi; uji perangkat
untuk fitur baru belum dilakukan.

- Beranda menampilkan koneksi BLE/Wi-Fi, lokasi terakhir, status ponsel,
  cuaca, dan batas kontrol kendaraan. Lokasi ponsel diperbarui hanya saat
  aplikasi aktif; posisi lebih dari 5 menit ditandai usang dan tersedia tombol
  refresh. Riwayat dan lokasi terakhir dienkripsi dengan Android Keystore,
  riwayat dipangkas ke 30 hari.
- Posisi yang dikirim ke ESP32 adalah proksi lokasi ponsel, bukan bukti posisi
  motor. ESP32 belum memiliki GPS; kendaraan tidak dapat dilacak bila ponsel
  tidak ikut dibawa atau tidak mengirim lokasi. Data GPS motor sebenarnya
  memerlukan modul/sumber lokasi tersendiri.
- Menu Navigasi menampilkan peta MapLibre/OpenFreeMap, saran tempat Photon,
  rute OSRM, dan POI Overpass. Memilih saran menghitung rute/POI otomatis;
  rute baru dikirim ke ESP32 setelah pengguna menekan Mulai berkendara.
  Informasi layanan publik dan keterbatasan profil routing motor ditampilkan.
- Cuaca Open-Meteo dimuat otomatis dari posisi ponsel yang masih baru, paling
  sering tiap 30 menit. Wi-Fi lokal menerima posisi melalui HTTPS ter-pin
  `POST /v1/location`; `GET /v1/status` mengembalikan status dan lokasi
  proksi terakhir. Keduanya tetap di LAN, memakai token BLE dan TLS; tidak ada
  port Internet atau kontrol aktuator.
- Kredensial Wi-Fi dapat dimuat ulang dari penyimpanan Android terenkripsi
  AES-GCM/Keystore. Izin `ACCESS_LOCAL_NETWORK` diperlukan sebelum aplikasi
  berkomunikasi langsung ke alamat ESP32.
- Penyiapan Beranda diberi urutan 1) pairing ESP32 melalui BLE, 2) isi SSID
  dan password pada SmartHub. Android tidak memberikan password jaringan
  tersimpan kepada aplikasi; SmartHub hanya dapat mengenkripsi kredensial
  yang dimasukkan pengguna. Tombol status LAN juga mengirim lokasi terakhir
  yang masih baru; pembaruan berikutnya dikirim otomatis setelah izin LAN ada.
- Ditambahkan BLE message type 7 untuk lokasi ponsel. Firmware memvalidasi
  koordinat, akurasi, timestamp non-zero, dan sumber sebelum mengantrekan data
  ke state layar. Layar ESP menyebutnya lokasi ponsel/proksi dan tidak
  mengklaim lokasi kendaraan.
- `:app:testDebugUnitTest` dan `:app:assembleDebug` berhasil; uji baru
  mencakup validasi payload lokasi dan retensi 30 hari. Firmware berhasil
  dikompilasi dengan ESP32-S3 16 MB, PSRAM OPI dan partisi `default_16MB`:
  1,405,976 byte (21% dari 6,553,600 byte ruang aplikasi), RAM global
  55,408 byte (16%).
- APK terbaru berhasil dipasang pada CPH2565 melalui ADB dan package path
  terkonfirmasi. Aplikasi belum dibuka untuk menghindari permintaan izin tanpa
  interaksi pengguna. Firmware hasil perubahan ini belum di-flash; BLE, izin,
  Wi-Fi/TLS, layar, pencarian, rute, dan cuaca belum diuji end-to-end pada
  perangkat. Kontrol starter, ACC, dan immobilizer tetap nonaktif. Peringatan
  build tersisa mencakup deprecation library ArduinoJson dan `TOUCH_CS` yang
  belum dikonfigurasi untuk TFT_eSPI.

## 2026-12-11 — Status koneksi terpadu
Status: UI diperbarui, tes/build lulus, APK terpasang.

- Status BLE dan Wi-Fi dipindahkan ke baris di bawah judul SmartHub. Baris
  tersebut dapat diketuk untuk membuka satu panel pengaturan berisi pairing
  BLE dan konfigurasi Wi-Fi, dalam urutan langkah 1 dan 2.
- Beranda kini memiliki satu kartu status terpadu berisi BLE, Wi-Fi, lokasi
  terakhir/refresh, dan cuaca. Kartu status ponsel dan status kendaraan aman
  tetap terpisah; kontrol motor tetap nonaktif.
- Penutupan panel koneksi menghentikan pemindaian BLE yang sedang berjalan.
- `:app:testDebugUnitTest` dan `:app:assembleDebug` lulus (47 tes, tanpa
  kegagalan). APK berhasil dipasang ulang pada CPH2565 dan package path
  diverifikasi melalui ADB. Aplikasi belum dibuka untuk pemeriksaan visual;
  firmware ESP32 tidak diubah atau di-flash pada tahap ini.

## 2026-12-11 — Roadmap software dan hardware terpadu

Status: rencana dicatat; uji perangkat baru belum dilakukan pada tahap ini.

- Menetapkan `ROADMAP.md` sebagai acuan tahap aktif, dependensi, gerbang,
  pencatatan hasil, serta batas software dan hardware.
- Tahap aktif berikutnya adalah P0: menetapkan versi perangkat dan menguji BLE,
  Wi-Fi persisten, reboot serta sesi LAN; uji display ditangani pada jalur H1.
- Menjaga bukti historis: BLE aman/ACK dan TFT dasar pernah berhasil diuji,
  tetapi kondisi terkini dan versi terbaru masih perlu diverifikasi ulang.
- Relay baca-saja dan klien Android/ESP32 sudah dikembangkan serta diuji secara
  lokal; deployment dan uji end-to-end pada perangkat belum dilakukan.
- Lokasi saat ini merupakan lokasi ponsel yang diterima ESP32, bukan bukti
  lokasi motor. Kontrol kendaraan tetap nonaktif. Tidak ada flash, instalasi,
  deployment, atau perubahan hardware pada penyusunan rencana ini.
- Langkah berikutnya: konfirmasi kesiapan ponsel, ESP32 dan versi yang
  terpasang; minta persetujuan yang sesuai sebelum tindakan pada perangkat.

## 2026-12-11 — Rencana dasar hardware mikrokontroler

Status: rancangan dan inventaris awal dicatat; belum ada pemeriksaan fisik baru.

- Menambahkan `HARDWARE_PLAN.md` untuk komponen minimum ESP32, display, opsi
  GNSS/seluler, sensor, kebutuhan catu dan antarmuka yang masih direncanakan.
- Membagi komponen yang pernah dilaporkan tersedia dan kandidat opsional;
  spesifikasi serta kondisi aktual belum dinyatakan terverifikasi.
- Tidak menetapkan skema, pin baru, nilai sekring, atau daftar belanja final.
  Tidak ada flash, penyambungan, pengukuran, atau perubahan hardware.
- Langkah berikutnya: konfirmasi inventaris dan alat ukur sesuai H0; P0 tetap
  menjadi tahap aktif pengujian koneksi.

## 2026-12-11 — Konfirmasi awal inventaris H0

Status: sedang dikerjakan; pengukuran kelistrikan terhambat oleh alat ukur.

- Pengguna mengonfirmasi ESP32 terhubung ke komputer melalui USB, display
  belum terhubung, multimeter belum tersedia, dan ponsel Android tersedia
  serta dapat dihubungkan ke komputer.
- Pemeriksaan komputer melihat perangkat serial USB pada COM6. Port belum
  dibuka dan identitas chip maupun firmware yang berjalan belum diverifikasi.
- Pemeriksaan ADB tidak menemukan ponsel yang siap atau menunggu otorisasi.
  APK debug lokal tersedia; aplikasi yang terpasang di ponsel belum diperiksa.
- Display tetap dilepas. Tidak ada flash, instalasi, pengukuran, perubahan
  kabel atau pengujian sambungan ke kendaraan.
- Langkah berikutnya: hubungkan ponsel untuk diagnosis P0 dan otorisasi ADB
  bila pengguna setuju; alternatifnya lakukan scan BLE secara manual.
  Tunda uji catu yang membutuhkan pengukuran sampai alat sesuai tersedia.

## 2026-12-11 — Pemeriksaan baseline Android

Status: sebagian diperiksa; pengujian BLE belum dimulai.

- Setelah pengguna menghubungkan ponsel, satu perangkat siap melalui ADB dan
  paket SmartHub terdeteksi terinstal.
- Hash APK terpasang berbeda dari build debug terbaru di komputer. Versi paket
  yang terpasang adalah 1.0; pemeriksaan ini tidak menentukan fitur runtime.
- Tidak ada instalasi, flash, perubahan kabel, atau pengukuran pada tahap ini.
- Langkah berikutnya: pilih bersama pengguna apakah menguji aplikasi terpasang
  atau menginstal build terbaru sebelum uji BLE; minta persetujuan instalasi.

## 2026-12-11 — Pembaruan APK untuk baseline

Status: APK debug terbaru terinstal dan terverifikasi; uji BLE belum dimulai.

- Pengguna menyetujui instalasi APK debug terbaru. Pembaruan dengan
  `adb install -r` berhasil dan hash APK terpasang cocok dengan build lokal.
- Firmware tidak di-flash, port serial belum dibuka, dan tidak ada perubahan
  hardware atau pengukuran.
- Langkah berikutnya: buka aplikasi dan periksa hasil scan SmartHub BLE;
  lakukan pairing hanya setelah perangkat yang benar terlihat.

## 2026-12-11 — Scan BLE dan pemeriksaan awal

Status: P0 terhambat; SmartHub-S3 belum ditemukan.

- Pengguna melaporkan pencarian tidak menemukan perangkat Bluetooth/SmartHub.
- Pemeriksaan Android menunjukkan Bluetooth aktif serta izin scan dan koneksi
  Bluetooth aplikasi diberikan; layanan lokasi juga aktif. Ini belum
  membuktikan scanner ponsel atau radio ESP32 bekerja dengan benar.
- Arduino CLI mengidentifikasi COM6 sebagai perangkat keluarga ESP32 melalui
  serial USB; model chip dan firmware yang berjalan belum dipastikan.
- Port belum dibuka, dan tidak ada reset, flash atau perubahan kabel.
- Langkah berikutnya: dengan persetujuan pengguna, periksa log serial tanpa
  menampilkan passkey atau data privat; tentukan apakah firmware boot dan
  mengiklankan BLE sebelum mengambil tindakan lain.

## 2026-12-11 — Pembacaan serial awal

Status: belum cukup bukti untuk menentukan penyebab BLE tidak ditemukan.

- Pengguna menyetujui pembacaan COM6. Pemeriksaan pertama menerima output
  serial dengan penanda reset/boot, tetapi tidak memperoleh pesan boot
  SmartHub atau status advertising BLE yang dapat dikenali.
- Pembacaan berikutnya tidak menerima output dalam sepuluh detik. Membuka
  serial mungkin memicu reset pada board; belum ada kesimpulan bahwa firmware
  gagal atau berhasil memulai BLE. Isi serial pribadi tidak dicatat.
- Tidak ada flash, instalasi, atau perubahan kabel. Langkah berikutnya adalah
  mengamati boot dengan reset manual terkoordinasi jika pengguna bersedia.

## 2026-12-11 — Identifikasi jalur serial USB

Status: diagnosis berlanjut; reset manual belum dilakukan.

- Pengguna bersedia melakukan reset manual, tetapi monitor serial tertutup
  sebelum siap; karena itu pengguna belum diminta menekan reset.
- COM6 kembali terdeteksi dengan ID USB vendor/product `303A:1001`, yang
  mengarah pada USB bawaan ESP32, bukan bukti jalur USB-to-UART eksternal.
- Konfigurasi build ESP32-S3 yang tercatat memakai default `CDCOnBoot`
  nonaktif; pada konfigurasi itu output aplikasi dapat berada pada UART0.
  Ini adalah kemungkinan penyebab log aplikasi tidak terlihat pada COM6,
  bukan bukti bahwa firmware atau BLE gagal. Firmware aktual belum dipastikan.
- Tidak ada flash atau perubahan kabel oleh asisten. Langkah berikutnya:
  konfirmasi label port USB pada board bersama pengguna dan, bila jelas,
  pertimbangkan jalur USB-to-UART untuk observasi serial.

## 2026-12-11 — Pemeriksaan port UART

Status: belum ada port USB serial UART yang dapat digunakan.

- Pengguna mengonfirmasi adanya label UART/COM dan secara mandiri memindahkan
  kabel USB ke port tersebut; display tetap belum terhubung.
- Setelah perpindahan, COM6 tidak lagi muncul dan Arduino CLI hanya melihat
  port Bluetooth COM3/COM4. Pemeriksaan tidak menemukan perangkat USB WCH;
  penyebabnya belum diketahui dan tidak dapat disimpulkan sebagai kerusakan.
- Ponsel tetap terdeteksi melalui ADB. Belum ada reset manual, flash,
  instalasi driver, pengukuran, atau perubahan kabel lain.
- Pengguna mengonfirmasi LED daya menyala, label port adalah UART, dan tidak
  ada pesan Windows. Pemeriksaan tambahan menemukan CP2102 USB-to-UART
  (VID 10C4, PID EA60) dengan Windows error 28: driver belum terpasang.
  Ini menjelaskan port UART yang belum tersedia, bukan penyebab BLE hilang.
- Dengan persetujuan pengguna, driver Silicon Labs CP210x versi 11.3.0.176
  dipasang dari Microsoft Update Catalog setelah tanda tangan diverifikasi.
  Windows mengenali CP2102 pada COM8 tanpa error.
- Pengguna menekan RESET sekali saat monitor serial siap. Pesan boot aplikasi
  SmartHub dan pernyataan bahwa BLE advertising dimulai teramati. Ini bukan
  verifikasi independen bahwa sinyal benar-benar diterima ponsel.
- Scan aplikasi setelah reset masih tidak menemukan SmartHub-S3. Bluetooth,
  layanan lokasi dan izin scan/connect ponsel masih aktif. Monitor ditutup;
  passkey dan data serial pribadi tidak dicatat.
- Pada percobaan selanjutnya pengguna melaporkan aplikasi menampilkan
  "Connected to SmartHub-S3", tanpa permintaan kode pairing baru. Kode aplikasi
  menandai connected setelah write pemeriksaan keamanan GATT berhasil; ini
  belum membuktikan ACK aplikasi. Bond tersimpan adalah kemungkinan, belum
  diverifikasi. Penyebab scan awal gagal belum diketahui; firmware tidak di-flash.
- Pengguna melaporkan "phone status accepted" pada Transfer/ACK di Diagnostics
  & tools. Handler Android membentuk status tersebut dari ACK yang diterima;
  ini mendukung bahwa satu pertukaran data berhasil.
- Dengan persetujuan pengguna, ESP32 di-reset lagi untuk uji reconnect.
  Setelah sekitar 30 detik, aplikasi belum terhubung kembali otomatis.
  Pencarian manual menemukan perangkat Bluetooth lain tetapi tidak menemukan
  SmartHub. Reconnect belum terverifikasi; penyebab belum diketahui.
- Saat reset berikutnya dimonitor, firmware kembali melaporkan boot dan BLE
  advertising. Scan sesudahnya tidak menemukan perangkat, termasuk setelah
  jeda satu menit.
- Ditemukan potensi bug siklus hidup scan Android: perubahan status scan dapat
  memicu pembersihan efek yang menghentikan scan baru. Kunci efek diubah agar
  pembersihan terjadi saat panel dilepas, bukan saat status scan berubah.
  Build debug dan unit test lulus.
- Dengan persetujuan pengguna, APK perbaikan dipasang dan hash instalasi
  cocok dengan hasil build. Pengguna melaporkan SmartHub-S3 ditemukan,
  terhubung, dan Transfer/ACK menunjukkan "phone status accepted".
- Setelah satu reset ESP32 lagi, pengguna melaporkan berhasil terhubung melalui
  scan manual dan kembali menerima "phone status accepted". Reconnect otomatis
  dan kestabilan jangka panjang belum diverifikasi; hasil ini mendukung tetapi
  tidak membuktikan bahwa bug scan adalah satu-satunya penyebab awal.
- Langkah berikutnya: uji kestabilan BLE dan Wi-Fi dengan persetujuan pengguna.
  Pengujian end-to-end Wi-Fi belum dilakukan.

## 2026-12-11 — Reconnect BLE otomatis

Status: diterapkan dan tiga siklus perangkat berhasil; P0 belum selesai.

- Android mencoba kembali perangkat yang sebelumnya lolos pemeriksaan BLE
  aman, dengan jeda bertahap hingga 30 detik dan timeout 20 detik per
  percobaan. Disconnect manual membatalkan percobaan; status autentikasi gagal
  tidak dianggap sebagai koneksi aman.
- Target reconnect hanya disimpan selama sesi aplikasi; sambungan awal setelah
  aplikasi dimulai ulang masih manual. Perilaku background berkepanjangan
  belum dijamin atau diuji.
- Build debug dan 54 unit test lulus. Dengan persetujuan pengguna APK dipasang;
  hash APK terpasang cocok dengan build lokal. Firmware tidak diubah.
- Pengguna melaporkan sambungan ulang otomatis setelah satu reset ESP32 tanpa
  scan manual, dengan Transfer/ACK "phone status accepted". Setelah Disconnect
  manual dan menunggu sekitar 20 detik, koneksi tetap terputus; pengguna lalu
  berhasil menyambungkan lagi secara manual.
- Pengguna melaporkan dua reset berikutnya juga menghasilkan sambungan otomatis
  dan ACK tanpa scan manual. Waktu pemulihan tiap siklus tidak diukur.
- Uji stabilitas jangka panjang, restart aplikasi/ponsel, dan Wi-Fi end-to-end
  belum dilakukan.

## 2026-12-11 — Pengujian Wi-Fi P0

Status: koneksi ESP32 setelah satu reset teramati; HTTPS ponsel belum teruji.

- Dengan persetujuan pengguna, konfigurasi jaringan uji dikirim melalui BLE.
  Pengguna melaporkan ACK konfigurasi diterima, tetapi status tetap Connecting
  lebih dari dua menit, termasuk setelah BLE disambungkan ulang.
- Setelah reset yang disetujui, serial melaporkan pengaturan tersimpan
  dipulihkan dan layanan HTTPS siap; aplikasi kemudian menampilkan Wi-Fi
  terhubung. Ini satu siklus dan tidak membuktikan akses HTTPS dari ponsel.
- Uji HTTPS dari Android 15 berhenti pada pesan izin jaringan lokal ditolak.
  Aplikasi keliru meminta izin Android 17 pada Android 15. Pemeriksaan kedua
  jalur Wi-Fi diperbaiki agar izin diminta pada OS dan target SDK 37 ke atas.
  Build dan unit test lulus; APK perbaikan belum dipasang atau diuji.
- Kredensial, lokasi, alamat jaringan, dan token tidak dicatat. Enkripsi NVS
  ESP32 belum aktif; jaringan uji dipilih dengan kesadaran keterbatasan ini.
- Berikutnya: minta persetujuan pemasangan APK, uji HTTPS lokal dan pembaruan
  status, lalu ulangi siklus Wi-Fi. Penyebab Connecting awal belum dipastikan.

### Diagnosis status Wi-Fi

- APK dengan perbaikan izin Android 15 dipasang dengan persetujuan pengguna;
  hash cocok dengan build. Build dan 55 unit test Android lulus.
- Status kembali menunjukkan Connecting meskipun sebelumnya ESP32 melaporkan
  HTTPS siap. Saat BLE disambungkan ulang, serial melaporkan kegagalan
  mengemas payload status. Kode firmware menggabungkan sesi Wi-Fi dan lokasi
  ponsel dalam buffer 192 byte, yang dapat terlalu kecil.
- Kapasitas payload dan antrean firmware diperbesar pada kode sumber;
  firmware belum di-flash atau diuji pada perangkat. Perubahan juga mempertahankan
  isi status dan enkripsi sesi, tidak menghapus data lokasi dari protokol.
- HTTPS dari ponsel, pembaruan status setelah perbaikan firmware, dan reboot
  Wi-Fi berulang masih menunggu pengujian.
- Dengan persetujuan pengguna, firmware kapasitas status di-flash dan hash
  flash diverifikasi. Pengguna melaporkan BLE tersambung otomatis, Wi-Fi
  Connected, dan tombol HTTPS muncul.
- Uji HTTPS menghasilkan connection reset. Serial menunjukkan parser
  sertifikat server gagal; konfigurasi panjang PEM tidak menyertakan terminator
  null yang dibutuhkan ESP-TLS. Perbaikan di-flash dengan persetujuan
  pengguna; Arduino CLI melaporkan sukses. Ringkasan hanya menangkap dua
  pesan verifikasi, sehingga verifikasi semua segmen belum dipastikan;
  snapshot upload cocok dengan binary build. BLE dan Wi-Fi kembali terhubung.
- Uji berikutnya mencapai pemeriksaan pin, tetapi sertifikat tidak cocok.
  Firmware semula menghasilkan DER untuk fingerprint dan menghasilkan ulang
  sertifikat PEM; perbaikan menggunakan DER yang sama untuk keduanya. Build
  lulus dan firmware di-flash dengan persetujuan pengguna. Pengguna melaporkan
  status LAN aman berhasil dibaca dan lokasi ponsel terkirim; pin TLS tetap
  aktif.
- Uji alternatif LAN dengan BLE diputus: tombol cek HTTPS menghilang. Android
  membuang sesi LAN saat GATT ditutup. Kode aplikasi diperbaiki agar sesi
  dipertahankan dan status sesi tersimpan dibedakan dari hasil cek LAN.
  Build dan unit test lulus; APK dipasang dengan persetujuan pengguna dan
  hash terpasang cocok. Pengguna melaporkan HTTPS dan sinkronisasi lokasi
  ponsel berhasil saat BLE sengaja diputus.
- Setelah satu reset dengan BLE tetap terputus, pin TLS lama ditolak. Setelah
  BLE disambungkan dan identitas sesi diperbarui, HTTPS berhasil kembali.
  Dua reset berikutnya juga menghasilkan BLE, Wi-Fi dan HTTPS berhasil;
  pengguna memperkirakan pemulihan tiap siklus kurang dari 30 detik.
- Perbaikan pesan Android untuk pin tidak cocok telah dibangun dan diuji;
  pesan menyarankan memperbarui identitas melalui BLE dan memeriksa kejadian
  yang tidak diharapkan. APK dipasang dengan persetujuan pengguna dan hash
  instalasi cocok. Pengguna menguji pesan setelah reset saat BLE terputus,
  lalu melaporkan BLE dan HTTPS berhasil setelah sambungan BLE dipulihkan.
- Build akhir: 58 unit test Android lulus. SHA-256 APK debug
  `86052CF0E54F5588711C52DFE810C1479CD1CFDFEAAF06E09851FAFCBF5507D0`;
  SHA-256 binary firmware
  `E856F1DD86BDFA44B189AA1A7958714BE8E1D081FD6B2F63735D61B02A71BFBE`.
  Snapshot upload cocok dengan binary firmware; ini bukan pembacaan penuh
  flash secara independen.
- Keterbatasan penting: ESP32 membuat identitas TLS baru setiap restart.
  Sesi LAN lama ditolak dengan aman dan tidak dapat dipakai sampai identitas
  baru diperbarui melalui BLE. Konektivitas cloud dan penggunaan jauh setelah
  restart belum terverifikasi.

## 2026-12-12 — Pekerjaan software tanpa perangkat

Status: build dan unit test lulus; pemasangan dan uji perangkat tertunda.

- Android kini menyimpan identitas BLE hanya setelah koneksi aman, menggunakan
  penyimpanan terenkripsi yang sudah tersedia. Saat aplikasi dibuka kembali,
  perangkat tersimpan dicoba lagi dengan backoff, tetapi hanya jika bonding
  masih ada. Disconnect/Cancel reconnect menghapus pilihan tersimpan;
  penghentian siklus hidup aplikasi tidak menghapusnya.
- Koneksi tidak dipasangkan ulang atau dianggap aman secara otomatis jika
  bonding hilang. Izin Bluetooth yang hilang dan kegagalan menyimpan pilihan
  ditampilkan; mekanisme belum menjamin sambungan background atau ketika
  Android menghentikan aplikasi.
- Build debug lulus dan 59 unit test lulus. Tes instrumentasi penyimpanan
  terenkripsi dikompilasi, tetapi tidak dijalankan pada ponsel. APK baru
  SHA-256 `1CA625DC04DD52DF6F5BB8F8C1BBC6828097A96F3CF0D524389448B805753A43`
  belum dipasang; APK sebelumnya dan firmware perangkat tidak diubah.
- Rancangan kandidat identitas TLS persisten, risiko NVS, perubahan IP dan
  prasyarat keamanan dicatat di roadmap. Tidak ada perubahan eFuse, flash
  encryption, jaringan, akun, atau perangkat fisik.
- Saat pengguna kembali: minta persetujuan instalasi APK; pertama hubungkan
  BLE secara manual agar identitas tersimpan, lalu uji buka ulang aplikasi,
  kondisi di luar/dalam jangkauan, izin/bond hilang, dan Disconnect manual.
  Jangan menganggap fitur bekerja pada perangkat sebelum pengujian tersebut.

## 2026-12-12 — Pemulihan izin Bluetooth

Status: perbaikan dibuat dan build lulus; uji perangkat masih tertunda.

- Ditemukan bahwa restore perangkat tersimpan hanya dicoba sekali per sesi:
  jika izin Bluetooth belum diberikan atau hilang selama reconnect, izin yang
  dipulihkan tidak memulai percobaan ulang.
- Android sekarang mengizinkan restore dicoba ulang pada kegagalan izin, saat
  aplikasi kembali aktif atau izin diberikan di menu BLE. Disconnect manual
  tetap membatalkan restore dan menghapus pilihan tersimpan.
- Ditambahkan skenario instrumentasi dengan penyimpanan terisolasi dan izin
  simulasi untuk pemulihan izin serta Disconnect manual. APK instrumentasi
  berhasil dibangun, tetapi tes tersebut **belum dijalankan**.
- Build debug lulus dan 59 unit test lulus, tanpa kegagalan atau skip. SHA-256
  APK debug terbaru
  `9972837DF8BE6FBEA560760C5A302DC52AC76CD8F2AD2EDE5A218AAE74CA71E6`.
  APK ini menggantikan build belum terpasang yang tercatat sebelumnya; tidak
  ada instalasi APK, flash firmware, atau perubahan konfigurasi perangkat.
- Pengujian lanjutan memerlukan persetujuan pemasangan APK dan penggunaan
  ponsel: uji izin dicabut/diberikan kembali, kembali dari pengaturan Android,
  Disconnect/Cancel, buka ulang aplikasi dan pemulihan dalam jangkauan.

## 2026-12-12 — Pemasangan build reconnect untuk uji

Status: APK terpasang dan dibuka; pengujian fungsi BLE belum dilaporkan.

- Setelah pengguna menyetujui pelaksanaan dan mengizinkan USB debugging, APK
  debug `9972837DF8BE6FBEA560760C5A302DC52AC76CD8F2AD2EDE5A218AAE74CA71E6`
  dipasang sebagai pembaruan. Hash APK terpasang cocok dengan build.
- Firmware tidak diubah. APK instrumentasi belum dipasang atau dijalankan.
  Selanjutnya hubungkan BLE aman secara manual untuk menyimpan identitas,
  kemudian uji buka ulang, izin, dan Disconnect dengan pengguna.

## 2026-12-12 — Uji reconnect BLE bersama pengguna

Status: skenario berikut dilaporkan berhasil oleh pengguna pada APK
`9972837DF8BE6FBEA560760C5A302DC52AC76CD8F2AD2EDE5A218AAE74CA71E6`.

- Sambungan BLE aman secara manual berhasil, lalu setelah aplikasi ditutup
  dari daftar aplikasi terbaru dan dibuka kembali, BLE tersambung otomatis.
- Setelah Disconnect manual, aplikasi ditutup dan dibuka kembali; BLE tetap
  terputus sesuai pilihan pengguna.
- Setelah sambungan manual baru, izin perangkat di sekitar dinonaktifkan:
  aplikasi melaporkan izin diperlukan. Izin diaktifkan kembali lewat
  pengaturan Android; setelah kembali ke aplikasi BLE tersambung otomatis.
- Bluetooth ponsel dimatikan lalu dinyalakan kembali; BLE tersambung otomatis.
  Pada percobaan lain Cancel reconnect ditekan ketika Bluetooth mati; setelah
  Bluetooth dinyalakan kembali, BLE tetap terputus.
- Hasil berdasarkan laporan pengguna, tanpa pengukuran waktu presisi. Jarak
  fisik di luar/dalam jangkauan, pairing yang dihapus, dialog izin melalui
  menu BLE, ketahanan jangka panjang, dan tes instrumentasi belum diuji
  pada saat skenario di atas. Tidak ada flash firmware.

## 2026-12-12 — Tes instrumentasi penyimpanan BLE

Status: dua tes instrumentasi lulus pada ponsel.

- Dengan persetujuan pengguna, APK pengujian terpisah dipasang dan kelas
  `RememberedBleStoreTest` dijalankan: hasil `OK (2 tests)`. Tes memeriksa
  simpan/muat/hapus alamat terenkripsi, percobaan ulang setelah izin simulasi
  dipulihkan, dan penghormatan Disconnect; penyimpanan tes terisolasi.
- SmartHub dibuka kembali setelah tes. APK pengujian masih terpasang.
  Tes instrumentasi tidak menggantikan skenario jarak fisik, pairing dihapus,
  dialog izin menu BLE, atau pengukuran ketahanan/waktu di perangkat nyata.

## 2026-12-12 — S1: usia status jaringan dan arah hardware

Status: perubahan Android dibangun dan unit test lulus; belum dipasang.

- Ringkasan Wi-Fi sebelumnya dapat mempertahankan indikator tersambung
  berdasarkan laporan ESP32 atau pemeriksaan HTTPS yang sudah lama. Sekarang
  sumber dan umur laporan ditampilkan; indikator tidak dianggap terkini
  setelah 60 detik tanpa laporan atau pemeriksaan baru. Batas ini konservatif
  untuk tampilan, bukan polling otomatis atau jaminan jaringan masih hidup.
- Jam monoton digunakan untuk menghitung usia; tes mencakup batas 60 detik,
  waktu hilang/masa depan, status gagal, dan sesi yang hanya tersimpan.
  Build aplikasi dan APK instrumentasi berhasil; 61 unit test lulus tanpa
  kegagalan/skip. Instrumentasi belum dijalankan untuk build ini.
- APK debug baru SHA-256
  `7D7A742DD93302A0495D0AC0E490B0F12C9FE0E20EA45387955AECA5A602325B`
  belum dipasang atau diuji pada ponsel. APK terpasang tetap build
  `9972837DF8BE6FBEA560760C5A302DC52AC76CD8F2AD2EDE5A218AAE74CA71E6`.
  Tidak ada flash firmware atau perubahan konfigurasi perangkat.
- [HARDWARE_PLAN.md](./HARDWARE_PLAN.md) diperbarui: pengguna melaporkan
  display redup dan sudah dilepas; penyebab belum diketahui. Extension board
  lebih disukai daripada breadboard; NEO-6M dan SIM800L masih kandidat, belum
  dikonfirmasi dibeli. PCB khusus menunggu desain dan pengujian yang stabil.
- Identitas TLS/token persisten dan penemuan ulang ketika IP berubah masih
  merupakan pekerjaan terbuka; perubahan ini tidak menyelesaikan keduanya.

### Pemasangan build status LAN

Dengan persetujuan pengguna, APK
`7D7A742DD93302A0495D0AC0E490B0F12C9FE0E20EA45387955AECA5A602325B`
dipasang dan hash terpasang cocok. Aplikasi dibuka; uji tampilan dan batas
60 detik masih menunggu hasil pengguna. Firmware tidak diubah.

Pengguna kemudian melaporkan indikator berubah menjadi abu-abu, tetapi teks
umur tidak terlihat. Teks kartu dibatasi satu baris; perbaikan tampilan sedang
dibuat dan perlu dibangun serta diuji ulang.

Perbaikan memungkinkan teks status sampai tiga baris. Build dan 61 unit test
lulus; dengan persetujuan pengguna, APK SHA-256
`B2EA77B27F51BBE216F536FB97FD43992A32BAFA8F6F82363A552962E8881320`
dipasang dan hash terpasang cocok. Pembacaan teks pada ponsel masih perlu
dikonfirmasi; firmware tetap tidak diubah.

Pengguna mengonfirmasi teks `LAN check passed · 1m ago` terlihat dan indikator
berubah abu-abu setelah satu menit. Ini memverifikasi skenario tampilan yang
diuji, bukan ketersediaan jaringan secara terus-menerus.

## 2026-12-12 — S1/S2/S3: pekerjaan lokal saat perangkat tidak tersedia

Status: pekerjaan lokal parsial; gerbang S1, S2, dan S3 belum selesai.

- S1: rancangan identitas TLS persisten, migrasi dan pemulihan atomik serta
  discovery alamat telah dicatat dalam roadmap. Identitas TLS/token LAN masih
  berubah saat restart; alamat hasil discovery bukan identitas tepercaya.
  Belum ada implementasi persistensi yang dinyatakan aman atau perubahan eFuse.
- S2: relay prototipe mewajibkan dua token berbeda dengan format yang
  dibatasi, memvalidasi RSSI/lokasi, hanya menyimpan bidang telemetri yang
  didukung, menolak telemetri invalid dan perintah kendaraan, serta menambahkan
  `Cache-Control: no-store` pada state. Empat unit test, typecheck dan
  integrasi WebSocket lokal dengan token dummy lulus; relay belum dideploy.
  Panjang token tidak menjamin keacakan. Retensi/penghapusan lokasi, rotasi
  dan pencabutan token, pembatasan penyalahgunaan, penyimpanan rahasia dan
  bukti WSS/TLS pada perangkat nyata tetap terbuka.
- S3: rute OSRM tetap tersedia bila POI Overpass gagal atau koridor melewati
  50 km, dengan peringatan tanpa marker POI. Tombol menyebut snapshot rute,
  bukan navigasi berkelanjutan. Lokasi cloud diberi sumber dan waktu pengukuran.
  Semua perubahan ini belum diuji pada ponsel atau layanan nyata.
- Lokasi ponsel yang lebih dari lima menit, bertimestamp masa depan, atau
  timestamp tidak valid tidak dikirim Android ke ESP32 pada build berikutnya.
  Ini tidak menghapus lokasi yang sudah tersimpan di ESP32/relay; ESP32
  masih dapat mengirim ulang lokasi lama ke relay. Firmware baru menandai jika
  sudah setidaknya lima menit sejak lokasi diterima; itu bukan usia pengukuran
  asli, dan pengiriman ulang dapat memperbarui waktu penerimaan. Lokasi ponsel
  bukan GPS kendaraan.
- Build aplikasi dan APK instrumentasi berhasil; 66 unit test Android lulus
  tanpa kegagalan atau skip. SHA-256 APK debug terbaru:
  `53C815B924AA707C82A05AF0D4DD81A85D84597D8A1A3488EC52360772F36D64`.
  APK ini belum dipasang dan instrumentasi build ini belum dijalankan. APK
  yang sebelumnya dipasang tetap
  `B2EA77B27F51BBE216F536FB97FD43992A32BAFA8F6F82363A552962E8881320`.
- Kompilasi firmware ESP32-S3 berhasil tanpa flash. SHA-256 binary uji:
  `CE2942AFF1409E955FD8A6103DF6DD1562DBF595D8A3817ABC28F9D4F79BFB21`.
  Firmware terpasang tetap
  `E856F1DD86BDFA44B189AA1A7958714BE8E1D081FD6B2F63735D61B02A71BFBE`;
  tampilan dan perilaku firmware baru belum diuji pada perangkat.
- Tidak ada flash, deployment, akses akun, atau perubahan konfigurasi perangkat.
  Pengujian ponsel/ESP32 dan keputusan privasi/deployment menunggu pengguna.

## 2026-12-12 — S3: kejelasan lokasi dan cuaca; pengujian ditunda

Status: perubahan kode tersedia, **belum dibangun atau diuji** sesuai arahan
pengguna. S2 dan S3 tetap belum selesai.

- Penanda peta diberi nama lokasi terakhir ponsel; teks di bawah peta
  menyebut sumber, waktu pengukuran, kemungkinan data lama, dan bahwa ini
  bukan GPS kendaraan. Waktu disajikan dalam zona waktu ponsel.
- Ringkasan cloud menyatakan status koneksi ESP32 sebagai laporan relay dan
  membedakan waktu pengukuran lokasi dari waktu penerimaan telemetri.
- Pembaruan cuaca otomatis tidak memakai lokasi bertimestamp masa depan atau
  invalid; tampilan umur lokasi juga tidak menyebut waktu masa depan sebagai
  baru saja. Batas usia otomatis tetap satu jam. Alur cuaca manual tidak diubah.
- Kasus unit untuk batas usia dan waktu masa depan telah disiapkan, tetapi
  tidak dijalankan. Tidak ada build, pemasangan, flash, deployment, atau uji
  perangkat pada langkah ini. Hash APK yang dicatat pada entri sebelumnya
  adalah build sebelum perubahan ini, bukan bukti build untuk kode terbaru.

## 2026-12-12 — S3: cuaca saat BLE tersambung kembali

Status: perubahan kode tersedia, **belum dibangun atau diuji**; pengujian
tetap ditunda sesuai arahan pengguna.

- Android kini mencatat waktu monoton setelah respons cuaca berhasil diterima
  dan tidak mengirim ulang cuaca yang diambil satu jam atau lebih sebelumnya
  ketika BLE tersambung kembali. Jika pengiriman ulang ditolak, status meminta
  pembaruan cuaca. Perilaku baru ini mengikuti batas satu jam yang sudah
  digunakan firmware untuk menandai cuaca lama.
- TFT kini menyebut waktu sejak diterima, bukan menyatakan usia pengamatan
  cuaca. Pengiriman ulang sebelum batas tersebut memulai timer TFT kembali:
  data yang hampir satu jam sejak diterima Android dapat tampil hampir satu
  jam lagi. Waktu pengamatan sumber tidak dikirim dan tetap tidak diketahui.
- Kasus batas pengiriman ulang telah disiapkan namun tidak dijalankan.
  APK dan binary firmware yang hash-nya tercatat sebelumnya berasal dari kode
  sebelum perubahan ini. Tidak ada build, tes, pemasangan, flash, deployment,
  atau akses perangkat. Gerbang S2 dan S3 tetap terbuka.

## 2026-12-12 — Build, tes lokal, dan pemasangan Android

Status: APK baru terpasang; pengujian fungsional pada ponsel belum dilakukan.

- Pengguna mengizinkan build dan tes lokal serta pemasangan APK jika lulus.
  Build aplikasi dan APK instrumentasi berhasil; 67 unit test Android lulus
  tanpa kegagalan atau skip. Empat unit test relay dan typecheck juga lulus.
- APK debug SHA-256
  `2A67F9D4CC2B9175306612D3972145EF783BE6DAA414380934D372EEF49BC8F8`
  dipasang sebagai pembaruan pada ponsel yang dikenal. Hash APK terpasang
  cocok. Data dan fungsi aplikasi belum diperiksa setelah pemasangan.
- APK instrumentasi baru belum dijalankan; relay belum dideploy. Firmware
  terbaru belum dikompilasi ulang atau di-flash. Layar tetap dilepas. S2 dan
  S3 belum melewati gerbang perangkat/layanan nyata.
- Pengguna melaporkan Home terbuka normal serta peta Navigation dan keterangan
  lokasi terakhir ponsel terlihat. Ini belum memverifikasi ketepatan sumber,
  timestamp, perhitungan rute, transfer BLE, atau cuaca.
- Saat uji pencarian, pengguna melaporkan saran muncul tetapi tidak relevan.
  Saran saat ini berasal dari Photon dengan pencarian global tanpa bias lokasi;
  keterbatasan ini dapat menjelaskan hasil jauh, tetapi penyebab hasil spesifik
  belum dipastikan. Perhitungan rute belum dilaporkan berhasil.

## 2026-12-12 — S3: jalur Google untuk pencarian dan snapshot TFT

Status: implementasi prototipe lokal; belum dipasang atau diuji end-to-end.

- Pengguna meminta Places/Routes Google dan garis rute Google pada TFT tanpa
  OSRM. Pengguna menyatakan Google telah mengizinkan penggunaan Routes untuk
  polyline pada TFT kendaraan; dokumen dan syarat izin belum diverifikasi
  dalam proyek. Jangan menganggap pernyataan itu memverifikasi ketentuan lain.
- Pencarian Places dilakukan atas tombol, bukan otomatis tiap ketikan;
  pemilihan meneruskan Place ID ke Routes. Alternatif tanpa memilih saran
  meneruskan alamat yang diketik. Android menampilkan ringkasan dan atribusi
  Google, bukan peta; firmware menampilkan polyline dengan atribusi Google,
  tanpa marker OSM. Sumber OSM lama tetap diterima oleh firmware baru.
- Geometri disederhanakan untuk batas BLE dan hanya snapshot. Tidak ada
  navigasi berkelanjutan, rerouting, posisi motor aktual, atau POI pada jalur
  Google. Pencarian mengirim teks tujuan ke Google; perhitungan mengirim lokasi
  ponsel dan tujuan/Place ID. Key demo tertanam di APK dan kuotanya terbatas.
- Kode tersebut memerlukan build Android dan firmware yang cocok. Firmware
  yang sekarang terpasang tidak menerima sumber Google. Tidak ada perubahan
  layanan, pengaturan akun, instalasi, flash, atau uji Google nyata pada tahap
  ini. Pengujian layar dan verifikasi izin/ketentuan yang berlaku tetap terbuka.
- Build Android dan APK instrumentasi berhasil; 69 unit test lulus tanpa
  kegagalan/skip. APK debug baru SHA-256
  `E967942805956C44BFC43C21F2F13F634E900010A4C09ACEE17C48854C052049`
  belum dipasang. Instrumentasi belum dijalankan untuk build ini.
- Firmware dikompilasi tanpa flash, SHA-256 binary
  `BF7ADED2CB463B0BEE3158778B1D91EB43B45CA864ECEC01D85EFE04FA7EBD15`.
  Pengujian layanan Google, protokol BLE, atribusi dan tampilan fisik belum
  dilakukan; hasil kompilasi bukan bukti fungsi perangkat.
- Setelah pengguna menyetujui pemasangan untuk uji pencarian, APK
  `E967942805956C44BFC43C21F2F13F634E900010A4C09ACEE17C48854C052049`
  dipasang dan hash terpasang cocok. Uji pencarian baru akan dilakukan
  bersama pengguna; tidak ada flash firmware.
- Pengguna melaporkan saran pencarian Google yang relevan muncul, tetapi
  pencarian terasa kaku. Perhitungan rute Google, transfer BLE, dan TFT belum
  diuji. Pencarian saat ini memerlukan tombol untuk membatasi permintaan API.

## 2026-12-12 — S3: pencarian Google otomatis dengan bias lokasi

Status: implementasi lokal; belum dipasang atau diuji pada ponsel.

- Pengguna meminta saran otomatis dan relevansi yang lebih baik, serta
  menyetujui pengiriman lokasi perkiraan ke Google untuk pencarian. Kode
  berikutnya mencari setelah jeda mengetik satu detik; jika lokasi ponsel
  berusia maksimal lima menit dan valid, koordinat dibulatkan dua desimal
  lalu dipakai sebagai bias radius 30 km. Jika lokasi tidak segar, tidak ada
  bias lokasi dari ponsel. Hasil tetap dapat berada di luar radius.
- Pencarian otomatis dapat menggunakan kuota lebih cepat daripada tombol.
  Kasus bias lokasi valid, lama, masa depan dan tidak tersedia disiapkan
  sebagai unit test. Rute tetap snapshot dan firmware belum di-flash.
- Build aplikasi dan instrumentasi berhasil; 70 unit test lulus tanpa gagal
  atau skip. APK debug SHA-256
  `C5D961620476A968E588615C313AD651DA40A0A8F2B9421747F0945F9C3D0CE2`
  dipasang setelah disetujui dan hash terpasang cocok; instrumentasi build
  ini belum dijalankan. Uji pencarian baru menunggu hasil pengguna.
- Pengguna melaporkan saran otomatis muncul dan lebih relevan. Ini belum
  memverifikasi koordinat bias yang dikirim, perhitungan rute, atau TFT.
- Pada APK tersebut pengguna melaporkan jarak, waktu dan instruksi rute Google
  berhasil muncul. Ini adalah uji layanan Google di ponsel, bukan bukti
  transfer BLE atau tampilan TFT.

## 2026-12-12 — Firmware Google untuk uji BLE meja

Status: firmware diperbarui dan upload diverifikasi; ACK rute belum diuji.

- Pengguna mengonfirmasi ESP32 tersambung melalui USB-UART dan layar serta
  kelistrikan motor terlepas. Dengan persetujuan pengguna, komunikasi chip
  ESP32-S3 pada COM8 diperiksa tanpa menulis firmware.
- Setelah persetujuan flash terpisah, firmware SHA-256
  `BF7ADED2CB463B0BEE3158778B1D91EB43B45CA864ECEC01D85EFE04FA7EBD15`
  di-upload dan diverifikasi oleh Arduino CLI. Opsi hapus seluruh flash
  dinonaktifkan; isi NVS tidak sengaja dihapus tetapi belum diperiksa.
- Layar tetap dilepas. Upload terverifikasi bukan bukti boot aplikasi, ACK
  rute, gambar TFT, atau keamanan instalasi kendaraan.
- Pengguna melaporkan BLE kembali Connected dan pengiriman rute Google
  menghasilkan status accepted. Pada firmware ini ACK sukses berarti payload
  lolos validasi dan masuk antrean UI; bukan bukti garis telah tergambar atau
  display bekerja. Uji gambar tetap tertunda karena layar dilepas.

## 2026-12-12 — Penutupan P0 dan audit S1

Status: P0 lulus untuk baseline meja yang tercatat; implementasi identitas TLS
persisten belum aman untuk diterapkan dengan konfigurasi saat ini. TFT tidak
tersedia dan tidak diuji.

- ADB mengonfirmasi paket `com.pyanrubbel.smarthub` terpasang pada CPH2565,
  `versionCode=1`, `versionName=1.0`. APK debug lokal yang dipasang memiliki
  SHA-256 `A72DA7110478314762E2BED96A3F37C1ECD7B5C2EE1D5DE5B602F0FA046A6DAA`.
- Build `assembleDebug`, `testDebugUnitTest`, dan `connectedDebugAndroidTest`
  lulus. Pemeriksaan visual terbatas melalui mirroring menampilkan Home,
  Navigation, dan Spotify; ini bukan click-through semua kontrol.
- Bukti P0 terdahulu: tiga reset memulihkan BLE/Wi-Fi/HTTPS dalam estimasi
  kurang dari 30 detik; status LAN berubah abu-abu setelah satu menit. Firmware
  terakhir yang tercatat di-flash memiliki SHA-256
  `BF7ADED2CB463B0BEE3158778B1D91EB43B45CA864ECEC01D85EFE04FA7EBD15`.
  Pengguna melaporkan ACK rute Google diterima, tetapi ACK hanya membuktikan
  payload masuk antrean UI.
- Audit kode menemukan `createLocalTlsIdentity()` membuat kunci PSA
  ber-lifetime volatile, sertifikat, fingerprint, dan token acak baru saat
  layanan HTTPS lokal dimulai. Android menyimpan sesi terenkripsi dengan
  Android Keystore, sedangkan firmware tidak mempertahankan identitas itu.
- Konfigurasi build ESP32 yang tersedia menyatakan NVS encryption, flash
  encryption, secure boot, dan secure-element driver tidak aktif. Karena itu,
  persistensi kunci/token di NVS biasa tidak aman. Backend kunci terlindungi
  dan proses provisioning belum dipilih atau diverifikasi. Tidak ada flash
  firmware, perubahan eFuse, deployment, atau uji TFT pada tahap ini.
- Build firmware berasal dari Arduino-ESP32 4.0.0 dengan `default_16MB`;
  tabel partisi hasil build tidak memiliki `nvs_keys`, dan folder sketch tidak
  memiliki konfigurasi Kconfig/partisi khusus. Perubahan Kconfig perlu jalur
  build ESP-IDF; hanya menambah tabel partisi tidak akan mengaktifkan enkripsi.
- Pada saat audit P0, persiapan S1 baru dicatat sebagai target ESP-IDF terpisah
  dengan Arduino sebagai komponen. `arduino-cli`, `idf.py`, CMake, dan esptool
  tidak tersedia di PATH sesi audit itu, jadi target belum dibuat atau
  dikompilasi. Tidak ada perubahan firmware atau partisi pada perangkat.
- Berikutnya: pilih dan verifikasi backend kunci terlindungi serta rencana
  provisioning sebelum mengimplementasikan persistensi S1. Pemulihan TLS
  melalui BLE tetap menjadi perilaku saat ini sampai rancangan tersebut siap.

## 2026-12-12 — Build secure ESP-IDF terpisah

Status: build firmware terisolasi lulus. Tidak ada flash perangkat, perubahan
eFuse, atau validasi hardware; TFT belum tersedia.

- Target di `SmartHub_TFT_BLE/idf_secure` dibangun dengan ESP-IDF 6.1.1,
  Arduino-ESP32 4.0.0, Secure Boot v2, NVS encryption, dan flash encryption
  mode development. Effective config memakai flash 16 MB, QIO/80 MHz, PSRAM
  OPI, Bluetooth NimBLE, serta partisi khusus dengan `nvs_keys` terenkripsi.
- Build Windows sempat menemui batas panjang command line. Target kini
  memakai kompilasi selektif Arduino, firmware di komponen `app` dengan
  dependensi eksplisit, dan Ninja response files. Build berakhir dengan
  `Project build complete`; bootloader dan aplikasi bertanda tangan berhasil
  dibuat, dan pemeriksaan ukuran partisi lulus.
- SHA-256 aplikasi signed:
  `05B2738EA88CD8B47E17A5CFB7972D584202FDDCAA5DAC6EA7F45F69378369DB`.
  Bootloader signed:
  `B4834168D9D0972CD631AFD5C674B1A828F1698623768F61211790EBEDFAFCAF`.
  Tabel partisi:
  `9FA42FB60620A35225D4266B4C602194A045197906BB3040468FD415C72252B3`.
- Build menampilkan warning dependency/kompatibilitas PSK mbedTLS, pin touch
  TFT yang belum ditetapkan, API ArduinoJson deprecated, dan initializer
  ESP-IDF. Semua warning tersebut tidak menghentikan build; belum ada
  perubahan untuk menyamarkannya.
- Tidak ada perintah `flash` atau eFuse yang dijalankan. Build ini tidak
  membuktikan Secure Boot/enkripsi aktif pada perangkat, tidak menguji layar
  TFT, dan tidak mengimplementasikan persistensi identitas TLS atau
  provisioning S1.
- Berikutnya: rancang serta verifikasi backend kunci dan alur provisioning/
  pemulihan; tinjau migrasi partisi sebelum tindakan hardware. Validasi TFT
  menunggu layar tersedia.

## 2026-12-12 — H0: Identifikasi panel TFT dari foto dan spesifikasi

Status: panel tersedia menurut pengguna dan teridentifikasi awal sebagai
ILI9488 SPI; belum diberi daya atau diuji.

- Pengguna memberikan spesifikasi panel 3,5 inci, resolusi 480 x 320,
  ILI9488, antarmuka 4-wire SPI, dan touch resistif. Foto belakang tampak
  bertanda `3.5 TFT SPI 480X320 V1.0`, selaras dengan spesifikasi tersebut.
- Ini cocok dengan antarmuka yang dipakai konfigurasi firmware saat ini.
  Namun pinout lengkap, tegangan suplai dan logika, serta kontroler/pin touch
  belum diverifikasi. Spesifikasi listing bukan bukti batas listrik modul.
- Pemetaan sinyal pada konfigurasi firmware: TFT MOSI GPIO 11, MISO GPIO 13,
  SCLK GPIO 12, CS GPIO 10, DC GPIO 9, RST GPIO 14; touch terpisah memakai
  MOSI GPIO 16, MISO GPIO 17, SCLK GPIO 18, CS GPIO 15. Ini pemetaan software,
  belum menjadi bukti sambungan fisik. Diagnostik dan kalibrasi touch saat ini
  nonaktif; pin IRQ dan header microSD tidak digunakan oleh jalur uji ini.
- Belum dipastikan apakah panel ini unit yang sama dengan layar yang pernah
  dilaporkan redup. Hasil uji lama tidak dianggap berlaku untuk kondisi panel
  ini.
- Tidak ada pengujian daya, sambungan perangkat, build, flash, deployment,
  atau perubahan eFuse pada tahap ini. Ketersediaan multimeter terakhir
  tercatat belum ada pada 11 Desember dan perlu dikonfirmasi ulang.
- Berikutnya: cocokkan label pin panel dan dokumentasi tegangan, pastikan alat
  uji memadai, lalu lakukan uji tampilan dasar di meja tanpa sambungan motor.
  Uji touch dilakukan setelah gambar dasar stabil dan kontrolernya dipastikan.

## 2026-12-12 — H1: Uji dasar TFT MSP3520

Status: uji tampilan dasar berhasil menurut laporan pengguna.

- Modul dikenali sebagai MSP3520 dengan panel ILI9488 SPI 480 x 320. Pin
  header dicocokkan berdasarkan label papan dan manual; suplai VCC yang
  digunakan saat pengujian belum dicatat.
- Serial Monitor pada 115200 baud menampilkan boot SmartHub, `Initializing
  TFT`, dan `TFT UI draw commands sent`. Pengguna melaporkan layar menyala
  serta pengujian halaman `1`/`2`/`3` dan data demo `D` berhasil.
- Satu rute uji dikirim dari aplikasi Android melalui BLE. Serial ESP32
  menerima `RX type=1` sepanjang 421 byte; pengguna mengonfirmasi rute tampil
  di TFT. Serial juga menunjukkan pesan cuaca (`type=5`) dan lokasi ponsel
  (`type=7`). Isi rute/koordinat tidak dicatat.
- Ini memverifikasi satu alur snapshot Android → BLE → ESP32 → TFT, bukan
  navigasi berkelanjutan, cloud, atau ketahanan jangka panjang. MicroSD dan
  pengukuran arus belum diuji.
- Uji touch lima titik dilakukan dengan firmware kalibrasi sementara. Pembacaan
  mentah X/Y mengikuti perpindahan target dan seluruh lima titik tercatat:
  `(35,35)→(3544,3373)`, `(445,35)→(378,3274)`,
  `(240,160)→(1942,1848)`, `(35,285)→(3557,425)`, dan
  `(445,285)→(350,329)`. Ini membuktikan respons touch pada uji tersebut,
  bukan kalibrasi yang tersimpan atau interaksi UI yang siap dipakai.
- Setelah persetujuan pengguna, `TOUCH_CALIBRATION_ENABLED` dikembalikan ke
  `false`; firmware normal berhasil dibangun dan di-flash ke COM8 dengan hash
  terverifikasi. Serial boot kembali menampilkan `Initializing TFT` dan
  `TFT UI draw commands sent`; tampilan fisik setelah pemulihan belum
  dikonfirmasi ulang.
- Langkah berikutnya bila touch akan dipakai: tentukan serta validasi pemetaan
  kalibrasi dan implementasikan interaksi UI secara terpisah. Uji arus,
  microSD, dan ketahanan jangka panjang tetap belum dilakukan.

## 2026-12-12 — H1: Pemetaan touch dan navigasi swipe

Status: swipe halaman berhasil diuji pada firmware yang berjalan di ESP32.

- Pemetaan koordinat linear dari lima titik kalibrasi diterapkan sebagai
  konstanta firmware. Pemeriksaan host terhadap kelima titik menghasilkan
  selisih maksimum 5 piksel. Nilai ini khusus hasil uji panel tersebut, bukan
  kalibrasi yang tersimpan di NVS.
- Swipe kiri berpindah Navigasi → Status → Media; swipe kanan kembali ke
  halaman sebelumnya. Serial Monitor mencatat urutan `TOUCH_PAGE 1, 2, 3, 2,
  1`, dan pengguna melaporkan uji berhasil.
- Firmware berhasil dibangun dan di-flash ke COM8; hash flash terverifikasi.
  Boot serial menampilkan `Touch input ready` dan `TFT UI draw commands sent`.
- Gesture membutuhkan perpindahan horizontal minimal 60 piksel, tiga sampel
  pelepasan, serta jeda 300 ms antarperpindahan. Halaman tidak berputar dari
  ujung ke ujung. Pengujian ini hanya mencakup navigasi halaman, bukan
  penggunaan saat berkendara, pengukuran daya, atau ketahanan jangka panjang.

## 2026-12-12 — S1: Tinjauan identitas TLS lokal

Status: jalur identitas persisten pada target secure telah diimplementasikan
dan berhasil di-build; persistensi runtime dan pemulihan di board belum diuji.

- Firmware Arduino normal tetap membuat kunci ECDSA P-256 ber-lifetime
  volatile, mengekspor private key ke PEM di RAM untuk konfigurasi server
  HTTPS, lalu menghapus buffer PEM setelah server dimulai. Fingerprint
  sertifikat dan token API baru dibuat saat identitas dibuat; keduanya belum
  disimpan di jalur tersebut.
- Header HTTPS server terpasang menyediakan `server_key` dengan
  `ESP_KEY_SOURCE_PSA` dan PSA key ID. Ini membuka jalur penggunaan key tanpa
  mengekspor private PEM. Source ESP-IDF 6.1.1 mengonfirmasi backend PSA ITS
  default menggunakan namespace NVS `psa_its`; Arduino menginisialisasi NVS
  default, sedangkan target secure mengaktifkan NVS encryption dan menyediakan
  `nvs_keys`.
- Hanya target `idf_secure` menggunakan kunci ECDSA PSA persisten non-ekspor,
  kunci HMAC persisten terpisah untuk token stabil, dan sertifikat publik di
  record NVS berversi. Provisioning memiliki state yang dapat dilanjutkan
  setelah mati daya; record rusak atau key hilang saat state ready gagal
  secara tertutup. NVS yang sepenuhnya terhapus memulai identitas baru dan
  mencatat bahwa pin ponsel perlu diperbarui melalui BLE berpasangan.
- Build Arduino normal lulus: 1.409.412 byte program dan 55.472 byte RAM
  global. Build ESP-IDF secure lulus dan menghasilkan image bertanda tangan
  Secure Boot v2; perubahan ini belum di-flash. Peringatan build yang tampil
  berasal dari TFT_eSPI dan API ArduinoJson/volatile yang sudah ada.
- Belum ada uji power-cycle, handshake HTTPS dengan key PSA persisten, atau
  pemulihan NVS pada board. Arduino core dapat menghapus partisi NVS default
  pada kondisi `ESP_ERR_NVS_NO_FREE_PAGES` atau `ESP_ERR_NVS_NEW_VERSION_FOUND`.
  Jangan flash target secure atau mengubah eFuse sebelum rencana migrasi dan
  recovery ditinjau serta disetujui secara terpisah.

## 2026-12-12 — S1: Validasi kebijakan recovery saat build

- Kebijakan record/key identitas dipisah menjadi evaluator state kecil yang
  dipakai jalur secure dan diperiksa dengan `static_assert` saat build.
  Kasus yang dicakup: NVS identitas terhapus, key orphan, provisioning terputus
  sebelum atau sesudah pembuatan key, record rusak, metadata provisioning
  inkonsisten, key READY hilang, dan atribut key yang tidak cocok.
- Pembacaan record secure memakai NVS API langsung agar `ESP_ERR_NVS_NOT_FOUND`
  dibedakan dari error NVS lain. Error baca/tulis/commit sekarang menghentikan
  pembuatan identitas.
- Build ESP-IDF secure lulus setelah perubahan. Build menghasilkan image
  bertanda tangan, tetapi tidak ada perintah flash, perubahan eFuse, atau
  pengujian perangkat.
- Tes JVM Android `LocalWifiConfigTest` lulus (12 tes), mencakup validasi sesi
  LAN ter-pin dan pembedaan error mismatch pin dari error koneksi biasa. Tes ini
  tidak menjalankan handshake HTTPS atau membuktikan perilaku pada perangkat.
- Masih belum teruji: reboot/persistensi nyata, handshake HTTPS dengan PSA key,
  dan kehilangan daya di setiap batas tulis NVS. S1 tetap belum lulus sampai
  jalur pemulihan ditinjau dan persetujuan terpisah untuk perubahan pada board
  utama/eFuse tersedia.

## 2026-12-12 — S1: Paket recovery offline

- Pengguna menetapkan tidak ada board uji; hanya board utama tersedia dan
  recovery sebelumnya belum disiapkan. Tidak ada flash atau perubahan eFuse.
- Pemeriksaan konfigurasi menemukan Secure Boot v2, flash encryption
  Development mode, UART ROM Download mode tetap aktif, dan app rollback tidak
  aktif. Development mode memungkinkan jalur UART untuk pemulihan, tetapi
  melemahkan perlindungan terhadap pembacaan fisik flash. Ini belum diuji pada
  perangkat.
- Paket build-only dibuat di
  [`idf_secure/recovery_bundle`](./SmartHub_TFT_BLE/idf_secure/recovery_bundle/RECOVERY_README.md):
  bootloader bertanda tangan, tabel partisi secure, app secure, OTA data awal,
  konfigurasi build, dan checksum. Signing key privat dan data NVS tidak
  disalin. Hash seluruh berkas cocok dan arsip
  [`SmartHub_S1_Recovery_Bundle.zip`](./SmartHub_TFT_BLE/idf_secure/SmartHub_S1_Recovery_Bundle.zip)
  dibuat.
- Runbook mencatat alur calon pemulihan UART, reset NVS dan reprovision BLE,
  tetapi sengaja tidak menyertakan perintah flash/erase; langkah itu belum
  diuji dan dapat merusak data atau mengubah keadaan keamanan perangkat.
- Setelah Secure Boot aktif, firmware Arduino lama tidak dapat dipakai sebagai
  rollback karena tidak ditandatangani dengan kunci secure yang sama. Paket ini
  juga belum menjadi image recovery yang terbukti; slot OTA kedua kosong.
  Kehilangan NVS mengharuskan provisioning ulang Wi-Fi dan identitas TLS serta
  pembaruan pin ponsel melalui BLE.
- Jalur serial dan pemulihan NVS belum pernah diuji. S1 tetap tertahan sampai
  prosedur ditinjau dan pengguna memberikan persetujuan terpisah sebelum
  perubahan pada board utama atau eFuse.

## 2026-12-12 — S1 di-hold; S3 dipilih berikutnya

- Pengguna menerima penilaian bahwa Secure Boot, flash/NVS encryption, dan
  identitas TLS PSA persisten terlalu kompleks untuk kebutuhan prototipe saat
  ini. Tidak ada board uji; target secure dan paket recovery dipertahankan
  sebagai arsip build. Tidak ada flash atau perubahan eFuse.
- Baseline Arduino tetap menjadi jalur prototipe. Identitas TLS-nya bersifat
  sementara dan dapat berubah setelah restart; pembaruan identitas/pin tetap
  melalui BLE berpasangan. Keadaan ini tidak boleh diklaim melindungi data
  terhadap pembacaan flash fisik.
- Dokumen yang diselaraskan: ROADMAP, ringkasan README, TUTORIAL,
  HARDWARE_PLAN, panduan target secure, dan dokumentasi relay. H1 tampilan,
  rute BLE, pemetaan touch dan swipe dicatat sebagai lulus uji meja; tegangan
  VCC, konsumsi daya, dan penggunaan kendaraan tetap belum diuji.
- Tahap berikutnya dipilih: **S3, kualitas dan verifikasi fitur Android yang
  sudah ada**, dimulai dengan build/unit test dan pemeriksaan alur BLE,
  sesi Wi-Fi/HTTPS baca-saja, status stale/offline, serta pencarian dan
  snapshot rute Google. Fokusnya reliabilitas, bukan penambahan fitur cloud
  atau kontrol kendaraan.
- S3 dapat dimulai software-only pada baseline; uji perangkat, instalasi, atau
  flash tetap mengikuti gerbang persetujuan. S2 cloud tetap tertahan, dan H0/H2
  menunggu alat ukur yang sesuai.

## 2026-12-12 — H2: Bacaan awal tegangan display

- Pengguna menyatakan multimeter DT830D tersedia dan mengklarifikasi bahwa
  bacaan `4.67` diambil antara pin 5V dan GND pada ESP32, bukan pada TFT.
- Pengguna menyatakan TFT saat ini memakai 3.3V untuk VCC dan LED. Tegangan
  VCC-GND TFT dilaporkan 3.25 V pada konfigurasi tersebut.
- Dengan TFT tetap menyala, pengguna melaporkan 3.28 V antara pin 3V3-GND
  ESP32. Selisih terhadap bacaan VCC-GND TFT adalah 0.03 V.
- Modul MSP3520 ILI9488 SPI memiliki rentang VCC 3.3–5 V menurut manual yang
  dirujuk. Bacaan 3.25 V dekat dengan nominal 3.3 V tetapi sedikit di bawah
  batas bawah tertulis. Kedua bacaan belum mengukur arus atau menilai kelayakan
  penggunaan kendaraan; akurasi meter dan kondisi operasi juga perlu
  diperhitungkan.
- Sebelum pengukuran arus, pastikan jack, sekring, dan prosedur pengukuran seri
  sesuai dengan multimeter aktual; jangan mengukur arus dengan probe dipasang
  paralel pada suplai.
- Foto unit dan manual DT830D yang dikirim pengguna menunjukkan rentang 200mA
  dilindungi sekring 0.2A/250V, sedangkan rentang 10A tidak bersekring.
  Pengukuran arus belum dilakukan; jangan gunakan rentang 10A untuk rangkaian
  ESP32/TFT ini.

## 2026-12-12 — S3: Build dan tes unit Android awal

- `:app:testDebugUnitTest` dan `:app:assembleDebug` berhasil dijalankan dari
  `SmartHub_Apps` menggunakan Java runtime bawaan Android Studio.
- Ini hanya memverifikasi build debug dan tes unit lokal. BLE, Wi-Fi/HTTPS,
  status stale/offline, pencarian/snapshot rute, dan perilaku UI pada perangkat
  belum diverifikasi pada langkah build ini.
- Tidak ada perubahan kode atau flash perangkat. Setelah persetujuan pengguna,
  `:app:installDebug` memasang APK pada CPH2565.
- Pemeriksaan tes menunjukkan `BleReconnectBackoffTest` memeriksa jadwal
  2/4/8/16/30 detik dan reset setelah koneksi berhasil; callback GATT dan
  timeout Android bukan bagian dari tes unit tersebut.
- `LocalWifiConfigTest` mencakup freshness status LAN, invalidasi verifikasi
  setelah BLE putus, validasi sesi/pin, kredensial, dan parsing status.
  `LocalWifiApi` menerapkan certificate pinning, bearer token, redirect mati,
  serta timeout 4 detik; handshake HTTPS sungguhan belum diuji oleh tes lokal.
- `GoogleRoutesApiTest` mencakup parsing saran tempat/rute, lokasi bias yang
  masih segar, rute kosong, polyline hilang, dan payload TFT. Request Google
  langsung serta alur rute pada perangkat belum diuji.
- Pemeriksaan kode menemukan koneksi BLE dapat memicu sinkronisasi lokasi
  terbaru ke ESP32. Aksi cek status lokal menjalankan GET lalu dapat mengirim
  lokasi melalui POST `/v1/location`.
- Dengan izin pengguna untuk pengiriman lokasi hanya ke ESP32 lokal, satu
  pemeriksaan pada aplikasi menampilkan `LAN check passed`. Ini membuktikan
  permintaan status lokal berhasil; konfirmasi POST lokasi tidak dicatat secara
  terpisah. Tidak ada Google API atau cloud yang digunakan.
- Setelah pengguna menekan RESET/EN ESP32 satu kali, aplikasi kembali
  menampilkan SmartHub terhubung dan laporan Wi-Fi ESP32 baru (34 detik saat
  layar diamati). Satu reconnect teramati; durasi pulih yang tepat dan
  pengulangan siklus belum diuji.
- Setelah beberapa menit tanpa laporan Wi-Fi baru, aplikasi tetap menunjukkan
  BLE terhubung, tetapi kartu Wi-Fi berubah tidak aktif dan menampilkan laporan
  berumur 4 menit. Ini memverifikasi tampilan stale saat data ESP32 tidak
  diperbarui; uji kegagalan/offline aktif belum dilakukan.
- Uji ini tidak mengubah firmware/eFuse. Alur pencarian/rute Google dan
  status offline aktif belum diuji. Tidak ada Google API atau cloud yang
  dipanggil karena memerlukan data/permintaan eksternal.

## 2026-12-13 — S3: Uji LAN saat Wi-Fi ponsel mati

- Setelah Wi-Fi ponsel dipulihkan ke jaringan yang sama, pengguna melaporkan
  hasil `secure LAN`; teks lengkap, RSSI, dan uptime tidak dicatat.
- Saat Wi-Fi ponsel dimatikan, pengguna menjalankan pemeriksaan LAN dan
  menerima: `Could not read local network status: Failed to connect to
  [alamat lokal]:443 ... after 4000ms`. Alamat jaringan tidak disimpan.
- Hasil sesuai kondisi uji: ponsel tidak dapat menjangkau HTTPS lokal melalui
  jaringan tersebut ketika Wi-Fi mati. Ini tidak menunjukkan bahwa ESP32 atau
  BLE gagal. Karena GET status gagal, alur aplikasi tidak melanjutkan POST
  lokasi pada percobaan tersebut.
- Pengguna menyatakan tes diulang, tetapi hasil ulangan belum dilaporkan.
  Jangan menganggap hasil ulangan sama tanpa konfirmasi.
- Tidak ada Google API, cloud, flash firmware, atau perubahan eFuse dalam uji
  ini.

## 2026-12-13 — S3: Rendering rute Google pada TFT

- Dengan TFT terhubung untuk uji meja, pengguna mengirim rute Google yang
  sebelumnya sudah dihitung melalui BLE dari aplikasi Android.
- Pengguna mengonfirmasi ESP32 menerima/menegaskan transfer, tulisan
  `RUTE GOOGLE` dan garis rute terlihat pada TFT. Ini memverifikasi alur
  end-to-end untuk snapshot rute: payload rute yang sudah ada, transfer BLE,
  penerimaan ESP32, dan rendering TFT.
- Tidak ada permintaan rute Google baru pada langkah pengiriman ini. Hasil
  hanya memvalidasi snapshot statis pada pengujian meja, bukan navigasi
  berkelanjutan, rerouting, posisi kendaraan aktual, atau penggunaan saat
  berkendara. Tidak ada flash firmware atau perubahan eFuse pada uji ini.

## 2026-12-13 — H1: UI TFT landscape dan portrait

Status: implementasi UI dan build firmware lulus. Rotasi dan touch portrait
belum diuji pada panel fisik.

- Sketch aktif memakai tampilan grafit dengan amber untuk fokus navigasi,
  teal untuk geometri rute, serta warna status untuk keadaan nyata. Detail
  desain tercatat di [TFT_DESIGN.md](./TFT_DESIGN.md); desain Android tetap
  terpisah di [DESIGN.md](./DESIGN.md).
- Layout Navigasi, Status, dan Media menyesuaikan dimensi layar. Kartu Status
  tersusun vertikal dalam portrait dan dua kolom dalam landscape. Nilai demo
  diberi label agar tidak terbaca sebagai data langsung.
- Footer menyediakan kontrol orientasi. Firmware membaca dan menyimpan pilihan
  rotasi pada namespace NVS `smarthub_ui`. Pemetaan touch portrait diturunkan
  dari kalibrasi landscape yang ada; swipe vertikal berpindah halaman. Target
  kalibrasi mengikuti dimensi layar.
- Build Arduino CLI untuk
  `esp32:esp32:esp32s3:FlashSize=16M,PSRAM=opi` dengan partisi `default_16MB`
  berhasil. Image memakai 1.413.076 dari 6.553.600 byte ruang aplikasi (21%)
  dan 55.472 byte RAM global (16%).
- Firmware tidak di-flash. Rotasi, touch portrait, tampilan fisik, dan
  persistensi pilihan setelah reboot masih memerlukan uji hardware terpisah.
  Protokol BLE dan wiring display/touch tidak diubah.

## 2026-12-13 — H1: Upload UI TFT ke ESP32

Status: upload firmware normal dan verifikasi binari berhasil; hasil visual
dan touch belum dikonfirmasi.

- Arduino CLI mendeteksi ESP32-S3 pada COM8. Identifikasi upload melaporkan
  ESP32-S3 QFN56 revisi 0.2 dengan PSRAM 8 MB.
- Firmware normal untuk `esp32:esp32:esp32s3:FlashSize=16M,PSRAM=opi` dan
  partisi `default_16MB` berhasil diunggah. Verifikasi hash bootloader, tabel
  partisi, dan aplikasi lulus.
- Upload melakukan reset melalui RTS. Tidak ada perubahan eFuse atau wiring.
- Belum ada konfirmasi bahwa layar menampilkan UI baru, tombol rotasi dan
  swipe portrait bekerja, atau pilihan rotasi bertahan setelah reboot.

## 2026-12-13 — H1: Verifikasi UI TFT pada panel

Status: pengguna mengonfirmasi fungsi UI portrait/landscape pada uji meja.

- Setelah upload terverifikasi, pengguna melaporkan UI baru tampil normal.
- Tombol orientasi berpindah antara portrait dan landscape; swipe atas/bawah
  berpindah halaman dalam portrait.
- Pengguna merestart ESP32 dan mengonfirmasi orientasi yang dipilih tetap
  tersimpan.
- Uji ini tidak mencakup operasi jangka panjang atau penggunaan kendaraan.
  Tidak ada perubahan eFuse atau wiring.

## 2026-12-13 — H1: Memperlebar kontrol kembali ke lanskap

Status: firmware berhasil dibangun dan di-flash; uji sentuh fisik setelah
perubahan ini masih menunggu konfirmasi pengguna.

- Pengguna melaporkan layar masih terjebak di portrait. Hit target sebelumnya
  hanya mencakup tombol di sisi kanan footer.
- Di portrait, seluruh footer kini menjadi hit target untuk kembali ke
  landscape. Label tombol menampilkan `TAP FOOTER`; swipe halaman tetap
  dibedakan dari tap berdasarkan jarak gerak.
- Build Arduino CLI berhasil: 1.413.420 byte flash dan 55.472 byte RAM global.
  Flash ke ESP32-S3 COM8 selesai dengan hash image terverifikasi.
- Belum dapat menyatakan masalah selesai sebelum tombol diuji langsung pada
  panel setelah upload ini.

## 2026-12-13 — H1: Menyelaraskan hitbox tombol orientasi

Status: firmware berhasil dibangun dan di-flash; uji sentuh fisik setelah
perubahan ini masih menunggu konfirmasi pengguna.

- Pengguna melaporkan posisi tombol terlihat dan hitbox tidak sesuai. Penyebab
  pada perubahan sebelumnya: seluruh footer portrait menjadi hitbox, sedangkan
  tombol visual tetap berada di sisi kanan.
- Hitbox sekarang memakai persegi yang sama dengan tombol visual pada kedua
  orientasi. Label `TAP FOOTER` dikembalikan menjadi `ORIENTATION`.
- Build Arduino CLI berhasil: 1.413.368 byte flash dan 55.472 byte RAM global.
  Flash ke ESP32-S3 COM8 selesai dengan hash image terverifikasi.
- Hasil tap pada tombol setelah upload ini belum dikonfirmasi.

## 2026-12-13 — H1: Memperbaiki transformasi touch portrait

Status: transformasi koordinat diuji pada titik batas, firmware berhasil
dibangun dan di-flash; pengguna mengonfirmasi tombol kembali ke landscape dan
arah swipe portrait berfungsi.

- Pengguna melaporkan hitbox tombol bawah terdeteksi di menu atas. Penyebabnya
  transformasi dari landscape ke portrait membalik arah sumbu yang salah.
- Pemetaan portrait mengikuti invers rotasi ILI9488: `x = landscapeHeight - 1
  - landscapeY`, `y = landscapeX`. Hitbox dan gambar tombol tetap memakai
  persegi yang sama.
- Pemeriksaan koordinat untuk empat sudut layar dan pusat tombol footer lulus.
  Build Arduino CLI berhasil: 1.413.368 byte flash dan 55.472 byte RAM global.
- Flash ke ESP32-S3 COM8 selesai dengan hash image terverifikasi. Hasil sentuh
  fisik: pengguna mengonfirmasi tombol orientasi mengembalikan layar dari
  portrait ke landscape; swipe ke atas berpindah Navigation ke Status dan
  swipe ke bawah kembali ke Navigation.

## 2026-12-13 — Rencana arsitektur MapTiles TFT

Status: proposal arsitektur saja; belum ada kode, unduhan tile, atau perubahan
hardware.

- Android memakai MapLibre Native Android 13.8.0 dengan style OpenFreeMap
  Liberty. MapLibre menyediakan offline region berbatas geografis dan rentang
  zoom; pengelolaan offline belum diimplementasikan pada aplikasi.
- Rekomendasi tahap awal: Android tetap menjadi pemilik renderer dan cache
  peta. Render latar peta 480 x 320 sebagai JPEG dari MapLibre, lalu kirim
  frame saat kamera/rute berubah melalui HTTPS Wi-Fi lokal. Firmware saat ini
  hanya menyediakan endpoint `/v1/status` dan `/v1/location`, jadi frame peta
  memerlukan endpoint terautentikasi baru.
- BLE tetap membawa rute vektor, instruksi belok, POI, dan status. Firmware
  membatasi rute hingga 64 titik dan 4 POI. JPEG tidak dikirim lewat BLE.
  TFT menampilkan frame sebagai latar, lalu mempertahankan overlay vektor dan
  panel navigasi yang sudah ada. Saat frame tidak tersedia, rute vektor tetap
  tampil.
- MapLibre menangani tile vektor, style, dan label di Android; TFT hanya perlu
  decode frame raster. Offline region pada Android belum terbukti dapat
  digunakan oleh MapSnapshotter, sehingga itu menjadi uji awal. Atribusi peta
  harus tetap terlihat.
- Ketentuan OpenFreeMap saat ini membatasi tiap unduhan offline yang dimulai
  pengguna hingga 3.000 tile dan 50 MB, maksimum 4 request paralel, serta
  User-Agent yang mengidentifikasi aplikasi. Unduhan lebih besar perlu
  persetujuan penyedia atau sumber lain.
- microSD belum dipilih atau divalidasi. Jalur frame melalui Wi-Fi tidak
  memerlukannya untuk tahap awal. Peta mandiri pada ESP32 akan membutuhkan
  keputusan terpisah tentang storage, format raster, pin, dan tegangan.
- Gerbang berikutnya yang direkomendasikan: uji MapSnapshotter terhadap area
  offline yang tersimpan di Android, lalu ukur transfer satu frame JPEG lewat
  sesi Wi-Fi lokal yang ada sebelum implementasi endpoint peta.

### Rencana kerja yang direkomendasikan

1. **Uji kelayakan Android:** simpan area kecil sebagai offline region, render
   viewport 480 x 320 dari cache tanpa internet, dan pastikan atribusi tetap
   terbaca. Pastikan juga snapshot API yang dipilih benar-benar memakai cache
   offline MapLibre.
2. **Uji jalur Wi-Fi:** kirim satu frame JPEG melalui sesi HTTPS lokal yang
   sudah ada. Ukur latensi, ukuran frame, dan perilaku saat koneksi terputus.
   Jangan mengirim frame kontinu; hanya kirim frame terbaru saat kamera atau
   rute berubah, dengan backpressure.
3. **Implementasi terintegrasi:** setelah dua uji pertama lolos, tambah
   endpoint frame yang terautentikasi dan penerima JPEG berbatas ukuran di
   ESP32. Simpan hanya frame terbaru, gambar overlay navigasi di TFT, dan
   pertahankan vector-only fallback.
4. **Validasi perangkat:** uji navigasi portrait/landscape, orientasi peta,
   BLE bersamaan dengan Wi-Fi, pemulihan setelah frame/koneksi gagal, serta
   suhu/memori selama penggunaan nyata.
5. **Keputusan offline mandiri:** baru jika peta harus berfungsi tanpa Android,
   lanjutkan survei microSD dan rancangan paket tile lokal. Pin, tegangan, dan
   perangkat kartu belum diverifikasi.

**Langkah berikut yang disarankan:** tahap 1, proof-of-concept snapshot offline
di Android. Ini menguji risiko terbesar lebih awal tanpa mengubah firmware
atau memilih hardware storage.

## 2026-12-13 — Fokus berpindah dari navigasi ke sensor parkir

Status: arah kerja diperbarui; belum ada perubahan kode atau hardware.

- Pengguna meminta meninggalkan navigasi dan beralih ke RFID, GPS, serta
  sensor getar.
- Fokus yang disarankan: pemantauan baca-saja saat parkir. Getaran menjadi
  event dugaan gerakan, GPS kendaraan menyimpan posisi terakhir dengan sumber
  dan umur yang jelas, dan aplikasi dapat menampilkan event/notifikasi saat
  koneksi tersedia.
- RFID dimulai sebagai diagnostik pembacaan tag saja. UID tidak dianggap
  autentikasi kuat atau digunakan untuk memicu starter, kontak, maupun
  immobilizer. Semua kontrol kendaraan tetap di luar tahap ini.
- Catatan lama mengidentifikasi pembaca sebagai RC522 dan sensor getar sebagai
  SW-420; pin, tegangan, level logika, dan perilaku output breakout fisik
  belum diverifikasi. Pengguna kini juga melaporkan memiliki GPS, tetapi model,
  antena, catu, antarmuka, dan pinout belum diketahui. GPS ponsel yang ada
  tetap bukan GPS kendaraan.
- Langkah software berikutnya: rancang kontrak event sensor dan tes dengan
  input tiruan. Setelah itu identifikasi label/pin modul sebelum tes hardware
  terpisah. Tidak ada wiring, pin assignment, threshold, atau perubahan
  navigasi pada tahap ini.

## 2026-12-13 — Identifikasi visual modul sensor

Status: marking dan header tercatat dari foto; kelistrikan belum diverifikasi.

- RFID: foto menunjukkan breakout berlabel `RFID-RC522`; header tampak berlabel
  `SDA`, `SCK`, `MOSI`, `MISO`, `IRQ`, `GND`, `RST`, dan `3.3V`. Ini belum
  memastikan rangkaian breakout atau level logika aktual.
- Getar: foto menunjukkan board berlabel `HW-072`, kemungkinan modul switch
  getar bergaya SW-420. Header terlihat berlabel `VCC`, `GND`, `DO` dari atas
  ke bawah saat silinder sensor berada di kiri, sesuai orientasi foto. Foto
  mengonfirmasi label dan urutan fisik pin, bukan rentang suplai, level/polaritas
  DO, atau perilaku output.
- GPS: foto menunjukkan board `GY-GPS6MV2` dengan receiver bertanda
  `u-blox NEO-6M-001`; header tampak berlabel `VCC`, `RX`, `TX`, `GND`.
  Tegangan input breakout, level UART, antena yang terpasang, baud, dan
  pin ESP32 tetap belum diverifikasi.
- Belum ada wiring, pengukuran, perubahan pin, atau flash. Langkah aman
  berikutnya adalah cocokkan rangkaian/tegangan modul GPS dan RFID dengan
  dokumentasi, lalu tetapkan pin hanya setelah pin budget board diperiksa.

## 2026-12-13 — Batas listrik chip GPS dan RFID

Status: datasheet chip dicocokkan; spesifikasi breakout masih belum diketahui.

- Datasheet u-blox menetapkan suplai/I/O NEO-6M pada 2.7–3.6 V.
- Datasheet NXP menetapkan suplai IC MFRC522 pada 2.5–3.6 V. Foto breakout
  RC522 juga menunjukkan label 3.3V.
- Ini bukan bukti rentang VCC atau level sinyal semua breakout. Jangan
  menghubungkan VCC GPS ke 5 V atau memasukkan output sensor yang mungkin 5 V
  ke GPIO ESP32 sebelum skema/level breakout dikonfirmasi.
- Rujukan pabrikan dicatat di [HARDWARE_PLAN.md](./HARDWARE_PLAN.md). Belum ada
  wiring, pengukuran, penetapan pin, atau flash firmware.

## 2026-12-13 — Ringkasan event sensor di Android

Status: UI dan model presentasi selesai; belum ada event dari firmware nyata.

- Home kini menampilkan ringkasan event sensor terakhir di kartu status
  koneksi. State disconnected dan belum ada event dibedakan; umur event
  diperbarui saat layar aktif.
- Getaran ditulis sebagai dugaan gerakan, bukan bukti pencurian. UID RFID dan
  koordinat GPS tidak ditampilkan; event GNSS hanya menyatakan fix diterima.
- Menambahkan tes state presentasi dan Compose UI untuk empty state serta
  event getaran. `ParkingSensorEventTest` lulus (9 tes), `assembleDebug` lulus,
  dan `compileDebugAndroidTestKotlin` lulus.
- Uji Compose di perangkat tidak dijalankan: `adb devices` kosong dan emulator
  API 37 yang tersedia tidak selesai boot. Tidak ada flash atau uji sensor
  fisik. Firmware masih belum mengirim event BLE.

## 2026-12-13 — Kontrak event sensor parkir

Status: kontrak dan penerimaan event BLE di Android selesai; firmware belum
mengirim event dan hardware belum terhubung.

- Ditambahkan decoder event bertipe di `ParkingSensorEvent.kt` untuk
  `rfid_tag_seen`, `vibration_suspected`, dan `vehicle_gnss_fix`.
- Kontrak memvalidasi versi schema, sequence/uptime 32-bit, koordinat,
  akurasi, dan waktu fix GNSS. Field harus sesuai jenis event; UID RFID mentah
  dan field tambahan ditolak.
- Android menerima tipe BLE baru ID 18, menyimpan observasi sensor terbaru
  pada state aplikasi, menghapusnya saat BLE terputus, dan mencatat diagnostik
  tanpa koordinat atau UID. Firmware mencadangkan ID yang sama tetapi belum
  memiliki pengirim event.
- Tes tiruan di `ParkingSensorEventTest.kt` mencakup tiga jenis event serta
  koordinat/schema/sequence tidak valid, field UID, JSON rusak, dan
  penghapusan observasi saat disconnect.
- `:app:testDebugUnitTest --tests com.pyanrubbel.smarthub.ParkingSensorEventTest`
  lulus; 6 tes baru berhasil. JDK tidak tersedia di PATH awal, tes berhasil
  memakai JBR bawaan Android Studio.
- Belum ada pengirim event firmware, driver RC522/SW-420/GNSS, tampilan
  Android/TFT, atau uji perangkat. Arduino CLI tidak ditemukan di PATH atau
  lokasi instalasi standar yang diperiksa, sehingga firmware belum dibangun
  ulang setelah penambahan konstanta tipe. Langkah berikutnya: identifikasi
  modul/pin fisik, kemudian integrasikan satu jalur sensor pada satu waktu.

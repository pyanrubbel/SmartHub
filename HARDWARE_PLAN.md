# Rencana Dasar Hardware SmartHub

Status: **rancangan konsep**, diperbarui 13 Desember 2026. Fokus dokumen ini adalah
komponen di sekitar mikrokontroler. Ini bukan skema, pinout pemasangan, BOM
final, atau persetujuan untuk menyambungkan perangkat ke kendaraan.
Urutan kerja dan gerbang keseluruhan ada di [ROADMAP.md](./ROADMAP.md).

## 1. Tujuan dan arsitektur

Usulan dasar adalah **satu ESP32-S3** sebagai pengendali prototipe. Android
mengerjakan peta, rute, cuaca dan media; ESP32 menangani koneksi, tampilan,
serta pembacaan sensor yang nanti benar-benar dipasang.

```text
             SUMBER DAYA UJI YANG SESUAI
                        │
             [sistem catu dan proteksi]
                        │
              ┌─────────▼──────────┐
              │     ESP32-S3       │ <── BLE / Wi-Fi ──> Android
              │   pengendali utama │
              └───┬─────┬─────┬───┘
                  │     │     │
              Display  Sensor  Konektivitas tambahan
              opsional opsional GNSS/seluler jika diperlukan
                                      │
                               Internet / cloud
```

Garis adalah hubungan fungsi, **bukan instruksi sambungan listrik**. Display
pasif tidak memerlukan ESP32 kedua. Modul smart display yang memiliki MCU
sendiri adalah pilihan arsitektur berbeda dan tidak diasumsikan kompatibel.

Kontrol kendaraan tidak termasuk rancangan hardware aktif ini. Fungsi
keselamatan bawaan kendaraan tidak boleh diubah atau dilewati.

## 2. Inventaris berdasarkan catatan yang ada

| Komponen | Status menurut catatan | Kondisi yang masih harus diperiksa |
|---|---|---|
| ESP32-S3 DevKitC-1, WROOM-1 N16R8 | Sudah pernah dipakai; 16 MB flash dan 8 MB PSRAM tercatat | Varian carrier, fungsi port USB, kondisi fisik dan firmware terpasang |
| TFT 3,5 inci ILI9488 SPI, 480 x 320 | Modul MSP3520; tampilan, halaman/demo, rute BLE, dan UI portrait/landscape dilaporkan berhasil di meja | Pengguna melaporkan TFT memakai 3.3V untuk VCC dan LED; VCC-GND TFT 3.25 V dan ESP32 3V3-GND 3.28 V saat TFT menyala; arus dan operasi jangka panjang belum diuji |
| Touch resistif | Swipe kiri/kanan di landscape, swipe atas/bawah di portrait, tombol rotasi, dan persistensi orientasi setelah restart dilaporkan berhasil | Kalibrasi raw tetap memakai konstanta firmware dari pengujian landscape; penggunaan kendaraan belum diuji |
| RC522 dan kartu/tag | Foto menunjukkan breakout berlabel RFID-RC522; header tampak berlabel SDA/SCK/MOSI/MISO/IRQ/GND/RST/3.3V | Marking IC, catu breakout, dan level logika belum diverifikasi |
| Modul getar | Foto menunjukkan board berlabel HW-072 bergaya SW-420; header berlabel VCC, GND, DO dari atas ke bawah pada orientasi foto (silinder sensor di kiri) | Rentang suplai aktual, level/polaritas DO, dan perilaku output belum diverifikasi |
| Modul LM2596 dan MP1584 | Tercatat sebagai kandidat | Kondisi, spesifikasi aktual dan kesesuaian penggunaan belum dibuktikan |
| TP4056 | Dilaporkan tersedia | Modul pengisi baterai; bukan regulator kendaraan 12 V ke 5 V |
| Multimeter DT830D | Dilaporkan tersedia pengguna pada 12 Desember | Manual pada foto: rentang 200mA dilindungi sekring 0.2A/250V, rentang 10A tidak bersekring; bacaan 4.67 V pada ESP32 5V-GND dan 3.28 V pada ESP32 3V3-GND |

Catatan lama juga menyebut kandidat ST7793 DSP-0110 paralel. Itu berbeda dari
panel ILI9488 SPI yang terlihat pada foto terbaru. Jangan anggap kandidat lama
sebagai panel yang sekarang tersedia. Status kerusakan/redup yang pernah
dilaporkan belum dikaitkan dengan pasti ke unit pada foto terbaru.

## 3. Daftar komponen menurut prioritas

### A. Minimum untuk pengembangan di meja

| Komponen | Jumlah awal | Peran dan alasan | Status keputusan |
|---|---:|---|---|
| ESP32-S3 DevKit yang sudah dimiliki | 1 | BLE, Wi-Fi dan pengendali prototipe | Gunakan yang ada; verifikasi board |
| Komputer, kabel USB data dan sumber uji sesuai board | 1 set | Build, serial, pengujian dan diagnosis | Konfirmasi port dan kabel yang benar |
| Ponsel Android kompatibel | 1 | Antarmuka dan pemrosesan peta/cuaca/media | Aplikasi saat ini memerlukan Android 15+ |
| Jaringan Wi-Fi 2,4 GHz tepercaya | 1 | Menguji sambungan Wi-Fi ESP32 dan relay | Tidak perlu membeli modul Wi-Fi tambahan |
| Multimeter DT830D | 1 | Memverifikasi kondisi catu dan modul saat pengujian kelistrikan | Dilaporkan tersedia; cek jack dan mode sebelum setiap pengukuran |
| Catu uji yang sesuai dan dapat dipantau | 1 | Sumber daya pengujian modul yang memerlukannya | Spesifikasi ditentukan setelah inventaris |

Display bukan prasyarat untuk menguji BLE, Wi-Fi, atau aplikasi Android.
**Tidak perlu membeli ESP32 kedua** untuk baseline ini.

### B. Tampilan dan interaksi

| Komponen | Jumlah awal | Peran dan alasan | Status keputusan |
|---|---:|---|---|
| TFT ILI9488 SPI yang kini dinyatakan tersedia | 1 | Menampilkan navigasi/status/media dari ESP32 | UI landscape/portrait dan satu rute BLE dilaporkan tampil; VCC-GND TFT 3.25 V dan ESP32 3V3-GND 3.28 V dilaporkan saat menyala |
| Touch resistif pada panel | 1 | Berpindah halaman dan mengganti orientasi di meja | Swipe di kedua orientasi, tombol rotasi, dan persistensi orientasi setelah restart dilaporkan berhasil; penggunaan berkendara belum diuji |
| Konektor dan enclosure untuk prototipe | Sesuai desain yang disetujui | Penataan dan perlindungan fisik | Belum dipilih; tidak menetapkan jenis/pin sekarang |

Firmware sekarang dikonfigurasi untuk ILI9488 SPI, bukan ST7793 paralel.
Jika display ternyata berbeda, pilih display dan evaluasi library/antarmuka
sebelum mengubah firmware.

Pengguna lebih memilih extension board yang cocok dengan ESP32-S3 daripada
membeli breadboard terpisah. Cocokkan jumlah dan susunan pin serta bentuk
board aktual sebelum pembelian. Extension board bukan proteksi dari korslet;
pertimbangkan penutup konektor dan enclosure setelah desain diketahui.
PCB khusus ditunda sampai modul, antarmuka, daya dan pengujian stabil.
Layar yang dilaporkan redup tetap dilepas sampai pemeriksaan aman disiapkan.

### C. Lokasi dan komunikasi jarak jauh

| Komponen | Jumlah awal | Diperlukan bila | Status keputusan |
|---|---:|---|---|
| Penerima GNSS dan antena yang kompatibel | Foto menunjukkan board GY-GPS6MV2 dengan receiver bertanda u-blox NEO-6M-001 | Dibutuhkan posisi kendaraan independen dari ponsel | Header tampak bertanda VCC/RX/TX/GND; rangkaian breakout, tegangan, level UART, antena, dan pinout belum diverifikasi |
| Modem seluler, antena dan SIM/paket data | 1 set, opsional | ESP32 harus online di luar jangkauan Wi-Fi yang tersedia | Belum dipilih atau diuji |
| Hotspot dengan internet | 1, alternatif pengujian | Menguji cloud tanpa langsung membeli modem | Harus tetap berada dalam jangkauan ESP32 |

ESP32-S3 mempunyai Wi-Fi/BLE, tetapi **bukan penerima GNSS atau modem
seluler**. Ponsel yang bergerak menjauh sambil membawa hotspot tidak dapat
menyediakan internet bagi ESP32 yang tertinggal. Jika hanya lokasi saat
ponsel bersama motor yang dibutuhkan, lokasi ponsel bisa menjadi proksi;
itu bukan pelacakan kendaraan independen.

Sebelum memilih GNSS/modem, sepakati kebutuhan cakupan operator, konsumsi daya,
antena, biaya data, lokasi pemasangan yang aman, kondisi tanpa sinyal dan
kompatibilitas software. Konfirmasi dukungan jaringan aktual di lokasi
penggunaan; jangan membeli modul berdasarkan label generasi jaringan saja.
Modem dapat memiliki kebutuhan arus puncak yang berbeda dari ESP32, sehingga
kelayakan sumber dayanya harus dievaluasi berdasarkan datasheet dan pengukuran
modul yang dipilih, bukan diasumsikan.

Foto terbaru mengidentifikasi board GPS sebagai GY-GPS6MV2 dengan receiver
bertanda u-blox NEO-6M-001. Identifikasi label tidak memastikan rangkaian
regulator breakout, tegangan input, level logika UART, konfigurasi antena,
atau baud. Cocokkan dengan dokumentasi dan ukur sebelum wiring. SIM800L
dipertimbangkan sebagai kandidat murah 2G, tetapi cakupan
operator, catu dan kompatibilitas TLS/cloud belum terverifikasi. Jangan
menganggapnya setara LTE atau menjanjikan layanan jarak jauh sebelum diuji.

Datasheet chip u-blox menetapkan domain suplai/I/O NEO-6M sebesar 2.7–3.6 V;
datasheet MFRC522 menetapkan suplai chip 2.5–3.6 V. Angka chip bukan spesifikasi
lengkap breakout: jangan mengasumsikan pin VCC board GPS menerima 5 V atau
breakout RFID memiliki level shifter/regulator tanpa skema atau datasheet board.

### D. Sensor dan keamanan perangkat: opsional

| Komponen | Jumlah awal | Peran konsep | Batas saat ini |
|---|---:|---|---|
| SW-420 | 1, jika dipakai | Eksperimen event getaran | Perlu karakterisasi dan uji false positive; bukan sensor keamanan final |
| RC522 dengan kartu/tag | 1 set, jika dipakai | Eksperimen pembacaan tag | UID tag saja bukan autentikasi kuat |
| Secure element | Belum dipilih | Kandidat penyimpanan/proses kriptografi | Perlu threat model dan dukungan firmware; bukan syarat uji awal |
| microSD | Belum dipilih | Kandidat penyimpanan data tertentu | Belum dibutuhkan untuk baseline; perlu kebijakan privasi dan daya |
| Sensor kendaraan lain | Belum ditentukan | Kandidat telemetri yang disepakati | Belum ada desain sensor atau validasi kelistrikan |

Jangan membeli atau menambah seluruh modul hanya karena tersedia di daftar.
Fungsi, antarmuka, level sinyal dan uji yang dibutuhkan harus jelas dahulu.
Target Secure Boot/flash-encryption dan identitas PSA persisten sedang di-hold;
tidak ada board uji atau jalur pemulihan yang tervalidasi. Jangan jadikan
perubahan eFuse bagian dari inventaris atau uji meja.

## 4. Catu daya: kebutuhan desain, bukan skema

Untuk meja, tentukan sumber yang sesuai dengan board aktual dan peralatan
yang tersedia. Untuk rancangan kendaraan di masa depan, sistem catu dan
proteksi harus dipilih berdasarkan spesifikasi aktual, risiko lingkungan
otomotif dan review profesional. Modul LM2596/MP1584 yang ada belum otomatis
layak dipakai permanen di motor; TP4056 bukan pengganti regulator tersebut.

Hal yang harus ditentukan dan dibuktikan sebelum memilih desain final:

1. Tegangan dan konsumsi **masing-masing modul aktual**, termasuk kondisi
   aktif, puncak dan standby; spesifikasi listing bukan hasil ukur.
2. Kecukupan suplai dalam seluruh kondisi operasi yang disepakati, termasuk
   perubahan input dan gangguan yang relevan bagi lingkungan kendaraan.
3. Perlindungan, panas, pengamanan fisik dan dampak terhadap aki saat parkir.
4. Cara mengukur dan mendokumentasikan kondisi tersebut dengan alat yang
   memadai; bila alat atau keahlian tidak ada, tunda dan minta bantuan teknisi.

Lembar anggaran yang harus diisi **setelah pengukuran**:

| Beban | Aktif terukur | Puncak terukur/spesifikasi | Standby terukur | Catatan |
|---|---|---|---|---|
| ESP32 + Wi-Fi/BLE | Belum diukur | Belum diverifikasi | Belum diukur | Kondisi radio dicatat |
| Display + backlight | Belum diukur | Belum diverifikasi | Belum diukur | Model panel harus pasti |
| GNSS, bila dipilih | Belum diukur | Belum diverifikasi | Belum diukur | Jenis/antena belum dipilih |
| Modem, bila dipilih | Belum diukur | Belum diverifikasi | Belum diukur | Perhatikan kebutuhan puncak |
| Sensor/komponen lain | Belum diukur | Belum diverifikasi | Belum diukur | Catat tiap modul |

Jangan menambahkan nilai arus dari produk display yang berbeda sebagai angka
untuk panel saat ini. Ukuran sumber, sekring dan kabel **belum ditetapkan**.

## 5. Rencana antarmuka dan anggaran pin

Ini adalah **status konfigurasi software**, bukan tabel wiring final:

| Fungsi | Antarmuka | Status |
|---|---|---|
| BLE dan Wi-Fi | Radio internal ESP32-S3 | Sudah ada dalam firmware; uji perangkat terbaru diperlukan |
| ILI9488 | SPI | Firmware: MOSI 11, MISO 13, SCLK 12, CS 10, DC 9, RST 14; label header MSP3520 dicocokkan, uji dasar dan satu rute Android via BLE dilaporkan tampil |
| Touch | SPI terpisah di firmware | Firmware: MOSI 16, MISO 17, SCLK 18, CS 15; swipe horizontal/vertikal dan tombol rotasi aktif; mapping landscape disimpan sebagai konstanta firmware, IRQ tidak digunakan |
| GNSS | Umumnya UART, tergantung modul | Belum dipilih; GPIO belum ditetapkan |
| Modem seluler | Tergantung modul | Belum dipilih; GPIO dan dukungan firmware belum ditetapkan |
| RC522 | SPI pada modul yang dilaporkan | Berbagi bus dengan TFT belum diverifikasi; pin tambahan belum ditetapkan |
| SW-420 | Bergantung breakout | Level/output dan GPIO belum ditetapkan |

Sebelum memilih pin baru, cocokkan skema board fisik, fungsi USB/debug,
boot/strapping, penggunaan internal flash/PSRAM, dan library. Sebagai contoh,
pada varian tertentu GPIO 35–37 dipakai flash/PSRAM internal dan tidak tersedia
untuk periferal; pastikan varian aktual. Jangan menyalin pin ESP32 klasik atau
menyimpulkan level sinyal hanya dari tegangan suplai breakout.
Konfigurasi TFT saat ini dapat dilihat di
[User_Setup.h](./SmartHub_TFT_BLE/User_Setup.h).

## 6. Urutan kerja hardware

1. **Inventaris H0:** cocokkan label dan kondisi ESP32, panel, touch, modul,
   kabel, alat ukur dan sumber uji; catat mana yang belum diketahui.
2. **Baseline P0:** uji versi dan koneksi BLE/Wi-Fi sesuai roadmap, tanpa
   menambah modul yang belum diperlukan.
3. **Display H1:** evaluasi laporan layar gelap; buktikan tampilan dasar,
   kemudian telaah touch dan kalibrasi secara terpisah. Pada 13 Desember,
   pengguna mengonfirmasi UI portrait/landscape, tombol rotasi, swipe portrait,
   serta persistensi pilihan setelah restart pada uji meja. Penggunaan kendaraan
   dan operasi jangka panjang belum diuji.
4. **Daya H2:** alat ukur kini dilaporkan tersedia. Pengguna melaporkan 4.67 V
   pada pin 5V-GND ESP32, 3.28 V pada 3V3-GND ESP32, dan 3.25 V pada VCC-GND
   TFT saat TFT memakai 3.3V untuk VCC dan LED. Selisih dua bacaan terakhir
   adalah 0.03 V; konsumsi arus belum diukur. Manual DT830D menyatakan rentang
   10A tidak bersekring, sehingga jangan gunakan rentang itu untuk mengukur
   arus rangkaian ini.
5. **Sensor opsional:** pilih satu modul yang memiliki tujuan jelas, lalu uji
   input dan software secara terpisah; catat kegagalan dan data palsu.
6. **Lokasi/internet:** bandingkan kebutuhan ponsel, hotspot, GNSS, dan seluler;
   pilih hardware hanya setelah kebutuhan, biaya, daya dan coverage disepakati.
7. **Integrasi berikutnya:** review sistem secara menyeluruh bersama teknisi
   yang kompeten sebelum mempertimbangkan penggunaan pada kendaraan.

Setiap tahap mengikuti persetujuan dan gerbang di [ROADMAP.md](./ROADMAP.md).
Tidak ada wiring kendaraan, nilai sekring atau perubahan firmware yang
disetujui melalui dokumen ini.

## 7. Sumber dan keputusan terbuka

- [Panduan ESP32-S3-DevKitC-1 Espressif](https://documentation.espressif.com/projects/esp-dev-kits/en/latest/esp32s3/esp32-s3-devkitc-1/user_guide_v1.0.html)
  — rujukan board resmi; carrier aktual dapat berbeda.
- [Datasheet ESP32-S3-WROOM-1/1U Espressif](https://documentation.espressif.com/esp32-s3-wroom-1_wroom-1u_datasheet_en.pdf)
  — rujukan modul, radio dan varian.
- [Datasheet MFRC522 NXP](https://www.nxp.com/docs/en/data-sheet/MFRC522.pdf)
  — rujukan chip, bukan jaminan spesifikasi breakout yang dimiliki.
- [Datasheet NEO-6 u-blox](https://content.u-blox.com/sites/default/files/products/documents/NEO-6_DataSheet_%28GPS.G6-HW-09005%29.pdf)
  — batas suplai dan I/O chip; bukan spesifikasi regulator/level shifter board
  GY-GPS6MV2.
- [Catatan inventaris dan riwayat uji](./PROGRESS.md) — status barang dan
  pengujian yang pernah dicatat.

Keputusan berikut masih terbuka: model display aktual; alat ukur yang tersedia;
kebutuhan GPS dan koneksi internet independen; prioritas sensor; target lama
standby; dan anggaran. Tidak ada daftar belanja final sebelum hal tersebut
dipastikan.

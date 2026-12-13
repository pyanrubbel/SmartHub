# Tutorial SmartHub — Panduan Bertahap untuk Pemula

Panduan ini memecah proyek menjadi langkah kecil. Jangan menghubungkan kabel
ke motor sebelum komponen, polaritas, dan jalurnya sudah dipastikan. Kita
akan membahas satu tahap, menyelesaikan dan mencatatnya, baru lanjut.

Urutan dan spesifikasi dalam tutorial ini sebagian merupakan rancangan awal.
Gunakan [ROADMAP.md](./ROADMAP.md) untuk tahap aktif, gerbang terbaru, dan
status hardware; jangan menganggap semua diagram di bawah sudah final.

**Status 12 Desember 2026:** baseline P0 lulus untuk uji meja yang tercatat.
Subtahap S1 untuk identitas TLS persisten secure di-hold; target secure belum
di-flash dan tidak ada eFuse yang diubah. Uji tampilan dasar, satu rute Android
melalui BLE, pemetaan touch lima titik, dan swipe halaman telah dilaporkan
berhasil di meja. Penggunaan kendaraan dan konsumsi daya belum diuji.
Multimeter terakhir tercatat belum tersedia pada 11 Desember. Tahap software
berikutnya adalah S3, yaitu kualitas dan verifikasi alur Android yang sudah ada.
Daftar centang tutorial di bawah adalah urutan belajar, bukan pelacak progres
proyek.

## Gambaran besar proyek

```text
Aki motor
  |
Fusebox eksternal 6 slot
  |
  +-- Cabang daya ESP32 dan display
  |     |
  |     +-- DC-DC otomotif 12V ke 5V
  |            +-- ESP32-S3 (rancangan)
  |            +-- TFT ILI9488 SPI MSP3520 (uji tampilan dasar berhasil)
  |
  +-- Cabang aksesori lain (ditentukan kemudian)

Ponsel Android
  +-- menjalankan Maps / cuaca / Spotify / WhatsApp
  +-- membaca status baterai dan jaringan ponsel sesuai izin
  |
  +-- BLE dua arah: mengirim info ponsel dan menerima status motor
          |
          v
       ESP32-S3 di boks kontrol
          +-- kelak membaca sensor/status motor yang sudah diverifikasi
          |
          +-- antarmuka display (belum diverifikasi) --> TFT di kokpit
```

Arsitektur rancangan menempatkan ESP32 di boks kontrol dan panel TFT pasif di
kokpit. Panel yang tersedia menurut pengguna cocok dengan ILI9488 SPI
480 x 320 dan konfigurasi firmware; uji tampilan dasar di meja telah
dilaporkan berhasil. Satu rute Android dilaporkan berhasil tampil melalui
BLE. Pemetaan touch lima titik dan swipe kiri/kanan untuk berpindah halaman
telah diuji di meja. Pemetaan berada sebagai konstanta firmware, bukan data
kalibrasi yang tersimpan di NVS.
Kandidat listing DSP-0110 yang dibahas sebelumnya menunjukkan LCD paralel
8-bit dan berbeda dari panel pada foto terbaru. Ponsel dirancang
menangani navigasi, cuaca, media, status ponsel, dan notifikasi, lalu mengirim
ringkasan pilihan ke ESP32 melalui BLE. Pembacaan sensor motor dan tampilan
fisik belum tervalidasi. ESP32 tidak menjalankan aplikasi Android.

Lirik lagu hanya dapat ditampilkan jika aplikasi mendapatkannya dari sumber
yang sah dan didukung; Spotify tidak selalu menyediakan lirik melalui
antarmuka Android/API yang dapat dipakai aplikasi lain. Status sinyal
seluler rinci juga dapat dibatasi Android, sedangkan level baterai dan status
koneksi biasanya lebih mudah diperoleh.

Layar 240 x 400 tidak perlu memuat semua informasi sekaligus. Rencanakan
halaman ringkas dan utamakan navigasi/peringatan motor saat berkendara.
Lirik penuh sebaiknya opsional karena dapat mengalihkan perhatian.
Rancangan halaman yang diinginkan pengguna:

1. **Maps utama:** petunjuk belok dan jarak, garis rute sederhana serta POI,
   pop-up notifikasi ringkas, dan kontrol media di bagian bawah.
2. **Monitor status:** status ponsel dan motor, tegangan aki, serta cuaca.
3. **Spotify:** halaman penuh untuk pemutaran dan lirik jika sumber lirik
   yang sah tersedia.

Bar status yang tetap terlihat pada semua halaman sebaiknya menampilkan
koneksi BLE ke ponsel dan jaringan ponsel: Wi-Fi, data seluler, atau offline.
Wi-Fi dan akses internet bukan hal yang sama. Saat BLE terputus, tampilkan
status terputus dan jangan menyajikan data ponsel lama seolah-olah masih baru.

Swipe kiri/kanan berpindah antara Navigasi, Status, dan Media. Gerak
horizontal minimal 60 piksel, tiga sampel pelepasan, serta jeda 300 ms
diperlukan agar satu gerakan tidak memicu beberapa perpindahan. Uji ini
memverifikasi perpindahan halaman di meja, bukan penggunaan saat berkendara.
Pop-up tidak boleh menutupi petunjuk belok; interaksi saat motor bergerak
sebaiknya diminimalkan.

Pilihan awal pengguna untuk halaman Maps adalah petunjuk belok/jarak,
garis rute sederhana, dan POI. Ponsel menyiapkan data navigasi dan POI dari
Google Places/Routes untuk prototipe snapshot, lalu mengirim ringkasan lewat
BLE. Satu rute uji telah dilaporkan diterima ESP32 dan tampil di TFT. Ini
memverifikasi snapshot tersebut saja, bukan navigasi berkelanjutan atau
mirroring seluruh tampilan Google Maps. Verifikasi izin, ketentuan layanan,
serta sumber dan format data tetap diperlukan sebelum penggunaan lebih luas.

## Urutan tahap proyek

Daftar ini adalah urutan pembelajaran awal, bukan status penyelesaian.
Gunakan tahap aktif di ROADMAP.md sebagai acuan.

- [ ] Tahap 1 — Memahami jalur daya ESP32/display dan memilih DC-DC.
- [ ] Tahap 2 — Memeriksa fusebox 6 slot dan menentukan pembagian cabang.
- [ ] Tahap 3 — Menguji DC-DC di meja tanpa menyambungkan ESP32.
- [ ] Tahap 4 — Menyambungkan dan menguji ESP32 serta display secara terpisah.
- [ ] Tahap 5 — Memeriksa gejala lampu berkedip dan sistem pengisian.
- [ ] Tahap 6 — Merancang komunikasi aplikasi Android ke ESP32 melalui BLE.
- [ ] Tahap 7 — Membuat prototipe minimap vektor sederhana jika sumber peta
      dan API yang sesuai sudah dipilih.
- [ ] Tahap 8 — Merancang immobilizer dan remote starter dengan kondisi aman.
- [ ] Tahap 9 — Integrasi, uji bertahap, dan pemeriksaan akhir.

Urutan dapat berubah jika hasil pemeriksaan motor atau spesifikasi komponen
menunjukkan kebutuhan lain.

---

## Tahap 1 — Memahami catu 5V untuk ESP32 dan display

### Tujuan tahap ini

Menyiapkan satu sumber 5V yang sesuai untuk ESP32 dan display. Ini bukan
perbaikan langsung untuk lampu bawaan yang berkedip.

### Arti komponen secara sederhana

- **Aki 12V:** sumber energi. Tegangannya tidak selalu tepat 12V dan dapat
  berubah saat mesin hidup atau distarter.
- **Sekring:** pengaman kabel jika terjadi arus berlebih. Sekring bukan alat
  penstabil tegangan.
- **Fusebox:** membagi daya menjadi cabang-cabang yang masing-masing
  dilindungi sekring.
- **DC-DC 12V ke 5V:** mengubah tegangan aki menjadi tegangan yang dapat
  digunakan rangkaian 5V. Modul hanya dapat menjaga 5V selama inputnya masih
  dalam batas spesifikasi.
- **Ground/GND:** jalur kembali arus dan acuan sinyal. ESP32 dan display
  memerlukan ground bersama untuk berkomunikasi.

### Jalur konsep

```text
Aki (+)
  |
Sekring utama dekat aki
  |
Distribusi suplai fusebox
  |
Sekring cabang elektronik
  |
DC-DC otomotif 12V -> 5V
  +---- 5V -> pin VIN/5V ESP32 yang benar
  +---- 5V -> VCC display, jika modul display memang menerima 5V

Aki (-) -> GND DC-DC -> GND ESP32 dan GND display

ESP32 di boks kontrol -------- bus panel (belum diverifikasi) -------- TFT
```

Rekomendasi awal adalah menaruh satu ESP32-S3 dan rangkaian daya di boks
kontrol, lalu memasang panel TFT di kokpit agar dapat dilihat. Panel TFT pasif
tidak membutuhkan ESP32 kedua. Jenis antarmuka kabel harus mengikuti modul
fisik yang diverifikasi; bila SPI, uji pada panjang sebenarnya dengan clock
rendah dan jauhkan dari kabel starter serta jalur arus besar. Ini rekomendasi
awal, bukan keputusan pemasangan final.

Karena fusebox pengguna tidak memiliki busbar, sisi input tiap sekring perlu
mendapat suplai melalui rancangan distribusi yang benar. Pengguna mengusulkan
slot 1 sebagai sekring utama yang dijumper ke slot 2–6. Detail terminal dan
ratingnya **belum diverifikasi**. Jangan membuat jumper sampai sisi input dan
output fusebox dikenali dan arus total serta kabel sudah direncanakan.

### Yang belum boleh dilakukan

- Jangan sambungkan aki ke ESP32 atau display secara langsung.
- Jangan sambungkan 12V ke GPIO atau pin 3,3V ESP32.
- Jangan menganggap semua modul ILI9488 menerima 5V pada VCC atau logika.
- Jangan memilih rating sekring dengan menebak.
- Jangan memasang kapasitor bank besar sebagai pengganti DC-DC atau diagnosis
  kelistrikan.
- Jangan menganggap DC-DC untuk ESP32 akan memperbaiki lampu bawaan yang
  berkedip.

### Tugas tahap 1

Belum perlu menyolder atau memasang kabel. Informasi berikut sudah diberikan:

- Board pengendali: ESP32-S3-WROOM-1-N16R8.
- DC-DC: LM2596 adjustable dengan voltmeter; informasi produk menyebut
  input 4–40V, output 1.3–37V, maksimum 2A.
- Panel yang kini dinyatakan tersedia: TFT pasif 3.5 inci ILI9488,
  480 x 320, SPI 4-wire, resistive touch. Tegangan suplai dan logikanya
  belum diverifikasi untuk unit fisik ini.
- Sebelumnya ada spesifikasi produk "ESP32 Arduino LVGL Smart Display"
  yang menyebut ESP32/Wi-Fi/Bluetooth/USB. Itu mungkin perangkat berbeda;
  jangan mencampur spesifikasinya dengan kandidat panel TFT pasif.
- Catatan 2 Desember menyebut kandidat DSP-0110 ST7793, 3.5 inci, 240 x 400,
  resistive touch dan MicroSD yang diperkirakan tiba hari berikutnya. Ini
  berbeda dari panel ILI9488 pada foto terbaru; jangan anggap catatan lama
  sebagai identifikasi panel yang kini tersedia. Listing DSP-0110 menyebut
  kompatibilitas UNO/Mega dan MCUFRIEND_kbv, tetapi tidak memastikan bus SPI.
- Pesanan ESP32-S3 DevKitC-1 WROOM-1 N16R8 dengan varian ESP-0117 (tanpa
  port antena eksternal) sudah dikonfirmasi pengguna.

### Hal yang perlu dipastikan sebelum lanjut

Display ST7793 DSP-0110 yang pada catatan 2 Desember diperkirakan tiba berbeda
dari kandidat ILI9488 SPI sebelumnya. Jenis bus display ST7793 belum
dipastikan dan tidak boleh dianggap SPI sebelum pinout fisiknya diperiksa.

Gambar pinout sebelumnya menunjukkan shield TFT touch 2.4 inci, berbeda
dari DSP-0110. Gambar produk yang dikirim kemudian menyebut modul 3.6 inci
dan memperlihatkan pin LCD
`LCD_D0`–`LCD_D7` serta `LCD_WR/RD/RS/CS/RST`. Ini menunjukkan LCD memakai
bus paralel 8-bit. Pin `SD_SS/SD_DI/SD_DO/SD_SCK` adalah SPI khusus kartu SD,
bukan bukti bahwa LCD-nya SPI. Pengguna mengklarifikasi bahwa 3.5 dan 3.6
inci adalah variasi ukuran untuk produk yang sama.

Diagram koneksi yang dikirim menunjukkan board ESP32-WROOM-32 klasik, bukan
ESP32-S3-DevKitC-1. Gunakan diagram hanya untuk memahami jenis sinyal; jangan
salin nomor GPIO-nya ke board S3. Petakan ulang GPIO dan pastikan pin aman
digunakan pada S3. Diagram memperlihatkan suplai 3.3V dan 5V; jangan
menghubungkan kedua rail ke modul bersamaan sebelum aturan jumper/pemilihan
tegangannya dipastikan.

Menurut spesifikasi yang dikirim, ESP32-S3 menyediakan antarmuka LCD paralel
8–16 bit, sehingga secara kemampuan chip layar paralel 8-bit ini berpotensi
digunakan. Namun, tetap perlu memastikan GPIO yang tersedia di DevKit,
dukungan library untuk ST7793, dan level logika panel.

Untuk pilihan antena, ESP-0117 lebih sederhana jika board berada di boks
plastik dan ponsel dekat. ESP-0107 berguna bila antena eksternal bisa
ditempatkan di luar area logam; pastikan antena dan kabel yang sesuai ada
di paket. Wi-Fi dan BLE menggunakan jalur antena 2,4GHz yang sama.

Cari label pin pada modul:

- Panel TFT pasif biasanya memiliki pin seperti VCC, GND, SCK, MOSI, CS,
  DC, RST, LED/BL, serta pin touch seperti T_CS/T_CLK/T_DIN/T_DO/IRQ.
- Board smart display dengan ESP32 sendiri biasanya memiliki chip/module
  ESP32, USB atau konektor pemrograman, dan tombol reset/boot.

Jika yang digunakan panel pasif, cukup gunakan satu ESP32 utama. Jika
perangkat fisik ternyata memiliki ESP32 sendiri, arsitektur komunikasinya
harus ditentukan ulang sebelum wiring.

Gambar produk DSP-0110 menunjukkan bus LCD paralel 8-bit. Jangan
menghubungkannya berdasarkan contoh SPI. Periksa jumlah pin dan level
tegangannya terlebih dahulu; GPIO ESP32-S3 tidak boleh menerima 5V.

Spesifikasi arus 180/310mA yang dikirim sebelumnya merujuk listing smart
display lain dan belum tentu berlaku pada panel ST7793 ataupun ILI9488.
Arus panel dan ESP32 harus diperiksa dari dokumentasi atau pengukuran. Klaim
LM2596 "maksimum 2A" dan "input 4–40V" juga belum membuktikan kemampuan
kontinu atau ketahanan lonjakan untuk pemasangan permanen di motor.

### Catatan identifikasi tahap H0: kenali terminal sebelum memberi daya

Panel kini teridentifikasi sebagai MSP3520 ILI9488 SPI. Pin header telah
dicocokkan dengan manual dan uji tampilan dasar berhasil dilaporkan di meja.
Manual menyebut VCC modul 3.3–5V dan logika sinyal 3.3V; tegangan VCC yang
digunakan saat uji belum dicatat. Multimeter terakhir tercatat belum tersedia
pada 11 Desember; pengukuran konsumsi daya belum dilakukan. Jangan gunakan
hasil uji meja sebagai izin untuk memasang modul ke kendaraan. Untuk
inventaris catu, identifikasi label terminal LM2596 berikut:

```text
IN+  = positif sumber DC masuk
IN-  = negatif sumber DC masuk
OUT+ = keluaran positif yang sudah diturunkan
OUT- = keluaran negatif/GND
```

Jangan menebak posisi terminal hanya dari letaknya di foto. Gunakan tulisan
di PCB atau diagram produk. Untuk TFT, ikuti label header MSP3520 dan manual;
jangan memberikan suplai modul ke FPC panel mentah.

LM2596 yang disebut memiliki voltmeter bawaan. Listing mengklaim input
minimum 4V dan maksimum 40V, sehingga ingatan tegangan crank 9–11V berada
dalam rentang nominal yang diklaim. Ini hanya menunjukkan kemungkinan modul
dapat mengatur 5V pada input tersebut; belum membuktikan akurasi modul,
kemampuan arusnya, atau ketahanan terhadap lonjakan motor.

Target catu panel adalah sekitar 5.0V karena listing panel menyebut rentang
4.75–5.25V. Jangan sambungkan output ke panel atau ESP32 sampai pin suplai
dan tegangan logika modul yang sebenarnya terverifikasi. LM2596 cocok
dipertimbangkan untuk uji meja, bukan langsung dianggap siap dipasang
permanen pada kendaraan.

**Batas saat ini:** jangan sambungkan panel ke aki atau perangkat sebelum
tegangan dan pinout diverifikasi. Panel tidak boleh diuji pada motor; mulai
dengan uji meja terpisah setelah sumber uji dan alat yang sesuai tersedia.
Tahap aktif proyek tetap mengikuti ROADMAP.md.

### Produk yang sedang dipertimbangkan

- [LM2596-S dengan voltmeter](https://shopee.co.id/LM2596-S-DC-DC-Step-Down-Buck-Converter-Built-in-Voltmeter-3A-10W-i.138926279.24959426541?extraParams=%7B%22display_model_id%22%3A184880903035%2C%22model_selection_logic%22%3A3%7D&image_ids=sg-11134201-7rbkf-lqp00me7bm5e84):
  kandidat uji meja. Judul menyebut 3A/10W; kemampuan aktual dan arus
  standby belum dikonfirmasi. Tidak dianggap siap untuk pemasangan permanen
  di motor.
- [TFT ILI9488 3.5 inci](https://shopee.co.id/LCD-3.5-Touch-Screen-ILI9488-Inch-480x320-TFT-Display-SPI-i.29614947.23510912248):
  kandidat panel kokpit. Minta penjual memastikan logika input 3.3V,
  touch controller, dan daftar pin.
- [ESP32-S3 DevKit-C N16R8](https://shopee.co.id/ESP32-S3-DevKit-C-ESP32-S3-N16R8-Development-Board-WiFi-Bluetooth-i.1555409167.53807075175):
  kandidat controller. Pastikan pilihan varian benar-benar N16R8.

Halaman listing tidak dapat diverifikasi langsung melalui pembaca web; daftar
ini memakai nama dan spesifikasi yang dikirim pengguna. Sebelum checkout,
pastikan pilihan varian pada halaman produk tidak berubah.

### Syarat selesai tahap 1

- Jenis display fisik dan label pin sudah dipastikan.
- Model dan pin suplai board dapat dicocokkan dengan dokumentasinya.
- Kelayakan LM2596 untuk uji meja dibedakan dari kelayakan pemasangan
  permanen pada motor.
- Belum ada sambungan ke motor yang dibuat berdasarkan tebakan.

---

## Catatan keselamatan untuk tahap selanjutnya

Remote start adalah salah satu tujuan proyek dan pengguna menginginkan
pengoperasian tanpa menarik tuas rem secara langsung. Cara menerapkannya,
interlock yang diperlukan, keadaan standar samping, batas waktu starter, dan
perilaku saat ESP32 reset belum final. Jangan melewati atau memotong kabel
keselamatan OEM sebelum sistem dan kabel kendaraan diverifikasi.

Sumber kedipan lampu juga belum diketahui. Tegangan 9–11V saat starter hanya
perkiraan yang belum diukur ulang. Pemeriksaan aki dan sistem pengisian tetap
terpisah dari pembuatan catu 5V.

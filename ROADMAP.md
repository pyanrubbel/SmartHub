# Rencana Kerja SmartHub

Dokumen acuan urutan pekerjaan SmartHub, diperbarui 13 Desember 2026.
Proyek berada pada tahap prototipe: aplikasi, firmware, dan relay belum
terverifikasi bersama sebagai sistem yang siap dipasang atau dipakai di motor.

## 1. Cara memakai rencana

- **Aturan lintas proyek:** [RULEBOOK_GLOBAL.md](./RULEBOOK_GLOBAL.md).
  Dokumen ini berlaku bersama dengan aturan routing agen di [AGENTS.md](./AGENTS.md).
- **Acuan urutan dan gerbang:** dokumen ini. Catatan lama di README, tutorial,
  atau log adalah konteks historis bila urutannya berbeda.
- **Hasil dan keputusan aktual:** catat kronologis di [PROGRESS.md](./PROGRESS.md).
  Jangan menghapus riwayat; tambahkan koreksi jika informasi sebelumnya berubah.
- **Petunjuk pemula:** [TUTORIAL.md](./TUTORIAL.md), hanya setelah tahap dan
  syaratnya sesuai rencana terbaru.
- **Rencana komponen MCU:** [HARDWARE_PLAN.md](./HARDWARE_PLAN.md), inventaris
  dan kandidat tanpa menetapkan wiring atau BOM final.
- **Petunjuk relay:** [README relay](./SmartHub_Relay/README.md).
- Label pekerjaan: **belum mulai**, **sedang dikerjakan**, **terhambat**, atau
  **selesai**. Jelaskan alasan dan tindakan berikutnya bila terhambat.
- Setiap tahap memiliki hasil nyata dan bukti. Build lulus, kode tersedia,
  flash berhasil, dan fitur bekerja pada perangkat adalah empat klaim berbeda.
- Tandai asumsi dan angka target sebagai usulan sampai disepakati; jangan
  mengubah usulan atau hasil tes lama menjadi keputusan final secara diam-diam.
- Kerjakan software terlebih dahulu bila dapat diuji dengan aman tanpa hardware.
  Inventaris dan identifikasi hardware boleh berjalan paralel, tetapi tidak
  menghambat pengujian software yang tidak memerlukan hardware tersebut.
- Setiap flash ESP32 memerlukan persetujuan pengguna. Instalasi, perubahan
  konfigurasi nyata, penggunaan akun, deployment, atau pekerjaan fisik
  dijelaskan terlebih dahulu dan dilakukan setelah persetujuan yang sesuai.
- Jangan mencatat password, token, API key, isi notifikasi, atau koordinat
  pribadi di dokumen atau log bersama.

### Format catatan hasil

Tambahkan entri ringkas di `PROGRESS.md` dengan tanggal, tahap dan status;
versi/hash build bila tersedia; apa yang diubah; kondisi uji; hasil teramati
dan buktinya; apa yang gagal/belum diuji; keputusan; serta langkah berikutnya.
Catat versi perangkat dan kondisi uji tanpa menyimpan data sensitif. Setelah
gerbang lulus atau urutan berubah, perbarui bagian **Tahap aktif** di bawah.

## 2. Tujuan jangka panjang dan batas

Android menangani proses yang sesuai di ponsel: peta, pencarian, rute, cuaca,
media, notifikasi, dan antarmuka. ESP32 menangani konektivitas, tampilan, dan
telemetri perangkat yang benar-benar tersedia. BLE dipakai untuk koneksi
dekat; Wi-Fi lokal dan cloud ditujukan untuk pemantauan alternatif setelah
masing-masing tervalidasi. Tidak ada kewajiban memproses peta penuh di ESP32.

Lokasi ponsel, lokasi terakhir yang diterima ESP32, dan lokasi kendaraan dari
sensor kendaraan adalah data berbeda. Selalu tampilkan sumber dan waktu; data
yang lama atau tidak tersedia tidak boleh terlihat seolah-olah real-time.
ESP32 memerlukan akses internet sendiri untuk penggunaan cloud jauh dari ponsel.

Kontrol kendaraan saat ini tetap dinonaktifkan dan di luar implementasi tahap
awal. Jangan mengubah atau melewati fitur keselamatan bawaan kendaraan.
Pertimbangan masa depan yang menyentuh fungsi keselamatan kendaraan memerlukan
penilaian keselamatan dan profesional yang kompeten secara terpisah.

## 3. Baseline yang diketahui

- Android menyediakan Home, Navigation, Spotify, pengaturan BLE/Wi-Fi dan
  diagnostik. APK debug dengan perbaikan scan, reconnect dalam sesi, dan izin
  jaringan lokal telah dipasang dengan persetujuan pengguna. Build untuk
  reconnect setelah aplikasi dibuka ulang juga sudah dipasang dan hash cocok;
  pengguna melaporkan buka ulang, pemulihan izin dan Disconnect berhasil.
- Firmware mendukung BLE, Wi-Fi tersimpan di NVS, HTTPS lokal, halaman TFT
  ILI9488 SPI, dan kode opsional relay. Fitur relay bergantung konfigurasi
  build dan belum diuji end-to-end.
- Build Google terbaru telah dipasang setelah disetujui: build aplikasi dan
  instrumentasi berhasil dan 69 unit test lulus. Pada saat itu, instrumentasi
  build ini dan rute Google belum diuji pada ponsel; pengguna melaporkan saran
  pencarian relevan muncul, meskipun pencarian terasa kaku. Build pencarian otomatis
  berikutnya lulus 70 unit test dan telah dipasang setelah disetujui. Pengguna
  melaporkan saran otomatis lebih relevan serta jarak, waktu dan instruksi
  rute Google muncul pada ponsel.
  Relay yang belum dideploy lulus empat unit test, typecheck dan uji WebSocket
  lokal. Firmware terbaru telah di-flash dengan persetujuan dan upload
  diverifikasi; pengguna melaporkan ACK accepted untuk rute Google. Pada saat
  itu TFT belum diuji; hasil ACK bukan uji cloud atau bukti tampilan fisik.
- Catatan historis 4–7 Desember menunjukkan BLE aman/ACK dan tampilan dasar
  TFT pernah bekerja di meja. Layar kemudian dilaporkan gelap dan pencarian
  BLE belakangan dilaporkan gagal. Kondisi fisik dan versi saat ini harus
  diperiksa ulang; hasil lama bukan bukti untuk versi terbaru.
- Pada 12 Desember pengguna menyatakan TFT kini tersedia dan mengirim
  spesifikasi serta foto panel 3,5 inci ILI9488 SPI 480 x 320. Foto belakang
  tampak bertanda `3.5 TFT SPI 480X320 V1.0`; kemasan menyebut MSP3520.
  Pengguna melaporkan uji tampilan dasar serta satu rute dari Android yang
  diterima melalui BLE dan tampil di TFT. Tegangan VCC saat pengujian belum
  dicatat. Pemetaan touch dari lima titik dan swipe antarhalaman telah diuji;
  operasi jangka panjang dan penggunaan kendaraan belum diuji.
- Pada 13 Desember, setelah build UI portrait/landscape lulus, pengguna
  menyetujui upload firmware normal. Arduino CLI memverifikasi bootloader,
  tabel partisi, dan aplikasi pada ESP32-S3 di COM8. Pengguna mengonfirmasi
  UI baru tampil, tombol orientasi bekerja, swipe portrait berpindah halaman,
  dan orientasi tetap tersimpan setelah restart. Ini uji meja, bukan validasi
  operasi jangka panjang atau penggunaan kendaraan.
- Wi-Fi ESP32 dan HTTPS lokal berhasil diuji setelah restart; sesi HTTPS
  memerlukan pembaruan identitas melalui BLE setelah ESP32 restart. Cloud
  melalui perangkat nyata belum diverifikasi end-to-end.
- Relay belum dideploy oleh proyek. Belum ada GPS kendaraan dan belum ada
  koneksi internet seluler khusus kendaraan yang terverifikasi.
- Kredensial Wi-Fi ESP32 belum dilindungi enkripsi flash/NVS. Token cloud
  firmware yang dikompilasi dapat diekstrak. Belum siap untuk rahasia penting.
- Pada 11 Desember pengguna mengonfirmasi multimeter belum tersedia dan display
  belum terhubung. Pengukuran catu tertunda sampai alat yang sesuai tersedia.
- Pada 12 Desember pengguna melaporkan multimeter DT830D tersedia dan mengukur
  4.67 V pada pin 5V-GND ESP32. TFT saat ini memakai 3.3V untuk VCC dan LED;
  pengguna melaporkan 3.25 V pada VCC-GND TFT serta 3.28 V pada 3V3-GND ESP32
  saat TFT menyala. Konsumsi arus belum diukur.

## 4. Tahap aktif

**P0 — Tetapkan baseline dan ulangi uji koneksi lokal.**
Status: **lulus untuk baseline meja yang tercatat pada 12 Desember 2026**.
Ulangi gerbang ini bila versi firmware/aplikasi berubah atau ditemukan regresi.

**H0 — Inventaris awal:** sedang dikerjakan. ESP32 dan TFT MSP3520 ILI9488 SPI
telah tersambung untuk uji meja. Pengguna melaporkan uji halaman/demo berhasil
serta satu rute Android diterima melalui BLE dan tampil di TFT. Pengguna kini
melaporkan bacaan 4.67 V pada pin 5V-GND ESP32, 3.28 V pada 3V3-GND ESP32,
dan 3.25 V pada VCC-GND TFT saat TFT memakai 3.3V untuk VCC dan LED.
Konsumsi arus belum diukur.
Port USB bawaan ESP32 sebelumnya terdeteksi pada COM6. Setelah pengguna
memindahkan kabel ke port UART, driver CP2102 resmi dipasang dengan persetujuan
pengguna dan COM8 tersedia. Setelah reset, serial menunjukkan aplikasi SmartHub
boot dan melaporkan BLE advertising dimulai, tetapi scan aplikasi masih belum
menemukan SmartHub-S3 pada percobaan awal. Selanjutnya pengguna melaporkan
status aplikasi Connected to SmartHub-S3 dan ACK "phone status accepted".
Bug siklus hidup scan Android diperbaiki dan APK hasil build dipasang dengan
persetujuan pengguna. Pengguna melaporkan scan, koneksi dan ACK berhasil,
termasuk setelah restart ESP32 dan scan manual. Reconnect otomatis telah
ditambahkan dan dilaporkan berhasil setelah tiga reset ESP32, dengan ACK;
Disconnect manual tetap menghentikan reconnect. Waktu pemulihan, stabilitas
lebih lama masih perlu diuji. Firmware dan aplikasi telah diperbaiki dan diuji:
HTTPS lokal berfungsi saat BLE diputus, serta BLE, Wi-Fi dan HTTPS pulih pada
tiga siklus reset. Estimasi pemulihan pengguna kurang dari 30 detik per siklus.
Setelah ESP32 reset, identitas TLS baru masih harus diperbarui melalui BLE;
akses LAN tanpa BLE tidak bertahan melewati reset. Detail dicatat di
[PROGRESS.md](./PROGRESS.md).

Urutan kerja terdekat:

1. Baseline P0 telah tercatat: tiga siklus reset memulihkan BLE, Wi-Fi, dan
   HTTPS dalam waktu kurang dari 30 detik; status LAN kedaluwarsa setelah
   satu menit. Hash APK dan firmware terbaru serta batas bukti dicatat di
   [PROGRESS.md](./PROGRESS.md).
2. **S1 secure identity persistence berstatus HOLD.** Pengguna menerima bahwa
   Secure Boot, flash/NVS encryption, dan identitas PSA persisten terlalu
   kompleks untuk prototipe saat ini. Tidak ada board uji atau jalur recovery
   yang terbukti. Target `idf_secure` dan paket recovery hanya arsip build;
   jangan flash atau mengubah eFuse. Baseline Arduino tetap dipakai untuk
   prototipe dan identitas TLS-nya dapat berubah setelah restart.
3. **S3 aktif: kualitas Android dan verifikasi alur yang sudah ada.** Build
   `:app:assembleDebug` dan tes `:app:testDebugUnitTest` berhasil pada
   12 Desember 2026. Pemeriksaan code-level mencakup backoff BLE, freshness
   status LAN, validasi sesi/pin TLS, dan parser Google Places/Routes.
   Setelah persetujuan, APK debug dipasang dan satu uji perangkat dilakukan
   pada CPH2565: status LAN menunjukkan `LAN check passed`, lalu setelah satu
   RESET ESP32 aplikasi kembali menunjukkan BLE terhubung dan laporan Wi-Fi
   baru. Waktu pemulihan tidak diukur dan siklus ulang belum diuji. Setelah
   tanpa laporan Wi-Fi baru selama beberapa menit, UI tetap menunjukkan BLE
   tersambung tetapi status Wi-Fi menjadi abu-abu dan berumur 4 menit; ini
   memverifikasi penandaan stale. Alur cek dapat mengirim lokasi ke ESP32 lokal;
   izin khusus diberikan untuk pengujian ini, tetapi konfirmasi POST lokasi
   tidak tercatat terpisah. Pada 13 Desember, setelah Wi-Fi ponsel dipulihkan,
   pengguna melaporkan hasil `secure LAN` (teks lengkap tidak dicatat). Saat
   Wi-Fi ponsel dimatikan, cek LAN gagal tersambung setelah 4 detik. Ini
   mengonfirmasi ponsel tidak dapat mencapai layanan HTTPS lokal melalui
   jaringan tersebut saat Wi-Fi mati; ini bukan bukti ESP32 atau BLE gagal.
   Karena GET status gagal, POST lokasi tidak dijalankan pada percobaan itu.
   Pengguna menyatakan tes diulang, tetapi hasil ulangan belum dilaporkan.
   Uji pencarian dan perhitungan rute Google live sebelumnya telah dilakukan.
   Pada 13 Desember, pengguna mengirim rute yang sudah dihitung melalui BLE;
   ESP32 mengonfirmasi dan garis rute Google terlihat pada TFT. Ini
   memverifikasi transfer dan rendering snapshot rute pada uji meja, bukan
   navigasi berkelanjutan. Uji LAN tidak menggunakan Google API atau cloud;
   tidak ada flash firmware atau perubahan eFuse.
4. H1 UI portrait/landscape selesai untuk uji meja: firmware normal telah
   diunggah dan diverifikasi, lalu pengguna mengonfirmasi tampilan, tombol
   rotasi, swipe portrait, serta persistensi orientasi setelah restart.
   H0/H2 tetap terpisah. Bacaan 4.67 V pada ESP32 5V-GND, 3.28 V pada ESP32
   3V3-GND, dan 3.25 V pada VCC-GND TFT telah dilaporkan; konsumsi arus belum
   diukur. Lanjutkan pengukuran meja saja. Rentang 10A multimeter tidak
   bersekring, jadi jangan gunakan untuk pengukuran ini.

Target penerimaan awal yang **diusulkan**: tiga siklus koneksi BLE dan tiga
reboot Wi-Fi, dengan hasil dan waktu pemulihan dicatat. Target ini tercatat
tercapai untuk baseline meja; kestabilan jangka panjang tetap belum diuji.

**Gerbang P0:** lulus untuk baseline yang tercatat; bukti mencakup versi,
koneksi BLE dan ACK, pemulihan Wi-Fi setelah reboot, serta pembedaan status
LAN terverifikasi dari sesi yang hanya tersimpan. Ini bukan bukti kestabilan
jangka panjang atau validasi TFT.

### Fokus aktif berikutnya — pemantauan sensor saat parkir

Pada 13 Desember 2026 pengguna meminta menghentikan pekerjaan navigasi dan
beralih ke RFID, GPS, serta sensor getar. Navigasi ditahan; tidak ada perubahan
fitur navigasi dalam tahap ini.

Tujuan awal yang direkomendasikan adalah pemantauan baca-saja saat parkir:
SW-420 melaporkan getaran yang mencurigakan, GPS kendaraan menyediakan posisi
terakhir beserta sumber dan umurnya, dan Android dapat menampilkan event/
notifikasi saat koneksi tersedia. RC522 dimulai sebagai pembacaan diagnostik
tag saja; UID tidak menjadi kredensial kuat atau pemicu kontrol. Tidak ada
kendali starter, kontak, atau immobilizer.

Urutan aman: (1) siapkan kontrak event dan tes software dengan input tiruan;
(2) identifikasi model, label pin, level logika, dan tegangan modul aktual;
(3) uji pembacaan lokal setiap sensor secara terpisah setelah prasyarat
listriknya terverifikasi; (4) baru integrasikan event minimal melalui BLE dan
uji kondisi diam/false-positive. GPS kendaraan baru boleh dilabeli demikian
setelah modulnya dikenali; GPS ponsel yang sudah ada bukan pengganti bukti itu.
Kontrak event dan penerimaan BLE Android untuk ID 18 serta tes tiruannya kini
tersedia. Firmware baru mencadangkan ID tersebut dan belum mengirim event;
foto kini mengidentifikasi GPS sebagai GY-GPS6MV2/NEO-6M-001, RFID sebagai
breakout RFID-RC522, dan board getar sebagai HW-072 yang tampak seperti SW-420.
Rangkaian breakout, tegangan, level logika, pin ESP32, wiring, dan threshold
belum diverifikasi atau ditetapkan. Datasheet chip NEO-6M dan MFRC522 sudah
dicatat sebagai batas komponen, tetapi tidak membuktikan spesifikasi breakout.
Android kini menampilkan ringkasan event terakhir beserta state disconnected
dan no-event di Home. Ini hanya presentasi data; firmware belum mengirim event.

## 5. Peta ketergantungan

```text
P0 baseline BLE/Wi-Fi ──> S1 ketahanan lokal ──> S2 cloud baca-saja
         │                        │                         │
         └──> S3 UI/navigasi/media│                         └──> S4 lokasi
                                  │                              kendaraan
H0 inventaris ──> H1 baseline display/touch
       └────────> H2 daya/sensor meja ──> H3 integrasi terawasi
                                                             │
                                              S5/H4 validasi dan operasi
```

Cabang boleh berjalan paralel bila aman dan mandiri. Menggabungkan hasil
memerlukan seluruh prasyarat yang ditunjukkan. Status perangkat nyata selalu
memerlukan bukti perangkat, bukan sekadar tes mock. H3 juga memerlukan S2
dan/atau S4 jika cloud dan/atau lokasi termasuk dalam integrasi yang diuji.
H2 memerlukan H1 bila pengujiannya memakai display. Panah ke S3 menyatakan
prasyarat verifikasi transfer perangkat, bukan untuk mulai pekerjaan UI.

## 6. Jalur software

### S1 — Koneksi lokal dan state yang dapat dipercaya

Status: koneksi lokal dasar lulus untuk baseline meja; **subtahap identitas
TLS persisten secure ditahan**. S1 tidak dianggap selesai untuk produksi.

**Prasyarat:** P0 untuk menyatakan hasil perangkat selesai. Implementasi dan
tes terisolasi dapat dimulai lebih awal.

- Bedakan BLE tersambung, ESP32 berada di Wi-Fi, sesi LAN tersimpan, LAN
  berhasil dihubungi, dan internet tersedia. Perbaiki indikator yang
  menyamakan sesi tersimpan dengan koneksi yang sudah diverifikasi.
- Build Android berikutnya memberi umur pada laporan Wi-Fi dan cek LAN;
  indikator dianggap kedaluwarsa setelah 60 detik tanpa pembaruan. Ini bukan
  polling otomatis atau bukti koneksi masih hidup. Pengguna mengonfirmasi umur
  cek terlihat dan indikator berubah abu-abu setelah satu menit.
- Rancang pemulihan identitas/sesi HTTPS setelah restart atau perubahan IP;
  tentukan proses pairing ulang dan kondisi ketika BLE masih diperlukan.
- Reconnect BLE saat aplikasi dibuka ulang: implementasi menyimpan identitas
  perangkat yang sudah lolos pemeriksaan BLE dalam penyimpanan terenkripsi
  Android dan menghormati Disconnect manual. Bila izin Bluetooth dipulihkan,
  restore dicoba lagi ketika aplikasi kembali aktif atau izin diberikan di
  menu BLE. Build dan unit test lulus. Pengguna melaporkan reconnect setelah
  buka ulang, pemulihan izin lewat pengaturan dan Bluetooth off/on berhasil;
  Disconnect dan Cancel dihormati. Dua tes instrumentasi penyimpanan/izin
  simulasi juga lulus. Pengujian jarak fisik, pairing dihapus, dialog izin
  menu BLE dan ketahanan lama masih terbuka.
- Uji hilangnya izin, router mati, IP berubah, kredensial salah, reset,
  timeout, dan pemulihan tanpa menyembunyikan error.
- Pertahankan data stale/offline dengan sumber dan waktu yang jelas.

#### Identitas LAN persisten — desain prototipe internal (HOLD)

Keputusan terakhir: implementasi Secure Boot, flash/NVS encryption, dan
identitas PSA persisten tidak dilanjutkan untuk prototipe saat ini. Catatan di
bawah disimpan sebagai referensi, bukan tugas aktif.

- Sertifikat/kunci TLS perangkat dan kredensial akses perlu bertahan melewati
  reboot, dengan pin diberikan pertama kali lewat BLE yang terautentikasi.
  Jangan menerima pin baru dari jaringan secara otomatis. Setelah factory
  reset atau identitas berubah, minta pairing ulang yang aman.
- Untuk prototipe terisolasi, dipilih kunci software PSA di internal ESP32:
  kunci ECDSA non-ekspor dan kunci HMAC terpisah untuk token stabil. PSA ITS
  ESP-IDF 6.1.1 menyimpan key di namespace NVS `psa_its`; target secure
  mengaktifkan NVS encryption. Sertifikat publik berada di record NVS
  berversi. Ini belum menjadi bukti runtime atau rekomendasi produksi.
- Identitas persisten tidak menyelesaikan perubahan alamat IP. Rancang
  penemuan ulang lokal dan validasi pin secara terpisah; router dapat
  membatasi komunikasi lokal. Pastikan token tidak dikirim sebelum TLS
  berhasil memverifikasi identitas.
- Penyimpanan kunci privat dan token dalam NVS biasa tidak aman terhadap
  pembacaan flash. Pilihan prototipe memakai NVS encryption berbasis flash
  encryption; alternatif HMAC eFuse belum dipilih. Skema NVS dijelaskan
  [Espressif](https://docs.espressif.com/projects/esp-idf/en/v6.1/esp32s3/api-reference/storage/nvs_encryption.html).
  Layout `default_16MB` yang dipakai saat ini tidak memiliki partisi
  `nvs_keys`; skema HMAC berbeda dan memerlukan blok eFuse.
- Enkripsi penyimpanan saja tidak melindungi dari seluruh ancaman, termasuk
  firmware tidak tepercaya yang dapat berjalan di perangkat. Evaluasi secure
  boot, pembaruan, pencabutan identitas, migrasi data dan pemulihan terpisah.
  Pengaktifan eFuse/flash encryption dapat bersifat permanen dan membatasi
  flashing; tidak ada perubahan keamanan hardware tanpa rencana, pengujian,
  perangkat yang sesuai, dan persetujuan khusus pengguna.

#### Batas build dan persiapan S1

- Build Arduino yang menjadi baseline perangkat memakai Arduino-ESP32 4.0.0
  dan `default_16MB`. Tabel partisi hasil build itu hanya memiliki partisi
  `nvs`, tanpa `nvs_keys`; konfigurasi build tersebut menonaktifkan NVS
  encryption, flash encryption, secure boot, dan secure-element driver.
  Folder sketch Arduino tidak memiliki `partitions.csv` atau konfigurasi SDK
  sumber.
- Arduino-ESP32 mendukung tabel partisi khusus dari folder sketch, tetapi itu
  saja tidak mengaktifkan NVS encryption. Dokumentasi Arduino menyatakan
  perubahan Kconfig/`sdkconfig` memerlukan build Arduino lewat ESP-IDF;
  konfigurasi hasil build tidak boleh ditimpa manual dan dianggap berlaku.
- Jalur persiapan memakai target build ESP-IDF terpisah untuk Arduino sebagai
  komponen, dengan konfigurasi Kconfig dan tabel partisi khusus. Jalur secure
  dipisahkan dengan compile define; perilaku build Arduino normal dan partisi
  perangkat tidak berubah.
- Untuk skema NVS berbasis flash, Espressif mensyaratkan partisi `nvs_keys`
  bertanda `encrypted` dan flash encryption. Skema alternatif berbasis HMAC
  tidak memerlukan flash encryption, tetapi memakai blok eFuse HMAC. Keduanya
  memerlukan rancangan provisioning dan pemulihan; tidak ada eFuse yang
  dibakar pada tahap persiapan ini.
- Target terpisah
  [`idf_secure`](./SmartHub_TFT_BLE/idf_secure/README.md) kini lulus build
  dengan ESP-IDF 6.1.1 dan Arduino-ESP32 4.0.0. Build menghasilkan app dan
  bootloader bertanda tangan Secure Boot v2; konfigurasi juga mengaktifkan NVS
  encryption dan flash encryption mode development. Tabel khusus memakai
  offset `0x10000` untuk tabel partisi, `0x11000` untuk `nvs`, `0x16000` untuk
  `nvs_keys`, `0x17000` untuk OTA data, serta `0x20000`/`0x660000` untuk app
  slots. Ini hanya bukti build: tidak ada firmware di-flash, eFuse diubah,
  atau validasi perangkat/TFT dilakukan. Jalur persistensi identitas dan
  provisioning kini dikompilasi pada target ini, tetapi S1 belum selesai
  sebelum uji runtime dan pemulihan perangkat.
- Review source pada 12 Desember menemukan firmware aktif masih membuat kunci
  ECDSA PSA volatile, mengekspornya ke PEM di RAM untuk HTTPS, dan menghasilkan
  fingerprint serta token baru saat identitas dibuat. Build Arduino normal
  tetap memakai jalur tersebut. Target secure memakai PSA key ID, token HMAC
  terpisah, dan record sertifikat berversi. Sumber PSA ITS memakai NVS default;
  konfigurasi dan build sudah diverifikasi, tetapi persistensi reboot belum
  diuji pada perangkat. Rincian ada di [PROGRESS.md](./PROGRESS.md).
- Build secure terbaru juga mengompilasi pemeriksaan kebijakan recovery:
  penyimpanan kosong memulai provisioning; key orphan, record tidak valid,
  key READY yang hilang, dan atribut key yang tidak cocok ditolak; provisioning
  parsial dapat dilanjutkan. Pembacaan record membedakan key tidak ditemukan
  dari error NVS lain. Ini pemeriksaan source/build, bukan simulasi kehilangan
  daya atau bukti NVS terenkripsi bekerja di perangkat.
- Tes JVM Android `LocalWifiConfigTest` lulus (12 tes), termasuk pemeriksaan
  bentuk sesi LAN ter-pin dan klasifikasi mismatch pin. Ini tidak menguji
  handshake HTTPS maupun persistensi identitas di perangkat.
- Rujukan: [Arduino FAQ](https://docs.espressif.com/projects/arduino-esp32/en/latest/faq.html),
  [Arduino partition tables](https://docs.espressif.com/projects/arduino-esp32/en/latest/tutorials/partition_table.html),
  [ESP-IDF NVS encryption](https://docs.espressif.com/projects/esp-idf/en/stable/esp32s3/api-reference/storage/nvs_encryption.html),
  dan [ESP-IDF flash encryption](https://docs.espressif.com/projects/esp-idf/en/stable/esp32s3/security/flash-encryption.html).

#### Urutan rancangan S1 untuk direview (arsip, tidak aktif)

1. Identitas terdiri dari sertifikat publik, kunci privat perangkat, dan token
   akses LAN; identitas diberikan ke Android hanya melalui BLE terautentikasi.
   Token disimpan dan digunakan secara terpisah dari kunci penandatanganan.
2. Backend prototipe dipilih: PSA key ID pada internal ESP32; header HTTPS
   menyediakan `server_key` untuk merujuk kunci tanpa PEM privat. Persistensi
   dan pemulihan setelah reboot **belum diverifikasi di perangkat**. Jangan
   menganggap modul ATECC608B tersedia atau kompatibel hanya karena kandidat.
3. Record sertifikat aplikasi kini berversi dengan state provisioning/ready;
   provisioning parsial dapat dilanjutkan, sedangkan record tidak konsisten,
   key orphan, atau key yang hilang saat record ready menyebabkan startup gagal.
   Compile-time checks mencakup kebijakan transisi itu; error I/O NVS gagal
   tertutup. Uji NVS terhapus/korup dan kehilangan daya tetap diperlukan.
   Factory reset atau identitas berubah harus meminta pairing ulang dan
   pembaruan pin lewat BLE; jangan menerima pin baru dari jaringan otomatis.
4. Penemuan alamat lokal diperlakukan hanya sebagai kandidat lokasi, bukan
   bukti identitas. Batasi kandidat sesuai jaringan yang didukung, verifikasi
   pin TLS sebelum token dikirim, dan laporkan jika router menghalangi
   discovery. Tidak ada fallback HTTP atau penerimaan pin otomatis.
5. Uji awal dengan backend/identitas uji terisolasi: restart, data hilang atau
   rusak, mismatch pin, token dicabut, IP berubah, perangkat palsu, timeout
   dan pemulihan setelah daya hilang. Uji perangkat sesungguhnya terpisah dan
   tidak mengubah eFuse/flash encryption tanpa persetujuan khusus.
6. Pengguna menetapkan tidak ada board uji; hanya board utama tersedia dan
   jalur pemulihan sebelumnya belum siap. Paket recovery offline kini disiapkan
   di [`idf_secure/recovery_bundle`](./SmartHub_TFT_BLE/idf_secure/recovery_bundle/RECOVERY_README.md)
   dari build secure, tetapi belum diuji di perangkat. Isinya bukan jalur
   pemulihan terverifikasi: build menonaktifkan app rollback, slot OTA kedua
   belum berisi image recovery, dan UART ROM download tetap terbuka pada mode
   development.
7. Secure Boot akan menolak firmware Arduino yang tidak ditandatangani dengan
   kunci yang sama. Flash encryption mode development memberi kemungkinan
   recovery lewat UART, tetapi melemahkan perlindungan terhadap akses fisik.
   Simpan signing key secara offline terenkripsi dan jangan menghapus `nvs`/
   `nvs_keys` tanpa prosedur yang disetujui; kehilangan NVS berarti Wi-Fi dan
   identitas TLS harus diprovisikan ulang serta pin ponsel diperbarui lewat BLE.
   Jangan flash board utama atau jalankan perintah eFuse sebelum risiko,
   prosedur serial, dan pemulihan NVS disetujui secara terpisah.

**Gerbang:** pemeriksaan policy saat build lulus, lalu reboot/persistensi,
handshake HTTPS, provisioning ulang melalui BLE, dan skenario recovery diuji
serta dicatat. Karena tidak ada board uji, langkah hardware berikutnya tetap
ditahan sampai pengguna menyetujui penggunaan board utama dengan menerima risiko
eFuse dan kemungkinan harus memulihkan perangkat melalui UART. Indikator online
tidak boleh berasal hanya dari data lama tersimpan. Build saja tidak meluluskan
S1.

### S2 — Cloud: keamanan dan telemetri baca-saja

**Prasyarat:** P0 dan S1 untuk penyelesaian tahap. Pengembangan dan tes lokal
yang independen dapat berjalan lebih awal. Pembuatan akun/deploy memerlukan
persetujuan dan input pengguna.

- Tetapkan pemilik akun, biaya/kuota, identitas perangkat, penyimpanan dan
  rotasi token, pencabutan akses, CA/TLS, pembatasan akses, dan penanganan
  kehilangan jaringan. Tinjau risiko token firmware dan flash/NVS terlebih
  dahulu; jangan memakai rahasia penting pada prototipe yang belum dikuatkan.
- Tentukan kebijakan penyimpanan, penghapusan, dan akses data lokasi bersama
  pengguna; saat ini relay menyimpan lokasi terakhir tanpa batas waktu.
- Uji koneksi aman, status online/offline, lokasi yang diberi label sumber,
  reconnect dan reset menggunakan jaringan berbeda. Uji autentikasi gagal
  serta ketersediaan layanan tanpa menampilkan token.
- Pertahankan perintah kendaraan ditolak. Cloud saat ini hanya telemetri dan
  bukan pengganti semua fungsi BLE.
- Prototipe relay yang belum dideploy kini memvalidasi format dan pemisahan
  token, membatasi bidang telemetri, menolak data invalid dan menambahkan
  `Cache-Control: no-store`; tes unit dan integrasi lokal tercatat di progres.
  Ini belum menyelesaikan retensi lokasi, rotasi token, rate limiting, atau
  penyimpanan rahasia ESP32.
- Build Android berikutnya menolak pengiriman lokasi ponsel yang lebih dari
  lima menit atau bertimestamp masa depan ke ESP32. Ini tidak menghapus atau
  mencegah relay menerima kembali lokasi lama yang telah disimpan ESP32.
  Display firmware baru menunjukkan waktu sejak lokasi diterima, bukan umur
  pengukuran; penerimaan baru tidak membuktikan pengukuran baru. Kedua build
  belum diuji bersama perangkat.

**Gerbang:** deployment uji disetujui; kebijakan privasi dan keamanan dasar
disepakati; hasil WSS/TLS dan pemulihan dibuktikan di dua perangkat nyata.

### S3 — Android, navigasi, media, dan kualitas penggunaan

**Prasyarat:** pekerjaan UI dan tes dapat independen; transfer ke ESP32 perlu P0.

- Sempurnakan hierarki Home/Navigation/Spotify, aksesibilitas, teks error,
  izin, kondisi loading/offline, dan konsistensi bahasa.
- Uji pencarian, cuaca, rute, peta, pengiriman rute, notifikasi dan media
  dengan layanan/perangkat nyata; catat keterbatasan penyedia dan privasi.
- Tentukan kebutuhan navigasi berkelanjutan, rerouting dan perilaku offline.
  Rute OSRM saat ini memakai profil mobil dan tidak dijamin sesuai motor.
- Jalur OSRM sebelumnya mempertahankan rute jika POI gagal atau koridor lebih
  dari 50 km. Atas permintaan terbaru pengguna, layar navigasi berikutnya
  memakai Places dan Routes Google, bukan OSRM, untuk pencarian dan rute.
  Snapshot TFT bukan navigasi berkelanjutan dan tidak menyertakan POI OSM.
  APK dan firmware terkait berhasil dibangun serta dipasang/di-flash dengan
  persetujuan. Pencarian dan ringkasan rute Google dilaporkan berhasil pada
  ponsel; transfer BLE dilaporkan accepted. Pada saat itu TFT belum diuji;
  hasil uji panel berikutnya dicatat pada H1.
- Build sebelumnya memberi label titik peta sebagai lokasi terakhir ponsel
  beserta sumber dan waktu pengukurannya, bukan posisi kendaraan real-time;
  layar navigasi Google berikutnya tidak menampilkan peta tersebut.
  Pembaruan cuaca otomatis menolak lokasi bertimestamp masa depan, dan tampilan
  umur tidak lagi menyebut waktu masa depan sebagai baru saja. Perubahan ini
  telah dibangun dan unit test lulus, tetapi belum diuji pada ponsel;
  pembaruan cuaca manual tidak diubah.
- Kode berikutnya membatasi pengiriman ulang cuaca melalui BLE sampai kurang
  dari satu jam setelah Android mendapat respons cuaca. Label TFT menjelaskan
  usia sejak penerimaan, bukan waktu pengamatan cuaca. Respons yang sudah hampir
  satu jam dapat tetap ditampilkan sebelum timer TFT satu jam habis; ini belum
  membuktikan usia sebenarnya. Android dan firmware telah dibangun dan unit
  test Android lulus; keduanya belum diuji bersama perangkat.
- Tentukan dukungan versi Android; aplikasi saat ini memerlukan Android 15+.
- Kurangi ketergantungan UI pada detail BLE bila diperlukan, tanpa mengubah
  kontrak yang sudah berjalan sebelum ada tes kompatibilitas.

**Gerbang:** alur prioritas disetujui pengguna, izin dan kegagalan diuji,
serta tes dan build lulus; uji perangkat dicatat terpisah.

### S4 — Lokasi kendaraan yang sebenarnya

**Prasyarat:** S2 untuk pemantauan cloud; keputusan sensor dan suplai yang
sesuai pada H0/H2 untuk integrasi hardware.

- Sepakati apakah lokasi ponsel saat bersama kendaraan sudah cukup atau perlu
  sumber lokasi kendaraan independen. Nilai kebutuhan akurasi, interval,
  konsumsi daya, biaya data, jangkauan, privasi dan kondisi tanpa sinyal.
- Untuk kandidat GPS/GNSS dan koneksi seluler, verifikasi model, dukungan,
  konsumsi dan batasnya sebelum membeli atau mengintegrasikan.
- Rancang state fix valid/tidak valid, waktu fix, kualitas, data lama dan
  riwayat; jangan menamai proksi ponsel sebagai lokasi GPS kendaraan.
- Uji dulu di meja dan lingkungan terkendali; cakupan, akurasi, dan konsumsi
  perlu diukur, bukan dijanjikan dari spesifikasi.

**Gerbang:** sumber dan kebutuhan disepakati; data sumber/waktu tervalidasi;
uji kondisi kehilangan sinyal dan pemulihan terdokumentasi.

### S5 — Rilis dan pemeliharaan

**Prasyarat:** fitur yang masuk rilis telah melewati gerbang masing-masing.

- Tetapkan versi, changelog, backup, proses pemulihan dan cara melacak build
  yang terpasang. Saat ini folder proyek bukan repository Git.
- Rencanakan pengujian regresi, dependensi, sertifikat, kuota layanan, dan
  pembaruan yang dapat dipulihkan jika gagal.
- Review keamanan, privasi, aksesibilitas dan perilaku saat offline sebelum
  distribusi lebih luas. Tentukan kebutuhan background service dan dampak
  baterai sebelum menjanjikan pemantauan saat aplikasi ditutup.
- Dokumentasikan apa yang didukung, tidak didukung, dan cara melaporkan masalah.

**Gerbang:** kandidat rilis dan prosedur pemulihan teruji; tidak ada fitur
yang diklaim selesai hanya berdasarkan keberhasilan kompilasi.

## 7. Jalur hardware

### H0 — Inventaris dan batas listrik

**Prasyarat:** tidak menghalangi software independen.

- Konfirmasi board, panel, touch, modul yang benar-benar dimiliki, datasheet,
  alat ukur, sumber daya uji, dan kondisi terakhir. Pisahkan fakta dari
  spesifikasi penjual yang belum diverifikasi.
- ILI9488 SPI pernah menampilkan UI; identifikasi panel aktual sebelum
  menganggapnya sama dengan kandidat ST7793 paralel. Foto/spec terbaru dari
  pengguna cocok dengan ILI9488 SPI 480 x 320; kondisi dan tegangan panel
  tetap belum diuji.
- RC522 dan SW-420 tercatat sebagai kandidat; model dan batas breakout aktual
  tetap perlu diverifikasi. TP4056 bukan regulator 12 V ke 5 V.

**Gerbang:** identitas dan batas modul yang akan diuji diketahui; jika alat
ukur/proteksi tidak tersedia, pengujian kelistrikan ditunda.

### H1 — Pemulihan display dan touch di meja

**Prasyarat:** H0 untuk panel/alat yang digunakan; persetujuan untuk tindakan
fisik atau flash.

- **Status:** uji tampilan dasar, halaman/demo, satu rute BLE, dan navigasi
  swipe lulus pada pengujian meja. Serial menerima satu payload navigasi
  Android (`type=1`, 421 byte), dan pengguna mengonfirmasi rute tampil.
  Pembacaan mentah lima titik dan pemetaan koordinat di firmware dicatat di
  [PROGRESS.md](./PROGRESS.md). Pengguna menguji swipe kiri/kanan; Serial
  mencatat `TOUCH_PAGE 1, 2, 3, 2, 1`. Firmware yang memuat pemetaan dan
  navigasi touch berhasil di-flash ke COM8 dengan hash terverifikasi.
  Pemetaan adalah konstanta firmware, bukan kalibrasi NVS. VCC aktual,
  konsumsi daya, dan ketahanan jangka panjang belum diuji.
- Panel MSP3520 ILI9488 SPI cocok dengan antarmuka firmware. Manual modul
  menyebut VCC 3.3–5V dan sinyal logika 3.3V; gunakan pin header berlabel
  sesuai manual, bukan FPC panel mentah.
- Pengguna mengklarifikasi bacaan 4.67 V berasal dari pin 5V-GND ESP32, bukan
  TFT. Pengguna kemudian melaporkan 3.25 V antara VCC-GND TFT saat VCC dan LED
  memakai 3.3V. Ini adalah bacaan tegangan, bukan konsumsi daya atau arus.
- Pengguna melaporkan 3.28 V pada pin 3V3-GND ESP32 saat TFT tetap menyala.
  Selisih terhadap bacaan VCC-GND TFT adalah 0.03 V; konsumsi arus belum diukur.
- Tinjau laporan terakhir layar gelap dan hasil lama saat TFT pernah berfungsi.
  Periksa kondisi fisik dan firmware tanpa menganggap salah satunya penyebab.
- Swipe kiri/kanan untuk mengganti halaman tersedia dan telah diuji di meja.
  Fungsi ini belum diuji saat kendaraan digunakan; batasi pengujian ke kondisi
  berhenti dan jangan menganggapnya sebagai kontrol berkendara.
- Evaluasi keterbacaan dan kemudahan penggunaan tanpa menuntut interaksi yang
  mengalihkan perhatian saat berkendara.

**Gerbang:** hasil visual dan kondisi pengujian dicatat; navigasi swipe
terverifikasi di meja, bukan untuk penggunaan saat berkendara.

### H2 — Daya dan sensor pada lingkungan uji

**Prasyarat:** H0; H1 bila memakai display; alat dan pendamping kompeten bila
pengukuran kelistrikan diperlukan.

- Susun anggaran daya berdasarkan pengukuran: kondisi aktif, radio, layar,
  standby, dan kandidat modul. Nilai pengaruh panas, keandalan, serta baterai
  saat parkir sebelum memilih komponen.
- Bacaan tegangan meja telah mencakup ESP32 5V, ESP32 3V3, dan VCC TFT. Jangan
  berpindah ke mode arus sebelum memastikan jack, sekring, dan prosedur ukur
  seri yang sesuai dengan multimeter aktual.
- Tinjau kebutuhan perlindungan dan kesesuaian komponen untuk lingkungan
  otomotif bersama teknisi kompeten; spesifikasi modul meja bukan bukti
  kelayakan kendaraan.
- Bila sensor dipilih, mulai dari pembacaan/telemetri terpisah; uji data
  invalid, gangguan dan false positive. RFID UID saja bukan autentikasi kuat.

**Gerbang:** kebutuhan, hasil ukur, proteksi dan risiko ditinjau; tidak ada
integrasi kendaraan hanya berdasarkan hasil simulasi atau listing produk.

### H3 — Integrasi kendaraan yang ditinjau

**Prasyarat:** H2 serta S2 dan/atau S4 bila cloud dan/atau lokasi termasuk
dalam integrasi; telaah teknisi kompeten dan persetujuan pengguna.

- Tinjau rancangan daya, proteksi, enclosure, lingkungan, pemasangan, dampak
  ke sistem bawaan dan prosedur pemulihan bersama profesional.
- Mulai dari fungsi pemantauan yang telah disetujui; jangan mengubah atau
  melewati fitur keselamatan bawaan kendaraan.
- Gejala lampu berkedip dan sistem pengisian perlu diagnosis tersendiri;
  proyek SmartHub tidak dianggap sebagai perbaikannya.

**Gerbang:** review profesional dan hasil pengujian terawasi terdokumentasi.

### H4 — Ketahanan dan pemakaian

**Prasyarat:** H3, S5, dan persetujuan sesuai lingkungan uji.

- Susun rencana uji ketahanan, daya standby, reset, jaringan, suhu, getaran,
  air/debu, konektor, dan keamanan fisik dengan batas penerimaan yang disetujui
  berdasarkan komponen aktual.
- Catat kegagalan, tindakan koreksi, dan regresi. Jangan menyatakan sistem siap
  pakai harian sebelum semua gerbang dan review yang relevan terpenuhi.

## 8. Keputusan terbuka

| Keputusan | Perlu diputuskan sebelum |
|---|---|
| Versi perangkat yang menjadi baseline uji | P0 |
| Cara pemulihan sesi HTTPS dan arti indikator online | S1 |
| Akun, kuota, token, CA, retensi dan penghapusan lokasi cloud | S2 |
| Rentang versi Android dan kebutuhan background | S3/S5 |
| Lokasi proksi ponsel atau GPS/GNSS kendaraan | S4 |
| Model panel, alat ukur, suplai dan modul aktual | H0–H2 |
| Kebutuhan daya, review otomotif dan lingkungan pemasangan | H2–H4 |

Dokumen ini adalah rencana kerja dan bukan persetujuan otomatis untuk flash,
deployment, perubahan hardware, atau pemasangan pada kendaraan.

# Rulebook Global SmartHub

Aturan lintas proyek untuk pekerjaan aplikasi Android, firmware ESP32, relay,
pengujian, dan dokumentasi SmartHub. Dokumen khusus tetap menjadi acuan detail
untuk bidangnya masing-masing.

## 1. Urutan acuan

1. Instruksi platform dan keselamatan, serta instruksi atau persetujuan
   eksplisit pengguna.
2. Rulebook ini untuk cara kerja lintas proyek.
3. [AGENTS.md](./AGENTS.md) untuk routing skill dan aturan kerja agen.
4. Dokumen khusus: [ROADMAP.md](./ROADMAP.md) untuk scope dan urutan aktif,
   [DESIGN.md](./DESIGN.md) untuk UI Android,
   [HARDWARE_PLAN.md](./HARDWARE_PLAN.md) untuk inventaris dan batas hardware,
   serta README komponen untuk perilaku komponen tertentu.
5. [PROGRESS.md](./PROGRESS.md) untuk bukti dan keputusan historis. Catatan
   progres bukan instruksi baru kecuali keputusan tersebut juga tercatat pada
   dokumen acuan yang sesuai.

Dokumen yang lebih spesifik mengatur detail dalam lingkupnya, tetapi tidak
menghapus persetujuan, batas keselamatan, atau instruksi pengguna yang lebih
tinggi. Jika dua acuan aktif bertentangan atau scope tidak jelas, jangan
memilih diam-diam. Jelaskan konflik dan tanyakan bila pilihan tersebut
mengubah scope, perilaku, atau risiko. Perbaiki dokumen sumber setelah
keputusan dibuat.

## 2. Pikirkan sebelum coding

- Nyatakan asumsi yang memengaruhi hasil. Jika ada beberapa tafsir, sebutkan
  perbedaannya; jangan memilih diam-diam.
- Jelaskan tradeoff atau pendekatan yang lebih sederhana bila itu membantu
  keputusan.
- Tanyakan jika ketidakjelasan mengubah scope, perilaku, keselamatan, atau
  hasil yang bisa diterima. Untuk pekerjaan sepele, gunakan pertimbangan
  sendiri dan lanjutkan tanpa memperlambat pengguna.
- Jangan menutupi kebingungan atau mengubah asumsi menjadi fakta.

## 3. Utamakan kesederhanaan

- Buat perubahan terkecil yang benar-benar memenuhi permintaan.
- Jangan menambah fitur, abstraksi sekali pakai, konfigurasi, atau
  kemungkinan masa depan yang tidak diminta.
- Jangan menambah penanganan error untuk kondisi yang memang tidak mungkin.
  Error yang dapat terjadi harus tetap terlihat melalui pola error proyek,
  bukan diabaikan atau diubah menjadi hasil sukses palsu.
- Jika solusi terasa lebih rumit daripada masalahnya, sederhanakan sebelum
  menyelesaikannya.

## 4. Perubahan bedah

- Setiap perubahan harus dapat ditelusuri langsung ke permintaan pengguna.
- Saat mengedit, ikuti pola dan format yang sudah ada. Jangan merapikan,
  memfaktorkan ulang, atau mengubah bagian sekitar yang tidak terkait.
- Jangan menghapus kode mati atau perubahan lama milik pengguna. Jika
  menemukan masalah yang tidak terkait, laporkan tanpa mengubahnya.
- Hapus hanya import, variabel, atau fungsi yang menjadi tidak terpakai akibat
  perubahan sendiri.
- Jangan menimpa atau membuang perubahan pengguna yang sudah ada.

## 5. Eksekusi berorientasi hasil

- Ubah permintaan menjadi kriteria keberhasilan yang dapat diperiksa.
- Untuk pekerjaan multi-langkah, berikan rencana singkat dengan cara
  memverifikasi setiap tahap.
- Untuk bug, utamakan tes yang mereproduksi kegagalan sebelum memperbaikinya.
  Untuk refaktor, pastikan perilaku yang ada tetap lulus.
- Jalankan pemeriksaan terkecil yang mencakup perubahan. Ulangi perbaikan dan
  validasi sampai kriteria tercapai atau hambatan dilaporkan dengan jelas.
- Pisahkan klaim kode selesai, build lulus, flash berhasil, dan fitur bekerja
  pada perangkat. Jangan mengklaim bukti yang tidak diperoleh.
- Untuk perubahan dokumentasi saja, tes tidak diperlukan kecuali ada
  pemeriksaan dokumentasi khusus.

## 6. Batas proyek SmartHub

- Gunakan [ROADMAP.md](./ROADMAP.md) sebagai sumber scope dan prioritas kerja
  terkini. Sasaran lama di README atau catatan historis tidak otomatis menjadi
  pekerjaan aktif.
- Scope saat ini berfokus pada pemantauan sensor saat parkir. Navigasi ditahan
  kecuali pengguna meminta melanjutkannya.
- Fitur sensor bersifat baca-saja. Getaran adalah indikasi dugaan gerakan,
  RFID hanya diagnostik, dan GPS ponsel tidak boleh disebut sebagai GPS
  kendaraan. Jangan tampilkan UID RFID atau koordinat kendaraan dalam ringkasan
  status Android.
- Jangan implementasikan kontrol starter, kontak, atau immobilizer, dan jangan
  mengubah atau melewati fitur keselamatan kendaraan.
- Verifikasi model board, pinout, tegangan, dan level sinyal sebelum
  menetapkan wiring atau menghubungkan modul. Datasheet chip atau modul serupa
  tidak membuktikan spesifikasi breakout yang dimiliki.
- Rencana hardware adalah konsep, bukan skema wiring, BOM final, atau izin
  pemasangan ke kendaraan. Jangan menetapkan nilai daya, sekring, atau kabel
  tanpa dasar teknis yang sesuai.
- Setiap flash ESP32 memerlukan persetujuan pengguna. Jelaskan terlebih dahulu
  instalasi, perubahan konfigurasi nyata, penggunaan akun, deployment, atau
  tindakan fisik yang memerlukan persetujuan.
- Jangan menyimpan password, token, API key, isi notifikasi, atau koordinat
  pribadi di log maupun dokumentasi bersama.

## 7. Aturan UI Android

- Sebelum mengubah UI, baca [DESIGN.md](./DESIGN.md) dan ikuti routing
  antislop dari [AGENTS.md](./AGENTS.md).
- Jangan menampilkan fitur, status, data, atau kesegaran yang belum dibuktikan
  oleh implementasi dan sumber datanya. Bedakan sumber dan umur data bila
  relevan.
- Pertahankan state kosong, memuat, kedaluwarsa, dan error yang jujur, serta
  perilaku aksesibilitas dan interaksi yang sudah ditetapkan di DESIGN.md.
- Jangan menyimpulkan bahwa sensor diam, kendaraan aman, atau sistem aktif
  hanya karena belum ada event yang diterima.

# Checklist Revisi Penguji — TA LaporPak!

Sumber: catatan penguji (diketik ulang oleh Volt) dan laporan `TA_LaporPak_Prayoga_revisi.docx` (7 Des 2026).
Status: ⬜ belum · 🟨 sedang dikerjakan · ✅ selesai · ❓ perlu keputusan / konfirmasi dosen.

## Ringkasan

| # | Poin | Area | Dokumen | Kode | Status |
|---|---|---|---|---|---|
| 1 | Latar belakang + referensi ilmiah | Laporan | Bab 1.1, Bab 2.1, Daftar Pustaka | – | ⬜ |
| 2 | Rumusan masalah ↔ identifikasi masalah | Laporan | Bab 1.2, 1.3, 1.5.1, 5.1 | – | ⬜ |
| 3 | PIECES berdasar kondisi nyata instansi | Laporan | Bab 3.2, 3.5 (Tabel 3.1), 1.4 poin 5 | – | ❓ |
| 4 | Proses bisnis as-is/to-be, use case as-is | Laporan | Bab 3.4, 3.7.2, 3.7.3 | – | ⬜ |
| 5 | Struktur DB + ERD sesuai kaidah | Basis data | Bab 3.7.5 (Gbr 3.6), 4.1.2 (Tabel 4.1–4.4) | skema Firestore | ⬜ |
| 6 | Tipe data timestamp dokumen ↔ DB | Basis data | Bab 4.1.2, Tabel 4.2–4.4 | model data, Cloud Functions | 🟨 (kode selesai di `revisi/3-timestamp`; dokumen belum) |
| 7 | Verifikator pendaftaran, penunjukan petugas, riwayat ⚠️ | Aplikasi | Bab 1.4, 3.6.1, 3.7, 3.8, 4.2 | halaman admin, register, detail laporan, riwayat | ⬜ (arah sudah diputuskan) |
| 8 | Self-assignment → **diganti penunjukan** | Aplikasi | Bab 1.4, 1.5.2, 2.1, 3.4, 3.5, 3.6.1, 3.7.2–3.7.5, 3.8.4–3.8.5, 4.1.2, U07–U08 | detail laporan, antrean, rules, Cloud Functions | 🟨 (klaim dihapus, tunjuk sederhana via transaksi klien; sisa di Prompt 4) |
| 9 | RBAC + privilege escalation | Aplikasi | Bab 2.2.3, 4.1.3 (Tabel 4.5), 5.1 poin 2, 5.2 poin 5 | `firestore.rules`, `storage.rules`, Cloud Functions, `tests/` | 🟨 (inti selesai, h anonim penuh selesai di Prompt 2; j/l → Prompt 5) |
| 10 | Ganti nama aplikasi → **SIPADU** | Aplikasi | Seluruh dokumen, poster, slide | `app_name`, TopAppBar, ikon, teks notifikasi (paket tetap) | ⬜ |

## Keputusan Volt (8 Des 2026)

| Keputusan | Berdampak ke poin |
|---|---|
| Objek penelitian: **Kelurahan Bukit Duri** (Kec. Tebet, Jakarta Selatan) | 1, 2, 3, 4, 10 |
| Peran: **Admin = Lurah**, **Pengawas = Ketua RW**, **Petugas = Ketua RT**, Warga = warga kelurahan | 4, 5, 7, 8, 9 |
| Self-assignment dihapus; petugas (RT) **ditunjuk oleh Pengawas (RW) atau Admin (Lurah)** | 7, 8, 9 |
| Halaman Admin untuk membuat user | 7, 9 |
| Pendaftaran warga menambahkan **NIK** (16 digit, unik) | 5, 6, 7, 9 |
| **Cakupan wilayah**: RW dan RT hanya mengelola laporan di wilayahnya sendiri; Lurah seluruh kelurahan | 5, 7, 8, 9 |
| NIK **tidak** diverifikasi Lurah; verifikasi pendaftaran cukup sampai **Ketua RW** (mengaktifkan akun warga di RW-nya) | 7a, 9 |
| **Lurah boleh memverifikasi hasil** penanganan, selain RW | 8, 9 |

Pembacaan jawaban "cukup sampai pengawas": Ketua RW yang mengaktifkan akun warga baru di RW-nya, Lurah tidak terlibat.
Kalau maksudnya tidak ada verifikasi akun sama sekali, cukup hapus `statusAkun` dan langkah 7a yang terkait.

Masih terbuka:
- Izin penelitian ke Kelurahan Bukit Duri (surat dari kampus) dan jadwal wawancara.
- Data wilayah sudah jelas: 12 RW, masing-masing 12 RT (144 RT). Nomor RT berulang antar-RW, jadi RT selalu diidentifikasi dengan `rw`+`rt`.

### Bab yang perlu ditulis ulang karena keputusan di atas

| Bab | Perubahan |
|---|---|
| Abstrak / Abstract | Objek kelurahan, 4 peran, penunjukan, NIK |
| 1.1 Latar belakang | Tambah kondisi nyata pengaduan di kelurahan (hasil observasi/wawancara), tetap didukung jurnal (poin 1) |
| 1.2, 1.3 | Identifikasi masalah dari kelurahan; RM baru (poin 2) |
| 1.4 poin 2 dan 5 | 4 peran dengan jabatan; objek bukan lagi "tidak pada instansi tertentu" |
| 1.5, 1.6.1 | Tujuan/manfaat menyebut kelurahan; metode pengumpulan data **tambah observasi dan wawancara** (data primer) |
| 2.1, Tabel 2.1, 2.2.3 | Hapus "klaim dan persetujuan tugas"; contoh RBAC dengan Lurah/RW/RT |
| 3.1 | Ganti "gambaran umum sistem" menjadi **profil kelurahan + struktur organisasi** (yang semula "digantikan", kini ada) |
| 3.4, 3.5 | As-is/to-be dan PIECES berbasis kelurahan (poin 3, 4) |
| 3.6.1, 3.7.x, 3.8 | Kebutuhan dan diagram dengan aktor Admin; penunjukan; form daftar dengan NIK; halaman Admin |
| 4.1.2–4.1.4 | Skema baru (NIK, admin, riwayatStatus, timestamp), rules baru, tangkapan layar baru |
| 4.2 | Skenario U01, U07, U08 diubah; tambah skenario admin, NIK, RBAC |
| 5.1, 5.2 | Kesimpulan menjawab RM baru; saran keamanan yang sudah dikerjakan dihapus |

Urutan kerja yang disarankan: 9 → 6 → 7/8 → 5 → 1–4 (paralel, murni tulisan) → 10 (terakhir, setelah semua bab final).

---

## Laporan tugas akhir

### 1. Latar belakang — dukung dengan referensi penelitian ilmiah terdahulu ⬜

**Kondisi sekarang (Bab 1.1):** paragraf 2 sudah mengutip Rifki & Sutaji (2024) dan Khairudin dkk. (2024),
tetapi paragraf 3 bertumpu pada artikel situs Ombudsman (Apriyanto 2020, Saputri 2025), yang bukan artikel jurnal.
Paragraf 4 (pengembangan Android) tanpa sitasi.

**Langkah:**
- [ ] Untuk setiap klaim masalah di Bab 1.1, pastikan minimal satu sitasi **jurnal/prosiding** (bukan hanya situs).
- [ ] Manfaatkan sumber yang sudah ada di Daftar Pustaka tetapi belum dipakai di 1.1: Pakaya dkk. (2023, PIECES pada LAPOR),
      Pratama dkk. (2025, efektivitas LAPOR Tanjungpinang), Sahirah dkk. (2021, LAPOR Diskominfo Bandung),
      Nugraha dkk. (2021), Eriyani dkk. (2019), Darmawan dkk. (2019), Rasapta (2024), Young dkk. (2021, anonimitas).
- [ ] Tambahkan sitasi untuk paragraf "pengembangan aplikasi Android" (mis. Sumarno & Mubarok 2021, Karim & Fachrie 2024).
- [ ] Biarkan Ombudsman sebagai pendukung, bukan satu-satunya dasar.
- [ ] Cek ulang aturan "maksimal 7 tahun" (Bab 1.6.1): sumber 2019 masih masuk jika acuan 2026.

**Cek kode (8 Des 2026):** tidak berkaitan dengan kode.

### 2. Rumusan masalah — bentuk pertanyaan, mengacu ke identifikasi masalah ⬜

**Kondisi sekarang:** 5 identifikasi masalah (IM1–IM5), 4 rumusan masalah (RM1–RM4). RM sudah berbentuk pertanyaan
"Bagaimana...", tetapi berupa pertanyaan teknis implementasi dan tidak merujuk eksplisit ke IM.

| IM (Bab 1.2) | Dicakup RM sekarang? |
|---|---|
| IM1 Harus datang ke kantor, jalur birokrasi sulit | RM1 (sebagian) |
| IM2 Warga tidak tahu perkembangan | RM1, RM3 |
| IM3 Tidak jelas siapa yang menangani & memverifikasi | RM2 (sebagian, hanya sebagai RBAC) |
| IM4 Waktu penyelesaian & status tidak dikomunikasikan | RM3 |
| IM5 Rasa aman pelapor (anonim) | RM4 |

**Langkah:**
- [ ] Tulis ulang RM sehingga tiap RM dibuka dengan masalahnya, contoh: "Bagaimana aplikasi dapat memungkinkan warga
      menyampaikan pengaduan tanpa datang ke kantor (IM1)...?"
- [ ] Pastikan **setiap IM terjawab oleh minimal satu RM**, dan setiap RM menyebut IM yang dirujuk (boleh tabel pemetaan).
- [ ] IM3 sebaiknya punya RM tersendiri tentang penugasan + verifikasi (sekaligus menjadi dasar poin 7–8).
- [ ] Selaraskan Tujuan (1.5.1) dan Kesimpulan (5.1) dengan RM baru, satu-ke-satu.

**Cek kode (8 Des 2026):** tidak berkaitan langsung dengan kode. Catatan untuk RM2/IM3: kode saat ini belum menegakkan
pembagian kewenangan di server (lihat Cek kode poin 9), jadi kesimpulan 5.1 tidak boleh mengklaim RBAC sudah aman sebelum poin 9 selesai.

### 3. Analisis PIECES — perbaiki susunan, dasarkan pada kondisi nyata di instansi ❓

**Kondisi sekarang:** Tabel 3.1 berisi masalah dari penelitian terdahulu (bukan instansi nyata). Bab 1.1, 1.4 poin 5,
dan 3.1 menyatakan penelitian **tidak** dilakukan di instansi tertentu. Ini bertentangan langsung dengan permintaan penguji.

**Keputusan Volt:** objek penelitian adalah **Kelurahan Bukit Duri**, Kecamatan Tebet, Jakarta Selatan. Opsi "tetap prototipe umum" ditinggalkan.
Disarankan tetap dikonfirmasi ke dosen pembimbing karena ini mengubah metode pengumpulan data.

**Langkah:**
- [ ] Urus izin penelitian ke kelurahan; tentukan narasumber: Lurah (atau staf kelurahan), minimal 1 Ketua RW, 1–2 Ketua RT, beberapa warga.
- [ ] Observasi dan wawancara: bagaimana warga mengadu sekarang (lisan ke RT, grup WhatsApp, datang ke kantor kelurahan, kotak saran?),
      siapa meneruskan ke siapa, bagaimana dicatat, berapa lama, bagaimana warga tahu hasilnya. Catat angka bila ada
      (jumlah aduan per bulan, contoh aduan yang terlambat/hilang).
- [ ] Susun ulang Tabel 3.1 per aspek dengan kolom: *Kondisi saat ini di kelurahan (+ sumber: wawancara/observasi)* → *Masalah* → *Solusi pada aplikasi*.
- [ ] Bedakan Control (akuntabilitas, siapa yang bertanggung jawab, keamanan data warga/NIK) dan Efficiency (waktu, tenaga, kertas) agar tidak tumpang tindih.
- [ ] Setiap baris PIECES ditautkan ke IM (poin 2) dan ke kebutuhan fungsional di 3.6.1.
- [ ] Literatur (Rifki & Sutaji, Khairudin dkk., dst.) tetap dipakai sebagai pembanding, bukan sumber utama kondisi.
- [ ] Lampirkan pedoman wawancara, ringkasan hasil, dan surat izin/keterangan penelitian.

**Cek kode (8 Des 2026):** tidak berkaitan dengan kode. Untuk baris Control: kode saat ini tidak mencatat siapa mengubah
status dan kapan (tidak ada log/riwayat), jadi klaim "akuntabilitas" di Tabel 3.1 lama belum didukung implementasi.

### 4. Analisis sistem — proses bisnis as-is & to-be, use case as-is dengan aktor ⬜

**Kondisi sekarang:** as-is hanya Flowchart 3.1 (alur konvensional dari literatur), tanpa use case as-is.
To-be ada sebagai Use Case 3.3, Activity 3.4, dan State 3.5.

**Langkah:**
- [ ] Bab 3.4 dipecah menjadi **3.4.1 Proses Bisnis Berjalan (as-is)** dan **3.4.2 Proses Bisnis Usulan (to-be)**.
- [ ] As-is: activity diagram ber-swimlane dengan aktor kelurahan: **Warga, Ketua RT, Ketua RW, Lurah/staf kelurahan**.
      Urutan langkah nyata diisi dari hasil wawancara (poin 3). **TODO** isi setelah observasi.
- [ ] **Use case diagram as-is**: aktor-aktor di atas + use case manual (menyerahkan surat, mencatat di buku agenda,
      mendisposisi, menindaklanjuti, menanyakan status). Tambah tabel deskripsi singkat per aktor.
- [ ] To-be: activity diagram 3.4 dengan swimlane Warga, Sistem, Ketua RT (Petugas), Ketua RW (Pengawas), Lurah (Admin):
      daftar dengan NIK → lapor → RW/Lurah menunjuk RT → RT menangani → RW memverifikasi → selesai.
- [ ] Use case to-be: tambah aktor Admin (Lurah) dengan use case Kelola Akun, Tunjuk Petugas, Pantau Semua Laporan;
      Pengawas (RW) dengan Tunjuk Petugas, Verifikasi Hasil; hapus Klaim Tugas dari Petugas.
- [ ] Tambah tabel perbandingan as-is vs to-be per langkah (siapa, apa, media, bukti).

**Cek kode (8 Des 2026):** alur di kode (`DetailLaporanScreen.kt`, `WorkflowActionSection`) masih alur lama 5 status:
`Menunggu` → (Petugas "Ambil Tugas Ini") `Menunggu ACC Tugas` → (Pengawas "Setujui Penugasan Petugas") `Diproses` →
(Petugas kirim bukti) `Menunggu Verifikasi` → (Pengawas) `Selesai` atau kembali `Diproses`. Cocok dengan Activity 3.4/State 3.5
versi 7 Des. Tidak ada aktor Admin di UI: `admin` diperlakukan seperti warga (`MainScreen.kt`, cabang `else`).

---

## Basis data

### 5. Struktur basis data dan ERD sesuai kaidah ⬜

**Kondisi sekarang:** Gambar 3.6 "Rancangan Basis Data Cloud Firestore" (diagram koleksi), Tabel 4.1–4.4.
Firestore bersifat NoSQL, tetapi penguji meminta notasi ERD.

**Langkah:**
- [ ] Buat **ERD konseptual** dengan satu notasi konsisten (Crow's Foot disarankan): entitas USERS, LAPORAN, KOMENTAR,
      NOTIFIKASI (+ RIWAYAT_STATUS dari poin 7c; role kini termasuk admin).
- [ ] Tulis kardinalitas eksplisit, misalnya:
      USERS 1—0..N LAPORAN (sebagai pelapor) · USERS 0..1—0..N LAPORAN (sebagai petugas) ·
      USERS 0..1—0..N LAPORAN (sebagai pengawas penunjuk) · USERS (admin) 1—0..N USERS (createdBy) · LAPORAN 1—0..N KOMENTAR · USERS 1—0..N KOMENTAR ·
      USERS 1—0..N NOTIFIKASI · LAPORAN 1—0..N NOTIFIKASI · LAPORAN 1—1..N RIWAYAT_STATUS.
- [ ] Atribut USERS bertambah: `nik` (unik, 16 digit; secara fisik disimpan terpisah, lihat poin 7a), `aktif`, `createdBy`,
      `rw`, `rt`, `statusAkun`. Di ERD tulis NIK sebagai atribut unik (candidate key), PK tetap `uid`.
- [ ] Tandai PK dan FK pada setiap entitas. Perbaiki tabel spesifikasi: komentar dan notifikasi juga punya FK
      ke induknya (`laporanId`, `uid`) walau tersimpan lewat path; tulis itu sebagai FK, bukan hanya "melalui path".
- [ ] Tambah paragraf pemetaan ERD → Firestore (entitas = koleksi, relasi 1:N = subkoleksi atau field referensi).
- [ ] Pertimbangkan apakah `namaPelapor`, `namaPengirim`, `role` di komentar adalah denormalisasi; jelaskan alasannya
      (Firestore tanpa JOIN) agar tidak dianggap melanggar normalisasi.
- [ ] Setelah poin 6–9 selesai, perbarui Gambar 3.6 dan Tabel 4.1–4.4 sesuai skema final.

**Cek kode (8 Des 2026):**
- Koleksi yang benar-benar dipakai: `users`, `users/{uid}/notifikasi`, `laporan`, `laporan/{id}/komentar`. Tidak ada koleksi lain.
- Field di kode yang **tidak ada** di Tabel 4.1–4.4: `users.profilePicUrl` (ProfilScreen), `komentar.fotoProfil` (salinan URL foto profil pengirim, denormalisasi).
- `laporan.approvedPengawasId` memang ditulis (aksi `APPROVE_ALOKASI`); `assignedPetugasId` ditulis saat klaim.
- `users.fcmToken` tidak ditulis saat registrasi (hanya `nama`, `email`, `role`); diisi belakangan dengan `update`.
- Tidak ada kelas model Kotlin untuk entitas (dokumen dibaca sebagai `Map<String, Any>`), kecuali `Notifikasi` di `HomeScreen.kt`.
  Untuk ERD, sumber kebenaran skema adalah penulisan dokumen di layar-layar tersebut.
- Denormalisasi yang perlu dijelaskan: `laporan.namaPelapor`, `komentar.namaPengirim`, `komentar.role`, `komentar.fotoProfil`
  (semuanya disalin saat menulis, tidak diperbarui bila profil berubah).

### 6. Tipe data waktu — cocokkan dokumen dengan implementasi 🟨

**Kondisi sekarang (Bab 4.1.2):** `laporan.timestamp` dan `komentar.timestamp` bertipe **Long**, `notifikasi.timestamp`
bertipe **Timestamp**. Tidak ada field waktu perubahan status. Satuan Long (ms/detik) tidak disebut.

**Langkah kode:** (branch `revisi/3-timestamp`, 8 Des 2026)
- [x] Cek di kode: tipe sebenarnya di model data Kotlin, di penulisan dokumen, dan di Cloud Functions (lihat "Cek kode" di bawah).
- [x] Diseragamkan ke Firestore **`Timestamp`** waktu server. Tidak ada lagi field `timestamp` maupun waktu bertipe Long:
      - `laporan.createdAt`, `laporan.updatedAt`: diisi `createLaporan` (Admin SDK `FieldValue.serverTimestamp()`).
      - `komentar.createdAt`: diisi `kirimKomentar`.
      - `notifikasi.createdAt`: diisi Cloud Functions.
      - `users.createdAt`: diisi klien saat daftar dengan `FieldValue.serverTimestamp()`.
      - `assignedAt`, `verifiedAt`: sudah `serverTimestamp()` sejak poin 9.
      - `laporanPrivat.createdAt`, `komentarPrivat.createdAt`: sudah Timestamp (Prompt 2).
      - `verifiedAkunAt` disiapkan di skema untuk Prompt 5.
- [x] Rules:
      - `users` create mewajibkan `createdAt == request.time`.
      - Setiap transisi `laporan` mewajibkan `updatedAt == request.time` (helper `hanyaBerubah` selalu menambahkan `updatedAt`).
      - `createdAt` tidak pernah ada di daftar field yang boleh berubah, jadi tidak bisa diubah siapa pun, termasuk Lurah.
      - `assignedAt`/`verifiedAt == request.time` (sejak poin 9).
      - Waktu dari jam HP (`Timestamp.now()` atau Long) ditolak.
- [x] `updatedAt` pada laporan: setiap transisi status dan pengisian `imageUrl` memperbaruinya. `ubahStatus` di `DetailLaporanScreen`
      menambahkannya otomatis. Riwayat perubahan status per kejadian tetap di poin 7 (`riwayatStatus`, Prompt 6).
- [x] Query: `orderBy("timestamp")` → `orderBy("createdAt")` di:
      - `DaftarLaporanScreen` dan `RiwayatScreen` (DESC);
      - `DetailLaporanScreen` untuk komentar (ASC);
      - `HomeScreen` untuk notifikasi (DESC);
      - `util/LaporanSaya.kt` (`laporanPrivat`, DESC).

      Indeks komposit `rw`/`assignedPetugasId` + `createdAt DESC`.
- [x] Tampilan: `util/Waktu.kt` memformat semua tanggal di zona **Asia/Jakarta (WIB)** dengan format Indonesia, contoh `8 Des 2026, 14.30 WIB`
      (`SimpleDateFormat` + `Locale("id","ID")`; tidak memakai `java.time` karena minSdk 24). Tanggal tampil di:
      - kartu Riwayat dan Daftar ("Dikirim …");
      - Detail: Dikirim, Ditunjuk, Diverifikasi, Terakhir diperbarui;
      - tiap komentar;
      - notifikasi (sebelumnya mengikuti zona HP).

      Snapshot dibaca dengan `ServerTimestampBehavior.ESTIMATE` agar tidak muncul null sesaat setelah menulis.
- [x] `data class Notifikasi`: `timestamp` → `createdAt: Timestamp?`.
- [x] Migrasi data uji lama: `tests/scripts/migrasi-waktu.js`.
      - `laporan.timestamp` (Long) → `createdAt`; `updatedAt` diisi waktu terbaru dari createdAt/assignedAt/verifiedAt.
      - `komentar.timestamp` → `createdAt`; `notifikasi.timestamp` → `createdAt`.
      - `users.createdAt` diisi dari waktu pembuatan akun di Firebase Auth.
      - Field `timestamp` dihapus.
      - Default dry-run, terkunci ke emulator, idempoten. Sudah diuji otomatis di emulator; **belum dijalankan ke project asli**.
      - Urutan ke project asli: `migrasi-laporan-privat.js` dulu, lalu `migrasi-waktu.js`.
- [x] Tes:
      - `npm run test:rules`: **121 lolos, 2 todo**, termasuk 13 tes `[waktu]`. Pada rules Prompt 2 tes yang sama: 10 gagal (kewajiban
        `createdAt`/`updatedAt` waktu server belum ada; larangan mengubah `createdAt` sebenarnya sudah berlaku lewat daftar field).
      - `npm run test:functions`: **22 lolos**, termasuk `waktu.test.js`: tipe Timestamp tanpa Long; urutan laporan DESC, komentar ASC,
        dan notifikasi DESC lewat query yang sama dengan aplikasi; migrasi waktu.

**Tipe data final untuk Tabel 4.1–4.4** (field waktu; field lain sesuai poin 5/9 dan Prompt 2):

| Tabel | Koleksi | Field | Tipe | Diisi oleh | Keterangan |
|---|---|---|---|---|---|
| 4.1 | `users` | `createdAt` | Timestamp | klien, `serverTimestamp()` (rules: `== request.time`) | Waktu pendaftaran; tidak bisa diubah |
| 4.1 | `users` | `verifiedAkunAt` | Timestamp | Cloud Function (Prompt 5) | Waktu Ketua RW mengaktifkan/menolak akun |
| 4.2 | `laporan` | `createdAt` | Timestamp | Cloud Function `createLaporan` | Waktu laporan dikirim; dasar urutan daftar; tidak bisa diubah |
| 4.2 | `laporan` | `updatedAt` | Timestamp | `createLaporan`, lalu klien `serverTimestamp()` di setiap perubahan | Waktu perubahan terakhir |
| 4.2 | `laporan` | `assignedAt` | Timestamp | klien `serverTimestamp()` (rules: `== request.time`) | Waktu Ketua RT ditunjuk |
| 4.2 | `laporan` | `verifiedAt` | Timestamp | klien `serverTimestamp()` (rules: `== request.time`) | Waktu hasil disetujui |
| 4.2a | `laporanPrivat` | `createdAt` | Timestamp | `createLaporan` | Sama dengan `laporan.createdAt` |
| 4.3 | `komentar` | `createdAt` | Timestamp | Cloud Function `kirimKomentar` | Urutan komentar (terlama di atas) |
| 4.3a | `komentarPrivat` | `createdAt` | Timestamp | `kirimKomentar` | |
| 4.4 | `notifikasi` | `createdAt` | Timestamp | Cloud Functions (`onStatusUpdate`, `onNewComment`) | Urutan notifikasi (terbaru di atas) |

Kalimat untuk paragraf setelah Tabel 4.1: *"Seluruh field waktu bertipe Timestamp dan diisi oleh server Firebase (`FieldValue.serverTimestamp()`),
bukan oleh jam perangkat, sehingga urutan data konsisten meskipun jam ponsel pengguna salah. Security Rules menolak nilai waktu yang tidak
sama dengan waktu permintaan (`request.time`). Waktu ditampilkan dalam zona WIB (Asia/Jakarta)."*

**Langkah dokumen:**
- [ ] Perbarui Tabel 4.1–4.4 sesuai tabel tipe data final di atas: `timestamp` → `createdAt`/`updatedAt` Timestamp. Perbarui juga
      paragraf setelah Tabel 4.1 dan ERD (poin 5).
- [ ] Bab 4.1.3: aturan waktu (`createdAt`/`updatedAt == request.time`, `createdAt` tidak bisa diubah).
- [ ] Bab 4.1.4 / gambar layar: tanggal kini tampil di Riwayat, Daftar, Detail, dan komentar (perlu tangkapan layar baru).
- [x] ~~Jika memilih tetap Long~~ → tidak dipakai; diputuskan Timestamp.

**Cek kode (8 Des 2026):**
- `laporan.timestamp`: **Long, epoch milidetik**, `System.currentTimeMillis()` (jam HP) di `PengaduanScreen.kt:220`.
- `komentar.timestamp`: **Long, epoch milidetik**, `System.currentTimeMillis()` di `DetailLaporanScreen.kt:183`.
- `notifikasi.timestamp`: **Timestamp**, `admin.firestore.FieldValue.serverTimestamp()` di `functions/index.js:13`;
  dibaca sebagai `com.google.firebase.Timestamp` di `data class Notifikasi` (`HomeScreen.kt:40`), diformat `dd MMM, HH:mm`.
- Jadi isi Tabel 4.2–4.4 (Long/Long/Timestamp) **cocok** dengan kode; yang kurang hanya satuan (milidetik) dan sumber waktunya (jam perangkat vs server).
- Pemakaian Long: hanya `orderBy("timestamp")` di `DaftarLaporanScreen.kt:33`, `RiwayatScreen.kt:53`, `DetailLaporanScreen.kt:109`.
  Tanggal laporan/komentar **tidak ditampilkan** di layar mana pun, jadi migrasi ke Timestamp hanya menyentuh 2 titik tulis + 3 query
  (+ tampilan tanggal bila ingin ditambahkan).
- Tidak ada field waktu lain (`createdAt`, `updatedAt`, waktu perubahan status). Cloud Functions tidak menulis waktu ke `laporan`.
- `firestore.indexes.json` kosong; query sekarang hanya satu field sehingga tidak butuh indeks komposit. Filter `rw`/`assignedPetugasId` + `orderBy` nanti akan butuh indeks.

---

## Aplikasi

### 7. Perbaikan fitur ⚠️ HASIL TEBAKAN PEMBACAAN FOTO

> Dua frasa pertama terbaca samar pada foto catatan penguji. Arah perbaikan sudah diputuskan Volt (8 Des 2026):
> **ada halaman Admin (Lurah) untuk membuat user**, **pendaftaran warga dengan NIK**, dan **petugas (RT) ditunjuk oleh RW atau Lurah**.
> Tetap baik dikonfirmasi ke penguji pertama.

**7a. Verifikator saat pengguna mendaftar → peran Admin + halaman Admin**
Kondisi sekarang: siapa pun bisa mendaftar (U01) dan langsung aktif; cara akun Petugas/Pengawas dibuat tidak dijelaskan;
pemilik akun bisa mengubah `role` sendiri.

Keputusan: tambah peran **`admin` (Lurah)** dengan halaman khusus untuk mengelola akun; warga mendaftar dengan **NIK**.
- [ ] Pendaftaran mandiri di aplikasi **selalu** `role = warga` (dipaksa di Security Rules, poin 9).
- [ ] **NIK pada form daftar:**
  - [ ] Field NIK: keyboard angka, maks 16 karakter, pesan error jelas ("NIK harus 16 digit angka").
  - [ ] Validasi format `^[0-9]{16}$` di **tiga tempat**: form (UX), Cloud Function/rules (keamanan). Klien saja tidak cukup.
  - [ ] **Keunikan**: Firestore tidak punya unique constraint. Pakai dokumen `nikIndex/{nik}` → `{uid, createdAt}`,
        dibuat dalam transaksi bersama profil; jika dokumen sudah ada, tolak dengan pesan "NIK sudah terdaftar".
        Disarankan registrasi lewat Cloud Function callable `registerWarga` (buat akun Auth + `nikIndex` + `users` sekaligus,
        rollback hapus akun Auth bila NIK ternyata dipakai).
  - [ ] Simpan NIK di `users/{uid}/private/identitas` (hanya pemilik + admin bisa baca), **bukan** di `users/{uid}`
        yang terbaca akun lain. `nikIndex` tidak terbaca klien sama sekali.
  - [ ] NIK tidak ditampilkan ke RT/RW, di komentar, notifikasi, atau log. Halaman Admin menampilkan NIK tersamar (mis. `3201********0001`) dengan opsi lihat penuh.
  - [ ] Form daftar juga meminta **RW dan RT** (dropdown sesuai data Bukit Duri).
  - [ ] Akun warga baru `statusAkun = menunggu`. **Ketua RW** di RW tersebut mengaktifkan atau menolak (dengan alasan) dari daftar
        "Warga menunggu verifikasi". Lurah tidak memverifikasi NIK. NIK tidak dicek ke Dukcapil; hanya format dan keunikan.
  - [ ] Warga `menunggu`/`ditolak` bisa masuk dan melihat status akunnya, tetapi tombol Buat Laporan nonaktif (ditegakkan juga di rules).
  - [ ] Cloud Function `verifyWarga` (callable): cek pemanggil `pengawas` dengan `rw` sama dengan warga; set `statusAkun`,
        `verifiedAkunBy`, `verifiedAkunAt`, dan custom claim; kirim notifikasi ke warga.
- [ ] Halaman Admin (Compose, hanya tampil untuk `role == admin`):
  - [ ] Daftar pengguna (filter per peran, cari nama/email).
  - [ ] Form **Buat User**: nama, email, kata sandi awal, peran (`petugas` = Ketua RT / `pengawas` = Ketua RW / `admin`),
        nomor RW (untuk RW dan RT) dan RT (untuk RT); set custom claims `role`, `rw`, `rt`.
  - [ ] Ubah peran dan **nonaktifkan** akun (`aktif = false` + `auth().updateUser(uid, {disabled: true})`).
  - [ ] Lurah bisa melihat semua warga beserta statusAkun, tetapi verifikasi akun tetap oleh RW.
  - [ ] Daftar semua laporan + tombol Tunjuk Petugas (Lurah juga boleh menunjuk, poin 8).
- [ ] Backend: Cloud Function **callable** `createUserByAdmin`, `setUserRole`, `setUserActive`:
      cek pemanggil `role == admin` (custom claim), pakai Admin SDK `auth().createUser()`, tulis `users/{uid}`
      (`role`, `aktif`, `createdBy`, `createdAt`), set custom claim `role`.
      Jangan pakai `createUserWithEmailAndPassword` di klien karena sesi admin akan tertimpa user baru.
- [ ] Admin pertama dibuat lewat skrip seed / Firebase Console; tulis caranya di dokumen.
- [ ] Setelah login, aplikasi mengarahkan `admin` ke halaman Admin (navigasi per peran, Bab 4.1.4 poin 1).
- [ ] Dokumen: aktor Admin di use case to-be, kebutuhan fungsional Admin (3.6.1), rancangan + implementasi halaman Admin
      (3.8 dan 4.1.4), batasan masalah 1.4 poin 2 menjadi 4 peran, skenario uji baru (admin buat petugas, warga tidak bisa
      menjadikan dirinya pengawas, akun nonaktif tidak bisa masuk).

**7b. Penunjukan petugas** → dirinci di poin 8.

**7c. Riwayat / history laporan**
Kondisi sekarang: "riwayat" = daftar laporan milik Warga dengan status terakhir (RiwayatScreen.kt, U13).
Tidak ada jejak perubahan status (siapa, kapan, catatan); penolakan hasil tidak tercatat permanen.
- [ ] Tambah subkoleksi `laporan/{id}/riwayatStatus/{id}`: `dariStatus`, `keStatus`, `olehUid`, `olehRole`, `catatan`, `createdAt` (Timestamp).
- [ ] Ditulis oleh Cloud Function `onStatusUpdate` (sudah membandingkan status lama/baru), bukan oleh klien.
      Catat juga penunjukan dan penggantian petugas (status tetap, `assignedPetugasId` berubah).
- [ ] Tampilkan sebagai lini masa di halaman detail ("Dilaporkan → Ditunjuk ke petugas1 oleh pengawas1 → Hasil dikirim → Ditolak: alasan → Selesai").
- [ ] Riwayat per peran: Warga = laporan miliknya; RT = laporan yang pernah ditugaskan kepadanya; RW = laporan di RW-nya; Lurah = semua.
- [ ] Dokumen: tabel koleksi baru di 4.1.2, ERD, perbarui U13 atau tambah skenario.

**Cek kode (8 Des 2026):**
- 7a Registrasi (`RegisterScreen.kt`): klien memanggil `createUserWithEmailAndPassword`, lalu `set` `users/{uid}` dengan
  `nama`, `email`, `role = "warga"`. Field hanya nama, email, sandi; tanpa validasi format email/panjang sandi selain "tidak kosong".
  Tidak ada status akun; akun langsung aktif. Jika `set` profil gagal, akun Auth tetap ada tanpa dokumen `users` (tidak ada rollback),
  dan semua layar lalu menganggap role `warga`.
- 7a Pembuatan akun petugas/pengawas: **tidak ada di kode**. Satu-satunya jalur adalah mengubah `role` manual (Console) atau
  lewat celah rules poin 9a. Tidak ada Cloud Function callable, tidak ada custom claims, tidak ada skrip seed.
- 7a Login (`LoginScreen.kt`) tidak memeriksa status/akun nonaktif; hanya membaca role untuk Toast.
- 7c Riwayat (`RiwayatScreen.kt`): listener pada **seluruh** koleksi `laporan` (`orderBy timestamp`) lalu disaring di klien
  `pelaporId == uid` untuk warga. Semua laporan (termasuk `pelaporId` laporan anonim) terunduh ke HP warga. Listener dilepas di `onDispose`.
- 7c `onStatusUpdate` membandingkan `before.status` vs `after.status` dan hanya menulis notifikasi; **tidak** ada `riwayatStatus`,
  tidak mencatat pelaku. Alasan penolakan hasil tidak ada sama sekali (aksi `TOLAK_PENYELESAIAN` hanya `status = "Diproses"`,
  tanpa input alasan). Penggantian `assignedPetugasId` tanpa perubahan status tidak memicu apa pun.
- 7c Untuk mencatat `olehUid` di Function, trigger Firestore tidak tahu siapa penulisnya; perlu field `updatedBy` yang ditulis klien
  (dan divalidasi rules `== request.auth.uid`) atau pindahkan transisi ke callable.

### 8. Self-assignment → diganti penunjukan petugas ⬜

**Keputusan Volt (8 Des 2026):** Petugas **tidak lagi** mengambil laporan sendiri. Laporan ditangani setelah petugas **ditunjuk**.
Ini menjawab catatan penguji ("kapan ditunjuk vs mengambil sendiri") dengan menghapus jalur ambil sendiri.

Yang menunjuk: **Pengawas (Ketua RW) dan Admin (Lurah)**. Yang ditunjuk: **Petugas (Ketua RT)**.
RW hanya melihat laporan di RW-nya dan hanya bisa menunjuk RT di RW-nya; Lurah bisa menunjuk RT mana pun.
Laporan mendapat `rw`/`rt` dari profil pelapor saat dibuat (tidak bisa diubah klien).

**Alur to-be:**

| Dari | Ke | Oleh | Field |
|---|---|---|---|
| (baru) | Menunggu | Warga | `pelaporId = auth.uid`, `createdAt` |
| Menunggu | Diproses | RW atau Lurah memilih RT dari daftar petugas aktif | `assignedPetugasId`, `assignedBy`, `assignedByRole`, `assignedAt` |
| Diproses | Diproses | RW atau Lurah mengganti RT (opsional) | `assignedPetugasId` baru, dicatat di riwayat |
| Diproses | Menunggu Verifikasi | Petugas yang ditunjuk | `fotoPenyelesaianUrl`, `catatanPenyelesaian` |
| Menunggu Verifikasi | Selesai | RW wilayahnya atau Lurah | `verifiedBy`, `verifiedByRole`, `verifiedAt` |
| Menunggu Verifikasi | Diproses | RW wilayahnya atau Lurah, tolak + alasan | alasan di `riwayatStatus` |

Status `Menunggu ACC Tugas` **dihapus** (5 status → 4 status). `approvedPengawasId` diganti `assignedBy`.

**Langkah kode:**
- [x] Hapus tombol/aksi "Klaim Tugas" di detail laporan Petugas dan logika status `Menunggu ACC Tugas` (app, rules, Cloud Functions).
      (Prompt 1. Sisa: warna badge status lama di Detail/Daftar/Riwayat dan migrasi data → Prompt 4.)
- [x] Antrean RW difilter `rw == rw miliknya`; antrean Lurah semua laporan. (Filter RW/status di layar Lurah → Prompt 4.)
- [x] Halaman Pengawas (RW) dan Admin (Lurah): pada laporan `Menunggu`, tombol **Tunjuk Petugas** → dialog daftar `users` dengan `role == petugas && aktif` (untuk RW: hanya `rw` yang sama)
      (opsional: tampilkan jumlah laporan aktif tiap petugas untuk membantu memilih).
- [x] Simpan penunjukan dengan **transaksi** (cek status masih `Menunggu`), agar dua pengawas tidak menunjuk bersamaan.
      (Prompt 1: transaksi klien + rules. Prompt 4 memindahkannya ke callable `assignPetugas`.)
- [x] Antrean Petugas difilter `assignedPetugasId == uid` (query + rules, bukan hanya filter UI).
- [ ] Cloud Function: notifikasi ke petugas yang ditunjuk dan ke warga ("laporan Anda sedang ditangani").
- [ ] Data uji lama berstatus `Menunggu ACC Tugas`: migrasikan ke `Menunggu` atau hapus.

**Langkah dokumen:**
- [ ] Ganti semua uraian klaim/self-assignment: 1.4 poin 2, 1.5.2 poin 2, 2.1 + Tabel 2.1 ("klaim dan persetujuan tugas"), 3.1, 3.4 (paragraf
      "Titik lemah ketiga"), Tabel 3.1 baris Control, 3.6.1 poin 2–3, 3.7.2 + Tabel 3.2, Gambar 3.3, 3.4, 3.5, 3.8.4, Tabel 4.2 (status), 5.1 poin 2.
- [ ] Tulis subbab alasan perubahan: penunjukan memberi satu penanggung jawab yang jelas (IM3), menghindari klaim berebut,
      dan cocok dengan alur di kelurahan (Lurah/RW mendisposisikan ke RT yang wilayahnya terkait).
- [ ] Skenario uji: U07 menjadi "Penunjukan RT oleh RW", tambah "Penunjukan RT oleh Lurah", U08 menjadi "RT melihat tugas yang ditunjuk";
      tambah skenario negatif "Petugas tidak dapat menangani laporan yang tidak ditugaskan kepadanya".

**Cek kode (8 Des 2026):**
- **Klaim tidak memakai transaksi.** `AMBIL_TUGAS` (`DetailLaporanScreen.kt:278-287`) adalah `update` biasa
  (`status = "Menunggu ACC Tugas"`, `assignedPetugasId = currentUid`) tanpa membaca status lama. Dua petugas yang menekan
  hampir bersamaan: penulis terakhir menang, petugas pertama tertimpa tanpa pemberitahuan. Rules juga tidak mencegahnya.
- Persetujuan Pengawas `APPROVE_ALOKASI` (`:288-300`): `update` biasa (`status = "Diproses"`, `approvedPengawasId`), tanpa transaksi.
- Kirim bukti `KIRIM_BUKTI` (`:301-330`): upload ke Storage `penyelesaian/{uuid}.jpg`, lalu `update` `status`, `fotoPenyelesaianUrl`,
  `catatanPenyelesaian`. Tombol hanya muncul jika `assignedPetugasId == currentUid` (cek di UI saja).
- `TOLAK_PENYELESAIAN` dan `FINALIZE`: `update` status saja; tidak mencatat siapa yang memverifikasi atau kapan, tanpa transaksi.
- Tidak ada `runTransaction` maupun `WriteBatch` untuk laporan di seluruh app (satu-satunya `batch` adalah hapus semua notifikasi di `HomeScreen.kt:303`).
- String status ditulis literal di banyak tempat (Detail: aksi + `StatusBadge` + pesan per peran; Riwayat dan Daftar: warna badge);
  tidak ada konstanta/enum. `"Menunggu ACC Tugas"` muncul di 8 tempat: `DetailLaporanScreen.kt:281,389,436,452,491,521`, `DaftarLaporanScreen.kt:164`,
  `RiwayatScreen.kt:250`. Cloud Functions tidak menyebut status tertentu.
- Antrean (`DaftarLaporanScreen.kt`) menampilkan **semua** laporan untuk petugas dan pengawas, tanpa filter; listener tidak pernah dilepas.
- Petugas lain melihat "Petugas lain sedang mengerjakan laporan ini" (cek UI), tetapi secara rules tetap boleh `update` apa pun.
- Notifikasi: tidak ada notifikasi khusus ke petugas saat klaim disetujui selain notifikasi umum "status berubah" ke pelapor + semua pengawas;
  petugas yang ditugaskan **tidak** termasuk penerima `onStatusUpdate`.
- Peran `admin` tidak punya aksi apa pun di `WorkflowActionSection` (jatuh ke cabang warga).

### 9. RBAC dan privilege escalation 🟨

**Celah yang terbaca dari Tabel 4.5 (dan sebagian sudah diakui di 4.1.3):**

| # | Celah | Dampak |
|---|---|---|
| a | Pemilik dokumen `users` bisa menulis semua field | Warga mengubah `role` jadi `pengawas` → **privilege escalation** |
| b | Pembuatan `users/{uid}` tidak membatasi `role` | Daftar langsung sebagai `pengawas` |
| c | Update `laporan` tidak membatasi field/transisi | Petugas bisa set `Selesai` sendiri; Pengawas mengubah isi laporan |
| d | **Pelapor boleh update laporannya** tanpa batas field | Warga bisa mengubah `status` laporannya menjadi `Selesai` atau mengisi `assignedPetugasId` |
| e | Create `laporan` tidak memvalidasi `pelaporId == auth.uid`, `status == "Menunggu"` | Membuat laporan atas nama orang lain atau langsung berstatus lanjut |
| f | Create `komentar` tidak memvalidasi `uidPengirim == auth.uid` dan `role` | Komentar menyamar sebagai Pengawas |
| g | `users` terbaca semua akun | Email dan `fcmToken` semua pengguna terbuka |
| h | `pelaporId` laporan anonim terbaca semua akun | Anonimitas bisa dibongkar |
| i | Role `admin` ada di rules tapi tidak dipakai | Kini dipakai untuk halaman Admin; kewenangannya harus didefinisikan jelas |
| j | (baru) Fungsi admin dipanggil oleh non-admin | Warga membuat akun pengawas lewat Cloud Function bila pemanggil tidak dicek |
| k | (baru) NIK terbaca akun lain | Kebocoran data pribadi (UU 27/2022 PDP) |
| l | (baru) NIK ganda / format salah lewat akses langsung | Validasi hanya di form bisa dilewati |
| m | (baru) RW mengelola laporan atau warga RW lain | Melebihi kewenangan wilayahnya |
| n | (baru) Warga mengubah `rw`/`rt` di profil atau laporan | Laporan "pindah" ke RW lain, atau warga lolos verifikasi RW lain |
| o | (baru) Warga mengubah `statusAkun` sendiri menjadi `aktif` | Melewati verifikasi RW |

**Langkah kode:** (branch `revisi/1-rbac`, 8 Des 2026)
- [x] `users`: create hanya `role == 'warga'`, `statusAkun == 'menunggu'`, `aktif == true`, rw/rt valid, field dibatasi.
      Update pemilik `affectedKeys().hasOnly(['nama','fcmToken','profilePicUrl'])` (`profilePicUrl` ditambahkan karena fitur foto profil sudah ada).
- [x] **Custom claims** `role`, `rw`, `rt`, `statusAkun`, `aktif` disalin Cloud Function `syncClaims` dari `users/{uid}`; rules membaca
      `request.auth.token`. Akun `aktif == false` ditolak untuk semua tulis; warga `statusAkun != 'aktif'` tidak bisa membuat laporan/komentar.
- [ ] Perubahan role dan pembuatan akun lewat Cloud Function callable yang memeriksa `token.role == 'admin'` → **Prompt 5** (klien sudah tidak bisa).
- [x] `laporan` create: ~~warga aktif, `pelaporId == auth.uid`, ... dari klien~~ → sejak Prompt 2 **create dari klien ditolak**; laporan dibuat
      Cloud Function callable `createLaporan` (warga aktif, `status = Menunggu`, `rw`/`rt` dari claims, nama dari users atau `"Anonim"`).
- [x] `laporan` update: satu blok per transisi (pelapor isi `imageUrl` sekali; tunjuk; kirim hasil; setujui; tolak), field yang berubah dibatasi.
      Pelapor tidak bisa mengubah status/penugasan/rw/rt. Delete dilarang.
- [x] Penunjukan dan verifikasi: `admin` semua RW; `pengawas` hanya `resource.data.rw == token.rw`. Ketua RT yang ditunjuk harus
      `role == petugas`, aktif, `rw` sama dengan laporan, dan `assignedPetugasNama` sesuai profilnya (dicek rules dengan `get()`).
      Tes: RT 01 di RW 02 tidak bisa ditunjuk RW 01 ✔.
- [x] `laporan` read: warga = miliknya (sejak Prompt 2 dicek lewat `laporanPrivat`, hanya per dokumen; list ditolak); petugas = yang ditugaskan; pengawas = `rw` sama; admin = semua. Query di Home/Riwayat/Daftar disesuaikan.
- [x] NIK: `users/{uid}/private/{doc}` read pemilik/admin, write ditolak untuk klien; `nikIndex` deny all.
- [ ] Validasi `nik.matches('^[0-9]{16}$')` di Cloud Function `registerWarga` → **Prompt 5**.
- [x] `komentar` create: sejak Prompt 2 **create dari klien ditolak**; komentar dibuat callable `kirimKomentar` (identitas dari claims + users,
      pengirim harus boleh membaca laporan induk). `onNewComment` mengambil UID pengirim dari `komentarPrivat` dan role dari `users`.
- [x] `users` read: pemilik; pengawas untuk akun di RW-nya (warga dan petugas, dibutuhkan untuk dialog Tunjuk); admin semua.
      Nama petugas disalin ke laporan (`assignedPetugasNama`) agar warga tidak perlu membaca profil petugas.
- [x] **Anonim di database (Prompt 2, branch `revisi/2-anonim`).** Celah h tertutup:
      - `laporan/{id}` tidak lagi memuat `pelaporId` (semua laporan, bukan hanya anonim). Identitas pelapor di `laporanPrivat/{id}`
        `{pelaporId, createdAt}`: read **hanya pelapor sendiri** (Lurah pun tidak), write hanya Admin SDK.
      - Komentar: UID pengirim di `laporan/{id}/komentarPrivat/{kid}` (read hanya pengirimnya). Komentar pelapor pada laporan anonim tampil
        `"Pelapor (Anonim)"` tanpa `uidPengirim` dan foto; field `isPelapor` untuk lencana "PELAPOR".
      - Warga membaca laporannya lewat query `laporanPrivat where pelaporId == uid` lalu `get` per dokumen (`util/LaporanSaya.kt`);
        query ke koleksi `laporan` oleh warga ditolak rules.
      - `onStatusUpdate`/`onNewComment` membaca pelapor dari `laporanPrivat` (Admin SDK), jadi pelapor anonim tetap menerima notifikasi.
      - Storage: unggah/baca `laporan/{id}/foto.jpg` oleh pelapor dicek lewat `firestore.get(laporanPrivat/{id})`.
      - **Batasan yang diakui:** `rw`/`rt` tetap tersimpan di laporan anonim (perlu untuk wilayah dan penunjukan RT), sehingga di RT kecil
        identitas masih bisa diduga dari isi laporan. Isi judul/deskripsi/foto juga bisa mengungkap pelapor; ini tanggung jawab pelapor.
      - `riwayatStatus` (Prompt 6) **tidak boleh** mencatat UID pelapor: perubahan oleh pelapor dicatat `olehRole: "warga"` tanpa `olehUid`.
- [x] `storage.rules`: foto laporan `laporan/{id}/foto.jpg` hanya pelapor saat Menunggu; bukti `laporan/{id}/penyelesaian/*` hanya RT yang
      ditunjuk saat Diproses; `profile_pics/{uid}.jpg` hanya pemilik; maks 5 MB, `image/*`; path lama hanya-baca.
- [x] **Uji rules** (`tests/`, `npm run test:rules`): 101 tes, termasuk tes positif tiap peran. Pada rules lama **66 gagal**
      (semua tes celah a–h, m, n, o, dan Storage); pada rules baru **98 lolos, 3 todo** (bagian h/j/l yang menunggu Prompt 2/5).
      `npm run test:functions`: 4 tes (syncClaims, komentar ber-role palsu, notifikasi per wilayah, alur end-to-end) lolos.
- [x] **Uji Prompt 2:** `npm run test:rules` **108 lolos, 2 todo** (j, l); tes h kini nyata: RT/RW/Lurah/warga lain gagal membaca
      `laporanPrivat` dan `komentarPrivat` laporan anonim, dokumen laporan/komentar anonim yang dibaca RW/Lurah tidak memuat UID pelapor,
      warga tidak bisa list `laporan`, klien tidak bisa membuat `laporan`/`komentar`/`laporanPrivat`. Pada rules Prompt 1, 8 tes baru gagal.
      `npm run test:functions` **18 lolos**: `createLaporan` (anonim tanpa UID, rw/rt dari claims, warga menunggu/staf/input salah ditolak),
      `kirimKomentar` (komentar pelapor anonim tanpa UID, warga lain/RW lain/RT tak ditugaskan ditolak), notifikasi ke pelapor anonim,
      end-to-end laporan anonim, dan skrip migrasi.

**Belum (dikerjakan prompt berikutnya):** callable admin + tes j (Prompt 5), validasi NIK + tes l (Prompt 5), alasan penolakan dan riwayat (Prompt 4/6), penunjukan lewat Cloud Function + ganti petugas (Prompt 4).
**Migrasi data lama sebelum deploy:** akun lama tanpa `rw`/`rt`/`statusAkun`/`aktif` dan laporan tanpa `rw`/`rt` tidak lolos rules baru
(akun dianggap tanpa wilayah, laporan tidak terbaca RW). Perlu skrip migrasi atau hapus data uji di project asli (tanya Volt dulu).
Untuk laporan: `tests/scripts/migrasi-laporan-privat.js` (Prompt 2) memindahkan `pelaporId` ke `laporanPrivat`, mengisi `rw`/`rt` dari profil
pelapor, mengubah `namaPelapor` laporan anonim lama menjadi `"Anonim"`, memindahkan UID komentar ke `komentarPrivat`, dan menganonimkan
komentar pelapor di laporan anonim. Default dry-run, terkunci ke emulator, idempoten; sudah diuji di emulator, **belum dijalankan ke project asli**.
Akun lama (users tanpa `rw`/`statusAkun`) belum dimigrasi skrip ini.
Deploy pertama `storage.rules` meminta izin IAM untuk rules lintas layanan (`firestore.get`).

**Langkah dokumen:**
- [ ] Bab 4.1.3: ganti Tabel 4.5 dengan matriks peran × operasi × kondisi yang baru; sertakan potongan rules.
- [ ] Tambah subbab pengujian keamanan (akses langsung di luar UI), karena 4.2.5 dan 5.1 poin 2 menyatakan belum diuji.
- [ ] Perbarui 5.1 poin 2 dan 5.2 poin 5 (keterbatasan yang sudah diperbaiki dihapus dari saran).
- [ ] Bab 4.1.2 Tabel 4.1/4.2: field baru `users.rw`, `rt`, `statusAkun`, `aktif`; `laporan.rw`, `rt`, `assignedPetugasNama`, `assignedBy`,
      `assignedByRole`, `assignedAt`, `verifiedBy`, `verifiedByRole`, `verifiedAt`; `approvedPengawasId` tidak dipakai lagi.
- [ ] Bab 3.8 / 4.1.4: form Daftar kini memiliki pilihan RW dan RT; tombol "Ambil Tugas"/"Setujui Penugasan" diganti "Tunjuk Ketua RT".
- [ ] Bab 4.2: tambah skenario keamanan (akses langsung) dengan hasil dari `tests/rules`; U07/U08 berubah (lihat poin 8).
- [ ] Bab 2.2.3 / 4.1.3: jelaskan custom claims (peran disimpan di token, diset server) dan Storage Rules.
- [ ] **Anonim penuh (Prompt 2), tulis ulang:**
  - Bab 1.4 poin 3 (pelaporan anonim): identitas pelapor disimpan terpisah di `laporanPrivat` yang hanya terbaca pelapor; petugas, Ketua RW,
    dan Lurah tidak dapat mengetahui pelapor laporan anonim, termasuk lewat akses langsung ke database. Bukan lagi "nama disembunyikan di antarmuka".
  - Bab 1.5.1 tujuan 4 (bila memakai kalimat "`pelaporId` tetap dicatat"): ganti "dicatat di koleksi terpisah yang hanya terbaca pelapor dan sistem".
  - Bab 4.1.2: tambah tabel `laporanPrivat` (`pelaporId`, `createdAt`) dan `komentarPrivat` (`uidPengirim`, `createdAt`); hapus `pelaporId`
    dari Tabel `laporan`; tambah `komentar.isPelapor`; `komentar.uidPengirim` tidak ada pada komentar pelapor anonim. ERD (poin 5) menyesuaikan.
  - Bab 4.1.3: aturan `laporanPrivat`/`komentarPrivat`; create `laporan`/`komentar` hanya lewat Cloud Function callable `createLaporan`/`kirimKomentar`.
  - Bab 3.7 (diagram aktivitas/sequence kirim laporan dan komentar): klien memanggil Cloud Function, bukan menulis Firestore langsung.
  - Bab 5.1 poin 4 (kesimpulan anonim) dan 5.2 poin 5 (saran): anonimitas kini ditegakkan di database; sisa keterbatasan = `rw`/`rt` tetap tersimpan
    dan isi laporan dapat mengungkap identitas.
  - Bab 4.2: skenario uji baru "Ketua RW/Lurah tidak dapat mengetahui pelapor laporan anonim" (hasil dari `tests/`).

**Cek kode (8 Des 2026):** `firestore.rules` (41 baris) **sama** dengan Tabel 4.5; semua celah a–i terkonfirmasi.
- a/b: `match /users/{userId}`: `allow write: if request.auth.uid == userId` tanpa batas field → warga bisa `set`/`update` `role` sendiri.
- c/d: update `laporan` diizinkan jika `getUserData().role` petugas/pengawas/admin **atau** `uid == pelaporId`; tidak ada `affectedKeys()`, tidak ada cek status lama/baru.
- e: `allow create: if request.auth != null`, tanpa cek `pelaporId`, `status`, `namaPelapor`.
- f: komentar `allow create: if request.auth != null`; `role`, `namaPengirim`, `uidPengirim` dikirim klien. `onNewComment` memakai
  `commentData.role` itu untuk memilih penerima dan judul "Tanggapan dari Pengawas" → komentar palsu juga menghasilkan notifikasi palsu.
- g: `users` read untuk semua akun terautentikasi (termasuk `email`, `fcmToken`, `profilePicUrl`). Kode memang butuh membaca
  `users/{assignedPetugasId}.nama` di detail, jadi pembatasan perlu dokumen/field publik terpisah.
- h: `laporan` read untuk semua akun; selain itu **klien warga sendiri** mengunduh semua laporan (`RiwayatScreen`, `HomeScreen`) lalu menyaring di HP.
- i: `admin` hanya muncul di rules; tidak ada di app maupun Cloud Functions.
- Rules memakai `get()` ke `users` di tiap update laporan (`getUserData()`); belum ada custom claims di mana pun.
- `notifikasi`: create tidak diizinkan dari klien (benar); delete oleh pemilik diizinkan dan dipakai ("Hapus Semua").
- **Tambahan di luar tabel:** `storage.rules` mengizinkan read **dan write ke semua path** bagi siapa pun yang login (batas 20 MB, tanpa
  cek `contentType`). Akibatnya pengguna bisa menimpa `profile_pics/{uid lain}.jpg` atau foto bukti `penyelesaian/` orang lain bila tahu path-nya.
- **Tambahan:** Cloud Functions tidak memvalidasi apa pun (hanya trigger notifikasi); tidak ada callable.
- Tidak ada rules unit test, emulator suite tidak dikonfigurasi di `firebase.json`, `functions/package.json` tidak punya skrip `test`.
- Path upload Storage di kode: `laporan_fotos/{uuid}.jpg` (`PengaduanScreen.kt`, foto laporan), `penyelesaian/{uuid}.jpg`
  (`DetailLaporanScreen.kt`, foto bukti), `profile_pics/{uid}.jpg` (`ProfilScreen.kt`, memuat UID pemilik). Path foto laporan
  tidak memuat UID pelapor, tetapi juga tidak terikat ke laporan mana pun, sehingga rules tidak bisa memeriksa pemiliknya.
  Tidak ada `setContentType`/metadata saat upload.
- Query yang dijalankan akun warga terhadap `laporan`:
  `HomeScreen` → listener seluruh koleksi `laporan` (tanpa filter, untuk statistik);
  `RiwayatScreen` → listener `laporan.orderBy("timestamp", DESC)` seluruh koleksi, disaring `pelaporId == uid` di klien;
  `DetailLaporanScreen` → `laporan/{id}` + `laporan/{id}/komentar.orderBy("timestamp")` untuk ID apa pun (termasuk lewat notifikasi);
  `DaftarLaporanScreen` (seluruh koleksi) tidak tampil di menu warga tetapi rules tetap mengizinkan.
  Akibatnya, setelah rules membatasi read per peran, query tanpa filter ini akan **ditolak** (Firestore menolak query yang
  hasilnya mungkin melanggar rules), jadi Home dan Riwayat wajib diubah bersamaan dengan rules (Prompt 1–2).
- Klaim tugas dan `"Menunggu ACC Tugas"` hanya ada di app (lihat Cek kode poin 8); `firestore.rules` dan `functions/index.js`
  tidak menyebut status tertentu.

### 10. Ganti nama aplikasi ⬜

**Nama baru (keputusan Volt, 8 Des 2026): SIPADU** — *Sistem Informasi Pengaduan Terpadu*. Tanpa nama kelurahan.
Kepanjangan diusulkan; ganti bila Volt memakai kepanjangan lain. Nama SIPADU juga dipakai beberapa instansi lain, jadi
di laporan cukup dijelaskan bahwa ini nama prototipe untuk penelitian, bukan aplikasi resmi.

Penulisan yang konsisten: **SIPADU** (huruf kapital semua) di judul/teks; `SIPADU` di `app_name`.

**Langkah kode (dikerjakan paling akhir, setelah semua fitur selesai):**
- [ ] `res/values/strings.xml`: `app_name` → `SIPADU`.
- [ ] Judul TopAppBar halaman utama ("LaporPak!") dan semua teks UI lain yang memuat nama lama (cari `LaporPak` di seluruh `app/`).
- [ ] Teks notifikasi dan judul pesan di Cloud Functions (`functions/`), lalu deploy ulang setelah diuji di emulator.
- [ ] Nama tema Compose / kelas yang memakai nama lama (mis. `LaporPakTheme`) boleh di-rename agar rapi, opsional.
- [ ] Ikon launcher baru (Image Asset di Android Studio) jika logo memuat tulisan LaporPak.
- [ ] `rootProject.name` di `settings.gradle(.kts)`: opsional.
- [ ] **Jangan ubah `applicationId`/package**: mengubahnya butuh registrasi ulang aplikasi di Firebase dan `google-services.json` baru.
      Nama paket tidak terlihat pengguna, cukup disebut di laporan bila ditanya.
- [ ] Setelah selesai: pastikan pencarian `LaporPak` tidak lagi menemukan teks yang tampil ke pengguna.

**Langkah dokumen:**
- [ ] Cari-ganti "LaporPak!" → "SIPADU" di seluruh laporan (abstrak/abstract, semua bab, caption gambar dan tabel, Tabel 2.1).
- [ ] Sebutkan kepanjangan saat pertama muncul di Bab 1 dan Abstrak: "SIPADU (Sistem Informasi Pengaduan Terpadu)".
- [ ] Ambil ulang tangkapan layar Bab 3.8 dan Bab 4 yang memuat nama lama.
- [ ] Perbarui poster (`poster/`) dan slide (`presentasi/`), termasuk nama file.
- [ ] Ganti nama file laporan, mis. `TA_SIPADU_Prayoga_revisi.docx`.

**Cek kode (8 Des 2026):**
- `app_name` di `strings.xml` saat ini **`Penguaduan App`**, bukan "LaporPak!" (nama di launcher HP adalah "Penguaduan App").
- Teks "LaporPak" di kode: `LoginScreen.kt:48` ("LaporPak!"), `HomeScreen.kt:115` (judul TopAppBar), `HomeScreen.kt:185`
  ("Selamat Datang di LaporPak!"), `MyFirebaseMessagingService.kt:28` (judul cadangan notifikasi), `:58` channel id
  `lapor_pak_notifications`, `:72` nama channel "LaporPak Notifications" (tampil di pengaturan notifikasi Android).
- `functions/index.js` **tidak** memuat nama aplikasi (judul notifikasi "Update Status Laporan", "Komentar baru di ...").
- Tema bernama `PenguaduanAppTheme` (bukan `LaporPakTheme`), style `Theme.PenguaduanApp`, `rootProject.name = "Penguaduan App"`.
- `applicationId`/`namespace` = `com.tugas_akhir.penguaduanapp`; project Firebase `ta-app-pengaduan`.
- Mengganti channel id membuat channel baru; channel lama tetap ada di HP uji sampai aplikasi di-uninstall (cukup ganti nama tampilan bila tidak ingin itu).

---

## Catatan untuk sesi Claude Code

- Sebelum mengerjakan poin 6–9, minta Claude membaca kode dan **mengisi bagian "Cek kode"** di tiap poin dengan temuan nyata.
- Setiap poin selesai: ubah status di tabel Ringkasan, dan tulis bab/tabel/gambar dokumen yang perlu diperbarui.

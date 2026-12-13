# CLAUDE.md — SIPADU (dahulu LaporPak!), aplikasi Android pengaduan masyarakat

> Draf ini disusun dari laporan TA `TA_LaporPak_Prayoga_revisi.docx` (versi 7 Desember 2026).
> Salin ke root project Android sebagai `CLAUDE.md`. Semua yang ditandai **TODO** tidak ditemukan
> di dokumen dan harus dilengkapi dari kode sebenarnya. Jangan anggap TODO sebagai fakta.

## Konteks

- Tugas Akhir S1 Teknik Informatika STTI NIIT, judul: *Rancang Bangun Aplikasi Mobile Sistem Pengaduan
  Masyarakat Berbasis Android pada Instansi Pemerintah*.
- Status: **major revisi dari penguji**. Daftar perubahan ada di `docs/REVISI_PENGUJI.md` (lihat bagian Revisi).
- Nama aplikasi "LaporPak!" diganti menjadi **SIPADU** (*Sistem Informasi Pengaduan Terpadu*), revisi poin 10.
  Penggantian nama di kode dikerjakan **paling akhir**; sampai saat itu kode masih memakai nama lama.
  **Jangan ubah `applicationId`/package** (terikat ke registrasi Firebase dan `google-services.json`).
- Dokumen versi 7 Des menyebut prototipe umum tanpa instansi tertentu (Bab 1.1, 1.4 poin 5). **Revisi:** objek penelitian
  diubah ke **Kelurahan Bukit Duri** (Kecamatan Tebet, Jakarta Selatan) (keputusan Volt, 8 Des 2026).

## Tujuan aplikasi (Bab 1.5.1)

1. Warga mengirim pengaduan beserta foto dan memantau perkembangannya.
2. Pembagian kewenangan Warga, Petugas, Pengawas di antarmuka, didukung Firestore Security Rules.
3. Integrasi Firestore, Storage, Cloud Functions, dan FCM untuk bukti foto, diskusi, pembaruan status,
   dan notifikasi otomatis.
4. Pelaporan anonim: nama pelapor disembunyikan di antarmuka, `pelaporId` tetap dicatat.
   (Revisi Prompt 2: anonim penuh di database; `pelaporId` hanya di `laporanPrivat`, terbaca pelapor sendiri.)

Di luar cakupan (Bab 1.4): GPS/Google Maps, ekspor PDF/Excel, mode offline, iOS/web.

## Stack

- Android, **Kotlin**, **Jetpack Compose**. Min. Android 8.0 (API 26) menurut kebutuhan nonfungsional (Bab 3.6.2).
- Firebase: Authentication (email + kata sandi), Cloud Firestore, Cloud Storage, Cloud Functions, FCM.
- Cloud Functions di region `asia-southeast2`.
- Diuji di emulator Pixel 9 Pro (Android 17), versionName 1.0.
- ⚠️ Kode: `minSdk = 24` (Android 7.0), bukan 26 seperti Bab 3.6.2. `targetSdk = 36`, `compileSdk` 36.1, Java 11,
  AGP 9.1.1, Kotlin 2.2.10, Compose BOM 2026.02.01, Firebase BOM 33.0.0, Navigation Compose 2.7.7, Coil 2.6.0.
  `firebase-database` (Realtime Database) ikut di dependensi tetapi tidak dipakai di kode.
- Pola arsitektur (dicek dari kode, 8 Des 2026): **tanpa MVVM, tanpa repository, tanpa DI**. Tidak ada ViewModel
  maupun kelas model/data (kecuali `data class Notifikasi` di `HomeScreen.kt` dan `BottomNavItem` di `MainScreen.kt`).
  Setiap `@Composable` layar memanggil `FirebaseFirestore/FirebaseAuth/FirebaseStorage.getInstance()` langsung,
  menyimpan state dengan `remember { mutableStateOf }`, dan memperlakukan dokumen sebagai `Map<String, Any>`.
  Navigasi: Navigation Compose dua tingkat (NavHost root di `MainActivity`: `login`, `register`, `main`, `detail/{laporanId}`;
  NavHost bawah di `MainScreen`: `home`, `lapor`, `riwayat`, `daftar_laporan`, `profil`).
  Sejak revisi poin 9: kewenangan dibaca dari **custom claims** lewat `util/Akses.kt` (`rememberAkses()`, `Claims.tunggu()`),
  query laporan per peran lewat `util/LaporanQuery.kt`, pesan error lewat `util/PesanError.kt`.
- Cloud Functions: **JavaScript** (CommonJS), satu file `functions/index.js`, API **v1** (`require("firebase-functions/v1")`)
  dengan `firebase-functions` ^7 dan `firebase-admin` ^13, runtime Node 22 (`engines`; mesin pengembang memakai Node 26, emulator memberi peringatan). Project Firebase default: `ta-app-pengaduan` (`.firebaserc`).
  Ada `.eslintrc.js` (gaya Google) tetapi tidak ada skrip `lint` maupun dependensi eslint di `package.json`.
- Perintah (Windows, dari root project; di Git Bash pakai `./gradlew`):
  - Build debug: `gradlew.bat assembleDebug` · pasang ke emulator/HP: `gradlew.bat installDebug`
  - Unit test: `gradlew.bat test` · instrumented test: `gradlew.bat connectedAndroidTest`
    (saat ini hanya contoh bawaan `ExampleUnitTest` / `ExampleInstrumentedTest`, belum ada tes nyata).
  - **Firebase CLI tidak terpasang global**; dipakai lewat `tests/node_modules` (`cd tests && npx firebase ...`).
  - Tes (dari `tests/`, sekali `npm install`): `npm run test:rules` (Firestore + Storage rules, project `demo-sipadu`),
    `npm run test:functions` (syncClaims, notifikasi, alur end-to-end), `npm test` (keduanya).
  - Uji manual aplikasi: `npm run emulators` (auth, firestore, functions, storage, UI di http://127.0.0.1:4000; project
    `ta-app-pengaduan` agar cocok dengan `google-services.json`, semua layanan diemulasi), lalu `npm run seed` (akun uji
    `*@sipadu.test`, sandi `sipadu123`) dan `npm run aktifkan-warga -- <email>` untuk warga hasil daftar.
  - Build **debug memakai emulator** (`BuildConfig.USE_EMULATOR`, host `10.0.2.2`); `-PuseEmulator=false` untuk project asli,
    `-PemulatorHost=<IP>` untuk HP fisik. Build release selalu ke project asli.
  - Deploy (aturan 10, tanya dulu): `cd tests && npx firebase deploy --only firestore:rules,firestore:indexes,storage,functions --project ta-app-pengaduan`.

## File penting yang disebut di dokumen

| File / simbol | Fungsi |
|---|---|
| `RiwayatScreen.kt` | Riwayat laporan; `addSnapshotListener`, dilepas di `onDispose` via `listenerRegistration?.remove()` |
| `MyFirebaseMessagingService.kt` | `onMessageReceived` membaca title, body, `laporanId` lalu menampilkan notifikasi |
| `MainActivity.kt` | Membaca `laporanId` dari intent notifikasi, membuka detail laporan |
| Cloud Function `onStatusUpdate` | Trigger `document.update` pada `laporan/{laporanId}`; jika status berubah, tulis notifikasi + kirim FCM (`sendEachForMulticast`) |
| Cloud Function `onNewComment` | Trigger `document.create` pada `laporan/{laporanId}/komentar/{komentarId}` |
| Firestore Security Rules | Fungsi `getUserData()` membaca `role` dari `users/{uid}` |

Lokasi file (dicek dari kode). Paket `com.tugas_akhir.penguaduanapp`, folder `app/src/main/java/com/tugas_akhir/penguaduanapp/`:

| File | Isi |
|---|---|
| `MainActivity.kt` | NavHost root, izin notifikasi, simpan `fcmToken` |
| `MyFirebaseMessagingService.kt` | FCM: `onNewToken`, `onMessageReceived`, channel `lapor_pak_notifications` |
| `ui/LoginScreen.kt` | Login email + sandi |
| `ui/RegisterScreen.kt` | Daftar (nama, email, sandi, RW, RT) → `users/{uid}` dengan `role = warga`, `statusAkun = menunggu` |
| `ui/MainScreen.kt` | Menunggu claims; bottom navigation per peran (petugas/pengawas/admin: Beranda, Daftar Laporan, Profil; warga: Beranda, Lapor, Riwayat, Profil) |
| `ui/HomeScreen.kt` | Beranda, statistik, kotak notifikasi (`data class Notifikasi`) |
| `ui/PengaduanScreen.kt` | Form laporan + foto (Storage `laporan/{id}/foto.jpg`) + opsi anonim; nonaktif bila akun belum diverifikasi |
| `ui/DetailLaporanScreen.kt` | Detail, aksi alur kerja (`WorkflowActionSection`: tunjuk Ketua RT lewat `DialogTunjukPetugas`, kirim bukti, tolak, selesai; semua lewat transaksi), komentar |
| `ui/DaftarLaporanScreen.kt` | Antrean per peran (RT: ditugaskan, RW: RW-nya, Lurah: semua) |
| `ui/RiwayatScreen.kt` | Riwayat laporan Warga |
| `ui/ProfilScreen.kt` | Profil: foto profil (Storage `profile_pics/{uid}.jpg`), ubah nama, ubah kata sandi (reauthenticate) |
| `ui/theme/` | `PenguaduanAppTheme` (Color, Theme, Type) |
| `functions/index.js` | `syncClaims` (users → custom claims), callable `createLaporan` dan `kirimKomentar`, `onNewComment`, `onStatusUpdate` |
| `PenguaduanApplication.kt` | Menyambungkan build debug ke Firebase Emulator |
| `util/Akses.kt`, `util/LaporanQuery.kt`, `util/LaporanSaya.kt`, `util/PesanError.kt`, `util/Wilayah.kt`, `util/Waktu.kt` | Claims/peran, query staf, laporan milik warga (via `laporanPrivat`), pesan error, nomor RW/RT, format waktu WIB |
| `ui/PilihNomor.kt` | Dropdown RW/RT |
| `tests/rules/`, `tests/functions/`, `tests/scripts/` | Tes rules (celah a–o), tes Functions + end-to-end, seed/aktivasi emulator |
| `firestore.rules`, `storage.rules`, `firestore.indexes.json` (kosong), `firebase.json`, `.firebaserc` | Konfigurasi Firebase di root |

Tidak ada ViewModel, repository, atau folder `data/`/`model/`. Folder `util/` dan `tests/` ditambahkan di revisi poin 9.

## Peran / aktor

### Kondisi saat ini (menurut dokumen)

| Peran (`role`) | Kewenangan |
|---|---|
| `warga` | Daftar/masuk, kirim laporan (opsi anonim), lihat riwayat pribadi, komentar, terima notifikasi, sunting nama profil |
| `petugas` | Lihat antrean, klaim tugas (self-assignment), unggah foto + catatan hasil |
| `pengawas` | Lihat semua laporan, setujui klaim, verifikasi hasil |
| `admin` | Ada di Security Rules tetapi tidak dipakai aplikasi |

### Target revisi (keputusan Volt, 8 Des 2026)

**Objek: Kelurahan Bukit Duri. Self-assignment dihapus, diganti penunjukan. Ditambah halaman Admin. Pendaftaran warga memakai NIK.
Semua akses dibatasi per wilayah RW/RT.**

| Peran (`role`) | Jabatan di kelurahan | Kewenangan baru |
|---|---|---|
| `warga` | Warga Bukit Duri | Daftar sendiri dengan NIK + RT/RW (selalu `role = warga`, `statusAkun = menunggu`); setelah diaktifkan Ketua RW-nya: kirim laporan (opsi anonim), riwayat, komentar |
| `petugas` | **Ketua RT** | Hanya melihat dan menangani laporan **yang ditugaskan kepadanya**, unggah foto + catatan hasil. Tidak bisa klaim |
| `pengawas` | **Ketua RW** | Hanya untuk **RW-nya sendiri**: mengaktifkan/menolak pendaftaran warga, menunjuk RT di RW-nya, verifikasi hasil, memantau laporan |
| `admin` | **Lurah** | Seluruh kelurahan: membuat akun RT/RW (dan admin), ubah peran/wilayah, nonaktifkan akun, menunjuk RT mana pun, **verifikasi hasil**, memantau semua laporan |

Aturan wilayah (keputusan Volt):
- `users` punya `rw` (dan `rt` untuk warga/petugas). Laporan mendapat `rw`/`rt` dari profil pelapor saat dibuat.
- RW hanya melihat, menunjuk, dan memverifikasi laporan dengan `laporan.rw == rw` miliknya, dan hanya menunjuk RT dengan `rw` yang sama.
- RT hanya melihat laporan yang ditugaskan kepadanya. Lurah tidak dibatasi wilayah.
- Pendaftaran warga **tidak** diverifikasi Lurah. Verifikasinya cukup sampai Pengawas: Ketua RW mengaktifkan akun warga di RW-nya
  (`statusAkun`: `menunggu` → `aktif`/`ditolak`). NIK tidak dicek ke Dukcapil; hanya format dan keunikan.

## Alur bisnis dan status laporan

### Saat ini (Bab 3.7.4)

`Menunggu` → `Menunggu ACC Tugas` (klaim Petugas) → `Diproses` (ACC Pengawas) → `Menunggu Verifikasi` → `Selesai`;
hasil ditolak → kembali `Diproses`.

### Target revisi (to-be)

Nilai `status`: `Menunggu` → `Diproses` → `Menunggu Verifikasi` → `Selesai`. Status `Menunggu ACC Tugas` **dihapus**.

| Dari | Ke | Oleh | Aksi / field |
|---|---|---|---|
| (baru) | Menunggu | Warga | Kirim laporan lewat callable `createLaporan`; `laporanPrivat/{id}.pelaporId = auth.uid` |
| Menunggu | Diproses | Pengawas (RW, hanya RT di RW-nya) atau Admin (Lurah, RT mana pun) | Tunjuk petugas (RT): `assignedPetugasId`, `assignedBy`, `assignedByRole`, `assignedAt` |
| Diproses | Diproses | Pengawas atau Admin | Ganti petugas (opsional): ubah `assignedPetugasId`, dicatat di riwayat |
| Diproses | Menunggu Verifikasi | Petugas yang ditunjuk | Kirim `fotoPenyelesaianUrl` + `catatanPenyelesaian` |
| Menunggu Verifikasi | Selesai | Pengawas (RW wilayahnya) atau Admin (Lurah) | Setujui hasil; `verifiedBy`, `verifiedByRole`, `verifiedAt` |
| Menunggu Verifikasi | Diproses | Pengawas (RW wilayahnya) atau Admin (Lurah) | Tolak hasil + alasan |

Setiap perubahan status dicatat di subkoleksi `riwayatStatus` oleh Cloud Function (revisi poin 7c).
**`riwayatStatus` tidak boleh memuat UID pelapor**: perubahan oleh pelapor dicatat `olehRole: "warga"` tanpa `olehUid` (anonimitas, Prompt 2).

### Pembuatan akun

- Warga: daftar sendiri dengan **nama, NIK, RW, RT, email, kata sandi** → `users/{uid}` dengan `role = warga`, `statusAkun = menunggu`.
  Ketua RW di RW tersebut mengaktifkan atau menolak. Warga `menunggu`/`ditolak` bisa masuk tetapi belum bisa membuat laporan.
  - NIK wajib **tepat 16 digit angka** (`^[0-9]{16}$`), divalidasi di form, di rules, dan di Cloud Function.
  - NIK **unik**: satu NIK satu akun. Firestore tidak punya unique constraint, jadi pakai dokumen penanda `nikIndex/{nik}`
    yang dibuat dalam transaksi/Cloud Function saat registrasi; jika sudah ada, pendaftaran ditolak.
    Disarankan registrasi warga lewat Cloud Function callable agar cek NIK, buat akun, dan tulis profil terjadi di satu tempat.
  - NIK adalah **data pribadi** (UU No. 27/2022 tentang PDP): jangan tampilkan ke RT/RW atau warga lain, jangan simpan di
    dokumen yang terbaca semua akun, jangan tulis ke log.
  - Ketua RW melihat nama, RT, dan NIK tersamar (mis. `3174********0001`) saat memverifikasi, bukan NIK penuh.
- Petugas/Pengawas/Admin: dibuat dari halaman Admin melalui **Cloud Function callable** (Admin SDK `auth().createUser` +
  tulis `users/{uid}` + set custom claim `role`, `rw`, `rt`). Jangan membuat user dari klien dengan `createUserWithEmailAndPassword`,
  karena itu akan mengganti sesi admin yang sedang masuk.
- Admin pertama dibuat manual (Firebase Console / skrip seed). **TODO** dokumentasikan caranya.
  (Dicek 8 Des 2026: belum ada skrip seed di project. Akun petugas/pengawas saat ini juga tidak punya jalur pembuatan di kode;
  `RegisterScreen` selalu menulis `role = warga`, jadi peran lain pasti diubah manual di Firestore Console.)

## Skema Cloud Firestore (Bab 4.1.2)

`users/{uid}` (ID = UID Firebase Auth; kata sandi tidak disimpan)
- `email` String, `nama` String, `role` String (`warga|petugas|pengawas`), `fcmToken` String
- Target revisi: `role` ditambah `admin`; tambah `aktif` Boolean, `createdBy` String → users, `createdAt` Timestamp;
  `rw` String (mis. `"07"`, wajib untuk warga/petugas/pengawas), `rt` String (warga dan petugas);
  `statusAkun` String (`menunggu|aktif|ditolak`, untuk warga), `verifiedAkunBy` String → users, `verifiedAkunAt` Timestamp.
  Disimpan juga sebagai custom claims (`role`, `rw`, `rt`) agar rules tidak perlu `get()`.
  Format nomor RW/RT dua digit dengan nol di depan (`"01"`–`"12"`).
  Data wilayah Bukit Duri (dari Volt): **12 RW** (`01`–`12`), masing-masing **12 RT** (`01`–`12`), total **144 RT**.
  - Dropdown: pilih RW dulu, lalu RT `01`–`12` di RW itu. Karena jumlahnya seragam, cukup konstanta di kode
    (tidak perlu koleksi `wilayah`).
  - **Nomor RT berulang di setiap RW** (RT 03 ada di RW 01 dan RW 07). Identitas RT selalu pasangan `rw` + `rt`;
    jangan pernah mencocokkan atau memfilter hanya dengan `rt`. Untuk query/kunci bisa dipakai field gabungan `wilayahKey = "07-03"`.
  - Satu akun petugas (Ketua RT) per pasangan `rw`+`rt`, satu akun pengawas (Ketua RW) per `rw`; Cloud Function pembuat user menolak duplikat.
  - Data uji minimal: Lurah 1 akun; RW 01 dan RW 02 masing-masing 1 Ketua RW; RT 01 dan RT 02 di kedua RW (4 Ketua RT, untuk
    menguji RT bernomor sama di RW berbeda); warga di beberapa RT; laporan di kedua RW.

`users/{uid}/private/identitas` (baru, hanya terbaca pemilik dan admin)
- `nik` String (16 digit)

`nikIndex/{nik}` (baru, penanda keunikan; tidak terbaca klien)
- `uid` String → users, `createdAt` Timestamp

`laporan/{laporanId}` (dibuat hanya oleh callable `createLaporan`)
- `judul` String, `deskripsi` String, `isAnonim` Boolean
- `namaPelapor` String (berisi `Anonim` jika `isAnonim == true`). **Tidak ada `pelaporId`** (sejak Prompt 2; lihat `laporanPrivat`)
- `imageUrl` String (Storage), `status` String
- `fotoPenyelesaianUrl` String, `catatanPenyelesaian` String
- `createdAt`, `updatedAt` **Timestamp** server (revisi poin 6; sebelumnya `timestamp` Long)
- `assignedPetugasId` String → users, `approvedPengawasId` String → users
- Target revisi: `approvedPengawasId` diganti `assignedBy` (Pengawas yang menunjuk) + `assignedAt` Timestamp;
  tambah `assignedByRole`, `verifiedBy`, `verifiedAt` (Timestamp); `verifiedByRole`; `rw`, `rt` String (disalin dari profil pelapor, tidak bisa diubah klien)

`laporanPrivat/{laporanId}` (Prompt 2; ID sama dengan laporan; read hanya pelapor sendiri, Lurah pun tidak; tulis hanya Admin SDK)
- `pelaporId` String → users, `createdAt` Timestamp

`laporan/{laporanId}/riwayatStatus/{id}` (baru, ditulis Cloud Function)
- `dariStatus`, `keStatus`, `olehUid`, `olehRole`, `catatan` String, `createdAt` Timestamp

`laporan/{laporanId}/komentar/{komentarId}` (dibuat hanya oleh callable `kirimKomentar`)
- `uidPengirim` String → users (**tidak ada** pada komentar pelapor laporan anonim), `namaPengirim` String (`"Pelapor (Anonim)"` untuk
  komentar itu), `role` String, `teks` String, `createdAt` **Timestamp**, `fotoProfil` String, `isPelapor` Boolean

`laporan/{laporanId}/komentarPrivat/{komentarId}` (Prompt 2; read hanya pengirimnya; tulis hanya Admin SDK)
- `uidPengirim` String → users, `createdAt` Timestamp

`users/{uid}/notifikasi/{notifId}` (dibuat hanya oleh Cloud Functions / Admin SDK)
- `title` String, `body` String, `laporanId` String → laporan, `isRead` Boolean, `createdAt` **Timestamp**

**Waktu (revisi poin 6, branch `revisi/3-timestamp`):** semua field waktu bertipe **Timestamp yang diisi server**: `serverTimestamp()`
di klien dengan rules `== request.time`, atau Admin SDK di Cloud Functions. Nama field: `createdAt` (tidak bisa diubah), `updatedAt` (laporan),
`assignedAt`, `verifiedAt`, `verifiedAkunAt`. Tidak ada lagi `timestamp`/Long. `users.createdAt` diisi saat daftar. Ditampilkan lewat
`util/Waktu.kt` (WIB, format Indonesia). Data lama dimigrasi dengan `tests/scripts/migrasi-waktu.js`, dijalankan setelah `migrasi-laporan-privat.js`.

Field yang ada di kode tetapi tidak di skema dokumen: `users.profilePicUrl` (ProfilScreen), `komentar.fotoProfil` (URL foto profil pengirim).
`users.fcmToken` tidak ditulis saat registrasi; diisi kemudian lewat `update` di MainActivity/MainScreen/MyFirebaseMessagingService.
Tidak ada field riwayat perubahan status; ini terkait revisi poin 7.

## Security Rules

### Versi laporan 7 Des (Bab 4.1.3, Tabel 4.5) — sudah diganti di kode

- `users`: read = terautentikasi; write = pemilik dokumen. `laporan`: read/create = terautentikasi; update = petugas/pengawas/admin
  **atau** pelapor. `komentar`: read/create = terautentikasi. Celah a–o di REVISI_PENGUJI poin 9.

### Saat ini (revisi poin 9 + anonim penuh, branch `revisi/1-rbac` dan `revisi/2-anonim`)

Kewenangan dari custom claims (`role`, `rw`, `rt`, `statusAkun`, `aktif`) yang disalin Cloud Function `syncClaims` dari `users/{uid}`.
Klien tidak bisa mengubah field kewenangan, jadi perubahan peran/wilayah/status akun hanya lewat Admin SDK (Console, skrip, callable Prompt 5).

| Koleksi | Read | Tulis |
|---|---|---|
| `users/{uid}` | pemilik; Ketua RW untuk akun ber-`rw` sama; Lurah semua | create pemilik (warga, menunggu); update pemilik hanya `nama`, `fcmToken`, `profilePicUrl` |
| `users/{uid}/private/*` | pemilik, Lurah | tidak ada (Cloud Function) |
| `users/{uid}/notifikasi/*` | pemilik | update `isRead`, delete oleh pemilik; create tidak ada |
| `nikIndex/*` | tidak ada | tidak ada |
| `laporanPrivat/{id}` | hanya pelapor (`pelaporId == uid`) | tidak ada (callable `createLaporan`) |
| `laporan/{id}` | pelapor (dicek via `laporanPrivat`, per dokumen; list ditolak); RT yang ditunjuk; RW wilayahnya; Lurah | create tidak ada (callable `createLaporan`); update per transisi; delete tidak ada |
| `laporan/{id}/komentar/*` | yang boleh membaca laporan | tidak ada (callable `kirimKomentar`) |
| `laporan/{id}/komentarPrivat/*` | hanya pengirim | tidak ada (callable `kirimKomentar`) |

Transisi `laporan`: pelapor isi `imageUrl` sekali (Menunggu) · Menunggu→Diproses (tunjuk, RW/Lurah, RT aktif ber-`rw` sama) ·
Diproses→Menunggu Verifikasi (RT yang ditunjuk) · Menunggu Verifikasi→Selesai/Diproses (RW wilayahnya/Lurah).
Storage: `laporan/{id}/foto.jpg` (pelapor, Menunggu), `laporan/{id}/penyelesaian/*` (RT ditunjuk, Diproses), `profile_pics/{uid}.jpg`
(pemilik); gambar ≤ 5 MB. Akun lama tanpa claims/`rw` tidak lolos rules baru (perlu migrasi sebelum deploy).
Setiap update `laporan` wajib menyertakan `updatedAt = serverTimestamp()` (helper `hanyaBerubah`); `createdAt` tidak bisa diubah.
Laporan lama dengan `pelaporId`: `tests/scripts/migrasi-laporan-privat.js` (dry-run default, emulator; ke project asli hanya `--project-asli --ya`, tanya dulu).
Warga membaca laporannya lewat `util/LaporanSaya.kt` (`rememberLaporanSaya`); `queryLaporan` hanya untuk staf.

## Perbedaan kode ↔ dokumen (hasil cek kode, 8 Des 2026)

Baris bertanda ✅ sudah disesuaikan di kode (revisi poin 9); dokumen TA masih perlu diperbarui.

| # | Dokumen / CLAUDE.md | Kode |
|---|---|---|
| 1 | Min. Android 8.0 (API 26), Bab 3.6.2 | `minSdk = 24` (Android 7.0) di `app/build.gradle.kts` |
| 2 | Nama aplikasi "LaporPak!" | `app_name` = `Penguaduan App`, `rootProject.name` = `Penguaduan App`, tema `PenguaduanAppTheme`. "LaporPak!" hanya di teks UI (`LoginScreen.kt:48`, `HomeScreen.kt:115,185`) dan notifikasi (judul cadangan, channel `lapor_pak_notifications` / "LaporPak Notifications") |
| 3 | Skema `users`: email, nama, role, fcmToken | + `profilePicUrl`; `fcmToken` tidak ditulis saat daftar |
| 4 | Skema `komentar` | + `fotoProfil` |
| 5 | Peran `admin` ada di rules tetapi tidak dipakai | ✅ diperbaiki: admin (Lurah) mendapat menu staf, boleh menunjuk dan memverifikasi di semua RW. Halaman Admin → Prompt 5 |
| 6 | Riwayat (U13) per Warga | ✅ diperbaiki: query `laporanPrivat where pelaporId == uid` lalu baca laporan per ID (rules menolak query warga ke `laporan`) |
| 7 | Listener dilepas di `onDispose` | ✅ diperbaiki: semua listener (Detail, komentar, Daftar, Home, Riwayat, Profil) memakai `DisposableEffect` + `remove()` |
| 8 | Statistik beranda | ✅ diperbaiki: dihitung dari query per peran (RT: tugasnya, RW: RW-nya, Lurah: semua) |
| 9 | Notifikasi ke Pengawas | ✅ diperbaiki: ke Ketua RW wilayah laporan + Lurah (+ RT yang ditunjuk); role/nama pengirim komentar dari `users` |
| 10 | Ubah profil: hanya nama | `ProfilScreen` juga mengganti kata sandi (reauthenticate + `updatePassword`) dan foto profil |
| 11 | `storage.rules` tidak dibahas | ✅ diperbaiki (lihat bagian Security Rules); perlu ditambahkan ke laporan Bab 4.1.3 |
| 12 | Klaim tugas + status `Menunggu ACC Tugas` (Bab 3.7.4) | Klaim dihapus; RW/Lurah menunjuk Ketua RT (`DialogTunjukPetugas`, transaksi). Status lama hanya tersisa di warna badge (Prompt 4) |
| 13 | Laporan anonim menyimpan nama asli di `namaPelapor`; `pelaporId` di laporan | ✅ diperbaiki (Prompt 2): `namaPelapor = "Anonim"`, `pelaporId` dipindah ke `laporanPrivat` (semua laporan) |

## Aturan kerja untuk Claude

1. **Bahasa**: jelaskan dan tulis komentar commit dalam Bahasa Indonesia. Nama field/kode ikuti yang sudah ada.
2. **Dokumen ↔ kode harus sinkron.** Penguji memeriksa kecocokan laporan TA dengan implementasi. Setiap kali
   mengubah skema, status, rules, atau alur, catat di `docs/REVISI_PENGUJI.md` bagian mana dari laporan (bab/tabel/gambar)
   yang perlu diperbarui.
3. **Jangan mengarang.** Jika perilaku kode berbeda dari dokumen, laporkan perbedaannya; jangan diam-diam
   menyesuaikan salah satunya.
4. Nilai `status` dan `role` adalah string yang dipakai di app, rules, dan Cloud Functions. Mengubahnya berarti
   mengubah ketiganya sekaligus. Pertimbangkan konstanta/enum tunggal.
5. **Keamanan ditegakkan di server**, bukan hanya di UI. Perubahan RBAC wajib tercermin di `firestore.rules`
   (dan Cloud Functions bila perlu), dan diuji dengan Firebase Emulator / rules unit test.
6. Penunjukan petugas dan perubahan status memakai transaksi Firestore (cek status lama sebelum menulis).
   Operasi akun (buat user, ubah peran) hanya lewat Cloud Function dengan Admin SDK, bukan dari klien.
   NIK tidak boleh muncul di log, notifikasi, komentar, atau layar selain profil pemilik dan halaman Admin.
7. Jangan commit kredensial (`google-services.json` bila repo publik, service account key, token).
8. Perubahan skema harus mempertimbangkan data uji lama (migrasi atau catatan).
9. Setelah mengubah alur, perbarui skenario Black Box terkait (U01–U15, Bab 4.2) atau tambah skenario baru.
10. Tanyakan dulu sebelum menghapus data di Firestore, deploy rules/functions ke project produksi, atau mengganti nama paket aplikasi.

## Revisi

Pekerjaan revisi dari penguji dilacak di **`docs/REVISI_PENGUJI.md`** (10 poin: 4 laporan, 2 basis data, 4 aplikasi).
Keputusan yang sudah diambil (8 Des 2026): objek penelitian Kelurahan (Admin = Lurah, Pengawas = RW, Petugas = RT);
self-assignment diganti penunjukan oleh Pengawas dan Admin; halaman Admin untuk membuat user; pendaftaran warga memakai NIK.
Prioritas kode: poin 9 (RBAC + peran admin) → poin 6 (timestamp) → poin 7–8 (halaman admin, penunjukan petugas,
riwayat status) → poin 5 (ERD, menyesuaikan hasil skema) → poin 10 (ganti nama, paling akhir).
Perbarui kolom status di file tersebut setiap kali satu langkah selesai.

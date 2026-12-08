# Prompt Claude Code — Revisi Aplikasi SIPADU

Prompt siap tempel untuk mengerjakan **semua revisi aplikasi** secara berurutan. Dokumen TA dikerjakan belakangan.

## Cara pakai

1. Pastikan `CLAUDE.md` ada di root project, lalu `docs/REVISI_PENGUJI.md` dan file ini (`docs/PROMPT_APLIKASI.md`)
   di folder `docs/` (lihat PANDUAN_PENGGUNAAN.md). Prompt 2 merujuk bagian desain anonim di file ini.
2. Untuk **setiap** prompt di bawah:
   - `git checkout main` lalu `git checkout -b <nama-branch>` (nama ada di judul prompt).
   - Jalankan `claude` di root project (atau ketik `/clear` jika sesi masih terbuka).
   - Tekan **Shift+Tab** sampai masuk **plan mode**, tempel prompt, baca rencananya, koreksi bila perlu, lalu setujui.
   - Setelah selesai dan kriteria selesai terpenuhi: uji di emulator Android, commit, merge ke `main`.
3. Kerjakan **berurutan**. Prompt berikutnya mengandalkan hasil prompt sebelumnya.
4. Jangan izinkan `firebase deploy` ke project asli sampai Prompt 8 selesai dan semua tes lolos.

Urutan: 0 Audit → 1 RBAC & wilayah → 2 Anonim di database → 3 Timestamp → 4 Penunjukan petugas →
5 Halaman Admin, NIK, verifikasi RW → 6 Riwayat laporan → 7 Ganti nama SIPADU → 8 Uji akhir.

---

## Keputusan desain anonim di database (dipilih Volt, 8 Des 2026)

Masalah sebelumnya: laporan anonim tetap menyimpan `pelaporId` di dokumen `laporan` yang terbaca semua akun, dan
semua warga mengunduh semua laporan. Anonimitas hanya di tampilan.

**Keputusan: anonim penuh.** Identitas pelapor hanya bisa dibaca **pelapor sendiri**. RT, RW, dan Lurah tidak bisa melihatnya
dari aplikasi. Cloud Functions (Admin SDK) tetap tahu untuk mengirim notifikasi, dan data tetap tersimpan di server
(bisa dibuka lewat Firebase Console bila ada penyalahgunaan).

Prinsip desainnya:
- Dokumen `laporan/{id}` laporan anonim **tidak menyimpan** `pelaporId` maupun nama. Identitas disimpan di
  `laporanPrivat/{id}` → `{ pelaporId, createdAt }`.
- Untuk konsistensi, laporan **non-anonim juga** disimpan identitasnya di `laporanPrivat`, sedangkan `laporan` hanya memuat
  `namaPelapor` (atau "Anonim"). Jadi kueri dan rules hanya punya satu jalur.
- Laporan dibuat lewat Cloud Function callable `createLaporan` (bukan tulis langsung dari klien), supaya dua dokumen ditulis
  bersamaan dan `rw`/`rt` diambil dari profil, bukan dari klien.
- Riwayat milik warga dibaca lewat `laporanPrivat where pelaporId == uid`, lalu dokumen `laporan` diambil per ID.
- Komentar oleh pelapor anonim tidak boleh membocorkan identitas: `uidPengirim` disimpan di dokumen privat komentar,
  dan nama tampil sebagai "Pelapor (Anonim)". `riwayatStatus` juga tidak mencatat UID pelapor.
- Path foto di Storage tidak boleh memuat UID pelapor (mis. pakai `laporan/{laporanId}/foto.jpg`).
- Wilayah `rw`/`rt` tetap tersimpan di laporan anonim (dibutuhkan untuk penunjukan RT). Ini disebut di laporan TA sebagai batasan.

---

## Prompt 0 — Audit kode (branch: `revisi/0-audit`)

```
Baca CLAUDE.md dan docs/REVISI_PENGUJI.md. Jangan ubah kode apa pun di sesi ini.

Tugas:
1. Pelajari struktur project: arsitektur, lokasi tiap layar, ViewModel/repository, folder functions/,
   firestore.rules, storage.rules (jika ada), firebase.json, dan perintah build/test.
2. Isi semua TODO di CLAUDE.md yang bisa dijawab dari kode. Tandai perbedaan antara kode dan CLAUDE.md.
3. Di setiap poin 6–10 di docs/REVISI_PENGUJI.md, isi bagian "Cek kode" dengan temuan nyata, termasuk:
   - tipe dan satuan semua field waktu;
   - di mana status "Menunggu ACC Tugas" dan klaim tugas dipakai (app, rules, functions);
   - apakah onNewComment memakai role yang dikirim klien;
   - path upload foto di Storage dan isi storage.rules;
   - query apa saja yang dipakai warga untuk membaca laporan.
4. Pastikan Firebase Emulator Suite bisa jalan (firestore, auth, functions, storage). Jika belum ada konfigurasi
   emulator atau proyek tes rules, usulkan setup-nya (jangan dibuat dulu).

Kriteria selesai: CLAUDE.md tanpa TODO yang bisa dijawab dari kode; daftar temuan per poin ada di REVISI_PENGUJI.md.
Akhiri dengan ringkasan temuan yang paling berisiko.
```

---

## Prompt 1 — RBAC, wilayah RW/RT, dan keamanan (branch: `revisi/1-rbac`)

```
Kerjakan poin 9 di docs/REVISI_PENGUJI.md dan aturan wilayah di CLAUDE.md. Mulai dengan rencana di plan mode.

Lingkup:
1. Siapkan Firebase Emulator dan proyek tes rules (@firebase/rules-unit-testing) jika belum ada.
2. Tulis tes DULU untuk setiap celah a–o di poin 9, jalankan, dan tunjukkan tes itu gagal pada rules sekarang.
3. Tambah field rw, rt (String "01"–"12"), aktif, statusAkun di users; rw, rt di laporan. Gunakan custom claims
   role, rw, rt, statusAkun, dan rules membaca request.auth.token (bukan get() ke users).
   Ingat: nomor RT berulang di tiap RW, selalu cocokkan rw + rt bersama.
4. firestore.rules:
   - users: pemilik hanya boleh mengubah nama dan fcmToken (affectedKeys().hasOnly). Tidak boleh membuat dokumen
     dengan role selain warga. users read dibatasi (pemilik; pengawas untuk warga di RW-nya; admin semua).
   - laporan: read sesuai peran (warga: miliknya, lihat Prompt 2; petugas: yang ditugaskan; pengawas: rw sama;
     admin: semua). Update per transisi status sesuai tabel poin 8, dengan field yang boleh berubah dibatasi.
     Warga/pelapor tidak boleh mengubah status, rw, rt, atau field penugasan. Delete dilarang.
   - komentar: create hanya jika uidPengirim == auth.uid dan pengirim boleh membaca laporan induknya.
   - Akun aktif == false atau statusAkun != aktif (warga) ditolak untuk operasi tulis.
5. storage.rules: hanya akun masuk; foto laporan hanya bisa diunggah pelapor saat membuat laporan; foto penyelesaian
   hanya oleh petugas yang ditugaskan; batasi ukuran (mis. 5 MB) dan contentType image/*.
6. Cloud Functions: onNewComment dan fungsi lain TIDAK BOLEH memakai role/nama dari data kiriman klien;
   ambil dari custom claims atau dokumen users.
7. Sesuaikan UI: tombol aksi hanya muncul untuk peran/status/wilayah yang benar, dan error izin ditampilkan dengan
   pesan yang jelas (bukan crash).

Kriteria selesai:
- Semua tes rules a–o lolos, dan tes positif (alur normal tiap peran) juga lolos.
- Aplikasi tetap bisa dipakai di emulator untuk alur: daftar warga, kirim laporan, verifikasi hasil.
- Perbarui docs/REVISI_PENGUJI.md: centang langkah poin 9 yang selesai, ubah status di Ringkasan, tulis yang belum.
Jangan deploy.
```

---

## Prompt 2 — Anonim berlaku di database (branch: `revisi/2-anonim`)

```
Baca bagian "Keputusan desain anonim" di docs/PROMPT_APLIKASI.md (atau yang saya tempel di bawah) dan poin 9 celah h
di docs/REVISI_PENGUJI.md. Mulai dengan rencana di plan mode.

Tujuan: identitas pelapor laporan anonim tidak bisa dibaca klien lain dari database, bukan hanya disembunyikan di UI.
Identitas hanya bisa dibaca pelapor sendiri; RT, RW, dan Lurah tidak bisa. Cloud Functions (Admin SDK) tetap bisa.

Lingkup:
1. Skema baru:
   - laporan/{id}: hapus pelaporId. Simpan isAnonim, namaPelapor ("Anonim" bila anonim), rw, rt, dan field lain.
   - laporanPrivat/{id}: { pelaporId, createdAt } untuk SEMUA laporan (anonim maupun tidak).
   - laporan/{id}/komentar/{kid}: untuk komentar pelapor anonim, uidPengirim tidak disimpan di dokumen publik;
     simpan di laporan/{id}/komentarPrivat/{kid} dan tampilkan nama "Pelapor (Anonim)".
2. Cloud Function callable createLaporan: validasi input, ambil rw/rt dari custom claims, cek statusAkun aktif,
   tulis laporan + laporanPrivat dalam satu batch, upload foto ke path tanpa UID (laporan/{laporanId}/...).
   Klien tidak boleh lagi menulis langsung ke koleksi laporan (create: false di rules).
3. Rules:
   - laporanPrivat: read hanya jika resource.data.pelaporId == request.auth.uid (admin pun tidak);
     write hanya lewat Admin SDK.
   - laporan read untuk warga: hanya jika laporanPrivat/{id}.pelaporId == auth.uid (pakai get()).
     Warga TIDAK BOLEH lagi bisa list/membaca semua laporan.
   - komentarPrivat: sama seperti laporanPrivat.
4. Riwayat warga: query laporanPrivat where pelaporId == uid, lalu baca laporan per ID (atau via listener per dokumen).
   Statistik di halaman utama warga (Total Laporan / Laporan Selesai) dihitung hanya dari laporan miliknya,
   atau dari dokumen statistik agregat yang ditulis Cloud Function.
5. Cloud Functions notifikasi (onStatusUpdate, onNewComment) membaca pelaporId dari laporanPrivat.
6. riwayatStatus tidak mencatat UID pelapor; untuk aksi warga tulis olehRole "warga" saja.
7. Skrip migrasi untuk data uji lama: pindahkan pelaporId ke laporanPrivat lalu hapus dari laporan.
   Tampilkan skripnya, jangan jalankan sebelum saya setujui.

Tes rules (wajib):
- RT, RW, Lurah, dan warga lain tidak bisa membaca laporanPrivat atau komentarPrivat laporan anonim.
- Dokumen laporan anonim tidak memuat pelaporId atau UID apa pun milik pelapor.
- Warga hanya bisa membaca laporan miliknya; list semua laporan ditolak.
- Klien tidak bisa membuat laporan langsung tanpa createLaporan.

Kriteria selesai: tes lolos; di emulator, laporan anonim tampil "Anonim" di semua peran, pelapor tetap melihat laporannya
di riwayat dan menerima notifikasi. Perbarui docs/REVISI_PENGUJI.md (celah h dan catatan "Langkah dokumen":
Bab 1.4 poin 3, 4.1.2, 4.1.3, 5.1 poin 4, 5.2 poin 5 perlu ditulis ulang karena anonimitas kini di tingkat database).
```

---

## Prompt 3 — Tipe data waktu (branch: `revisi/3-timestamp`)

```
Kerjakan poin 6 di docs/REVISI_PENGUJI.md. Mulai dengan rencana di plan mode.

1. Seragamkan semua field waktu ke Firestore Timestamp yang diisi server (FieldValue.serverTimestamp() di klien,
   atau Timestamp dari Admin SDK di Cloud Functions): laporan.createdAt, laporan.updatedAt, komentar.createdAt,
   notifikasi.createdAt, dan field waktu baru lain (assignedAt, verifiedAt, verifiedAkunAt).
2. Sesuaikan model Kotlin, mapping Firestore, orderBy, dan format tampilan tanggal (zona Asia/Jakarta, format Indonesia).
3. Rules memastikan createdAt == request.time saat create dan tidak bisa diubah setelahnya.
4. Skrip migrasi data uji lama Long → Timestamp. Tampilkan, jangan jalankan sebelum saya setujui.

Kriteria selesai: tidak ada lagi field waktu bertipe Long; daftar laporan, komentar, dan notifikasi terurut benar di emulator;
tes rules createdAt lolos. Perbarui checklist poin 6 dan tulis tabel tipe data final untuk Tabel 4.2–4.4.
```

---

## Prompt 4 — Penunjukan petugas, hapus klaim (branch: `revisi/4-penunjukan`)

```
Kerjakan poin 8 di docs/REVISI_PENGUJI.md. Mulai dengan rencana di plan mode.

1. Hapus fitur klaim tugas dan status "Menunggu ACC Tugas" di SEMUA tempat: UI, ViewModel, konstanta, rules,
   Cloud Functions, teks notifikasi. Status tinggal: Menunggu, Diproses, Menunggu Verifikasi, Selesai.
   Jadikan nilai status dan role konstanta tunggal (enum/objek) agar tidak ada string tersebar.
2. Penunjukan RT:
   - Ketua RW hanya untuk laporan dan RT di RW-nya; Lurah untuk semua RW.
   - Cloud Function callable assignPetugas(laporanId, petugasUid): cek peran dan wilayah pemanggil, cek petugas aktif
     dan rw sama dengan laporan, cek status masih Menunggu dalam transaksi, lalu set assignedPetugasId, assignedBy,
     assignedByRole, assignedAt, status Diproses.
   - Ganti petugas saat Diproses dengan fungsi yang sama (mode ganti), dicatat di riwayat.
   - UI: tombol "Tunjuk Petugas" → dialog daftar Ketua RT (untuk RW: hanya RT 01–12 di RW-nya; untuk Lurah: pilih RW dulu).
3. Antrean: RT hanya melihat laporan yang ditugaskan kepadanya; RW melihat laporan RW-nya; Lurah melihat semua
   dengan filter RW dan status.
4. Verifikasi hasil oleh RW wilayahnya atau Lurah: set verifiedBy, verifiedByRole, verifiedAt; tolak wajib alasan.
5. Notifikasi: ke Ketua RT yang ditunjuk ("Anda ditunjuk menangani laporan ..."), ke pelapor (status Diproses),
   ke RW/Lurah saat hasil dikirim (Menunggu Verifikasi).
6. Skrip seed admin pertama (Node + Admin SDK, dijalankan manual): buat akun Lurah, set custom claims, dokumen users.
   Bisa juga membuat data uji: RW 01 dan RW 02, masing-masing RT 01 dan RT 02, beberapa warga dan laporan.
   Skrip hanya boleh jalan ke emulator kecuali diberi flag eksplisit.
7. Data uji berstatus "Menunggu ACC Tugas": skrip migrasi ke Menunggu. Tampilkan, jangan jalankan.

Tes: RW 01 tidak bisa menunjuk RT di RW 02; RT tidak bisa mengubah laporan yang tidak ditugaskan kepadanya;
dua penunjukan bersamaan hanya satu yang berhasil; Lurah bisa menunjuk dan memverifikasi di semua RW.
Kriteria selesai: tes lolos; alur Menunggu → Diproses → Menunggu Verifikasi → Selesai/tolak berjalan di emulator
dengan notifikasi. Perbarui checklist poin 8 dan daftar skenario Black Box yang berubah (U07, U08, skenario baru).
```

---

## Prompt 5 — Halaman Admin, NIK, verifikasi oleh Ketua RW (branch: `revisi/5-admin-nik`)

```
Kerjakan poin 7a di docs/REVISI_PENGUJI.md. Mulai dengan rencana di plan mode.

1. Registrasi warga lewat Cloud Function callable registerWarga(nama, nik, rw, rt, email, password):
   - NIK wajib ^[0-9]{16}$, unik lewat dokumen nikIndex/{nik} dalam transaksi (tolak "NIK sudah terdaftar").
   - Buat akun Auth, users/{uid} (role warga, statusAkun menunggu, rw, rt), users/{uid}/private/identitas {nik},
     custom claims. Jika salah satu langkah gagal, hapus akun Auth yang telanjur dibuat.
   - Form: field NIK keyboard angka maks 16 digit, dropdown RW lalu RT 01–12, pesan error jelas.
2. Verifikasi pendaftaran oleh Ketua RW (bukan Lurah):
   - Layar "Warga menunggu verifikasi" untuk RW: hanya warga di RW-nya, NIK tersamar (3174********0001).
   - Cloud Function verifyWarga(uid, terima|tolak, alasan): cek pemanggil pengawas dengan rw sama; set statusAkun,
     verifiedAkunBy, verifiedAkunAt, custom claim; notifikasi ke warga.
   - Warga belum aktif bisa masuk dan melihat status akunnya, tetapi tidak bisa membuat laporan.
3. Halaman Admin (Lurah), hanya untuk role admin, diarahkan otomatis setelah login:
   - Daftar pengguna dengan filter peran dan RW, pencarian nama/email.
   - Buat user Ketua RW (pilih RW) dan Ketua RT (pilih RW lalu RT) via Cloud Function createUserByAdmin;
     tolak jika jabatan pada wilayah itu sudah ada akun aktif.
   - Ubah peran/wilayah (setUserRole) dan nonaktifkan/aktifkan akun (setUserActive: Auth disabled + aktif=false).
   - Semua fungsi admin cek token.role == 'admin'. Jangan pakai createUserWithEmailAndPassword di klien.
4. NIK hanya terbaca pemilik dan admin; nikIndex deny all untuk klien; NIK tidak pernah ditulis ke log atau notifikasi.

Tes: warga tidak bisa memanggil fungsi admin; NIK 15 digit / huruf / duplikat ditolak; RW 01 tidak bisa memverifikasi
warga RW 02; RT/RW tidak bisa membaca NIK penuh; akun nonaktif tidak bisa masuk.
Kriteria selesai: tes lolos; di emulator Lurah bisa membuat akun RW dan RT, warga baru diverifikasi RW lalu bisa melapor.
Perbarui checklist poin 7a.
```

---

## Prompt 6 — Riwayat laporan (branch: `revisi/6-riwayat`)

```
Kerjakan poin 7c di docs/REVISI_PENGUJI.md. Mulai dengan rencana di plan mode.

1. Subkoleksi laporan/{id}/riwayatStatus/{rid}: dariStatus, keStatus, olehUid (kosong untuk aksi pelapor anonim),
   olehRole, catatan, createdAt (Timestamp). Ditulis HANYA oleh Cloud Functions (onStatusUpdate dan fungsi penunjukan),
   termasuk penunjukan/penggantian petugas dan penolakan hasil dengan alasan. Klien tidak boleh menulis.
2. Halaman detail laporan: lini masa riwayat (Dilaporkan → Ditunjuk ke RT 03/RW 07 oleh Ketua RW 07 → Hasil dikirim →
   Ditolak: alasan → Selesai), dengan tanggal dan jam.
3. Halaman Riwayat per peran: warga = laporan miliknya (lewat laporanPrivat); RT = laporan yang pernah ditugaskan
   kepadanya; RW = laporan di RW-nya; Lurah = semua dengan filter RW dan status. Listener dilepas di onDispose.
4. Rules: riwayatStatus terbaca oleh siapa saja yang boleh membaca laporan induknya.

Tes: klien tidak bisa menulis riwayatStatus; riwayat laporan anonim tidak memuat UID pelapor.
Kriteria selesai: satu laporan uji melewati semua status dan lini masanya lengkap di emulator. Perbarui checklist poin 7c.
```

---

## Prompt 7 — Ganti nama menjadi SIPADU (branch: `revisi/7-sipadu`)

```
Kerjakan poin 10 di docs/REVISI_PENGUJI.md. Nama baru: SIPADU (Sistem Informasi Pengaduan Terpadu).

1. Ganti app_name, judul TopAppBar, semua teks UI, dan teks notifikasi di Cloud Functions.
2. Rename tema/kelas yang memuat nama lama (mis. LaporPakTheme → SipaduTheme) bila ada.
3. JANGAN ubah applicationId, namespace, atau nama paket.
4. Beri tahu saya file ikon launcher yang perlu diganti (saya siapkan sendiri).
5. Tampilkan hasil pencarian "LaporPak" yang tersisa beserta alasannya bila memang dibiarkan.

Kriteria selesai: aplikasi di emulator menampilkan SIPADU di launcher, TopAppBar, dan notifikasi. Perbarui checklist poin 10.
```

---

## Prompt 8 — Uji akhir dan ringkasan untuk laporan (branch: `revisi/8-uji-akhir`)

```
Semua revisi aplikasi sudah dikerjakan. Jangan menambah fitur.

1. Jalankan seluruh tes rules dan tes lain yang ada; laporkan hasilnya.
2. Jalankan skrip seed ke emulator, lalu tuliskan langkah uji manual end-to-end untuk tiap peran (Lurah, Ketua RW,
   Ketua RT, warga anonim dan non-anonim) yang bisa saya ikuti sambil mengambil tangkapan layar untuk Bab 4.
3. Susun docs/catatan_laporan.md berisi:
   - skema Firestore final (tabel per koleksi: field, tipe, keterangan, PK/FK) untuk Tabel 4.1 dst.;
   - matriks RBAC final (peran × operasi × kondisi) untuk Tabel 4.5;
   - daftar transisi status final untuk diagram state;
   - daftar skenario Black Box baru/berubah dalam format Tabel 4.6;
   - bagian laporan TA yang wajib ditulis ulang per poin.
4. Daftar langkah deploy (rules, storage rules, functions) ke project Firebase asli. Jangan jalankan; saya yang deploy.
5. Perbarui status semua poin aplikasi di docs/REVISI_PENGUJI.md.
```

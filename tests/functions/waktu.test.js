// Revisi poin 6: semua field waktu bertipe Timestamp dari server, nama createdAt/updatedAt, dan urutan daftar benar.
const {Timestamp: AdminTs} = require("firebase-admin/firestore");
const {
  collection, query, where, orderBy, getDocs, doc, updateDoc, serverTimestamp, Timestamp,
} = require("firebase/firestore");
const {buatKonteks, poll, tunggu} = require("./klien");

const k = buatKonteks("waktu");
let warga; let rw;
beforeAll(async () => {
  await k.buatAkun("wWarga", {nama: "Warga Waktu", role: "warga", rw: "10", rt: "01", statusAkun: "aktif", aktif: true});
  await k.buatAkun("wRw", {nama: "Ketua RW 10", role: "pengawas", rw: "10", aktif: true});
  [warga, rw] = await Promise.all([k.masuk("wWarga"), k.masuk("wRw")]);
});
afterAll(() => k.tutup());

// Field yang namanya berakhiran "At" atau bernama "timestamp" tidak boleh bertipe number.
function cekTipeWaktu(data, label) {
  expect(data).not.toHaveProperty("timestamp");
  for (const [f, v] of Object.entries(data)) {
    if (/At$/.test(f)) {
      expect({field: `${label}.${f}`, timestamp: v instanceof AdminTs}).toEqual({field: `${label}.${f}`, timestamp: true});
    }
  }
}

test("createLaporan/kirimKomentar/notifikasi menulis createdAt (dan updatedAt) Timestamp server, tanpa Long", async () => {
  const sebelum = Date.now();
  const {laporanId} = await warga.panggil("createLaporan", {judul: "Uji waktu", deskripsi: "x", isAnonim: false});
  const lap = (await k.aDb.doc(`laporan/${laporanId}`).get()).data();
  cekTipeWaktu(lap, "laporan");
  expect(lap.createdAt.toMillis()).toBeGreaterThanOrEqual(sebelum - 5000);
  expect(lap.updatedAt.toMillis()).toBe(lap.createdAt.toMillis());

  const {komentarId} = await rw.panggil("kirimKomentar", {laporanId, teks: "Diterima"});
  cekTipeWaktu((await k.aDb.doc(`laporan/${laporanId}/komentar/${komentarId}`).get()).data(), "komentar");

  const notif = await poll(async () => (await k.aDb.collection("users/wWarga/notifikasi").get()).docs[0]);
  cekTipeWaktu(notif.data(), "notifikasi");
  expect((await k.aDb.doc("users/wWarga").get()).data()).not.toHaveProperty("timestamp");

  // Transisi oleh klien: updatedAt dan assignedAt diisi server, createdAt tetap.
  await k.buatAkun("wRt", {nama: "Ketua RT 01/10", role: "petugas", rw: "10", rt: "01", aktif: true});
  await updateDoc(doc(rw.db, "laporan", laporanId), {
    status: "Diproses", assignedPetugasId: "wRt", assignedPetugasNama: "Ketua RT 01/10",
    assignedBy: "wRw", assignedByRole: "pengawas", assignedAt: serverTimestamp(), updatedAt: serverTimestamp(),
  });
  const sesudah = (await k.aDb.doc(`laporan/${laporanId}`).get()).data();
  cekTipeWaktu(sesudah, "laporan");
  expect(sesudah.createdAt.toMillis()).toBe(lap.createdAt.toMillis());
  expect(sesudah.updatedAt.toMillis()).toBeGreaterThan(lap.updatedAt.toMillis());
  expect(sesudah.assignedAt.toMillis()).toBe(sesudah.updatedAt.toMillis());
  // updatedAt dari jam HP ditolak.
  await expect(updateDoc(doc(rw.db, "laporan", laporanId), {status: "Diproses", updatedAt: Timestamp.now()}))
      .rejects.toThrow();
});

test("urutan: laporan terbaru di atas, komentar terlama di atas, notifikasi terbaru di atas (orderBy createdAt)", async () => {
  const id = [];
  for (const j of ["Pertama", "Kedua", "Ketiga"]) {
    id.push((await warga.panggil("createLaporan", {judul: j, deskripsi: "x", isAnonim: false})).laporanId);
    await tunggu(30);
  }
  // Riwayat warga (laporanPrivat) dan Daftar RW (laporan where rw) — query yang sama dengan aplikasi.
  const riwayat = await getDocs(query(collection(warga.db, "laporanPrivat"),
      where("pelaporId", "==", "wWarga"), orderBy("createdAt", "desc")));
  expect(riwayat.docs.map((d) => d.id).slice(0, 3)).toEqual([...id].reverse());
  const daftar = await getDocs(query(collection(rw.db, "laporan"), where("rw", "==", "10"), orderBy("createdAt", "desc")));
  expect(daftar.docs.map((d) => d.id).slice(0, 3)).toEqual([...id].reverse());

  for (const t of ["k1", "k2", "k3"]) {
    await rw.panggil("kirimKomentar", {laporanId: id[0], teks: t});
    await tunggu(30);
  }
  const kom = await getDocs(query(collection(rw.db, "laporan", id[0], "komentar"), orderBy("createdAt", "asc")));
  expect(kom.docs.map((d) => d.data().teks)).toEqual(["k1", "k2", "k3"]);

  // Notifikasi warga: tiga tanggapan RW di atas, urut terbaru dulu.
  const notif = await poll(async () => {
    const s = await getDocs(query(collection(warga.db, "users", "wWarga", "notifikasi"), orderBy("createdAt", "desc")));
    const teks = s.docs.map((d) => d.data().body).filter((b) => /"k[123]"/.test(b));
    return teks.length === 3 ? teks : null;
  });
  expect(notif.map((b) => b.match(/"(k\d)"/)[1])).toEqual(["k3", "k2", "k1"]);
});

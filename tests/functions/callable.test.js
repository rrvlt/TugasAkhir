// Tes callable createLaporan dan kirimKomentar (celah e, f, h, o) dengan client SDK di emulator.
const {doc, getDoc, getDocs, collection} = require("firebase/firestore");
const {buatKonteks, poll} = require("./klien");

const k = buatKonteks("callable");
let warga; let wargaLain; let wargaMenunggu; let rw; let rwLain; let lurah; let rt;

const WARGA = {role: "warga", rw: "08", rt: "04", statusAkun: "aktif", aktif: true};

beforeAll(async () => {
  await k.buatAkun("cWarga", {nama: "Siti Pelapor", ...WARGA});
  await k.buatAkun("cWargaLain", {nama: "Tetangga", ...WARGA});
  await k.buatAkun("cMenunggu", {nama: "Baru", ...WARGA, statusAkun: "menunggu"});
  await k.buatAkun("cRw", {nama: "Ketua RW 08", role: "pengawas", rw: "08", aktif: true});
  await k.buatAkun("cRwLain", {nama: "Ketua RW 09", role: "pengawas", rw: "09", aktif: true});
  await k.buatAkun("cLurah", {nama: "Lurah", role: "admin", aktif: true});
  await k.buatAkun("cRt", {nama: "Ketua RT 04/08", role: "petugas", rw: "08", rt: "04", aktif: true});
  [warga, wargaLain, wargaMenunggu, rw, rwLain, lurah, rt] = await Promise.all(
      ["cWarga", "cWargaLain", "cMenunggu", "cRw", "cRwLain", "cLurah", "cRt"].map((u) => k.masuk(u)));
});

afterAll(() => k.tutup());

// Semua UID milik pelapor yang tidak boleh muncul di dokumen publik.
const bocor = (obj) => JSON.stringify(obj).includes("cWarga");

describe("createLaporan", () => {
  test("[h] laporan anonim: dokumen laporan tidak memuat UID/nama pelapor; identitas hanya di laporanPrivat", async () => {
    const {laporanId} = await warga.panggil("createLaporan", {judul: "Kabel menjuntai", deskripsi: "Bahaya", isAnonim: true});
    const lap = (await k.aDb.collection("laporan").doc(laporanId).get()).data();
    expect(lap).not.toHaveProperty("pelaporId");
    expect(bocor(lap)).toBe(false);
    expect(JSON.stringify(lap)).not.toContain("Siti");
    expect(lap).toMatchObject({namaPelapor: "Anonim", isAnonim: true, status: "Menunggu", rw: "08", rt: "04", imageUrl: ""});
    const privat = (await k.aDb.collection("laporanPrivat").doc(laporanId).get()).data();
    expect(privat.pelaporId).toBe("cWarga");
    // Pelapor bisa membaca keduanya; RW, Lurah, warga lain tidak bisa membaca laporanPrivat.
    await expect(getDoc(doc(warga.db, "laporanPrivat", laporanId))).resolves.toBeTruthy();
    for (const p of [rw, lurah, wargaLain]) {
      await expect(getDoc(doc(p.db, "laporanPrivat", laporanId))).rejects.toThrow();
    }
    expect((await getDoc(doc(rw.db, "laporan", laporanId))).data().namaPelapor).toBe("Anonim");
  });

  test("laporan biasa: nama pelapor tampil, tetapi UID tetap hanya di laporanPrivat", async () => {
    const {laporanId} = await warga.panggil("createLaporan", {judul: "Jalan retak", deskripsi: "x", isAnonim: false});
    const lap = (await k.aDb.collection("laporan").doc(laporanId).get()).data();
    expect(lap.namaPelapor).toBe("Siti Pelapor");
    expect(lap).not.toHaveProperty("pelaporId");
  });

  test("[n] rw/rt dari claims, bukan dari input klien", async () => {
    const {laporanId} = await warga.panggil("createLaporan",
        {judul: "Coba pindah RW", deskripsi: "x", isAnonim: false, rw: "01", rt: "01", status: "Selesai", pelaporId: "lain"});
    const lap = (await k.aDb.collection("laporan").doc(laporanId).get()).data();
    expect(lap).toMatchObject({rw: "08", rt: "04", status: "Menunggu"});
    expect((await k.aDb.collection("laporanPrivat").doc(laporanId).get()).data().pelaporId).toBe("cWarga");
  });

  test("[o] warga menunggu verifikasi ditolak", async () => {
    await expect(wargaMenunggu.panggil("createLaporan", {judul: "a", deskripsi: "b", isAnonim: false}))
        .rejects.toMatchObject({code: "functions/failed-precondition"});
  });

  test("[e] staf tidak bisa membuat laporan", async () => {
    for (const p of [rw, lurah, rt]) {
      await expect(p.panggil("createLaporan", {judul: "a", deskripsi: "b", isAnonim: false}))
          .rejects.toMatchObject({code: "functions/permission-denied"});
    }
  });

  test("[e] input tidak valid ditolak", async () => {
    await expect(warga.panggil("createLaporan", {judul: "  ", deskripsi: "b", isAnonim: false}))
        .rejects.toMatchObject({code: "functions/invalid-argument"});
    await expect(warga.panggil("createLaporan", {judul: "x".repeat(151), deskripsi: "b", isAnonim: false}))
        .rejects.toMatchObject({code: "functions/invalid-argument"});
    await expect(warga.panggil("createLaporan", {judul: "a", deskripsi: "b", isAnonim: "ya"}))
        .rejects.toMatchObject({code: "functions/invalid-argument"});
  });

  test("tanpa login ditolak", async () => {
    await expect(k.hp("tamu").panggil("createLaporan", {judul: "a", deskripsi: "b", isAnonim: false}))
        .rejects.toMatchObject({code: "functions/unauthenticated"});
  });
});

describe("kirimKomentar", () => {
  let anonId;
  beforeAll(async () => {
    ({laporanId: anonId} = await warga.panggil("createLaporan", {judul: "Anonim komentar", deskripsi: "x", isAnonim: true}));
  });

  test("[h] komentar pelapor laporan anonim tanpa UID/nama/foto di dokumen publik", async () => {
    const {komentarId} = await warga.panggil("kirimKomentar", {laporanId: anonId, teks: "Sudah seminggu"});
    const kom = (await k.aDb.doc(`laporan/${anonId}/komentar/${komentarId}`).get()).data();
    expect(kom).not.toHaveProperty("uidPengirim");
    expect(bocor(kom)).toBe(false);
    expect(kom).toMatchObject({namaPengirim: "Pelapor (Anonim)", role: "warga", fotoProfil: "", isPelapor: true});
    expect((await k.aDb.doc(`laporan/${anonId}/komentarPrivat/${komentarId}`).get()).data().uidPengirim).toBe("cWarga");
    await expect(getDoc(doc(rw.db, "laporan", anonId, "komentarPrivat", komentarId))).rejects.toThrow();
    await expect(getDoc(doc(lurah.db, "laporan", anonId, "komentarPrivat", komentarId))).rejects.toThrow();
    // RW membaca daftar komentar: tidak ada UID pelapor.
    const daftar = await getDocs(collection(rw.db, "laporan", anonId, "komentar"));
    expect(bocor(daftar.docs.map((d) => d.data()))).toBe(false);
  });

  test("[f] identitas staf dari server: role dan nama sesuai akun", async () => {
    const {komentarId} = await rw.panggil("kirimKomentar", {laporanId: anonId, teks: "Segera ditindaklanjuti"});
    const kom = (await k.aDb.doc(`laporan/${anonId}/komentar/${komentarId}`).get()).data();
    expect(kom).toMatchObject({namaPengirim: "Ketua RW 08", role: "pengawas", uidPengirim: "cRw", isPelapor: false});
  });

  test("[f][m] warga lain, RW lain, RT yang tidak ditugaskan ditolak", async () => {
    for (const p of [wargaLain, rwLain, rt]) {
      await expect(p.panggil("kirimKomentar", {laporanId: anonId, teks: "ikut"}))
          .rejects.toMatchObject({code: "functions/permission-denied"});
    }
  });

  test("[o] warga menunggu ditolak; teks kosong/terlalu panjang ditolak", async () => {
    await expect(wargaMenunggu.panggil("kirimKomentar", {laporanId: anonId, teks: "halo"}))
        .rejects.toMatchObject({code: "functions/failed-precondition"});
    await expect(warga.panggil("kirimKomentar", {laporanId: anonId, teks: " "}))
        .rejects.toMatchObject({code: "functions/invalid-argument"});
    await expect(warga.panggil("kirimKomentar", {laporanId: anonId, teks: "x".repeat(1001)}))
        .rejects.toMatchObject({code: "functions/invalid-argument"});
  });

  test("notifikasi: komentar pelapor anonim sampai ke RW sebagai 'Pelapor (Anonim)'; tanggapan RW sampai ke pelapor", async () => {
    const keRw = await poll(async () => (await k.aDb.collection("users").doc("cRw").collection("notifikasi").get())
        .docs.map((d) => d.data()).find((n) => n.body.includes("Sudah seminggu")));
    expect(keRw.body.startsWith("Pelapor (Anonim):")).toBe(true);
    expect(JSON.stringify(keRw)).not.toContain("Siti");
    const kePelapor = await poll(async () => (await k.aDb.collection("users").doc("cWarga").collection("notifikasi").get())
        .docs.map((d) => d.data()).find((n) => n.body.includes("Segera ditindaklanjuti")));
    expect(kePelapor.title).toBe("Tanggapan dari Pengawas");
  });
});

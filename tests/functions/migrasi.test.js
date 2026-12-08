// Tes skrip migrasi data lama → laporanPrivat, hanya di emulator (data format sebelum revisi).
const path = require("path");
const {execFileSync} = require("child_process");
const {buatKonteks} = require("./klien");

const k = buatKonteks("migrasi");
afterAll(() => k.tutup());

const jalankan = (...a) => execFileSync(process.execPath,
    [path.join(__dirname, "..", "scripts", "migrasi-laporan-privat.js"), ...a],
    {env: {...process.env, GCLOUD_PROJECT: "demo-sipadu"}, encoding: "utf8"});

test("migrasi memindahkan identitas pelapor, idempoten, dan dry-run tidak menulis", async () => {
  const db = k.aDb;
  await db.collection("users").doc("mWarga").set({nama: "Lama", role: "warga", rw: "11", rt: "02"});
  // Laporan format lama: pelaporId di dokumen, anonim masih menyimpan nama asli, tanpa rw/rt.
  await db.collection("laporan").doc("mAnon").set({
    judul: "Lama anonim", pelaporId: "mWarga", isAnonim: true, namaPelapor: "Lama", status: "Menunggu",
    timestamp: 1700000000000, imageUrl: "",
  });
  await db.collection("laporan").doc("mAnon").collection("komentar").doc("k1").set({
    uidPengirim: "mWarga", namaPengirim: "Lama", role: "warga", teks: "x", fotoProfil: "https://foto", timestamp: 1,
  });
  await db.collection("laporan").doc("mAnon").collection("komentar").doc("k2").set({
    uidPengirim: "petugasLama", namaPengirim: "RT", role: "petugas", teks: "y", timestamp: 2,
  });
  await db.collection("laporan").doc("mBiasa").set({
    judul: "Lama biasa", pelaporId: "mWarga", isAnonim: false, namaPelapor: "Lama", status: "Selesai",
    timestamp: 1700000001000, imageUrl: "", rw: "11", rt: "02",
  });

  // Dry-run: tidak mengubah apa pun.
  const rencana = jalankan();
  expect(rencana).toContain("DRY-RUN");
  expect(rencana).not.toContain("mWarga"); // UID pelapor tidak dicetak
  expect((await db.doc("laporan/mAnon").get()).data().pelaporId).toBe("mWarga");
  expect((await db.doc("laporanPrivat/mAnon").get()).exists).toBe(false);

  jalankan("--tulis");
  const anon = (await db.doc("laporan/mAnon").get()).data();
  expect(anon).not.toHaveProperty("pelaporId");
  expect(anon).toMatchObject({namaPelapor: "Anonim", rw: "11", rt: "02"});
  const priv = (await db.doc("laporanPrivat/mAnon").get()).data();
  expect(priv.pelaporId).toBe("mWarga");
  expect(priv.createdAt.toMillis()).toBe(1700000000000);
  const k1 = (await db.doc("laporan/mAnon/komentar/k1").get()).data();
  expect(k1).not.toHaveProperty("uidPengirim");
  expect(k1).toMatchObject({namaPengirim: "Pelapor (Anonim)", fotoProfil: "", isPelapor: true});
  expect((await db.doc("laporan/mAnon/komentarPrivat/k1").get()).data().uidPengirim).toBe("mWarga");
  const k2 = (await db.doc("laporan/mAnon/komentar/k2").get()).data();
  expect(k2).toMatchObject({uidPengirim: "petugasLama", isPelapor: false});
  const biasa = (await db.doc("laporan/mBiasa").get()).data();
  expect(biasa).not.toHaveProperty("pelaporId");
  expect(biasa.namaPelapor).toBe("Lama");

  // Idempoten: jalankan ulang tidak mengubah apa pun.
  const ulang = jalankan("--tulis");
  expect(ulang).not.toContain("laporan/mAnon:");
  expect(ulang).not.toContain("laporan/mBiasa:");
});

test("skrip menolak ke project asli tanpa --ya dan kredensial", () => {
  expect(() => jalankan("--project-asli")).toThrow();
});

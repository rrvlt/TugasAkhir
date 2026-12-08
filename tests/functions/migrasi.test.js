// Tes skrip migrasi data lama → laporanPrivat, hanya di emulator (data format sebelum revisi).
const path = require("path");
const {execFileSync} = require("child_process");
const {Timestamp} = require("firebase-admin/firestore");
const {buatKonteks} = require("./klien");

const k = buatKonteks("migrasi");
afterAll(() => k.tutup());

const skrip = (nama) => (...a) => execFileSync(process.execPath,
    [path.join(__dirname, "..", "scripts", nama), ...a],
    {env: {...process.env, GCLOUD_PROJECT: "demo-sipadu"}, encoding: "utf8"});
const jalankan = skrip("migrasi-laporan-privat.js");
const jalankanWaktu = skrip("migrasi-waktu.js");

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

test("migrasi waktu: Long → Timestamp createdAt/updatedAt, notifikasi timestamp → createdAt, idempoten", async () => {
  const db = k.aDb;
  await k.aAuth.createUser({uid: "wLama"});
  await db.collection("users").doc("wLama").set({nama: "Lama", role: "warga", rw: "11", rt: "02"});
  await db.collection("laporan").doc("tLama").set({
    judul: "Waktu lama", status: "Selesai", rw: "11", rt: "02", timestamp: 1700000000000,
    assignedAt: Timestamp.fromMillis(1700000100000), verifiedAt: Timestamp.fromMillis(1700000200000),
  });
  await db.doc("laporan/tLama/komentar/k1").set({teks: "x", timestamp: 1700000050000});
  await db.doc("users/wLama/notifikasi/n1").set({title: "t", isRead: false, timestamp: Timestamp.fromMillis(1700000300000)});

  expect(jalankanWaktu()).toContain("DRY-RUN");
  expect((await db.doc("laporan/tLama").get()).data().timestamp).toBe(1700000000000);

  jalankanWaktu("--tulis");
  const lap = (await db.doc("laporan/tLama").get()).data();
  expect(lap).not.toHaveProperty("timestamp");
  expect(lap.createdAt.toMillis()).toBe(1700000000000);
  expect(lap.updatedAt.toMillis()).toBe(1700000200000); // waktu terbaru (verifiedAt)
  const kom = (await db.doc("laporan/tLama/komentar/k1").get()).data();
  expect(kom).not.toHaveProperty("timestamp");
  expect(kom.createdAt.toMillis()).toBe(1700000050000);
  const n = (await db.doc("users/wLama/notifikasi/n1").get()).data();
  expect(n).not.toHaveProperty("timestamp");
  expect(n.createdAt.toMillis()).toBe(1700000300000);
  expect((await db.doc("users/wLama").get()).data().createdAt).toBeInstanceOf(Timestamp);

  const ulang = jalankanWaktu("--tulis");
  expect(ulang).not.toContain("laporan/tLama:");
  expect(ulang).toMatch(/komentar: 0/);
  expect(ulang).toMatch(/notifikasi: 0/);
});

test("skrip waktu menolak ke project asli tanpa --ya dan kredensial", () => {
  expect(() => jalankanWaktu("--project-asli")).toThrow();
});

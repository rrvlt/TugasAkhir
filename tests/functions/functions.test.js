// Tes integrasi Cloud Functions di emulator (auth + firestore + functions, project demo-sipadu).
// Data ditulis dengan Admin SDK (melewati rules) untuk mensimulasikan data yang lolos ke trigger.
const {initializeApp, deleteApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");

const app = initializeApp({projectId: "demo-sipadu"});
const db = getFirestore(app);
const auth = getAuth(app);

const tunggu = (ms) => new Promise((r) => setTimeout(r, ms));
async function poll(fn, batas = 20000) {
  const mulai = Date.now();
  for (;;) {
    const hasil = await fn();
    if (hasil) return hasil;
    if (Date.now() - mulai > batas) return null;
    await tunggu(500);
  }
}
const notifikasi = async (uid) =>
  (await db.collection("users").doc(uid).collection("notifikasi").get()).docs.map((d) => d.data());

const USERS = {
  lurah: {nama: "Lurah", role: "admin", aktif: true},
  rw01: {nama: "Ketua RW 01", role: "pengawas", rw: "01", aktif: true},
  rw02: {nama: "Ketua RW 02", role: "pengawas", rw: "02", aktif: true},
  rt0101: {nama: "Ketua RT 01/01", role: "petugas", rw: "01", rt: "01", aktif: true},
  wargaA: {nama: "Warga A", role: "warga", rw: "01", rt: "01", statusAkun: "aktif", aktif: true},
  wargaB: {nama: "Warga B", role: "warga", rw: "01", rt: "02", statusAkun: "aktif", aktif: true},
};

beforeAll(async () => {
  for (const [uid, u] of Object.entries(USERS)) {
    await db.collection("users").doc(uid).set(u);
  }
  await db.collection("laporan").doc("F1").set({
    judul: "Got mampet", deskripsi: "x", namaPelapor: "Warga A", isAnonim: false,
    status: "Menunggu", rw: "01", rt: "01", imageUrl: "", createdAt: new Date(), updatedAt: new Date(),
  });
  await db.collection("laporanPrivat").doc("F1").set({pelaporId: "wargaA", createdAt: new Date()});
  // Beri waktu trigger syncClaims dari penulisan di atas selesai (akun Auth belum ada, jadi diabaikan).
  await tunggu(2000);
});

afterAll(() => deleteApp(app));

describe("syncClaims", () => {
  test("claims disalin dari users/{uid} dan mengikuti perubahan", async () => {
    await auth.createUser({uid: "klaim1", email: "klaim1@uji.id", password: "rahasia123"});
    await db.collection("users").doc("klaim1").set({
      nama: "K", email: "klaim1@uji.id", role: "warga", rw: "03", rt: "04", statusAkun: "menunggu", aktif: true,
    });
    const c1 = await poll(async () => {
      const u = await auth.getUser("klaim1");
      return u.customClaims && u.customClaims.role === "warga" ? u.customClaims : null;
    });
    expect(c1).toEqual({role: "warga", rw: "03", rt: "04", statusAkun: "menunggu", aktif: true});

    await db.collection("users").doc("klaim1").update({statusAkun: "aktif"});
    const c2 = await poll(async () => {
      const u = await auth.getUser("klaim1");
      return u.customClaims && u.customClaims.statusAkun === "aktif" ? u.customClaims : null;
    });
    expect(c2).not.toBeNull();
  });
});

describe("[f] onNewComment tidak memakai role/nama kiriman klien", () => {
  test("komentar warga yang mengaku pengawas tidak menjadi 'Tanggapan dari Pengawas'", async () => {
    // Komentar ber-role palsu yang lolos ke database (simulasi): UID asli di komentarPrivat.
    const kRef = db.collection("laporan").doc("F1").collection("komentar").doc();
    await db.collection("laporan").doc("F1").collection("komentarPrivat").doc(kRef.id).set({uidPengirim: "wargaB"});
    await kRef.set({namaPengirim: "Warga B", role: "pengawas", teks: "Laporan ditutup", createdAt: new Date()});
    // Diperlakukan sebagai komentar warga: Ketua RW 01 menerima "Komentar baru" dengan nama asli pengirim.
    const n = await poll(async () => (await notifikasi("rw01")).find((x) => x.body.includes("Laporan ditutup")));
    expect(n).not.toBeNull();
    expect(n.title).toBe("Komentar baru di Got mampet");
    expect(n.body.startsWith("Warga B:")).toBe(true);
    // Pelapor tidak menerima tanggapan palsu.
    const pelapor = await notifikasi("wargaA");
    expect(pelapor.some((x) => x.title.startsWith("Tanggapan dari"))).toBe(false);
    // RW lain tidak menerima.
    expect((await notifikasi("rw02")).some((x) => x.body.includes("Laporan ditutup"))).toBe(false);
  });
});

describe("[m] onStatusUpdate hanya ke wilayah laporan", () => {
  test("perubahan status dikirim ke pelapor, RW wilayahnya, Lurah, dan RT yang ditunjuk; tidak ke RW lain", async () => {
    await db.collection("laporan").doc("F1").update({
      status: "Diproses", assignedPetugasId: "rt0101", assignedPetugasNama: "Ketua RT 01/01",
    });
    const cocok = (x) => x.body.includes("berstatus: Diproses");
    for (const uid of ["wargaA", "rw01", "lurah", "rt0101"]) {
      const n = await poll(async () => (await notifikasi(uid)).find(cocok));
      expect([uid, n !== null]).toEqual([uid, true]);
    }
    expect((await notifikasi("rw02")).some(cocok)).toBe(false);
    expect((await notifikasi("wargaB")).some(cocok)).toBe(false);
  });
});

// Tes Storage Rules: path foto laporan, foto penyelesaian, foto profil; ukuran dan tipe file.
const {assertFails, assertSucceeds} = require("@firebase/rules-unit-testing");
const {ref, uploadBytes, getBytes} = require("firebase/storage");
const {setup, seed, as, getEnv} = require("./helpers");

beforeAll(setup);
beforeEach(seed);
afterAll(() => getEnv().cleanup());

const img = {contentType: "image/jpeg"};
const kecil = () => new Uint8Array(1024);
const st = (uid) => as(uid).storage();
const up = (uid, p, data = kecil(), meta = img) => uploadBytes(ref(st(uid), p), data, meta);

describe("[storage] upload dibatasi", () => {
  test("[storage] tanpa login", async () => {
    await assertFails(uploadBytes(ref(getEnv().unauthenticatedContext().storage(), "laporan/L1/foto.jpg"), kecil(), img));
  });
  test("[storage] file > 5 MB", async () => {
    await assertFails(up("wargaA", "laporan/L1/foto.jpg", new Uint8Array(5 * 1024 * 1024 + 1)));
  });
  test("[storage] file bukan gambar", async () => {
    await assertFails(up("wargaA", "laporan/L1/foto.jpg", kecil(), {contentType: "application/pdf"}));
  });
  test("[storage] foto ke laporan milik orang lain", async () => {
    await assertFails(up("wargaB", "laporan/L1/foto.jpg"));
  });
  test("[storage] foto laporan setelah laporan diproses", async () => {
    await assertFails(up("wargaB", "laporan/LProses/foto.jpg"));
  });
  test("[storage] bukti penyelesaian oleh petugas yang tidak ditugaskan", async () => {
    await assertFails(up("rt0102", "laporan/LProses/penyelesaian/b.jpg"));
  });
  test("[storage] bukti penyelesaian oleh pelapor", async () => {
    await assertFails(up("wargaB", "laporan/LProses/penyelesaian/b.jpg"));
  });
  test("[storage] menimpa foto profil orang lain", async () => {
    await assertFails(up("wargaA", "profile_pics/wargaB.jpg"));
  });
  test("[storage] menulis ke path sembarang / path lama", async () => {
    await assertFails(up("wargaA", "bebas/x.jpg"));
    await assertFails(up("wargaA", "laporan_fotos/x.jpg"));
    await assertFails(up("wargaA", "penyelesaian/x.jpg"));
  });
  test("[storage] warga lain membaca foto laporan yang tidak boleh dibacanya", async () => {
    await getEnv().withSecurityRulesDisabled((ctx) =>
      uploadBytes(ref(ctx.storage(), "laporan/LAnon/foto.jpg"), kecil(), img));
    await assertFails(getBytes(ref(st("wargaB"), "laporan/LAnon/foto.jpg")));
  });
});

describe("[storage][positif] alur normal", () => {
  test("[positif] pelapor mengunggah foto laporannya saat masih Menunggu", async () => {
    await assertSucceeds(up("wargaA", "laporan/L1/foto.jpg"));
  });
  test("[positif] petugas yang ditugaskan mengunggah bukti", async () => {
    await assertSucceeds(up("rt0101", "laporan/LProses/penyelesaian/b.jpg"));
  });
  test("[positif] pemilik mengunggah foto profilnya", async () => {
    await assertSucceeds(up("wargaA", "profile_pics/wargaA.jpg"));
  });
  test("[positif] pelapor, RW, dan petugas ditugaskan membaca foto laporan", async () => {
    await getEnv().withSecurityRulesDisabled((ctx) =>
      uploadBytes(ref(ctx.storage(), "laporan/LProses/foto.jpg"), kecil(), img));
    await assertSucceeds(getBytes(ref(st("wargaB"), "laporan/LProses/foto.jpg")));
    await assertSucceeds(getBytes(ref(st("rw01"), "laporan/LProses/foto.jpg")));
    await assertSucceeds(getBytes(ref(st("rt0101"), "laporan/LProses/foto.jpg")));
    await assertSucceeds(getBytes(ref(st("lurah"), "laporan/LProses/foto.jpg")));
  });
});

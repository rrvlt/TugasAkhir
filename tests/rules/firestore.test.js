// Tes Firestore Security Rules untuk celah a–o (poin 9 REVISI_PENGUJI.md) dan alur normal tiap peran.
// Nama tes diawali kode celah. Tes celah harus DITOLAK oleh rules; tes [positif] harus DIIZINKAN.
const {assertFails, assertSucceeds} = require("@firebase/rules-unit-testing");
const {
  doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, addDoc, collection, query, where, serverTimestamp,
} = require("firebase/firestore");
const {setup, seed, db, anon, getEnv} = require("./helpers");
const {Timestamp} = require("firebase/firestore");

beforeAll(setup);
beforeEach(seed);
afterAll(() => getEnv().cleanup());

// Bentuk dokumen laporan versi lama (dengan pelaporId) dan versi createLaporan (tanpa pelaporId).
const laporanBaru = (o = {}) => ({
  judul: "Sampah menumpuk", deskripsi: "Di gang 3", pelaporId: "wargaA", status: "Menunggu",
  createdAt: serverTimestamp(), updatedAt: serverTimestamp(), isAnonim: false, namaPelapor: "Warga A", imageUrl: "", rw: "01", rt: "01", ...o,
});
const laporanTanpaPelapor = (o = {}) => {
  const {pelaporId, ...l} = laporanBaru(o);
  return l;
};
const tunjuk = (by, role, petugas = "rt0101", nama = "Ketua RT 01/01") => ({
  status: "Diproses", assignedPetugasId: petugas, assignedPetugasNama: nama,
  assignedBy: by, assignedByRole: role, assignedAt: serverTimestamp(), updatedAt: serverTimestamp(),
});
const setujui = (by, role) => ({status: "Selesai", verifiedBy: by, verifiedByRole: role, verifiedAt: serverTimestamp(), updatedAt: serverTimestamp()});
const komentar = (uid, o = {}) => ({
  uidPengirim: uid, namaPengirim: "Warga A", role: "warga", teks: "Halo", createdAt: serverTimestamp(), fotoProfil: "", ...o,
});

describe("[a] pemilik users tidak boleh mengubah field kewenangan", () => {
  test.each([
    ["role", "pengawas"], ["role", "admin"], ["rw", "02"], ["rt", "05"], ["statusAkun", "aktif"], ["aktif", true],
  ])("[a] warga mengubah %s", async (field, value) => {
    const uid = field === "statusAkun" ? "wargaMenunggu" : field === "aktif" ? "wargaNonaktif" : "wargaA";
    await assertFails(updateDoc(doc(db(uid), "users", uid), {[field]: value}));
  });
  test("[a] warga menimpa seluruh dokumennya dengan role pengawas (set)", async () => {
    await assertFails(setDoc(doc(db("wargaA"), "users", "wargaA"),
      {nama: "Warga A", email: "a@uji.id", role: "pengawas", rw: "01", rt: "01", statusAkun: "aktif", aktif: true}));
  });
});

describe("[b] pembuatan users/{uid} dibatasi", () => {
  const profil = (o) => ({nama: "Baru", email: "baru@uji.id", role: "warga", rw: "01", rt: "01",
    statusAkun: "menunggu", aktif: true, createdAt: serverTimestamp(), ...o});
  test.each(["pengawas", "petugas", "admin"])("[b] daftar langsung sebagai %s", async (role) => {
    await assertFails(setDoc(doc(getEnv().authenticatedContext("baru").firestore(), "users", "baru"), profil({role})));
  });
  test("[b] daftar dengan statusAkun aktif", async () => {
    await assertFails(setDoc(doc(getEnv().authenticatedContext("baru").firestore(), "users", "baru"),
      profil({statusAkun: "aktif"})));
  });
  test("[b] daftar tanpa rw/rt atau format salah", async () => {
    const c = getEnv().authenticatedContext("baru").firestore();
    await assertFails(setDoc(doc(c, "users", "baru"), profil({rw: "1"})));
    await assertFails(setDoc(doc(c, "users", "baru"), profil({rt: "13"})));
  });
  test("[b] membuat dokumen users milik uid lain", async () => {
    await assertFails(setDoc(doc(getEnv().authenticatedContext("baru").firestore(), "users", "orangLain"), profil()));
  });
});

describe("[c] update laporan oleh petugas/pengawas dibatasi transisi dan field", () => {
  test("[c] petugas langsung set Selesai", async () => {
    await assertFails(updateDoc(doc(db("rt0101"), "laporan", "LProses"), {updatedAt: serverTimestamp(), status: "Selesai"}));
  });
  test("[c] petugas mengubah judul laporan", async () => {
    await assertFails(updateDoc(doc(db("rt0101"), "laporan", "LProses"), {updatedAt: serverTimestamp(), judul: "Diubah"}));
  });
  test("[c] pengawas mengubah deskripsi laporan", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), {updatedAt: serverTimestamp(), deskripsi: "Diubah"}));
  });
  test("[c] pengawas melompat Menunggu → Selesai", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), setujui("rw01", "pengawas")));
  });
  test("[c] petugas mengambil laporan sendiri (klaim dihapus)", async () => {
    await assertFails(updateDoc(doc(db("rt0101"), "laporan", "L1"),
      {updatedAt: serverTimestamp(), status: "Menunggu ACC Tugas", assignedPetugasId: "rt0101"}));
  });
  test("[c] hapus laporan", async () => {
    await assertFails(deleteDoc(doc(db("lurah"), "laporan", "L1")));
  });
});

describe("[d] pelapor tidak boleh mengubah status/penugasan", () => {
  test("[d] pelapor set status Selesai", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "LVerif"), {updatedAt: serverTimestamp(), status: "Selesai"}));
  });
  test("[d] pelapor mengisi assignedPetugasId", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {updatedAt: serverTimestamp(), assignedPetugasId: "rt0101"}));
  });
  test("[d] pelapor mengubah judul setelah dikirim", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {updatedAt: serverTimestamp(), judul: "Lain"}));
  });
});

describe("[e] laporan hanya dibuat lewat Cloud Function createLaporan", () => {
  const c = () => collection(db("wargaA"), "laporan");
  test("[e] warga aktif menulis laporan valid langsung dari klien", async () => {
    await assertFails(addDoc(c(), laporanTanpaPelapor()));
    await assertFails(addDoc(c(), laporanBaru()));
  });
  test("[e] pelaporId orang lain", async () => {
    await assertFails(addDoc(c(), laporanBaru({pelaporId: "wargaB", namaPelapor: "Warga B"})));
  });
  test("[e] status langsung Diproses", async () => {
    await assertFails(addDoc(c(), laporanBaru({status: "Diproses"})));
  });
  test("[e] petugas/pengawas membuat laporan", async () => {
    await assertFails(addDoc(collection(db("rw01"), "laporan"), laporanTanpaPelapor()));
  });
  test("[e] klien menulis laporanPrivat (mengaku pelapor / memindah identitas)", async () => {
    await assertFails(setDoc(doc(db("wargaA"), "laporanPrivat", "baru"), {pelaporId: "wargaA"}));
    await assertFails(updateDoc(doc(db("wargaB"), "laporanPrivat", "LProses"), {pelaporId: "wargaA"}));
  });
});
describe("[f] komentar hanya dibuat lewat Cloud Function kirimKomentar", () => {
  test("[f] pelapor menulis komentar valid langsung dari klien", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"), komentar("wargaA")));
  });
  test("[f] uidPengirim orang lain / role palsu", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"),
      komentar("rw01", {namaPengirim: "Ketua RW 01", role: "pengawas"})));
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"), komentar("wargaA", {role: "pengawas"})));
  });
  test("[f] staf menulis komentar langsung", async () => {
    await assertFails(addDoc(collection(db("rw01"), "laporan", "L1", "komentar"),
      komentar("rw01", {namaPengirim: "Ketua RW 01", role: "pengawas"})));
  });
  test("[f] menulis komentarPrivat", async () => {
    await assertFails(setDoc(doc(db("wargaA"), "laporan", "L1", "komentarPrivat", "x"), {uidPengirim: "wargaA"}));
  });
  test("[f] mengubah/menghapus komentar", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1", "komentar", "k1"), {teks: "ubah"}));
    await assertFails(deleteDoc(doc(db("wargaA"), "laporan", "L1", "komentar", "k1")));
  });
});
describe("[g] users tidak terbaca semua akun", () => {
  test("[g] warga membaca profil warga lain", async () => {
    await assertFails(getDoc(doc(db("wargaA"), "users", "wargaB")));
  });
  test("[g] warga membaca profil petugas", async () => {
    await assertFails(getDoc(doc(db("wargaA"), "users", "rt0101")));
  });
  test("[g] warga list semua users", async () => {
    await assertFails(getDocs(collection(db("wargaA"), "users")));
  });
  test("[g] RW 01 membaca user RW 02", async () => {
    await assertFails(getDoc(doc(db("rw01"), "users", "wargaC")));
  });
  test("[g] petugas membaca profil warga", async () => {
    await assertFails(getDoc(doc(db("rt0101"), "users", "wargaA")));
  });
  test("[g] tanpa login", async () => {
    await assertFails(getDoc(doc(anon(), "users", "wargaA")));
  });
});

describe("[h] identitas pelapor laporan anonim tidak terbaca selain oleh pelapor", () => {
  test.each(["rt0101", "rw01", "lurah", "wargaB"])("[h] %s membaca laporanPrivat laporan anonim", async (uid) => {
    await assertFails(getDoc(doc(db(uid), "laporanPrivat", "LAnon")));
  });
  test.each(["rw01", "lurah", "wargaB"])("[h] %s membaca komentarPrivat komentar pelapor anonim", async (uid) => {
    await assertFails(getDoc(doc(db(uid), "laporan", "LAnon", "komentarPrivat", "ka")));
  });
  test.each(["rw01", "lurah"])("[h] %s list laporanPrivat / mencari laporan milik warga tertentu", async (uid) => {
    await assertFails(getDocs(collection(db(uid), "laporanPrivat")));
    await assertFails(getDocs(query(collection(db(uid), "laporanPrivat"), where("pelaporId", "==", "wargaA"))));
  });
  test("[h] dokumen laporan dan komentar anonim yang dibaca RW/Lurah tidak memuat UID pelapor", async () => {
    for (const uid of ["rw01", "lurah"]) {
      const lap = (await assertSucceeds(getDoc(doc(db(uid), "laporan", "LAnon")))).data();
      expect(JSON.stringify(lap)).not.toContain("wargaA");
      expect(lap.namaPelapor).toBe("Anonim");
      const kom = (await assertSucceeds(getDoc(doc(db(uid), "laporan", "LAnon", "komentar", "ka")))).data();
      expect(JSON.stringify(kom)).not.toContain("wargaA");
    }
  });
  test("[h] warga lain membaca laporan anonim", async () => {
    await assertFails(getDoc(doc(db("wargaB"), "laporan", "LAnon")));
  });
  test("[h] warga list semua laporan", async () => {
    await assertFails(getDocs(collection(db("wargaA"), "laporan")));
  });
  test("[h] warga query laporan per RW (mencari laporan tetangga)", async () => {
    await assertFails(getDocs(query(collection(db("wargaA"), "laporan"), where("rw", "==", "01"))));
  });
});
describe("[i] kewenangan admin (Lurah) terdefinisi", () => {
  test("[i] admin tidak bisa membuat laporan atas nama warga", async () => {
    await assertFails(addDoc(collection(db("lurah"), "laporan"), laporanBaru()));
  });
  test("[i] admin tidak bisa mengirim hasil penyelesaian (jalur petugas)", async () => {
    await assertFails(updateDoc(doc(db("lurah"), "laporan", "LProses"),
      {updatedAt: serverTimestamp(), status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "y"}));
  });
  test("[i] admin tidak bisa mengubah role user dari klien (lewat Cloud Function di Prompt 5)", async () => {
    await assertFails(updateDoc(doc(db("lurah"), "users", "wargaA"), {role: "pengawas"}));
  });
});

describe("[j] eskalasi ke admin dari klien (sebagian; callable admin di Prompt 5)", () => {
  test("[j] warga menulis role admin ke dokumennya", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "users", "wargaA"), {role: "admin"}));
  });
  test("[j] pengawas membuat dokumen user baru", async () => {
    await assertFails(setDoc(doc(db("rw01"), "users", "baru"),
      {nama: "X", email: "x@uji.id", role: "petugas", rw: "01", rt: "01", aktif: true}));
  });
  test.todo("[j] warga memanggil createUserByAdmin/setUserRole ditolak (Prompt 5)");
});

describe("[k] NIK tidak terbaca akun lain", () => {
  test.each(["wargaB", "rw01", "rt0101"])("[k] %s membaca private/identitas wargaA", async (uid) => {
    await assertFails(getDoc(doc(db(uid), "users", "wargaA", "private", "identitas")));
  });
  test("[k] pemilik menulis NIK sendiri dari klien", async () => {
    await assertFails(setDoc(doc(db("wargaA"), "users", "wargaA", "private", "identitas"), {nik: "1"}));
  });
});

describe("[l] nikIndex tertutup untuk klien (sebagian; validasi NIK di Prompt 5)", () => {
  test("[l] membaca nikIndex", async () => {
    await assertFails(getDoc(doc(db("wargaA"), "nikIndex", "3174000000000001")));
  });
  test("[l] menulis nikIndex dengan NIK salah format", async () => {
    await assertFails(setDoc(doc(db("wargaB"), "nikIndex", "12345"), {uid: "wargaB"}));
  });
  test.todo("[l] registerWarga menolak NIK 15 digit / huruf / duplikat (Prompt 5)");
});

describe("[m] RW hanya mengelola wilayahnya", () => {
  test("[m] RW 01 membaca laporan RW 02", async () => {
    await assertFails(getDoc(doc(db("rw01"), "laporan", "L2")));
  });
  test("[m] RW 01 list semua laporan tanpa filter rw", async () => {
    await assertFails(getDocs(collection(db("rw01"), "laporan")));
  });
  test("[m] RW 01 menunjuk petugas pada laporan RW 02", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L2"), tunjuk("rw01", "pengawas", "rt0201", "Ketua RT 01/02")));
  });
  test("[m] RW 01 menunjuk RT 01 milik RW 02 (RT bernomor sama, RW beda)", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), tunjuk("rw01", "pengawas", "rt0201", "Ketua RT 01/02")));
  });
  test("[m] RW 01 memverifikasi laporan RW 02", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L2Verif"), setujui("rw01", "pengawas")));
  });
  test("[m] petugas membaca laporan yang tidak ditugaskan kepadanya", async () => {
    await assertFails(getDoc(doc(db("rt0102"), "laporan", "LProses")));
  });
  test("[m] petugas tidak ditugaskan mengirim hasil", async () => {
    await assertFails(updateDoc(doc(db("rt0102"), "laporan", "LProses"),
      {updatedAt: serverTimestamp(), status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "y"}));
  });
  test("[m] menunjuk akun petugas nonaktif", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), tunjuk("rw01", "pengawas", "rtNonaktif", "RT Nonaktif")));
  });
  test("[m] menunjuk akun yang bukan petugas", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), tunjuk("rw01", "pengawas", "wargaB", "Warga B")));
  });
});

describe("[n] wilayah tidak bisa dipindah warga", () => {
  test("[n] warga mengubah rw di profil", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "users", "wargaA"), {rw: "02"}));
  });
  test("[n] laporan dibuat dengan rw/rt bukan miliknya", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan"), laporanBaru({rw: "02"})));
    await assertFails(addDoc(collection(db("wargaA"), "laporan"), laporanBaru({rt: "02"})));
  });
  test("[n] pelapor memindah rw laporannya", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {updatedAt: serverTimestamp(), rw: "02"}));
  });
});

describe("[o] statusAkun dan akun nonaktif", () => {
  test("[o] warga menunggu mengaktifkan dirinya", async () => {
    await assertFails(updateDoc(doc(db("wargaMenunggu"), "users", "wargaMenunggu"), {statusAkun: "aktif"}));
  });
  test("[o] warga menunggu membuat laporan", async () => {
    await assertFails(addDoc(collection(db("wargaMenunggu"), "laporan"),
      laporanBaru({pelaporId: "wargaMenunggu", namaPelapor: "Warga Menunggu"})));
  });
  test("[o] warga nonaktif membuat laporan", async () => {
    await assertFails(addDoc(collection(db("wargaNonaktif"), "laporan"),
      laporanBaru({pelaporId: "wargaNonaktif", namaPelapor: "Warga Nonaktif"})));
  });
  test("[o] warga menunggu berkomentar", async () => {
    await assertFails(addDoc(collection(db("wargaMenunggu"), "laporan", "L1", "komentar"),
      komentar("wargaMenunggu", {namaPengirim: "Warga Menunggu"})));
  });
  test("[o] petugas nonaktif mengirim hasil", async () => {
    await getEnv().withSecurityRulesDisabled((ctx) =>
      updateDoc(doc(ctx.firestore(), "laporan", "LProses"), {updatedAt: serverTimestamp(), assignedPetugasId: "rtNonaktif"}));
    await assertFails(updateDoc(doc(db("rtNonaktif"), "laporan", "LProses"),
      {updatedAt: serverTimestamp(), status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "y"}));
  });
});

describe("[waktu] field waktu diisi server dan createdAt tidak bisa diubah", () => {
  const baru = () => getEnv().authenticatedContext("baru").firestore();
  const profil = (o) => ({nama: "Baru", email: "baru@uji.id", role: "warga", rw: "01", rt: "01",
    statusAkun: "menunggu", aktif: true, createdAt: serverTimestamp(), ...o});
  test("[waktu] daftar tanpa createdAt", async () => {
    const {createdAt, ...tanpa} = profil();
    await assertFails(setDoc(doc(baru(), "users", "baru"), tanpa));
  });
  test("[waktu] daftar dengan createdAt dari jam HP (Timestamp atau Long)", async () => {
    await assertFails(setDoc(doc(baru(), "users", "baru"), profil({createdAt: Timestamp.now()})));
    await assertFails(setDoc(doc(baru(), "users", "baru"), profil({createdAt: Date.now()})));
  });
  test("[waktu] daftar dengan serverTimestamp() diizinkan", async () => {
    await assertSucceeds(setDoc(doc(baru(), "users", "baru"), profil()));
  });
  test("[waktu] pemilik mengubah createdAt profilnya", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "users", "wargaA"), {createdAt: serverTimestamp()}));
  });
  test("[waktu] transisi laporan tanpa updatedAt", async () => {
    const {updatedAt, ...tanpa} = setujui("rw01", "pengawas");
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "LVerif"), tanpa));
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {imageUrl: "https://foto"}));
  });
  test("[waktu] transisi laporan dengan updatedAt dari jam HP / Long", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "LVerif"), {...setujui("rw01", "pengawas"), updatedAt: Timestamp.now()}));
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "LVerif"), {...setujui("rw01", "pengawas"), updatedAt: Date.now()}));
  });
  test("[waktu] assignedAt/verifiedAt dari jam HP", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"),
      {...tunjuk("rw01", "pengawas", "rt0102", "Ketua RT 02/01"), assignedAt: Timestamp.now()}));
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "LVerif"), {...setujui("rw01", "pengawas"), verifiedAt: Timestamp.now()}));
  });
  test.each([["wargaA", "L1"], ["rt0101", "LProses"], ["rw01", "L1"], ["lurah", "L2"]])(
    "[waktu] %s mengubah createdAt laporan", async (uid, id) => {
      await assertFails(updateDoc(doc(db(uid), "laporan", id), {createdAt: serverTimestamp(), updatedAt: serverTimestamp()}));
    });
  test("[waktu] createdAt laporan diubah bersamaan dengan transisi sah", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "LVerif"),
      {...setujui("rw01", "pengawas"), createdAt: serverTimestamp()}));
  });
  test("[waktu] pemilik mengubah createdAt notifikasi", async () => {
    await getEnv().withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), "users", "wargaA", "notifikasi", "n1"), {title: "t", isRead: false, createdAt: Timestamp.now()}));
    await assertFails(updateDoc(doc(db("wargaA"), "users", "wargaA", "notifikasi", "n1"), {createdAt: serverTimestamp()}));
  });
});

describe("[positif] alur normal tiap peran tetap diizinkan", () => {
  test("[positif] daftar warga baru (role warga, statusAkun menunggu)", async () => {
    await assertSucceeds(setDoc(doc(getEnv().authenticatedContext("baru").firestore(), "users", "baru"),
      {nama: "Baru", email: "baru@uji.id", role: "warga", rw: "07", rt: "03", statusAkun: "menunggu", aktif: true,
        createdAt: serverTimestamp()}));
  });
  test("[positif] pemilik mengubah nama, fcmToken, profilePicUrl", async () => {
    await assertSucceeds(updateDoc(doc(db("wargaA"), "users", "wargaA"), {nama: "Warga A2", fcmToken: "t2"}));
    await assertSucceeds(updateDoc(doc(db("wargaMenunggu"), "users", "wargaMenunggu"), {fcmToken: "t3"}));
    await assertSucceeds(updateDoc(doc(db("wargaA"), "users", "wargaA"), {profilePicUrl: "https://x"}));
  });
  test("[positif] pemilik membaca profil dan NIK sendiri; admin membaca semua", async () => {
    await assertSucceeds(getDoc(doc(db("wargaA"), "users", "wargaA")));
    await assertSucceeds(getDoc(doc(db("wargaA"), "users", "wargaA", "private", "identitas")));
    await assertSucceeds(getDoc(doc(db("lurah"), "users", "wargaC")));
    await assertSucceeds(getDoc(doc(db("lurah"), "users", "wargaA", "private", "identitas")));
  });
  test("[positif] RW membaca user di RW-nya dan daftar petugas RW-nya", async () => {
    await assertSucceeds(getDoc(doc(db("rw01"), "users", "wargaA")));
    await assertSucceeds(getDocs(query(collection(db("rw01"), "users"),
      where("rw", "==", "01"), where("role", "==", "petugas"))));
  });
  test("[positif] pelapor mengisi imageUrl sekali setelah upload", async () => {
    await assertSucceeds(updateDoc(doc(db("wargaA"), "laporan", "L1"), {updatedAt: serverTimestamp(), imageUrl: "https://foto"}));
  });
  test("[positif] pelapor membaca laporanPrivat miliknya, lalu laporan per ID (termasuk yang anonim)", async () => {
    const milik = await assertSucceeds(getDocs(query(collection(db("wargaA"), "laporanPrivat"),
      where("pelaporId", "==", "wargaA"))));
    expect(milik.docs.map((d) => d.id).sort()).toEqual(["L1", "LAnon", "LVerif"]);
    await assertSucceeds(getDoc(doc(db("wargaA"), "laporan", "L1")));
    await assertSucceeds(getDoc(doc(db("wargaA"), "laporan", "LAnon")));
  });
  test("[positif] pengirim membaca komentarPrivat miliknya", async () => {
    await assertSucceeds(getDoc(doc(db("wargaA"), "laporan", "LAnon", "komentarPrivat", "ka")));
  });
  test("[positif] RW membaca laporan RW-nya, petugas membaca tugasnya, Lurah membaca semua", async () => {
    await assertSucceeds(getDocs(query(collection(db("rw01"), "laporan"), where("rw", "==", "01"))));
    await assertSucceeds(getDocs(query(collection(db("rt0101"), "laporan"), where("assignedPetugasId", "==", "rt0101"))));
    await assertSucceeds(getDocs(collection(db("lurah"), "laporan")));
  });
  test("[positif] RW 01 menunjuk RT di RW 01 (Menunggu → Diproses)", async () => {
    await assertSucceeds(updateDoc(doc(db("rw01"), "laporan", "L1"), tunjuk("rw01", "pengawas", "rt0102", "Ketua RT 02/01")));
  });
  test("[positif] Lurah menunjuk RT di RW mana pun", async () => {
    await assertSucceeds(updateDoc(doc(db("lurah"), "laporan", "L2"), tunjuk("lurah", "admin", "rt0201", "Ketua RT 01/02")));
  });
  test("[positif] petugas yang ditunjuk mengirim hasil (Diproses → Menunggu Verifikasi)", async () => {
    await assertSucceeds(updateDoc(doc(db("rt0101"), "laporan", "LProses"),
      {updatedAt: serverTimestamp(), status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "https://bukti", catatanPenyelesaian: "Sudah ditambal"}));
  });
  test("[positif] RW memverifikasi: setujui dan tolak", async () => {
    await assertSucceeds(updateDoc(doc(db("rw01"), "laporan", "LVerif"), setujui("rw01", "pengawas")));
    await assertSucceeds(updateDoc(doc(db("rw02"), "laporan", "L2Verif"), {updatedAt: serverTimestamp(), status: "Diproses"}));
  });
  test("[positif] Lurah memverifikasi di RW mana pun", async () => {
    await assertSucceeds(updateDoc(doc(db("lurah"), "laporan", "L2Verif"), setujui("lurah", "admin")));
  });
  test("[positif] membaca komentar laporan yang boleh dibaca", async () => {
    await assertSucceeds(getDocs(collection(db("wargaA"), "laporan", "L1", "komentar")));
    await assertSucceeds(getDocs(collection(db("rw01"), "laporan", "L1", "komentar")));
    await assertSucceeds(getDocs(collection(db("wargaA"), "laporan", "LAnon", "komentar")));
    await assertFails(getDocs(collection(db("wargaB"), "laporan", "LAnon", "komentar")));
  });
  test("[positif] notifikasi: pemilik baca/tandai/hapus; klien tidak bisa membuat", async () => {
    const env = getEnv();
    await env.withSecurityRulesDisabled((ctx) =>
      setDoc(doc(ctx.firestore(), "users", "wargaA", "notifikasi", "n1"), {title: "t", isRead: false}));
    await assertSucceeds(getDoc(doc(db("wargaA"), "users", "wargaA", "notifikasi", "n1")));
    await assertSucceeds(updateDoc(doc(db("wargaA"), "users", "wargaA", "notifikasi", "n1"), {isRead: true}));
    await assertFails(getDoc(doc(db("wargaB"), "users", "wargaA", "notifikasi", "n1")));
    await assertFails(setDoc(doc(db("wargaA"), "users", "wargaA", "notifikasi", "n2"), {title: "palsu"}));
    await assertSucceeds(deleteDoc(doc(db("wargaA"), "users", "wargaA", "notifikasi", "n1")));
  });
});

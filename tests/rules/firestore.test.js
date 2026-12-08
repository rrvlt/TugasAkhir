// Tes Firestore Security Rules untuk celah a–o (poin 9 REVISI_PENGUJI.md) dan alur normal tiap peran.
// Nama tes diawali kode celah. Tes celah harus DITOLAK oleh rules; tes [positif] harus DIIZINKAN.
const {assertFails, assertSucceeds} = require("@firebase/rules-unit-testing");
const {
  doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, addDoc, collection, query, where, serverTimestamp,
} = require("firebase/firestore");
const {setup, seed, db, anon, getEnv} = require("./helpers");

beforeAll(setup);
beforeEach(seed);
afterAll(() => getEnv().cleanup());

const laporanBaru = (o = {}) => ({
  judul: "Sampah menumpuk", deskripsi: "Di gang 3", pelaporId: "wargaA", status: "Menunggu",
  timestamp: Date.now(), isAnonim: false, namaPelapor: "Warga A", imageUrl: "", rw: "01", rt: "01", ...o,
});
const tunjuk = (by, role, petugas = "rt0101", nama = "Ketua RT 01/01") => ({
  status: "Diproses", assignedPetugasId: petugas, assignedPetugasNama: nama,
  assignedBy: by, assignedByRole: role, assignedAt: serverTimestamp(),
});
const setujui = (by, role) => ({status: "Selesai", verifiedBy: by, verifiedByRole: role, verifiedAt: serverTimestamp()});
const komentar = (uid, o = {}) => ({
  uidPengirim: uid, namaPengirim: "Warga A", role: "warga", teks: "Halo", timestamp: Date.now(), fotoProfil: "", ...o,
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
    statusAkun: "menunggu", aktif: true, ...o});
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
    await assertFails(updateDoc(doc(db("rt0101"), "laporan", "LProses"), {status: "Selesai"}));
  });
  test("[c] petugas mengubah judul laporan", async () => {
    await assertFails(updateDoc(doc(db("rt0101"), "laporan", "LProses"), {judul: "Diubah"}));
  });
  test("[c] pengawas mengubah deskripsi laporan", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), {deskripsi: "Diubah"}));
  });
  test("[c] pengawas melompat Menunggu → Selesai", async () => {
    await assertFails(updateDoc(doc(db("rw01"), "laporan", "L1"), setujui("rw01", "pengawas")));
  });
  test("[c] petugas mengambil laporan sendiri (klaim dihapus)", async () => {
    await assertFails(updateDoc(doc(db("rt0101"), "laporan", "L1"),
      {status: "Menunggu ACC Tugas", assignedPetugasId: "rt0101"}));
  });
  test("[c] hapus laporan", async () => {
    await assertFails(deleteDoc(doc(db("lurah"), "laporan", "L1")));
  });
});

describe("[d] pelapor tidak boleh mengubah status/penugasan", () => {
  test("[d] pelapor set status Selesai", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "LVerif"), {status: "Selesai"}));
  });
  test("[d] pelapor mengisi assignedPetugasId", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {assignedPetugasId: "rt0101"}));
  });
  test("[d] pelapor mengubah judul setelah dikirim", async () => {
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {judul: "Lain"}));
  });
});

describe("[e] create laporan divalidasi", () => {
  const c = () => collection(db("wargaA"), "laporan");
  test("[e] pelaporId orang lain", async () => {
    await assertFails(addDoc(c(), laporanBaru({pelaporId: "wargaB", namaPelapor: "Warga B"})));
  });
  test("[e] status langsung Diproses", async () => {
    await assertFails(addDoc(c(), laporanBaru({status: "Diproses"})));
  });
  test("[e] field penugasan sudah terisi", async () => {
    await assertFails(addDoc(c(), laporanBaru({assignedPetugasId: "rt0101"})));
  });
  test("[e] namaPelapor dipalsukan", async () => {
    await assertFails(addDoc(c(), laporanBaru({namaPelapor: "Pak Lurah"})));
  });
  test("[e] petugas/pengawas membuat laporan", async () => {
    await assertFails(addDoc(collection(db("rw01"), "laporan"),
      laporanBaru({pelaporId: "rw01", namaPelapor: "Ketua RW 01"})));
  });
});

describe("[f] komentar tidak bisa menyamar", () => {
  test("[f] uidPengirim orang lain", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"),
      komentar("rw01", {namaPengirim: "Ketua RW 01", role: "pengawas"})));
  });
  test("[f] role palsu pengawas", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"), komentar("wargaA", {role: "pengawas"})));
  });
  test("[f] nama palsu", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"),
      komentar("wargaA", {namaPengirim: "Ketua RW 01"})));
  });
  test("[f] komentar pada laporan yang tidak boleh dibacanya", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan", "L2", "komentar"), komentar("wargaA")));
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

describe("[h] anonimitas laporan (sebagian; tuntas di Prompt 2)", () => {
  test("[h] warga lain membaca laporan anonim", async () => {
    await assertFails(getDoc(doc(db("wargaB"), "laporan", "LAnon")));
  });
  test("[h] laporan anonim dibuat dengan nama asli", async () => {
    await assertFails(addDoc(collection(db("wargaA"), "laporan"), laporanBaru({isAnonim: true, namaPelapor: "Warga A"})));
  });
  test.todo("[h] RT/RW/Lurah tidak dapat membaca pelaporId laporan anonim (Prompt 2: laporanPrivat)");
});

describe("[i] kewenangan admin (Lurah) terdefinisi", () => {
  test("[i] admin tidak bisa membuat laporan atas nama warga", async () => {
    await assertFails(addDoc(collection(db("lurah"), "laporan"), laporanBaru()));
  });
  test("[i] admin tidak bisa mengirim hasil penyelesaian (jalur petugas)", async () => {
    await assertFails(updateDoc(doc(db("lurah"), "laporan", "LProses"),
      {status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "y"}));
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
      {status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "y"}));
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
    await assertFails(updateDoc(doc(db("wargaA"), "laporan", "L1"), {rw: "02"}));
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
      updateDoc(doc(ctx.firestore(), "laporan", "LProses"), {assignedPetugasId: "rtNonaktif"}));
    await assertFails(updateDoc(doc(db("rtNonaktif"), "laporan", "LProses"),
      {status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "y"}));
  });
});

describe("[positif] alur normal tiap peran tetap diizinkan", () => {
  test("[positif] daftar warga baru (role warga, statusAkun menunggu)", async () => {
    await assertSucceeds(setDoc(doc(getEnv().authenticatedContext("baru").firestore(), "users", "baru"),
      {nama: "Baru", email: "baru@uji.id", role: "warga", rw: "07", rt: "03", statusAkun: "menunggu", aktif: true}));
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
  test("[positif] warga aktif membuat laporan biasa dan anonim", async () => {
    await assertSucceeds(addDoc(collection(db("wargaA"), "laporan"), laporanBaru()));
    await assertSucceeds(addDoc(collection(db("wargaA"), "laporan"), laporanBaru({isAnonim: true, namaPelapor: "Anonim"})));
  });
  test("[positif] pelapor mengisi imageUrl sekali setelah upload", async () => {
    await assertSucceeds(updateDoc(doc(db("wargaA"), "laporan", "L1"), {imageUrl: "https://foto"}));
  });
  test("[positif] warga membaca laporan miliknya (query pelaporId)", async () => {
    await assertSucceeds(getDoc(doc(db("wargaA"), "laporan", "L1")));
    await assertSucceeds(getDocs(query(collection(db("wargaA"), "laporan"), where("pelaporId", "==", "wargaA"))));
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
      {status: "Menunggu Verifikasi", fotoPenyelesaianUrl: "https://bukti", catatanPenyelesaian: "Sudah ditambal"}));
  });
  test("[positif] RW memverifikasi: setujui dan tolak", async () => {
    await assertSucceeds(updateDoc(doc(db("rw01"), "laporan", "LVerif"), setujui("rw01", "pengawas")));
    await assertSucceeds(updateDoc(doc(db("rw02"), "laporan", "L2Verif"), {status: "Diproses"}));
  });
  test("[positif] Lurah memverifikasi di RW mana pun", async () => {
    await assertSucceeds(updateDoc(doc(db("lurah"), "laporan", "L2Verif"), setujui("lurah", "admin")));
  });
  test("[positif] komentar oleh pelapor, petugas ditugaskan, RW, Lurah", async () => {
    await assertSucceeds(addDoc(collection(db("wargaA"), "laporan", "L1", "komentar"), komentar("wargaA")));
    await assertSucceeds(addDoc(collection(db("rt0101"), "laporan", "LVerif", "komentar"),
      komentar("rt0101", {namaPengirim: "Ketua RT 01/01", role: "petugas"})));
    await assertSucceeds(addDoc(collection(db("rw01"), "laporan", "L1", "komentar"),
      komentar("rw01", {namaPengirim: "Ketua RW 01", role: "pengawas"})));
    await assertSucceeds(addDoc(collection(db("lurah"), "laporan", "L2", "komentar"),
      komentar("lurah", {namaPengirim: "Lurah Bukit Duri", role: "admin"})));
  });
  test("[positif] membaca komentar laporan yang boleh dibaca", async () => {
    await assertSucceeds(getDocs(collection(db("wargaA"), "laporan", "L1", "komentar")));
    await assertSucceeds(getDocs(collection(db("rw01"), "laporan", "L1", "komentar")));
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

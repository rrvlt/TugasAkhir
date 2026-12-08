// Bantuan bersama untuk tes Security Rules (Firestore + Storage) di emulator.
// Data uji: RW 01 dan RW 02, masing-masing RT 01 dan RT 02 (RT bernomor sama di RW berbeda).
const fs = require("fs");
const path = require("path");
const {initializeTestEnvironment} = require("@firebase/rules-unit-testing");
const {doc, setDoc, Timestamp} = require("firebase/firestore");

const WAKTU = Timestamp.fromMillis(1765000000000);

const PROJECT_ID = "demo-sipadu";

// Profil pengguna uji. Field yang sama dipakai sebagai dokumen users/{uid} dan sebagai custom claims.
const USERS = {
  lurah: {nama: "Lurah Bukit Duri", email: "lurah@uji.id", role: "admin", aktif: true},
  rw01: {nama: "Ketua RW 01", email: "rw01@uji.id", role: "pengawas", rw: "01", aktif: true},
  rw02: {nama: "Ketua RW 02", email: "rw02@uji.id", role: "pengawas", rw: "02", aktif: true},
  rt0101: {nama: "Ketua RT 01/01", email: "rt0101@uji.id", role: "petugas", rw: "01", rt: "01", aktif: true},
  rt0102: {nama: "Ketua RT 02/01", email: "rt0102@uji.id", role: "petugas", rw: "01", rt: "02", aktif: true},
  rt0201: {nama: "Ketua RT 01/02", email: "rt0201@uji.id", role: "petugas", rw: "02", rt: "01", aktif: true},
  rt0202: {nama: "Ketua RT 02/02", email: "rt0202@uji.id", role: "petugas", rw: "02", rt: "02", aktif: true},
  rtNonaktif: {nama: "RT Nonaktif", email: "rtx@uji.id", role: "petugas", rw: "01", rt: "03", aktif: false},
  wargaA: {nama: "Warga A", email: "a@uji.id", role: "warga", rw: "01", rt: "01", statusAkun: "aktif", aktif: true},
  wargaB: {nama: "Warga B", email: "b@uji.id", role: "warga", rw: "01", rt: "02", statusAkun: "aktif", aktif: true},
  wargaC: {nama: "Warga C", email: "c@uji.id", role: "warga", rw: "02", rt: "01", statusAkun: "aktif", aktif: true},
  wargaMenunggu: {nama: "Warga Menunggu", email: "m@uji.id", role: "warga", rw: "01", rt: "01",
    statusAkun: "menunggu", aktif: true},
  wargaNonaktif: {nama: "Warga Nonaktif", email: "n@uji.id", role: "warga", rw: "01", rt: "01",
    statusAkun: "aktif", aktif: false},
};

const base = (o) => ({
  judul: "Jalan rusak", deskripsi: "Berlubang", createdAt: WAKTU, updatedAt: WAKTU,
  imageUrl: "", fotoPenyelesaianUrl: "", catatanPenyelesaian: "", ...o,
});

// Laporan uji
const LAPORAN = {
  L1: base({namaPelapor: "Warga A", isAnonim: false, status: "Menunggu", rw: "01", rt: "01"}),
  LAnon: base({namaPelapor: "Anonim", isAnonim: true, status: "Menunggu", rw: "01", rt: "01"}),
  LProses: base({namaPelapor: "Warga B", isAnonim: false, status: "Diproses", rw: "01", rt: "02",
    assignedPetugasId: "rt0101", assignedPetugasNama: "Ketua RT 01/01", assignedBy: "rw01", assignedByRole: "pengawas"}),
  LVerif: base({namaPelapor: "Warga A", isAnonim: false, status: "Menunggu Verifikasi",
    rw: "01", rt: "01", assignedPetugasId: "rt0101", assignedPetugasNama: "Ketua RT 01/01",
    assignedBy: "rw01", assignedByRole: "pengawas", fotoPenyelesaianUrl: "x", catatanPenyelesaian: "beres"}),
  L2: base({namaPelapor: "Warga C", isAnonim: false, status: "Menunggu", rw: "02", rt: "01"}),
  L2Verif: base({namaPelapor: "Warga C", isAnonim: false, status: "Menunggu Verifikasi",
    rw: "02", rt: "01", assignedPetugasId: "rt0201", assignedPetugasNama: "Ketua RT 01/02",
    assignedBy: "rw02", assignedByRole: "pengawas"}),
};

// Identitas pelapor (laporanPrivat), tidak disimpan di dokumen laporan.
const PELAPOR = {L1: "wargaA", LAnon: "wargaA", LProses: "wargaB", LVerif: "wargaA", L2: "wargaC", L2Verif: "wargaC"};

let testEnv;

async function setup() {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {rules: fs.readFileSync(path.join(__dirname, "..", "..", "firestore.rules"), "utf8")},
    storage: {rules: fs.readFileSync(path.join(__dirname, "..", "..", "storage.rules"), "utf8")},
  });
  return testEnv;
}

async function seed() {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const [uid, u] of Object.entries(USERS)) {
      await setDoc(doc(db, "users", uid), {...u, fcmToken: "tok-" + uid, createdAt: WAKTU});
    }
    await setDoc(doc(db, "users", "wargaA", "private", "identitas"), {nik: "3174000000000001"});
    await setDoc(doc(db, "nikIndex", "3174000000000001"), {uid: "wargaA"});
    for (const [id, l] of Object.entries(LAPORAN)) {
      await setDoc(doc(db, "laporan", id), l);
      await setDoc(doc(db, "laporanPrivat", id), {pelaporId: PELAPOR[id], createdAt: WAKTU});
    }
    await setDoc(doc(db, "laporan", "L1", "komentar", "k1"), {
      uidPengirim: "wargaA", namaPengirim: "Warga A", role: "warga", teks: "Tolong", createdAt: Timestamp.fromMillis(1765000000001),
      isPelapor: true,
    });
    await setDoc(doc(db, "laporan", "L1", "komentarPrivat", "k1"), {uidPengirim: "wargaA"});
    // Komentar pelapor pada laporan anonim: tanpa UID di dokumen publik.
    await setDoc(doc(db, "laporan", "LAnon", "komentar", "ka"), {
      namaPengirim: "Pelapor (Anonim)", role: "warga", teks: "Mohon dicek", createdAt: Timestamp.fromMillis(1765000000002),
      fotoProfil: "", isPelapor: true,
    });
    await setDoc(doc(db, "laporan", "LAnon", "komentarPrivat", "ka"), {uidPengirim: "wargaA"});
  });
}

// Konteks klien dengan custom claims yang sama dengan profilnya.
function as(uid) {
  const u = USERS[uid];
  const claims = {role: u.role, aktif: u.aktif};
  if (u.rw) claims.rw = u.rw;
  if (u.rt) claims.rt = u.rt;
  if (u.statusAkun) claims.statusAkun = u.statusAkun;
  return testEnv.authenticatedContext(uid, claims);
}

const db = (uid) => as(uid).firestore();
const anon = () => testEnv.unauthenticatedContext().firestore();

module.exports = {setup, seed, as, db, anon, USERS, LAPORAN, PELAPOR, getEnv: () => testEnv};

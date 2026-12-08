// Tes end-to-end alur aplikasi dengan client SDK (seperti aplikasi Android) di emulator lengkap:
// daftar warga → claims dipasang syncClaims → aktivasi → laporan + foto → RW tunjuk RT → RT kirim bukti → RW setujui.
const {initializeApp: initAdmin, deleteApp: deleteAdmin} = require("firebase-admin/app");
const {getFirestore: adminDb} = require("firebase-admin/firestore");
const {getAuth: adminAuth} = require("firebase-admin/auth");
const {initializeApp, deleteApp} = require("firebase/app");
const {
  getAuth, connectAuthEmulator, createUserWithEmailAndPassword, signInWithEmailAndPassword,
} = require("firebase/auth");
const {
  getFirestore, connectFirestoreEmulator, doc, setDoc, getDoc, getDocs, updateDoc, collection, query, where,
  runTransaction, serverTimestamp,
} = require("firebase/firestore");
const {getStorage, connectStorageEmulator, ref, uploadBytes, getDownloadURL} = require("firebase/storage");

const PROJECT = "demo-sipadu";
const admin = initAdmin({projectId: PROJECT}, "admin-alur");
const aDb = adminDb(admin);
const aAuth = adminAuth(admin);
const klien = [];

const tunggu = (ms) => new Promise((r) => setTimeout(r, ms));
async function poll(fn, batas = 20000) {
  const mulai = Date.now();
  for (;;) {
    const h = await fn();
    if (h) return h;
    if (Date.now() - mulai > batas) return null;
    await tunggu(500);
  }
}

// Satu instance client SDK per pengguna (seperti satu HP).
function hp(nama) {
  const app = initializeApp({projectId: PROJECT, apiKey: "demo", storageBucket: `${PROJECT}.appspot.com`}, nama);
  klien.push(app);
  const auth = getAuth(app);
  connectAuthEmulator(auth, "http://127.0.0.1:9099", {disableWarnings: true});
  const db = getFirestore(app);
  connectFirestoreEmulator(db, "127.0.0.1", 8080);
  const st = getStorage(app);
  connectStorageEmulator(st, "127.0.0.1", 9199);
  return {auth, db, st};
}

// Akun staf dibuat seperti Cloud Function admin nanti (Prompt 5): Auth + users/{uid}; claims oleh syncClaims.
async function buatStaf(uid, profil) {
  await aAuth.createUser({uid, email: `${uid}@alur.test`, password: "rahasia123"});
  await aDb.collection("users").doc(uid).set({...profil, email: `${uid}@alur.test`});
  await poll(async () => (await aAuth.getUser(uid)).customClaims?.role === profil.role);
}

async function masuk(perangkat, email) {
  await signInWithEmailAndPassword(perangkat.auth, email, "rahasia123");
  await perangkat.auth.currentUser.getIdToken(true);
}

afterAll(async () => {
  for (const app of klien) await deleteApp(app);
  await deleteAdmin(admin);
});

test("alur lengkap warga → RW → RT → RW dengan claims, rules, storage, dan notifikasi", async () => {
  await buatStaf("e2eRw", {nama: "RW Uji", role: "pengawas", rw: "05", aktif: true});
  await buatStaf("e2eRt", {nama: "RT Uji", role: "petugas", rw: "05", rt: "03", aktif: true});
  await buatStaf("e2eRtLain", {nama: "RT 03 RW 06", role: "petugas", rw: "06", rt: "03", aktif: true});

  // 1. Warga mendaftar dari aplikasi (RegisterScreen).
  const warga = hp("warga");
  const cred = await createUserWithEmailAndPassword(warga.auth, "warga@alur.test", "rahasia123");
  const wUid = cred.user.uid;
  await setDoc(doc(warga.db, "users", wUid), {
    nama: "Warga Uji", email: "warga@alur.test", role: "warga", rw: "05", rt: "03", statusAkun: "menunggu", aktif: true,
  });
  // 2. Claims dipasang syncClaims (MainScreen menunggu dengan refresh token).
  const claims = await poll(async () => {
    const t = await warga.auth.currentUser.getIdTokenResult(true);
    return t.claims.role ? t.claims : null;
  });
  expect(claims).toMatchObject({role: "warga", rw: "05", rt: "03", statusAkun: "menunggu", aktif: true});

  // 3. Belum diverifikasi: membuat laporan ditolak.
  const lapRef = doc(collection(warga.db, "laporan"));
  const dataLaporan = {
    judul: "Pohon tumbang", deskripsi: "Menutup jalan", pelaporId: wUid, status: "Menunggu",
    timestamp: Date.now(), isAnonim: false, namaPelapor: "Warga Uji", imageUrl: "", rw: "05", rt: "03",
  };
  await expect(setDoc(lapRef, dataLaporan)).rejects.toThrow();

  // 4. Ketua RW mengaktifkan (sementara lewat skrip/Admin SDK; layar verifikasi di Prompt 5).
  await aDb.collection("users").doc(wUid).update({statusAkun: "aktif"});
  await poll(async () => (await warga.auth.currentUser.getIdTokenResult(true)).claims.statusAkun === "aktif");

  // 5. Kirim laporan + foto (PengaduanScreen).
  await setDoc(lapRef, dataLaporan);
  const fotoRef = ref(warga.st, `laporan/${lapRef.id}/foto.jpg`);
  await uploadBytes(fotoRef, new Uint8Array(2048), {contentType: "image/jpeg"});
  await updateDoc(lapRef, {imageUrl: await getDownloadURL(fotoRef)});

  // 6. Ketua RW 05 memilih Ketua RT di RW-nya dan menunjuk dalam transaksi (DetailLaporanScreen).
  const rw = hp("rw");
  await masuk(rw, "e2eRw@alur.test");
  const daftarRt = await getDocs(query(collection(rw.db, "users"),
      where("role", "==", "petugas"), where("rw", "==", "05"), where("aktif", "==", true)));
  expect(daftarRt.docs.map((d) => d.id)).toEqual(["e2eRt"]);
  const rwLap = doc(rw.db, "laporan", lapRef.id);
  // RT 03 dari RW 06 ditolak (nomor RT sama, RW beda).
  await expect(updateDoc(rwLap, {
    status: "Diproses", assignedPetugasId: "e2eRtLain", assignedPetugasNama: "RT 03 RW 06",
    assignedBy: "e2eRw", assignedByRole: "pengawas", assignedAt: serverTimestamp(),
  })).rejects.toThrow();
  await runTransaction(rw.db, async (tx) => {
    const s = await tx.get(rwLap);
    if (s.data().status !== "Menunggu") throw new Error("status berubah");
    tx.update(rwLap, {
      status: "Diproses", assignedPetugasId: "e2eRt", assignedPetugasNama: "RT Uji",
      assignedBy: "e2eRw", assignedByRole: "pengawas", assignedAt: serverTimestamp(),
    });
  });

  // 7. Ketua RT melihat tugasnya, mengunggah bukti, dan mengirim hasil.
  const rt = hp("rt");
  await masuk(rt, "e2eRt@alur.test");
  const tugas = await getDocs(query(collection(rt.db, "laporan"), where("assignedPetugasId", "==", "e2eRt")));
  expect(tugas.docs.map((d) => d.id)).toContain(lapRef.id);
  const buktiRef = ref(rt.st, `laporan/${lapRef.id}/penyelesaian/b1.jpg`);
  await uploadBytes(buktiRef, new Uint8Array(2048), {contentType: "image/png"});
  await updateDoc(doc(rt.db, "laporan", lapRef.id), {
    status: "Menunggu Verifikasi", fotoPenyelesaianUrl: await getDownloadURL(buktiRef), catatanPenyelesaian: "Sudah dipotong",
  });

  // 8. Ketua RW menyetujui.
  await updateDoc(rwLap, {status: "Selesai", verifiedBy: "e2eRw", verifiedByRole: "pengawas", verifiedAt: serverTimestamp()});
  const akhir = (await getDoc(doc(warga.db, "laporan", lapRef.id))).data();
  expect(akhir.status).toBe("Selesai");
  expect(akhir.imageUrl).toContain("foto.jpg");

  // 9. Pelapor menerima notifikasi status Selesai (onStatusUpdate).
  const notif = await poll(async () => {
    const s = await getDocs(collection(warga.db, "users", wUid, "notifikasi"));
    return s.docs.map((d) => d.data()).find((n) => n.body.includes("berstatus: Selesai"));
  });
  expect(notif).not.toBeNull();
}, 90000);

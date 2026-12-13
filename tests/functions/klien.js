// Bantuan tes: client SDK (seperti aplikasi Android) dan Admin SDK, keduanya ke emulator project demo-sipadu.
const {initializeApp: initAdmin, deleteApp: deleteAdmin} = require("firebase-admin/app");
const {getFirestore: adminDb} = require("firebase-admin/firestore");
const {getAuth: adminAuth} = require("firebase-admin/auth");
const {initializeApp, deleteApp} = require("firebase/app");
const {getAuth, connectAuthEmulator, signInWithEmailAndPassword} = require("firebase/auth");
const {getFirestore, connectFirestoreEmulator} = require("firebase/firestore");
const {getStorage, connectStorageEmulator} = require("firebase/storage");
const {getFunctions, connectFunctionsEmulator, httpsCallable} = require("firebase/functions");

const PROJECT = "demo-sipadu";
const SANDI = "rahasia123";

function buatKonteks(nama) {
  const admin = initAdmin({projectId: PROJECT}, `admin-${nama}`);
  const aDb = adminDb(admin);
  const aAuth = adminAuth(admin);
  const klien = [];

  // Satu instance client SDK per pengguna (seperti satu HP).
  function hp(id) {
    const app = initializeApp({projectId: PROJECT, apiKey: "demo", storageBucket: `${PROJECT}.appspot.com`}, `${nama}-${id}`);
    klien.push(app);
    const auth = getAuth(app);
    connectAuthEmulator(auth, "http://127.0.0.1:9099", {disableWarnings: true});
    const db = getFirestore(app);
    connectFirestoreEmulator(db, "127.0.0.1", 8080);
    const st = getStorage(app);
    connectStorageEmulator(st, "127.0.0.1", 9199);
    const fn = getFunctions(app, "asia-southeast2");
    connectFunctionsEmulator(fn, "127.0.0.1", 5001);
    const panggil = (nama, data) => httpsCallable(fn, nama)(data).then((r) => r.data);
    return {auth, db, st, panggil};
  }

  // Akun dibuat lewat Admin SDK (seperti seed / fungsi admin); claims oleh syncClaims.
  async function buatAkun(uid, profil) {
    await aAuth.createUser({uid, email: `${uid}@uji.test`, password: SANDI});
    await aDb.collection("users").doc(uid).set({...profil, email: `${uid}@uji.test`});
    await poll(async () => (await aAuth.getUser(uid)).customClaims?.role === profil.role);
  }

  async function masuk(uid) {
    const p = hp(uid);
    await signInWithEmailAndPassword(p.auth, `${uid}@uji.test`, SANDI);
    await p.auth.currentUser.getIdToken(true);
    return p;
  }

  async function tutup() {
    for (const app of klien) await deleteApp(app);
    await deleteAdmin(admin);
  }

  return {aDb, aAuth, hp, buatAkun, masuk, tutup};
}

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

module.exports = {buatKonteks, poll, tunggu};

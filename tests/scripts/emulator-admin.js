// Admin SDK yang DIKUNCI ke Firebase Emulator. Host emulator di-set sebelum SDK dimuat dan tidak ada kredensial,
// sehingga skrip yang memakai modul ini tidak mungkin menulis ke project Firebase asli.
process.env.FIRESTORE_EMULATOR_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
process.env.FIREBASE_AUTH_EMULATOR_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || "127.0.0.1:9099";

const host = (h) => h.split(":")[0];
for (const h of [process.env.FIRESTORE_EMULATOR_HOST, process.env.FIREBASE_AUTH_EMULATOR_HOST]) {
  if (!["127.0.0.1", "localhost"].includes(host(h))) {
    console.error(`Menolak berjalan: host emulator bukan lokal (${h}).`);
    process.exit(1);
  }
}

const {initializeApp} = require("firebase-admin/app");
const {getFirestore} = require("firebase-admin/firestore");
const {getAuth} = require("firebase-admin/auth");

// Harus sama dengan --project saat `npm run emulators` (cocok dengan google-services.json aplikasi).
const projectId = process.env.GCLOUD_PROJECT || "ta-app-pengaduan";
const app = initializeApp({projectId});

// Klaim yang sama dengan Cloud Function syncClaims (ditulis langsung agar tidak menunggu trigger).
function claimsDari(u) {
  const c = {role: u.role, aktif: u.aktif !== false};
  if (u.rw) c.rw = u.rw;
  if (u.rt) c.rt = u.rt;
  if (u.statusAkun) c.statusAkun = u.statusAkun;
  return c;
}

module.exports = {db: getFirestore(app), auth: getAuth(app), claimsDari, projectId};

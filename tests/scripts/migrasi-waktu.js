// Migrasi field waktu data lama ke Firestore Timestamp (revisi poin 6):
//   - laporan:   timestamp (Long, epoch ms) → createdAt (Timestamp); updatedAt = waktu terbaru dari
//                createdAt/assignedAt/verifiedAt bila belum ada; field timestamp dihapus.
//   - komentar:  timestamp (Long) → createdAt; timestamp dihapus.
//   - users/*/notifikasi: timestamp (sudah Timestamp) → createdAt; timestamp dihapus.
//   - users tanpa createdAt: diisi waktu pembuatan akun di Firebase Auth (metadata.creationTime).
// Idempoten: dokumen yang sudah bertipe baru dilewati. Jalankan SETELAH migrasi-laporan-privat.js.
//
// Pemakaian (dari folder tests/):
//   node scripts/migrasi-waktu.js                  → DRY-RUN ke emulator (hanya menampilkan rencana)
//   node scripts/migrasi-waktu.js --tulis          → menulis ke EMULATOR
//   node scripts/migrasi-waktu.js --project-asli --ya [--tulis]
//        → project asli ta-app-pengaduan; butuh GOOGLE_APPLICATION_CREDENTIALS (service account). JANGAN dijalankan
//          tanpa persetujuan Volt (aturan 10 CLAUDE.md). Disarankan export/backup Firestore dulu.
const args = process.argv.slice(2);
const tulis = args.includes("--tulis");
const keProjectAsli = args.includes("--project-asli");

let db; let auth; let target;
if (keProjectAsli) {
  if (!args.includes("--ya") || !process.env.GOOGLE_APPLICATION_CREDENTIALS) {
    console.error("Ke project asli butuh --ya dan GOOGLE_APPLICATION_CREDENTIALS. Dibatalkan.");
    process.exit(1);
  }
  if (process.env.FIRESTORE_EMULATOR_HOST) {
    console.error("FIRESTORE_EMULATOR_HOST di-set; hapus dulu bila memang ingin ke project asli. Dibatalkan.");
    process.exit(1);
  }
  const {initializeApp, applicationDefault} = require("firebase-admin/app");
  const {getFirestore} = require("firebase-admin/firestore");
  const {getAuth} = require("firebase-admin/auth");
  const app = initializeApp({credential: applicationDefault(), projectId: "ta-app-pengaduan"});
  db = getFirestore(app);
  auth = getAuth(app);
  target = "PROJECT ASLI ta-app-pengaduan";
} else {
  const em = require("./emulator-admin");
  db = em.db;
  auth = em.auth;
  target = `emulator (${em.projectId})`;
}
const {FieldValue, Timestamp} = require("firebase-admin/firestore");

// Long epoch ms atau Timestamp → Timestamp; selain itu null.
function keTimestamp(v) {
  if (v instanceof Timestamp) return v;
  if (typeof v === "number" && Number.isFinite(v)) return Timestamp.fromMillis(v);
  return null;
}
const terbaru = (...ts) => ts.filter(Boolean).reduce((a, b) => (b.toMillis() > a.toMillis() ? b : a));

// Batch Firestore maksimal 500 operasi.
let batch = null; let isiBatch = 0;
async function ubah(ref, data) {
  if (!tulis) return;
  if (!batch) batch = db.batch();
  batch.update(ref, data);
  if (++isiBatch >= 450) await kirim();
}
async function kirim() {
  if (batch && isiBatch) await batch.commit();
  batch = null; isiBatch = 0;
}

async function main() {
  console.log(`Migrasi waktu Long → Timestamp → ${target} · mode ${tulis ? "TULIS" : "DRY-RUN"}`);
  const r = {laporan: 0, laporanTanpaWaktu: 0, komentar: 0, notifikasi: 0, users: 0};

  for (const lap of (await db.collection("laporan").get()).docs) {
    const d = lap.data();
    const u = {};
    const createdAt = keTimestamp(d.createdAt) || keTimestamp(d.timestamp);
    if (!createdAt) {
      r.laporanTanpaWaktu++;
      console.log(`  PERINGATAN laporan/${lap.id}: tanpa createdAt/timestamp, diisi waktu migrasi`);
    }
    if (!(d.createdAt instanceof Timestamp)) u.createdAt = createdAt || FieldValue.serverTimestamp();
    if (!(d.updatedAt instanceof Timestamp)) {
      u.updatedAt = createdAt ? terbaru(createdAt, keTimestamp(d.assignedAt), keTimestamp(d.verifiedAt)) :
        FieldValue.serverTimestamp();
    }
    if ("timestamp" in d) u.timestamp = FieldValue.delete();
    if (Object.keys(u).length) {
      r.laporan++;
      console.log(`  laporan/${lap.id}: ${Object.keys(u).join(", ")}`);
      await ubah(lap.ref, u);
    }

    for (const kom of (await lap.ref.collection("komentar").get()).docs) {
      const k = kom.data();
      if (!("timestamp" in k) && k.createdAt instanceof Timestamp) continue;
      const ku = {timestamp: FieldValue.delete()};
      if (!(k.createdAt instanceof Timestamp)) ku.createdAt = keTimestamp(k.timestamp) || createdAt || FieldValue.serverTimestamp();
      r.komentar++;
      await ubah(kom.ref, ku);
    }
  }

  for (const user of (await db.collection("users").get()).docs) {
    const d = user.data();
    if (!(d.createdAt instanceof Timestamp)) {
      let dibuat = null;
      try {
        dibuat = Timestamp.fromDate(new Date((await auth.getUser(user.id)).metadata.creationTime));
      } catch (e) {
        console.log(`  PERINGATAN users/${user.id}: akun Auth tidak ditemukan, createdAt diisi waktu migrasi`);
      }
      r.users++;
      await ubah(user.ref, {createdAt: dibuat || FieldValue.serverTimestamp()});
    }
    for (const n of (await user.ref.collection("notifikasi").get()).docs) {
      const nd = n.data();
      if (!("timestamp" in nd) && nd.createdAt instanceof Timestamp) continue;
      const nu = {timestamp: FieldValue.delete()};
      if (!(nd.createdAt instanceof Timestamp)) nu.createdAt = keTimestamp(nd.timestamp) || FieldValue.serverTimestamp();
      r.notifikasi++;
      await ubah(n.ref, nu);
    }
  }
  await kirim();
  console.log(`\n${tulis ? "Selesai" : "Rencana (belum ditulis)"}:`, r);
  if (!tulis) console.log("Jalankan dengan --tulis untuk menerapkan.");
}

main().then(() => process.exit(0)).catch((e) => {
  console.error(e);
  process.exit(1);
});

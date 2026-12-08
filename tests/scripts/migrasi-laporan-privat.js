// Migrasi data lama ke skema anonim (revisi celah h):
//   - laporan.pelaporId → laporanPrivat/{id} {pelaporId, createdAt}, lalu pelaporId dihapus dari laporan.
//   - laporan anonim: namaPelapor dipaksa "Anonim".
//   - laporan tanpa rw/rt: diisi dari profil pelapor bila ada (data sebelum revisi poin 9).
//   - komentar: uidPengirim → komentarPrivat/{id}; komentar pelapor di laporan anonim: uidPengirim & fotoProfil dihapus,
//     nama "Pelapor (Anonim)"; field isPelapor diisi.
// Idempoten: aman dijalankan ulang.
//
// Pemakaian (dari folder tests/):
//   node scripts/migrasi-laporan-privat.js                 → DRY-RUN ke emulator (hanya menampilkan rencana)
//   node scripts/migrasi-laporan-privat.js --tulis         → menulis ke EMULATOR
//   node scripts/migrasi-laporan-privat.js --project-asli --ya [--tulis]
//        → project asli ta-app-pengaduan; butuh GOOGLE_APPLICATION_CREDENTIALS (service account). JANGAN dijalankan
//          tanpa persetujuan Volt (aturan 10 CLAUDE.md). Disarankan export/backup Firestore dulu.
const args = process.argv.slice(2);
const tulis = args.includes("--tulis");
const keProjectAsli = args.includes("--project-asli");

let db; let FieldValue; let Timestamp; let target;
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
  db = getFirestore(initializeApp({credential: applicationDefault(), projectId: "ta-app-pengaduan"}));
  target = "PROJECT ASLI ta-app-pengaduan";
} else {
  const em = require("./emulator-admin");
  db = em.db;
  target = `emulator (${em.projectId})`;
}
({FieldValue, Timestamp} = require("firebase-admin/firestore"));

async function main() {
  console.log(`Migrasi laporanPrivat → ${target} · mode ${tulis ? "TULIS" : "DRY-RUN"}`);
  const ringkas = {laporan: 0, laporanPrivat: 0, pelaporIdDihapus: 0, namaAnonim: 0, wilayah: 0, komentarPrivat: 0,
    komentarAnonim: 0};

  const laporanSnap = await db.collection("laporan").get();
  for (const lapDoc of laporanSnap.docs) {
    const id = lapDoc.id;
    const d = lapDoc.data();
    const privRef = db.collection("laporanPrivat").doc(id);
    const priv = await privRef.get();
    const pelaporId = d.pelaporId || (priv.exists ? priv.data().pelaporId : null);
    const batch = db.batch();
    const ubah = {};
    const catatan = [];

    if (d.pelaporId) {
      if (!priv.exists) {
        // Waktu laporan: createdAt (Timestamp, skema baru) atau timestamp (Long epoch ms, skema lama).
        const createdAt = d.createdAt instanceof Timestamp ? d.createdAt :
          typeof d.timestamp === "number" ? Timestamp.fromMillis(d.timestamp) : FieldValue.serverTimestamp();
        batch.set(privRef, {pelaporId: d.pelaporId, createdAt});
        ringkas.laporanPrivat++;
        catatan.push("buat laporanPrivat");
      }
      ubah.pelaporId = FieldValue.delete();
      ringkas.pelaporIdDihapus++;
      catatan.push("hapus pelaporId");
    } else if (!priv.exists) {
      catatan.push("PERINGATAN: tanpa pelaporId dan tanpa laporanPrivat (pelapor tidak diketahui)");
    }
    if (d.isAnonim === true && d.namaPelapor !== "Anonim") {
      ubah.namaPelapor = "Anonim";
      ringkas.namaAnonim++;
      catatan.push("namaPelapor → Anonim");
    }
    if ((!d.rw || !d.rt) && pelaporId) {
      const u = await db.collection("users").doc(pelaporId).get();
      if (u.exists && u.data().rw && u.data().rt) {
        if (!d.rw) ubah.rw = u.data().rw;
        if (!d.rt) ubah.rt = u.data().rt;
        ringkas.wilayah++;
        catatan.push(`isi wilayah RT ${u.data().rt}/RW ${u.data().rw}`);
      } else {
        catatan.push("PERINGATAN: rw/rt kosong dan profil pelapor tanpa wilayah (laporan tidak terbaca RW)");
      }
    }
    if (Object.keys(ubah).length) batch.update(lapDoc.ref, ubah);

    const komSnap = await lapDoc.ref.collection("komentar").get();
    for (const kDoc of komSnap.docs) {
      const kd = kDoc.data();
      const kPrivRef = lapDoc.ref.collection("komentarPrivat").doc(kDoc.id);
      const kPriv = await kPrivRef.get();
      const uidPengirim = kd.uidPengirim || (kPriv.exists ? kPriv.data().uidPengirim : null);
      const kUbah = {};
      if (uidPengirim && !kPriv.exists) {
        batch.set(kPrivRef, {uidPengirim, createdAt: FieldValue.serverTimestamp()});
        ringkas.komentarPrivat++;
      }
      const isPelapor = !!uidPengirim && uidPengirim === pelaporId;
      if (kd.isPelapor === undefined && uidPengirim) kUbah.isPelapor = isPelapor;
      if (d.isAnonim === true && isPelapor &&
          (kd.uidPengirim || kd.fotoProfil || kd.namaPengirim !== "Pelapor (Anonim)")) {
        kUbah.uidPengirim = FieldValue.delete();
        kUbah.fotoProfil = "";
        kUbah.namaPengirim = "Pelapor (Anonim)";
        ringkas.komentarAnonim++;
        catatan.push(`anonimkan komentar ${kDoc.id}`);
      }
      if (Object.keys(kUbah).length) batch.update(kDoc.ref, kUbah);
    }

    if (catatan.length) {
      ringkas.laporan++;
      // Hanya ID laporan yang dicetak, bukan UID pelapor.
      console.log(`  laporan/${id}: ${catatan.join("; ")}`);
      if (tulis) await batch.commit();
    }
  }
  console.log(`\n${tulis ? "Selesai" : "Rencana (belum ditulis)"}:`, ringkas);
  if (!tulis) console.log("Jalankan dengan --tulis untuk menerapkan.");
}

main().then(() => process.exit(0)).catch((e) => {
  console.error(e);
  process.exit(1);
});

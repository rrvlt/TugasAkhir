// Mengisi emulator dengan data uji Kelurahan Bukit Duri (hanya emulator; lihat emulator-admin.js).
// Pemakaian: jalankan `npm run emulators` di terminal lain, lalu `npm run seed`.
const {db, auth, claimsDari, projectId} = require("./emulator-admin");
const {Timestamp} = require("firebase-admin/firestore");

const SANDI = "sipadu123";

const USERS = [
  {uid: "lurah", nama: "Lurah Bukit Duri", role: "admin", aktif: true},
  {uid: "rw01", nama: "Ketua RW 01", role: "pengawas", rw: "01", aktif: true},
  {uid: "rw02", nama: "Ketua RW 02", role: "pengawas", rw: "02", aktif: true},
  {uid: "rt0101", nama: "Ketua RT 01 / RW 01", role: "petugas", rw: "01", rt: "01", aktif: true},
  {uid: "rt0102", nama: "Ketua RT 02 / RW 01", role: "petugas", rw: "01", rt: "02", aktif: true},
  {uid: "rt0201", nama: "Ketua RT 01 / RW 02", role: "petugas", rw: "02", rt: "01", aktif: true},
  {uid: "rt0202", nama: "Ketua RT 02 / RW 02", role: "petugas", rw: "02", rt: "02", aktif: true},
  {uid: "warga1", nama: "Budi (RT 01/RW 01)", role: "warga", rw: "01", rt: "01", statusAkun: "aktif", aktif: true},
  {uid: "warga2", nama: "Sari (RT 02/RW 01)", role: "warga", rw: "01", rt: "02", statusAkun: "aktif", aktif: true},
  {uid: "warga3", nama: "Andi (RT 01/RW 02)", role: "warga", rw: "02", rt: "01", statusAkun: "aktif", aktif: true},
  {uid: "warga4", nama: "Dewi (menunggu)", role: "warga", rw: "01", rt: "01", statusAkun: "menunggu", aktif: true},
];

const LAPORAN = [
  {id: "seed-1", judul: "Lampu jalan mati", deskripsi: "Gang 3 gelap sejak seminggu", pelapor: "warga1", isAnonim: false},
  {id: "seed-2", judul: "Saluran air tersumbat", deskripsi: "Banjir saat hujan", pelapor: "warga2", isAnonim: true},
  {id: "seed-3", judul: "Sampah liar", deskripsi: "Di dekat pos ronda", pelapor: "warga3", isAnonim: false},
];

async function main() {
  console.log(`Seed ke emulator project "${projectId}"`);
  for (const u of USERS) {
    const email = `${u.uid}@sipadu.test`;
    try {
      await auth.createUser({uid: u.uid, email, password: SANDI, displayName: u.nama});
    } catch (e) {
      if (e.code !== "auth/uid-already-exists") throw e;
    }
    const {uid, ...profil} = u;
    await db.collection("users").doc(uid).set({...profil, email, createdAt: Timestamp.now()});
    await auth.setCustomUserClaims(uid, claimsDari(u));
  }
  const byUid = Object.fromEntries(USERS.map((u) => [u.uid, u]));
  let t = Date.now() - 3 * 3600 * 1000;
  for (const l of LAPORAN) {
    const p = byUid[l.pelapor];
    t += 600000;
    // Sama dengan createLaporan: identitas pelapor hanya di laporanPrivat.
    await db.collection("laporan").doc(l.id).set({
      judul: l.judul, deskripsi: l.deskripsi,
      namaPelapor: l.isAnonim ? "Anonim" : p.nama, isAnonim: l.isAnonim,
      status: "Menunggu", imageUrl: "", rw: p.rw, rt: p.rt,
      createdAt: Timestamp.fromMillis(t), updatedAt: Timestamp.fromMillis(t),
    });
    await db.collection("laporanPrivat").doc(l.id).set({pelaporId: l.pelapor, createdAt: Timestamp.fromMillis(t)});
  }
  console.log("\nAkun uji (kata sandi semua: " + SANDI + "):");
  for (const u of USERS) {
    const wil = u.rw ? ` RW ${u.rw}` + (u.rt ? ` RT ${u.rt}` : "") : "";
    console.log(`  ${(u.uid + "@sipadu.test").padEnd(22)} ${u.role.padEnd(9)}${wil}${u.statusAkun ? " (" + u.statusAkun + ")" : ""}`);
  }
  console.log(`\n${LAPORAN.length} laporan berstatus Menunggu dibuat.`);
}

main().then(() => process.exit(0)).catch((e) => {
  console.error(e);
  process.exit(1);
});

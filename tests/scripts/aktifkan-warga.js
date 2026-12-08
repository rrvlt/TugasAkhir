// Mengaktifkan akun warga hasil pendaftaran di emulator (pengganti sementara layar verifikasi Ketua RW, Prompt 5).
// Pemakaian: npm run aktifkan-warga -- email@contoh.id
const {db, auth, claimsDari} = require("./emulator-admin");

async function main() {
  const email = process.argv[2];
  if (!email) {
    console.error("Pemakaian: npm run aktifkan-warga -- <email>");
    process.exit(1);
  }
  const user = await auth.getUserByEmail(email);
  const ref = db.collection("users").doc(user.uid);
  const snap = await ref.get();
  if (!snap.exists || snap.data().role !== "warga") {
    console.error("Akun tidak ditemukan atau bukan warga.");
    process.exit(1);
  }
  await ref.update({statusAkun: "aktif"});
  await auth.setCustomUserClaims(user.uid, claimsDari({...snap.data(), statusAkun: "aktif"}));
  console.log(`Warga ${email} (RW ${snap.data().rw} RT ${snap.data().rt}) kini aktif. Minta pengguna membuka ulang aplikasi.`);
}

main().then(() => process.exit(0)).catch((e) => {
  console.error(e.message);
  process.exit(1);
});

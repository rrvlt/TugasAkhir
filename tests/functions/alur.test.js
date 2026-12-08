// Tes end-to-end alur aplikasi dengan client SDK (seperti aplikasi Android) di emulator lengkap:
// daftar warga → claims → aktivasi → laporan ANONIM (createLaporan) + foto → Riwayat via laporanPrivat →
// RW tunjuk RT → RT kirim bukti → RW setujui → notifikasi sampai ke pelapor anonim.
const {createUserWithEmailAndPassword} = require("firebase/auth");
const {
  doc, setDoc, getDoc, getDocs, updateDoc, collection, query, where, runTransaction, serverTimestamp,
} = require("firebase/firestore");
const {ref, uploadBytes, getDownloadURL} = require("firebase/storage");
const {buatKonteks, poll} = require("./klien");

const k = buatKonteks("alur");
afterAll(() => k.tutup());

test("alur lengkap laporan anonim: identitas tersembunyi dari RW/RT, pelapor tetap memantau", async () => {
  await k.buatAkun("e2eRw", {nama: "RW Uji", role: "pengawas", rw: "05", aktif: true});
  await k.buatAkun("e2eRt", {nama: "RT Uji", role: "petugas", rw: "05", rt: "03", aktif: true});
  await k.buatAkun("e2eRtLain", {nama: "RT 03 RW 06", role: "petugas", rw: "06", rt: "03", aktif: true});

  // 1. Warga mendaftar dari aplikasi (RegisterScreen).
  const warga = k.hp("warga");
  const cred = await createUserWithEmailAndPassword(warga.auth, "warga@alur.test", "rahasia123");
  const wUid = cred.user.uid;
  await setDoc(doc(warga.db, "users", wUid), {
    nama: "Warga Uji", email: "warga@alur.test", role: "warga", rw: "05", rt: "03", statusAkun: "menunggu", aktif: true,
    createdAt: serverTimestamp(),
  });
  // 2. Claims dipasang syncClaims (MainScreen menunggu dengan refresh token).
  const claims = await poll(async () => {
    const t = await warga.auth.currentUser.getIdTokenResult(true);
    return t.claims.role ? t.claims : null;
  });
  expect(claims).toMatchObject({role: "warga", rw: "05", rt: "03", statusAkun: "menunggu", aktif: true});

  // 3. Belum diverifikasi: createLaporan ditolak.
  const input = {judul: "Pohon tumbang", deskripsi: "Menutup jalan", isAnonim: true};
  await expect(warga.panggil("createLaporan", input)).rejects.toMatchObject({code: "functions/failed-precondition"});

  // 4. Ketua RW mengaktifkan (sementara lewat skrip/Admin SDK; layar verifikasi di Prompt 5).
  await k.aDb.collection("users").doc(wUid).update({statusAkun: "aktif"});
  await poll(async () => (await warga.auth.currentUser.getIdTokenResult(true)).claims.statusAkun === "aktif");

  // 5. Kirim laporan anonim + foto (PengaduanScreen).
  const {laporanId} = await warga.panggil("createLaporan", input);
  const fotoRef = ref(warga.st, `laporan/${laporanId}/foto.jpg`);
  await uploadBytes(fotoRef, new Uint8Array(2048), {contentType: "image/jpeg"});
  await updateDoc(doc(warga.db, "laporan", laporanId), {imageUrl: await getDownloadURL(fotoRef), updatedAt: serverTimestamp()});

  // 6. Riwayat warga: laporanPrivat miliknya, lalu laporan per ID (RiwayatScreen).
  const milik = await getDocs(query(collection(warga.db, "laporanPrivat"), where("pelaporId", "==", wUid)));
  expect(milik.docs.map((d) => d.id)).toEqual([laporanId]);
  expect((await getDoc(doc(warga.db, "laporan", laporanId))).data().namaPelapor).toBe("Anonim");

  // 7. Ketua RW 05: laporan tampil "Anonim" tanpa UID; menunjuk Ketua RT di RW-nya dalam transaksi.
  const rw = await k.masuk("e2eRw");
  const rwLap = doc(rw.db, "laporan", laporanId);
  const dilihatRw = (await getDoc(rwLap)).data();
  expect(dilihatRw.namaPelapor).toBe("Anonim");
  expect(JSON.stringify(dilihatRw)).not.toContain(wUid);
  await expect(getDoc(doc(rw.db, "laporanPrivat", laporanId))).rejects.toThrow();
  const daftarRt = await getDocs(query(collection(rw.db, "users"),
      where("role", "==", "petugas"), where("rw", "==", "05"), where("aktif", "==", true)));
  expect(daftarRt.docs.map((d) => d.id)).toEqual(["e2eRt"]);
  // RT 03 dari RW 06 ditolak (nomor RT sama, RW beda).
  await expect(updateDoc(rwLap, {
    status: "Diproses", assignedPetugasId: "e2eRtLain", assignedPetugasNama: "RT 03 RW 06",
    assignedBy: "e2eRw", assignedByRole: "pengawas", assignedAt: serverTimestamp(), updatedAt: serverTimestamp(),
  })).rejects.toThrow();
  await runTransaction(rw.db, async (tx) => {
    const s = await tx.get(rwLap);
    if (s.data().status !== "Menunggu") throw new Error("status berubah");
    tx.update(rwLap, {
      status: "Diproses", assignedPetugasId: "e2eRt", assignedPetugasNama: "RT Uji",
      assignedBy: "e2eRw", assignedByRole: "pengawas", assignedAt: serverTimestamp(), updatedAt: serverTimestamp(),
    });
  });

  // 8. Ketua RT melihat tugasnya (tetap "Anonim"), mengunggah bukti, mengirim hasil.
  const rt = await k.masuk("e2eRt");
  const tugas = await getDocs(query(collection(rt.db, "laporan"), where("assignedPetugasId", "==", "e2eRt")));
  expect(tugas.docs.map((d) => d.id)).toContain(laporanId);
  expect(JSON.stringify(tugas.docs.map((d) => d.data()))).not.toContain(wUid);
  const buktiRef = ref(rt.st, `laporan/${laporanId}/penyelesaian/b1.jpg`);
  await uploadBytes(buktiRef, new Uint8Array(2048), {contentType: "image/png"});
  await updateDoc(doc(rt.db, "laporan", laporanId), {
    status: "Menunggu Verifikasi", fotoPenyelesaianUrl: await getDownloadURL(buktiRef), catatanPenyelesaian: "Sudah dipotong",
    updatedAt: serverTimestamp(),
  });

  // 9. Ketua RW menyetujui.
  await updateDoc(rwLap, {status: "Selesai", verifiedBy: "e2eRw", verifiedByRole: "pengawas", verifiedAt: serverTimestamp(), updatedAt: serverTimestamp()});
  const akhir = (await getDoc(doc(warga.db, "laporan", laporanId))).data();
  expect(akhir.status).toBe("Selesai");
  expect(akhir.imageUrl).toContain("foto.jpg");

  // 10. Pelapor anonim tetap menerima notifikasi (Cloud Function membaca laporanPrivat).
  const notif = await poll(async () => {
    const s = await getDocs(collection(warga.db, "users", wUid, "notifikasi"));
    return s.docs.map((d) => d.data()).find((n) => n.body.includes("berstatus: Selesai"));
  });
  expect(notif).not.toBeNull();

  // 11. Poin 6: tidak ada field waktu bertipe Long; createdAt tidak berubah sepanjang alur.
  const {Timestamp: AdminTs} = require("firebase-admin/firestore");
  const dok = [
    (await k.aDb.doc(`laporan/${laporanId}`).get()).data(),
    ...(await k.aDb.collection(`users/${wUid}/notifikasi`).get()).docs.map((d) => d.data()),
    (await k.aDb.doc(`users/${wUid}`).get()).data(),
  ];
  for (const d of dok) {
    expect(d).not.toHaveProperty("timestamp");
    for (const [f, v] of Object.entries(d)) if (/At$/.test(f)) expect(v).toBeInstanceOf(AdminTs);
  }
  expect(dok[0]).toHaveProperty("createdAt");
  expect(dok[0]).toHaveProperty("updatedAt");
}, 90000);

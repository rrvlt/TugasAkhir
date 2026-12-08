const functions = require("firebase-functions/v1");
const admin = require("firebase-admin");
const {FieldValue} = require("firebase-admin/firestore");
admin.initializeApp();

const REGION = "asia-southeast2";
const db = () => admin.firestore();

// Label peran untuk teks notifikasi.
const LABEL_PERAN = {petugas: "Petugas", pengawas: "Pengawas", admin: "Admin"};

// Simpan notifikasi ke kotak masuk users/{uid}/notifikasi.
async function simpanRiwayatNotifikasi(uid, title, body, laporanId) {
  try {
    await db().collection("users").doc(uid).collection("notifikasi").add({
      title: title,
      body: body,
      laporanId: laporanId,
      isRead: false,
      timestamp: FieldValue.serverTimestamp(),
    });
  } catch (error) {
    console.error("Gagal menyimpan notifikasi untuk UID:", uid, error);
  }
}

// Simpan notifikasi untuk setiap UID lalu kirim FCM ke token yang ada.
async function kirimNotifikasi(uids, title, body, laporanId) {
  const tokens = [];
  for (const uid of uids) {
    await simpanRiwayatNotifikasi(uid, title, body, laporanId);
    const userDoc = await db().collection("users").doc(uid).get();
    if (userDoc.exists && userDoc.data().fcmToken) {
      tokens.push(userDoc.data().fcmToken);
    }
  }
  if (tokens.length === 0) return null;
  try {
    return await admin.messaging().sendEachForMulticast({
      notification: {title: title, body: body},
      data: {laporanId: laporanId},
      tokens: tokens,
    });
  } catch (error) {
    // Di emulator (project demo) FCM tidak tersedia; notifikasi Firestore tetap tersimpan.
    console.error("Gagal mengirim FCM:", error.message);
    return null;
  }
}

// Lurah (admin aktif) dan Ketua RW di wilayah laporan.
async function pengelolaWilayah(rw) {
  const uids = new Set();
  const adminSnap = await db().collection("users").where("role", "==", "admin").get();
  adminSnap.forEach((doc) => {
    if (doc.data().aktif !== false) uids.add(doc.id);
  });
  if (rw) {
    const rwSnap = await db().collection("users")
        .where("role", "==", "pengawas").where("rw", "==", rw).get();
    rwSnap.forEach((doc) => {
      if (doc.data().aktif !== false) uids.add(doc.id);
    });
  }
  return uids;
}

/**
 * Menyalin field kewenangan users/{uid} ke custom claims Firebase Auth.
 * Security Rules membaca claims ini (request.auth.token), bukan dokumen users.
 * Field kewenangan hanya bisa diubah Admin SDK (rules menolak klien), jadi claims mengikuti sumber yang tepercaya.
 */
exports.syncClaims = functions.region(REGION).firestore
    .document("users/{uid}")
    .onWrite(async (change, context) => {
      if (!change.after.exists) return null;
      const uid = context.params.uid;
      const d = change.after.data();

      const claims = {role: d.role || "warga", aktif: d.aktif !== false};
      if (d.rw) claims.rw = d.rw;
      if (d.rt) claims.rt = d.rt;
      if (d.statusAkun) claims.statusAkun = d.statusAkun;

      let user;
      try {
        user = await admin.auth().getUser(uid);
      } catch (error) {
        console.warn("syncClaims: akun Auth tidak ditemukan untuk UID:", uid);
        return null;
      }
      const lama = user.customClaims || {};
      const sama = Object.keys(claims).length === Object.keys(lama).length &&
        Object.keys(claims).every((k) => claims[k] === lama[k]);
      if (sama) return null;

      await admin.auth().setCustomUserClaims(uid, claims);
      return null;
    });

/**
 * Trigger: komentar baru.
 * Peran dan nama pengirim diambil dari users/{uidPengirim}, BUKAN dari isi komentar kiriman klien.
 */
exports.onNewComment = functions.region(REGION).firestore
    .document("laporan/{laporanId}/komentar/{komentarId}")
    .onCreate(async (snapshot, context) => {
      const laporanId = context.params.laporanId;
      const commentData = snapshot.data();
      const uidPengirim = commentData.uidPengirim;
      if (!uidPengirim) return null;

      const pengirimDoc = await db().collection("users").doc(uidPengirim).get();
      if (!pengirimDoc.exists) return null;
      const pengirim = pengirimDoc.data();
      const role = pengirim.role;
      const nama = pengirim.nama || "Seseorang";
      if (commentData.role !== role) {
        console.warn("Komentar dengan role tidak sesuai profil diabaikan rolenya:", laporanId, context.params.komentarId);
      }

      const laporanDoc = await db().collection("laporan").doc(laporanId).get();
      if (!laporanDoc.exists) return null;
      const laporanData = laporanDoc.data();
      const pelaporId = laporanData.pelaporId;

      const teks = commentData.teks || "mengirim komentar baru";
      const bodyText = `${nama}: "${teks}"`;

      if (role === "warga") {
        // Ke Ketua RT yang ditunjuk, Ketua RW wilayah laporan, dan Lurah.
        const target = await pengelolaWilayah(laporanData.rw);
        if (laporanData.assignedPetugasId) target.add(laporanData.assignedPetugasId);
        target.delete(uidPengirim);
        const titleText = `Komentar baru di ${laporanData.judul || "Laporan"}`;
        return kirimNotifikasi(target, titleText, bodyText, laporanId);
      }

      if (LABEL_PERAN[role]) {
        // Tanggapan staf ke pelapor.
        if (!pelaporId || pelaporId === uidPengirim) return null;
        const titleStaff = `Tanggapan dari ${LABEL_PERAN[role]}`;
        return kirimNotifikasi([pelaporId], titleStaff, bodyText, laporanId);
      }
      return null;
    });

/**
 * Trigger: perubahan status laporan.
 * Penerima: pelapor, Ketua RW wilayah laporan, Lurah, dan Ketua RT yang ditunjuk.
 */
exports.onStatusUpdate = functions.region(REGION).firestore
    .document("laporan/{laporanId}")
    .onUpdate(async (change, context) => {
      const newData = change.after.data();
      const oldData = change.before.data();
      const laporanId = context.params.laporanId;

      if (newData.status === oldData.status) return null;

      const titleStatus = "Update Status Laporan";
      const bodyStatus = `Laporan "${newData.judul}" sekarang berstatus: ${newData.status}`;

      let target;
      try {
        target = await pengelolaWilayah(newData.rw);
      } catch (error) {
        console.error("Gagal mengambil data pengelola wilayah:", error);
        target = new Set();
      }
      if (newData.pelaporId) target.add(newData.pelaporId);
      if (newData.assignedPetugasId) target.add(newData.assignedPetugasId);

      return kirimNotifikasi(target, titleStatus, bodyStatus, laporanId);
    });

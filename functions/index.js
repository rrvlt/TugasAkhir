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
      createdAt: FieldValue.serverTimestamp(),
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

const {HttpsError} = functions.https;

// Pelapor laporan, dari laporanPrivat (identitas tidak disimpan di dokumen laporan).
async function pelaporDari(laporanId) {
  const snap = await db().collection("laporanPrivat").doc(laporanId).get();
  return snap.exists ? snap.data().pelaporId : null;
}

// Sama dengan canReadLaporan di firestore.rules.
async function bolehBacaLaporan(token, uid, laporanId, lap) {
  if (token.aktif !== true) return false;
  if (token.role === "admin") return true;
  if (token.role === "pengawas") return !!token.rw && token.rw === lap.rw;
  if (token.role === "petugas") return lap.assignedPetugasId === uid;
  if (token.role === "warga") return (await pelaporDari(laporanId)) === uid;
  return false;
}

function teksWajib(nilai, maks, label) {
  const t = typeof nilai === "string" ? nilai.trim() : "";
  if (!t) throw new HttpsError("invalid-argument", `${label} wajib diisi.`);
  if (t.length > maks) throw new HttpsError("invalid-argument", `${label} maksimal ${maks} karakter.`);
  return t;
}

function wajibMasuk(context) {
  if (!context.auth) throw new HttpsError("unauthenticated", "Silakan masuk terlebih dahulu.");
  return {uid: context.auth.uid, token: context.auth.token || {}};
}

/**
 * Membuat laporan. Identitas pelapor hanya ditulis ke laporanPrivat/{id} (terbaca pelapor sendiri);
 * dokumen laporan/{id} tidak memuat UID pelapor. rw/rt diambil dari custom claims, bukan dari klien.
 */
exports.createLaporan = functions.region(REGION).https.onCall(async (data, context) => {
  const {uid, token} = wajibMasuk(context);
  if (token.role !== "warga") {
    throw new HttpsError("permission-denied", "Hanya warga yang dapat membuat laporan.");
  }
  if (token.aktif !== true || token.statusAkun !== "aktif") {
    throw new HttpsError("failed-precondition", "Akun Anda belum diverifikasi Ketua RW.");
  }
  if (!token.rw || !token.rt) {
    throw new HttpsError("failed-precondition", "Data RW/RT akun Anda belum lengkap.");
  }
  const judul = teksWajib(data && data.judul, 150, "Judul");
  const deskripsi = teksWajib(data && data.deskripsi, 5000, "Deskripsi");
  if (typeof (data && data.isAnonim) !== "boolean") {
    throw new HttpsError("invalid-argument", "Pilihan anonim tidak valid.");
  }
  const isAnonim = data.isAnonim;

  const profil = await db().collection("users").doc(uid).get();
  const nama = (profil.exists && profil.data().nama) || "Warga";

  const ref = db().collection("laporan").doc();
  const batch = db().batch();
  batch.set(ref, {
    judul: judul,
    deskripsi: deskripsi,
    status: "Menunggu",
    isAnonim: isAnonim,
    namaPelapor: isAnonim ? "Anonim" : nama,
    imageUrl: "",
    rw: token.rw,
    rt: token.rt,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(db().collection("laporanPrivat").doc(ref.id), {
    pelaporId: uid,
    createdAt: FieldValue.serverTimestamp(),
  });
  await batch.commit();
  return {laporanId: ref.id};
});

/**
 * Mengirim komentar. Identitas pengirim dari akun (claims + users), UID disimpan di komentarPrivat/{id}.
 * Komentar pelapor laporan anonim tampil sebagai "Pelapor (Anonim)" tanpa UID dan foto di dokumen publik.
 */
exports.kirimKomentar = functions.region(REGION).https.onCall(async (data, context) => {
  const {uid, token} = wajibMasuk(context);
  const bisaTulis = token.aktif === true && (token.role !== "warga" || token.statusAkun === "aktif");
  if (!bisaTulis) {
    throw new HttpsError("failed-precondition", "Akun Anda belum dapat berkomentar.");
  }
  const laporanId = typeof (data && data.laporanId) === "string" ? data.laporanId : "";
  if (!laporanId) throw new HttpsError("invalid-argument", "Laporan tidak valid.");
  const teks = teksWajib(data.teks, 1000, "Komentar");

  const laporanRef = db().collection("laporan").doc(laporanId);
  const lapSnap = await laporanRef.get();
  if (!lapSnap.exists) throw new HttpsError("not-found", "Laporan tidak ditemukan.");
  const lap = lapSnap.data();
  if (!(await bolehBacaLaporan(token, uid, laporanId, lap))) {
    throw new HttpsError("permission-denied", "Anda tidak memiliki akses ke laporan ini.");
  }

  const profil = await db().collection("users").doc(uid).get();
  const p = profil.exists ? profil.data() : {};
  // Warga yang lolos cek di atas pasti pelapor laporan ini.
  const isPelapor = token.role === "warga";
  const anonim = isPelapor && lap.isAnonim === true;

  const publik = {
    namaPengirim: anonim ? "Pelapor (Anonim)" : (p.nama || "Pengguna"),
    role: token.role,
    teks: teks,
    createdAt: FieldValue.serverTimestamp(),
    fotoProfil: anonim ? "" : (p.profilePicUrl || ""),
    isPelapor: isPelapor,
  };
  if (!anonim) publik.uidPengirim = uid;

  const ref = laporanRef.collection("komentar").doc();
  const batch = db().batch();
  batch.set(ref, publik);
  batch.set(laporanRef.collection("komentarPrivat").doc(ref.id), {
    uidPengirim: uid,
    createdAt: FieldValue.serverTimestamp(),
  });
  await batch.commit();
  return {komentarId: ref.id};
});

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
 * UID pengirim dari komentarPrivat (ditulis kirimKomentar); peran dari users/{uid}, bukan dari isi komentar.
 * Pelapor dari laporanPrivat. Nama di notifikasi = nama publik komentar ("Pelapor (Anonim)" bila anonim).
 */
exports.onNewComment = functions.region(REGION).firestore
    .document("laporan/{laporanId}/komentar/{komentarId}")
    .onCreate(async (snapshot, context) => {
      const {laporanId, komentarId} = context.params;
      const commentData = snapshot.data();

      const privat = await db().collection("laporan").doc(laporanId)
          .collection("komentarPrivat").doc(komentarId).get();
      const uidPengirim = privat.exists ? privat.data().uidPengirim : commentData.uidPengirim;
      if (!uidPengirim) return null;

      const pengirimDoc = await db().collection("users").doc(uidPengirim).get();
      if (!pengirimDoc.exists) return null;
      const role = pengirimDoc.data().role;
      if (commentData.role !== role) {
        console.warn("Komentar dengan role tidak sesuai profil diabaikan rolenya:", laporanId, komentarId);
      }

      const laporanDoc = await db().collection("laporan").doc(laporanId).get();
      if (!laporanDoc.exists) return null;
      const laporanData = laporanDoc.data();
      const pelaporId = await pelaporDari(laporanId);

      const nama = commentData.namaPengirim || "Seseorang";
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
 * Penerima: pelapor (dari laporanPrivat), Ketua RW wilayah laporan, Lurah, dan Ketua RT yang ditunjuk.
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
      const pelaporId = await pelaporDari(laporanId);
      if (pelaporId) target.add(pelaporId);
      if (newData.assignedPetugasId) target.add(newData.assignedPetugasId);

      return kirimNotifikasi(target, titleStatus, bodyStatus, laporanId);
    });

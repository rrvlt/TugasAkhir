const functions = require("firebase-functions/v1");
const admin = require("firebase-admin");
admin.initializeApp();

// Fungsi bantuan untuk menyimpan riwayat ke Firestore
async function simpanRiwayatNotifikasi(uid, title, body, laporanId) {
    try {
        await admin.firestore().collection("users").doc(uid).collection("notifikasi").add({
            title: title,
            body: body,
            laporanId: laporanId,
            isRead: false, // Default belum terbaca
            timestamp: admin.firestore.FieldValue.serverTimestamp()
        });
    } catch (error) {
        console.error("Gagal menyimpan riwayat notifikasi untuk UID:", uid, error);
    }
}

/**
 * Trigger 1: Komentar Baru
 */
exports.onNewComment = functions.region("asia-southeast2").firestore
    .document("laporan/{laporanId}/komentar/{komentarId}")
    .onCreate(async (snapshot, context) => {
        const laporanId = context.params.laporanId;
        const commentData = snapshot.data();

        const nama = commentData.namaPengirim || "Seseorang";
        const teks = commentData.teks || "mengirim komentar baru";
        const role = commentData.role;
        const uidPengirim = commentData.uidPengirim;

        const laporanDoc = await admin.firestore().collection("laporan").doc(laporanId).get();
        if (!laporanDoc.exists) return null;

        const laporanData = laporanDoc.data();
        const pelaporId = laporanData.pelaporId;

        const titleText = `Komentar baru di ${laporanData.judul || "Laporan"}`;
        const bodyText = `${nama}: "${teks}"`;

        if (role === "warga") {
            const tokens = [];
            const targetUids = new Set();

            if (laporanData.assignedPetugasId && laporanData.assignedPetugasId !== uidPengirim) {
                targetUids.add(laporanData.assignedPetugasId);
            }

            const pengawasSnapshot = await admin.firestore().collection("users").where("role", "==", "pengawas").get();
            pengawasSnapshot.forEach((doc) => {
                if (doc.id !== uidPengirim) {
                    targetUids.add(doc.id);
                }
            });

            for (const uid of targetUids) {
                await simpanRiwayatNotifikasi(uid, titleText, bodyText, laporanId);

                const userDoc = await admin.firestore().collection("users").doc(uid).get();
                if (userDoc.exists && userDoc.data().fcmToken) {
                    tokens.push(userDoc.data().fcmToken);
                }
            }

            if (tokens.length > 0) {
                return admin.messaging().sendEachForMulticast({
                    notification: { title: titleText, body: bodyText },
                    data: { laporanId: laporanId },
                    tokens: tokens,
                });
            }

        } else if (role === "petugas" || role === "pengawas") {
            if (!pelaporId || pelaporId === uidPengirim) return null;

            const titleStaff = `Tanggapan dari ${role === "petugas" ? "Petugas" : "Pengawas"}`;

            await simpanRiwayatNotifikasi(pelaporId, titleStaff, bodyText, laporanId);

            const userDoc = await admin.firestore().collection("users").doc(pelaporId).get();
            if (userDoc.exists && userDoc.data().fcmToken) {
                return admin.messaging().send({
                    notification: { title: titleStaff, body: bodyText },
                    data: { laporanId: laporanId },
                    token: userDoc.data().fcmToken,
                });
            }
        }
        return null;
    });

/**
 * Trigger 2: Perubahan Status Laporan (UPDATED untuk Broadcast ke Pengawas)
 */
exports.onStatusUpdate = functions.region("asia-southeast2").firestore
    .document("laporan/{laporanId}")
    .onUpdate(async (change, context) => {
        const newData = change.after.data();
        const oldData = change.before.data();
        const laporanId = context.params.laporanId;

        // Cek apakah terjadi perubahan pada field 'status'
        if (newData.status !== oldData.status) {
            const pelaporId = newData.pelaporId;
            const titleStatus = "Update Status Laporan";
            const bodyStatus = `Laporan "${newData.judul}" sekarang berstatus: ${newData.status}`;

            // Menggunakan Set untuk menghindari duplikasi UID target
            const targetUids = new Set();

            // 1. Tambahkan Pelapor (Warga) ke target jika ada
            if (pelaporId) {
                targetUids.add(pelaporId);
            }

            // 2. Cari dan tambahkan seluruh Pengawas ke target
            try {
                const pengawasSnapshot = await admin.firestore().collection("users").where("role", "==", "pengawas").get();
                pengawasSnapshot.forEach((doc) => {
                    targetUids.add(doc.id); // doc.id adalah UID dari pengguna berstatus pengawas
                });
            } catch (error) {
                console.error("Gagal mengambil data pengawas untuk update status:", error);
            }

            const tokens = [];

            // Iterasi semua target untuk simpan ke database dan kumpulkan token FCM
            for (const uid of targetUids) {
                // Simpan riwayat ke kotak masuk sub-koleksi pengguna masing-masing
                await simpanRiwayatNotifikasi(uid, titleStatus, bodyStatus, laporanId);

                // Ambil token FCM pengguna
                const userDoc = await admin.firestore().collection("users").doc(uid).get();
                if (userDoc.exists && userDoc.data().fcmToken) {
                    tokens.push(userDoc.data().fcmToken);
                }
            }

            // Kirim notifikasi secara massal jika token valid ditemukan
            if (tokens.length > 0) {
                return admin.messaging().sendEachForMulticast({
                    notification: {
                        title: titleStatus,
                        body: bodyStatus,
                    },
                    data: { laporanId: laporanId },
                    tokens: tokens,
                });
            }
        }
        return null;
    });
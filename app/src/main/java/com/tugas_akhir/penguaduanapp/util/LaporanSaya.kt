package com.tugas_akhir.penguaduanapp.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

/** Hasil [rememberLaporanSaya]: daftar laporan (terbaru dulu) dan pesan error bila gagal dimuat. */
data class LaporanSaya(val daftar: List<Map<String, Any>>?, val error: String? = null)

/**
 * Laporan milik warga yang sedang masuk (termasuk laporan anonim).
 * Identitas pelapor hanya ada di `laporanPrivat` (terbaca pelapor sendiri), jadi daftar ID diambil dari sana,
 * lalu setiap `laporan/{id}` didengarkan per dokumen. Semua listener dilepas saat layar ditutup.
 * `daftar` null selama dimuat.
 */
@Composable
fun rememberLaporanSaya(uid: String?): LaporanSaya {
    var urutan by remember { mutableStateOf<List<String>?>(null) }
    var dataPerId by remember { mutableStateOf<Map<String, Map<String, Any>>>(emptyMap()) }
    var error by remember { mutableStateOf<String?>(null) }

    DisposableEffect(uid) {
        val db = FirebaseFirestore.getInstance()
        val perDokumen = mutableMapOf<String, ListenerRegistration>()
        val utama = if (uid == null) null else db.collection("laporanPrivat")
            .whereEqualTo("pelaporId", uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, e ->
                if (e != null) {
                    error = pesanError(e)
                    urutan = urutan ?: emptyList()
                    return@addSnapshotListener
                }
                val ids = snap?.documents?.map { it.id } ?: emptyList()
                // Lepas listener laporan yang tidak lagi ada, pasang untuk yang baru.
                (perDokumen.keys - ids.toSet()).forEach { id ->
                    perDokumen.remove(id)?.remove()
                    dataPerId = dataPerId - id
                }
                ids.filter { it !in perDokumen }.forEach { id ->
                    perDokumen[id] = db.collection("laporan").document(id).addSnapshotListener { doc, err ->
                        if (err == null && doc != null && doc.exists()) {
                            val data = doc.dataPerkiraan()!!.toMutableMap().apply { put("id", doc.id) }
                            dataPerId = dataPerId + (id to data)
                        }
                    }
                }
                urutan = ids
            }
        onDispose {
            utama?.remove()
            perDokumen.values.forEach { it.remove() }
        }
    }

    val daftar = urutan?.mapNotNull { dataPerId[it] }
    return LaporanSaya(daftar, error)
}

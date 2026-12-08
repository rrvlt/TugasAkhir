package com.tugas_akhir.penguaduanapp.util

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

/**
 * Query laporan yang boleh dibaca peran ini. Filter harus sama dengan `canReadLaporan` di firestore.rules,
 * karena Firestore menolak seluruh query yang hasilnya mungkin memuat dokumen terlarang.
 * - warga: laporan miliknya; petugas (RT): yang ditugaskan kepadanya; pengawas (RW): RW-nya; admin (Lurah): semua.
 */
fun queryLaporan(db: FirebaseFirestore, uid: String, akses: Akses): Query {
    val semua = db.collection("laporan")
    return when {
        akses.isAdmin -> semua
        akses.isPengawas -> semua.whereEqualTo("rw", akses.rw ?: "-")
        akses.isPetugas -> semua.whereEqualTo("assignedPetugasId", uid)
        else -> semua.whereEqualTo("pelaporId", uid)
    }
}

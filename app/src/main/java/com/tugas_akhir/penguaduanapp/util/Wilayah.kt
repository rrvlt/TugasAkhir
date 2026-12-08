package com.tugas_akhir.penguaduanapp.util

/**
 * Wilayah Kelurahan Bukit Duri: 12 RW, masing-masing 12 RT.
 * Nomor RT berulang di setiap RW, jadi RT selalu diidentifikasi dengan pasangan rw + rt.
 * Format dua digit ("01"–"12"), sama dengan validasi di firestore.rules.
 */
object Wilayah {
    val NOMOR_RW: List<String> = (1..12).map { "%02d".format(it) }
    val NOMOR_RT: List<String> = (1..12).map { "%02d".format(it) }

    fun label(rw: String?, rt: String?): String = when {
        rw == null -> "-"
        rt == null -> "RW $rw"
        else -> "RT $rt / RW $rw"
    }
}

package com.tugas_akhir.penguaduanapp.util

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth

/** Nilai `role` yang dipakai bersama oleh aplikasi, firestore.rules, storage.rules, dan Cloud Functions. */
object Peran {
    const val WARGA = "warga"
    const val PETUGAS = "petugas"   // Ketua RT
    const val PENGAWAS = "pengawas" // Ketua RW
    const val ADMIN = "admin"       // Lurah
}

/**
 * Kewenangan pengguna yang masuk, dibaca dari custom claims token Firebase Auth
 * (disalin Cloud Function `syncClaims` dari users/{uid}). Ini juga yang dibaca Security Rules,
 * jadi tombol di UI mengikuti aturan yang sama dengan server.
 */
data class Akses(
    val role: String = "",
    val rw: String? = null,
    val rt: String? = null,
    val statusAkun: String? = null,
    val aktif: Boolean = true
) {
    val isWarga get() = role == Peran.WARGA
    val isPetugas get() = role == Peran.PETUGAS
    val isPengawas get() = role == Peran.PENGAWAS
    val isAdmin get() = role == Peran.ADMIN
    val isStaf get() = isPetugas || isPengawas || isAdmin

    /** Claims sudah terpasang (setelah daftar, butuh beberapa detik sampai Cloud Function selesai). */
    val siap get() = role.isNotEmpty()

    /** Boleh menulis (laporan, komentar): akun aktif, dan warga sudah diverifikasi Ketua RW. */
    val bisaTulis get() = aktif && siap && (!isWarga || statusAkun == "aktif")

    /** Boleh menunjuk Ketua RT dan memverifikasi hasil pada laporan di RW [rwLaporan]. */
    fun bolehKelola(rwLaporan: String?) = aktif && (isAdmin || (isPengawas && rw != null && rw == rwLaporan))

    companion object {
        fun dariClaims(c: Map<String, Any?>) = Akses(
            role = c["role"] as? String ?: "",
            rw = c["rw"] as? String,
            rt = c["rt"] as? String,
            statusAkun = c["statusAkun"] as? String,
            aktif = c["aktif"] as? Boolean ?: true
        )
    }
}

object Claims {
    private val handler = Handler(Looper.getMainLooper())

    /** Membaca claims dari token. [paksa] = minta token baru dari server (setelah claims berubah). */
    fun muat(paksa: Boolean, onHasil: (Akses?) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser ?: return onHasil(null)
        user.getIdToken(paksa)
            .addOnSuccessListener { onHasil(Akses.dariClaims(it.claims)) }
            .addOnFailureListener { onHasil(null) }
    }

    /**
     * Memaksa refresh token sampai claim `role` ada (maks. [percobaan] kali, jeda 1,5 detik).
     * Dipakai tepat setelah daftar/masuk, karena claims dipasang Cloud Function secara asinkron.
     */
    fun tunggu(percobaan: Int = 8, onHasil: (Akses?) -> Unit) {
        muat(paksa = true) { akses ->
            if (akses == null || akses.siap || percobaan <= 1) {
                onHasil(akses)
            } else {
                handler.postDelayed({ tunggu(percobaan - 1, onHasil) }, 1500)
            }
        }
    }
}

/** Akses pengguna yang sedang masuk, untuk dipakai di layar Compose. Null selama dimuat. */
@Composable
fun rememberAkses(): Akses? {
    var akses by remember { mutableStateOf<Akses?>(null) }
    LaunchedEffect(Unit) {
        Claims.muat(paksa = false) { akses = it ?: Akses() }
    }
    return akses
}

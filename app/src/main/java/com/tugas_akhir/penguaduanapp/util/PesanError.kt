package com.tugas_akhir.penguaduanapp.util

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.StorageException

/** Dilempar di dalam transaksi bila status laporan sudah diubah orang lain. */
class StatusBerubahException(message: String) : Exception(message)

/** Pesan error yang jelas untuk pengguna, termasuk penolakan Security Rules. */
fun pesanError(e: Throwable?): String {
    val sebab = if (e is FirebaseFirestoreException && e.cause is StatusBerubahException) e.cause else e
    return when {
        sebab is StatusBerubahException -> sebab.message ?: "Status laporan sudah berubah."
        // Cloud Functions mengirim pesan berbahasa Indonesia untuk penolakan yang disengaja.
        sebab is FirebaseFunctionsException && sebab.code in setOf(
            FirebaseFunctionsException.Code.INVALID_ARGUMENT,
            FirebaseFunctionsException.Code.FAILED_PRECONDITION,
            FirebaseFunctionsException.Code.PERMISSION_DENIED,
            FirebaseFunctionsException.Code.NOT_FOUND,
            FirebaseFunctionsException.Code.UNAUTHENTICATED
        ) -> sebab.message ?: "Permintaan ditolak server."
        sebab is FirebaseFunctionsException && sebab.code == FirebaseFunctionsException.Code.UNAVAILABLE ->
            "Server tidak dapat dihubungi. Periksa koneksi internet Anda."
        sebab is FirebaseFirestoreException && sebab.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Anda tidak memiliki izin untuk tindakan ini."
        sebab is FirebaseFirestoreException && sebab.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Server tidak dapat dihubungi. Periksa koneksi internet Anda."
        sebab is StorageException && (sebab.errorCode == StorageException.ERROR_NOT_AUTHORIZED) ->
            "Unggahan ditolak. Pastikan file berupa gambar maksimal 5 MB dan Anda berhak mengunggahnya."
        sebab is StorageException && sebab.errorCode == StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
            "Unggahan gagal. Periksa koneksi internet Anda."
        sebab is FirebaseAuthWeakPasswordException -> "Kata sandi minimal 6 karakter."
        sebab is FirebaseAuthUserCollisionException -> "Email sudah terdaftar."
        sebab is FirebaseAuthInvalidCredentialsException -> "Email atau kata sandi salah."
        sebab is FirebaseAuthInvalidUserException -> "Akun tidak ditemukan atau dinonaktifkan."
        sebab is FirebaseNetworkException -> "Server tidak dapat dihubungi. Periksa koneksi internet Anda."
        else -> "Gagal memproses: Periksa koneksi internet atau server Anda."
    }
}

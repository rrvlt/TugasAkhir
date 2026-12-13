package com.tugas_akhir.penguaduanapp.util

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/*
 * Semua field waktu di Firestore bertipe Timestamp yang diisi server (createdAt, updatedAt, assignedAt, verifiedAt).
 * Tampilan selalu zona Asia/Jakarta (WIB) dengan format Indonesia, tidak bergantung zona HP.
 * Memakai SimpleDateFormat karena java.time butuh API 26 (minSdk 24).
 */
private val LOKAL_ID = Locale("id", "ID")
private val WIB = TimeZone.getTimeZone("Asia/Jakarta")

private fun pola(p: String) = SimpleDateFormat(p, LOKAL_ID).apply { timeZone = WIB }

/** "8 Des 2026, 14.30 WIB"; "-" bila kosong. */
fun formatWaktu(ts: Timestamp?): String = ts?.let { pola("d MMM yyyy, HH.mm").format(it.toDate()) + " WIB" } ?: "-"

/** "8 Des, 14.30" untuk daftar notifikasi dan komentar. */
fun formatWaktuSingkat(ts: Timestamp?): String = ts?.let { pola("d MMM, HH.mm").format(it.toDate()) } ?: ""

/** Field waktu dari data dokumen yang disimpan sebagai Map. */
fun Map<String, Any?>.waktu(field: String): Timestamp? = this[field] as? Timestamp

/**
 * Data dokumen dengan serverTimestamp yang belum dikonfirmasi server diisi perkiraan (bukan null),
 * agar urutan dan tampilan tidak "loncat" sesaat setelah menulis.
 */
fun DocumentSnapshot.dataPerkiraan(): Map<String, Any>? =
    getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

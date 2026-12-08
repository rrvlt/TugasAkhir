package com.tugas_akhir.penguaduanapp.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.tugas_akhir.penguaduanapp.util.formatWaktu
import com.tugas_akhir.penguaduanapp.util.formatWaktuSingkat
import com.tugas_akhir.penguaduanapp.util.waktu
import com.tugas_akhir.penguaduanapp.util.dataPerkiraan
import com.tugas_akhir.penguaduanapp.REGION_FUNCTIONS
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.tugas_akhir.penguaduanapp.util.Akses
import com.tugas_akhir.penguaduanapp.util.Peran
import com.tugas_akhir.penguaduanapp.util.StatusBerubahException
import com.tugas_akhir.penguaduanapp.util.pesanError
import com.tugas_akhir.penguaduanapp.util.rememberAkses
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailLaporanScreen(navController: NavController, laporanId: String) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val storage = FirebaseStorage.getInstance()
    val currentUid = auth.currentUser?.uid ?: ""
    val akses = rememberAkses()

    var laporan by remember { mutableStateOf<Map<String, Any>?>(null) }
    var pesanGagalMuat by remember { mutableStateOf<String?>(null) }
    var userNama by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }

    // State Form Penyelesaian
    var catatanPenyelesaian by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var sedangMemproses by remember { mutableStateOf(false) }
    var tampilDialogTunjuk by remember { mutableStateOf(false) }

    // State Komentar
    var inputKomentarText by remember { mutableStateOf("") }
    var komentarList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && ukuranFile(context, uri) >= BATAS_FOTO) {
            Toast.makeText(context, "Ukuran foto maksimal 5 MB.", Toast.LENGTH_SHORT).show()
        } else {
            selectedImageUri = uri
        }
    }

    // 1. Profil pengguna yang masuk (nama dipakai di komentar; rules mencocokkannya dengan users/{uid}).
    LaunchedEffect(currentUid) {
        if (currentUid.isNotEmpty()) {
            db.collection("users").document(currentUid).get()
                .addOnSuccessListener { doc ->
                    userNama = doc.getString("nama") ?: ""
                }
        }
    }

    // 2. Listener real-time data laporan
    DisposableEffect(laporanId) {
        val listener = db.collection("laporan").document(laporanId).addSnapshotListener { snapshot, error ->
            if (error != null) {
                pesanGagalMuat = pesanError(error)
                isLoading = false
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                laporan = snapshot.dataPerkiraan()
            }
            isLoading = false
        }
        onDispose { listener.remove() }
    }

    // 3. Listener real-time komentar (dilepas saat layar ditutup)
    DisposableEffect(laporanId) {
        val listener = db.collection("laporan").document(laporanId)
            .collection("komentar")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshots, e ->
                if (e != null) return@addSnapshotListener
                if (snapshots != null) {
                    komentarList = snapshots.documents.map { it.dataPerkiraan() ?: emptyMap() }
                }
            }
        onDispose { listener.remove() }
    }

    val assignedPetugasId = laporan?.get("assignedPetugasId") as? String ?: ""
    // Nama Ketua RT disalin ke laporan saat penunjukan, agar warga tidak perlu membaca profil petugas.
    val namaPetugasAssigned = laporan?.get("assignedPetugasNama") as? String ?: ""
    val rwLaporan = laporan?.get("rw") as? String

    /**
     * Mengubah laporan dalam transaksi: status lama dicek dulu, sehingga dua orang yang bertindak bersamaan
     * tidak saling menimpa. Security Rules tetap memvalidasi transisi dan field-nya.
     */
    fun ubahStatus(statusLama: String, perubahan: Map<String, Any>, pesanSukses: String, setelah: () -> Unit = {}) {
        val ref = db.collection("laporan").document(laporanId)
        sedangMemproses = true
        db.runTransaction { tx ->
            val statusSekarang = tx.get(ref).getString("status")
            if (statusSekarang != statusLama) {
                throw StatusBerubahException("Status laporan sudah berubah menjadi \"$statusSekarang\". Tindakan dibatalkan.")
            }
            // updatedAt selalu waktu server (rules: updatedAt == request.time di setiap transisi).
            tx.update(ref, perubahan + ("updatedAt" to FieldValue.serverTimestamp()))
            null
        }.addOnSuccessListener {
            sedangMemproses = false
            Toast.makeText(context, pesanSukses, Toast.LENGTH_SHORT).show()
            setelah()
        }.addOnFailureListener { e ->
            sedangMemproses = false
            Toast.makeText(context, pesanError(e), Toast.LENGTH_LONG).show()
            setelah()
        }
    }

    if (tampilDialogTunjuk && rwLaporan != null) {
        DialogTunjukPetugas(
            rw = rwLaporan,
            onTutup = { tampilDialogTunjuk = false },
            onPilih = { petugasUid, petugasNama ->
                tampilDialogTunjuk = false
                val a = akses ?: return@DialogTunjukPetugas
                ubahStatus(
                    "Menunggu",
                    mapOf(
                        "status" to "Diproses",
                        "assignedPetugasId" to petugasUid,
                        "assignedPetugasNama" to petugasNama,
                        "assignedBy" to currentUid,
                        "assignedByRole" to a.role,
                        "assignedAt" to FieldValue.serverTimestamp()
                    ),
                    "Laporan ditugaskan kepada $petugasNama"
                )
            }
        )
    }

    val bisaKomentar = akses?.bisaTulis == true && userNama.isNotEmpty() && laporan != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Laporan", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            if (laporan != null) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = inputKomentarText,
                            onValueChange = { if (it.length <= 1000) inputKomentarText = it },
                            placeholder = {
                                Text(if (akses?.bisaTulis == false) "Akun belum dapat berkomentar" else "Tulis komentar...")
                            },
                            enabled = bisaKomentar,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(24.dp),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                disabledIndicatorColor = Color.Transparent
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            enabled = bisaKomentar,
                            onClick = {
                                if (akses == null) return@IconButton
                                val teks = inputKomentarText.trim()
                                if (teks.isNotEmpty()) {
                                    // Komentar dibuat Cloud Function kirimKomentar: identitas pengirim dari akun di server,
                                    // UID ke komentarPrivat; komentar pelapor laporan anonim tampil "Pelapor (Anonim)".
                                    inputKomentarText = ""
                                    FirebaseFunctions.getInstance(REGION_FUNCTIONS)
                                        .getHttpsCallable("kirimKomentar")
                                        .call(hashMapOf("laporanId" to laporanId, "teks" to teks))
                                        .addOnFailureListener { e ->
                                            inputKomentarText = teks
                                            Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim")
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (isLoading || akses == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (laporan == null) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (pesanGagalMuat != null) "Laporan tidak dapat dibuka. $pesanGagalMuat"
                    else "Laporan tidak ditemukan"
                )
            }
        } else {
            val data = laporan!!
            val status = data["status"] as? String ?: "Menunggu"
            val imageUrl = data["imageUrl"] as? String ?: ""
            val judul = data["judul"] as? String ?: ""
            val deskripsi = data["deskripsi"] as? String ?: ""
            val isAnonim = data["isAnonim"] as? Boolean ?: false
            val namaPelapor = if (isAnonim) "Anonim" else (data["namaPelapor"] as? String ?: "Warga")
            val wilayah = if (rwLaporan != null) " · RT ${data["rt"] ?: "-"} / RW $rwLaporan" else ""

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp)
            ) {
                item {
                    if (imageUrl.isNotEmpty()) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = "Foto Laporan",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    StatusBadge(status)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = judul,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Oleh: $namaPelapor$wilayah",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    // Jejak waktu (Timestamp server, ditampilkan WIB).
                    val jejakWaktu = listOfNotNull(
                        "Dikirim" to data.waktu("createdAt"),
                        data.waktu("assignedAt")?.let { "Ditunjuk" to it },
                        data.waktu("verifiedAt")?.let { "Diverifikasi" to it },
                        data.waktu("updatedAt")?.let { "Terakhir diperbarui" to it }
                    )
                    jejakWaktu.forEach { (label, ts) ->
                        Text(
                            text = "$label: ${formatWaktu(ts)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = deskripsi,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 24.sp
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                }

                item {
                    WorkflowActionSection(
                        akses = akses,
                        status = status,
                        rwLaporan = rwLaporan,
                        currentUid = currentUid,
                        assignedPetugasId = assignedPetugasId,
                        namaPetugasAssigned = namaPetugasAssigned,
                        catatanPenyelesaian = catatanPenyelesaian,
                        onCatatanChange = { catatanPenyelesaian = it },
                        selectedImageUri = selectedImageUri,
                        onPickImage = { imagePickerLauncher.launch("image/*") },
                        isUploading = isUploading || sedangMemproses,
                        onAction = { actionType ->
                            when (actionType) {
                                "TUNJUK" -> tampilDialogTunjuk = true
                                "KIRIM_BUKTI" -> {
                                    val uri = selectedImageUri
                                    if (uri == null || catatanPenyelesaian.isBlank()) {
                                        Toast.makeText(context, "Lengkapi foto dan catatan!", Toast.LENGTH_SHORT).show()
                                        return@WorkflowActionSection
                                    }
                                    isUploading = true
                                    // Bukti disimpan per laporan; Storage Rules hanya mengizinkan Ketua RT yang ditunjuk.
                                    val ref = storage.reference.child("laporan/$laporanId/penyelesaian/${UUID.randomUUID()}.jpg")
                                    val meta = StorageMetadata.Builder()
                                        .setContentType(context.contentResolver.getType(uri) ?: "image/jpeg")
                                        .build()
                                    ref.putFile(uri, meta)
                                        .continueWithTask { task ->
                                            if (!task.isSuccessful) throw task.exception!!
                                            ref.downloadUrl
                                        }
                                        .addOnSuccessListener { downloadUrl ->
                                            ubahStatus(
                                                "Diproses",
                                                mapOf(
                                                    "status" to "Menunggu Verifikasi",
                                                    "fotoPenyelesaianUrl" to downloadUrl.toString(),
                                                    "catatanPenyelesaian" to catatanPenyelesaian.trim()
                                                ),
                                                "Bukti terkirim!"
                                            ) {
                                                isUploading = false
                                                selectedImageUri = null
                                            }
                                        }
                                        .addOnFailureListener { e ->
                                            isUploading = false
                                            Toast.makeText(context, pesanError(e), Toast.LENGTH_LONG).show()
                                        }
                                }
                                "TOLAK_PENYELESAIAN" -> ubahStatus(
                                    "Menunggu Verifikasi",
                                    mapOf("status" to "Diproses"),
                                    "Hasil ditolak. Dikembalikan ke Ketua RT untuk diperbaiki."
                                )
                                "FINALIZE" -> {
                                    val a = akses
                                    ubahStatus(
                                        "Menunggu Verifikasi",
                                        mapOf(
                                            "status" to "Selesai",
                                            "verifiedBy" to currentUid,
                                            "verifiedByRole" to a.role,
                                            "verifiedAt" to FieldValue.serverTimestamp()
                                        ),
                                        "Laporan disetujui dan selesai!"
                                    )
                                }
                            }
                        }
                    )
                }

                if (status == "Selesai" || status == "Menunggu Verifikasi") {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        ResolutionSection(data)
                    }
                }

                item {
                    Text(
                        text = "Diskusi / Komentar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
                    )
                }

                items(komentarList) { comment ->
                    CommentItem(comment)
                }

                item {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }
}

/**
 * Tombol tindak lanjut hanya untuk peran, status, dan wilayah yang diizinkan Security Rules.
 * Ketua RW (wilayah laporan) dan Lurah: tunjuk Ketua RT, verifikasi hasil.
 * Ketua RT yang ditunjuk: kirim bukti penyelesaian. Warga: informasi status.
 */
@Composable
fun WorkflowActionSection(
    akses: Akses,
    status: String,
    rwLaporan: String?,
    currentUid: String,
    assignedPetugasId: String,
    namaPetugasAssigned: String,
    catatanPenyelesaian: String,
    onCatatanChange: (String) -> Unit,
    selectedImageUri: Uri?,
    onPickImage: () -> Unit,
    isUploading: Boolean,
    onAction: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Tindak Lanjut Laporan", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))

            if ((status == "Diproses" || status == "Menunggu Verifikasi" || status == "Selesai") &&
                namaPetugasAssigned.isNotEmpty()
            ) {
                InfoText("Ditangani oleh: $namaPetugasAssigned")
                Spacer(modifier = Modifier.height(8.dp))
            }

            when {
                // Lurah, atau Ketua RW di wilayah laporan
                akses.bolehKelola(rwLaporan) -> when (status) {
                    "Menunggu" -> Button(
                        onClick = { onAction("TUNJUK") },
                        enabled = !isUploading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Tunjuk Ketua RT")
                    }
                    "Diproses" -> InfoText("Laporan sedang dikerjakan Ketua RT.")
                    "Menunggu Verifikasi" -> Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onAction("TOLAK_PENYELESAIAN") },
                            enabled = !isUploading,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Tolak & Kembalikan ke Ketua RT")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { onAction("FINALIZE") },
                            enabled = !isUploading,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Setujui & Selesaikan Laporan")
                        }
                    }
                    "Selesai" -> InfoText("Laporan sudah ditutup dan selesai.")
                    else -> InfoText("Status: $status")
                }

                akses.isPetugas -> when {
                    assignedPetugasId != currentUid -> InfoText("Laporan ini tidak ditugaskan kepada Anda.")
                    status == "Diproses" -> {
                        OutlinedTextField(
                            value = catatanPenyelesaian,
                            onValueChange = { if (it.length <= 2000) onCatatanChange(it) },
                            label = { Text("Catatan Penyelesaian") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onPickImage,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(Icons.Default.Image, null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (selectedImageUri != null) "Foto Terpilih ✅" else "Pilih Foto Bukti")
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onAction("KIRIM_BUKTI") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isUploading
                        ) {
                            if (isUploading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                            else Text("Kirim Bukti Penyelesaian")
                        }
                    }
                    status == "Menunggu Verifikasi" -> InfoText("Pekerjaan Anda sedang diverifikasi Ketua RW / Lurah.")
                    status == "Selesai" -> InfoText("Laporan telah selesai ditangani.")
                    else -> InfoText("Status: $status")
                }

                akses.isStaf -> InfoText("Laporan ini di luar wilayah Anda.")

                else -> { // Warga
                    val message = when (status) {
                        "Menunggu" -> "Laporan Anda telah diterima dan menunggu penunjukan Ketua RT oleh Ketua RW."
                        "Diproses" -> "Laporan Anda sedang dikerjakan di lapangan."
                        "Menunggu Verifikasi" -> "Hasil pekerjaan sedang diperiksa Ketua RW."
                        "Selesai" -> "Laporan Anda telah selesai ditangani. Terima kasih!"
                        else -> "Status: $status"
                    }
                    InfoText(message)
                }
            }
        }
    }
}

/**
 * Daftar Ketua RT aktif di RW laporan. Ketua RW hanya bisa membaca akun di RW-nya (rules),
 * dan rules penunjukan menolak RT dari RW lain, termasuk RT bernomor sama di RW berbeda.
 */
@Composable
fun DialogTunjukPetugas(rw: String, onTutup: () -> Unit, onPilih: (String, String) -> Unit) {
    val context = LocalContext.current
    var daftar by remember { mutableStateOf<List<Triple<String, String, String>>?>(null) }
    var pesanGagal by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(rw) {
        FirebaseFirestore.getInstance().collection("users")
            .whereEqualTo("role", Peran.PETUGAS)
            .whereEqualTo("rw", rw)
            .whereEqualTo("aktif", true)
            .get()
            .addOnSuccessListener { snap ->
                daftar = snap.documents
                    .map { Triple(it.id, it.getString("nama") ?: "Ketua RT", it.getString("rt") ?: "-") }
                    .sortedBy { it.third }
            }
            .addOnFailureListener { e ->
                pesanGagal = pesanError(e)
                Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
            }
    }

    AlertDialog(
        onDismissRequest = onTutup,
        title = { Text("Tunjuk Ketua RT — RW $rw") },
        text = {
            when {
                pesanGagal != null -> Text(pesanGagal!!)
                daftar == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                daftar!!.isEmpty() -> Text("Belum ada akun Ketua RT aktif di RW $rw.")
                else -> LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(daftar!!) { (uid, nama, rt) ->
                        ListItem(
                            headlineContent = { Text(nama) },
                            supportingContent = { Text("RT $rt / RW $rw") },
                            modifier = Modifier.clickable { onPilih(uid, nama) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal") } }
    )
}

@Composable
fun StatusBadge(status: String) {
    val color = when (status) {
        "Menunggu" -> Color(0xFFFFA000)
        "Menunggu ACC Tugas" -> Color(0xFF29B6F6)
        "Diproses" -> Color(0xFF1E88E5)
        "Menunggu Verifikasi" -> Color(0xFF8E24AA)
        "Selesai" -> Color(0xFF43A047)
        else -> Color.Gray
    }
    Surface(
        color = color,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun InfoText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
    )
}

@Composable
fun ResolutionSection(data: Map<String, Any>) {
    val foto = data["fotoPenyelesaianUrl"] as? String ?: ""
    val catatan = data["catatanPenyelesaian"] as? String ?: "Tidak ada catatan."

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF43A047))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Hasil Penyelesaian", fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (foto.isNotEmpty()) {
                AsyncImage(
                    model = foto,
                    contentDescription = "Bukti Selesai",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            Text(text = catatan, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun CommentItem(comment: Map<String, Any>) {
    val nama = comment["namaPengirim"] as? String ?: "User"
    val role = comment["role"] as? String ?: "warga"
    val teks = comment["teks"] as? String ?: ""
    val fotoProfil = comment["fotoProfil"] as? String ?: ""
    val isPelapor = comment["isPelapor"] == true
    val waktuKomentar = formatWaktuSingkat(comment.waktu("createdAt"))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Avatar Section
        if (fotoProfil.isNotEmpty()) {
            AsyncImage(
                model = fotoProfil,
                contentDescription = "Foto Profil",
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = when (role) {
                    "petugas" -> MaterialTheme.colorScheme.primaryContainer
                    "pengawas" -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = nama, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = when (role) {
                        "petugas" -> MaterialTheme.colorScheme.primary
                        "pengawas" -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = if (isPelapor) "PELAPOR" else role.uppercase(),
                        modifier = Modifier.padding(horizontal = 4.dp),
                        fontSize = 10.sp,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Text(text = teks, style = MaterialTheme.typography.bodyMedium)
            if (waktuKomentar.isNotEmpty()) {
                Text(text = waktuKomentar, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

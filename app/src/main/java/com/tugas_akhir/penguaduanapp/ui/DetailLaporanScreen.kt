package com.tugas_akhir.penguaduanapp.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailLaporanScreen(navController: NavController, laporanId: String) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val storage = FirebaseStorage.getInstance()
    val currentUid = auth.currentUser?.uid ?: ""

    var laporan by remember { mutableStateOf<Map<String, Any>?>(null) }
    var userRole by remember { mutableStateOf("") }
    var userNama by remember { mutableStateOf("") }
    var currentUserProfilePic by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }

    // State untuk nama petugas yang ditugaskan
    var namaPetugasAssigned by remember { mutableStateOf("") }

    // State Form Penyelesaian
    var catatanPenyelesaian by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    // State Komentar
    var inputKomentarText by remember { mutableStateOf("") }
    var komentarList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri
    }

    // 1. Fetch Current User's Profile Picture & Info
    LaunchedEffect(currentUid) {
        if (currentUid.isNotEmpty()) {
            db.collection("users").document(currentUid).get()
                .addOnSuccessListener { doc ->
                    userRole = doc.getString("role") ?: "warga"
                    userNama = doc.getString("nama") ?: "User"
                    currentUserProfilePic = doc.getString("profilePicUrl") ?: ""
                }
                .addOnFailureListener { _ ->
                    // Optional: handle failure without crashing
                }
        }
    }

    // Listener Real-time untuk Data Laporan
    DisposableEffect(laporanId) {
        val docRef = db.collection("laporan").document(laporanId)
        val listener = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                isLoading = false
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                laporan = snapshot.data
            }
            isLoading = false
        }
        onDispose {
            listener.remove()
        }
    }

    // 2. Restore Real-time Komentar Listener
    LaunchedEffect(laporanId) {
        db.collection("laporan").document(laporanId)
            .collection("komentar")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshots, e ->
                if (e != null) return@addSnapshotListener
                if (snapshots != null) {
                    komentarList = snapshots.documents.map { it.data ?: emptyMap() }
                }
            }
    }

    // Ambil assignedPetugasId dan cari nama petugasnya
    val assignedPetugasId = laporan?.get("assignedPetugasId") as? String ?: ""
    LaunchedEffect(assignedPetugasId) {
        if (assignedPetugasId.isNotEmpty()) {
            db.collection("users").document(assignedPetugasId).get()
                .addOnSuccessListener { doc ->
                    namaPetugasAssigned = doc.getString("nama") ?: "Petugas"
                }
                .addOnFailureListener { _ ->
                    // Optional: handle failure silently
                }
        } else {
            namaPetugasAssigned = ""
        }
    }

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
                        onValueChange = { inputKomentarText = it },
                        placeholder = { Text("Tulis komentar...") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (inputKomentarText.isNotBlank()) {
                                // 3. Update Send Comment Logic with uidPengirim for security
                                val commentData = hashMapOf(
                                    "namaPengirim" to userNama,
                                    "role" to userRole,
                                    "teks" to inputKomentarText,
                                    "timestamp" to System.currentTimeMillis(),
                                    "fotoProfil" to currentUserProfilePic,
                                    "uidPengirim" to (FirebaseAuth.getInstance().currentUser?.uid ?: "")
                                )
                                db.collection("laporan").document(laporanId)
                                    .collection("komentar").add(commentData)
                                    .addOnFailureListener { _ ->
                                        Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                    }
                                inputKomentarText = ""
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
    ) { paddingValues ->
        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (laporan == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Laporan tidak ditemukan")
            }
        } else {
            val data = laporan!!
            val status = data["status"] as? String ?: "Menunggu"
            val imageUrl = data["imageUrl"] as? String ?: ""
            val judul = data["judul"] as? String ?: ""
            val deskripsi = data["deskripsi"] as? String ?: ""
            val isAnonim = data["isAnonim"] as? Boolean ?: false
            val namaPelapor = if (isAnonim) "Anonim" else (data["namaPelapor"] as? String ?: "Warga")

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
                        text = "Oleh: $namaPelapor",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        role = userRole,
                        status = status,
                        currentUid = currentUid,
                        assignedPetugasId = assignedPetugasId,
                        namaPetugasAssigned = namaPetugasAssigned,
                        catatanPenyelesaian = catatanPenyelesaian,
                        onCatatanChange = { catatanPenyelesaian = it },
                        selectedImageUri = selectedImageUri,
                        onPickImage = { imagePickerLauncher.launch("image/*") },
                        isUploading = isUploading,
                        onAction = { actionType ->
                            when (actionType) {
                                "AMBIL_TUGAS" -> {
                                    db.collection("laporan").document(laporanId)
                                        .update(
                                            "status", "Menunggu ACC Tugas",
                                            "assignedPetugasId", currentUid
                                        )
                                        .addOnFailureListener { _ ->
                                            Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                        }
                                }
                                "APPROVE_ALOKASI" -> {
                                    db.collection("laporan").document(laporanId)
                                        .update(
                                            "status", "Diproses",
                                            "approvedPengawasId", currentUid
                                        )
                                        .addOnSuccessListener {
                                            Toast.makeText(context, "Berhasil disetujui!", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener { _ ->
                                            Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                        }
                                }
                                "KIRIM_BUKTI" -> {
                                    if (selectedImageUri == null || catatanPenyelesaian.isBlank()) {
                                        Toast.makeText(context, "Lengkapi foto dan catatan!", Toast.LENGTH_SHORT).show()
                                        return@WorkflowActionSection
                                    }
                                    isUploading = true
                                    val ref = storage.reference.child("penyelesaian/${UUID.randomUUID()}.jpg")
                                    ref.putFile(selectedImageUri!!)
                                        .addOnSuccessListener {
                                            ref.downloadUrl.addOnSuccessListener { downloadUrl ->
                                                db.collection("laporan").document(laporanId)
                                                    .update(
                                                        "status", "Menunggu Verifikasi",
                                                        "fotoPenyelesaianUrl", downloadUrl.toString(),
                                                        "catatanPenyelesaian", catatanPenyelesaian
                                                    ).addOnSuccessListener {
                                                        isUploading = false
                                                        Toast.makeText(context, "Bukti terkirim!", Toast.LENGTH_SHORT).show()
                                                    }
                                                    .addOnFailureListener { _ ->
                                                        isUploading = false
                                                        Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                                    }
                                            }
                                        }
                                        .addOnFailureListener { _ ->
                                            isUploading = false
                                            Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                        }
                                }
                                "TOLAK_PENYELESAIAN" -> {
                                    db.collection("laporan").document(laporanId)
                                        .update("status", "Diproses")
                                        .addOnSuccessListener {
                                            Toast.makeText(context, "Laporan ditolak. Dikembalikan ke petugas untuk diperbaiki.", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener { _ ->
                                            Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                        }
                                }
                                "FINALIZE" -> {
                                    db.collection("laporan").document(laporanId)
                                        .update("status", "Selesai")
                                        .addOnSuccessListener {
                                            Toast.makeText(context, "Berhasil disetujui!", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener { _ ->
                                            Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
                                        }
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

                // 4. Update Comment UI Layout (With Avatars)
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
fun WorkflowActionSection(
    role: String,
    status: String,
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

            if (status == "Menunggu ACC Tugas" && namaPetugasAssigned.isNotEmpty()) {
                InfoText("Menunggu persetujuan Pengawas untuk penugasan: $namaPetugasAssigned")
                Spacer(modifier = Modifier.height(8.dp))
            } else if ((status == "Diproses" || status == "Menunggu Verifikasi") && namaPetugasAssigned.isNotEmpty()) {
                InfoText("Ditangani oleh: $namaPetugasAssigned")
                Spacer(modifier = Modifier.height(8.dp))
            }

            when (role) {
                "petugas" -> {
                    when (status) {
                        "Menunggu" -> {
                            Button(onClick = { onAction("AMBIL_TUGAS") }, modifier = Modifier.fillMaxWidth()) {
                                Text("Ambil Tugas Ini")
                            }
                        }
                        "Menunggu ACC Tugas" -> InfoText("Menunggu persetujuan Pengawas untuk mulai bekerja.")
                        "Diproses" -> {
                            if (assignedPetugasId == currentUid) {
                                OutlinedTextField(
                                    value = catatanPenyelesaian,
                                    onValueChange = onCatatanChange,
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
                            } else {
                                InfoText("Petugas lain sedang mengerjakan laporan ini.")
                            }
                        }
                        "Menunggu Verifikasi" -> InfoText("Pekerjaan Anda sedang diverifikasi oleh Pengawas.")
                        "Selesai" -> InfoText("Laporan telah selesai ditangani.")
                    }
                }
                "pengawas" -> {
                    when (status) {
                        "Menunggu ACC Tugas" -> {
                            Button(onClick = { onAction("APPROVE_ALOKASI") }, modifier = Modifier.fillMaxWidth()) {
                                Text("Setujui Penugasan Petugas")
                            }
                        }
                        "Menunggu Verifikasi" -> {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { onAction("TOLAK_PENYELESAIAN") },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text("Tolak & Kembalikan ke Petugas")
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(onClick = { onAction("FINALIZE") }, modifier = Modifier.fillMaxWidth()) {
                                    Text("Setujui & Selesaikan Laporan")
                                }
                            }
                        }
                        "Menunggu" -> InfoText("Menunggu Petugas mengambil laporan ini.")
                        "Diproses" -> InfoText("Laporan sedang dalam pengerjaan oleh Petugas.")
                        "Selesai" -> InfoText("Laporan sudah ditutup dan selesai.")
                    }
                }
                else -> { // Warga
                    val message = when (status) {
                        "Menunggu" -> "Laporan Anda telah diterima dan menunggu antrean."
                        "Menunggu ACC Tugas" -> "Laporan sedang diproses alokasi petugas."
                        "Diproses" -> "Laporan Anda sedang dikerjakan di lapangan."
                        "Menunggu Verifikasi" -> "Pekerjaan petugas sedang diperiksa pengawas."
                        "Selesai" -> "Laporan Anda telah selesai ditangani. Terima kasih!"
                        else -> "Status: $status"
                    }
                    InfoText(message)
                }
            }
        }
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
                        text = role.uppercase(),
                        modifier = Modifier.padding(horizontal = 4.dp),
                        fontSize = 10.sp,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Text(text = teks, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

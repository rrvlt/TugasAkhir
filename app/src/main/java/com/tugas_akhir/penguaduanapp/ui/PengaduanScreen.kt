package com.tugas_akhir.penguaduanapp.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import com.tugas_akhir.penguaduanapp.util.Akses
import com.tugas_akhir.penguaduanapp.util.pesanError
import com.tugas_akhir.penguaduanapp.util.rememberAkses
import android.content.Context
import android.provider.OpenableColumns
import com.tugas_akhir.penguaduanapp.ui.theme.PenguaduanAppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PengaduanScreen(navController: NavController) {
    val context = LocalContext.current
    var judul by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isAnonim by remember { mutableStateOf(false) }
    val akses = rememberAkses()

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        // Storage Rules menolak file > 5 MB; cek lebih dulu agar pesannya jelas.
        if (uri != null && ukuranFile(context, uri) >= BATAS_FOTO) {
            Toast.makeText(context, "Ukuran foto maksimal 5 MB.", Toast.LENGTH_SHORT).show()
        } else {
            imageUri = uri
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Buat Laporan", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { paddingValues ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.Start
            ) {
                // Header
                Text(
                    text = "Buat Laporan Baru",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = (-0.5).sp
                    )
                )
                
                Text(
                    text = "Sampaikan keluhan Anda di bawah ini agar segera kami proses.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                if (akses != null && !akses.bisaTulis) {
                    Spacer(modifier = Modifier.height(16.dp))
                    StatusAkunCard(akses)
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Title Field
                Text(
                    text = "Judul Laporan",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = judul,
                    onValueChange = { judul = it },
                    placeholder = { Text("Contoh: Jalan Rusak di Desa...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Description Field
                Text(
                    text = "Deskripsi Kejadian",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                OutlinedTextField(
                    value = deskripsi,
                    onValueChange = { deskripsi = it },
                    placeholder = { Text("Ceritakan detail kejadian secara lengkap...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    minLines = 4,
                    maxLines = 6
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Photo Upload Button
                OutlinedButton(
                    onClick = { launcher.launch("image/*") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddAPhoto,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (imageUri == null) "Unggah Foto Bukti" else "Ganti Foto Bukti",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (imageUri != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    ) {
                        AsyncImage(
                            model = imageUri,
                            contentDescription = "Preview Gambar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Anonymous Checkbox
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = isAnonim,
                        onCheckedChange = { isAnonim = it },
                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = "Kirim laporan secara anonim (Identitas disembunyikan)",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Submit Button
                Button(
                    onClick = {
                        val a = akses
                        if (a == null || !a.bisaTulis) {
                            Toast.makeText(context, "Akun Anda belum dapat membuat laporan.", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (judul.isBlank() || deskripsi.isBlank()) {
                            Toast.makeText(context, "Judul dan Deskripsi wajib diisi!", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@Button
                        isLoading = true
                        val db = FirebaseFirestore.getInstance()

                        fun selesai(pesan: String) {
                            isLoading = false
                            Toast.makeText(context, pesan, Toast.LENGTH_LONG).show()
                            navController.popBackStack()
                        }

                        db.collection("users").document(uid).get()
                            .addOnSuccessListener { profil ->
                                // Laporan anonim tidak menyimpan nama asli. rw/rt dari claims (divalidasi rules).
                                val ref = db.collection("laporan").document()
                                val laporanData = hashMapOf(
                                    "judul" to judul.trim(),
                                    "deskripsi" to deskripsi.trim(),
                                    "pelaporId" to uid,
                                    "status" to "Menunggu",
                                    "timestamp" to System.currentTimeMillis(),
                                    "isAnonim" to isAnonim,
                                    "namaPelapor" to if (isAnonim) "Anonim" else (profil.getString("nama") ?: ""),
                                    "imageUrl" to "",
                                    "rw" to a.rw,
                                    "rt" to a.rt
                                )
                                ref.set(laporanData)
                                    .addOnSuccessListener {
                                        val uri = imageUri
                                        if (uri == null) {
                                            selesai("Laporan terkirim (Tanpa Foto)!")
                                            return@addOnSuccessListener
                                        }
                                        // Foto disimpan per laporan, path tanpa UID pelapor.
                                        val fotoRef = FirebaseStorage.getInstance().reference.child("laporan/${ref.id}/foto.jpg")
                                        val meta = StorageMetadata.Builder()
                                            .setContentType(context.contentResolver.getType(uri) ?: "image/jpeg")
                                            .build()
                                        fotoRef.putFile(uri, meta)
                                            .continueWithTask { task ->
                                                if (!task.isSuccessful) throw task.exception!!
                                                fotoRef.downloadUrl
                                            }
                                            .addOnSuccessListener { url ->
                                                ref.update("imageUrl", url.toString())
                                                    .addOnSuccessListener { selesai("Laporan terkirim!") }
                                                    .addOnFailureListener { e ->
                                                        selesai("Laporan terkirim, tetapi foto gagal disimpan. ${pesanError(e)}")
                                                    }
                                            }
                                            .addOnFailureListener { e ->
                                                selesai("Laporan terkirim tanpa foto. ${pesanError(e)}")
                                            }
                                    }
                                    .addOnFailureListener { e ->
                                        isLoading = false
                                        Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                                    }
                            }
                            .addOnFailureListener { e ->
                                isLoading = false
                                Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                            }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    enabled = !isLoading && akses?.bisaTulis == true,
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
                ) {
                    Text(
                        text = if (isLoading) "Mengirim..." else "Kirim Laporan",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

const val BATAS_FOTO = 5L * 1024 * 1024

/** Ukuran file dari URI galeri (byte); 0 bila tidak diketahui. */
fun ukuranFile(context: Context, uri: Uri): Long =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else 0L
    } ?: 0L

/** Info status akun untuk warga yang belum diverifikasi / ditolak / nonaktif. */
@Composable
fun StatusAkunCard(akses: Akses) {
    val pesan = when {
        !akses.aktif -> "Akun Anda dinonaktifkan. Hubungi kantor kelurahan."
        !akses.siap -> "Akun Anda sedang disiapkan. Coba buka ulang aplikasi beberapa saat lagi."
        akses.statusAkun == "ditolak" -> "Pendaftaran akun Anda ditolak Ketua RW ${akses.rw ?: ""}. Hubungi Ketua RW Anda."
        else -> "Akun Anda menunggu verifikasi Ketua RW ${akses.rw ?: ""}. Laporan dapat dibuat setelah akun diaktifkan."
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Text(
            text = pesan,
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PengaduanScreenPreview() {
    PenguaduanAppTheme {
        PengaduanScreen(navController = rememberNavController())
    }
}

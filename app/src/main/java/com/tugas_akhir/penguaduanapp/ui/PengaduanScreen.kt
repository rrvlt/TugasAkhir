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
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.tugas_akhir.penguaduanapp.ui.theme.PenguaduanAppTheme
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PengaduanScreen(navController: NavController) {
    val context = LocalContext.current
    var judul by remember { mutableStateOf("") }
    var deskripsi by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isAnonim by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        imageUri = uri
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
                    onClick =  {
                        try {
                            // 1. Validasi Kosong
                            if (judul.isBlank() || deskripsi.isBlank()) {
                                Toast.makeText(context, "Judul dan Deskripsi wajib diisi!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            isLoading = true
                            val uid = FirebaseAuth.getInstance().currentUser?.uid
                            if (uid == null) {
                                isLoading = false
                                Toast.makeText(context, "Error: User belum login!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            // 2. Ambil Nama Pelapor
                            FirebaseFirestore.getInstance().collection("users").document(uid).get()
                                .addOnSuccessListener { document ->
                                    try {
                                        val namaPelapor = document.getString("nama") ?: "Warga"

                                        val laporanData = hashMapOf(
                                            "judul" to judul,
                                            "deskripsi" to deskripsi,
                                            "pelaporId" to uid,
                                            "status" to "Menunggu",
                                            "timestamp" to System.currentTimeMillis(),
                                            "isAnonim" to isAnonim,
                                            "namaPelapor" to namaPelapor,
                                            "imageUrl" to ""
                                        )

                                        val uriAman = imageUri

                                        if (uriAman != null) {
                                            // JALUR DENGAN FOTO
                                            val storageRef = FirebaseStorage.getInstance().getReference("laporan_fotos/${java.util.UUID.randomUUID()}.jpg")
                                            storageRef.putFile(uriAman)
                                                .addOnSuccessListener { taskSnapshot ->
                                                    taskSnapshot.storage.downloadUrl.addOnSuccessListener { uri ->
                                                        laporanData["imageUrl"] = uri.toString()
                                                        FirebaseFirestore.getInstance().collection("laporan").add(laporanData)
                                                            .addOnSuccessListener {
                                                                isLoading = false
                                                                Toast.makeText(context, "Laporan terkirim!", Toast.LENGTH_SHORT).show()
                                                                navController.popBackStack()
                                                            }
                                                    }.addOnFailureListener { _ ->
                                                        isLoading = false
                                                        Toast.makeText(context, "Gagal mengirim laporan: Periksa koneksi internet Anda.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                                .addOnFailureListener { _ ->
                                                    isLoading = false
                                                    Toast.makeText(context, "Gagal mengirim laporan: Periksa koneksi internet Anda.", Toast.LENGTH_SHORT).show()
                                                }
                                        } else {
                                            // JALUR TANPA FOTO
                                            FirebaseFirestore.getInstance().collection("laporan").add(laporanData)
                                                .addOnSuccessListener {
                                                    isLoading = false
                                                    Toast.makeText(context, "Laporan terkirim (Tanpa Foto)!", Toast.LENGTH_SHORT).show()
                                                    navController.popBackStack()
                                                }
                                                .addOnFailureListener { _ ->
                                                    isLoading = false
                                                    Toast.makeText(context, "Gagal mengirim laporan: Periksa koneksi internet Anda.", Toast.LENGTH_SHORT).show()
                                                }
                                        }
                                    } catch (e: Exception) {
                                        isLoading = false
                                        Toast.makeText(context, "Error Internal: ${e.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                                .addOnFailureListener { _ ->
                                    isLoading = false
                                    Toast.makeText(context, "Gagal mengirim laporan: Periksa koneksi internet Anda.", Toast.LENGTH_SHORT).show()
                                }
                        } catch (e: Exception) {
                            isLoading = false
                            Toast.makeText(context, "Error Sistem: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    enabled = !isLoading,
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

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PengaduanScreenPreview() {
    PenguaduanAppTheme {
        PengaduanScreen(navController = rememberNavController())
    }
}

package com.tugas_akhir.penguaduanapp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.tugas_akhir.penguaduanapp.util.pesanError
import com.tugas_akhir.penguaduanapp.util.queryLaporan
import com.tugas_akhir.penguaduanapp.util.formatWaktu
import com.tugas_akhir.penguaduanapp.util.waktu
import com.tugas_akhir.penguaduanapp.util.dataPerkiraan
import com.tugas_akhir.penguaduanapp.util.rememberAkses
import com.google.firebase.firestore.Query

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaftarLaporanScreen(navController: NavController) {
    var laporanList by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    val akses = rememberAkses()
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    var pesanGagal by remember { mutableStateOf<String?>(null) }

    // Antrean sesuai peran: RT = laporan yang ditugaskan kepadanya, RW = laporan RW-nya, Lurah = semua.
    DisposableEffect(uid, akses) {
        val a = akses
        val reg = if (uid != null && a != null) {
            queryLaporan(FirebaseFirestore.getInstance(), uid, a)
                ?.orderBy("createdAt", Query.Direction.DESCENDING)
                ?.addSnapshotListener { snapshots, e ->
                    if (e != null) {
                        pesanGagal = pesanError(e)
                        isLoading = false
                        return@addSnapshotListener
                    }
                    if (snapshots != null) {
                        laporanList = snapshots.documents.map { doc ->
                            val data = doc.dataPerkiraan()?.toMutableMap() ?: mutableMapOf()
                            data["id"] = doc.id
                            data
                        }
                        pesanGagal = null
                    }
                    isLoading = false
                }
        } else null
        onDispose { reg?.remove() }
    }

    Scaffold { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (laporanList.isEmpty()) {
                Text(
                    text = pesanGagal ?: when {
                        akses?.isPetugas == true -> "Belum ada laporan yang ditugaskan kepada Anda"
                        akses?.isPengawas == true -> "Belum ada laporan di RW ${akses.rw}"
                        else -> "Belum ada laporan masuk"
                    },
                    modifier = Modifier.align(Alignment.Center),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                            Text(
                                text = "Laporan Masuk",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = (-0.5).sp
                                )
                            )
                            Text(
                                text = "Daftar pengaduan masyarakat yang perlu ditinjau.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    items(laporanList) { laporan ->
                        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                            LaporanOfficerCard(laporan = laporan) {
                                val idLaporan = laporan["id"] as? String
                                if (idLaporan != null) {
                                    navController.navigate("detail/$idLaporan")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LaporanOfficerCard(laporan: Map<String, Any>, onClick: () -> Unit) {
    val judul = laporan["judul"] as? String ?: "Tanpa Judul"
    val deskripsi = laporan["deskripsi"] as? String ?: ""
    val status = laporan["status"] as? String ?: "Menunggu"
    val imageUrl = laporan["imageUrl"] as? String ?: ""
    val isAnonim = laporan["isAnonim"] as? Boolean ?: false
    val namaPelapor = if (isAnonim) "Anonim" else (laporan["namaPelapor"] as? String ?: "Warga")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            if (imageUrl.isNotEmpty()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Foto Laporan",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentScale = ContentScale.Crop
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                // Header: Title and Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = judul,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    
                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        color = when (status) {
                            "Menunggu" -> Color(0xFFFFA000)
                            "Menunggu ACC Tugas" -> Color(0xFF29B6F6)
                            "Diproses" -> Color(0xFF1E88E5)
                            "Menunggu Verifikasi" -> Color(0xFF8E24AA)
                            "Selesai" -> Color(0xFF43A047)
                            else -> Color.Gray
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Reporter Info (Aesthetic & Subtle)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                ) {
                    Text(
                        text = "Pelapor: ",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    Text(
                        text = namaPelapor,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isAnonim) MaterialTheme.colorScheme.outline 
                                    else MaterialTheme.colorScheme.primary,
                            fontWeight = if (isAnonim) FontWeight.Medium else FontWeight.Bold
                        )
                    )
                    if (isAnonim) {
                        Text(
                            text = " (Identitas Tersembunyi)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            ),
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Dikirim ${formatWaktu(laporan.waktu("createdAt"))}",
                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.outline),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Text(
                    text = deskripsi,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

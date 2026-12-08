package com.tugas_akhir.penguaduanapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import com.tugas_akhir.penguaduanapp.util.pesanError
import com.tugas_akhir.penguaduanapp.util.queryLaporan
import com.tugas_akhir.penguaduanapp.util.formatWaktu
import com.tugas_akhir.penguaduanapp.util.waktu
import com.tugas_akhir.penguaduanapp.util.dataPerkiraan
import com.tugas_akhir.penguaduanapp.util.rememberLaporanSaya
import com.tugas_akhir.penguaduanapp.util.rememberAkses
import com.google.firebase.firestore.Query

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiwayatScreen(navController: NavController) {
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val uid = auth.currentUser?.uid

    var laporanStaf by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var isLoadingStaf by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val akses = rememberAkses()
    val userRole = akses?.role ?: "warga"

    // Warga: laporan miliknya lewat laporanPrivat (laporan tidak memuat pelaporId; warga tidak bisa query laporan).
    val laporanSaya = rememberLaporanSaya(if (akses?.isWarga == true) uid else null)
    LaunchedEffect(laporanSaya.error) {
        laporanSaya.error?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    // Staf: listener real-time pada laporan yang boleh dibaca perannya. Dilepas di onDispose.
    DisposableEffect(uid, akses) {
        val a = akses
        val reg = if (uid != null && a != null && a.isStaf) {
            queryLaporan(db, uid, a)
                ?.orderBy("createdAt", Query.Direction.DESCENDING)
                ?.addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        isLoadingStaf = false
                        Toast.makeText(context, pesanError(error), Toast.LENGTH_SHORT).show()
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        laporanStaf = snapshot.documents.mapNotNull { document ->
                            document.dataPerkiraan()?.toMutableMap()?.apply { put("id", document.id) }
                        }
                    }
                    isLoadingStaf = false
                }
        } else {
            if (uid == null) isLoadingStaf = false
            null
        }
        onDispose { reg?.remove() }
    }

    val isWarga = akses?.isWarga == true
    val laporanList = if (isWarga) laporanSaya.daftar ?: emptyList() else laporanStaf
    val isLoading = when {
        uid == null -> false
        akses == null -> true
        isWarga -> laporanSaya.daftar == null
        else -> isLoadingStaf
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = if (userRole == "warga") "Riwayat Laporan" else "Manajemen Laporan",
                        fontWeight = FontWeight.Bold 
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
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
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (userRole == "warga") "Anda belum mengirim laporan." else "Antrean laporan kosong.",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
                            Text(
                                text = if (userRole == "warga") "Laporan Saya" else "Antrean Sistem",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = (-0.5).sp
                                )
                            )
                            Text(
                                text = if (userRole == "warga") "Pantau status laporan Anda secara real-time."
                                       else "Daftar laporan masuk yang perlu dipantau.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    items(laporanList, key = { it["id"] as String }) { laporan ->
                        Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                            LaporanCard(
                                laporan = laporan,
                                onClick = {
                                    val idLaporan = laporan["id"] as? String
                                    if (idLaporan != null) {
                                        navController.navigate("detail/$idLaporan")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LaporanCard(laporan: Map<String, Any>, onClick: () -> Unit) {
    val isAnonim = laporan["isAnonim"] as? Boolean ?: false
    val namaPelapor = laporan["namaPelapor"] as? String ?: "Warga"
    val imageUrl = laporan["imageUrl"] as? String ?: ""
    val judul = laporan["judul"] as? String ?: "Tanpa Judul"
    val deskripsi = laporan["deskripsi"] as? String ?: ""
    val status = laporan["status"] as? String ?: "Menunggu"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            if (imageUrl.isNotEmpty()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = judul,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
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
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = status,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                
                Text(
                    text = if (isAnonim) "Pelapor: Anonim" else "Pelapor: $namaPelapor",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isAnonim) MaterialTheme.colorScheme.outline 
                                else MaterialTheme.colorScheme.primary,
                        fontStyle = if (isAnonim) FontStyle.Italic else FontStyle.Normal,
                        fontWeight = if (isAnonim) FontWeight.Medium else FontWeight.Bold
                    ),
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = "Dikirim ${formatWaktu(laporan.waktu("createdAt"))}",
                    style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.outline),
                    modifier = Modifier.padding(top = 2.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                
                Text(
                    text = deskripsi,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 22.sp
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

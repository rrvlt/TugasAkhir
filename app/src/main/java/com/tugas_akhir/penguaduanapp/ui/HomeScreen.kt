package com.tugas_akhir.penguaduanapp.ui

import android.util.Log
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.PropertyName
import com.google.firebase.Timestamp
import com.tugas_akhir.penguaduanapp.util.queryLaporan
import com.tugas_akhir.penguaduanapp.util.rememberLaporanSaya
import com.tugas_akhir.penguaduanapp.util.rememberAkses
import java.text.SimpleDateFormat
import java.util.*

data class Notifikasi(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val laporanId: String = "",
    @get:PropertyName("isRead") @set:PropertyName("isRead") var isRead: Boolean = false,
    val timestamp: Timestamp? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(rootNavController: NavController) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    val db = FirebaseFirestore.getInstance()
    var nama by remember { mutableStateOf("...") }
    val akses = rememberAkses()
    var notifikasiList by remember { mutableStateOf<List<Notifikasi>>(emptyList()) }
    var totalLaporan by remember { mutableIntStateOf(0) }
    var laporanSelesai by remember { mutableIntStateOf(0) }
    var showSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    val unreadCount = notifikasiList.count { !it.isRead }

    LaunchedEffect(uid) {
        if (uid != null) {
            db.collection("users").document(uid).get()
                .addOnSuccessListener { document ->
                    nama = document.getString("nama") ?: "Warga"
                }
                .addOnFailureListener { e -> Log.w("Home", "Gagal memuat profil", e) }
        }
    }

    // Statistik warga: hanya laporannya sendiri (lewat laporanPrivat, karena laporan tidak memuat pelaporId).
    val laporanSaya = rememberLaporanSaya(if (akses?.isWarga == true) uid else null)
    LaunchedEffect(laporanSaya.daftar, akses) {
        val daftar = laporanSaya.daftar
        if (akses?.isWarga == true && daftar != null) {
            totalLaporan = daftar.size
            laporanSelesai = daftar.count { it["status"] == "Selesai" }
        }
    }

    // Statistik staf real-time, hanya dari laporan yang boleh dibaca peran ini (lihat queryLaporan).
    DisposableEffect(uid, akses) {
        val a = akses
        val reg = if (uid != null && a != null && a.siap && a.isStaf) {
            queryLaporan(db, uid, a)?.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("Home", "Statistik tidak dapat dimuat", error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    totalLaporan = snapshot.size()
                    laporanSelesai = snapshot.documents.count { it.getString("status") == "Selesai" }
                }
            }
        } else null
        onDispose { reg?.remove() }
    }

    // Notifikasi real-time
    DisposableEffect(uid) {
        val reg = if (uid != null) {
            db.collection("users").document(uid).collection("notifikasi")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(20)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e("Notif", "Listen failed.", error)
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        notifikasiList = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(Notifikasi::class.java)?.copy(id = doc.id)
                        }
                    }
                }
        } else null
        onDispose { reg?.remove() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "LaporPak!",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black)
                    )
                },
                actions = {
                    IconButton(onClick = { showSheet = true }) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge {
                                        Text(unreadCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifikasi",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { paddingValues ->
        // Root container with scrolling and explicit Scaffold padding application
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues) // Respect Scaffold topBar/bottomBar padding
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp) // Extra bottom padding for scroll comfort
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            // Greeting Section
            Text(
                text = "Halo,",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Text(
                text = "$nama 👋",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = (-1).sp
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Welcome Banner (Card)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "Selamat Datang di LaporPak!",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            letterSpacing = (-0.5).sp
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Suaramu adalah awal dari perubahan. Sampaikan aspirasi dan keluhanmu dengan mudah and cepat melalui aplikasi ini.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            lineHeight = 22.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // "Layanan Kami" Section Title
            Text(
                text = "Layanan Kami",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Responsive Info Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InfoCard(
                    title = "Cepat",
                    desc = "Respon Kilat",
                    modifier = Modifier.weight(1f),
                    containerColor = Color(0xFFD1D9FF)
                )
                InfoCard(
                    title = "Transparan",
                    desc = "Pantau Terus",
                    modifier = Modifier.weight(1f),
                    containerColor = Color(0xFFFFD1F0)
                )
            }

            if (akses?.isStaf == true) {
                Spacer(modifier = Modifier.height(16.dp))

                // Statistics Section Title
                Text(
                    text = "Informasi Laporan",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Dashboard Statistics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StatCard(
                        title = "Total Laporan",
                        count = totalLaporan,
                        icon = Icons.Default.Description,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Laporan Selesai",
                        count = laporanSelesai,
                        icon = Icons.Default.CheckCircle,
                        containerColor = Color(0xFFE8F5E9), // Light Green
                        contentColor = Color(0xFF2E7D32), // Dark Green
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 32.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Riwayat Notifikasi",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    if (notifikasiList.isNotEmpty()) {
                        TextButton(onClick = {
                            if (uid != null) {
                                val batch = db.batch()
                                val collectionRef = db.collection("users").document(uid).collection("notifikasi")
                                
                                notifikasiList.forEach { notif ->
                                    if (notif.id.isNotEmpty()) {
                                        val docRef = collectionRef.document(notif.id)
                                        batch.delete(docRef)
                                    }
                                }
                                
                                batch.commit()
                                    .addOnSuccessListener { Log.d("Notif", "Batch delete success") }
                                    .addOnFailureListener { _ -> 
                                        // Ignore or Toast. Context not easily available here, but we can do a fallback
                                    }
                            }
                        }) {
                            Text("Hapus Semua", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                if (notifikasiList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Belum ada notifikasi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(notifikasiList) { notif ->
                            NotificationItem(
                                notif = notif,
                                onClick = {
                                    if (uid != null && !notif.isRead) {
                                        FirebaseFirestore.getInstance()
                                            .collection("users")
                                            .document(uid)
                                            .collection("notifikasi")
                                            .document(notif.id)
                                            .update("isRead", true)
                                            .addOnFailureListener { _ -> }
                                    }
                                    if (notif.laporanId.isNotEmpty()) {
                                        rootNavController.navigate("detail/${notif.laporanId}")
                                        showSheet = false
                                    }
                                },
                                onDelete = {
                                    if (uid != null) {
                                        FirebaseFirestore.getInstance()
                                            .collection("users")
                                            .document(uid)
                                            .collection("notifikasi")
                                            .document(notif.id)
                                            .delete()
                                            .addOnSuccessListener { Log.d("Notif", "Notification deleted successfully") }
                                            .addOnFailureListener { _ -> }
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
fun StatCard(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier
) {
    Card(
        modifier = modifier.height(110.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.8f),
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = contentColor.copy(alpha = 0.7f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun NotificationItem(notif: Notifikasi, onClick: () -> Unit, onDelete: () -> Unit) {
    val backgroundColor = if (notif.isRead) Color.Transparent else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)
    val fontWeight = if (notif.isRead) FontWeight.Normal else FontWeight.Bold
    val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale("id", "ID"))
    val date = notif.timestamp?.toDate() ?: java.util.Date()
    val dateString = sdf.format(date)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .clickable { onClick() }
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Dot indicator for unread
            if (!notif.isRead) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .offset(y = 8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notif.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = fontWeight,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Text(
                    text = notif.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dateString,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            IconButton(
                onClick = { onDelete() },
                modifier = Modifier
                    .size(24.dp)
                    .align(Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Hapus Notifikasi",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun InfoCard(title: String, desc: String, modifier: Modifier, containerColor: Color) {
    Card(
        modifier = modifier
            .heightIn(min = 80.dp) // Minimum height for consistency
            .wrapContentHeight(), // Allows card to grow if content is long
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = title, 
                fontWeight = FontWeight.Bold, 
                style = MaterialTheme.typography.titleMedium,
                color = Color.Black
            )
            Text(
                text = desc, 
                style = MaterialTheme.typography.labelMedium,
                color = Color.DarkGray
            )
        }
    }
}

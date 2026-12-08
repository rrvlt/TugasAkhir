package com.tugas_akhir.penguaduanapp.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import com.google.firebase.storage.StorageMetadata
import com.tugas_akhir.penguaduanapp.util.Peran
import com.tugas_akhir.penguaduanapp.util.Wilayah
import com.tugas_akhir.penguaduanapp.util.pesanError
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilScreen(rootNavController: NavController) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val user = auth.currentUser
    val uid = user?.uid
    val db = FirebaseFirestore.getInstance()
    val storage = FirebaseStorage.getInstance()

    // Real-time User Data States
    var currentUserName by remember { mutableStateOf("") }
    var currentEmail by remember { mutableStateOf("") }
    var currentRole by remember { mutableStateOf("") }
    var currentRw by remember { mutableStateOf<String?>(null) }
    var currentRt by remember { mutableStateOf<String?>(null) }
    var currentStatusAkun by remember { mutableStateOf<String?>(null) }
    var currentUserPicUrl by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }

    // Upload States
    var isUploading by remember { mutableStateOf(false) }
    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }

    // Dialog States
    var showEditDialog by remember { mutableStateOf(false) }
    var newNameText by remember { mutableStateOf("") }
    var oldPasswordText by remember { mutableStateOf("") }
    var newPasswordText by remember { mutableStateOf("") }
    var confirmPasswordText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    // Password Visibility States
    var oldPassVisible by remember { mutableStateOf(false) }
    var newPassVisible by remember { mutableStateOf(false) }
    var confirmPassVisible by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && ukuranFile(context, uri) >= BATAS_FOTO) {
            Toast.makeText(context, "Ukuran foto maksimal 5 MB.", Toast.LENGTH_SHORT).show()
        } else {
            pickedImageUri = uri
        }
    }

    // 1. Fetch Data Real-time
    DisposableEffect(uid) {
        if (uid == null) {
            isLoading = false
            return@DisposableEffect onDispose {}
        }
        val listener = db.collection("users").document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    isLoading = false
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    currentUserName = snapshot.getString("nama") ?: ""
                    currentEmail = snapshot.getString("email") ?: ""
                    currentRole = snapshot.getString("role") ?: "warga"
                    currentRw = snapshot.getString("rw")
                    currentRt = snapshot.getString("rt")
                    currentStatusAkun = snapshot.getString("statusAkun")
                    currentUserPicUrl = snapshot.getString("profilePicUrl") ?: ""
                }
                isLoading = false
            }
        onDispose { listener.remove() }
    }

    // 2. Profile Picture Upload Logic
    LaunchedEffect(pickedImageUri) {
        if (pickedImageUri != null && uid != null) {
            isUploading = true
            val uri = pickedImageUri!!
            val storageRef = storage.reference.child("profile_pics/$uid.jpg")
            val meta = StorageMetadata.Builder()
                .setContentType(context.contentResolver.getType(uri) ?: "image/jpeg")
                .build()
            storageRef.putFile(uri, meta)
                .continueWithTask { task ->
                    if (!task.isSuccessful) throw task.exception!!
                    storageRef.downloadUrl
                }
                .addOnSuccessListener { url ->
                    db.collection("users").document(uid).update("profilePicUrl", url.toString())
                        .addOnSuccessListener {
                            isUploading = false
                            pickedImageUri = null
                            Toast.makeText(context, "Foto profil diperbarui!", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener { e ->
                            isUploading = false
                            pickedImageUri = null
                            Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                        }
                }
                .addOnFailureListener { e ->
                    isUploading = false
                    pickedImageUri = null
                    Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                }
        }
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Profil Saya",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Avatar Section
            Box(contentAlignment = Alignment.BottomEnd) {
                Surface(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 2.dp
                ) {
                    if (currentUserPicUrl.isNotEmpty()) {
                        AsyncImage(
                            model = currentUserPicUrl,
                            contentDescription = "Foto Profil",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    if (isUploading) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                SmallFloatingActionButton(
                    onClick = { imagePickerLauncher.launch("image/*") },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.offset(x = (-4).dp, y = (-4).dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Ganti Foto", modifier = Modifier.size(18.dp))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User Info
            Text(text = currentUserName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(text = currentEmail, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)

            Spacer(modifier = Modifier.height(12.dp))

            // Role Badge
            Surface(
                color = when (currentRole.lowercase()) {
                    "petugas" -> Color(0xFF1976D2)
                    "pengawas" -> Color(0xFF388E3C)
                    "admin" -> Color(0xFF6A1B9A)
                    else -> MaterialTheme.colorScheme.secondary
                },
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = currentRole.replaceFirstChar { it.uppercase() },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Wilayah dan status akun (diubah hanya oleh Ketua RW / Lurah)
            if (currentRw != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = Wilayah.label(currentRw, currentRt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (currentRole == Peran.WARGA && currentStatusAkun != null) {
                Text(
                    text = when (currentStatusAkun) {
                        "aktif" -> "Akun terverifikasi"
                        "ditolak" -> "Pendaftaran ditolak Ketua RW"
                        else -> "Menunggu verifikasi Ketua RW"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (currentStatusAkun == "aktif") Color(0xFF388E3C) else MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Actions Cards
            ProfileCard(
                title = "Sunting Profil",
                icon = Icons.Default.Edit,
                onClick = {
                    newNameText = currentUserName
                    oldPasswordText = ""
                    newPasswordText = ""
                    confirmPasswordText = ""
                    showEditDialog = true
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            ProfileCard(
                title = "Keluar",
                icon = Icons.AutoMirrored.Filled.Logout,
                color = MaterialTheme.colorScheme.error,
                onClick = {
                    auth.signOut()
                    rootNavController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                    }
                    Toast.makeText(context, "Berhasil keluar", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    // --- EDIT DIALOG ---
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSaving) showEditDialog = false },
            title = { Text("Sunting Profil", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = newNameText,
                        onValueChange = { newNameText = it },
                        label = { Text("Nama Pengguna Baru") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        "Ubah Kata Sandi (Opsional)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PasswordTextField(
                        value = oldPasswordText,
                        onValueChange = { oldPasswordText = it },
                        label = "Kata Sandi Lama",
                        visible = oldPassVisible,
                        onToggle = { oldPassVisible = !oldPassVisible }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PasswordTextField(
                        value = newPasswordText,
                        onValueChange = { newPasswordText = it },
                        label = "Kata Sandi Baru",
                        visible = newPassVisible,
                        onToggle = { newPassVisible = !newPassVisible }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    PasswordTextField(
                        value = confirmPasswordText,
                        onValueChange = { confirmPasswordText = it },
                        label = "Konfirmasi Kata Sandi Baru",
                        visible = confirmPassVisible,
                        onToggle = { confirmPassVisible = !confirmPassVisible }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newNameText.isBlank()) {
                            Toast.makeText(context, "Nama tidak boleh kosong", Toast.LENGTH_SHORT).show()
                            return@Button
                        }

                        isSaving = true
                        val currentUser = auth.currentUser

                        if (newPasswordText.isNotEmpty() || oldPasswordText.isNotEmpty() || confirmPasswordText.isNotEmpty()) {
                            // Scenario B: Update Password + Nama
                            if (oldPasswordText.isEmpty() || newPasswordText.isEmpty() || confirmPasswordText.isEmpty()) {
                                Toast.makeText(context, "Lengkapi semua kolom sandi", Toast.LENGTH_SHORT).show()
                                isSaving = false
                                return@Button
                            }
                            if (newPasswordText != confirmPasswordText) {
                                Toast.makeText(context, "Konfirmasi sandi tidak cocok", Toast.LENGTH_SHORT).show()
                                isSaving = false
                                return@Button
                            }

                            val credential = EmailAuthProvider.getCredential(currentEmail, oldPasswordText)
                            currentUser?.reauthenticate(credential)?.addOnSuccessListener {
                                currentUser.updatePassword(newPasswordText).addOnSuccessListener {
                                    // Password updated, now update name in Firestore
                                    db.collection("users").document(uid!!).update("nama", newNameText)
                                        .addOnSuccessListener {
                                            isSaving = false
                                            showEditDialog = false
                                            Toast.makeText(context, "Profil & Sandi diperbarui!", Toast.LENGTH_SHORT).show()
                                        }
                                        .addOnFailureListener { e ->
                                            isSaving = false
                                            Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                                        }
                                }.addOnFailureListener { e ->
                                    isSaving = false
                                    Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                                }
                            }?.addOnFailureListener { e ->
                                isSaving = false
                                Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            // Scenario A: Only update name
                            db.collection("users").document(uid!!).update("nama", newNameText)
                                .addOnSuccessListener {
                                    isSaving = false
                                    showEditDialog = false
                                    Toast.makeText(context, "Nama berhasil diperbarui!", Toast.LENGTH_SHORT).show()
                                }
                                .addOnFailureListener { e ->
                                    isSaving = false
                                    Toast.makeText(context, pesanError(e), Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    enabled = !isSaving
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Simpan")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }, enabled = !isSaving) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
fun ProfileCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color)
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.LightGray)
        }
    }
}

@Composable
fun PasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggle: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = null
                )
            }
        }
    )
}

package com.tugas_akhir.penguaduanapp.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.tugas_akhir.penguaduanapp.ui.theme.PenguaduanAppTheme
import com.tugas_akhir.penguaduanapp.util.Peran
import com.tugas_akhir.penguaduanapp.util.Wilayah
import com.tugas_akhir.penguaduanapp.util.pesanError
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Composable
fun RegisterScreen(navController: NavController) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var rw by remember { mutableStateOf<String?>(null) }
    var rt by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Title
            Text(
                text = "Daftar Akun",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = (-1).sp
                )
            )

            // Subtitle
            Text(
                text = "Lengkapi data untuk mulai melapor",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Name Field
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama Lengkap") },
                placeholder = { Text("John Doe") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Name Icon"
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Email Field
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                placeholder = { Text("example@mail.com") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = "Email Icon"
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Password Field
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock Icon"
                    )
                },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Wilayah tempat tinggal (Kelurahan Bukit Duri): pilih RW dulu, lalu RT di RW itu.
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PilihNomor(
                    label = "RW", nilai = rw, pilihan = Wilayah.NOMOR_RW,
                    onPilih = { if (it != rw) { rw = it; rt = null } },
                    modifier = Modifier.weight(1f)
                )
                PilihNomor(
                    label = "RT", nilai = rt, pilihan = Wilayah.NOMOR_RT,
                    onPilih = { rt = it }, enabled = rw != null,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Akun akan diverifikasi oleh Ketua RW Anda sebelum dapat membuat laporan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Register Button
            Button(
                onClick = {
                    if (name.isBlank() || email.isBlank() || password.isEmpty() || rw == null || rt == null) {
                        Toast.makeText(context, "Harap isi semua field, termasuk RW dan RT", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isLoading = true
                    val auth = FirebaseAuth.getInstance()
                    auth.createUserWithEmailAndPassword(email.trim(), password)
                        .addOnSuccessListener { result ->
                            val user = result.user ?: return@addOnSuccessListener
                            // Pendaftaran mandiri selalu warga dan menunggu verifikasi Ketua RW (ditegakkan rules).
                            val userData = hashMapOf(
                                "nama" to name.trim(),
                                "email" to email.trim(),
                                "role" to Peran.WARGA,
                                "rw" to rw,
                                "rt" to rt,
                                "statusAkun" to "menunggu",
                                "aktif" to true,
                                "createdAt" to FieldValue.serverTimestamp() // rules: == request.time
                            )
                            FirebaseFirestore.getInstance().collection("users").document(user.uid)
                                .set(userData)
                                .addOnSuccessListener {
                                    isLoading = false
                                    Toast.makeText(
                                        context,
                                        "Pendaftaran berhasil. Akun menunggu verifikasi Ketua RW $rw.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    navController.navigate("main") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                                .addOnFailureListener { e ->
                                    // Jangan tinggalkan akun Auth tanpa profil.
                                    user.delete()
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
                enabled = !isLoading
            ) {
                Text(
                    text = if (isLoading) "Memproses..." else "Daftar",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Login Link
            TextButton(onClick = { navController.navigate("login") }) {
                Text(
                    text = "Sudah punya akun? Masuk di sini",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun RegisterScreenPreview() {
    PenguaduanAppTheme {
        RegisterScreen(navController = rememberNavController())
    }
}

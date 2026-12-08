package com.tugas_akhir.penguaduanapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.tugas_akhir.penguaduanapp.ui.DetailLaporanScreen
import com.tugas_akhir.penguaduanapp.ui.LoginScreen
import com.tugas_akhir.penguaduanapp.ui.MainScreen
import com.tugas_akhir.penguaduanapp.ui.RegisterScreen
import com.tugas_akhir.penguaduanapp.ui.theme.PenguaduanAppTheme
import com.tugas_akhir.penguaduanapp.ui.PengaduanScreen
import com.tugas_akhir.penguaduanapp.ui.RiwayatScreen

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Log.d("FCM", "Notification permission granted")
        } else {
            Log.w("FCM", "Notification permission denied")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        askNotificationPermission()
        updateFcmToken()

        setContent {
            PenguaduanAppTheme {
                val navController = rememberNavController()
                val currentUser = FirebaseAuth.getInstance().currentUser
                
                // Handle Notification Click (Deep Link)
                LaunchedEffect(intent) {
                    val laporanId = intent.getStringExtra("laporanId")
                    if (!laporanId.isNullOrEmpty() && currentUser != null) {
                        navController.navigate("detail/$laporanId")
                    }
                }

                // Determine start destination based on session
                val startDestination = if (currentUser != null) "main" else "login"

                NavHost(navController = navController, startDestination = startDestination) {
                    composable("login") {
                        LoginScreen(navController = navController)
                    }

                    composable("register") {
                        RegisterScreen(navController = navController)
                    }
                    // Rute utama aplikasi dengan menu bawah
                    composable("main") {
                        MainScreen(rootNavController = navController)
                    }
                    // Rute halaman detail (meminta parameter ID)
                    composable("detail/{laporanId}") { backStackEntry ->
                        val id = backStackEntry.arguments?.getString("laporanId") ?: ""
                        DetailLaporanScreen(navController = navController, laporanId = id)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                // Permission is already granted
            } else {
                // Directly ask for the permission
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun updateFcmToken() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w("FCM", "Fetching FCM registration token failed", task.exception)
                return@addOnCompleteListener
            }

            val token = task.result
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                FirebaseFirestore.getInstance().collection("users").document(uid)
                    .update("fcmToken", token)
                    .addOnSuccessListener { Log.d("FCM", "Token updated in Firestore") }
            }
        }
    }
}
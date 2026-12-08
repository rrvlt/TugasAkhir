package com.tugas_akhir.penguaduanapp.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import android.util.Log

data class BottomNavItem(
    val title: String,
    val icon: ImageVector,
    val route: String
)

@Composable
fun MainScreen(rootNavController: NavController) {
    val bottomNavController = rememberNavController()
    val uid = FirebaseAuth.getInstance().currentUser?.uid
    var userRole by remember { mutableStateOf("warga") }

    LaunchedEffect(uid) {
        if (uid != null) {
            // Fetch user role
            FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener { document ->
                    userRole = document.getString("role") ?: "warga"
                    Log.d("MainScreen", "Role detected: $userRole")
                }
                .addOnFailureListener { _ ->
                    // Fallback handled, default is warga
                }

            // Update FCM Token
            FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val token = task.result
                    FirebaseFirestore.getInstance().collection("users").document(uid)
                        .update("fcmToken", token)
                        .addOnSuccessListener { Log.d("FCM", "Token updated in MainScreen") }
                        .addOnFailureListener { _ ->
                            // Ignore
                        }
                }
            }
        }
    }
    
    // Updated logic to include "pengawas" role
    val items = if (userRole == "petugas" || userRole == "pengawas") {
        listOf(
            BottomNavItem("Beranda", Icons.Default.Home, "home"),
            BottomNavItem("Daftar Laporan", Icons.AutoMirrored.Filled.List, "daftar_laporan"),
            BottomNavItem("Profil", Icons.Default.Person, "profil")
        )
    } else {
        listOf(
            BottomNavItem("Beranda", Icons.Default.Home, "home"),
            BottomNavItem("Lapor", Icons.Default.AddCircle, "lapor"),
            BottomNavItem("Riwayat", Icons.AutoMirrored.Filled.List, "riwayat"),
            BottomNavItem("Profil", Icons.Default.Person, "profil")
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                tonalElevation = 8.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                val navBackStackEntry by bottomNavController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination
                
                items.forEach { item ->
                    NavigationBarItem(
                        icon = { Icon(item.icon, contentDescription = item.title) },
                        label = { Text(item.title) },
                        selected = currentDestination?.hierarchy?.any { it.route == item.route } == true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        ),
                        onClick = {
                            bottomNavController.navigate(item.route) {
                                popUpTo(bottomNavController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = bottomNavController,
            startDestination = "home",
            modifier = Modifier.padding(paddingValues)
        ) {
            composable("home") {
                HomeScreen(rootNavController = rootNavController)
            }
            composable("lapor") {
                PengaduanScreen(navController = rootNavController)
            }
            composable("riwayat") {
                RiwayatScreen(navController = rootNavController)
            }
            composable("daftar_laporan") {
                DaftarLaporanScreen(navController = rootNavController)
            }
            composable("profil") {
                ProfilScreen(rootNavController = rootNavController)
            }
        }
    }
}

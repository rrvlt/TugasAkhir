package com.tugas_akhir.penguaduanapp

import android.app.Application
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage

/** Region Cloud Functions (sama dengan functions/index.js). */
const val REGION_FUNCTIONS = "asia-southeast2"

class PenguaduanApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Harus dipanggil sebelum instance Firebase dipakai di mana pun.
        if (BuildConfig.USE_EMULATOR) {
            val host = BuildConfig.EMULATOR_HOST
            FirebaseAuth.getInstance().useEmulator(host, 9099)
            FirebaseFirestore.getInstance().useEmulator(host, 8080)
            FirebaseStorage.getInstance().useEmulator(host, 9199)
            FirebaseFunctions.getInstance(REGION_FUNCTIONS).useEmulator(host, 5001)
            Log.i("SIPADU", "Memakai Firebase Emulator di $host")
        }
    }
}

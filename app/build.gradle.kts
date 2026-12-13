plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    id("com.google.gms.google-services") version "4.4.4"
}

android {
    namespace = "com.tugas_akhir.penguaduanapp"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.tugas_akhir.penguaduanapp"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        // Build debug memakai Firebase Emulator (tidak menyentuh project asli).
        // Matikan dengan: gradlew.bat assembleDebug -PuseEmulator=false
        // HP fisik: -PemulatorHost=<IP komputer> (default 10.0.2.2 = komputer dilihat dari emulator Android).
        debug {
            buildConfigField("boolean", "USE_EMULATOR", (project.findProperty("useEmulator") ?: "true").toString())
            buildConfigField("String", "EMULATOR_HOST", "\"${project.findProperty("emulatorHost") ?: "10.0.2.2"}\"")
        }
        release {
            buildConfigField("boolean", "USE_EMULATOR", "false")
            buildConfigField("String", "EMULATOR_HOST", "\"\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(platform("com.google.firebase:firebase-bom:33.0.0"))

    implementation("com.google.firebase:firebase-auth")      // Untuk fitur login/registrasi masyarakat
    implementation("com.google.firebase:firebase-database")  // Untuk menyimpan data form teks laporan
    implementation("com.google.firebase:firebase-storage")   // Untuk menyimpan file/foto bukti kejadian
    implementation("com.google.firebase:firebase-messaging") // Untuk notifikasi real-time FCM (kebaruan penelitian)
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-functions") // Callable createLaporan, kirimKomentar
    implementation("com.google.firebase:firebase-storage")
    implementation("io.coil-kt:coil-compose:2.6.0")
}
# Implementation Plan - Universal Error Handling

Implement a robust, universal network/offline error handling mechanism for all Firebase operations across the UI layer.

## Proposed Changes

We will identify all Firebase write/read operations (`FirebaseAuth`, `FirebaseFirestore`, `FirebaseStorage`) in the following files. We will ensure each operation has an `addOnFailureListener` block with a standardized user-friendly message and proper state recovery for loading indicators.

For real-time snapshot listeners (`addSnapshotListener`), we will add a standard error check `if (e != null)` that safely resets the loading state and returns early.

### Error Handling Standard
**For Tasks:**
```kotlin
.addOnFailureListener { e ->
    isLoading = false // (or isUploading/isSaving depending on the state variable)
    Toast.makeText(context, "Gagal memproses: Periksa koneksi internet atau server Anda.", Toast.LENGTH_SHORT).show()
}
```

**For Snapshot Listeners:**
```kotlin
.addSnapshotListener { snapshot, e ->
    if (e != null) {
        isLoading = false // if applicable
        return@addSnapshotListener
    }
    // ...
}
```

### Affected Files
1. #### [MODIFY] [LoginScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/LoginScreen.kt)
   - `signInWithEmailAndPassword`
   - `FirebaseFirestore.getInstance().collection("users").document(uid).get()`

2. #### [MODIFY] [RegisterScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/RegisterScreen.kt)
   - `createUserWithEmailAndPassword`
   - `FirebaseFirestore.getInstance().collection("users").document(uid).set(userData)`

3. #### [MODIFY] [PengaduanScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/PengaduanScreen.kt)
   - `.get()` for user data
   - `.putFile()` for photo upload
   - `downloadUrl` retrieval
   - `.add()` for laporan data (with and without photo)

4. #### [MODIFY] [ProfilScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/ProfilScreen.kt)
   - (Needs to be checked, assuming `get()`, `update()`, `putFile()`)

5. #### [MODIFY] [DetailLaporanScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/DetailLaporanScreen.kt)
   - `.get()` for user profile and assigned worker
   - `addSnapshotListener` for report data and comments
   - `.add()` for new comments
   - `.update()` for changing report status
   - `.putFile()` for completion photo

6. #### [MODIFY] [DaftarLaporanScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/DaftarLaporanScreen.kt)
   - `addSnapshotListener` for fetching reports

7. #### [MODIFY] [RiwayatScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/RiwayatScreen.kt)
   - `addSnapshotListener` for user's reports

8. #### [MODIFY] [HomeScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/HomeScreen.kt)
   - `addSnapshotListener` or `.get()` for recent reports/stats

9. #### [MODIFY] [MainScreen.kt](file:///C:/Users/Revolt/Documents/Projects_Android/PenguaduanApp/app/src/main/java/com/tugas_akhir/penguaduanapp/ui/MainScreen.kt)
   - `addSnapshotListener` or `.get()` for user role

## Verification Plan

### Manual Verification
- Review the code changes in the mentioned files to confirm the standardized `Toast.makeText` string is used everywhere a Firebase failure listener is invoked.
- Ensure that the state (like `isLoading`, `isUploading`, etc.) is correctly managed in each failure listener.
- Make sure that no UI styles or RBAC rules were changed.
- Build and run the app to check for compilation errors.

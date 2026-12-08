package `in`.cloudignite.placeverify

import android.app.Application
import android.content.Context
import android.util.Log
import `in`.cloudignite.placeverify.data.messaging.NotificationHelper
import `in`.cloudignite.placeverify.data.repository.RemoteConfigRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage

class PlaceVerifyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            return
        }
        // Keep Firebase initialization out of Application.onCreate() so MainActivity.onCreate()
        // always runs configureAppCheck(this, intent) before any Firebase operation.
        NotificationHelper.createNotificationChannels(this)
    }

    companion object {
        private const val TAG = "PlaceVerifyApp"

        @Volatile
        private var firebaseServicesInitialized = false

        fun initializeFirebaseServices(context: Context) {
            if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                return
            }
            if (firebaseServicesInitialized) return
            synchronized(this) {
                if (firebaseServicesInitialized) return
                val appContext = context.applicationContext
                try {
                    if (FirebaseApp.getApps(appContext).isEmpty()) {
                        FirebaseApp.initializeApp(appContext)
                    }
                    configureFirestoreAndEmulators(appContext)
                    RemoteConfigRepository().initAndFetchAsync()
                    firebaseServicesInitialized = true
                } catch (e: Exception) {
                    Log.w(TAG, "Firebase initialization warning: ${e.message}")
                }
            }
        }

        private fun configureFirestoreAndEmulators(context: Context) {
            val dbId = context.getString(R.string.firestore_database_id)
            val firestore = FirebaseFirestore.getInstance(dbId)

            if (BuildConfig.DEBUG && BuildConfig.USE_EMULATORS) {
                try {
                    firestore.useEmulator("10.0.2.2", 8085)
                    FirebaseAuth.getInstance().useEmulator("10.0.2.2", 9099)
                    FirebaseStorage.getInstance().useEmulator("10.0.2.2", 9199)
                    FirebaseFunctions.getInstance().useEmulator("10.0.2.2", 5001)
                } catch (e: Exception) {
                    Log.w(TAG, "Emulator binding already configured: ${e.message}")
                }
            }

            try {
                val settings = FirebaseFirestoreSettings.Builder(firestore.firestoreSettings)
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
                firestore.firestoreSettings = settings
            } catch (_: Exception) {
                // Firestore settings already locked after first access
            }
        }
    }
}

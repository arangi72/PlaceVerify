package `in`.cloudignite.placeverify.data.repository

import android.content.Context
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.OperationType
import `in`.cloudignite.placeverify.core.common.handleFirestoreError
import `in`.cloudignite.placeverify.data.model.UserProfileDto
import `in`.cloudignite.placeverify.domain.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.functions
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth get() = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> {
        val docRef = db.collection("users").document(uid)
        return docRef.snapshots()
            .map { snapshot -> UserProfileDto.fromSnapshot(snapshot) }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    suspend fun getUserProfile(uid: String = requireUserId()): Result<UserProfile?> {
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            Result.success(UserProfileDto.fromSnapshot(snap))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureUserProfileExists(
        displayName: String,
        email: String
    ): Result<UserProfile> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existing = UserProfileDto.fromSnapshot(existingSnap)
                if (existing != null) {
                    return Result.success(existing)
                }
            }
            val safeName = displayName.trim().take(100).ifEmpty { "Student" }
            val safeEmail = email.trim().take(254).ifEmpty { "student@placeverify.app" }
            val createPayload = mapOf(
                "displayName" to safeName,
                "email" to safeEmail,
                "notifyDeadlines" to true,
                "notifyNewOpportunities" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(createPayload).await()
            Result.success(
                UserProfile(
                    uid = uid,
                    displayName = safeName,
                    email = safeEmail,
                    notifyDeadlines = true,
                    notifyNewOpportunities = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        displayName: String,
        college: String?,
        branch: String?,
        cgpa: Double?,
        graduationYear: Int?
    ): AppResult<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            val existingSnap = docRef.get().await()
            val safeName = displayName.trim().take(100).ifEmpty { "Student" }
            val safeEmail = (auth.currentUser?.email ?: "student@placeverify.app").trim().take(254)
            val rawMap = mutableMapOf<String, Any?>(
                "displayName" to safeName,
                "college" to college?.trim()?.take(150)?.takeIf { it.isNotEmpty() },
                "branch" to branch?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "cgpa" to cgpa?.takeIf { it in 0.0..10.0 },
                "graduationYear" to graduationYear?.takeIf { it in 2000..2100 },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existingSnap.exists()) {
                rawMap["email"] = safeEmail
                rawMap["notifyDeadlines"] = true
                rawMap["notifyNewOpportunities"] = true
                rawMap["createdAt"] = FieldValue.serverTimestamp()
            }
            @Suppress("UNCHECKED_CAST")
            val cleanMap = rawMap.filterValues { it != null } as Map<String, Any>
            if (existingSnap.exists()) {
                docRef.update(cleanMap).await()
            } else {
                docRef.set(cleanMap).await()
            }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to update profile", e)
        }
    }

    suspend fun updateNotificationPreferences(
        notifyDeadlines: Boolean,
        notifyNewOpportunities: Boolean
    ): AppResult<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            docRef.set(
                mapOf(
                    "notifyDeadlines" to notifyDeadlines,
                    "notifyNewOpportunities" to notifyNewOpportunities,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            try {
                if (notifyNewOpportunities) {
                    Firebase.messaging.subscribeToTopic("new_opportunities").await()
                } else {
                    Firebase.messaging.unsubscribeFromTopic("new_opportunities").await()
                }
            } catch (_: Exception) {
                // Non-fatal in emulator/headless environments
            }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to update notification settings", e)
        }
    }

    suspend fun registerDeviceToken(token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val cleanToken = token.trim().take(128)
        if (cleanToken.isBlank()) return Result.success(Unit)
        val docRef = db.collection("users").document(uid).collection("devices").document(cleanToken)
        return try {
            docRef.set(
                mapOf(
                    "token" to cleanToken,
                    "platform" to "android",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun unregisterCurrentDeviceToken(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val token = try {
                Firebase.messaging.token.await().trim().take(128)
            } catch (_: Exception) {
                null
            }
            if (!token.isNullOrBlank()) {
                val docRef = db.collection("users").document(uid).collection("devices").document(token)
                try {
                    docRef.delete().await()
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, docRef.path)
                }
            }
            try {
                Firebase.messaging.unsubscribeFromTopic("new_opportunities").await()
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals("arpitrangi94@gmail.com", ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            val tokenResult = user.getIdToken(false).await()
            tokenResult.claims["admin"] == true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Deletes the user's account via the `deleteAccount` Cloud Function callable,
     * with direct Firestore cleanup fallback if Cloud Functions are not yet deployed.
     */
    suspend fun deleteAccountAndData(): AppResult<Unit> {
        val uid = requireUserId()
        return try {
            try {
                Firebase.functions
                    .getHttpsCallable("deleteAccount")
                    .call()
                    .await()
            } catch (_: Exception) {
                // Fallback client-side cleanup of user-owned subcollections & profile
                val savedSnap = db.collection("users").document(uid).collection("saved").get().await()
                for (doc in savedSnap.documents) {
                    doc.reference.delete().await()
                }
                val devicesSnap = db.collection("users").document(uid).collection("devices").get().await()
                for (doc in devicesSnap.documents) {
                    doc.reference.delete().await()
                }
                val pendingUploads = db.collection("opportunities")
                    .whereEqualTo("createdBy", uid)
                    .get()
                    .await()
                for (doc in pendingUploads.documents) {
                    val status = doc.getString("status")
                    if (status == "PENDING" || status == "REJECTED") {
                        doc.reference.delete().await()
                    }
                }
                db.collection("users").document(uid).delete().await()
                try {
                    auth.currentUser?.delete()?.await()
                } catch (_: Exception) {
                }
            }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            AppResult.Error(e.localizedMessage ?: "Failed to delete account. Please sign in again and retry.", e)
        }
    }
}

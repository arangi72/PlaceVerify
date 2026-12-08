package `in`.cloudignite.placeverify.data.repository

import android.content.Context
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.OperationType
import `in`.cloudignite.placeverify.core.common.handleFirestoreError
import `in`.cloudignite.placeverify.data.model.SavedOpportunityDto
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.SavedOpportunity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SavedRepository(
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

    fun observeSavedOpportunities(uid: String = requireUserId()): Flow<List<SavedOpportunity>> {
        val path = "users/$uid/saved"
        return db.collection("users").document(uid).collection("saved")
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .map { SavedOpportunityDto.fromSnapshot(it) }
                    .sortedWith(
                        compareBy<SavedOpportunity> { it.deadlineMillis ?: Long.MAX_VALUE }
                            .thenByDescending { it.savedAtMillis ?: 0L }
                    )
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun saveOpportunity(
        opportunity: Opportunity,
        reminderEnabled: Boolean = true
    ): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("saved").document(opportunity.id)
        return try {
            val payload = SavedOpportunityDto.toCreateMap(
                opportunityId = opportunity.id,
                companyName = opportunity.companyName,
                role = opportunity.role,
                deadlineMillis = opportunity.deadlineMillis,
                reminderEnabled = reminderEnabled
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun restoreSavedOpportunity(saved: SavedOpportunity): AppResult<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("saved").document(saved.opportunityId)
        return try {
            val payload = SavedOpportunityDto.toCreateMap(
                opportunityId = saved.opportunityId,
                companyName = saved.companyName,
                role = saved.role,
                deadlineMillis = saved.deadlineMillis,
                reminderEnabled = saved.reminderEnabled
            )
            docRef.set(payload).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to restore saved opportunity", e)
        }
    }

    suspend fun setReminderEnabled(opportunityId: String, enabled: Boolean): AppResult<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("saved").document(opportunityId)
        return try {
            docRef.update(mapOf("reminderEnabled" to enabled)).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to update reminder preference", e)
        }
    }

    suspend fun removeSavedOpportunity(opportunityId: String): AppResult<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
            .collection("saved").document(opportunityId)
        return try {
            docRef.delete().await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to remove saved opportunity", e)
        }
    }
}

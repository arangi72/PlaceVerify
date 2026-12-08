package `in`.cloudignite.placeverify.data.repository

import android.content.Context
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.OperationType
import `in`.cloudignite.placeverify.core.common.handleFirestoreError
import `in`.cloudignite.placeverify.domain.model.AiFeedbackRating
import `in`.cloudignite.placeverify.domain.model.ReportReason
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

class ReportAndFeedbackRepository(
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

    /**
     * Submits a deduplicated report under `reports/{opportunityId}_{reporterUid}`.
     */
    suspend fun submitReport(
        opportunityId: String,
        reason: ReportReason,
        details: String?
    ): AppResult<Unit> {
        val uid = requireUserId()
        val reportId = "${opportunityId}_$uid"
        val docRef = db.collection("reports").document(reportId)
        return try {
            val raw = mapOf<String, Any?>(
                "opportunityId" to opportunityId,
                "reporterId" to uid,
                "reason" to reason.name,
                "details" to details?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = raw.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            val msg = if (e.message?.contains("PERMISSION_DENIED") == true) {
                "You have already reported this opportunity."
            } else {
                e.localizedMessage ?: "Failed to submit report."
            }
            AppResult.Error(msg, e)
        }
    }

    /**
     * Submits thumbs-up / thumbs-down AI summary feedback to `aiFeedback/{autoId}`.
     */
    suspend fun submitAiFeedback(
        opportunityId: String?,
        rating: AiFeedbackRating,
        comment: String? = null
    ): AppResult<Unit> {
        val uid = requireUserId()
        val feedbackId = UUID.randomUUID().toString()
        val docRef = db.collection("aiFeedback").document(feedbackId)
        return try {
            val raw = mapOf<String, Any?>(
                "uid" to uid,
                "opportunityId" to opportunityId?.takeIf { it.isNotBlank() },
                "rating" to rating.name,
                "comment" to comment?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = raw.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to send AI feedback", e)
        }
    }
}

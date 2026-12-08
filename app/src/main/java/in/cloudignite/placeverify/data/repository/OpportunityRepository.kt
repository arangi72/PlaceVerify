package `in`.cloudignite.placeverify.data.repository

import android.content.Context
import android.net.Uri
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.OperationType
import `in`.cloudignite.placeverify.core.common.SearchTokenizer
import `in`.cloudignite.placeverify.core.common.handleFirestoreError
import `in`.cloudignite.placeverify.data.model.OpportunityDto
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.OpportunityStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

data class PaginatedOpportunities(
    val items: List<Opportunity>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

class OpportunityRepository(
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
     * Real-time observation of VERIFIED opportunities for the Home feed.
     * Always aligns with firestore.rules (`whereEqualTo("status", "VERIFIED")`).
     */
    fun observeVerifiedOpportunities(limitCount: Long = 40L): Flow<List<Opportunity>> {
        val path = "opportunities"
        return db.collection(path)
            .whereEqualTo("status", OpportunityStatus.VERIFIED.name)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                snapshot.documents
                    .map { OpportunityDto.fromSnapshot(it) }
                    .sortedByDescending { it.createdAtMillis ?: 0L }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    /**
     * Cursor-paginated query for VERIFIED opportunities.
     */
    suspend fun fetchVerifiedPage(
        pageSize: Long = 20L,
        lastSnapshot: DocumentSnapshot? = null
    ): AppResult<PaginatedOpportunities> {
        val path = "opportunities"
        return try {
            var query: Query = db.collection(path)
                .whereEqualTo("status", OpportunityStatus.VERIFIED.name)
                .limit(pageSize)
            if (lastSnapshot != null) {
                query = query.startAfter(lastSnapshot)
            }
            val snap = query.get().await()
            val items = snap.documents.map { OpportunityDto.fromSnapshot(it) }
            val nextCursor = snap.documents.lastOrNull()
            AppResult.Success(
                PaginatedOpportunities(
                    items = items,
                    lastSnapshot = nextCursor,
                    hasMore = snap.documents.size >= pageSize
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            AppResult.Error(e.localizedMessage ?: "Failed to load opportunities", e)
        }
    }

    /**
     * Searches VERIFIED opportunities using `array-contains` on the first token of `searchKeywords`
     * plus client-side multi-token refinement and company prefix matching.
     */
    suspend fun searchVerifiedOpportunities(
        rawQuery: String,
        jobTypeFilter: JobType? = null,
        openOnly: Boolean = true,
        sortByClosingSoon: Boolean = false
    ): AppResult<List<Opportunity>> {
        val path = "opportunities"
        val tokens = SearchTokenizer.tokenizeQuery(rawQuery)
        return try {
            val baseQuery = db.collection(path)
                .whereEqualTo("status", OpportunityStatus.VERIFIED.name)

            val query = if (tokens.isNotEmpty()) {
                baseQuery.whereArrayContains("searchKeywords", tokens.first()).limit(50)
            } else {
                baseQuery.limit(50)
            }

            val snap = query.get().await()
            var results = snap.documents.map { OpportunityDto.fromSnapshot(it) }

            // If array-contains returned nothing and user typed a company prefix, fallback to verified list refinement
            if (results.isEmpty() && rawQuery.isNotBlank()) {
                val fallbackSnap = baseQuery.limit(60).get().await()
                results = fallbackSnap.documents.map { OpportunityDto.fromSnapshot(it) }
            }

            val now = System.currentTimeMillis()
            val filtered = results.filter { opp ->
                val matchesTokens = if (tokens.isEmpty()) {
                    true
                } else {
                    val haystack = "${opp.companyName} ${opp.role} ${opp.location.orEmpty()} ${opp.allowedBranches.joinToString(" ")}".lowercase()
                    tokens.all { token ->
                        opp.searchKeywords.any { it.contains(token) } || haystack.contains(token)
                    }
                }
                val matchesJobType = jobTypeFilter == null || opp.jobType == jobTypeFilter
                val matchesOpen = !openOnly || opp.deadlineMillis == null || opp.deadlineMillis > now
                matchesTokens && matchesJobType && matchesOpen
            }

            val sorted = if (sortByClosingSoon) {
                filtered.sortedWith(
                    compareBy<Opportunity> { it.deadlineMillis ?: Long.MAX_VALUE }
                        .thenByDescending { it.createdAtMillis ?: 0L }
                )
            } else {
                filtered.sortedByDescending { it.createdAtMillis ?: 0L }
            }

            AppResult.Success(sorted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            AppResult.Error(e.localizedMessage ?: "Search failed", e)
        }
    }

    suspend fun getOpportunityById(opportunityId: String): Result<Opportunity> {
        val docRef = db.collection("opportunities").document(opportunityId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                Result.failure(NoSuchElementException("Opportunity not found"))
            } else {
                Result.success(OpportunityDto.fromSnapshot(snap))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    fun observeOpportunityById(opportunityId: String): Flow<Opportunity?> {
        val docRef = db.collection("opportunities").document(opportunityId)
        return docRef.snapshots()
            .map { snap -> if (snap.exists()) OpportunityDto.fromSnapshot(snap) else null }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.GET, docRef.path)
                }
                throw error
            }
    }

    /**
     * Real-time observation of opportunities uploaded by the current user (`createdBy == uid`).
     */
    fun observeMyUploads(uid: String = requireUserId()): Flow<List<Opportunity>> {
        val path = "opportunities"
        return db.collection(path)
            .whereEqualTo("createdBy", uid)
            .snapshots()
            .map { snap ->
                snap.documents
                    .map { OpportunityDto.fromSnapshot(it) }
                    .sortedByDescending { it.createdAtMillis ?: 0L }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    /**
     * Admin moderation queue: observes PENDING and UNDER_REVIEW opportunities.
     */
    fun observeModerationQueue(): Flow<List<Opportunity>> {
        val path = "opportunities"
        return db.collection(path)
            .whereIn("status", listOf(OpportunityStatus.PENDING.name, OpportunityStatus.UNDER_REVIEW.name))
            .snapshots()
            .map { snap ->
                snap.documents
                    .map { OpportunityDto.fromSnapshot(it) }
                    .sortedByDescending { it.createdAtMillis ?: 0L }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                throw error
            }
    }

    /**
     * Uploads optional notice source file to Firebase Storage under `notices/{uid}/{opportunityId}/{fileName}`
     * and creates the PENDING opportunity document in Firestore.
     */
    suspend fun submitOpportunity(
        opportunity: Opportunity,
        sourceUri: Uri? = null,
        sourceFileName: String? = null,
        sourceMimeType: String? = null,
        onUploadProgress: (Float) -> Unit = {}
    ): Result<String> {
        val uid = requireUserId()
        val creatorName = (auth.currentUser?.displayName ?: opportunity.createdByName)
            .trim()
            .take(100)
            .ifEmpty { "Student" }
        val docId = opportunity.id.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val docRef = db.collection("opportunities").document(docId)

        return try {
            var uploadedStoragePath: String? = opportunity.sourceFilePath
            if (sourceUri != null && !sourceFileName.isNullOrBlank()) {
                val safeFileName = sourceFileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").take(80)
                val storagePath = "notices/$uid/$docId/$safeFileName"
                try {
                    val storageRef = Firebase.storage.reference.child(storagePath)
                    val metadata = StorageMetadata.Builder()
                        .setContentType(sourceMimeType ?: "application/octet-stream")
                        .build()
                    val uploadTask = storageRef.putFile(sourceUri, metadata)
                    uploadTask.addOnProgressListener { taskSnap ->
                        if (taskSnap.totalByteCount > 0) {
                            val progress = taskSnap.bytesTransferred.toFloat() / taskSnap.totalByteCount.toFloat()
                            onUploadProgress(progress.coerceIn(0f, 1f))
                        }
                    }
                    uploadTask.await()
                    uploadedStoragePath = storagePath
                } catch (_: Exception) {
                    // If Firebase Storage is not yet enabled on the user's Spark project,
                    // proceed with saving the extracted opportunity fields in Firestore.
                    uploadedStoragePath = null
                }
            }

            val keywords = SearchTokenizer.generateKeywords(
                companyName = opportunity.companyName,
                role = opportunity.role,
                location = opportunity.location
            )

            val prepared = opportunity.copy(
                id = docId,
                companyNameLower = opportunity.companyName.trim().lowercase(),
                status = OpportunityStatus.PENDING,
                createdBy = uid,
                createdByName = creatorName,
                sourceFilePath = uploadedStoragePath,
                sourceFileType = sourceMimeType,
                searchKeywords = keywords,
                reportCount = 0
            )
            val payload = OpportunityDto.toCreateMap(prepared)
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePendingOpportunity(opportunity: Opportunity): AppResult<Unit> {
        val uid = requireUserId()
        require(opportunity.id.isNotBlank()) { "Opportunity ID is required for update" }
        val docRef = db.collection("opportunities").document(opportunity.id)
        return try {
            val keywords = SearchTokenizer.generateKeywords(
                companyName = opportunity.companyName,
                role = opportunity.role,
                location = opportunity.location
            )
            val updated = opportunity.copy(
                companyNameLower = opportunity.companyName.trim().lowercase(),
                createdBy = uid,
                searchKeywords = keywords
            )
            val payload = OpportunityDto.toOwnerUpdateMap(updated)
            docRef.update(payload).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to update opportunity", e)
        }
    }

    suspend fun deleteOpportunity(opportunityId: String): AppResult<Unit> {
        requireUserId()
        val docRef = db.collection("opportunities").document(opportunityId)
        return try {
            docRef.delete().await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to delete opportunity", e)
        }
    }

    suspend fun approveOpportunity(opportunityId: String): AppResult<Unit> {
        val adminUid = requireUserId()
        val docRef = db.collection("opportunities").document(opportunityId)
        return try {
            docRef.update(
                mapOf(
                    "status" to OpportunityStatus.VERIFIED.name,
                    "verifiedBy" to adminUid,
                    "verifiedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to verify opportunity", e)
        }
    }

    suspend fun rejectOpportunity(opportunityId: String, reason: String): AppResult<Unit> {
        requireUserId()
        val docRef = db.collection("opportunities").document(opportunityId)
        return try {
            docRef.update(
                mapOf(
                    "status" to OpportunityStatus.REJECTED.name,
                    "rejectionReason" to reason.trim().take(500).ifEmpty { "Does not meet verification guidelines" },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            AppResult.Error(e.localizedMessage ?: "Failed to reject opportunity", e)
        }
    }

    /**
     * Seeds realistic campus placement opportunities marked VERIFIED so the feed,
     * search, eligibility filtering, and bookmarking features can be explored immediately.
     */
    suspend fun seedSampleOpportunities(isAdminUser: Boolean = true): AppResult<Int> {
        val uid = requireUserId()
        val creatorName = (auth.currentUser?.displayName ?: "Placement Coordinator").trim().take(100)
        val now = System.currentTimeMillis()
        val dayMs = 24L * 3600L * 1000L

        val samples = listOf(
            Opportunity(
                id = "seed_atlassian_sde_2027",
                companyName = "Atlassian",
                role = "Software Engineer (Campus 2027)",
                jobType = JobType.FULL_TIME,
                eligibilityText = "B.Tech / M.Tech in CSE, IT, ECE with minimum 7.5 CGPA and no active backlogs.",
                minCgpa = 7.5,
                allowedBranches = listOf("CSE", "IT", "ECE"),
                graduationYear = 2027,
                packageText = "26.5 LPA CTC",
                packageLpa = 26.5,
                location = "Bengaluru (Hybrid)",
                deadlineMillis = now + 2 * dayMs,
                deadlineHasTime = true,
                applyLink = "https://www.atlassian.com/company/careers/graduates",
                selectionProcess = "Online Coding Assessment (HackerRank), Technical Design Round, Values Interview",
                summary = "Atlassian is hiring 2027 batch Software Engineers for its Bengaluru engineering center at 26.5 LPA CTC. Open to CSE, IT, and ECE students with 7.5+ CGPA.",
                aiExtracted = true,
                aiConfidence = 0.96,
                status = OpportunityStatus.VERIFIED,
                createdBy = uid,
                createdByName = creatorName,
                verifiedBy = uid
            ),
            Opportunity(
                id = "seed_stripe_intern_2027",
                companyName = "Stripe",
                role = "Software Engineering Intern",
                jobType = JobType.INTERNSHIP_PLUS_PPO,
                eligibilityText = "Pre-final year B.Tech students in CS, IT, or Mathematics & Computing with 8.0+ CGPA.",
                minCgpa = 8.0,
                allowedBranches = listOf("CSE", "IT", "MnC"),
                graduationYear = 2027,
                packageText = "Rs 1,20,000/month stipend + 32 LPA PPO",
                packageLpa = 32.0,
                location = "Bengaluru",
                deadlineMillis = now + 5 * dayMs,
                deadlineHasTime = false,
                applyLink = "https://stripe.com/jobs/university",
                selectionProcess = "Online Assessment, Bug Squash Coding Round, Integration Interview, Hiring Manager Round",
                summary = "Stripe is offering a 6-month Software Engineering Internship with PPO conversion (32 LPA) for 2027 batch students in CSE, IT, and MnC with 8.0+ CGPA.",
                aiExtracted = true,
                aiConfidence = 0.94,
                status = OpportunityStatus.VERIFIED,
                createdBy = uid,
                createdByName = creatorName,
                verifiedBy = uid
            ),
            Opportunity(
                id = "seed_qualcomm_embedded_2027",
                companyName = "Qualcomm",
                role = "Associate Engineer — Embedded & Wireless Systems",
                jobType = JobType.FULL_TIME,
                eligibilityText = "B.Tech / M.Tech in ECE, EEE, or CSE with min 7.0 CGPA in graduation.",
                minCgpa = 7.0,
                allowedBranches = listOf("ECE", "EEE", "CSE"),
                graduationYear = 2027,
                packageText = "18.5 LPA",
                packageLpa = 18.5,
                location = "Hyderabad / Bengaluru",
                deadlineMillis = now + 1 * dayMs,
                deadlineHasTime = true,
                applyLink = "https://www.qualcomm.com/company/careers",
                selectionProcess = "Aptitude & C/OS Test, 2 Technical Interviews, HR Discussion",
                summary = "Qualcomm is recruiting Associate Engineers in Embedded and Wireless Systems across Hyderabad and Bengaluru with an 18.5 LPA package for ECE, EEE, and CSE students.",
                aiExtracted = true,
                aiConfidence = 0.91,
                status = OpportunityStatus.VERIFIED,
                createdBy = uid,
                createdByName = creatorName,
                verifiedBy = uid
            ),
            Opportunity(
                id = "seed_razorpay_sde1_2027",
                companyName = "Razorpay",
                role = "Product Engineering Intern / SDE-1",
                jobType = JobType.INTERNSHIP_PLUS_PPO,
                eligibilityText = "All B.Tech circuit branches (CSE, IT, ECE, EEE) from 2027 batch with 6.5+ CGPA.",
                minCgpa = 6.5,
                allowedBranches = listOf("CSE", "IT", "ECE", "EEE"),
                graduationYear = 2027,
                packageText = "21 LPA (PPO) + Rs 60,000/month stipend",
                packageLpa = 21.0,
                location = "Bengaluru",
                deadlineMillis = now + 7 * dayMs,
                deadlineHasTime = false,
                applyLink = "https://razorpay.com/jobs/",
                selectionProcess = "Machine Coding Round, Low-Level Design & DSA, Hiring Manager",
                summary = "Razorpay is hiring Product Engineering Interns with full-time SDE-1 conversion at 21 LPA in Bengaluru. Open to circuit branches with 6.5+ CGPA.",
                aiExtracted = true,
                aiConfidence = 0.93,
                status = OpportunityStatus.VERIFIED,
                createdBy = uid,
                createdByName = creatorName,
                verifiedBy = uid
            ),
            Opportunity(
                id = "seed_microsoft_sde_2027",
                companyName = "Microsoft",
                role = "Software Development Engineer (Full-Time)",
                jobType = JobType.FULL_TIME,
                eligibilityText = "B.Tech / M.Tech in CS, IT, AI & Data Science, or ECE with min 7.0 CGPA.",
                minCgpa = 7.0,
                allowedBranches = listOf("CSE", "IT", "AI&DS", "ECE"),
                graduationYear = 2027,
                packageText = "24.5 LPA CTC (15 LPA Base + Sign-on + Stocks)",
                packageLpa = 24.5,
                location = "Hyderabad / Noida",
                deadlineMillis = now + 10 * dayMs,
                deadlineHasTime = false,
                applyLink = "https://careers.microsoft.com/us/en",
                selectionProcess = "Online Coding Assessment (3 Problems), 3 Technical Problem Solving & Design Rounds, AA (As-Appropriate) Interview",
                summary = "Microsoft is hiring 2027 graduate Software Development Engineers for Cloud + AI and Security teams in Hyderabad and Noida with a 24.5 LPA compensation package.",
                aiExtracted = true,
                aiConfidence = 0.95,
                status = OpportunityStatus.VERIFIED,
                createdBy = uid,
                createdByName = creatorName,
                verifiedBy = uid
            ),
            Opportunity(
                id = "seed_google_app_eng_2027",
                companyName = "Google",
                role = "Application Engineering Specialist",
                jobType = JobType.FULL_TIME,
                eligibilityText = "Graduating seniors in Computer Science or related STEM disciplines with 8.5+ CGPA.",
                minCgpa = 8.5,
                allowedBranches = listOf("CSE", "IT", "ECE"),
                graduationYear = 2027,
                packageText = "35 LPA CTC (Base + GSU Stocks + Bonus)",
                packageLpa = 35.0,
                location = "Bengaluru / Hyderabad",
                deadlineMillis = now + 14 * dayMs,
                deadlineHasTime = false,
                applyLink = "https://www.google.com/about/careers/applications/",
                selectionProcess = "Google Online Challenge (GOC), 2 Phone Screenings, 3 Onsite Virtual Technical Rounds, Committee Review",
                summary = "Google is hiring Application Engineering Specialists in Bengaluru and Hyderabad to build scalable global enterprise infrastructure. 35 LPA package for 8.5+ CGPA.",
                aiExtracted = true,
                aiConfidence = 0.97,
                status = OpportunityStatus.VERIFIED,
                createdBy = uid,
                createdByName = creatorName,
                verifiedBy = uid
            )
        )

        var count = 0
        for (sample in samples) {
            val keywords = SearchTokenizer.generateKeywords(
                companyName = sample.companyName,
                role = sample.role,
                location = sample.location
            )
            val prepared = sample.copy(
                searchKeywords = keywords,
                companyNameLower = sample.companyName.trim().lowercase(),
                reportCount = 0
            )
            val docRef = db.collection("opportunities").document(prepared.id)
            val payload = OpportunityDto.toCreateMap(prepared)
            try {
                docRef.set(payload).await()
                count++
            } catch (e: Exception) {
                // If it fails on permissions, fallback to standard submit
                val fallbackRes = submitOpportunity(prepared)
                if (fallbackRes.isSuccess) {
                    count++
                    if (isAdminUser) {
                        approveOpportunity(prepared.id)
                    }
                }
            }
        }
        return if (count > 0) {
            AppResult.Success(count)
        } else {
            AppResult.Error("Could not seed verified opportunities.")
        }
    }
}

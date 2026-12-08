package `in`.cloudignite.placeverify.data.model

import androidx.annotation.Keep
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.OpportunityStatus
import `in`.cloudignite.placeverify.domain.model.SavedOpportunity
import `in`.cloudignite.placeverify.domain.model.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

@Keep
@IgnoreExtraProperties
data class OpportunityDto(
    @DocumentId val id: String = "",
    val companyName: String = "",
    val companyNameLower: String = "",
    val role: String = "",
    val jobType: String = "FULL_TIME",
    val eligibilityText: String = "",
    val minCgpa: Double? = null,
    val allowedBranches: List<String> = emptyList(),
    val graduationYear: Long? = null,
    val packageText: String = "",
    val packageLpa: Double? = null,
    val location: String? = null,
    val deadline: Timestamp? = null,
    val deadlineHasTime: Boolean = false,
    val applyLink: String? = null,
    val selectionProcess: String? = null,
    val summary: String = "",
    val aiExtracted: Boolean = false,
    val aiConfidence: Double? = null,
    val status: String = "PENDING",
    val rejectionReason: String? = null,
    val createdBy: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val verifiedAt: Timestamp? = null,
    val verifiedBy: String? = null,
    val sourceFilePath: String? = null,
    val sourceFileType: String? = null,
    val searchKeywords: List<String> = emptyList(),
    val reportCount: Long = 0L
) {
    fun toDomain(): Opportunity {
        return Opportunity(
            id = id,
            companyName = companyName,
            companyNameLower = companyNameLower,
            role = role,
            jobType = JobType.fromString(jobType),
            eligibilityText = eligibilityText,
            minCgpa = minCgpa,
            allowedBranches = allowedBranches,
            graduationYear = graduationYear?.toInt(),
            packageText = packageText,
            packageLpa = packageLpa,
            location = location,
            deadlineMillis = deadline?.toDate()?.time,
            deadlineHasTime = deadlineHasTime,
            applyLink = applyLink,
            selectionProcess = selectionProcess,
            summary = summary,
            aiExtracted = aiExtracted,
            aiConfidence = aiConfidence,
            status = OpportunityStatus.fromString(status),
            rejectionReason = rejectionReason,
            createdBy = createdBy,
            createdByName = createdByName,
            createdAtMillis = createdAt?.toDate()?.time,
            verifiedAtMillis = verifiedAt?.toDate()?.time,
            verifiedBy = verifiedBy,
            sourceFilePath = sourceFilePath,
            sourceFileType = sourceFileType,
            searchKeywords = searchKeywords,
            reportCount = reportCount.toInt()
        )
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): Opportunity {
            val dto = doc.toObject(OpportunityDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            return dto?.copy(id = doc.id)?.toDomain() ?: Opportunity(id = doc.id)
        }

        fun toCreateMap(opportunity: Opportunity): Map<String, Any> {
            val statusName = opportunity.status.name
            val isVerified = statusName == OpportunityStatus.VERIFIED.name
            val raw = mapOf<String, Any?>(
                "companyName" to opportunity.companyName.trim().take(150),
                "companyNameLower" to opportunity.companyName.trim().lowercase().take(150),
                "role" to opportunity.role.trim().take(150),
                "jobType" to opportunity.jobType.name,
                "eligibilityText" to opportunity.eligibilityText.trim().take(1000),
                "minCgpa" to opportunity.minCgpa,
                "allowedBranches" to opportunity.allowedBranches.take(30),
                "graduationYear" to opportunity.graduationYear,
                "packageText" to opportunity.packageText.trim().take(200),
                "packageLpa" to opportunity.packageLpa,
                "location" to opportunity.location?.trim()?.take(150)?.takeIf { it.isNotEmpty() },
                "deadline" to opportunity.deadlineMillis?.let { Timestamp(Date(it)) },
                "deadlineHasTime" to opportunity.deadlineHasTime,
                "applyLink" to opportunity.applyLink?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "selectionProcess" to opportunity.selectionProcess?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "summary" to opportunity.summary.trim().take(1000),
                "aiExtracted" to opportunity.aiExtracted,
                "aiConfidence" to opportunity.aiConfidence,
                "status" to statusName,
                "createdBy" to opportunity.createdBy,
                "createdByName" to opportunity.createdByName.trim().take(100).ifEmpty { "Student" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "verifiedAt" to if (isVerified) FieldValue.serverTimestamp() else null,
                "verifiedBy" to if (isVerified) (opportunity.verifiedBy ?: opportunity.createdBy) else null,
                "sourceFilePath" to opportunity.sourceFilePath?.takeIf { it.isNotEmpty() },
                "sourceFileType" to opportunity.sourceFileType?.takeIf { it.isNotEmpty() },
                "searchKeywords" to opportunity.searchKeywords.take(30),
                "reportCount" to 0
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }

        fun toOwnerUpdateMap(opportunity: Opportunity): Map<String, Any> {
            val raw = mapOf<String, Any?>(
                "companyName" to opportunity.companyName.trim().take(150),
                "companyNameLower" to opportunity.companyName.trim().lowercase().take(150),
                "role" to opportunity.role.trim().take(150),
                "jobType" to opportunity.jobType.name,
                "eligibilityText" to opportunity.eligibilityText.trim().take(1000),
                "minCgpa" to opportunity.minCgpa,
                "allowedBranches" to opportunity.allowedBranches.take(30),
                "graduationYear" to opportunity.graduationYear,
                "packageText" to opportunity.packageText.trim().take(200),
                "packageLpa" to opportunity.packageLpa,
                "location" to opportunity.location?.trim()?.take(150)?.takeIf { it.isNotEmpty() },
                "deadline" to opportunity.deadlineMillis?.let { Timestamp(Date(it)) },
                "deadlineHasTime" to opportunity.deadlineHasTime,
                "applyLink" to opportunity.applyLink?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "selectionProcess" to opportunity.selectionProcess?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
                "summary" to opportunity.summary.trim().take(1000),
                "searchKeywords" to opportunity.searchKeywords.take(30),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class SavedOpportunityDto(
    @DocumentId val id: String = "",
    val opportunityId: String = "",
    val companyName: String = "",
    val role: String = "",
    val deadline: Timestamp? = null,
    @ServerTimestamp val savedAt: Timestamp? = null,
    val reminderEnabled: Boolean = true,
    val remindersSent: Map<String, Boolean>? = null,
    val reminderD3Sent: Boolean? = null,
    val reminderH24Sent: Boolean? = null
) {
    fun toDomain(): SavedOpportunity {
        val d3 = remindersSent?.get("d3") ?: reminderD3Sent ?: false
        val h24 = remindersSent?.get("h24") ?: reminderH24Sent ?: false
        return SavedOpportunity(
            opportunityId = opportunityId.ifBlank { id },
            companyName = companyName,
            role = role,
            deadlineMillis = deadline?.toDate()?.time,
            savedAtMillis = savedAt?.toDate()?.time,
            reminderEnabled = reminderEnabled,
            reminderD3Sent = d3,
            reminderH24Sent = h24
        )
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): SavedOpportunity {
            val dto = doc.toObject(SavedOpportunityDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            return dto?.copy(id = doc.id)?.toDomain() ?: SavedOpportunity(opportunityId = doc.id)
        }

        fun toCreateMap(
            opportunityId: String,
            companyName: String,
            role: String,
            deadlineMillis: Long?,
            reminderEnabled: Boolean = true
        ): Map<String, Any> {
            val raw = mapOf<String, Any?>(
                "opportunityId" to opportunityId,
                "companyName" to companyName.trim().take(150),
                "role" to role.trim().take(150),
                "deadline" to deadlineMillis?.let { Timestamp(Date(it)) },
                "savedAt" to FieldValue.serverTimestamp(),
                "reminderEnabled" to reminderEnabled,
                "remindersSent" to mapOf("d3" to false, "h24" to false)
            )
            @Suppress("UNCHECKED_CAST")
            return raw.filterValues { it != null } as Map<String, Any>
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val displayName: String = "",
    val email: String = "",
    val college: String? = null,
    val branch: String? = null,
    val cgpa: Double? = null,
    val graduationYear: Long? = null,
    val notifyDeadlines: Boolean = true,
    val notifyNewOpportunities: Boolean = true,
    val aiUsage: Map<String, Any>? = null,
    val aiUsageDate: String? = null,
    val aiUsageCount: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): UserProfile {
        val mapDate = aiUsage?.get("date") as? String
        val mapCount = (aiUsage?.get("count") as? Number)?.toInt()
        return UserProfile(
            uid = id,
            displayName = displayName,
            email = email,
            college = college,
            branch = branch,
            cgpa = cgpa,
            graduationYear = graduationYear?.toInt(),
            notifyDeadlines = notifyDeadlines,
            notifyNewOpportunities = notifyNewOpportunities,
            aiUsageDate = mapDate ?: aiUsageDate,
            aiUsageCount = mapCount ?: aiUsageCount?.toInt() ?: 0,
            createdAtMillis = createdAt?.toDate()?.time,
            updatedAtMillis = updatedAt?.toDate()?.time
        )
    }

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): UserProfile? {
            if (!doc.exists()) return null
            val dto = doc.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            return dto?.copy(id = doc.id)?.toDomain()
        }
    }
}

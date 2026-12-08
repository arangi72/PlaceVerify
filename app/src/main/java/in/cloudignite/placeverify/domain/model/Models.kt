package `in`.cloudignite.placeverify.domain.model

import android.net.Uri
import kotlinx.serialization.Serializable

@Serializable
enum class JobType(val displayLabel: String) {
    FULL_TIME("Full-Time"),
    INTERNSHIP("Internship"),
    INTERNSHIP_PLUS_PPO("Intern + PPO"),
    UNKNOWN("Unspecified");

    companion object {
        fun fromString(value: String?): JobType {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: UNKNOWN
        }
    }
}

@Serializable
enum class OpportunityStatus(val displayLabel: String) {
    PENDING("Pending Verification"),
    VERIFIED("Verified"),
    REJECTED("Rejected"),
    UNDER_REVIEW("Under Review");

    companion object {
        fun fromString(value: String?): OpportunityStatus {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

@Serializable
enum class ReportReason(val displayLabel: String) {
    INCORRECT("Incorrect eligibility, package, or deadline"),
    SPAM("Spam or duplicate posting"),
    INAPPROPRIATE("Inappropriate or abusive content"),
    EXPIRED("Opportunity link or drive has expired"),
    OTHER("Other issue")
}

@Serializable
enum class AiFeedbackRating {
    UP,
    DOWN
}

enum class EligibilityMatch {
    ELIGIBLE,
    CHECK_MANUALLY,
    INELIGIBLE
}

enum class ThemePreference(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode")
}

data class Opportunity(
    val id: String = "",
    val companyName: String = "",
    val companyNameLower: String = "",
    val role: String = "",
    val jobType: JobType = JobType.FULL_TIME,
    val eligibilityText: String = "",
    val minCgpa: Double? = null,
    val allowedBranches: List<String> = emptyList(),
    val graduationYear: Int? = null,
    val packageText: String = "",
    val packageLpa: Double? = null,
    val location: String? = null,
    val deadlineMillis: Long? = null,
    val deadlineHasTime: Boolean = false,
    val applyLink: String? = null,
    val selectionProcess: String? = null,
    val summary: String = "",
    val aiExtracted: Boolean = false,
    val aiConfidence: Double? = null,
    val status: OpportunityStatus = OpportunityStatus.PENDING,
    val rejectionReason: String? = null,
    val createdBy: String = "",
    val createdByName: String = "",
    val createdAtMillis: Long? = null,
    val verifiedAtMillis: Long? = null,
    val verifiedBy: String? = null,
    val sourceFilePath: String? = null,
    val sourceFileType: String? = null,
    val searchKeywords: List<String> = emptyList(),
    val reportCount: Int = 0
) {
    fun evaluateEligibility(profile: UserProfile?): EligibilityMatch? {
        if (profile == null) return null
        val userCgpa = profile.cgpa
        val userBranch = profile.branch?.trim()?.takeIf { it.isNotEmpty() }
        val userGradYear = profile.graduationYear
        if (userCgpa == null && userBranch == null && userGradYear == null) return null

        if (minCgpa != null && userCgpa != null && userCgpa < minCgpa) {
            return EligibilityMatch.INELIGIBLE
        }
        if (graduationYear != null && userGradYear != null && graduationYear != userGradYear) {
            return EligibilityMatch.INELIGIBLE
        }
        if (allowedBranches.isNotEmpty() && userBranch != null) {
            val matchesBranch = allowedBranches.any { allowed ->
                allowed.equals("All", ignoreCase = true) ||
                    allowed.equals("Any", ignoreCase = true) ||
                    allowed.contains(userBranch, ignoreCase = true) ||
                    userBranch.contains(allowed, ignoreCase = true)
            }
            if (!matchesBranch) {
                return EligibilityMatch.CHECK_MANUALLY
            }
        }
        return EligibilityMatch.ELIGIBLE
    }
}

data class SavedOpportunity(
    val opportunityId: String = "",
    val companyName: String = "",
    val role: String = "",
    val deadlineMillis: Long? = null,
    val savedAtMillis: Long? = null,
    val reminderEnabled: Boolean = true,
    val reminderD3Sent: Boolean = false,
    val reminderH24Sent: Boolean = false
)

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val college: String? = null,
    val branch: String? = null,
    val cgpa: Double? = null,
    val graduationYear: Int? = null,
    val notifyDeadlines: Boolean = true,
    val notifyNewOpportunities: Boolean = true,
    val aiUsageDate: String? = null,
    val aiUsageCount: Int = 0,
    val createdAtMillis: Long? = null,
    val updatedAtMillis: Long? = null
)

enum class NoticeField {
    COMPANY_NAME,
    ROLE,
    JOB_TYPE,
    ELIGIBILITY_TEXT,
    MIN_CGPA,
    ALLOWED_BRANCHES,
    GRADUATION_YEAR,
    PACKAGE_TEXT,
    PACKAGE_LPA,
    LOCATION,
    DEADLINE,
    APPLY_LINK,
    SELECTION_PROCESS,
    SUMMARY
}

data class NoticeAnalysis(
    val isPlacementNotice: Boolean = true,
    val confidence: Double = 0.85,
    val companyName: String = "",
    val role: String = "",
    val jobType: JobType = JobType.FULL_TIME,
    val eligibilityText: String = "",
    val minCgpa: Double? = null,
    val allowedBranches: List<String> = emptyList(),
    val graduationYear: Int? = null,
    val packageText: String = "",
    val packageLpa: Double? = null,
    val location: String? = null,
    val deadlineDate: String? = null,
    val deadlineTime: String? = null,
    val deadlineMillis: Long? = null,
    val deadlineHasTime: Boolean = false,
    val isDeadlineInPast: Boolean = false,
    val applyLink: String? = null,
    val selectionProcess: String? = null,
    val summary: String = "",
    val warnings: List<String> = emptyList(),
    val lowConfidenceFields: Set<NoticeField> = emptySet()
)

sealed interface NoticeInput {
    data class Image(val uri: Uri, val displayName: String, val sizeBytes: Long) : NoticeInput
    data class Pdf(val uri: Uri, val displayName: String, val sizeBytes: Long) : NoticeInput
    data class Document(val uri: Uri, val displayName: String, val mimeType: String, val sizeBytes: Long) : NoticeInput
    data class PastedText(val text: String) : NoticeInput
}

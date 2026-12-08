package `in`.cloudignite.placeverify.data.ai

import androidx.annotation.Keep
import com.google.firebase.ai.type.Schema
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Keep
@Serializable
data class RawNoticeExtractionDto(
    val isPlacementNotice: Boolean = true,
    val confidence: Double? = null,
    val companyName: String? = null,
    val role: String? = null,
    val jobType: String? = null,
    val eligibilityText: String? = null,
    val minCgpa: Double? = null,
    val allowedBranches: List<String>? = null,
    val graduationYear: Int? = null,
    val packageText: String? = null,
    val packageLpa: Double? = null,
    val location: String? = null,
    val deadlineDate: String? = null,
    val deadlineTime: String? = null,
    val applyLink: String? = null,
    val selectionProcess: String? = null,
    val summary: String? = null,
    val warnings: List<String>? = null
)

object NoticeSchema {
    val jsonParser = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    val extractionSchema: Schema = Schema.obj(
        properties = mapOf(
            "isPlacementNotice" to Schema.boolean(
                description = "True if the document is a placement, internship, or job notice; false otherwise."
            ),
            "confidence" to Schema.double(
                description = "Overall confidence score from 0.0 to 1.0."
            ),
            "companyName" to Schema.string(
                description = "Hiring company name.",
                nullable = true
            ),
            "role" to Schema.string(
                description = "Job role or title.",
                nullable = true
            ),
            "jobType" to Schema.enumeration(
                values = listOf("FULL_TIME", "INTERNSHIP", "INTERNSHIP_PLUS_PPO", "UNKNOWN"),
                description = "Employment type.",
                nullable = true
            ),
            "eligibilityText" to Schema.string(
                description = "Plain-English eligibility summary as stated.",
                nullable = true
            ),
            "minCgpa" to Schema.double(
                description = "Minimum CGPA on a 10-point scale if stated.",
                nullable = true
            ),
            "allowedBranches" to Schema.array(
                items = Schema.string("Branch name or abbreviation"),
                description = "List of eligible branches.",
                nullable = true
            ),
            "graduationYear" to Schema.integer(
                description = "Target graduation/batch year.",
                nullable = true
            ),
            "packageText" to Schema.string(
                description = "Compensation text as written.",
                nullable = true
            ),
            "packageLpa" to Schema.double(
                description = "Annual CTC in Lakhs Per Annum if clearly stated.",
                nullable = true
            ),
            "location" to Schema.string(
                description = "Job location if stated.",
                nullable = true
            ),
            "deadlineDate" to Schema.string(
                description = "Application deadline date in yyyy-MM-dd format.",
                nullable = true
            ),
            "deadlineTime" to Schema.string(
                description = "Application deadline time in HH:mm 24-hour format.",
                nullable = true
            ),
            "applyLink" to Schema.string(
                description = "Application/registration URL if stated.",
                nullable = true
            ),
            "selectionProcess" to Schema.string(
                description = "Short summary of selection rounds.",
                nullable = true
            ),
            "summary" to Schema.string(
                description = "2 to 3 sentence plain-English summary (max 60 words).",
                nullable = true
            ),
            "warnings" to Schema.array(
                items = Schema.string("Warning message"),
                description = "Warnings about ambiguous, unreadable, or missing details.",
                nullable = true
            )
        ),
        optionalProperties = listOf(
            "companyName",
            "role",
            "jobType",
            "eligibilityText",
            "minCgpa",
            "allowedBranches",
            "graduationYear",
            "packageText",
            "packageLpa",
            "location",
            "deadlineDate",
            "deadlineTime",
            "applyLink",
            "selectionProcess",
            "summary",
            "warnings"
        )
    )

    fun parseJson(rawText: String): RawNoticeExtractionDto {
        return jsonParser.decodeFromString(RawNoticeExtractionDto.serializer(), rawText.trim())
    }
}

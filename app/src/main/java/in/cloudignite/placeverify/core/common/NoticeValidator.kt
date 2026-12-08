package `in`.cloudignite.placeverify.core.common

import `in`.cloudignite.placeverify.data.ai.RawNoticeExtractionDto
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.NoticeAnalysis
import `in`.cloudignite.placeverify.domain.model.NoticeField
import java.net.URI

data class FormValidationErrors(
    val companyNameError: String? = null,
    val roleError: String? = null,
    val minCgpaError: String? = null,
    val packageLpaError: String? = null,
    val graduationYearError: String? = null,
    val applyLinkError: String? = null,
    val summaryError: String? = null
) {
    val isValid: Boolean
        get() = companyNameError == null &&
            roleError == null &&
            minCgpaError == null &&
            packageLpaError == null &&
            graduationYearError == null &&
            applyLinkError == null &&
            summaryError == null
}

object NoticeValidator {

    fun sanitizeHttpsUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (trimmed.length > 500) return null
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        return try {
            val normalized = "https://" + trimmed.substring(8)
            val uri = URI(normalized)
            if (uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.host.contains(".")) {
                normalized
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun validateCgpa(cgpa: Double?): Double? {
        if (cgpa == null || cgpa.isNaN() || cgpa.isInfinite()) return null
        return if (cgpa in 0.0..10.0) cgpa else null
    }

    fun validatePackageLpa(packageLpa: Double?): Double? {
        if (packageLpa == null || packageLpa.isNaN() || packageLpa.isInfinite()) return null
        return if (packageLpa in 0.0..500.0) packageLpa else null
    }

    fun validateGraduationYear(year: Int?): Int? {
        if (year == null) return null
        return if (year in 2000..2100) year else null
    }

    fun postValidateExtraction(
        dto: RawNoticeExtractionDto,
        nowMillis: Long = System.currentTimeMillis()
    ): NoticeAnalysis {
        val confidence = (dto.confidence ?: 0.75).coerceIn(0.0, 1.0)
        val companyName = dto.companyName?.trim()?.take(150).orEmpty()
        val role = dto.role?.trim()?.take(150).orEmpty()
        val jobType = JobType.fromString(dto.jobType)
        val eligibilityText = dto.eligibilityText?.trim()?.take(1000).orEmpty()
        val minCgpa = validateCgpa(dto.minCgpa)
        val allowedBranches = dto.allowedBranches
            .orEmpty()
            .map { it.trim().take(100) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(30)
        val graduationYear = validateGraduationYear(dto.graduationYear)
        val packageText = dto.packageText?.trim()?.take(200).orEmpty()
        val packageLpa = validatePackageLpa(dto.packageLpa)
        val location = dto.location?.trim()?.take(150)?.takeIf { it.isNotEmpty() }
        val parsedDeadline = DateUtils.parseIsoDeadline(dto.deadlineDate, dto.deadlineTime)
        val deadlineMillis = parsedDeadline?.first
        val deadlineHasTime = parsedDeadline?.second ?: false
        val isDeadlineInPast = deadlineMillis != null && deadlineMillis < nowMillis
        val applyLink = sanitizeHttpsUrl(dto.applyLink)
        val selectionProcess = dto.selectionProcess?.trim()?.take(500)?.takeIf { it.isNotEmpty() }
        val summary = dto.summary?.trim()?.take(1000).orEmpty()
        val warnings = dto.warnings
            .orEmpty()
            .map { it.trim().take(200) }
            .filter { it.isNotEmpty() }
            .take(15)

        val lowConfidence = mutableSetOf<NoticeField>()
        if (confidence < 0.6) {
            lowConfidence.addAll(NoticeField.entries)
        }
        if (companyName.isBlank()) lowConfidence.add(NoticeField.COMPANY_NAME)
        if (role.isBlank()) lowConfidence.add(NoticeField.ROLE)
        if (jobType == JobType.UNKNOWN) lowConfidence.add(NoticeField.JOB_TYPE)
        if (eligibilityText.isBlank()) lowConfidence.add(NoticeField.ELIGIBILITY_TEXT)
        if (packageText.isBlank()) lowConfidence.add(NoticeField.PACKAGE_TEXT)
        if (deadlineMillis == null || isDeadlineInPast) lowConfidence.add(NoticeField.DEADLINE)
        if (!dto.applyLink.isNullOrBlank() && applyLink == null) lowConfidence.add(NoticeField.APPLY_LINK)

        val warningsTextLower = warnings.joinToString(" ").lowercase()
        if ("cgpa" in warningsTextLower || "percent" in warningsTextLower) {
            lowConfidence.add(NoticeField.MIN_CGPA)
            lowConfidence.add(NoticeField.ELIGIBILITY_TEXT)
        }
        if ("package" in warningsTextLower || "ctc" in warningsTextLower || "stipend" in warningsTextLower) {
            lowConfidence.add(NoticeField.PACKAGE_TEXT)
            lowConfidence.add(NoticeField.PACKAGE_LPA)
        }
        if ("deadline" in warningsTextLower || "date" in warningsTextLower) {
            lowConfidence.add(NoticeField.DEADLINE)
        }
        if ("company" in warningsTextLower) {
            lowConfidence.add(NoticeField.COMPANY_NAME)
        }
        if ("role" in warningsTextLower) {
            lowConfidence.add(NoticeField.ROLE)
        }

        return NoticeAnalysis(
            isPlacementNotice = dto.isPlacementNotice,
            confidence = confidence,
            companyName = companyName,
            role = role,
            jobType = jobType,
            eligibilityText = eligibilityText,
            minCgpa = minCgpa,
            allowedBranches = allowedBranches,
            graduationYear = graduationYear,
            packageText = packageText,
            packageLpa = packageLpa,
            location = location,
            deadlineDate = if (deadlineMillis != null) dto.deadlineDate?.trim() else null,
            deadlineTime = if (deadlineHasTime) dto.deadlineTime?.trim() else null,
            deadlineMillis = deadlineMillis,
            deadlineHasTime = deadlineHasTime,
            isDeadlineInPast = isDeadlineInPast,
            applyLink = applyLink,
            selectionProcess = selectionProcess,
            summary = summary,
            warnings = warnings,
            lowConfidenceFields = lowConfidence
        )
    }

    fun validateReviewForm(
        companyName: String,
        role: String,
        minCgpaInput: String,
        packageLpaInput: String,
        graduationYearInput: String,
        applyLinkInput: String,
        summary: String
    ): FormValidationErrors {
        val companyErr = if (companyName.trim().isEmpty()) {
            "Company name is required"
        } else if (companyName.trim().length > 150) {
            "Company name must be 150 characters or fewer"
        } else null

        val roleErr = if (role.trim().isEmpty()) {
            "Role is required"
        } else if (role.trim().length > 150) {
            "Role must be 150 characters or fewer"
        } else null

        val cgpaErr = if (minCgpaInput.isNotBlank()) {
            val parsed = minCgpaInput.trim().toDoubleOrNull()
            if (parsed == null || parsed !in 0.0..10.0) {
                "CGPA must be a number between 0.0 and 10.0"
            } else null
        } else null

        val lpaErr = if (packageLpaInput.isNotBlank()) {
            val parsed = packageLpaInput.trim().toDoubleOrNull()
            if (parsed == null || parsed !in 0.0..500.0) {
                "Package LPA must be between 0 and 500"
            } else null
        } else null

        val yearErr = if (graduationYearInput.isNotBlank()) {
            val parsed = graduationYearInput.trim().toIntOrNull()
            if (parsed == null || parsed !in 2000..2100) {
                "Graduation year must be between 2000 and 2100"
            } else null
        } else null

        val linkErr = if (applyLinkInput.isNotBlank()) {
            if (sanitizeHttpsUrl(applyLinkInput) == null) {
                "Apply link must be a valid https:// URL"
            } else null
        } else null

        val summaryErr = if (summary.trim().isEmpty()) {
            "Summary is required"
        } else if (summary.trim().length > 1000) {
            "Summary must be 1000 characters or fewer"
        } else null

        return FormValidationErrors(
            companyNameError = companyErr,
            roleError = roleErr,
            minCgpaError = cgpaErr,
            packageLpaError = lpaErr,
            graduationYearError = yearErr,
            applyLinkError = linkErr,
            summaryError = summaryErr
        )
    }
}

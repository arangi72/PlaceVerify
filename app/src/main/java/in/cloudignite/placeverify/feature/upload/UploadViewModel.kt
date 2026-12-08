package `in`.cloudignite.placeverify.feature.upload

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.DateUtils
import `in`.cloudignite.placeverify.core.common.FormValidationErrors
import `in`.cloudignite.placeverify.core.common.NoticeValidator
import `in`.cloudignite.placeverify.data.ai.FileTextExtractor
import `in`.cloudignite.placeverify.data.ai.GeminiNoticeAnalyzer
import `in`.cloudignite.placeverify.data.repository.OpportunityRepository
import `in`.cloudignite.placeverify.data.repository.RemoteConfigRepository
import `in`.cloudignite.placeverify.data.repository.ReportAndFeedbackRepository
import `in`.cloudignite.placeverify.data.repository.UserRepository
import `in`.cloudignite.placeverify.domain.model.AiFeedbackRating
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.NoticeAnalysis
import `in`.cloudignite.placeverify.domain.model.NoticeField
import `in`.cloudignite.placeverify.domain.model.NoticeInput
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.OpportunityStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UploadStepState {
    data object Idle : UploadStepState
    data object PickSource : UploadStepState
    data class Preview(val input: NoticeInput) : UploadStepState
    data class Analyzing(val stepIndex: Int, val stepMessage: String) : UploadStepState
    data class NotANotice(val analysis: NoticeAnalysis) : UploadStepState
    data object Review : UploadStepState
    data class Submitting(val uploadProgress: Float) : UploadStepState
    data class Success(val opportunityId: String, val isEdit: Boolean) : UploadStepState
    data class Error(val message: String, val canFillManually: Boolean = true) : UploadStepState
}

data class ReviewFormState(
    val editingOpportunityId: String? = null,
    val companyName: String = "",
    val role: String = "",
    val jobType: JobType = JobType.FULL_TIME,
    val eligibilityText: String = "",
    val minCgpaInput: String = "",
    val allowedBranches: List<String> = emptyList(),
    val graduationYearInput: String = "",
    val packageText: String = "",
    val packageLpaInput: String = "",
    val location: String = "",
    val deadlineMillis: Long? = null,
    val deadlineHasTime: Boolean = false,
    val isDeadlineInPast: Boolean = false,
    val applyLink: String = "",
    val selectionProcess: String = "",
    val summary: String = "",
    val aiExtracted: Boolean = false,
    val aiConfidence: Double? = null,
    val warnings: List<String> = emptyList(),
    val lowConfidenceFields: Set<NoticeField> = emptySet(),
    val validationErrors: FormValidationErrors = FormValidationErrors(),
    val aiFeedbackSent: AiFeedbackRating? = null
)

class UploadViewModel(
    private val analyzer: GeminiNoticeAnalyzer,
    private val opportunityRepository: OpportunityRepository,
    private val userRepository: UserRepository,
    private val reportRepository: ReportAndFeedbackRepository,
    private val remoteConfigRepository: RemoteConfigRepository
) : ViewModel() {

    private val _stepState = MutableStateFlow<UploadStepState>(UploadStepState.Idle)
    val stepState: StateFlow<UploadStepState> = _stepState.asStateFlow()

    private val _reviewForm = MutableStateFlow(ReviewFormState())
    val reviewForm: StateFlow<ReviewFormState> = _reviewForm.asStateFlow()

    private var pickedInput: NoticeInput? = null
    private var analysisJob: Job? = null

    fun startPickingSource() {
        _stepState.value = UploadStepState.PickSource
    }

    fun onSourceSelected(input: NoticeInput) {
        when (input) {
            is NoticeInput.Image -> {
                if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) {
                    _stepState.value = UploadStepState.Error("Selected image exceeds the 10 MB limit.")
                    return
                }
            }
            is NoticeInput.Pdf -> {
                if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) {
                    _stepState.value = UploadStepState.Error("Selected PDF exceeds the 10 MB limit.")
                    return
                }
            }
            is NoticeInput.Document -> {
                if (input.sizeBytes > FileTextExtractor.MAX_FILE_SIZE_BYTES) {
                    _stepState.value = UploadStepState.Error("Selected document exceeds the 10 MB limit.")
                    return
                }
            }
            is NoticeInput.PastedText -> {
                if (input.text.trim().isEmpty()) {
                    _stepState.value = UploadStepState.Error("Please paste or type notice text first.")
                    return
                }
                if (input.text.length > FileTextExtractor.MAX_TEXT_LENGTH) {
                    _stepState.value = UploadStepState.Error("Pasted text exceeds the 20,000 character limit.")
                    return
                }
            }
        }
        pickedInput = input
        _stepState.value = UploadStepState.Preview(input)
    }

    fun analyzeSelectedNotice() {
        val currentInput = pickedInput ?: return
        analysisJob?.cancel()
        _stepState.value = UploadStepState.Analyzing(1, "Reading notice…")
        analysisJob = viewModelScope.launch {
            // Animated multi-step progress updates while Gemini processes the notice
            val progressJob = launch {
                delay(1200L)
                _stepState.value = UploadStepState.Analyzing(2, "Extracting eligibility, package & deadline…")
                delay(1400L)
                _stepState.value = UploadStepState.Analyzing(3, "Writing concise student summary…")
            }

            val result = analyzer.analyzeNotice(currentInput)
            progressJob.cancel()

            when (result) {
                is AppResult.Success -> {
                    val analysis = result.data
                    populateReviewFormFromAnalysis(analysis)
                    if (!analysis.isPlacementNotice) {
                        _stepState.value = UploadStepState.NotANotice(analysis)
                    } else {
                        _stepState.value = UploadStepState.Review
                    }
                }
                is AppResult.Error -> {
                    _stepState.value = UploadStepState.Error(result.message, canFillManually = true)
                }
            }
        }
    }

    fun retryAfterError() {
        if (pickedInput != null) {
            analyzeSelectedNotice()
        } else {
            resetUploadFlow()
        }
    }

    fun cancelAnalysis() {
        analysisJob?.cancel()
        analysisJob = null
        val input = pickedInput
        _stepState.value = if (input != null) UploadStepState.Preview(input) else UploadStepState.Idle
    }

    fun proceedToManualReview() {
        if (_reviewForm.value.companyName.isBlank() && _reviewForm.value.summary.isBlank()) {
            val pastedSummary = (pickedInput as? NoticeInput.PastedText)?.text?.trim()?.take(400).orEmpty()
            _reviewForm.value = ReviewFormState(
                summary = pastedSummary,
                aiExtracted = false
            )
        }
        _stepState.value = UploadStepState.Review
    }

    fun loadOpportunityForEditing(opportunity: Opportunity) {
        pickedInput = null
        _reviewForm.value = ReviewFormState(
            editingOpportunityId = opportunity.id,
            companyName = opportunity.companyName,
            role = opportunity.role,
            jobType = opportunity.jobType,
            eligibilityText = opportunity.eligibilityText,
            minCgpaInput = opportunity.minCgpa?.toString().orEmpty(),
            allowedBranches = opportunity.allowedBranches,
            graduationYearInput = opportunity.graduationYear?.toString().orEmpty(),
            packageText = opportunity.packageText,
            packageLpaInput = opportunity.packageLpa?.toString().orEmpty(),
            location = opportunity.location.orEmpty(),
            deadlineMillis = opportunity.deadlineMillis,
            deadlineHasTime = opportunity.deadlineHasTime,
            isDeadlineInPast = opportunity.deadlineMillis != null && opportunity.deadlineMillis < System.currentTimeMillis(),
            applyLink = opportunity.applyLink.orEmpty(),
            selectionProcess = opportunity.selectionProcess.orEmpty(),
            summary = opportunity.summary,
            aiExtracted = opportunity.aiExtracted,
            aiConfidence = opportunity.aiConfidence
        )
        _stepState.value = UploadStepState.Review
    }

    private fun populateReviewFormFromAnalysis(analysis: NoticeAnalysis) {
        _reviewForm.value = ReviewFormState(
            companyName = analysis.companyName,
            role = analysis.role,
            jobType = analysis.jobType,
            eligibilityText = analysis.eligibilityText,
            minCgpaInput = analysis.minCgpa?.toString().orEmpty(),
            allowedBranches = analysis.allowedBranches,
            graduationYearInput = analysis.graduationYear?.toString().orEmpty(),
            packageText = analysis.packageText,
            packageLpaInput = analysis.packageLpa?.toString().orEmpty(),
            location = analysis.location.orEmpty(),
            deadlineMillis = analysis.deadlineMillis,
            deadlineHasTime = analysis.deadlineHasTime,
            isDeadlineInPast = analysis.isDeadlineInPast,
            applyLink = analysis.applyLink.orEmpty(),
            selectionProcess = analysis.selectionProcess.orEmpty(),
            summary = analysis.summary,
            aiExtracted = true,
            aiConfidence = analysis.confidence,
            warnings = analysis.warnings,
            lowConfidenceFields = analysis.lowConfidenceFields
        )
    }

    fun updateReviewForm(transform: (ReviewFormState) -> ReviewFormState) {
        _reviewForm.update { current ->
            val updated = transform(current)
            updated.copy(validationErrors = FormValidationErrors())
        }
    }

    fun addBranchChip(branch: String) {
        val clean = branch.trim().take(50)
        if (clean.isEmpty()) return
        _reviewForm.update { current ->
            if (current.allowedBranches.size >= 30 || current.allowedBranches.any { it.equals(clean, ignoreCase = true) }) {
                current
            } else {
                current.copy(allowedBranches = current.allowedBranches + clean)
            }
        }
    }

    fun removeBranchChip(branch: String) {
        _reviewForm.update { current ->
            current.copy(allowedBranches = current.allowedBranches.filterNot { it == branch })
        }
    }

    fun rateAiExtraction(rating: AiFeedbackRating) {
        _reviewForm.update { it.copy(aiFeedbackSent = rating) }
        viewModelScope.launch {
            reportRepository.submitAiFeedback(
                opportunityId = _reviewForm.value.editingOpportunityId,
                rating = rating
            )
        }
    }

    fun submitReviewedOpportunity() {
        val form = _reviewForm.value
        val errors = NoticeValidator.validateReviewForm(
            companyName = form.companyName,
            role = form.role,
            minCgpaInput = form.minCgpaInput,
            packageLpaInput = form.packageLpaInput,
            graduationYearInput = form.graduationYearInput,
            applyLinkInput = form.applyLink,
            summary = form.summary
        )
        if (!errors.isValid) {
            _reviewForm.update { it.copy(validationErrors = errors) }
            return
        }

        val domainOpp = Opportunity(
            id = form.editingOpportunityId.orEmpty(),
            companyName = form.companyName.trim(),
            companyNameLower = form.companyName.trim().lowercase(),
            role = form.role.trim(),
            jobType = form.jobType,
            eligibilityText = form.eligibilityText.trim(),
            minCgpa = form.minCgpaInput.trim().toDoubleOrNull(),
            allowedBranches = form.allowedBranches,
            graduationYear = form.graduationYearInput.trim().toIntOrNull(),
            packageText = form.packageText.trim(),
            packageLpa = form.packageLpaInput.trim().toDoubleOrNull(),
            location = form.location.trim().takeIf { it.isNotEmpty() },
            deadlineMillis = form.deadlineMillis,
            deadlineHasTime = form.deadlineHasTime,
            applyLink = NoticeValidator.sanitizeHttpsUrl(form.applyLink),
            selectionProcess = form.selectionProcess.trim().takeIf { it.isNotEmpty() },
            summary = form.summary.trim(),
            aiExtracted = form.aiExtracted,
            aiConfidence = form.aiConfidence,
            status = OpportunityStatus.PENDING
        )

        viewModelScope.launch {
            _stepState.value = UploadStepState.Submitting(0.1f)
            if (!form.editingOpportunityId.isNullOrBlank()) {
                when (val updateRes = opportunityRepository.updatePendingOpportunity(domainOpp)) {
                    is AppResult.Success -> {
                        _stepState.value = UploadStepState.Success(
                            opportunityId = form.editingOpportunityId,
                            isEdit = true
                        )
                    }
                    is AppResult.Error -> {
                        _stepState.value = UploadStepState.Error(updateRes.message, canFillManually = true)
                    }
                }
            } else {
                val (uri, fileName, mimeType) = when (val input = pickedInput) {
                    is NoticeInput.Image -> Triple<Uri?, String?, String?>(input.uri, input.displayName, "image/jpeg")
                    is NoticeInput.Pdf -> Triple<Uri?, String?, String?>(input.uri, input.displayName, "application/pdf")
                    is NoticeInput.Document -> Triple<Uri?, String?, String?>(input.uri, input.displayName, input.mimeType)
                    is NoticeInput.PastedText, null -> Triple(null, null, "text/plain")
                }

                val submitRes = opportunityRepository.submitOpportunity(
                    opportunity = domainOpp,
                    sourceUri = uri,
                    sourceFileName = fileName,
                    sourceMimeType = mimeType,
                    onUploadProgress = { progress ->
                        _stepState.value = UploadStepState.Submitting(progress)
                    }
                )
                if (submitRes.isSuccess) {
                    _stepState.value = UploadStepState.Success(
                        opportunityId = submitRes.getOrDefault(""),
                        isEdit = false
                    )
                } else {
                    _stepState.value = UploadStepState.Error(
                        message = submitRes.exceptionOrNull()?.localizedMessage ?: "Failed to submit notice",
                        canFillManually = true
                    )
                }
            }
        }
    }

    fun resetUploadFlow() {
        analysisJob?.cancel()
        pickedInput = null
        _reviewForm.value = ReviewFormState()
        _stepState.value = UploadStepState.Idle
    }
}

package `in`.cloudignite.placeverify.feature.upload

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.DateUtils
import `in`.cloudignite.placeverify.data.ai.FileTextExtractor
import `in`.cloudignite.placeverify.domain.model.AiFeedbackRating
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.NoticeField
import `in`.cloudignite.placeverify.domain.model.NoticeInput
import `in`.cloudignite.placeverify.ui.components.AiDisclaimerBanner
import `in`.cloudignite.placeverify.ui.theme.PendingAmber
import `in`.cloudignite.placeverify.ui.theme.VerifiedGreen
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadScreen(
    stepState: UploadStepState,
    reviewForm: ReviewFormState,
    onSourceSelected: (NoticeInput) -> Unit,
    onAnalyzeNotice: () -> Unit,
    onRetryAnalysis: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onProceedToManualReview: () -> Unit,
    onUpdateReviewForm: ((ReviewFormState) -> ReviewFormState) -> Unit,
    onAddBranchChip: (String) -> Unit,
    onRemoveBranchChip: (String) -> Unit,
    onRateAiExtraction: (AiFeedbackRating) -> Unit,
    onSubmitOpportunity: () -> Unit,
    onResetFlow: () -> Unit,
    onOpenMyUploads: () -> Unit
) {
    val context = LocalContext.current
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var pastedTextDraft by rememberSaveable { mutableStateOf("") }
    var showPasteBox by rememberSaveable { mutableStateOf(false) }

    // Camera via FileProvider (no CAMERA permission required)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraTempUri
        if (success && uri != null) {
            val (name, size) = queryUriNameAndSize(context, uri, "camera_notice.jpg")
            onSourceSelected(NoticeInput.Image(uri, name, size))
        }
    }

    // Android Photo Picker (no storage permission required)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val (name, size) = queryUriNameAndSize(context, uri, "notice_image.jpg")
            onSourceSelected(NoticeInput.Image(uri, name, size))
        }
    }

    // Document Picker for PDF, DOCX, and TXT
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val (name, size) = queryUriNameAndSize(context, uri, "notice_document")
            val mimeType = context.contentResolver.getType(uri).orEmpty()
            if (mimeType == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)) {
                onSourceSelected(NoticeInput.Pdf(uri, name, size))
            } else {
                onSourceSelected(NoticeInput.Document(uri, name, mimeType, size))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.upload_title)) },
                actions = {
                    if (stepState !is UploadStepState.Idle && stepState !is UploadStepState.PickSource) {
                        TextButton(
                            onClick = onResetFlow,
                            modifier = Modifier.testTag("upload_start_over_button")
                        ) {
                            Text("Start Over")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Privacy Warning Banner
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.PrivacyTip,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.upload_privacy_warning),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            when (stepState) {
                is UploadStepState.Idle, is UploadStepState.PickSource -> {
                    SourcePickerContent(
                        showPasteBox = showPasteBox,
                        pastedText = pastedTextDraft,
                        onTogglePasteBox = { showPasteBox = !showPasteBox },
                        onPastedTextChange = { pastedTextDraft = it.take(FileTextExtractor.MAX_TEXT_LENGTH) },
                        onLaunchCamera = {
                            val uri = createCameraCacheUri(context)
                            if (uri != null) {
                                cameraTempUri = uri
                                cameraLauncher.launch(uri)
                            }
                        },
                        onLaunchGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onLaunchDocument = {
                            documentLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "text/plain"
                                )
                            )
                        },
                        onConfirmPastedText = {
                            onSourceSelected(NoticeInput.PastedText(pastedTextDraft))
                        },
                        onFillManually = onProceedToManualReview
                    )
                }

                is UploadStepState.Preview -> {
                    PreviewStepContent(
                        input = stepState.input,
                        onAnalyzeWithAi = onAnalyzeNotice,
                        onFillManually = onProceedToManualReview,
                        onChangeSource = onResetFlow
                    )
                }

                is UploadStepState.Analyzing -> {
                    AnalyzingStepContent(
                        stepIndex = stepState.stepIndex,
                        stepMessage = stepState.stepMessage,
                        onCancel = onCancelAnalysis
                    )
                }

                is UploadStepState.NotANotice -> {
                    NotANoticeStepContent(
                        onRetryNewSource = onResetFlow,
                        onProceedAnyway = onProceedToManualReview
                    )
                }

                is UploadStepState.Review -> {
                    ReviewFormContent(
                        form = reviewForm,
                        onUpdateForm = onUpdateReviewForm,
                        onAddBranch = onAddBranchChip,
                        onRemoveBranch = onRemoveBranchChip,
                        onRateAi = onRateAiExtraction,
                        onSubmit = onSubmitOpportunity
                    )
                }

                is UploadStepState.Submitting -> {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Submitting placement notice for verification…",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { stepState.uploadProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                is UploadStepState.Success -> {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_success_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = VerifiedGreen,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.upload_success_title),
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.upload_success_body),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedButton(
                                    onClick = onResetFlow,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Upload Another")
                                }
                                Button(
                                    onClick = {
                                        onResetFlow()
                                        onOpenMyUploads()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("view_my_uploads_button")
                                ) {
                                    Text("My Uploads")
                                }
                            }
                        }
                    }
                }

                is UploadStepState.Error -> {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stepState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = onRetryAnalysis,
                                    modifier = Modifier.testTag("error_retry_analysis_button")
                                ) {
                                    Text(text = stringResource(R.string.retry))
                                }
                                if (stepState.canFillManually) {
                                    Button(
                                        onClick = onProceedToManualReview,
                                        modifier = Modifier.testTag("error_fill_manually_button")
                                    ) {
                                        Text(text = stringResource(R.string.fill_manually))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourcePickerContent(
    showPasteBox: Boolean,
    pastedText: String,
    onTogglePasteBox: () -> Unit,
    onPastedTextChange: (String) -> Unit,
    onLaunchCamera: () -> Unit,
    onLaunchGallery: () -> Unit,
    onLaunchDocument: () -> Unit,
    onConfirmPastedText: () -> Unit,
    onFillManually: () -> Unit
) {
    Text(
        text = "Select a Notice Source",
        style = MaterialTheme.typography.titleLarge
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SourceOptionCard(
            icon = Icons.Default.CameraAlt,
            title = stringResource(R.string.source_camera),
            subtitle = "Photo of notice board",
            onClick = onLaunchCamera,
            modifier = Modifier
                .weight(1f)
                .testTag("source_camera_button")
        )
        SourceOptionCard(
            icon = Icons.Default.Image,
            title = stringResource(R.string.source_gallery),
            subtitle = "Screenshot / image",
            onClick = onLaunchGallery,
            modifier = Modifier
                .weight(1f)
                .testTag("source_gallery_button")
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SourceOptionCard(
            icon = Icons.Default.Description,
            title = stringResource(R.string.source_document),
            subtitle = "Up to 10 MB",
            onClick = onLaunchDocument,
            modifier = Modifier
                .weight(1f)
                .testTag("source_document_button")
        )
        SourceOptionCard(
            icon = Icons.Default.ContentPaste,
            title = stringResource(R.string.source_paste),
            subtitle = "WhatsApp / email text",
            onClick = onTogglePasteBox,
            modifier = Modifier
                .weight(1f)
                .testTag("source_paste_button")
        )
    }

    if (showPasteBox) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = pastedText,
                    onValueChange = onPastedTextChange,
                    label = { Text(text = stringResource(R.string.paste_notice_hint)) },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_notice_input")
                )
                Text(
                    text = "${pastedText.length} / 20,000 chars",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onConfirmPastedText,
                    enabled = pastedText.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_paste_button")
                ) {
                    Text("Continue with Pasted Notice")
                }
            }
        }
    }

    OutlinedButton(
        onClick = onFillManually,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("skip_to_manual_review_button")
    ) {
        Text(text = stringResource(R.string.fill_manually))
    }
}

@Composable
private fun SourceOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PreviewStepContent(
    input: NoticeInput,
    onAnalyzeWithAi: () -> Unit,
    onFillManually: () -> Unit,
    onChangeSource: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Selected Notice Preview",
                style = MaterialTheme.typography.titleLarge
            )
            when (input) {
                is NoticeInput.Image -> {
                    Text("Image: ${input.displayName} (${FileTextExtractor.formatFileSize(input.sizeBytes)})")
                }
                is NoticeInput.Pdf -> {
                    Text("PDF Document: ${input.displayName} (${FileTextExtractor.formatFileSize(input.sizeBytes)})")
                }
                is NoticeInput.Document -> {
                    Text("Document: ${input.displayName} (${FileTextExtractor.formatFileSize(input.sizeBytes)})")
                }
                is NoticeInput.PastedText -> {
                    Text(
                        text = input.text.take(400) + if (input.text.length > 400) "…" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onAnalyzeWithAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("analyze_with_ai_button")
            ) {
                Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.analyze_with_ai))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onChangeSource,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Change Source")
                }
                OutlinedButton(
                    onClick = onFillManually,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.fill_manually))
                }
            }
        }
    }
}

@Composable
private fun AnalyzingStepContent(
    stepIndex: Int,
    stepMessage: String,
    onCancel: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analyzing_progress_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = "Step $stepIndex of 3",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stepMessage,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            LinearProgressIndicator(
                progress = { (stepIndex / 3f).coerceIn(0.2f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_analysis_button")
            ) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    }
}

@Composable
private fun NotANoticeStepContent(
    onRetryNewSource: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.not_a_notice_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = stringResource(R.string.not_a_notice_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onRetryNewSource,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.retry))
                }
                Button(
                    onClick = onProceedAnyway,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.fill_manually))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReviewFormContent(
    form: ReviewFormState,
    onUpdateForm: ((ReviewFormState) -> ReviewFormState) -> Unit,
    onAddBranch: (String) -> Unit,
    onRemoveBranch: (String) -> Unit,
    onRateAi: (AiFeedbackRating) -> Unit,
    onSubmit: () -> Unit
) {
    var branchDraft by rememberSaveable { mutableStateOf("") }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    Text(
        text = stringResource(R.string.review_form_title),
        style = MaterialTheme.typography.titleLarge
    )

    if (form.aiExtracted) {
        AiDisclaimerBanner()
    }

    if (form.warnings.isNotEmpty()) {
        Surface(
            color = PendingAmber.copy(alpha = 0.16f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "AI Extraction Notes:",
                    style = MaterialTheme.typography.labelLarge,
                    color = PendingAmber,
                    fontWeight = FontWeight.SemiBold
                )
                form.warnings.forEach { warn ->
                    Text(
                        text = "• $warn",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }

    // Company Name*
    LowConfidenceHintIfFlagged(NoticeField.COMPANY_NAME in form.lowConfidenceFields)
    OutlinedTextField(
        value = form.companyName,
        onValueChange = { value -> onUpdateForm { it.copy(companyName = value) } },
        label = { Text("Company Name *") },
        isError = form.validationErrors.companyNameError != null,
        supportingText = form.validationErrors.companyNameError?.let { err -> { Text(err) } },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_company_input")
    )

    // Role*
    LowConfidenceHintIfFlagged(NoticeField.ROLE in form.lowConfidenceFields)
    OutlinedTextField(
        value = form.role,
        onValueChange = { value -> onUpdateForm { it.copy(role = value) } },
        label = { Text("Role / Job Title *") },
        isError = form.validationErrors.roleError != null,
        supportingText = form.validationErrors.roleError?.let { err -> { Text(err) } },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_role_input")
    )

    // Job Type Selector
    Text(
        text = "Job Type",
        style = MaterialTheme.typography.labelLarge
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        JobType.entries.forEach { jt ->
            FilterChip(
                selected = form.jobType == jt,
                onClick = { onUpdateForm { it.copy(jobType = jt) } },
                label = { Text(jt.displayLabel) }
            )
        }
    }

    // Package Text & LPA
    LowConfidenceHintIfFlagged(
        NoticeField.PACKAGE_TEXT in form.lowConfidenceFields ||
            NoticeField.PACKAGE_LPA in form.lowConfidenceFields
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = form.packageText,
            onValueChange = { value -> onUpdateForm { it.copy(packageText = value) } },
            label = { Text("Compensation (e.g. 12 LPA)") },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("review_package_text_input")
        )
        OutlinedTextField(
            value = form.packageLpaInput,
            onValueChange = { value -> onUpdateForm { it.copy(packageLpaInput = value) } },
            label = { Text("CTC (LPA)") },
            isError = form.validationErrors.packageLpaError != null,
            supportingText = form.validationErrors.packageLpaError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .weight(0.7f)
                .testTag("review_package_lpa_input")
        )
    }

    // Eligibility Text, Min CGPA & Batch Year
    LowConfidenceHintIfFlagged(
        NoticeField.ELIGIBILITY_TEXT in form.lowConfidenceFields ||
            NoticeField.MIN_CGPA in form.lowConfidenceFields
    )
    OutlinedTextField(
        value = form.eligibilityText,
        onValueChange = { value -> onUpdateForm { it.copy(eligibilityText = value) } },
        label = { Text("Eligibility Criteria") },
        minLines = 2,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_eligibility_input")
    )

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = form.minCgpaInput,
            onValueChange = { value -> onUpdateForm { it.copy(minCgpaInput = value) } },
            label = { Text("Min CGPA (0–10)") },
            isError = form.validationErrors.minCgpaError != null,
            supportingText = form.validationErrors.minCgpaError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("review_min_cgpa_input")
        )
        OutlinedTextField(
            value = form.graduationYearInput,
            onValueChange = { value -> onUpdateForm { it.copy(graduationYearInput = value) } },
            label = { Text("Batch Year (e.g. 2027)") },
            isError = form.validationErrors.graduationYearError != null,
            supportingText = form.validationErrors.graduationYearError?.let { err -> { Text(err) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("review_grad_year_input")
        )
    }

    // Allowed Branches Chips
    Text(
        text = "Allowed Branches",
        style = MaterialTheme.typography.labelLarge
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        form.allowedBranches.forEach { branch ->
            InputChip(
                selected = true,
                onClick = { onRemoveBranch(branch) },
                label = { Text(branch) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove $branch",
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = branchDraft,
            onValueChange = { branchDraft = it },
            label = { Text("Add Branch (e.g. CSE, ECE)") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
            onClick = {
                onAddBranch(branchDraft)
                branchDraft = ""
            }
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Add branch")
        }
    }

    // Location & Deadline DatePicker
    OutlinedTextField(
        value = form.location,
        onValueChange = { value -> onUpdateForm { it.copy(location = value) } },
        label = { Text("Location (e.g. Bengaluru / Remote)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    LowConfidenceHintIfFlagged(NoticeField.DEADLINE in form.lowConfidenceFields || form.isDeadlineInPast)
    OutlinedButton(
        onClick = { showDatePicker = true },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_deadline_picker_button")
    ) {
        Icon(imageVector = Icons.Default.CalendarMonth, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (form.deadlineMillis != null) {
                "Deadline: ${DateUtils.formatDeadline(form.deadlineMillis, form.deadlineHasTime)}"
            } else {
                "Select Application Deadline Date"
            }
        )
    }

    // Apply Link (HTTPS only)
    LowConfidenceHintIfFlagged(NoticeField.APPLY_LINK in form.lowConfidenceFields)
    OutlinedTextField(
        value = form.applyLink,
        onValueChange = { value -> onUpdateForm { it.copy(applyLink = value) } },
        label = { Text("Official Apply Link (https:// only)") },
        isError = form.validationErrors.applyLinkError != null,
        supportingText = form.validationErrors.applyLinkError?.let { err -> { Text(err) } },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_apply_link_input")
    )

    // Selection Process
    OutlinedTextField(
        value = form.selectionProcess,
        onValueChange = { value -> onUpdateForm { it.copy(selectionProcess = value) } },
        label = { Text("Selection Process") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    // AI Summary* + Thumbs Up/Down
    LowConfidenceHintIfFlagged(NoticeField.SUMMARY in form.lowConfidenceFields)
    OutlinedTextField(
        value = form.summary,
        onValueChange = { value -> onUpdateForm { it.copy(summary = value) } },
        label = { Text("Student Summary *") },
        isError = form.validationErrors.summaryError != null,
        supportingText = form.validationErrors.summaryError?.let { err -> { Text(err) } },
        minLines = 3,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("review_summary_input")
    )

    if (form.aiExtracted) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (form.aiFeedbackSent != null) {
                    "AI extraction rated (${form.aiFeedbackSent.name})"
                } else {
                    "Rate AI extraction accuracy:"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row {
                IconButton(
                    onClick = { onRateAi(AiFeedbackRating.UP) },
                    enabled = form.aiFeedbackSent == null
                ) {
                    Icon(imageVector = Icons.Default.ThumbUpOffAlt, contentDescription = "Rate AI thumbs up")
                }
                IconButton(
                    onClick = { onRateAi(AiFeedbackRating.DOWN) },
                    enabled = form.aiFeedbackSent == null
                ) {
                    Icon(imageVector = Icons.Default.ThumbDownOffAlt, contentDescription = "Rate AI thumbs down")
                }
            }
        }
    }

    Button(
        onClick = onSubmit,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("submit_review_button")
    ) {
        Text(
            text = stringResource(R.string.submit_for_verification),
            style = MaterialTheme.typography.titleMedium
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = form.deadlineMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selected = pickerState.selectedDateMillis
                        if (selected != null) {
                            onUpdateForm {
                                it.copy(
                                    deadlineMillis = selected,
                                    isDeadlineInPast = selected < System.currentTimeMillis()
                                )
                            }
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun LowConfidenceHintIfFlagged(isFlagged: Boolean) {
    if (!isFlagged) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.WarningAmber,
            contentDescription = null,
            tint = PendingAmber,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.please_check_hint),
            style = MaterialTheme.typography.labelMedium,
            color = PendingAmber,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun createCameraCacheUri(context: Context): Uri? {
    return try {
        val dir = File(context.cacheDir, "notices").apply { mkdirs() }
        val file = File(dir, "notice_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }
}

private fun queryUriNameAndSize(
    context: Context,
    uri: Uri,
    fallbackName: String
): Pair<String, Long> {
    var displayName = fallbackName
    var sizeBytes = 0L
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) {
                    displayName = cursor.getString(nameIdx) ?: fallbackName
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
    } catch (_: Exception) {
    }
    return displayName to sizeBytes
}

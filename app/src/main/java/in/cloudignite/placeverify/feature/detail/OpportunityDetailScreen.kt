package `in`.cloudignite.placeverify.feature.detail

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDownOffAlt
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.DateUtils
import `in`.cloudignite.placeverify.core.common.NoticeValidator
import `in`.cloudignite.placeverify.data.repository.OpportunityRepository
import `in`.cloudignite.placeverify.domain.model.AiFeedbackRating
import `in`.cloudignite.placeverify.domain.model.EligibilityMatch
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.OpportunityStatus
import `in`.cloudignite.placeverify.domain.model.ReportReason
import `in`.cloudignite.placeverify.domain.model.UserProfile
import `in`.cloudignite.placeverify.feature.auth.openCustomTab
import `in`.cloudignite.placeverify.ui.components.AiDisclaimerBanner
import `in`.cloudignite.placeverify.ui.components.CompanyAvatar
import `in`.cloudignite.placeverify.ui.components.CompensationChip
import `in`.cloudignite.placeverify.ui.components.DeadlineBadge
import `in`.cloudignite.placeverify.ui.components.ErrorStateView
import `in`.cloudignite.placeverify.ui.components.InfoChip
import `in`.cloudignite.placeverify.ui.components.StatusChip
import `in`.cloudignite.placeverify.ui.theme.HeroBannerGradient
import `in`.cloudignite.placeverify.ui.theme.PendingAmber
import `in`.cloudignite.placeverify.ui.theme.UrgentRed
import `in`.cloudignite.placeverify.ui.theme.VerifiedGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OpportunityDetailScreen(
    opportunityId: String,
    cachedOpportunity: Opportunity?,
    opportunityRepository: OpportunityRepository,
    userProfile: UserProfile?,
    currentUserId: String,
    isSaved: Boolean,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onToggleSave: (Opportunity, Boolean) -> Unit,
    onSubmitReport: (String, ReportReason, String?) -> Unit,
    onSubmitAiFeedback: (String, AiFeedbackRating) -> Unit,
    onApproveAdmin: (String) -> Unit,
    onRejectAdmin: (String, String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var opportunity by remember(opportunityId, cachedOpportunity) {
        mutableStateOf(cachedOpportunity)
    }
    var isLoading by remember(opportunityId) { mutableStateOf(cachedOpportunity == null) }
    var errorMessage by remember(opportunityId) { mutableStateOf<String?>(null) }

    var showApplyConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showReportDialog by rememberSaveable { mutableStateOf(false) }
    var showAdminRejectDialog by rememberSaveable { mutableStateOf(false) }
    var feedbackSubmitted by rememberSaveable { mutableStateOf<AiFeedbackRating?>(null) }

    LaunchedEffect(opportunityId) {
        if (opportunity == null) {
            isLoading = true
            val res = opportunityRepository.getOpportunityById(opportunityId)
            if (res.isSuccess) {
                opportunity = res.getOrNull()
                errorMessage = null
            } else {
                errorMessage = res.exceptionOrNull()?.localizedMessage ?: "Could not load opportunity details."
            }
            isLoading = false
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    val currentOpp = opportunity
                    if (currentOpp != null) {
                        IconButton(
                            onClick = { onToggleSave(currentOpp, isSaved) },
                            modifier = Modifier.testTag("detail_save_button")
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.save_opportunity),
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareText = buildString {
                                    append("${currentOpp.companyName} — ${currentOpp.role}\n")
                                    if (currentOpp.packageText.isNotBlank()) {
                                        append("Package: ${currentOpp.packageText}\n")
                                    }
                                    append("Deadline: ${DateUtils.formatDeadline(currentOpp.deadlineMillis, currentOpp.deadlineHasTime)}\n")
                                    append("\nSummary: ${currentOpp.summary}\n")
                                    if (!currentOpp.applyLink.isNullOrBlank()) {
                                        append("\nApply: ${currentOpp.applyLink}")
                                    }
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Opportunity"))
                            },
                            modifier = Modifier.testTag("detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = stringResource(R.string.share_opportunity)
                            )
                        }
                        IconButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier.testTag("detail_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = stringResource(R.string.report_opportunity)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            errorMessage != null || opportunity == null -> {
                ErrorStateView(
                    message = errorMessage ?: "Opportunity not found",
                    onRetry = onBack,
                    modifier = Modifier.padding(innerPadding)
                )
            }
            else -> {
                val opp = opportunity!!
                val eligibilityMatch = opp.evaluateEligibility(userProfile)
                val validHttpsLink = NoticeValidator.sanitizeHttpsUrl(opp.applyLink)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Executive Hero Dossier Card
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            // Top Accent Strip
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .background(HeroBannerGradient)
                            )
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CompanyAvatar(
                                        companyName = opp.companyName,
                                        size = 60.dp
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = opp.companyName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (opp.status == OpportunityStatus.VERIFIED) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Verified,
                                                    contentDescription = "Verified",
                                                    tint = VerifiedGreen,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = opp.role,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusChip(status = opp.status)
                                    if (opp.packageText.isNotBlank()) {
                                        CompensationChip(label = opp.packageText)
                                    }
                                    DeadlineBadge(deadlineMillis = opp.deadlineMillis)
                                }

                                if ((opp.createdBy == currentUserId || isAdmin) &&
                                    opp.status == OpportunityStatus.REJECTED &&
                                    !opp.rejectionReason.isNullOrBlank()
                                ) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Rejection reason: ${opp.rejectionReason}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Eligibility Match Banner (when profile has CGPA/branch/batch)
                    if (eligibilityMatch != null) {
                        val (bg, fg, icon, textRes) = when (eligibilityMatch) {
                            EligibilityMatch.ELIGIBLE -> Quadruple(
                                VerifiedGreen.copy(alpha = 0.12f),
                                VerifiedGreen,
                                Icons.Default.CheckCircle,
                                R.string.eligibility_match_eligible
                            )
                            EligibilityMatch.CHECK_MANUALLY -> Quadruple(
                                PendingAmber.copy(alpha = 0.14f),
                                PendingAmber,
                                Icons.Default.Info,
                                R.string.eligibility_match_check
                            )
                            EligibilityMatch.INELIGIBLE -> Quadruple(
                                UrgentRed.copy(alpha = 0.12f),
                                UrgentRed,
                                Icons.Default.Warning,
                                R.string.eligibility_match_ineligible
                            )
                        }
                        Surface(
                            color = bg,
                            contentColor = fg,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, fg.copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("eligibility_match_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = icon, contentDescription = null)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(textRes),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Bento-Style Key Facts Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoMetricTile(
                            icon = Icons.Outlined.Payments,
                            label = stringResource(R.string.fact_package),
                            value = opp.packageText.ifBlank { "Not specified" },
                            modifier = Modifier.weight(1f)
                        )
                        BentoMetricTile(
                            icon = Icons.Outlined.LocationOn,
                            label = stringResource(R.string.fact_location),
                            value = opp.location?.takeIf { it.isNotBlank() } ?: "Multiple / TBD",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BentoMetricTile(
                            icon = Icons.Outlined.School,
                            label = stringResource(R.string.fact_batch),
                            value = opp.graduationYear?.let { "$it Batch" } ?: "Open Batch",
                            modifier = Modifier.weight(1f)
                        )
                        BentoMetricTile(
                            icon = Icons.Outlined.CalendarToday,
                            label = stringResource(R.string.fact_deadline),
                            value = DateUtils.formatDeadline(opp.deadlineMillis, opp.deadlineHasTime),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Detailed Eligibility & Branches Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            FactRow(
                                label = stringResource(R.string.fact_eligibility),
                                value = opp.eligibilityText.ifBlank { "Refer to official notice" }
                            )
                            if (opp.allowedBranches.isNotEmpty()) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                                Text(
                                    text = stringResource(R.string.fact_branches),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    opp.allowedBranches.forEach { branch ->
                                        InfoChip(
                                            icon = Icons.Outlined.School,
                                            label = branch
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // AI Summary Card with Disclaimer & Thumbs Up/Down Feedback
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.ai_summary_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            AiDisclaimerBanner()
                            Text(
                                text = opp.summary,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (feedbackSubmitted != null) {
                                        "Thank you for rating this AI summary!"
                                    } else {
                                        "Was this AI summary accurate?"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            feedbackSubmitted = AiFeedbackRating.UP
                                            onSubmitAiFeedback(opp.id, AiFeedbackRating.UP)
                                        },
                                        enabled = feedbackSubmitted == null,
                                        modifier = Modifier.testTag("ai_feedback_up_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ThumbUpOffAlt,
                                            contentDescription = "Helpful AI summary"
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            feedbackSubmitted = AiFeedbackRating.DOWN
                                            onSubmitAiFeedback(opp.id, AiFeedbackRating.DOWN)
                                        },
                                        enabled = feedbackSubmitted == null,
                                        modifier = Modifier.testTag("ai_feedback_down_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ThumbDownOffAlt,
                                            contentDescription = "Inaccurate AI summary"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Selection Process Timeline Card
                    if (!opp.selectionProcess.isNullOrBlank()) {
                        val stages = opp.selectionProcess
                            .split(Regex("[,•\\n]+"))
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.selection_process_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (stages.size >= 2) {
                                    stages.forEachIndexed { idx, stage ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "${idx + 1}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = stage,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = opp.selectionProcess,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                            }
                        }
                    }

                    // Apply Button (HTTPS only, shows confirmation dialog)
                    if (validHttpsLink != null) {
                        Button(
                            onClick = { showApplyConfirmDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("apply_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.apply_now),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    // Admin Moderation Controls if viewer is Admin & opportunity is PENDING / UNDER_REVIEW
                    if (isAdmin && (opp.status == OpportunityStatus.PENDING || opp.status == OpportunityStatus.UNDER_REVIEW)) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Moderator Actions",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = { showAdminRejectDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_reject_button")
                                    ) {
                                        Text("Reject")
                                    }
                                    Button(
                                        onClick = { onApproveAdmin(opp.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_approve_button")
                                    ) {
                                        Text("Approve & Verify")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }

                // Leaving PlaceVerify Apply Confirmation Dialog
                if (showApplyConfirmDialog && validHttpsLink != null) {
                    AlertDialog(
                        onDismissRequest = { showApplyConfirmDialog = false },
                        title = { Text(text = stringResource(R.string.leaving_app_title)) },
                        text = {
                            Text(text = stringResource(R.string.leaving_app_body, validHttpsLink))
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showApplyConfirmDialog = false
                                    openCustomTab(context, validHttpsLink)
                                },
                                modifier = Modifier.testTag("confirm_open_link_button")
                            ) {
                                Text(text = stringResource(R.string.open_link))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showApplyConfirmDialog = false }) {
                                Text(text = stringResource(R.string.cancel))
                            }
                        }
                    )
                }

                // Report Opportunity Dialog
                if (showReportDialog) {
                    var selectedReason by rememberSaveable { mutableStateOf(ReportReason.INCORRECT) }
                    var reportDetails by rememberSaveable { mutableStateOf("") }

                    AlertDialog(
                        onDismissRequest = { showReportDialog = false },
                        title = { Text(text = stringResource(R.string.report_dialog_title)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ReportReason.entries.forEach { reason ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        RadioButton(
                                            selected = selectedReason == reason,
                                            onClick = { selectedReason = reason }
                                        )
                                        Text(
                                            text = reason.displayLabel,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = reportDetails,
                                    onValueChange = { reportDetails = it.take(500) },
                                    label = { Text(text = stringResource(R.string.report_details_hint)) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showReportDialog = false
                                    onSubmitReport(opp.id, selectedReason, reportDetails)
                                },
                                modifier = Modifier.testTag("submit_report_button")
                            ) {
                                Text(text = stringResource(R.string.submit_report))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showReportDialog = false }) {
                                Text(text = stringResource(R.string.cancel))
                            }
                        }
                    )
                }

                // Admin Reject Reason Dialog
                if (showAdminRejectDialog) {
                    var rejectReason by rememberSaveable { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { showAdminRejectDialog = false },
                        title = { Text("Reject Opportunity") },
                        text = {
                            OutlinedTextField(
                                value = rejectReason,
                                onValueChange = { rejectReason = it.take(400) },
                                label = { Text("Reason for rejection") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showAdminRejectDialog = false
                                    onRejectAdmin(opp.id, rejectReason)
                                }
                            ) {
                                Text("Confirm Reject")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showAdminRejectDialog = false }) {
                                Text(text = stringResource(R.string.cancel))
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

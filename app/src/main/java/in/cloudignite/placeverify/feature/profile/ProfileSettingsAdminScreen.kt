package `in`.cloudignite.placeverify.feature.profile

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import `in`.cloudignite.placeverify.ui.theme.HeroBannerGradient
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.cloudignite.placeverify.BuildConfig
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.UiState
import `in`.cloudignite.placeverify.data.repository.OpportunityRepository
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.OpportunityStatus
import `in`.cloudignite.placeverify.domain.model.ThemePreference
import `in`.cloudignite.placeverify.domain.model.UserProfile
import `in`.cloudignite.placeverify.feature.auth.openCustomTab
import `in`.cloudignite.placeverify.ui.components.CompanyAvatar
import `in`.cloudignite.placeverify.ui.components.EmptyStateView
import `in`.cloudignite.placeverify.ui.components.StatusChip
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class ProfileSubScreen {
    MAIN_PROFILE,
    MY_UPLOADS,
    SETTINGS,
    ADMIN_MODERATION
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsAdminContainer(
    userProfile: UserProfile?,
    fallbackDisplayName: String,
    fallbackEmail: String,
    myUploadsState: UiState<List<Opportunity>>,
    isAdmin: Boolean,
    themePreference: ThemePreference,
    opportunityRepository: OpportunityRepository,
    initialSubScreen: ProfileSubScreen = ProfileSubScreen.MAIN_PROFILE,
    onUpdateProfile: (String, String?, String?, Double?, Int?) -> Unit,
    onUpdateNotificationPrefs: (Boolean, Boolean) -> Unit,
    onUpdateTheme: (ThemePreference) -> Unit,
    onOpenOpportunity: (String) -> Unit,
    onEditPendingOpportunity: (Opportunity) -> Unit,
    onDeletePendingOpportunity: (String) -> Unit,
    onApproveAdmin: (String) -> Unit,
    onRejectAdmin: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSeedSampleDrives: () -> Unit = {}
) {
    var currentSubScreen by rememberSaveable { mutableStateOf(initialSubScreen) }
    var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }

    if (currentSubScreen != ProfileSubScreen.MAIN_PROFILE) {
        BackHandler { currentSubScreen = ProfileSubScreen.MAIN_PROFILE }
    }

    when (currentSubScreen) {
        ProfileSubScreen.MAIN_PROFILE -> {
            val name = userProfile?.displayName?.ifBlank { fallbackDisplayName } ?: fallbackDisplayName.ifBlank { "Student" }
            val email = userProfile?.email?.ifBlank { fallbackEmail } ?: fallbackEmail

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(text = stringResource(R.string.profile_title)) },
                        actions = {
                            IconButton(
                                onClick = { currentSubScreen = ProfileSubScreen.SETTINGS },
                                modifier = Modifier.testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = stringResource(R.string.settings_title)
                                )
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
                    // Executive Campus Placement Pass Card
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
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(HeroBannerGradient)
                                    .padding(20.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CompanyAvatar(
                                        companyName = name,
                                        size = 58.dp
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "CAMPUS PLACEMENT PASS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF5EEAD4),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White
                                        )
                                        Text(
                                            text = email,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.8f)
                                        )
                                    }
                                    IconButton(
                                        onClick = { showEditProfileDialog = true },
                                        modifier = Modifier.testTag("edit_profile_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = stringResource(R.string.edit_profile),
                                            tint = Color.White
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ProfileMetricRow("College / Institute", userProfile?.college ?: "Tap Edit to add college")
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                ProfileMetricRow("Branch / Dept", userProfile?.branch ?: "Tap Edit to add branch")
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                ProfileMetricRow("Current CGPA", userProfile?.cgpa?.toString() ?: "Tap Edit to add CGPA")
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                ProfileMetricRow("Graduation Batch", userProfile?.graduationYear?.toString() ?: "Tap Edit to add batch year")
                            }
                        }
                    }

                    // Action Shortcuts
                    OutlinedButton(
                        onClick = { currentSubScreen = ProfileSubScreen.MY_UPLOADS },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("open_my_uploads_button")
                    ) {
                        Icon(imageVector = Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = stringResource(R.string.my_uploads))
                    }

                    if (isAdmin) {
                        Button(
                            onClick = { currentSubScreen = ProfileSubScreen.ADMIN_MODERATION },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("open_admin_moderation_button")
                        ) {
                            Icon(imageVector = Icons.Default.AdminPanelSettings, contentDescription = null)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(text = stringResource(R.string.admin_moderation_title))
                        }
                    }

                    OutlinedButton(
                        onClick = { currentSubScreen = ProfileSubScreen.SETTINGS },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Settings, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = stringResource(R.string.settings_title))
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(text = stringResource(R.string.sign_out))
                    }
                }
            }
        }

        ProfileSubScreen.MY_UPLOADS -> {
            MyUploadsScreen(
                uploadsState = myUploadsState,
                onBack = { currentSubScreen = ProfileSubScreen.MAIN_PROFILE },
                onOpenOpportunity = onOpenOpportunity,
                onEditOpportunity = onEditPendingOpportunity,
                onDeleteOpportunity = onDeletePendingOpportunity
            )
        }

        ProfileSubScreen.SETTINGS -> {
            SettingsSubScreen(
                userProfile = userProfile,
                themePreference = themePreference,
                onBack = { currentSubScreen = ProfileSubScreen.MAIN_PROFILE },
                onUpdateNotificationPrefs = onUpdateNotificationPrefs,
                onUpdateTheme = onUpdateTheme,
                onRequestDeleteAccount = { showDeleteAccountDialog = true },
                onSeedSampleDrives = onSeedSampleDrives
            )
        }

        ProfileSubScreen.ADMIN_MODERATION -> {
            AdminModerationSubScreen(
                opportunityRepository = opportunityRepository,
                onBack = { currentSubScreen = ProfileSubScreen.MAIN_PROFILE },
                onOpenOpportunity = onOpenOpportunity,
                onApprove = onApproveAdmin,
                onReject = onRejectAdmin
            )
        }
    }

    if (showEditProfileDialog) {
        var nameInput by rememberSaveable { mutableStateOf(userProfile?.displayName ?: fallbackDisplayName) }
        var collegeInput by rememberSaveable { mutableStateOf(userProfile?.college.orEmpty()) }
        var branchInput by rememberSaveable { mutableStateOf(userProfile?.branch.orEmpty()) }
        var cgpaInput by rememberSaveable { mutableStateOf(userProfile?.cgpa?.toString().orEmpty()) }
        var yearInput by rememberSaveable { mutableStateOf(userProfile?.graduationYear?.toString().orEmpty()) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text(text = stringResource(R.string.edit_profile)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it.take(100) },
                        label = { Text("Full Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = collegeInput,
                        onValueChange = { collegeInput = it.take(150) },
                        label = { Text("College / University") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = branchInput,
                        onValueChange = { branchInput = it.take(100) },
                        label = { Text("Branch (e.g. CSE, ECE, IT)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = cgpaInput,
                        onValueChange = { cgpaInput = it.take(5) },
                        label = { Text("CGPA (0.0 – 10.0)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = yearInput,
                        onValueChange = { yearInput = it.take(4) },
                        label = { Text("Graduation Batch (e.g. 2027)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditProfileDialog = false
                        onUpdateProfile(
                            nameInput,
                            collegeInput,
                            branchInput,
                            cgpaInput.toDoubleOrNull(),
                            yearInput.toIntOrNull()
                        )
                    },
                    modifier = Modifier.testTag("save_profile_dialog_button")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text(text = stringResource(R.string.delete_account_confirm_title)) },
            text = { Text(text = stringResource(R.string.delete_account_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ProfileMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MyUploadsScreen(
    uploadsState: UiState<List<Opportunity>>,
    onBack: () -> Unit,
    onOpenOpportunity: (String) -> Unit,
    onEditOpportunity: (Opportunity) -> Unit,
    onDeleteOpportunity: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.my_uploads)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (uploadsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    Text(uploadsState.message)
                }
            }
            is UiState.Success -> {
                if (uploadsState.data.isEmpty()) {
                    EmptyStateView(
                        icon = Icons.Default.UploadFile,
                        title = "No Uploaded Notices Yet",
                        subtitle = "Notices you upload appear here with their live PENDING, VERIFIED, or REJECTED status.",
                        modifier = Modifier.padding(innerPadding)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        items(uploadsState.data, key = { it.id }) { opp ->
                            Card(
                                onClick = { onOpenOpportunity(opp.id) },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = opp.role, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = opp.companyName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusChip(status = opp.status)
                                    }

                                    if (opp.status == OpportunityStatus.REJECTED && !opp.rejectionReason.isNullOrBlank()) {
                                        Text(
                                            text = "Reason: ${opp.rejectionReason}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }

                                    if (opp.status == OpportunityStatus.PENDING || opp.status == OpportunityStatus.REJECTED) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            if (opp.status == OpportunityStatus.PENDING) {
                                                OutlinedButton(onClick = { onEditOpportunity(opp) }) {
                                                    Text("Edit")
                                                }
                                            }
                                            TextButton(onClick = { onDeleteOpportunity(opp.id) }) {
                                                Text("Delete", color = MaterialTheme.colorScheme.error)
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSubScreen(
    userProfile: UserProfile?,
    themePreference: ThemePreference,
    onBack: () -> Unit,
    onUpdateNotificationPrefs: (Boolean, Boolean) -> Unit,
    onUpdateTheme: (ThemePreference) -> Unit,
    onRequestDeleteAccount: () -> Unit,
    onSeedSampleDrives: () -> Unit
) {
    val context = LocalContext.current
    val notifyDeadlines = userProfile?.notifyDeadlines ?: true
    val notifyNewOpps = userProfile?.notifyNewOpportunities ?: true

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Notifications", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Deadline Reminders (72h & 24h)")
                        Switch(
                            checked = notifyDeadlines,
                            onCheckedChange = { onUpdateNotificationPrefs(it, notifyNewOpps) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("New Verified Opportunities")
                        Switch(
                            checked = notifyNewOpps,
                            onCheckedChange = { onUpdateNotificationPrefs(notifyDeadlines, it) }
                        )
                    }
                }
            }

            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { pref ->
                            FilterChip(
                                selected = themePreference == pref,
                                onClick = { onUpdateTheme(pref) },
                                label = { Text(pref.label) }
                            )
                        }
                    }
                }
            }

            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Legal & Support", style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = {
                            openCustomTab(context, "https://gen-lang-client-0663467023.web.app/privacy-policy.html")
                        }
                    ) {
                        Text(stringResource(R.string.privacy_policy))
                    }
                    TextButton(
                        onClick = {
                            openCustomTab(context, "https://gen-lang-client-0663467023.web.app/delete-account.html")
                        }
                    ) {
                        Text("Web Account Deletion Instructions")
                    }
                    TextButton(
                        onClick = {
                            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:support@placeverify.app")
                                putExtra(Intent.EXTRA_SUBJECT, "PlaceVerify Android Feedback (v${BuildConfig.VERSION_NAME})")
                            }
                            try {
                                context.startActivity(emailIntent)
                            } catch (_: Exception) {
                            }
                        }
                    ) {
                        Text("Send Feedback")
                    }
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onSeedSampleDrives,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_seed_sample_drives_button")
            ) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Seed Verified Placement Drives")
            }

            OutlinedButton(
                onClick = onRequestDeleteAccount,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_delete_account_button")
            ) {
                Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.delete_account))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminModerationSubScreen(
    opportunityRepository: OpportunityRepository,
    onBack: () -> Unit,
    onOpenOpportunity: (String) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String, String) -> Unit
) {
    val queueFlow = androidx.compose.runtime.remember(opportunityRepository) {
        opportunityRepository.observeModerationQueue()
    }
    val queueItems by queueFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.admin_moderation_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (queueItems.isEmpty()) {
            EmptyStateView(
                icon = Icons.Default.AdminPanelSettings,
                title = "Moderation Queue is Clear",
                subtitle = "All PENDING and UNDER_REVIEW placement notices have been reviewed.",
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                items(queueItems, key = { it.id }) { opp ->
                    Card(
                        onClick = { onOpenOpportunity(opp.id) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = opp.role, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${opp.companyName} • by ${opp.createdByName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusChip(status = opp.status)
                            }
                            Text(
                                text = opp.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 3
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = { onReject(opp.id, "Incomplete or unverified notice details") },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reject")
                                }
                                Button(
                                    onClick = { onApprove(opp.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Verify")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

package `in`.cloudignite.placeverify.feature.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.UiState
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.SavedOpportunity
import `in`.cloudignite.placeverify.ui.components.EmptyStateView
import `in`.cloudignite.placeverify.ui.components.ErrorStateView
import `in`.cloudignite.placeverify.ui.components.OpportunityCard
import `in`.cloudignite.placeverify.ui.theme.HeroBannerGradient
import `in`.cloudignite.placeverify.ui.theme.VerifiedGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    opportunitiesState: UiState<List<Opportunity>>,
    savedState: UiState<List<SavedOpportunity>>,
    filterState: HomeFilterState,
    isNotifNudgeDismissed: Boolean,
    onSelectFilter: (FeedFilter) -> Unit,
    onToggleShowClosed: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSeedSampleDrives: () -> Unit,
    onDismissNotifNudge: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToUpload: () -> Unit,
    onOpenOpportunity: (String) -> Unit,
    onToggleSave: (Opportunity, Boolean) -> Unit
) {
    val context = LocalContext.current
    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (!granted) {
            onDismissNotifNudge()
        }
    }

    val savedIds = when (savedState) {
        is UiState.Success -> savedState.data.map { it.opportunityId }.toSet()
        else -> emptySet()
    }

    val allOpportunities = (opportunitiesState as? UiState.Success)?.data.orEmpty()
    val nowMillis = System.currentTimeMillis()
    val activeDrivesCount = allOpportunities.count { it.deadlineMillis == null || it.deadlineMillis > nowMillis }
    val highestLpa = allOpportunities.mapNotNull { it.packageLpa }.maxOrNull()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(HeroBannerGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = VerifiedGreen.copy(alpha = 0.14f),
                                    contentColor = VerifiedGreen,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Campus Placement Intelligence",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .testTag("home_refresh_button")
                    ) {
                        if (filterState.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh opportunities"
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNavigateToUpload,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.upload_title)
                    )
                },
                text = {
                    Text(
                        text = "Scan Notice",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier.testTag("home_upload_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Executive Placement Intelligence Hero Banner
            item(key = "hero_banner") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(HeroBannerGradient)
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.width * 0.45f,
                                center = Offset(size.width * 0.9f, size.height * 0.15f)
                            )
                            drawCircle(
                                color = Color(0xFF2DD4BF).copy(alpha = 0.14f),
                                radius = size.width * 0.35f,
                                center = Offset(size.width * 0.1f, size.height * 0.95f)
                            )
                        }
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                        tint = Color(0xFF5EEAD4)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Verified Placement Feed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }

                            if (highestLpa != null && highestLpa > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.TrendingUp,
                                        contentDescription = null,
                                        tint = Color(0xFF5EEAD4),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Up to ${highestLpa.toInt()} LPA",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF5EEAD4),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (activeDrivesCount > 0) {
                                "$activeDrivesCount Verified Drives Open"
                            } else {
                                "Discover Verified Campus Drives"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Moderator-verified notices structured by Gemini AI with instant eligibility matching.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.82f)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Integrated Glassmorphic Search Bar
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.95f),
                            contentColor = Color(0xFF0F172A),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = onNavigateToSearch)
                                .testTag("home_search_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = stringResource(R.string.nav_search),
                                    tint = Color(0xFF25388D),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.home_search_placeholder),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF475569)
                                )
                            }
                        }
                    }
                }
            }

            // Contextual POST_NOTIFICATIONS rationale card (Android 13+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission && !isNotifNudgeDismissed) {
                item(key = "notif_nudge") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("notification_nudge_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.notif_nudge_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.notif_nudge_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TextButton(
                                    onClick = onDismissNotifNudge,
                                    modifier = Modifier.testTag("dismiss_notif_nudge_button")
                                ) {
                                    Text(text = stringResource(R.string.notif_nudge_dismiss))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    },
                                    modifier = Modifier.testTag("enable_notif_button")
                                ) {
                                    Text(text = stringResource(R.string.notif_nudge_allow))
                                }
                            }
                        }
                    }
                }
            }

            // Filter Chips + Show Closed Toggle
            item(key = "filter_chips") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FeedFilter.entries.forEach { filter ->
                            val isSelected = filterState.selectedFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectFilter(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.filter_show_closed),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = filterState.showClosed,
                                onCheckedChange = { onToggleShowClosed() },
                                modifier = Modifier.testTag("show_closed_switch")
                            )
                        }
                    }
                }
            }

            // Feed Content
            when (opportunitiesState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "error") {
                        ErrorStateView(
                            message = opportunitiesState.message,
                            onRetry = onRefresh
                        )
                    }
                }
                is UiState.Success -> {
                    val now = System.currentTimeMillis()
                    val filteredList = opportunitiesState.data
                        .filter { opp ->
                            val isOpen = opp.deadlineMillis == null || opp.deadlineMillis > now
                            val passClosed = filterState.showClosed || isOpen
                            val passType = when (filterState.selectedFilter) {
                                FeedFilter.ALL -> true
                                FeedFilter.FULL_TIME -> opp.jobType == JobType.FULL_TIME
                                FeedFilter.INTERNSHIP -> opp.jobType == JobType.INTERNSHIP
                                FeedFilter.INTERNSHIP_PPO -> opp.jobType == JobType.INTERNSHIP_PLUS_PPO
                                FeedFilter.CLOSING_SOON -> isOpen && opp.deadlineMillis != null
                            }
                            passClosed && passType
                        }
                        .let { list ->
                            if (filterState.selectedFilter == FeedFilter.CLOSING_SOON) {
                                list.sortedBy { it.deadlineMillis ?: Long.MAX_VALUE }
                            } else {
                                list.sortedByDescending { it.createdAtMillis ?: 0L }
                            }
                        }

                    if (filteredList.isEmpty()) {
                        item(key = "empty") {
                            EmptyStateView(
                                icon = Icons.Outlined.WorkOutline,
                                title = stringResource(R.string.empty_home_title),
                                subtitle = stringResource(R.string.empty_home_subtitle),
                                actionLabel = if (filterState.isSeeding) {
                                    "Seeding…"
                                } else {
                                    stringResource(R.string.seed_demo_drives)
                                },
                                onActionClick = onSeedSampleDrives
                            )
                        }
                    } else {
                        items(filteredList, key = { it.id }) { opportunity ->
                            val isSaved = opportunity.id in savedIds
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier.animateItem()
                            ) {
                                OpportunityCard(
                                    opportunity = opportunity,
                                    isSaved = isSaved,
                                    onClick = { onOpenOpportunity(opportunity.id) },
                                    onToggleSave = { onToggleSave(opportunity, isSaved) }
                                )
                            }
                        }

                        if (filterState.canLoadMore) {
                            item(key = "load_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    OutlinedButton(
                                        onClick = onLoadMore,
                                        enabled = !filterState.isLoadingMore,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.testTag("load_more_button")
                                    ) {
                                        if (filterState.isLoadingMore) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }
                                        Text(text = stringResource(R.string.load_more))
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

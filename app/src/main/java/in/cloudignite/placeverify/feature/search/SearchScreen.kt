package `in`.cloudignite.placeverify.feature.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.core.common.UiState
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.SavedOpportunity
import `in`.cloudignite.placeverify.feature.home.SearchUiState
import `in`.cloudignite.placeverify.ui.components.EmptyStateView
import `in`.cloudignite.placeverify.ui.components.ErrorStateView
import `in`.cloudignite.placeverify.ui.components.OpportunityCard

private val QuickDiscoveryKeywords = listOf(
    "Google",
    "Atlassian",
    "Stripe",
    "Microsoft",
    "Qualcomm",
    "Razorpay",
    "Bengaluru",
    "Hyderabad"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    searchState: SearchUiState,
    recentSearches: List<String>,
    savedState: UiState<List<SavedOpportunity>>,
    onQueryChange: (String) -> Unit,
    onUpdateFilters: (JobType?, Boolean, Boolean) -> Unit,
    onClearRecents: () -> Unit,
    onOpenOpportunity: (String) -> Unit,
    onToggleSave: (Opportunity, Boolean) -> Unit
) {
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val savedIds = when (savedState) {
        is UiState.Success -> savedState.data.map { it.opportunityId }.toSet()
        else -> emptySet()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.nav_search),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Search companies, roles, or locations",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.testTag("search_filter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = "Filter search results",
                            tint = MaterialTheme.colorScheme.primary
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
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text(text = stringResource(R.string.search_field_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search query"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_query_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (searchState.query.isBlank()) {
                if (recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.recent_searches),
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(
                            onClick = onClearRecents,
                            modifier = Modifier.testTag("clear_recent_searches_button")
                        ) {
                            Text(text = stringResource(R.string.clear_recents))
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentSearches.forEach { recent ->
                            AssistChip(
                                onClick = { onQueryChange(recent) },
                                shape = RoundedCornerShape(50),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(text = recent) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Quick Popular Company Discovery Chips
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Popular Recruiters & Hubs",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickDiscoveryKeywords.forEach { keyword ->
                        SuggestionChip(
                            onClick = { onQueryChange(keyword) },
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                            ),
                            label = {
                                Text(
                                    text = keyword,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            when {
                searchState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                searchState.errorMessage != null -> {
                    ErrorStateView(
                        message = searchState.errorMessage,
                        onRetry = { onQueryChange(searchState.query) }
                    )
                }
                searchState.results.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Outlined.SearchOff,
                        title = stringResource(R.string.empty_search_title),
                        subtitle = stringResource(R.string.empty_search_subtitle)
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(searchState.results, key = { it.id }) { opportunity ->
                            val isSaved = opportunity.id in savedIds
                            OpportunityCard(
                                opportunity = opportunity,
                                isSaved = isSaved,
                                onClick = { onOpenOpportunity(opportunity.id) },
                                onToggleSave = { onToggleSave(opportunity, isSaved) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }

        if (showFilterSheet) {
            var tempJobType by rememberSaveable { mutableStateOf(searchState.jobTypeFilter) }
            var tempOpenOnly by rememberSaveable { mutableStateOf(searchState.openOnly) }
            var tempClosingSoon by rememberSaveable { mutableStateOf(searchState.sortByClosingSoon) }

            ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Filter & Sort Opportunities",
                        style = MaterialTheme.typography.titleLarge
                    )

                    Text(
                        text = "Job Type",
                        style = MaterialTheme.typography.titleMedium
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = tempJobType == null,
                            onClick = { tempJobType = null },
                            label = { Text("All Types") }
                        )
                        listOf(JobType.FULL_TIME, JobType.INTERNSHIP, JobType.INTERNSHIP_PLUS_PPO).forEach { jt ->
                            FilterChip(
                                selected = tempJobType == jt,
                                onClick = { tempJobType = jt },
                                label = { Text(jt.displayLabel) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Open opportunities only",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Switch(
                            checked = tempOpenOnly,
                            onCheckedChange = { tempOpenOnly = it }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Sort by Closing Soon",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Switch(
                            checked = tempClosingSoon,
                            onCheckedChange = { tempClosingSoon = it }
                        )
                    }

                    Button(
                        onClick = {
                            onUpdateFilters(tempJobType, tempOpenOnly, tempClosingSoon)
                            showFilterSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("apply_search_filters_button")
                    ) {
                        Text("Apply Filters")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

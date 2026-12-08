package `in`.cloudignite.placeverify.feature.home

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import `in`.cloudignite.placeverify.core.common.AppResult
import `in`.cloudignite.placeverify.core.common.UiState
import `in`.cloudignite.placeverify.data.repository.OpportunityRepository
import `in`.cloudignite.placeverify.data.repository.RemoteConfigRepository
import `in`.cloudignite.placeverify.data.repository.ReportAndFeedbackRepository
import `in`.cloudignite.placeverify.data.repository.SavedRepository
import `in`.cloudignite.placeverify.data.repository.SettingsRepository
import `in`.cloudignite.placeverify.data.repository.UserRepository
import `in`.cloudignite.placeverify.domain.model.AiFeedbackRating
import `in`.cloudignite.placeverify.domain.model.JobType
import `in`.cloudignite.placeverify.domain.model.Opportunity
import `in`.cloudignite.placeverify.domain.model.ReportReason
import `in`.cloudignite.placeverify.domain.model.SavedOpportunity
import `in`.cloudignite.placeverify.domain.model.ThemePreference
import `in`.cloudignite.placeverify.domain.model.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FeedFilter(val label: String) {
    ALL("All Drives"),
    FULL_TIME("Full-Time"),
    INTERNSHIP("Internship"),
    INTERNSHIP_PPO("Intern + PPO"),
    CLOSING_SOON("Closing Soon")
}

data class HomeFilterState(
    val selectedFilter: FeedFilter = FeedFilter.ALL,
    val showClosed: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    val isSeeding: Boolean = false
)

data class SearchUiState(
    val query: String = "",
    val jobTypeFilter: JobType? = null,
    val openOnly: Boolean = true,
    val sortByClosingSoon: Boolean = false,
    val isLoading: Boolean = false,
    val results: List<Opportunity> = emptyList(),
    val errorMessage: String? = null
)

@OptIn(FlowPreview::class)
class MainAppViewModel(
    private val currentUserId: String,
    private val opportunityRepository: OpportunityRepository,
    private val savedRepository: SavedRepository,
    private val userRepository: UserRepository,
    private val reportRepository: ReportAndFeedbackRepository,
    private val settingsRepository: SettingsRepository,
    private val remoteConfigRepository: RemoteConfigRepository
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _homeFilterState = MutableStateFlow(HomeFilterState())
    val homeFilterState: StateFlow<HomeFilterState> = _homeFilterState.asStateFlow()

    private val _extraPaginatedItems = MutableStateFlow<List<Opportunity>>(emptyList())
    private var lastCursorSnapshot: DocumentSnapshot? = null

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _minSupportedVersionCode = MutableStateFlow(1)
    val minSupportedVersionCode: StateFlow<Int> = _minSupportedVersionCode.asStateFlow()

    val themePreference: StateFlow<ThemePreference> = settingsRepository.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ThemePreference.SYSTEM)

    val recentSearches: StateFlow<List<String>> = settingsRepository.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isNotificationNudgeDismissed: StateFlow<Boolean> = settingsRepository.isNotificationNudgeDismissed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    // Two-tier Kotlin Flow error handling per firebase-firestore-android skill
    val verifiedOpportunitiesState: StateFlow<UiState<List<Opportunity>>> =
        opportunityRepository.observeVerifiedOpportunities()
            .map<List<Opportunity>, UiState<List<Opportunity>>> { list ->
                val merged = (list + _extraPaginatedItems.value).distinctBy { it.id }
                UiState.Success(merged)
            }
            .catch { error ->
                Log.w(TAG, "Error observing verified opportunities", error)
                emit(UiState.Error(error.message ?: "Failed to load placement opportunities"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val savedOpportunitiesState: StateFlow<UiState<List<SavedOpportunity>>> =
        savedRepository.observeSavedOpportunities(currentUserId)
            .map<List<SavedOpportunity>, UiState<List<SavedOpportunity>>> { UiState.Success(it) }
            .catch { error ->
                Log.w(TAG, "Error observing saved opportunities", error)
                emit(UiState.Error(error.message ?: "Failed to load saved opportunities"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myUploadsState: StateFlow<UiState<List<Opportunity>>> =
        opportunityRepository.observeMyUploads(currentUserId)
            .map<List<Opportunity>, UiState<List<Opportunity>>> { UiState.Success(it) }
            .catch { error ->
                Log.w(TAG, "Error observing my uploads", error)
                emit(UiState.Error(error.message ?: "Failed to load your uploads"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UserProfile?> =
        userRepository.observeUserProfile(currentUserId)
            .catch { error ->
                Log.w(TAG, "Error observing user profile", error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    // Search state with 300ms debounce
    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()
    private val searchQueryFlow = MutableStateFlow("")

    private var lastRemovedSaved: SavedOpportunity? = null

    private var hasAttemptedAutoSeed = false

    init {
        viewModelScope.launch {
            _isAdmin.value = userRepository.isCurrentUserAdmin()
            remoteConfigRepository.fetchLatestConfig()
            _minSupportedVersionCode.value = remoteConfigRepository.getMinSupportedVersionCode()
        }

        viewModelScope.launch {
            searchQueryFlow
                .debounce(300L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    executeSearch(query)
                }
        }

        viewModelScope.launch {
            verifiedOpportunitiesState.collect { state ->
                if (state is UiState.Success && state.data.isEmpty() && !hasAttemptedAutoSeed) {
                    hasAttemptedAutoSeed = true
                    seedSampleOpportunities()
                }
            }
        }
    }

    fun selectFeedFilter(filter: FeedFilter) {
        _homeFilterState.update { it.copy(selectedFilter = filter) }
    }

    fun toggleShowClosed() {
        _homeFilterState.update { it.copy(showClosed = !it.showClosed) }
    }

    fun refreshFeed() {
        viewModelScope.launch {
            _homeFilterState.update { it.copy(isRefreshing = true) }
            when (val res = opportunityRepository.fetchVerifiedPage(pageSize = 20L, lastSnapshot = null)) {
                is AppResult.Success -> {
                    lastCursorSnapshot = res.data.lastSnapshot
                    _extraPaginatedItems.value = res.data.items
                    _homeFilterState.update {
                        it.copy(isRefreshing = false, canLoadMore = res.data.hasMore)
                    }
                }
                is AppResult.Error -> {
                    _homeFilterState.update { it.copy(isRefreshing = false) }
                    _snackbarEvents.tryEmit(res.message)
                }
            }
        }
    }

    fun loadMoreOpportunities() {
        if (_homeFilterState.value.isLoadingMore) return
        viewModelScope.launch {
            _homeFilterState.update { it.copy(isLoadingMore = true) }
            when (val res = opportunityRepository.fetchVerifiedPage(pageSize = 20L, lastSnapshot = lastCursorSnapshot)) {
                is AppResult.Success -> {
                    lastCursorSnapshot = res.data.lastSnapshot
                    _extraPaginatedItems.update { existing ->
                        (existing + res.data.items).distinctBy { it.id }
                    }
                    _homeFilterState.update {
                        it.copy(isLoadingMore = false, canLoadMore = res.data.hasMore)
                    }
                }
                is AppResult.Error -> {
                    _homeFilterState.update { it.copy(isLoadingMore = false) }
                    _snackbarEvents.tryEmit(res.message)
                }
            }
        }
    }

    fun seedSampleOpportunities() {
        if (_homeFilterState.value.isSeeding) return
        viewModelScope.launch {
            _homeFilterState.update { it.copy(isSeeding = true) }
            val adminFlag = userRepository.isCurrentUserAdmin()
            _isAdmin.value = adminFlag
            when (val res = opportunityRepository.seedSampleOpportunities(isAdminUser = adminFlag)) {
                is AppResult.Success -> {
                    _homeFilterState.update { it.copy(isSeeding = false) }
                    _snackbarEvents.tryEmit("Added ${res.data} verified campus placement drives!")
                }
                is AppResult.Error -> {
                    _homeFilterState.update { it.copy(isSeeding = false) }
                    _snackbarEvents.tryEmit(res.message)
                }
            }
        }
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchState.update { it.copy(query = newQuery) }
        searchQueryFlow.value = newQuery
    }

    fun updateSearchFilters(
        jobType: JobType?,
        openOnly: Boolean,
        sortByClosingSoon: Boolean
    ) {
        _searchState.update {
            it.copy(
                jobTypeFilter = jobType,
                openOnly = openOnly,
                sortByClosingSoon = sortByClosingSoon
            )
        }
        viewModelScope.launch {
            executeSearch(_searchState.value.query)
        }
    }

    fun commitRecentSearch(query: String) {
        viewModelScope.launch {
            settingsRepository.addRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            settingsRepository.clearRecentSearches()
        }
    }

    private suspend fun executeSearch(query: String) {
        _searchState.update { it.copy(isLoading = true, errorMessage = null) }
        val current = _searchState.value
        when (
            val res = opportunityRepository.searchVerifiedOpportunities(
                rawQuery = query,
                jobTypeFilter = current.jobTypeFilter,
                openOnly = current.openOnly,
                sortByClosingSoon = current.sortByClosingSoon
            )
        ) {
            is AppResult.Success -> {
                if (query.trim().length >= 2) {
                    settingsRepository.addRecentSearch(query.trim())
                }
                _searchState.update {
                    it.copy(isLoading = false, results = res.data, errorMessage = null)
                }
            }
            is AppResult.Error -> {
                _searchState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun toggleSaveOpportunity(opportunity: Opportunity, currentlySaved: Boolean) {
        viewModelScope.launch {
            if (currentlySaved) {
                savedRepository.removeSavedOpportunity(opportunity.id)
                _snackbarEvents.tryEmit("Removed ${opportunity.companyName} from Saved")
            } else {
                val res = savedRepository.saveOpportunity(opportunity)
                if (res.isSuccess) {
                    _snackbarEvents.tryEmit("Saved ${opportunity.companyName} — deadline reminders enabled")
                } else {
                    _snackbarEvents.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to save")
                }
            }
        }
    }

    fun removeSavedWithUndo(saved: SavedOpportunity) {
        lastRemovedSaved = saved
        viewModelScope.launch {
            savedRepository.removeSavedOpportunity(saved.opportunityId)
        }
    }

    fun undoRemoveSaved() {
        val toRestore = lastRemovedSaved ?: return
        lastRemovedSaved = null
        viewModelScope.launch {
            savedRepository.restoreSavedOpportunity(toRestore)
        }
    }

    fun setSavedReminderEnabled(opportunityId: String, enabled: Boolean) {
        viewModelScope.launch {
            savedRepository.setReminderEnabled(opportunityId, enabled)
        }
    }

    fun submitReport(opportunityId: String, reason: ReportReason, details: String?) {
        viewModelScope.launch {
            when (val res = reportRepository.submitReport(opportunityId, reason, details)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Report submitted. Thank you!")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun submitAiFeedback(opportunityId: String?, rating: AiFeedbackRating, comment: String? = null) {
        viewModelScope.launch {
            when (val res = reportRepository.submitAiFeedback(opportunityId, rating, comment)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Thanks for your feedback on the AI summary!")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun updateAcademicProfile(
        displayName: String,
        college: String?,
        branch: String?,
        cgpa: Double?,
        graduationYear: Int?
    ) {
        viewModelScope.launch {
            when (val res = userRepository.updateProfileDetails(displayName, college, branch, cgpa, graduationYear)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Academic profile updated")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun updateNotificationPrefs(notifyDeadlines: Boolean, notifyNewOpportunities: Boolean) {
        viewModelScope.launch {
            when (val res = userRepository.updateNotificationPreferences(notifyDeadlines, notifyNewOpportunities)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Notification preferences saved")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            settingsRepository.setThemePreference(preference)
        }
    }

    fun dismissNotificationNudge() {
        viewModelScope.launch {
            settingsRepository.setNotificationNudgeDismissed(true)
        }
    }

    fun deletePendingUpload(opportunityId: String) {
        viewModelScope.launch {
            when (val res = opportunityRepository.deleteOpportunity(opportunityId)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Notice deleted")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun approveOpportunityAsAdmin(opportunityId: String) {
        viewModelScope.launch {
            when (val res = opportunityRepository.approveOpportunity(opportunityId)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Opportunity verified and published!")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun rejectOpportunityAsAdmin(opportunityId: String, reason: String) {
        viewModelScope.launch {
            when (val res = opportunityRepository.rejectOpportunity(opportunityId, reason)) {
                is AppResult.Success -> _snackbarEvents.tryEmit("Opportunity rejected")
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (val res = userRepository.deleteAccountAndData()) {
                is AppResult.Success -> onDeleted()
                is AppResult.Error -> _snackbarEvents.tryEmit(res.message)
            }
        }
    }

    private companion object {
        const val TAG = "MainAppViewModel"
    }
}

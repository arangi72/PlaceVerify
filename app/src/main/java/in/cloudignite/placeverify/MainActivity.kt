package `in`.cloudignite.placeverify

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import `in`.cloudignite.placeverify.core.common.DefaultDispatcherProvider
import `in`.cloudignite.placeverify.core.common.UiState
import `in`.cloudignite.placeverify.core.common.configureAppCheck
import `in`.cloudignite.placeverify.core.network.ConnectivityObserver
import `in`.cloudignite.placeverify.data.ai.GeminiNoticeAnalyzer
import `in`.cloudignite.placeverify.data.repository.OpportunityRepository
import `in`.cloudignite.placeverify.data.repository.RemoteConfigRepository
import `in`.cloudignite.placeverify.data.repository.ReportAndFeedbackRepository
import `in`.cloudignite.placeverify.data.repository.SavedRepository
import `in`.cloudignite.placeverify.data.repository.SettingsRepository
import `in`.cloudignite.placeverify.data.repository.UserRepository
import `in`.cloudignite.placeverify.domain.model.ThemePreference
import `in`.cloudignite.placeverify.feature.auth.AuthScreen
import `in`.cloudignite.placeverify.feature.auth.signOutUser
import `in`.cloudignite.placeverify.feature.detail.OpportunityDetailScreen
import `in`.cloudignite.placeverify.feature.home.HomeScreen
import `in`.cloudignite.placeverify.feature.home.MainAppViewModel
import `in`.cloudignite.placeverify.feature.profile.ProfileSettingsAdminContainer
import `in`.cloudignite.placeverify.feature.profile.ProfileSubScreen
import `in`.cloudignite.placeverify.feature.saved.SavedScreen
import `in`.cloudignite.placeverify.feature.search.SearchScreen
import `in`.cloudignite.placeverify.feature.upload.UploadScreen
import `in`.cloudignite.placeverify.feature.upload.UploadViewModel
import `in`.cloudignite.placeverify.ui.components.OfflineBanner
import `in`.cloudignite.placeverify.ui.theme.PlaceVerifyTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {

    private var deepLinkOpportunityId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory App Check initialization with intent extra before any Firebase service, setContent, or ViewModels
        configureAppCheck(this, intent)
        PlaceVerifyApp.initializeFirebaseServices(applicationContext)
        enableEdgeToEdge()
        deepLinkOpportunityId = extractOpportunityIdFromIntent(intent)

        setContent {
            PlaceVerifyRootApp(
                initialDeepLinkOpportunityId = deepLinkOpportunityId,
                onDeepLinkConsumed = { deepLinkOpportunityId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        val newId = extractOpportunityIdFromIntent(intent)
        if (!newId.isNullOrBlank()) {
            deepLinkOpportunityId = newId
        }
    }

    private fun extractOpportunityIdFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val fromExtra = intent.getStringExtra("deep_link_opportunity_id")?.takeIf { it.isNotBlank() }
        if (fromExtra != null) return fromExtra
        val data = intent.data ?: return null
        if (data.scheme == "placeverify" && data.host == "opportunity") {
            return data.lastPathSegment?.takeIf { it.isNotBlank() }
        }
        return null
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

enum class MainNavTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    SEARCH(R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search),
    UPLOAD(R.string.nav_upload, Icons.Filled.UploadFile, Icons.Outlined.UploadFile),
    SAVED(R.string.nav_saved, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    PROFILE(R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun PlaceVerifyRootApp(
    initialDeepLinkOpportunityId: String? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val connectivityObserver = remember(context) { ConnectivityObserver(context) }
    val isOnline by connectivityObserver.isOnline.collectAsStateWithLifecycle(initialValue = true)

    val settingsRepository = remember(context) { SettingsRepository(context) }
    val themePreference by settingsRepository.themePreference.collectAsStateWithLifecycle(
        initialValue = ThemePreference.SYSTEM
    )

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    PlaceVerifyTheme(themePreference = themePreference) {
        if (user == null) {
            AuthScreen(
                onAuthSuccess = {}
            )
        } else {
            AuthenticatedPlaceVerifyContent(
                currentUser = user,
                isOffline = !isOnline,
                initialDeepLinkOpportunityId = initialDeepLinkOpportunityId,
                onDeepLinkConsumed = onDeepLinkConsumed
            )
        }
    }
}

@Composable
private fun AuthenticatedPlaceVerifyContent(
    currentUser: FirebaseUser,
    isOffline: Boolean,
    initialDeepLinkOpportunityId: String?,
    onDeepLinkConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUserId = currentUser.uid

    val mainViewModel: MainAppViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                MainAppViewModel(
                    currentUserId = currentUserId,
                    opportunityRepository = OpportunityRepository(db),
                    savedRepository = SavedRepository(db),
                    userRepository = UserRepository(db),
                    reportRepository = ReportAndFeedbackRepository(db),
                    settingsRepository = SettingsRepository(app),
                    remoteConfigRepository = RemoteConfigRepository()
                )
            }
        }
    )

    val uploadViewModel: UploadViewModel = viewModel(
        key = "upload_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val rcRepo = RemoteConfigRepository()
                UploadViewModel(
                    analyzer = GeminiNoticeAnalyzer(
                        context = app,
                        dispatchers = DefaultDispatcherProvider(),
                        modelNameProvider = { rcRepo.getAiModelName() }
                    ),
                    opportunityRepository = OpportunityRepository(db),
                    userRepository = UserRepository(db),
                    reportRepository = ReportAndFeedbackRepository(db),
                    remoteConfigRepository = rcRepo
                )
            }
        }
    )

    val opportunitiesState by mainViewModel.verifiedOpportunitiesState.collectAsStateWithLifecycle()
    val savedState by mainViewModel.savedOpportunitiesState.collectAsStateWithLifecycle()
    val myUploadsState by mainViewModel.myUploadsState.collectAsStateWithLifecycle()
    val userProfile by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val filterState by mainViewModel.homeFilterState.collectAsStateWithLifecycle()
    val searchState by mainViewModel.searchState.collectAsStateWithLifecycle()
    val recentSearches by mainViewModel.recentSearches.collectAsStateWithLifecycle()
    val isNotifNudgeDismissed by mainViewModel.isNotificationNudgeDismissed.collectAsStateWithLifecycle()
    val isAdmin by mainViewModel.isAdmin.collectAsStateWithLifecycle()
    val minVersionCode by mainViewModel.minSupportedVersionCode.collectAsStateWithLifecycle()
    val themePreference by mainViewModel.themePreference.collectAsStateWithLifecycle()

    val uploadStepState by uploadViewModel.stepState.collectAsStateWithLifecycle()
    val reviewFormState by uploadViewModel.reviewForm.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(MainNavTab.HOME) }
    var activeDetailOpportunityId by rememberSaveable { mutableStateOf<String?>(null) }
    var profileInitialSubScreen by rememberSaveable { mutableStateOf(ProfileSubScreen.MAIN_PROFILE) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(initialDeepLinkOpportunityId) {
        if (!initialDeepLinkOpportunityId.isNullOrBlank()) {
            activeDetailOpportunityId = initialDeepLinkOpportunityId
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(mainViewModel) {
        mainViewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Blocking Force-Update Dialog if Remote Config min_supported_version_code > installed version
    if (BuildConfig.VERSION_CODE < minVersionCode) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.force_update_title)) },
            text = { Text(stringResource(R.string.force_update_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        val playIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                        )
                        try {
                            context.startActivity(playIntent)
                        } catch (_: Exception) {
                        }
                    }
                ) {
                    Text(stringResource(R.string.force_update_button))
                }
            }
        )
    }

    val dbId = context.getString(R.string.firestore_database_id)
    val opportunityRepoForDetail = remember(dbId) {
        OpportunityRepository(FirebaseFirestore.getInstance(dbId))
    }

    val savedIds = when (val s = savedState) {
        is UiState.Success -> s.data.map { it.opportunityId }.toSet()
        else -> emptySet()
    }

    AnimatedContent(
        targetState = activeDetailOpportunityId,
        transitionSpec = {
            (fadeIn(animationSpec = tween(220)) + scaleIn(initialScale = 0.97f, animationSpec = tween(220)))
                .togetherWith(fadeOut(animationSpec = tween(180)))
        },
        label = "detail_transition"
    ) { detailOppId ->
        if (detailOppId != null) {
            val cachedOpp = (opportunitiesState as? UiState.Success)?.data?.firstOrNull { it.id == detailOppId }
                ?: (myUploadsState as? UiState.Success)?.data?.firstOrNull { it.id == detailOppId }
                ?: searchState.results.firstOrNull { it.id == detailOppId }

            Column(modifier = Modifier.fillMaxSize()) {
                OfflineBanner(isOffline = isOffline)
                OpportunityDetailScreen(
                    opportunityId = detailOppId,
                    cachedOpportunity = cachedOpp,
                    opportunityRepository = opportunityRepoForDetail,
                    userProfile = userProfile,
                    currentUserId = currentUserId,
                    isSaved = detailOppId in savedIds,
                    isAdmin = isAdmin,
                    onBack = { activeDetailOpportunityId = null },
                    onToggleSave = { opp, saved -> mainViewModel.toggleSaveOpportunity(opp, saved) },
                    onSubmitReport = { id, reason, details -> mainViewModel.submitReport(id, reason, details) },
                    onSubmitAiFeedback = { id, rating -> mainViewModel.submitAiFeedback(id, rating) },
                    onApproveAdmin = { id ->
                        mainViewModel.approveOpportunityAsAdmin(id)
                        activeDetailOpportunityId = null
                    },
                    onRejectAdmin = { id, reason ->
                        mainViewModel.rejectOpportunityAsAdmin(id, reason)
                        activeDetailOpportunityId = null
                    }
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            Column {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 4.dp
                                ) {
                                    MainNavTab.entries.forEach { tab ->
                                        val selected = selectedTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (tab == MainNavTab.PROFILE) {
                                                    profileInitialSubScreen = ProfileSubScreen.MAIN_PROFILE
                                                }
                                                selectedTab = tab
                                            },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.titleRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.titleRes),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MainNavTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            if (tab == MainNavTab.PROFILE) {
                                                profileInitialSubScreen = ProfileSubScreen.MAIN_PROFILE
                                            }
                                            selectedTab = tab
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.titleRes)
                                            )
                                        },
                                        label = { Text(stringResource(tab.titleRes)) },
                                        modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxSize()) {
                            OfflineBanner(isOffline = isOffline)

                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(200))
                                        .togetherWith(fadeOut(animationSpec = tween(150)))
                                },
                                label = "tab_content_transition"
                            ) { currentTab ->
                                when (currentTab) {
                                    MainNavTab.HOME -> {
                                        HomeScreen(
                                            opportunitiesState = opportunitiesState,
                                            savedState = savedState,
                                            filterState = filterState,
                                            isNotifNudgeDismissed = isNotifNudgeDismissed,
                                            onSelectFilter = mainViewModel::selectFeedFilter,
                                            onToggleShowClosed = mainViewModel::toggleShowClosed,
                                            onRefresh = mainViewModel::refreshFeed,
                                            onLoadMore = mainViewModel::loadMoreOpportunities,
                                            onSeedSampleDrives = mainViewModel::seedSampleOpportunities,
                                            onDismissNotifNudge = mainViewModel::dismissNotificationNudge,
                                            onNavigateToSearch = { selectedTab = MainNavTab.SEARCH },
                                            onNavigateToUpload = { selectedTab = MainNavTab.UPLOAD },
                                            onOpenOpportunity = { id -> activeDetailOpportunityId = id },
                                            onToggleSave = mainViewModel::toggleSaveOpportunity
                                        )
                                    }

                                    MainNavTab.SEARCH -> {
                                        SearchScreen(
                                            searchState = searchState,
                                            recentSearches = recentSearches,
                                            savedState = savedState,
                                            onQueryChange = mainViewModel::onSearchQueryChanged,
                                            onUpdateFilters = mainViewModel::updateSearchFilters,
                                            onClearRecents = mainViewModel::clearRecentSearches,
                                            onOpenOpportunity = { id -> activeDetailOpportunityId = id },
                                            onToggleSave = mainViewModel::toggleSaveOpportunity
                                        )
                                    }

                                    MainNavTab.UPLOAD -> {
                                        UploadScreen(
                                            stepState = uploadStepState,
                                            reviewForm = reviewFormState,
                                            onSourceSelected = uploadViewModel::onSourceSelected,
                                            onAnalyzeNotice = uploadViewModel::analyzeSelectedNotice,
                                            onRetryAnalysis = uploadViewModel::retryAfterError,
                                            onCancelAnalysis = uploadViewModel::cancelAnalysis,
                                            onProceedToManualReview = uploadViewModel::proceedToManualReview,
                                            onUpdateReviewForm = uploadViewModel::updateReviewForm,
                                            onAddBranchChip = uploadViewModel::addBranchChip,
                                            onRemoveBranchChip = uploadViewModel::removeBranchChip,
                                            onRateAiExtraction = uploadViewModel::rateAiExtraction,
                                            onSubmitOpportunity = uploadViewModel::submitReviewedOpportunity,
                                            onResetFlow = uploadViewModel::resetUploadFlow,
                                            onOpenMyUploads = {
                                                profileInitialSubScreen = ProfileSubScreen.MY_UPLOADS
                                                selectedTab = MainNavTab.PROFILE
                                            }
                                        )
                                    }

                                    MainNavTab.SAVED -> {
                                        SavedScreen(
                                            savedState = savedState,
                                            onOpenOpportunity = { id -> activeDetailOpportunityId = id },
                                            onToggleReminder = mainViewModel::setSavedReminderEnabled,
                                            onRemoveSaved = mainViewModel::removeSavedWithUndo,
                                            onUndoRemove = mainViewModel::undoRemoveSaved
                                        )
                                    }

                                    MainNavTab.PROFILE -> {
                                        ProfileSettingsAdminContainer(
                                            userProfile = userProfile,
                                            fallbackDisplayName = currentUser.displayName.orEmpty(),
                                            fallbackEmail = currentUser.email.orEmpty(),
                                            myUploadsState = myUploadsState,
                                            isAdmin = isAdmin,
                                            themePreference = themePreference,
                                            opportunityRepository = opportunityRepoForDetail,
                                            initialSubScreen = profileInitialSubScreen,
                                            onUpdateProfile = mainViewModel::updateAcademicProfile,
                                            onUpdateNotificationPrefs = mainViewModel::updateNotificationPrefs,
                                            onUpdateTheme = mainViewModel::setThemePreference,
                                            onOpenOpportunity = { id -> activeDetailOpportunityId = id },
                                            onEditPendingOpportunity = { opp ->
                                                uploadViewModel.loadOpportunityForEditing(opp)
                                                selectedTab = MainNavTab.UPLOAD
                                            },
                                            onDeletePendingOpportunity = mainViewModel::deletePendingUpload,
                                            onApproveAdmin = mainViewModel::approveOpportunityAsAdmin,
                                            onRejectAdmin = mainViewModel::rejectOpportunityAsAdmin,
                                            onSignOut = {
                                                signOutUser(
                                                    context = context,
                                                    credentialManager = credentialManager,
                                                    onSignOutComplete = {},
                                                    scope = scope
                                                )
                                            },
                                            onDeleteAccount = {
                                                mainViewModel.deleteAccount(
                                                    onDeleted = {
                                                        signOutUser(
                                                            context = context,
                                                            credentialManager = credentialManager,
                                                            onSignOutComplete = {},
                                                            scope = scope
                                                        )
                                                    }
                                                )
                                            },
                                            onSeedSampleDrives = mainViewModel::seedSampleOpportunities
                                        )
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

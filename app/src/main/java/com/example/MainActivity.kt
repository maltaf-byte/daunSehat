package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Yard
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.PlantDiseaseAnalyzer
import com.example.data.local.DaunSehatDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.DiagnosisOutput
import com.example.data.network.TelemetryService
import com.example.data.repository.DaunSehatRepository
import com.example.firebase.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ForumScreen
import com.example.ui.screens.GardenHistoryScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.DaunSehatTheme
import com.example.ui.viewmodel.DaunSehatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AppTab(
    val routeKey: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.tab_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    SCAN("scan", R.string.tab_scan, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt),
    CATALOG("catalog", R.string.tab_catalog, Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    GARDEN("garden", R.string.tab_garden, Icons.Filled.Yard, Icons.Outlined.Yard),
    FORUM("forum", R.string.tab_forum, Icons.Filled.Forum, Icons.Outlined.Forum)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure App Check with launch intent before any Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            DaunSehatTheme {
                DaunSehatRoot()
            }
        }
    }
}

@Composable
private fun DaunSehatRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepo = remember(context) { UserPreferencesRepository(context) }
    val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
    var showOnboardingReplay by remember { mutableStateOf(false) }

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val resolvedPrefs = prefs ?: return

    if (!resolvedPrefs.onboardingCompleted || showOnboardingReplay) {
        OnboardingScreen(
            onComplete = {
                showOnboardingReplay = false
                scope.launch { prefsRepo.setOnboardingCompleted(true) }
            }
        )
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ },
            onShowOnboarding = { showOnboardingReplay = true }
        )
    } else {
        key(user.uid) {
            DaunSehatAuthenticatedShell(
                currentUserId = user.uid,
                currentUserName = user.displayName ?: user.email?.substringBefore("@") ?: "Petani DaunSehat",
                onShowOnboarding = { showOnboardingReplay = true }
            )
        }
    }
}

@Composable
private fun DaunSehatAuthenticatedShell(
    currentUserId: String,
    currentUserName: String,
    onShowOnboarding: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DaunSehatViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = DaunSehatDatabase.getInstance(app)
                val dao = db.daunSehatDao()
                val repo = DaunSehatRepository(app, dao)
                val prefs = UserPreferencesRepository(app)
                val telemetry = TelemetryService(app, dao)
                val analyzer = PlantDiseaseAnalyzer()
                DaunSehatViewModel(
                    repository = repo,
                    prefsRepository = prefs,
                    telemetryService = telemetry,
                    analyzer = analyzer,
                    currentUserId = currentUserId,
                    currentUserDisplayName = currentUserName
                )
            }
        }
    )

    val userPrefs by viewModel.userPrefs.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val commodityPrices by viewModel.commodityPrices.collectAsStateWithLifecycle()
    val citySearchResults by viewModel.citySearchResults.collectAsStateWithLifecycle()
    val isDetectingLocation by viewModel.isDetectingLocation.collectAsStateWithLifecycle()
    val isOnlineDetected by viewModel.isOnlineDetected.collectAsStateWithLifecycle()
    val gardenBlocks by viewModel.gardenBlocks.collectAsStateWithLifecycle()
    val scanHistory by viewModel.scanHistory.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val lastBackupJson by viewModel.lastBackupJson.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val selectedCropHint by viewModel.selectedCropHint.collectAsStateWithLifecycle()
    val selectedBlockId by viewModel.selectedBlockId.collectAsStateWithLifecycle()
    val forumPostsState by viewModel.forumPosts.collectAsStateWithLifecycle()
    val selectedPostReplies by viewModel.selectedPostReplies.collectAsStateWithLifecycle()
    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var forumPrefillDiagnosis by remember { mutableStateOf<DiagnosisOutput?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionFeedback) {
        val msg = actionFeedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    // BackHandler returns secondary tabs to Dashboard cleanly
    BackHandler(enabled = currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_${tab.routeKey}")
                            )
                        }
                    }
                }
            }
        ) { paddingValues ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(paddingValues)
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_${tab.routeKey}")
                            )
                        }
                    }
                }

                when (currentTab) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        userName = currentUserName,
                        userPrefs = userPrefs,
                        weatherState = weatherState,
                        commodityPrices = commodityPrices,
                        citySearchResults = citySearchResults,
                        isDetectingLocation = isDetectingLocation,
                        isOnlineDetected = isOnlineDetected,
                        gardenBlocks = gardenBlocks,
                        scanHistory = scanHistory,
                        backups = backups,
                        lastBackupJson = lastBackupJson,
                        onDetectGpsLocation = viewModel::detectDeviceLocation,
                        onSearchCity = viewModel::searchIndonesianCities,
                        onSelectCity = viewModel::selectIndonesianCity,
                        onToggleOfflineMode = viewModel::toggleOfflineMode,
                        onRefreshTelemetry = viewModel::refreshWeatherAndPrices,
                        onNavigateToScan = { currentTab = AppTab.SCAN },
                        onNavigateToGarden = { currentTab = AppTab.GARDEN },
                        onCreateBackup = viewModel::createBackup,
                        onResetData = viewModel::resetFarmData,
                        onShowOnboarding = onShowOnboarding,
                        onSignOut = {
                            signOut(credentialManager, scope)
                        }
                    )

                    AppTab.SCAN -> ScanScreen(
                        scanState = scanState,
                        selectedCropHint = selectedCropHint,
                        selectedBlockId = selectedBlockId,
                        gardenBlocks = gardenBlocks,
                        isOfflineMode = userPrefs.offlineModeForced || !isOnlineDetected,
                        onCropHintChanged = viewModel::setSelectedCropHint,
                        onBlockSelected = viewModel::setSelectedBlockId,
                        onGalleryPicked = { uri -> viewModel.onGalleryImagePicked(context, uri) },
                        onCameraCaptured = viewModel::onCameraBitmapCaptured,
                        onRoiFractionChanged = viewModel::updateRoiCropFraction,
                        onRunDiagnosis = viewModel::runDiseaseDiagnosis,
                        onResetScan = viewModel::resetScanFlow,
                        onAskExpertForum = { diag ->
                            forumPrefillDiagnosis = diag
                            currentTab = AppTab.FORUM
                        }
                    )

                    AppTab.CATALOG -> CatalogScreen()

                    AppTab.GARDEN -> GardenHistoryScreen(
                        gardenBlocks = gardenBlocks,
                        scanHistory = scanHistory,
                        currentLocationName = userPrefs.savedLocationName,
                        onAddBlock = viewModel::addGardenBlock,
                        onDeleteBlock = viewModel::deleteGardenBlock,
                        onDeleteScan = viewModel::deleteScanRecord,
                        onNavigateToScanForBlock = { blockId ->
                            viewModel.setSelectedBlockId(blockId)
                            currentTab = AppTab.SCAN
                        }
                    )

                    AppTab.FORUM -> ForumScreen(
                        currentUserId = currentUserId,
                        postsState = forumPostsState,
                        selectedPostReplies = selectedPostReplies,
                        prefillDiagnosis = forumPrefillDiagnosis,
                        onClearPrefill = { forumPrefillDiagnosis = null },
                        onSelectPost = viewModel::selectForumPost,
                        onCreatePost = viewModel::createForumPost,
                        onAddReply = viewModel::addForumReply,
                        onDeletePost = viewModel::deleteForumPost
                    )
                }
            }
        }
    }
}

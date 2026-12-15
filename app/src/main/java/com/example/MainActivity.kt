package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.PageTokenVault
import com.example.core.configureAppCheck
import com.example.core.security.SecurityVault
import com.example.core.update.RemoteUpdateManager
import com.example.data.ai.GeminiContentService
import com.example.data.facebook.FacebookGraphRepository
import com.example.data.firestore.PagePulseRepository
import com.example.model.RemoteUpdatePhase
import com.example.model.RemoteUpdateSource
import com.example.model.ReportTrigger
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.findActivity
import com.example.ui.auth.signOut
import com.example.ui.components.AutoFitText
import com.example.ui.components.ConnectPageBottomSheet
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.computeAdaptiveLayoutMetrics
import com.example.ui.screens.ComposeScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.security.BiometricGateScreen
import com.example.ui.security.SecurityCenterSheet
import com.example.ui.security.TwoFactorGateScreen
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanIce
import com.example.ui.theme.GlassBevelShadow
import com.example.ui.theme.GlassDockBg
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.PagePulseTheme
import com.example.ui.theme.VioletIridescent
import com.example.ui.viewmodel.PagePulseViewModel
import com.example.worker.AppUpdateCheckWorker
import com.example.worker.DailyReportWorker
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI, ViewModel, or Firebase call.
        configureAppCheck(this, intent)

        // Mandatory built-in screenshot & screen recording protection (always enabled, hidden from UI).
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent {
            PagePulseTheme {
                LiquidGlassBackdrop {
                    AppRoot()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
    }
}

private enum class AppDestination(
    val routeId: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD("dashboard", "Tổng quan", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    WORKFLOW("workflow", "Thanh Tri Workflow", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    REPORTS("reports", "Báo cáo", Icons.Filled.Insights, Icons.Outlined.Insights),
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            PagePulseShell(
                currentUserId = user.uid,
                userName = user.displayName ?: "Quản trị viên",
                userEmail = user.email ?: "",
                userPhotoUrl = user.photoUrl?.toString(),
            )
        }
    }
}

@Composable
private fun PagePulseShell(
    currentUserId: String,
    userName: String,
    userEmail: String,
    userPhotoUrl: String?,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Keyed by currentUserId so signing out or switching accounts recreates a fresh ViewModel and listeners.
    val viewModel: PagePulseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val tokenVault = PageTokenVault(app)
                val securityVault = SecurityVault(app)
                PagePulseViewModel(
                    appContext = app,
                    repository = PagePulseRepository(db),
                    fbRepository = FacebookGraphRepository(app, tokenVault),
                    tokenVault = tokenVault,
                    securityVault = securityVault,
                    aiService = GeminiContentService(),
                    currentUserId = currentUserId,
                    currentUserEmail = userEmail,
                    scheduleDailyWorker = { enabled, hour, minute ->
                        DailyReportWorker.schedule(app, enabled, hour, minute)
                    },
                    scheduleUpdateWorker = { enabled, wifiOnly ->
                        AppUpdateCheckWorker.schedule(app, enabled, wifiOnly)
                    }
                )
            }
        }
    )

    val playUpdateManager = remember(context) {
        RemoteUpdateManager.createPlayUpdateManager(context)
    }
    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onPlayUpdateFlowResult(result.resultCode)
    }

    // Only collect shell-level security & gate states here; tab-specific flows are collected
    // inside each active tab so typing or streaming never recomposes the Scaffold or bottom dock.
    val securityState by viewModel.securityState.collectAsStateWithLifecycle()
    val biometricUnlocked by viewModel.biometricUnlocked.collectAsStateWithLifecycle()
    val twoFactorUnlocked by viewModel.twoFactorUnlocked.collectAsStateWithLifecycle()
    val gateError by viewModel.gateError.collectAsStateWithLifecycle()
    val lockoutSeconds by viewModel.lockoutSeconds.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()

    // Listen to background Play In-App Update download progress & completion
    DisposableEffect(playUpdateManager, viewModel) {
        val listener = InstallStateUpdatedListener { state ->
            viewModel.onPlayInstallStateChanged(
                status = state.installStatus(),
                bytesDownloaded = state.bytesDownloaded(),
                totalBytesToDownload = state.totalBytesToDownload()
            )
        }
        playUpdateManager.registerListener(listener)
        onDispose { playUpdateManager.unregisterListener(listener) }
    }

    // Auto-start flexible background download if Google Play finds an update and auto-update is enabled
    LaunchedEffect(appUpdateState.phase, appUpdateState.source, appUpdateState.autoUpdateEnabled) {
        if (appUpdateState.autoUpdateEnabled &&
            appUpdateState.source == RemoteUpdateSource.PLAY_STORE &&
            appUpdateState.phase == RemoteUpdatePhase.UPDATE_AVAILABLE
        ) {
            viewModel.maybeAutoStartFlexiblePlayUpdate(playUpdateManager, playUpdateLauncher)
        }
    }

    // Automatically re-lock behind Fingerprint & 2FA when returning from background, and check stalled updates on resume
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppMovedToBackground()
                Lifecycle.Event.ON_RESUME -> {
                    if (viewModel.appUpdateState.value.autoUpdateEnabled) {
                        viewModel.checkRemoteUpdate(manual = false)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Tick brute-force lockout countdown when locked
    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0L) {
            delay(1000L)
            viewModel.refreshLockoutCountdown()
        }
    }

    // Enforce Fingerprint Authentication Gate first when enabled
    if (securityState.biometricEnabled && !biometricUnlocked) {
        BiometricGateScreen(
            userEmail = userEmail,
            hardwareLevel = securityState.hardwareLevel,
            onAuthenticated = viewModel::markBiometricUnlocked,
            onSignOutClick = {
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
        return
    }

    // Enforce Google Authenticator 2FA Gate before exposing any Page data or actions
    if (securityState.twoFactorEnabled && !twoFactorUnlocked) {
        TwoFactorGateScreen(
            userEmail = userEmail,
            hardwareLevel = securityState.hardwareLevel,
            errorMessage = gateError,
            lockoutSeconds = lockoutSeconds,
            onVerifyCode = viewModel::verifyTwoFactorGate,
            onSignOutClick = {
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
        return
    }

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }
    var showConnectSheet by remember { mutableStateOf(false) }
    var showSecuritySheet by remember { mutableStateOf(false) }

    // Handle system Back button gracefully when on secondary tabs
    BackHandler(enabled = currentTab != AppDestination.DASHBOARD) {
        currentTab = AppDestination.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val adaptiveMetrics = remember(maxWidth) { computeAdaptiveLayoutMetrics(maxWidth) }

        CompositionLocalProvider(LocalAdaptiveLayout provides adaptiveMetrics) {
            val screenContent: @Composable (Modifier) -> Unit = { contentMod ->
                Box(
                    modifier = contentMod.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        when (currentTab) {
                            AppDestination.DASHBOARD -> {
                                val pagesState by viewModel.pagesState.collectAsStateWithLifecycle()
                                val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
                                val personalProfile by viewModel.personalProfile.collectAsStateWithLifecycle()
                                val pageActionState by viewModel.pageActionState.collectAsStateWithLifecycle()
                                val storedPageTokenIds by viewModel.storedPageTokenIds.collectAsStateWithLifecycle()
                                DashboardScreen(
                                    pagesState = pagesState,
                                    reportsState = reportsState,
                                    personalProfile = personalProfile,
                                    pageActionState = pageActionState,
                                    storedPageTokenIds = storedPageTokenIds,
                                    twoFactorEnabled = securityState.twoFactorEnabled,
                                    appUpdateState = appUpdateState,
                                    onPerformRemoteUpdate = {
                                        viewModel.performRemoteUpdate(playUpdateManager, playUpdateLauncher)
                                    },
                                    onOpenConnectSheet = {
                                        viewModel.clearPageActionFeedback()
                                        showConnectSheet = true
                                    },
                                    onOpenSecurityCenter = {
                                        viewModel.clearSecurityNotices()
                                        showSecuritySheet = true
                                    },
                                    onSyncAllPages = viewModel::syncAllPages,
                                    onTogglePageSelected = viewModel::togglePageForBroadcast,
                                    onTogglePersonalProfileSelected = viewModel::togglePersonalProfileForBroadcast,
                                    onRemovePersonalProfile = viewModel::removePersonalProfile,
                                    onDeletePage = viewModel::removePage,
                                    onQuickBroadcastClick = { currentTab = AppDestination.WORKFLOW },
                                    onGenerateDailyReportClick = {
                                        viewModel.generateDailyReportNow(ReportTrigger.MANUAL)
                                        currentTab = AppDestination.REPORTS
                                    },
                                    onOpenReportsTab = { currentTab = AppDestination.REPORTS }
                                )
                            }

                            AppDestination.WORKFLOW -> {
                                val pagesState by viewModel.pagesState.collectAsStateWithLifecycle()
                                val personalProfile by viewModel.personalProfile.collectAsStateWithLifecycle()
                                val composerState by viewModel.composerState.collectAsStateWithLifecycle()
                                val postsState by viewModel.postsState.collectAsStateWithLifecycle()
                                val weeklyState by viewModel.weeklyState.collectAsStateWithLifecycle()
                                val selectedAiModel by viewModel.selectedAiModel.collectAsStateWithLifecycle()
                                val selectedThinkingLevel by viewModel.selectedThinkingLevel.collectAsStateWithLifecycle()
                                ComposeScreen(
                                    pagesState = pagesState,
                                    personalProfile = personalProfile,
                                    composerState = composerState,
                                    postsState = postsState,
                                    weeklyState = weeklyState,
                                    selectedAiModel = selectedAiModel,
                                    selectedThinkingLevel = selectedThinkingLevel,
                                    onSelectAiModel = viewModel::selectAiModel,
                                    onSelectThinkingLevel = viewModel::selectAiThinkingLevel,
                                    onTogglePage = viewModel::togglePageForBroadcast,
                                    onTogglePersonalProfile = viewModel::togglePersonalProfileForBroadcast,
                                    onSelectAllPages = viewModel::selectAllPagesForBroadcast,
                                    onPromptChange = viewModel::updateComposerPrompt,
                                    onAudienceChange = viewModel::updateComposerAudience,
                                    onAutoShareToStoryChange = viewModel::updateAutoShareToStory,
                                    onTitleChange = viewModel::updateComposerTitle,
                                    onContentChange = viewModel::updateComposerContent,
                                    onHashtagsChange = viewModel::updateComposerHashtags,
                                    onGenerateWithAi = viewModel::generatePostWithAi,
                                    onBroadcastOneTap = viewModel::broadcastOneTap,
                                    onGoalChange = viewModel::updateWeeklyGoal,
                                    onNicheChange = viewModel::updateWeeklyNiche,
                                    onPostsCountChange = viewModel::updateWeeklyPostsCount,
                                    onGenerateWeeklyPlan = viewModel::generateWeeklyScheduleWithAi,
                                    onSyncPostToFacebook = viewModel::syncScheduledPostToFacebook,
                                    onDeletePost = viewModel::deletePost,
                                    onOpenConnectSheet = {
                                        viewModel.clearPageActionFeedback()
                                        showConnectSheet = true
                                    }
                                )
                            }

                            AppDestination.REPORTS -> {
                                val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
                                val pagesState by viewModel.pagesState.collectAsStateWithLifecycle()
                                val reportsState by viewModel.reportsState.collectAsStateWithLifecycle()
                                val reportActionState by viewModel.reportActionState.collectAsStateWithLifecycle()
                                val selectedAiModel by viewModel.selectedAiModel.collectAsStateWithLifecycle()
                                val selectedThinkingLevel by viewModel.selectedThinkingLevel.collectAsStateWithLifecycle()
                                ReportsScreen(
                                    userProfileState = userProfileState,
                                    pagesState = pagesState,
                                    reportsState = reportsState,
                                    reportActionState = reportActionState,
                                    securityState = securityState,
                                    appUpdateState = appUpdateState,
                                    selectedAiModel = selectedAiModel,
                                    selectedThinkingLevel = selectedThinkingLevel,
                                    onSelectAiModel = viewModel::selectAiModel,
                                    onSelectThinkingLevel = viewModel::selectAiThinkingLevel,
                                    fallbackUserName = userName,
                                    fallbackUserEmail = userEmail,
                                    fallbackUserPhoto = userPhotoUrl,
                                    onGenerateDailyReportNow = {
                                        viewModel.generateDailyReportNow(ReportTrigger.MANUAL)
                                    },
                                    onUpdateAutoReportSchedule = viewModel::updateAutoReportSchedule,
                                    onDeleteReport = viewModel::deleteReport,
                                    onCheckRemoteUpdate = { viewModel.checkRemoteUpdate(manual = true) },
                                    onPerformRemoteUpdate = {
                                        viewModel.performRemoteUpdate(playUpdateManager, playUpdateLauncher)
                                    },
                                    onToggleAutoUpdate = viewModel::setAutoUpdateEnabled,
                                    onToggleWifiOnlyUpdate = viewModel::setWifiOnlyUpdateEnabled,
                                    onSaveGitHubRepoSlug = viewModel::saveGitHubRepoSlug,
                                    onSaveCustomUpdateFeedUrl = viewModel::saveCustomUpdateFeedUrl,
                                    onOpenSecurityCenter = {
                                        viewModel.clearSecurityNotices()
                                        showSecuritySheet = true
                                    },
                                    onSignOutClick = {
                                        signOut(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (useNavRail) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        LiquidGlassSideRail(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it },
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
                        )
                        screenContent(Modifier.weight(1f))
                    }
                }
            } else {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        LiquidGlassBottomDock(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it }
                        )
                    }
                ) { innerPadding ->
                    screenContent(Modifier.padding(innerPadding))
                }
            }
        }
    }

    if (showConnectSheet) {
        val pageActionState by viewModel.pageActionState.collectAsStateWithLifecycle()
        ConnectPageBottomSheet(
            isLoading = pageActionState.isLoading,
            errorMessage = pageActionState.error,
            onDismiss = {
                viewModel.clearPageActionFeedback()
                showConnectSheet = false
            },
            onImportAllWithUserToken = { token ->
                viewModel.importPagesWithUserToken(token) {
                    showConnectSheet = false
                }
            },
            onConnectPersonalProfile = { token ->
                viewModel.connectPersonalProfile(token) {
                    showConnectSheet = false
                }
            },
            onConnectSinglePage = { pageId, pageToken ->
                viewModel.connectSinglePage(pageId, pageToken) {
                    showConnectSheet = false
                }
            }
        )
    }

    if (showSecuritySheet) {
        SecurityCenterSheet(
            state = securityState,
            onDismiss = {
                viewModel.clearSecurityNotices()
                showSecuritySheet = false
            },
            onStartEnrollment = viewModel::startTwoFactorEnrollment,
            onConfirmEnrollment = viewModel::confirmTwoFactorEnrollment,
            onCancelEnrollment = viewModel::cancelTwoFactorEnrollment,
            onAcknowledgeRecoveryCodes = viewModel::acknowledgeRecoveryCodes,
            onDisableTwoFactor = viewModel::disableTwoFactor,
            onToggleBiometricLock = viewModel::toggleBiometricLock,
            onToggleAutoLock = viewModel::toggleAutoLock,
            onLockAppNow = {
                showSecuritySheet = false
                viewModel.lockAppNow()
            }
        )
    }
}

/**
 * Floating 3D Raised Liquid Glass Bottom Navigation Dock.
 * Strictly respects WindowInsets.navigationBars so gesture pill / 3-button nav never clips tabs.
 */
@Composable
private fun LiquidGlassBottomDock(
    currentTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit,
) {
    val dockShape = remember { RoundedCornerShape(30.dp) }
    val bodyBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.18f),
                CyanBright.copy(alpha = 0.08f),
                VioletIridescent.copy(alpha = 0.10f),
            )
        )
    }
    val rimBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.60f),
                CyanBright.copy(alpha = 0.44f),
                GlassSpecularWhite.copy(alpha = 0.14f),
                VioletIridescent.copy(alpha = 0.40f),
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = dockShape,
                    ambientColor = CyanBright.copy(alpha = 0.34f),
                    spotColor = Color(0xFF000614)
                )
                .clip(dockShape)
                .background(GlassBevelShadow)
                .padding(bottom = 3.dp)
                .clip(dockShape)
                .background(GlassDockBg)
                .background(bodyBrush)
                .drawWithCache {
                    val cr = CornerRadius(30.dp.toPx(), 30.dp.toPx())
                    val sheenH = size.height * 0.40f
                    val sheenBrush = Brush.verticalGradient(
                        colors = listOf(
                            GlassSpecularWhite.copy(alpha = 0.22f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = sheenH
                    )
                    val ix = 2.dp.toPx()
                    val iy = 1.dp.toPx()
                    onDrawBehind {
                        drawRoundRect(
                            brush = sheenBrush,
                            topLeft = Offset(ix, iy),
                            size = Size((size.width - ix * 2f).coerceAtLeast(0f), sheenH),
                            cornerRadius = cr
                        )
                    }
                }
                .border(width = 1.15.dp, brush = rimBrush, shape = dockShape)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppDestination.entries.forEach { dest ->
                    val selected = currentTab == dest
                    LiquidGlassNavItem(
                        dest = dest,
                        selected = selected,
                        onClick = { onSelectTab(dest) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("nav_tab_${dest.routeId}")
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassSideRail(
    currentTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val railShape = remember { RoundedCornerShape(28.dp) }
    val rimBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.56f),
                CyanBright.copy(alpha = 0.38f),
                VioletIridescent.copy(alpha = 0.35f)
            )
        )
    }
    Box(
        modifier = modifier
            .width(92.dp)
            .shadow(
                elevation = 10.dp,
                shape = railShape,
                ambientColor = CyanBright.copy(alpha = 0.30f),
                spotColor = Color(0xFF000614)
            )
            .clip(railShape)
            .background(GlassBevelShadow)
            .padding(bottom = 3.dp)
            .clip(railShape)
            .background(GlassDockBg)
            .border(width = 1.15.dp, brush = rimBrush, shape = railShape)
            .padding(vertical = 12.dp, horizontal = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppDestination.entries.forEach { dest ->
                val selected = currentTab == dest
                LiquidGlassNavItem(
                    dest = dest,
                    selected = selected,
                    onClick = { onSelectTab(dest) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("nav_tab_${dest.routeId}")
                )
            }
        }
    }
}

@Composable
private fun LiquidGlassNavItem(
    dest: AppDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liftScale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "nav_scale"
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "nav_tint"
    )
    val pillShape = remember { RoundedCornerShape(22.dp) }
    val activeBgBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                CyanBright.copy(alpha = 0.42f),
                CobaltPrimary.copy(alpha = 0.52f),
                VioletIridescent.copy(alpha = 0.36f)
            )
        )
    }
    val activeRimBrush = remember {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.70f),
                CyanIce.copy(alpha = 0.45f),
                GlassSpecularWhite.copy(alpha = 0.16f)
            )
        )
    }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = liftScale
                scaleY = liftScale
            }
            .clip(pillShape)
            .then(
                if (selected) {
                    Modifier
                        .background(activeBgBrush)
                        .border(width = 1.dp, brush = activeRimBrush, shape = pillShape)
                } else {
                    Modifier
                }
            )
            .clickable(
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = ripple(color = CyanIce),
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                contentDescription = dest.label,
                tint = contentTint,
                modifier = Modifier.size(21.dp)
            )
            AutoFitText(
                text = dest.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentTint,
                maxLines = 1,
                minFontSize = 9.sp,
            )
        }
    }
}

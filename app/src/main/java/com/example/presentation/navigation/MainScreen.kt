package com.example.presentation.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.presentation.MainViewModel
import com.example.presentation.ai.AiCoachScreen
import com.example.presentation.blocks.BlocksScreen
import com.example.presentation.focus.FocusScreen
import com.example.presentation.forest.ForestHomeScreen
import com.example.presentation.history.HistoryScreen
import com.example.presentation.onboarding.CinematicIntroScreen
import com.example.presentation.onboarding.OnboardingScreen
import com.example.presentation.planner.StudyPlannerScreen
import com.example.presentation.profile.AchievementsRewardsScreen
import com.example.presentation.settings.SettingsScreen
import com.example.presentation.stats.StatsScreen
import com.example.ui.theme.DockNavItem
import com.example.ui.theme.FloatingSplitGlassDock
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.isObsidianDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import com.example.BuildConfig

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    // Collect ONLY narrow state slices at navigation root so timer ticks & sensor telemetry do not recompose the shell
    val isFocusing by viewModel.isFocusingFlow.collectAsStateWithLifecycle()
    val activeNavTab by viewModel.activeNavTabFlow.collectAsStateWithLifecycle()
    val onboardingCompleted by viewModel.onboardingCompletedFlow.collectAsStateWithLifecycle()
    val showCinematicIntro by viewModel.showCinematicIntroFlow.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotionFlow.collectAsStateWithLifecycle()
    val remoteUpdate by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
    val dismissedUpdateVersion by viewModel.appUpdateDismissedVersion.collectAsStateWithLifecycle()
    val isAdminUser by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val incomingPaymentClaim by viewModel.liveIncomingPaymentClaim.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showTreesCatalog by remember { mutableStateOf(false) }
    var showAiCoach by remember { mutableStateOf(false) }
    var showSanctuary by remember { mutableStateOf(false) }
    var showGroupStudy by remember { mutableStateOf(false) }
    var showBlocks by remember { mutableStateOf(false) }
    var showProPaywall by remember { mutableStateOf(false) }
    var showOwnerAdmin by remember { mutableStateOf(false) }
    var showAchievementsRewards by remember { mutableStateOf(false) }
    var achievementsRewardsTab by remember { mutableIntStateOf(0) }
    val saveableStateHolder = rememberSaveableStateHolder()
    val visitedTabs = remember { mutableStateListOf(activeNavTab) }
    remember(activeNavTab) {
        if (!visitedTabs.contains(activeNavTab)) {
            visitedTabs.add(activeNavTab)
        }
        true
    }

    val primaryDockItems = remember {
        listOf(
            DockNavItem("Forest", Icons.Rounded.Eco, "nav_forest", 0),
            DockNavItem("Focus", Icons.Rounded.Timer, "nav_focus", 1),
            DockNavItem("Blocks", Icons.Rounded.Shield, "nav_blocks", 6),
            DockNavItem("Plan", Icons.AutoMirrored.Rounded.EventNote, "nav_planner", 5),
            DockNavItem("Stats", Icons.Rounded.BarChart, "nav_stats", 2)
        )
    }
    val settingsDockItem = remember {
        DockNavItem("Profile", Icons.Rounded.Settings, "nav_settings", 4)
    }

    // Intercept back button cleanly across active focus and sub-screens
    BackHandler(
        enabled = isFocusing || showTreesCatalog || showAiCoach || showSanctuary || showGroupStudy || showBlocks || showProPaywall || showOwnerAdmin || showAchievementsRewards || showCinematicIntro
    ) {
        when {
            showCinematicIntro -> viewModel.completeCinematicIntro()
            showProPaywall -> showProPaywall = false
            showOwnerAdmin -> showOwnerAdmin = false
            showAchievementsRewards -> showAchievementsRewards = false
            showGroupStudy -> showGroupStudy = false
            showSanctuary -> showSanctuary = false
            showBlocks -> showBlocks = false
            showAiCoach -> showAiCoach = false
            showTreesCatalog -> showTreesCatalog = false
            else -> viewModel.requestEndSessionConfirmation()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            showCinematicIntro && !isFocusing -> {
                CinematicIntroScreen(
                    reducedMotion = reducedMotion,
                    onFinished = { viewModel.completeCinematicIntro() }
                )
            }

            !onboardingCompleted -> {
                OnboardingScreen(
                    viewModel = viewModel,
                    onFinished = { viewModel.completeOnboarding() }
                )
            }

            showProPaywall && !isFocusing -> {
                com.example.presentation.pro.FoXusProPaywallScreen(
                    viewModel = viewModel,
                    onDismiss = { showProPaywall = false }
                )
            }

            showOwnerAdmin && isAdminUser && !isFocusing -> {
                com.example.presentation.admin.OwnerAdminScreen(
                    viewModel = viewModel,
                    onBack = { showOwnerAdmin = false }
                )
            }

            showBlocks && !isFocusing -> {
                BlocksScreen(
                    viewModel = viewModel,
                    onOpenProPaywall = { showProPaywall = true },
                    onBack = { showBlocks = false }
                )
            }

            showAiCoach && !isFocusing -> {
                AiCoachScreen(
                    viewModel = viewModel,
                    onOpenProPaywall = { showProPaywall = true },
                    onBack = { showAiCoach = false }
                )
            }

            showSanctuary && !isFocusing -> {
                com.example.presentation.sanctuary.FlowSanctuaryScreen(
                    viewModel = viewModel,
                    onStartDeepFocus = {
                        showSanctuary = false
                        viewModel.setActiveTab(1)
                    },
                    onBack = { showSanctuary = false }
                )
            }

            showGroupStudy && !isFocusing -> {
                com.example.presentation.group.GroupStudyScreen(
                    viewModel = viewModel,
                    onOpenAuthProfile = {
                        showGroupStudy = false
                        viewModel.setActiveTab(4)
                    },
                    onBack = { showGroupStudy = false }
                )
            }

            showTreesCatalog && !isFocusing -> {
                com.example.presentation.tree.TreeCollectionScreen(
                    viewModel = viewModel,
                    onBack = { showTreesCatalog = false }
                )
            }

            showAchievementsRewards && !isFocusing -> {
                AchievementsRewardsScreen(
                    viewModel = viewModel,
                    initialTab = achievementsRewardsTab,
                    onOpenTreeCollection = {
                        showAchievementsRewards = false
                        showTreesCatalog = true
                    },
                    onBack = { showAchievementsRewards = false }
                )
            }

            else -> {
                if (isFocusing) {
                    FocusScreen(viewModel = viewModel)
                } else {
                    val isHomeOverlayFree = !showTreesCatalog && !showAiCoach && !showSanctuary && !showGroupStudy && !showBlocks && !showAchievementsRewards && !showCinematicIntro
                    // Keep visited primary tabs alive lazily with zero measure/draw/touch overhead when hidden
                    // and smooth Apple-like fade-in transitions when switching tabs.
                    Box(modifier = Modifier.fillMaxSize()) {
                        visitedTabs.forEach { tabIndex ->
                            val isSelected = tabIndex == activeNavTab
                            val tabAlpha by animateFloatAsState(
                                targetValue = if (isSelected) 1f else 0f,
                                animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing),
                                label = "tab_fade_$tabIndex"
                            )
                            androidx.compose.runtime.key(tabIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = tabAlpha }
                                        .layout { measurable, constraints ->
                                            if (isSelected) {
                                                val placeable = measurable.measure(constraints)
                                                layout(placeable.width, placeable.height) {
                                                    placeable.placeRelative(0, 0)
                                                }
                                            } else {
                                                layout(0, 0) {}
                                            }
                                        }
                                ) {
                                    saveableStateHolder.SaveableStateProvider(key = tabIndex) {
                                        when (tabIndex) {
                                            0 -> ForestHomeScreen(
                                                viewModel = viewModel,
                                                isCanvasActive = isSelected && isHomeOverlayFree,
                                                onStartFocusClicked = {
                                                    val latestState = viewModel.uiState.value
                                                    viewModel.setActiveTab(1)
                                                    if (latestState.selectedMode == com.example.domain.model.FocusMode.STANDARD) {
                                                        viewModel.startFocusSession()
                                                    } else {
                                                        val hasCamera = androidx.core.content.ContextCompat.checkSelfPermission(
                                                            context,
                                                            android.Manifest.permission.CAMERA
                                                        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                                        if (hasCamera) {
                                                            viewModel.setCameraPermission(true)
                                                            viewModel.startPlacementCalibration {
                                                                viewModel.startFocusSession()
                                                            }
                                                        }
                                                    }
                                                },
                                                onTreesCatalogClicked = { showTreesCatalog = true },
                                                onAiCoachClicked = { showAiCoach = true },
                                                onSanctuaryClicked = { showSanctuary = true },
                                                onBlocksClicked = { viewModel.setActiveTab(6) },
                                                onProfileClicked = { viewModel.setActiveTab(4) },
                                                onOpenProPaywall = { showProPaywall = true },
                                                onOpenScheduleTab = { viewModel.setActiveTab(5) }
                                            )
                                            1 -> FocusScreen(
                                                viewModel = viewModel,
                                                onBlocksClicked = { viewModel.setActiveTab(6) },
                                                onGroupStudyClicked = { showGroupStudy = true },
                                                onOpenProPaywall = { showProPaywall = true }
                                            )
                                            2 -> StatsScreen(
                                                viewModel = viewModel,
                                                onAiCoachClicked = { showAiCoach = true },
                                                onOpenHistory = { viewModel.setActiveTab(3) },
                                                onOpenAchievementsRewards = {
                                                    achievementsRewardsTab = 0
                                                    showAchievementsRewards = true
                                                }
                                            )
                                            3 -> HistoryScreen(viewModel = viewModel)
                                            4 -> SettingsScreen(
                                                viewModel = viewModel,
                                                onBlocksClicked = { viewModel.setActiveTab(6) },
                                                onOpenTreeCollection = { showTreesCatalog = true },
                                                onOpenProPaywall = { showProPaywall = true },
                                                onOpenOwnerAdmin = { if (isAdminUser) showOwnerAdmin = true },
                                                onOpenHistory = { viewModel.setActiveTab(3) },
                                                onOpenAchievementsRewards = { tab ->
                                                    achievementsRewardsTab = tab
                                                    showAchievementsRewards = true
                                                }
                                            )
                                            5 -> StudyPlannerScreen(
                                                viewModel = viewModel,
                                                onAiCoachClicked = { showAiCoach = true },
                                                onGroupStudyClicked = { showGroupStudy = true }
                                            )
                                            6 -> BlocksScreen(
                                                viewModel = viewModel,
                                                onOpenProPaywall = { showProPaywall = true },
                                                onBack = { viewModel.setActiveTab(1) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Split Glass Bottom Navigation Dock (hidden during onboarding, intro, paywall, admin & full-screen overlays)
                val isOverlayOpen = showCinematicIntro ||
                    !onboardingCompleted ||
                    showProPaywall ||
                    showOwnerAdmin ||
                    showBlocks ||
                    showAiCoach ||
                    showSanctuary ||
                    showGroupStudy ||
                    showTreesCatalog ||
                    showAchievementsRewards
                AnimatedVisibility(
                    visible = !isFocusing && !isOverlayOpen,
                    enter = slideInVertically(
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        initialOffsetY = { it }
                    ) + fadeIn(tween(160)),
                    exit = slideOutVertically(
                        animationSpec = tween(180),
                        targetOffsetY = { it }
                    ) + fadeOut(tween(120)),
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    val isDark = isObsidianDarkTheme()
                    val scrimColor = if (isDark) ObsidianVoid else MaterialTheme.colorScheme.background
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            scrimColor.copy(alpha = 0.85f),
                                            scrimColor
                                        )
                                    )
                                )
                        )
                        FloatingSplitGlassDock(
                            primaryItems = primaryDockItems,
                            detachedItem = settingsDockItem,
                            selectedIndex = activeNavTab,
                            onSelect = { viewModel.setActiveTab(it) }
                        )
                    }
                }
            }
        }

        // Persistent In-App OTA Update Prompt: stays visible until user clicks Update Now!
        if (!showCinematicIntro &&
            !isFocusing &&
            remoteUpdate.latestVersionCode > BuildConfig.VERSION_CODE &&
            remoteUpdate.latestVersionCode != dismissedUpdateVersion &&
            remoteUpdate.apkDownloadUrl.isNotBlank()
        ) {
            var isDownloadingUpdate by remember(remoteUpdate.latestVersionCode) { mutableStateOf(false) }
            var downloadProgress by remember(remoteUpdate.latestVersionCode) { mutableStateOf(0f) }
            var downloadError by remember(remoteUpdate.latestVersionCode) { mutableStateOf<String?>(null) }

            AlertDialog(
                onDismissRequest = { /* Intentionally persistent until user clicks Update */ },
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                containerColor = Color(0xFF0E1511),
                title = {
                    Text(
                        text = "FoXus Update v${remoteUpdate.latestVersionName.ifBlank { remoteUpdate.latestVersionCode.toString() }} Available",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = remoteUpdate.releaseNotes.ifBlank {
                                "A new version of FoXus with fixes, smoother performance & new features is ready."
                            },
                            color = Color(0xFFD5DFD9),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Installed: v${BuildConfig.VERSION_NAME} -> New: v${remoteUpdate.latestVersionName}",
                            color = com.example.ui.theme.EmeraldBright,
                            style = MaterialTheme.typography.labelSmall
                        )
                        if (isDownloadingUpdate) {
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = com.example.ui.theme.EmeraldBright
                            )
                            Text(
                                text = "Downloading APK... ${(downloadProgress * 100).toInt()}%",
                                color = Color(0xFFD5DFD9),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        downloadError?.let { err ->
                            Text(
                                text = err,
                                color = Color(0xFFFFB74D),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isDownloadingUpdate,
                        onClick = {
                            isDownloadingUpdate = true
                            downloadProgress = 0.05f
                            downloadError = null
                            viewModel.downloadUpdateApkForInstall(
                                rawUrl = remoteUpdate.apkDownloadUrl,
                                versionName = remoteUpdate.latestVersionName,
                                onProgress = { pct -> downloadProgress = pct },
                                onResult = { res ->
                                    isDownloadingUpdate = false
                                    val apkFile = res.getOrNull()
                                    if (apkFile != null) {
                                        val launched = runCatching {
                                            val uri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                apkFile
                                            )
                                            val installIntent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/vnd.android.package-archive")
                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(installIntent)
                                            true
                                        }.getOrDefault(false)
                                        if (launched) {
                                            viewModel.dismissAppUpdatePrompt(remoteUpdate.latestVersionCode)
                                        } else {
                                            downloadError = "Unable to open APK installer automatically."
                                        }
                                    } else {
                                        // Fallback: open direct link in browser and close popup only after user initiated update
                                        val fallbackOpened = runCatching {
                                            val direct = com.example.domain.admin.OtaUpdateUrlHelper.toDirectDownloadUrl(remoteUpdate.apkDownloadUrl)
                                            context.startActivity(
                                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(direct)).apply {
                                                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                            )
                                            true
                                        }.getOrDefault(false)
                                        if (fallbackOpened) {
                                            viewModel.dismissAppUpdatePrompt(remoteUpdate.latestVersionCode)
                                        } else {
                                            downloadError = res.exceptionOrNull()?.localizedMessage ?: "Update download failed."
                                        }
                                    }
                                }
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.example.ui.theme.EmeraldBright,
                            contentColor = com.example.ui.theme.ObsidianInk
                        )
                    ) {
                        Text(if (isDownloadingUpdate) "Downloading..." else "Update Now", fontWeight = FontWeight.Bold)
                    }
                },
                shape = RoundedCornerShape(24.dp)
            )
        }

        // Instant Owner Payment Approval Popup (strictly restricted to authorized Admin accounts)
        incomingPaymentClaim?.takeIf { isAdminUser }?.let { claim ->
            AlertDialog(
                onDismissRequest = { viewModel.dismissIncomingPaymentPopup() },
                containerColor = Color(0xFF0E1511),
                title = {
                    Text(
                        text = "New Payment Waiting: ₹${claim.amountInr}",
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.GoldPro
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${claim.displayName.ifBlank { "Student" }} (${claim.email.ifBlank { claim.uid }})",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Plan: ${claim.planLabel.ifBlank { "PRO" }} · UTR: ${claim.utrNumber}",
                            color = com.example.ui.theme.EmeraldBright,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Tap Approve below to immediately unlock FoXus PRO on their device and dispatch order confirmation receipt.",
                            color = Color(0xFFB5C3BA),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.adminResolveUpiClaim(claim.claimId, claim.uid, approve = true)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.example.ui.theme.EmeraldBright,
                            contentColor = com.example.ui.theme.ObsidianInk
                        )
                    ) {
                        Text("Approve & Grant PRO", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { viewModel.dismissIncomingPaymentPopup() },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Later")
                    }
                },
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}

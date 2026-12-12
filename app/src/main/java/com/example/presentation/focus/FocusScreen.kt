package com.example.presentation.focus

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Coffee
import com.example.presentation.tree.TreeSpeciesThumbnail
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.FocusMode
import com.example.domain.model.SessionState
import com.example.domain.model.TreeStage
import com.example.presentation.MainViewModel
import com.example.presentation.TimerProfile
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.DashedGlassCard
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.ErrorStateBanner
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.ScreenHeader
import com.example.ui.theme.WhitePillCtaButton
import com.example.ui.theme.isObsidianDarkTheme

@Composable
fun FocusScreen(
    viewModel: MainViewModel,
    onBlocksClicked: () -> Unit = {},
    onGroupStudyClicked: () -> Unit = {},
    onOpenProPaywall: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isProUnlocked by viewModel.isProUnlocked.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showCameraPermissionDialog by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        viewModel.setCameraPermission(isGranted)
        if (isGranted) {
            viewModel.startPlacementCalibration {
                viewModel.startFocusSession()
            }
        }
    }

    fun initiateStart() {
        if (uiState.selectedMode == FocusMode.PLACEMENT) {
            val hasCamera = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasCamera) {
                showCameraPermissionDialog = true
            } else {
                viewModel.setCameraPermission(true)
                viewModel.startPlacementCalibration {
                    viewModel.startFocusSession()
                }
            }
        } else {
            viewModel.startFocusSession()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_screen")
    ) {
        when (uiState.sessionState) {
            SessionState.CALIBRATING -> {
                PlacementCalibrationView(
                    calibrationProgress = uiState.calibrationProgress,
                    movementState = uiState.movementState,
                    onCancel = { viewModel.cancelPlacementCalibration() },
                    onRetry = { viewModel.retryPlacementCalibration() }
                )
            }

            SessionState.ACTIVE, SessionState.PAUSED, SessionState.MOVED_WARNING, SessionState.RESTORED -> {
                var showLiveTutor by remember { mutableStateOf(false) }

                FocusActiveView(
                    remainingSeconds = uiState.remainingSeconds,
                    elapsedSeconds = uiState.elapsedSeconds,
                    progress = uiState.timerProgress,
                    sessionState = uiState.sessionState,
                    focusMode = uiState.selectedMode,
                    timerProfile = uiState.timerProfile,
                    pomodoroBreakMinutes = uiState.pomodoroBreakMinutes,
                    isPomodoroBreakActive = uiState.isPomodoroBreakActive,
                    wasRecovered = uiState.wasRecoveredFromBackground,
                    movementEventsCount = uiState.movementEventsCount,
                    isStrictLockActive = uiState.isStrictLockActive,
                    reducedMotion = uiState.reducedMotion,
                    treeStyle = uiState.treeStyle,
                    activeTreeId = viewModel.currentSessionTreeId.collectAsStateWithLifecycle().value,
                    speciesStage = viewModel.activeSpeciesGrowth.collectAsStateWithLifecycle().value.stage,
                    dayNightMode = uiState.dayNightMode,
                    onPauseClicked = { viewModel.pauseSession() },
                    onResumeClicked = { viewModel.resumeSession() },
                    onEndSessionClicked = { viewModel.requestEndSessionConfirmation() },
                    onOpenLiveTutor = { showLiveTutor = true }
                )

                if (showLiveTutor) {
                    LiveSessionTutorOverlay(
                        viewModel = viewModel,
                        initialTopic = uiState.selectedFocusSubjectOrTask,
                        remainingSeconds = uiState.remainingSeconds,
                        onClose = { showLiveTutor = false }
                    )
                }

                // Overlay warning if phone was moved
                AnimatedVisibility(
                    visible = uiState.sessionState == SessionState.MOVED_WARNING ||
                        uiState.sessionState == SessionState.RESTORED,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    PhoneMovedWarningOverlay(
                        movementState = uiState.movementState,
                        autoResumeEnabled = uiState.autoResume,
                        onResumeClicked = { viewModel.resumeSession() },
                        onEndSessionClicked = { viewModel.requestEndSessionConfirmation() },
                        returnProgress = uiState.returnProgress
                    )
                }

                // Debug Diagnostics HUD (when developer mode enabled)
                if (uiState.isDebugModeEnabled) {
                    PlacementDiagnosticsView(
                        diagnostics = uiState.diagnostics,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 40.dp)
                    )
                }
            }

            else -> {
                val activeTreeId = viewModel.activeTreeId.value
                val onSelectPresetCb = remember(viewModel) { { mins: Int -> viewModel.selectPresetDuration(mins) } }
                val onSelectTimerProfileCb = remember(viewModel) {
                    { profile: TimerProfile, focusMin: Int?, breakMin: Int? ->
                        viewModel.selectTimerProfile(profile, focusMin, breakMin)
                    }
                }
                val onApplyCustomCb = remember(viewModel) { { mins: Int -> viewModel.applyCustomDuration(mins) } }
                val onSelectModeCb = remember(viewModel) { { mode: FocusMode -> viewModel.selectMode(mode) } }
                val onStartClickedCb = remember(viewModel, uiState.selectedMode, context) {
                    { initiateStart() }
                }

                FocusConfigurationView(
                    viewModel = viewModel,
                    selectedDuration = uiState.selectedDurationMinutes,
                    isCustomDuration = uiState.isCustomDuration,
                    timerProfile = uiState.timerProfile,
                    pomodoroBreakMinutes = uiState.pomodoroBreakMinutes,
                    isProUnlocked = isProUnlocked,
                    selectedMode = uiState.selectedMode,
                    activeTreeId = activeTreeId,
                    selectedFocusSubjectOrTask = uiState.selectedFocusSubjectOrTask,
                    lockState = uiState.lockState,
                    onSelectPreset = onSelectPresetCb,
                    onSelectTimerProfile = onSelectTimerProfileCb,
                    onApplyCustom = onApplyCustomCb,
                    onSelectMode = onSelectModeCb,
                    onBlocksClicked = onBlocksClicked,
                    onGroupStudyClicked = onGroupStudyClicked,
                    onOpenProPaywall = onOpenProPaywall,
                    onStartClicked = onStartClickedCb
                )
            }
        }

        if (uiState.showEndConfirmation) {
            SessionEndConfirmationDialog(
                onContinue = { viewModel.dismissEndConfirmation() },
                onConfirmEnd = { viewModel.confirmEndSession() }
            )
        }

        uiState.completedResult?.let { result ->
            SessionCompletedDialog(
                result = result,
                onDismiss = { viewModel.dismissCompletedModal() },
                onStartPomodoroBreak = { viewModel.startPomodoroBreak() }
            )
        }

        if (showCameraPermissionDialog) {
            AlertDialog(
                onDismissRequest = { showCameraPermissionDialog = false },
                containerColor = MaterialTheme.colorScheme.surface,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = EmeraldElectric,
                        modifier = Modifier.size(32.dp)
                    )
                },
                title = {
                    Text(
                        text = "Placement Focus Camera Permission",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column {
                        Text(
                            text = "Placement Focus uses your phone's camera and motion sensors only to monitor whether your phone stays securely in place during your focus session.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "100% on-device local processing. No photos or videos are ever saved or uploaded.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showCameraPermissionDialog = false
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBright,
                            contentColor = ObsidianInk
                        )
                    ) {
                        Text("Grant & Begin", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    Button(
                        onClick = {
                            showCameraPermissionDialog = false
                            viewModel.selectMode(FocusMode.STANDARD)
                            viewModel.startFocusSession()
                        },
                        colors = ButtonDefaults.textButtonColors()
                    ) {
                        Text("Use Standard Focus")
                    }
                },
                shape = RoundedCornerShape(26.dp)
            )
        }
    }
}

private fun formatFocusDuration(totalMinutes: Int): String {
    val safeMinutes = totalMinutes.coerceAtLeast(1)
    val h = safeMinutes / 60
    val m = safeMinutes % 60
    return if (h > 0) {
        "%d:%02d:00".format(h, m)
    } else {
        "%02d:00".format(m)
    }
}

internal fun validateCustomInput(hoursStr: String, minutesStr: String): Pair<Int?, String?> {
    val trimmedH = hoursStr.trim()
    val trimmedM = minutesStr.trim()

    if (trimmedH.isEmpty() && trimmedM.isEmpty()) {
        return Pair(null, "Please enter custom hours or minutes.")
    }

    if ((trimmedH.isNotEmpty() && !trimmedH.all { it.isDigit() }) ||
        (trimmedM.isNotEmpty() && !trimmedM.all { it.isDigit() })
    ) {
        return Pair(null, "Please enter valid numbers.")
    }

    val h = if (trimmedH.isNotEmpty()) trimmedH.toIntOrNull() else 0
    val m = if (trimmedM.isNotEmpty()) trimmedM.toIntOrNull() else 0

    if (h == null || m == null) {
        return Pair(null, "Invalid number entered.")
    }

    if (h < 0 || m < 0) {
        return Pair(null, "Duration cannot be negative.")
    }

    if (h > 12) {
        return Pair(null, "Maximum focus duration is 12 hours.")
    }

    if (h > 0 && m > 59) {
        return Pair(null, "Minutes must be between 0 and 59 when hours are entered.")
    }

    val total = h * 60 + m
    if (total == 0) {
        return Pair(null, "Duration must be at least 1 minute.")
    }

    if (total > 720) {
        return Pair(null, "Maximum focus duration is 12 hours (720 minutes).")
    }

    return Pair(total, null)
}

@Composable
private fun FocusConfigurationView(
    viewModel: MainViewModel,
    selectedDuration: Int,
    isCustomDuration: Boolean,
    timerProfile: TimerProfile = TimerProfile.STANDARD,
    pomodoroBreakMinutes: Int = 5,
    isProUnlocked: Boolean = false,
    selectedMode: FocusMode,
    activeTreeId: String = "tree_default",
    selectedFocusSubjectOrTask: String = "",
    lockState: com.example.lock.FocusLockState = com.example.lock.FocusLockState(),
    onSelectPreset: (Int) -> Unit,
    onSelectTimerProfile: (TimerProfile, Int?, Int?) -> Unit,
    onApplyCustom: (Int) -> Unit,
    onSelectMode: (FocusMode) -> Unit,
    onBlocksClicked: () -> Unit = {},
    onGroupStudyClicked: () -> Unit = {},
    onOpenProPaywall: () -> Unit = {},
    onStartClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    val durationPresets = remember { listOf(15, 25, 45, 60) }
    var isCustomSelected by remember(isCustomDuration, selectedDuration, timerProfile) {
        mutableStateOf(timerProfile == TimerProfile.CUSTOM || (timerProfile != TimerProfile.POMODORO && (isCustomDuration || !durationPresets.contains(selectedDuration))))
    }

    var customHours by remember(selectedDuration, isCustomDuration) {
        mutableStateOf(
            if (isCustomDuration || !durationPresets.contains(selectedDuration)) {
                val h = selectedDuration / 60
                if (h > 0) h.toString() else ""
            } else ""
        )
    }
    var customMinutes by remember(selectedDuration, isCustomDuration) {
        mutableStateOf(
            if (isCustomDuration || !durationPresets.contains(selectedDuration)) {
                val m = selectedDuration % 60
                m.toString()
            } else ""
        )
    }

    var appliedCustomMinutes by remember(selectedDuration, isCustomSelected, isCustomDuration) {
        mutableStateOf<Int?>(
            if (isCustomSelected && (isCustomDuration || !durationPresets.contains(selectedDuration))) {
                selectedDuration
            } else null
        )
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    val (pendingCustomMinutes, _) = if (isCustomSelected) {
        validateCustomInput(customHours, customMinutes)
    } else {
        Pair(null, null)
    }

    val effectiveDuration = if (isCustomSelected) {
        appliedCustomMinutes ?: pendingCustomMinutes ?: selectedDuration
    } else {
        selectedDuration
    }

    val stage = TreeStage.fromDuration(effectiveDuration)
    val activeTree = remember(activeTreeId) { com.example.domain.tree.TreeCatalog.findById(activeTreeId) }
    val activeSpeciesGrowth by viewModel.activeSpeciesGrowth.collectAsStateWithLifecycle()

    EmeraldAmbientBackdrop(modifier = modifier) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp)
        ) {
            // 1. Consistent Header + Clean Duration Pill
            item(key = "header") {
                ScreenHeader(
                    title = "Focus Session",
                    subtitle = "Set your timer and grow your sanctuary.",
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xCC13221A),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onGroupStudyClicked() }
                                    .testTag("focus_group_study_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Groups,
                                        contentDescription = "Group Study Room",
                                        tint = EmeraldBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Group",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldBright
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = EmeraldElectric.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = formatFocusDuration(effectiveDuration),
                                    style = BadgeNumericStyle.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EmeraldElectric,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("selected_duration_badge")
                                )
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(20.dp))
            }

            // 2. Dark Emerald Glass Segmented Mode Selector
            item(key = "mode_selector") {
                val trackShape = RoundedCornerShape(22.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(trackShape)
                        .background(if (isDark) Color(0xCC121814) else Color(0xFFE7F0EA))
                        .border(1.dp, if (isDark) GlassBorderSubtle else Color(0x1E145A3E), trackShape)
                        .padding(5.dp)
                        .testTag("mode_selector_tabs"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModeSegmentPill(
                        label = "Placement Focus",
                        icon = Icons.Rounded.Lock,
                        selected = selectedMode == FocusMode.PLACEMENT,
                        onClick = { onSelectMode(FocusMode.PLACEMENT) },
                        modifier = Modifier.weight(1f)
                    )
                    ModeSegmentPill(
                        label = "Standard Focus",
                        icon = Icons.Rounded.Timer,
                        selected = selectedMode == FocusMode.STANDARD,
                        onClick = { onSelectMode(FocusMode.STANDARD) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // 3. Mode Explainer Liquid Glass Card
            item(key = "mode_explainer") {
                LiquidGlassCard(
                    highlighted = selectedMode == FocusMode.PLACEMENT,
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(EmeraldElectric.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selectedMode == FocusMode.PLACEMENT) Icons.Rounded.Shield else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = EmeraldElectric,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (selectedMode == FocusMode.PLACEMENT) "Physical Phone Stillness" else "Standard Countdown",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (selectedMode == FocusMode.PLACEMENT)
                                    "Place your phone resting on your desk. FoXus locks position using motion sensors & camera. Picking it up pauses progress."
                                else "Standard countdown timer. Session continues smoothly in the background with persistent notifications.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // 4. Session Timer Profile Tabs (Standard | Pomodoro | Custom) & Duration Selector
            item(key = "duration_selector") {
                Text(
                    text = "Session Mode & Duration",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 3-Mode Timer Profile Selector (Standard | Pomodoro | Custom)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timer_profile_tabs"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val profiles = listOf(
                        Triple(TimerProfile.STANDARD, "Standard", Icons.Rounded.Timer),
                        Triple(TimerProfile.POMODORO, "Pomodoro", Icons.Rounded.Loop),
                        Triple(TimerProfile.CUSTOM, "Custom", Icons.Rounded.Tune)
                    )
                    profiles.forEach { (profile, label, icon) ->
                        val selected = when (profile) {
                            TimerProfile.CUSTOM -> isCustomSelected
                            TimerProfile.POMODORO -> !isCustomSelected && timerProfile == TimerProfile.POMODORO
                            TimerProfile.STANDARD -> !isCustomSelected && timerProfile == TimerProfile.STANDARD
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) EmeraldElectric.copy(alpha = 0.22f) else if (isDark) Color(0xCC121914) else Color(0xFFEBF3EE),
                            border = BorderStroke(
                                1.dp,
                                if (selected) EmeraldBright else GlassBorderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    when (profile) {
                                        TimerProfile.STANDARD -> {
                                            isCustomSelected = false
                                            appliedCustomMinutes = null
                                            validationError = null
                                            onSelectTimerProfile(TimerProfile.STANDARD, 25, null)
                                        }
                                        TimerProfile.POMODORO -> {
                                            if (!isProUnlocked) {
                                                onOpenProPaywall()
                                            } else {
                                                isCustomSelected = false
                                                appliedCustomMinutes = null
                                                validationError = null
                                                onSelectTimerProfile(TimerProfile.POMODORO, 25, 5)
                                            }
                                        }
                                        TimerProfile.CUSTOM -> {
                                            isCustomSelected = true
                                            validationError = null
                                            onSelectTimerProfile(TimerProfile.CUSTOM, null, null)
                                            if (customHours.isEmpty() && customMinutes.isEmpty()) {
                                                val h = selectedDuration / 60
                                                val m = selectedDuration % 60
                                                customHours = if (h > 0) h.toString() else ""
                                                customMinutes = m.toString()
                                            }
                                        }
                                    }
                                }
                                .testTag("timer_type_${label.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (profile == TimerProfile.POMODORO && !isProUnlocked) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = com.example.ui.theme.GoldPro
                                    ) {
                                        Text(
                                            text = "PRO",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ObsidianInk,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (timerProfile == TimerProfile.POMODORO && !isCustomSelected) {
                    val pomodoroPresets = listOf(
                        Triple("Classic", 25, 5),
                        Triple("Deep Flow", 50, 10),
                        Triple("Quick Sprint", 20, 5)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pomodoroPresets.forEach { (title, focusM, breakM) ->
                            val isSelectedPomo = selectedDuration == focusM && pomodoroBreakMinutes == breakM
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelectedPomo) EmeraldBright else if (isDark) Color(0xCC161E19) else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelectedPomo) EmeraldElectric else GlassBorderSubtle
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable {
                                        onSelectTimerProfile(TimerProfile.POMODORO, focusM, breakM)
                                    }
                                    .testTag("pomodoro_preset_${focusM}_${breakM}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "${focusM}/${breakM}",
                                        style = BadgeNumericStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                        color = if (isSelectedPomo) ObsidianInk else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = if (isSelectedPomo) ObsidianInk.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldElectric.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Coffee,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pomodoro cycle: ${selectedDuration}m focused work followed by a ${pomodoroBreakMinutes}m rest timer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        durationPresets.forEach { minutes ->
                            val isSelected = !isCustomSelected && selectedDuration == minutes
                            DurationGlassChip(
                                label = "${minutes}m",
                                selected = isSelected,
                                onClick = {
                                    isCustomSelected = false
                                    appliedCustomMinutes = null
                                    validationError = null
                                    onSelectPreset(minutes)
                                },
                                modifier = Modifier.testTag("duration_chip_${minutes}m")
                            )
                        }

                        val customLabel = if (isCustomSelected && (isCustomDuration || !durationPresets.contains(effectiveDuration) || appliedCustomMinutes != null)) {
                            "Custom · ${formatFocusDuration(effectiveDuration)}"
                        } else {
                            "Custom"
                        }

                        DurationGlassChip(
                            label = customLabel,
                            selected = isCustomSelected,
                            onClick = {
                                isCustomSelected = true
                                validationError = null
                                onSelectTimerProfile(TimerProfile.CUSTOM, null, null)
                                if (customHours.isEmpty() && customMinutes.isEmpty()) {
                                    val h = selectedDuration / 60
                                    val m = selectedDuration % 60
                                    customHours = if (h > 0) h.toString() else ""
                                    customMinutes = m.toString()
                                }
                            },
                            modifier = Modifier.testTag("duration_chip_custom")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // 5. Custom Duration Selector Card (Dashed Glass Card — 100% logic & tags preserved)
            if (isCustomSelected) {
                item(key = "custom_duration_card") {
                    DashedGlassCard(
                        cornerRadius = 22.dp,
                        dashColor = EmeraldElectric.copy(alpha = 0.42f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_duration_card")
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Custom Duration",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldElectric
                                )
                                if (appliedCustomMinutes != null && validationError == null) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = EmeraldElectric.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Applied",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = EmeraldElectric,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Set hours and minutes, then tap Set Custom Time to apply.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hours",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = customHours,
                                        onValueChange = { newVal ->
                                            if (newVal.all { it.isDigit() } && newVal.length <= 2) {
                                                customHours = newVal
                                                validationError = null
                                            }
                                        },
                                        placeholder = { Text("0") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = EmeraldElectric,
                                            unfocusedBorderColor = GlassBorderSubtle
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("custom_hours_input")
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Minutes",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = customMinutes,
                                        onValueChange = { newVal ->
                                            if (newVal.all { it.isDigit() } && newVal.length <= 3) {
                                                customMinutes = newVal
                                                validationError = null
                                            }
                                        },
                                        placeholder = { Text("30") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = EmeraldElectric,
                                            unfocusedBorderColor = GlassBorderSubtle
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("custom_minutes_input")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    val (validTotalMinutes, error) = validateCustomInput(customHours, customMinutes)
                                    if (error != null) {
                                        validationError = error
                                        appliedCustomMinutes = null
                                    } else if (validTotalMinutes != null) {
                                        validationError = null
                                        appliedCustomMinutes = validTotalMinutes
                                        onApplyCustom(validTotalMinutes)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("set_custom_time_button"),
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldBright,
                                    contentColor = ObsidianInk
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Set Custom Time",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (validationError != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                ErrorStateBanner(
                                    message = validationError!!,
                                    modifier = Modifier.testTag("custom_timer_error_banner")
                                )
                            }

                            if (appliedCustomMinutes != null && validationError == null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = EmeraldElectric.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.3f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_timer_applied_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldElectric,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "${formatFocusDuration(appliedCustomMinutes!!)} selected",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Timer set. Tap Begin Focus below to start.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 5.5 Optional Study Subject / Task Tag (connects Focus Session -> History & Analytics)
            item(key = "subject_task_tags") {
                val subjects by viewModel.studySubjects.collectAsStateWithLifecycle()
                val tasks by viewModel.studyTasks.collectAsStateWithLifecycle()
                val tagOptions = remember(subjects, tasks) {
                    buildList {
                        add("")
                        subjects.forEach { add(it.name) }
                        tasks.filter { !it.isCompleted }.take(4).forEach { t ->
                            val label = if (t.subjectName.isNotBlank()) "${t.subjectName} • ${t.title}" else t.title
                            if (!contains(label)) add(label)
                        }
                    }
                }
                if (tagOptions.size > 1 || selectedFocusSubjectOrTask.isNotBlank()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "FOCUS SUBJECT / TASK",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.8.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(tagOptions.size, key = { idx -> tagOptions[idx] }) { idx ->
                                val tag = tagOptions[idx]
                                val displayLabel = tag.ifBlank { "General Focus" }
                                val isSel = selectedFocusSubjectOrTask == tag
                                val onSelectTag = remember(viewModel, tag) {
                                    { viewModel.selectFocusSubjectOrTask(tag) }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSel) EmeraldBright else Color(0xCC121D17),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) EmeraldElectric else GlassBorderSubtle
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onSelectTag)
                                ) {
                                    Text(
                                        text = displayLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }

            // 6. Growth Reward Forecast Liquid Glass Card
            item(key = "growth_reward_forecast") {
                val xpReward = stage.xpValue + if (selectedMode == FocusMode.PLACEMENT) 30 else 0
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(activeTree.palette.primaryFoliage.copy(alpha = 0.14f))
                                    .border(1.dp, activeTree.palette.primaryFoliage.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                TreeSpeciesThumbnail(
                                    tree = activeTree,
                                    modifier = Modifier.size(46.dp),
                                    stage = activeSpeciesGrowth.stage,
                                    stageProgress = activeSpeciesGrowth.stageProgress,
                                    isNight = true
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column {
                                Text(
                                    text = activeTree.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val nextStageHint = activeSpeciesGrowth.nextStage?.let {
                                    " • ${activeSpeciesGrowth.minutesToNextStage}m to ${it.displayName}"
                                } ?: " • Full Canopy"
                                Text(
                                    text = "Stage ${activeSpeciesGrowth.stage.stageNumber}/5 • ${activeSpeciesGrowth.stage.displayName}$nextStageHint",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldElectric.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = "+${xpReward} XP",
                                style = BadgeNumericStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EmeraldElectric,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // 7. Signature Pure-White Pill Primary CTA Button + Blocks Protection Strip
            item(key = "blocks_and_begin_cta") {
                val blockSummary = remember(lockState, selectedMode) {
                    com.example.lock.FocusLockManager.summarizeBlockingStatus(
                        lockState = lockState,
                        isSessionActive = false,
                        isPlacementDefault = selectedMode == FocusMode.PLACEMENT
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC111C16),
                    border = BorderStroke(
                        1.dp,
                        if (blockSummary.hasPermissionGap) Color(0x66FFB74D) else GlassBorderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onBlocksClicked() }
                        .testTag("focus_setup_blocks_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (blockSummary.hasPermissionGap) Color(0xFFFFB74D) else EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Blocks • ${blockSummary.headline}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = blockSummary.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = "Configure",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldElectric
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))

                val canStart = if (isCustomSelected) {
                    (appliedCustomMinutes != null || pendingCustomMinutes != null) && validationError == null
                } else {
                    true
                }

                val currentFormatted = formatFocusDuration(effectiveDuration)
                val buttonText = if (selectedMode == FocusMode.PLACEMENT) {
                    "Place & Begin ($currentFormatted)"
                } else {
                    "Begin Focus ($currentFormatted)"
                }

                WhitePillCtaButton(
                    text = buttonText,
                    enabled = canStart,
                    showPlayOrb = true,
                    testTagName = "begin_focus_button",
                    onClick = {
                        if (isCustomSelected) {
                            val (valid, error) = validateCustomInput(customHours, customMinutes)
                            if (error != null) {
                                validationError = error
                                return@WhitePillCtaButton
                            } else if (valid != null) {
                                appliedCustomMinutes = valid
                                validationError = null
                                onApplyCustom(valid)
                            }
                        }
                        onStartClicked()
                    }
                )

                if (isCustomSelected && !canStart) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Please set a valid custom duration and tap Set Custom Time to start.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    val bgColor = when {
        selected && isDark -> PureWhiteCta
        selected -> Color(0xFF0E1611)
        else -> Color.Transparent
    }
    val contentColor = when {
        selected && isDark -> ObsidianInk
        selected -> PureWhiteCta
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DurationGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    val bgColor = when {
        selected -> EmeraldBright
        isDark -> Color(0xCC161E19)
        else -> Color(0xFFFFFFFF)
    }
    val textColor = when {
        selected -> ObsidianInk
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        selected -> EmeraldElectric
        isDark -> GlassBorderSubtle
        else -> Color(0x22145A3E)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = BadgeNumericStyle.copy(
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
        )
    }
}

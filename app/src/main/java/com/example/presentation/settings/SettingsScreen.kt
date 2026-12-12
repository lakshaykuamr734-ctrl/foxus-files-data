package com.example.presentation.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.domain.admin.OwnerAdminPolicy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.MovementSensitivity
import com.example.domain.tree.TreeCatalog
import com.example.presentation.MainViewModel
import com.example.presentation.auth.FirebaseAuthCard
import com.example.presentation.profile.AchievementsAndRewardsPreviewCard
import com.example.presentation.profile.EditProfileDialog
import com.example.presentation.profile.ProfileOverviewCard
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.CompactMetricStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.EmeraldPillSwitch
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.GroupedGlassContainer
import com.example.ui.theme.GroupedGlassRow
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.ScreenHeader
import com.example.ui.theme.isObsidianDarkTheme

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBlocksClicked: () -> Unit = {},
    onOpenTreeCollection: () -> Unit = {},
    onOpenAchievementsRewards: (initialTab: Int) -> Unit = {},
    onOpenProPaywall: () -> Unit = {},
    onOpenOwnerAdmin: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val customDisplayName by viewModel.profileDisplayName.collectAsStateWithLifecycle()
    val studyGoalNote by viewModel.profileStudyGoalNote.collectAsStateWithLifecycle()
    val avatarTreeId by viewModel.profileAvatarTreeId.collectAsStateWithLifecycle()
    val dailyGoalMinutes by viewModel.dailyGoalMinutesFlow.collectAsStateWithLifecycle()
    val progress by viewModel.forestProgress.collectAsStateWithLifecycle()
    val analytics by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val plannerStats by viewModel.plannerStats.collectAsStateWithLifecycle()
    val rewardsSummary by viewModel.rewardsSummary.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val allSessions by viewModel.allSessions.collectAsStateWithLifecycle()
    val allTrees by viewModel.allTrees.collectAsStateWithLifecycle()
    val ownedTrees by viewModel.ownedTrees
    val activeTreeId by viewModel.activeTreeId
    val isProUnlocked by viewModel.isProUnlocked.collectAsStateWithLifecycle()
    val isVerifiedOwner by viewModel.isAdminUser.collectAsStateWithLifecycle()
    val ownerBilling by viewModel.ownerBillingConfig.collectAsStateWithLifecycle()

    val isDark = isObsidianDarkTheme()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDeviceOwner = remember(context) { viewModel.lockManager.isDeviceOwner(context) }

    var showResetDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var restoreStatusMessage by remember { mutableStateOf<String?>(null) }
    var motivationalEnabled by remember {
        mutableStateOf(com.example.blocking.BlockerPrefsStore.isMotivationalNotificationsEnabled(context))
    }

    // Refresh OS capability states cleanly on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDistractionCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshDistractionCapabilities()
    }

    val lockState = uiState.lockState
    val ownedTreeItems = remember(ownedTrees) {
        TreeCatalog.ALL_TREES.filter { ownedTrees.contains(it.id) }
    }

    fun openAppNotificationSettings() {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun openDndPolicySettings() {
        try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun openAppDetailsSettings() {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    fun shareProductivityReport() {
        try {
            val report = viewModel.buildProductivityExportSummary()
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "FoXus Productivity Report")
                putExtra(Intent.EXTRA_TEXT, report)
            }
            val chooser = Intent.createChooser(sendIntent, "Export FoXus Data")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (_: Exception) {}
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("settings_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Bar Header
            item(key = "settings_header") {
                ScreenHeader(
                    title = "Profile & Settings",
                    subtitle = "Account, achievements, rewards, preferences & data.",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isDark) Color(0xCC132018) else Color.White,
                            border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x20145A3E))
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = BadgeNumericStyle.copy(fontSize = 11.5.sp),
                                color = EmeraldElectric,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                )
            }

            // 1. Unified Profile Overview Card
            item(key = "profile_overview") {
                ProfileOverviewCard(
                    authUser = authState.user,
                    customDisplayName = customDisplayName,
                    studyGoalNote = studyGoalNote,
                    avatarTreeId = avatarTreeId,
                    cloudSyncStatus = cloudSyncStatus,
                    isProUnlocked = isProUnlocked,
                    progress = progress,
                    analytics = analytics,
                    plannerStats = plannerStats,
                    rewardsSummary = rewardsSummary,
                    achievements = achievements,
                    onEditProfileClicked = { showEditProfileDialog = true },
                    onCustomizeAvatarClicked = { showEditProfileDialog = true },
                    onSyncNowClicked = { viewModel.syncCloudNow() },
                    onSignOutClicked = { viewModel.signOut() }
                )
            }

            // 2. Genuine Achievements & Tree Rewards Preview Card
            item(key = "achievements_rewards_preview") {
                AchievementsAndRewardsPreviewCard(
                    achievements = achievements,
                    rewardsSummary = rewardsSummary,
                    onOpenAchievements = { onOpenAchievementsRewards(0) },
                    onOpenRewards = { onOpenAchievementsRewards(1) }
                )
            }

            // 3. SCHEDULE & NOTIFICATIONS (strictly real OS-backed controls)
            item(key = "notifications_section") {
                SectionLabel("Schedule & Notifications")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    val exactAlarmOk = com.example.notifications.ScheduleAlarmScheduler.canScheduleExactAlarms(context)
                    GroupedGlassRow(
                        icon = Icons.Rounded.Notifications,
                        iconTint = if (lockState.areNotificationsGranted) EmeraldElectric else RedInterrupted,
                        title = "Schedule & Focus Notifications",
                        subtitle = if (lockState.areNotificationsGranted) {
                            "Enabled — schedule alarms and live timer controls appear reliably"
                        } else {
                            "Permission needed for schedule alarms & lock-screen timer status"
                        },
                        badgeText = if (lockState.areNotificationsGranted) "ON" else "ENABLE",
                        onClick = {
                            if (!lockState.areNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                openAppNotificationSettings()
                            }
                        }
                    )
                    SettingsDivider(isDark)
                    GroupedGlassRow(
                        icon = Icons.Rounded.Timer,
                        iconTint = if (exactAlarmOk) EmeraldElectric else Color(0xFFFFA726),
                        title = "Exact Schedule Alarm Permission",
                        subtitle = if (exactAlarmOk) {
                            "Allowed — study schedule alarms fire at exact scheduled times"
                        } else {
                            "Tap to allow Alarms & Reminders in system settings"
                        },
                        badgeText = if (exactAlarmOk) "READY" else "GRANT",
                        showDivider = true,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    com.example.notifications.ScheduleAlarmScheduler.buildExactAlarmSettingsIntent(context)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                    SettingsDivider(isDark)

                    GroupedGlassRow(
                        icon = Icons.Rounded.Notifications,
                        iconTint = EmeraldBright,
                        title = "Daily Motivational Study Nudges",
                        subtitle = "Inspiring anti-distraction & exam reminders every 6h",
                        badgeText = "PREVIEW",
                        onClick = {
                            if (!lockState.areNotificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                viewModel.sendMotivationalNotificationPreview()
                            }
                        },
                        trailing = {
                            EmeraldPillSwitch(
                                checked = motivationalEnabled,
                                onCheckedChange = { enabled ->
                                    motivationalEnabled = enabled
                                    viewModel.updateMotivationalNotifications(enabled)
                                }
                            )
                        }
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        title = "Priority Do Not Disturb",
                        subtitle = if (lockState.isDndPermissionGranted) {
                            "Silences non-essential alerts during active focus"
                        } else {
                            "Tap row after toggling to grant Android DND access"
                        },
                        showDivider = false,
                        onClick = {
                            if (!lockState.isDndPermissionGranted) openDndPolicySettings()
                        },
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.dndDuringFocusEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateDndDuringFocus(enabled)
                                    if (enabled && !lockState.isDndPermissionGranted) {
                                        openDndPolicySettings()
                                    }
                                }
                            )
                        }
                    )
                }
            }

            // 4. Focus Preferences & Placement Defaults
            item(key = "focus_preferences_section") {
                SectionLabel("Focus Preferences")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    // Daily Focus Goal Chips
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Daily Focus Goal",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(60, 90, 120, 180).forEach { goalMin ->
                                SettingsOptionChip(
                                    label = if (goalMin % 60 == 0) "${goalMin / 60}h" else "${goalMin}m",
                                    selected = dailyGoalMinutes == goalMin,
                                    onClick = { viewModel.updateDailyGoalMinutes(goalMin) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    SettingsDivider(isDark)

                    // Default Duration Chips
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = EmeraldElectric,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Default Focus Duration",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 25, 45, 60).forEach { minutes ->
                                SettingsOptionChip(
                                    label = "${minutes}m",
                                    selected = uiState.selectedDurationMinutes == minutes,
                                    onClick = { viewModel.updateDefaultDuration(minutes) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    SettingsDivider(isDark)

                    GroupedGlassRow(
                        icon = Icons.Rounded.Lock,
                        title = "Default to Placement Mode",
                        subtitle = "Automatically select phone stillness tracking",
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.selectedMode == com.example.domain.model.FocusMode.PLACEMENT,
                                onCheckedChange = { viewModel.updatePlacementDefault(it) }
                            )
                        }
                    )

                    // Sensitivity selector
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = Color(0xFFA5AEA8),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Movement Sensitivity",
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MovementSensitivity.values().forEach { sens ->
                                SettingsOptionChip(
                                    label = sens.displayName,
                                    selected = uiState.sensitivity == sens,
                                    onClick = { viewModel.updateSensitivity(sens) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    SettingsDivider(isDark)

                    GroupedGlassRow(
                        icon = Icons.Rounded.Refresh,
                        title = "Auto-Resume on Restored",
                        subtitle = "Resume automatically when phone returns to position",
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.autoResume,
                                onCheckedChange = { viewModel.updateAutoResume(it) }
                            )
                        }
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.LightMode,
                        title = "Keep Screen Awake",
                        subtitle = "Prevent sleep during active timer sessions",
                        showDivider = false,
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.keepScreenAwakeEnabled,
                                onCheckedChange = { viewModel.updateKeepScreenAwake(it) }
                            )
                        }
                    )
                }
            }

            // 5. Sound & Haptics (backed directly by SoundFeedbackManager & OrientationSensor/Vibration)
            item(key = "sound_haptics_section") {
                SectionLabel("Sound & Haptics")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    GroupedGlassRow(
                        icon = Icons.Rounded.Vibration,
                        title = "Haptic Vibration",
                        subtitle = "Tactile pulse on lock, move, and restore",
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.vibrationEnabled,
                                onCheckedChange = { viewModel.updateVibration(it) }
                            )
                        }
                    )
                    GroupedGlassRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Movement Alert Chime",
                        subtitle = "Audio cue if phone moves during focus",
                        badgeText = "TEST",
                        onClick = { viewModel.soundManager.playWarningChime(true) },
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.warningSoundEnabled,
                                onCheckedChange = { viewModel.updateWarningSound(it) }
                            )
                        }
                    )
                    GroupedGlassRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Completion Chime",
                        subtitle = "Harmonious E-major chime when session completes",
                        badgeText = "TEST",
                        onClick = { viewModel.soundManager.playCompletionChime(true) },
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.completionSoundEnabled,
                                onCheckedChange = { viewModel.updateCompletionSound(it) }
                            )
                        }
                    )
                    GroupedGlassRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Ambient Forest Breeze",
                        subtitle = "Soft synthesized breeze during active sessions",
                        showDivider = false,
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.ambientSoundEnabled,
                                onCheckedChange = { viewModel.updateAmbientSound(it) }
                            )
                        }
                    )
                }
            }

            // 6. Appearance & Experience
            item(key = "appearance_section") {
                SectionLabel("Appearance & Visuals")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    // Permanent OLED Pitch-Black Night Theme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = EmeraldElectric,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "OLED Night Theme",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Permanent pitch-black glass interface",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldBright.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "PERMANENT",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    SettingsDivider(isDark)

                    // Active Owned Tree Species selector (synced directly with activeTreeId)
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Park,
                                    contentDescription = null,
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Active Tree Species",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Collection (${ownedTreeItems.size}/${TreeCatalog.ALL_TREES.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldElectric,
                                modifier = Modifier.clickable { onOpenTreeCollection() }
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ownedTreeItems.forEach { item ->
                                SettingsOptionChip(
                                    label = item.speciesBaseName,
                                    selected = activeTreeId == item.id,
                                    onClick = { viewModel.selectActiveTree(item.id) }
                                )
                            }
                        }
                    }

                    SettingsDivider(isDark)

                    GroupedGlassRow(
                        icon = Icons.Rounded.Tune,
                        title = "Reduced Motion",
                        subtitle = "Minimizes canvas animation for extra responsiveness & battery",
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.reducedMotion,
                                onCheckedChange = { viewModel.updateReducedMotion(it) }
                            )
                        }
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.Movie,
                        iconTint = EmeraldElectric,
                        title = "Replay Welcome & Blocking Setup",
                        subtitle = "Launch intro, Google sign-in & blocker permissions",
                        onClick = { viewModel.restartOnboardingAndIntro() },
                        modifier = Modifier.testTag("replay_cinematic_intro_button")
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.History,
                        iconTint = EmeraldBright,
                        title = "Focus Session History",
                        subtitle = "Inspect completed & interrupted study sessions",
                        showDivider = false,
                        onClick = onOpenHistory
                    )
                }
            }

            // 7. Strict Lock & Diagnostics
            item(key = "strict_lock_section") {
                SectionLabel("Strict Lock & Diagnostics")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    GroupedGlassRow(
                        icon = Icons.Rounded.Shield,
                        iconTint = EmeraldBright,
                        title = "Blocks & Distraction Controls",
                        subtitle = "App Limits, 24/7 Adult Shield, YouTube Study Mode & Strict Lock",
                        onClick = onBlocksClicked,
                        modifier = Modifier.testTag("settings_blocks_button")
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.Security,
                        title = "Engage Lock Task Mode",
                        subtitle = "Pins FoXus to screen during active focus",
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.strictLockEnabled,
                                onCheckedChange = { viewModel.updateStrictLock(it) }
                            )
                        }
                    )

                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDeviceOwner) EmeraldElectric.copy(alpha = 0.16f) else Color(0x1EFFFFFF)
                        ) {
                            Text(
                                text = if (isDeviceOwner) "Managed Focus Device"
                                else "Standard Focus Protection",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDeviceOwner) EmeraldElectric else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 8. Account Sign-In, Cloud Sync & FoXus Subscription
            item(key = "account_auth_section") {
                SectionLabel("Account & Cloud Sync")
                Spacer(modifier = Modifier.height(8.dp))
                FirebaseAuthCard(viewModel = viewModel)
                Spacer(modifier = Modifier.height(14.dp))
                SectionLabel("Subscription")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    GroupedGlassRow(
                        icon = Icons.Rounded.WorkspacePremium,
                        iconTint = Color(0xFFFBBF24),
                        title = if (isProUnlocked) "FoXus PRO Active" else "Upgrade to FoXus PRO",
                        subtitle = if (isProUnlocked) {
                            "Strict Focus Lock, Unlimited App Limits, Pomodoro & Ekuu Coach unlocked"
                        } else {
                            if (ownerBilling.promoEnabled) {
                                "Unlock all PRO tools (${ownerBilling.promoDiscountPercent}% off · ₹${ownerBilling.yearlyPriceInr}/yr)"
                            } else {
                                "Unlock Strict Mode, Pomodoro & Unlimited Study Shields (₹${ownerBilling.yearlyPriceInr}/yr)"
                            }
                        },
                        badgeText = when {
                            isProUnlocked -> "PRO"
                            ownerBilling.promoEnabled -> "${ownerBilling.promoDiscountPercent}% OFF"
                            else -> "UPGRADE"
                        },
                        showDivider = true,
                        onClick = onOpenProPaywall,
                        modifier = Modifier.testTag("foxus_pro_entry_row")
                    )
                    SettingsDivider(isDark)
                    GroupedGlassRow(
                        icon = Icons.Rounded.Refresh,
                        iconTint = EmeraldElectric,
                        title = "Restore Purchases",
                        subtitle = restoreStatusMessage ?: "Check Google Play & account entitlements for existing PRO access",
                        badgeText = "RESTORE",
                        showDivider = false,
                        onClick = {
                            restoreStatusMessage = "Checking Google Play purchases..."
                            viewModel.restorePlayPurchases { _, msg ->
                                restoreStatusMessage = msg
                            }
                        }
                    )
                }
            }

            // 9. Privacy & Permissions
            item(key = "privacy_section") {
                SectionLabel("Privacy & Permissions")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = EmeraldElectric,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "100% On-Device Sensor Processing",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldElectric
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Camera and motion sensors run strictly on your device to verify placement stillness. Zero camera frames, photos, or sensor logs are uploaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Camera: ${if (lockState.isCameraGranted) "Granted" else "Not granted"} · Notif: ${if (lockState.areNotificationsGranted) "On" else "Off"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { openAppDetailsSettings() },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Permissions", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }

            // 10. Data Storage, Real Export & Reset
            item(key = "data_management_section") {
                SectionLabel("Data & Backup")
                Spacer(modifier = Modifier.height(8.dp))
                GroupedGlassContainer {
                    GroupedGlassRow(
                        icon = Icons.Rounded.Storage,
                        title = "Local Data Inventory",
                        subtitle = "${allSessions.size} sessions · ${allTrees.size} planted trees · ${plannerStats.totalTasks} study tasks · ${ownedTrees.size} unlocked species"
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.Share,
                        iconTint = EmeraldElectric,
                        title = "Export Productivity Report",
                        subtitle = "Share or save your real focus history, stats & tasks",
                        onClick = { shareProductivityReport() },
                        modifier = Modifier.testTag("export_productivity_report_button")
                    )

                    GroupedGlassRow(
                        icon = Icons.Rounded.DeleteForever,
                        iconTint = RedInterrupted,
                        title = "Clear Forest, History & Achievements",
                        titleColor = RedInterrupted,
                        subtitle = "Permanently reset planted trees, history & unlocked milestones",
                        showDivider = false,
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("clear_user_data_button")
                    )
                }
            }

            // 11. Creator & App Information (with official FoXus logo & owner credit)
            item(key = "app_info_section") {
                SectionLabel("Creator & App Information")
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassCard(
                    highlighted = true,
                    cornerRadius = 22.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_owner_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.example.presentation.profile.ProfileAvatarView(
                                displayInitial = "L",
                                avatarTreeId = com.example.domain.profile.CartoonAvatarCatalog.encode("cool_shades", "sunny_yellow"),
                                size = 48.dp,
                                isSignedIn = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Made by Lakshay Kumar",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Owner, Creator & Lead Developer · FoXus",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldBright
                                )
                            }
                            if (isVerifiedOwner) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldBright,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenOwnerAdmin() }
                                        .testTag("owner_admin_console_entry")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = "Admin Console",
                                            tint = ObsidianInk,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Admin Console",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = ObsidianInk
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = GlassDivider, thickness = 0.6.dp)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF04140B),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.4f)),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.foxus_logo_full),
                                    contentDescription = "FoXus Brand Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "FoXus — Focus · Study · Grow",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldElectric
                                )
                            }
                        }
                        Text(
                            text = "FoXus v${BuildConfig.VERSION_NAME} · Privacy-First Student Productivity",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val remoteUpdate by viewModel.appUpdateConfig.collectAsStateWithLifecycle()
                        val updateReady = remoteUpdate.latestVersionCode > BuildConfig.VERSION_CODE
                        GroupedGlassRow(
                            icon = Icons.Rounded.Refresh,
                            iconTint = if (updateReady) Color(0xFFFBBF24) else EmeraldBright,
                            title = "Check for App Updates",
                            subtitle = if (updateReady) {
                                "Update available: v${remoteUpdate.latestVersionName} (${remoteUpdate.latestVersionCode})"
                            } else {
                                "Running latest build v${BuildConfig.VERSION_NAME}"
                            },
                            badgeText = if (updateReady) "UPDATE" else "CHECK",
                            showDivider = false,
                            onClick = { viewModel.resetAppUpdateDismissal() }
                        )
                    }
                }
            }
        }
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            initialName = customDisplayName.ifBlank { authState.user?.displayName.orEmpty() },
            initialStudyNote = studyGoalNote,
            initialAvatarTreeId = avatarTreeId,
            photoUrl = authState.user?.photoUrl,
            avatarSeed = authState.user?.uid ?: customDisplayName,
            ownedTreeIds = ownedTrees,
            onSave = { name, note, treeAvatar ->
                viewModel.saveProfileDetails(name, note, treeAvatar)
            },
            onDismiss = { showEditProfileDialog = false }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Reset forest & history?", fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently remove all your grown trees, focus statistics, achievements, and session records.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        viewModel.clearAllUserData()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RedInterrupted)
                ) {
                    Text("Reset Everything", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showResetDialog = false },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(26.dp)
        )
    }
}

@Composable
private fun SettingsDivider(isDark: Boolean) {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 18.dp),
        thickness = 0.6.dp,
        color = if (isDark) GlassDivider else Color(0x14000000)
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingsOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            selected -> EmeraldBright
            isDark -> Color(0xCC1A221D)
            else -> Color(0xFFEAF2ED)
        },
        border = BorderStroke(
            1.dp,
            if (selected) EmeraldElectric else if (isDark) GlassBorderSubtle else Color(0x1E145A3E)
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

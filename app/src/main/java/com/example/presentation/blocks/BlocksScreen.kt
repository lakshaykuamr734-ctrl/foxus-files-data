package com.example.presentation.blocks

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.blocking.BlockerPrefsStore
import com.example.blocking.InstalledAppItem
import com.example.domain.blocking.BlockerConfig
import com.example.domain.blocking.BrowserBlockMode
import com.example.domain.blocking.YouTubeBlockMode
import com.example.lock.FocusDeviceAdminReceiver
import com.example.presentation.MainViewModel
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppBrandIcon
import com.example.ui.theme.DashedGlassCard
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.EmeraldPillSwitch
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassDivider
import com.example.ui.theme.GoldPro
import com.example.ui.theme.GroupedGlassContainer
import com.example.ui.theme.GroupedGlassRow
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.RedInterrupted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun BlocksScreen(
    viewModel: MainViewModel,
    onOpenProPaywall: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val runtimeSnapshot by BlockerPrefsStore.runtimeFlow.collectAsStateWithLifecycle()
    val isProUnlocked = viewModel.isProUnlocked.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var showAppPickerModal by remember { mutableStateOf(false) }
    var showYouTubeChannelsDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var isDeviceAdminActive by remember { mutableStateOf(checkDeviceAdmin(context)) }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDeviceAdminActive = checkDeviceAdmin(context)
        if (!isDeviceAdminActive) {
            Toast.makeText(
                context,
                "Please tap Activate on the Device Admin prompt to lock uninstalls.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        BlockerPrefsStore.refreshRuntime(context)
        installedApps = withContext(Dispatchers.IO) {
            BlockerPrefsStore.getLaunchableInstalledApps(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDistractionCapabilities()
                BlockerPrefsStore.refreshRuntime(context)
                isDeviceAdminActive = checkDeviceAdmin(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cfg = runtimeSnapshot.config
    val blockedAppsList = remember(installedApps, cfg.blockedAppPackages) {
        cfg.blockedAppPackages.map { pkg ->
            installedApps.firstOrNull { it.packageName == pkg }
                ?: InstalledAppItem(pkg, friendlyPkgLabel(pkg))
        }
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("blocks_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 128.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Header (`Blocks` + `Help` + `PRO`) matching reference
            item(key = "blocks_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Blocks",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isProUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = GoldPro,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenProPaywall() }
                                    .testTag("blocks_pro_pill")
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = ObsidianInk,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xCC181D1A),
                            border = BorderStroke(1.dp, GlassBorderSubtle),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showHelpDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Help", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            // 2. Real-time Blocker Readiness & Telemetry Card
            item(key = "blocker_readiness") {
                val allCoreReady = runtimeSnapshot.isAccessibilityGranted && runtimeSnapshot.isOverlayGranted
                LiquidGlassCard(
                    highlighted = allCoreReady,
                    accentBorderColor = if (!allCoreReady) AmberWarning else null,
                    cornerRadius = 22.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (allCoreReady) Icons.Rounded.Shield else Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = if (allCoreReady) EmeraldBright else AmberWarning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (allCoreReady) "Real-Time Blocker Active" else "Enable Permissions to Enforce Blocks",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Text(
                            text = "Blocked so far: ${runtimeSnapshot.blockedAttemptsTotal} distractions · ${runtimeSnapshot.adultBlockedTotal} adult · ${runtimeSnapshot.shortsBlockedTotal} Shorts/Reels",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PermChip(
                                label = if (runtimeSnapshot.isAccessibilityGranted) "Accessibility ON" else "Enable Accessibility",
                                granted = runtimeSnapshot.isAccessibilityGranted,
                                onClick = { openSafeSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
                            )
                            PermChip(
                                label = if (runtimeSnapshot.isOverlayGranted) "Overlay ON" else "Enable Overlay",
                                granted = runtimeSnapshot.isOverlayGranted,
                                onClick = {
                                    openSafeIntent(
                                        context,
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    )
                                }
                            )
                            PermChip(
                                label = if (runtimeSnapshot.isUsageStatsGranted) "Usage ON" else "Enable Usage",
                                granted = runtimeSnapshot.isUsageStatsGranted,
                                onClick = { openSafeSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS) }
                            )
                        }
                    }
                }
            }

            // 3. STRICT 24/7 Adult & Porn Content Blocker
            item(key = "adult_blocker_section") {
                LiquidGlassCard(
                    highlighted = cfg.adultContentBlockerEnabled,
                    accentBorderColor = if (cfg.adultContentBlockerEnabled) RedInterrupted.copy(alpha = 0.6f) else null,
                    cornerRadius = 22.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("adult_blocker_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(RedInterrupted.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Security, contentDescription = null, tint = RedInterrupted, modifier = Modifier.size(20.dp))
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Adult & Porn Blocker (Strict 24/7)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Blocks 18+ sites, explicit search & Incognito triggers",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            EmeraldPillSwitch(
                                checked = cfg.adultContentBlockerEnabled,
                                onCheckedChange = { enabled ->
                                    BlockerPrefsStore.updateConfig(context) { it.copy(adultContentBlockerEnabled = enabled) }
                                }
                            )
                        }
                    }
                }
            }

            // 4. App Limits & Focus Blocked Apps (`+ Add App` matching Screenshot 121957)
            item(key = "app_limits_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Blocked Apps During Focus (${blockedAppsList.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAppPickerModal = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("add_blocked_app_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add App",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldBright
                        )
                    }
                }
            }

            items(blockedAppsList.take(8), key = { "blk_${it.packageName}" }) { app ->
                DashedGlassCard(
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AppBrandIcon(
                                packageName = app.packageName,
                                fallbackLabel = app.label,
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Blocked cleanly during focus sessions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0x1EFFFFFF),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    BlockerPrefsStore.updateConfig(context) { cur ->
                                        cur.copy(blockedAppPackages = cur.blockedAppPackages - app.packageName)
                                    }
                                }
                        ) {
                            Text(
                                text = "Remove",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = RedInterrupted,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // 5. Special Apps: YouTube Study Mode & Browser Safe Mode
            item(key = "youtube_study_card") {
                LiquidGlassCard(
                    highlighted = cfg.youtubeMode == YouTubeBlockMode.STUDY_MODE,
                    cornerRadius = 20.dp,
                    onClick = { showAppPickerModal = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AppBrandIcon(
                                packageName = BlockerConfig.PKG_YOUTUBE,
                                fallbackLabel = "YouTube",
                                size = 34.dp,
                                preferBrandedVector = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "YouTube Focus Policy",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when (cfg.youtubeMode) {
                                        YouTubeBlockMode.STUDY_MODE -> "Study Mode · Watch only study lectures (${cfg.allowedStudyChannels.size} channels)"
                                        YouTubeBlockMode.BLOCK_ALL -> "Blocked completely during focus"
                                        YouTubeBlockMode.ALLOW_ALL -> "Allowed (Shorts filtered separately)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldBright
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // 6. Block Shorts & Reels Section (`Screenshot 121957`)
            item(key = "block_shorts_section") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Block Shorts & Reels",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(shape = RoundedCornerShape(8.dp), color = GoldPro) {
                        Text(
                            text = if (isProUnlocked) "ACTIVE" else "PRO",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, fontSize = 10.sp),
                            color = ObsidianInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                GroupedGlassContainer {
                    ShortsToggleRow("YouTube Shorts", BlockerConfig.PKG_YOUTUBE, cfg.blockYouTubeShorts) { on ->
                        BlockerPrefsStore.updateConfig(context) { it.copy(blockYouTubeShorts = on) }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.6.dp, color = GlassDivider)
                    ShortsToggleRow("IG Reels", BlockerConfig.PKG_INSTAGRAM, cfg.blockInstagramReels) { on ->
                        BlockerPrefsStore.updateConfig(context) { it.copy(blockInstagramReels = on) }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.6.dp, color = GlassDivider)
                    ShortsToggleRow("Snapchat Spotlight", BlockerConfig.PKG_SNAPCHAT, cfg.blockSnapchatSpotlight) { on ->
                        BlockerPrefsStore.updateConfig(context) { it.copy(blockSnapchatSpotlight = on) }
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.6.dp, color = GlassDivider)
                    ShortsToggleRow("Facebook Reels", BlockerConfig.PKG_FACEBOOK, cfg.blockFacebookReels) { on ->
                        BlockerPrefsStore.updateConfig(context) { it.copy(blockFacebookReels = on) }
                    }
                }
            }

            // 7. Strict Mode & Uninstall Protection (Device Admin)
            item(key = "strict_admin_section") {
                GroupedGlassContainer {
                    GroupedGlassRow(
                        icon = Icons.Rounded.Lock,
                        iconTint = EmeraldBright,
                        title = "Strict Session Lock (No Early Quit)",
                        subtitle = "Disables ending sessions early & blocks Uninstall/Settings during focus",
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.strictLockEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateStrictLock(enabled)
                                    BlockerPrefsStore.updateConfig(context) { it.copy(isStrictMode = enabled) }
                                }
                            )
                        }
                    )
                    GroupedGlassRow(
                        icon = Icons.Rounded.Security,
                        iconTint = if (isDeviceAdminActive) EmeraldBright else AmberWarning,
                        title = "Uninstall Protection (Device Admin)",
                        subtitle = if (isDeviceAdminActive) "Active · Prevents deleting FoXus during sessions" else "Tap to activate Android Device Admin uninstall protection",
                        badgeText = if (isDeviceAdminActive) "ACTIVE" else "SETUP",
                        onClick = {
                            val adminComp = ComponentName(context, FocusDeviceAdminReceiver::class.java)
                            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp)
                                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Prevents uninstalling FoXus mid-session.")
                            }
                            try {
                                // Launch via ActivityResult without FLAG_ACTIVITY_NEW_TASK so DeviceAdminAdd activates cleanly
                                deviceAdminLauncher.launch(intent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Opening Security settings — open Device Admin Apps and enable FoXus.",
                                    Toast.LENGTH_LONG
                                ).show()
                                openSafeSettings(context, Settings.ACTION_SECURITY_SETTINGS)
                            }
                        }
                    )
                    GroupedGlassRow(
                        icon = Icons.Rounded.DoNotDisturbOn,
                        iconTint = if (uiState.lockState.isDndPermissionGranted) EmeraldElectric else AmberWarning,
                        title = "Priority Do Not Disturb",
                        subtitle = if (uiState.lockState.isDndPermissionGranted) "Silences notification popups while keeping alarms" else "Tap to grant DND Policy access",
                        showDivider = false,
                        onClick = {
                            if (!uiState.lockState.isDndPermissionGranted) {
                                openSafeSettings(context, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            } else {
                                viewModel.updateDndDuringFocus(!uiState.dndDuringFocusEnabled)
                            }
                        },
                        trailing = {
                            EmeraldPillSwitch(
                                checked = uiState.dndDuringFocusEnabled,
                                onCheckedChange = { viewModel.updateDndDuringFocus(it) }
                            )
                        }
                    )
                }
            }
        }
    }

    if (showAppPickerModal) {
        SelectAppsToBlockDialog(
            installedApps = installedApps,
            config = cfg,
            onDismiss = { showAppPickerModal = false },
            onToggleAppPackage = { pkg ->
                BlockerPrefsStore.updateConfig(context) { cur ->
                    val nextSet = if (pkg in cur.blockedAppPackages) cur.blockedAppPackages - pkg else cur.blockedAppPackages + pkg
                    cur.copy(blockedAppPackages = nextSet)
                }
            },
            onSetYouTubeMode = { mode ->
                BlockerPrefsStore.updateConfig(context) { it.copy(youtubeMode = mode) }
            },
            onSetBrowserMode = { mode ->
                BlockerPrefsStore.updateConfig(context) { it.copy(browserMode = mode) }
            },
            onOpenStudyChannels = {
                showAppPickerModal = false
                showYouTubeChannelsDialog = true
            }
        )
    }

    if (showYouTubeChannelsDialog) {
        YouTubeStudyChannelsDialog(
            config = cfg,
            onToggleStrictWhitelist = { strict ->
                BlockerPrefsStore.updateConfig(context) { it.copy(strictWhitelistOnly = strict) }
            },
            onAddAllowedChannel = { channel ->
                val clean = channel.trim().lowercase()
                if (clean.isNotBlank()) {
                    BlockerPrefsStore.updateConfig(context) { it.copy(allowedStudyChannels = it.allowedStudyChannels + clean) }
                }
            },
            onRemoveAllowedChannel = { channel ->
                BlockerPrefsStore.updateConfig(context) { it.copy(allowedStudyChannels = it.allowedStudyChannels - channel) }
            },
            onAddBlockedChannel = { channel ->
                val clean = channel.trim().lowercase()
                if (clean.isNotBlank()) {
                    BlockerPrefsStore.updateConfig(context) { it.copy(blockedYouTubeChannels = it.blockedYouTubeChannels + clean) }
                }
            },
            onDismiss = { showYouTubeChannelsDialog = false }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("How FoXus Blocks Work", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• Enable Accessibility Shield so FoXus can block YouTube Shorts, IG Reels, distracting YouTube channels, and 18+ adult sites cleanly.")
                    Text("• Enable Overlay Permission so the 'Stay in Focus' shield displays immediately.")
                    Text("• Enable Device Admin so FoXus cannot be deleted mid-session when Strict Mode is ON.")
                }
            },
            confirmButton = {
                Button(onClick = { showHelpDialog = false }) { Text("Got it") }
            },
            shape = RoundedCornerShape(22.dp)
        )
    }
}

@Composable
private fun ShortsToggleRow(
    title: String,
    packageName: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppBrandIcon(
                packageName = packageName,
                fallbackLabel = title,
                size = 26.dp,
                preferBrandedVector = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        EmeraldPillSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermChip(
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (granted) EmeraldBright.copy(alpha = 0.16f) else AmberWarning.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, if (granted) EmeraldBright.copy(alpha = 0.45f) else AmberWarning),
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (granted) EmeraldBright else AmberWarning,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (granted) EmeraldBright else AmberWarning
            )
        }
    }
}

@Composable
private fun SelectAppsToBlockDialog(
    installedApps: List<InstalledAppItem>,
    config: BlockerConfig,
    onDismiss: () -> Unit,
    onToggleAppPackage: (String) -> Unit,
    onSetYouTubeMode: (YouTubeBlockMode) -> Unit,
    onSetBrowserMode: (BrowserBlockMode) -> Unit,
    onOpenStudyChannels: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredApps = remember(installedApps, searchQuery) {
        installedApps.filter {
            it.packageName != BlockerConfig.PKG_YOUTUBE &&
                it.packageName !in BlockerConfig.BROWSER_PACKAGES &&
                (searchQuery.isBlank() || it.label.contains(searchQuery, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Select Apps to block during focus",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(470.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "app_search") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search apps") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Selected apps removable chip strip matching Screenshot 122043
                if (config.blockedAppPackages.isNotEmpty()) {
                    item(key = "selected_chips") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            config.blockedAppPackages.forEach { pkg ->
                                val label = installedApps.firstOrNull { it.packageName == pkg }?.label ?: friendlyPkgLabel(pkg)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = EmeraldBright.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onToggleAppPackage(pkg) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AppBrandIcon(packageName = pkg, fallbackLabel = label, size = 18.dp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = EmeraldBright)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = EmeraldBright, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Special Apps: YouTube (Block completely | Allow | Study Mode)
                item(key = "special_apps_header") {
                    Text("Special Apps", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }

                item(key = "youtube_special_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0x18FFFFFF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppBrandIcon(
                                    packageName = BlockerConfig.PKG_YOUTUBE,
                                    fallbackLabel = "YouTube",
                                    size = 24.dp,
                                    preferBrandedVector = true
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("YouTube", fontWeight = FontWeight.Bold)
                            }
                            ModeRadioRow("Block completely", config.youtubeMode == YouTubeBlockMode.BLOCK_ALL) {
                                onSetYouTubeMode(YouTubeBlockMode.BLOCK_ALL)
                            }
                            ModeRadioRow("Allow completely", config.youtubeMode == YouTubeBlockMode.ALLOW_ALL) {
                                onSetYouTubeMode(YouTubeBlockMode.ALLOW_ALL)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetYouTubeMode(YouTubeBlockMode.STUDY_MODE) },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Study Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Surface(shape = RoundedCornerShape(6.dp), color = GoldPro) {
                                            Text("PRO", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = ObsidianInk, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                        }
                                    }
                                    Text(
                                        text = "Watch only study channels >",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldBright,
                                        modifier = Modifier.clickable { onOpenStudyChannels() }
                                    )
                                }
                                RadioButton(
                                    selected = config.youtubeMode == YouTubeBlockMode.STUDY_MODE,
                                    onClick = { onSetYouTubeMode(YouTubeBlockMode.STUDY_MODE) },
                                    colors = RadioButtonDefaults.colors(selectedColor = EmeraldBright)
                                )
                            }
                        }
                    }
                }

                // Special Apps: Browser Apps
                item(key = "browser_special_card") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0x18FFFFFF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppBrandIcon(
                                    packageName = "com.android.chrome",
                                    fallbackLabel = "Browser",
                                    size = 24.dp,
                                    preferBrandedVector = true
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Browser apps", fontWeight = FontWeight.Bold)
                            }
                            ModeRadioRow("Safe Study Filter (Blocks 18+ sites)", config.browserMode == BrowserBlockMode.SAFE_FILTER_ONLY) {
                                onSetBrowserMode(BrowserBlockMode.SAFE_FILTER_ONLY)
                            }
                            ModeRadioRow("Block completely during focus", config.browserMode == BrowserBlockMode.BLOCK_ALL) {
                                onSetBrowserMode(BrowserBlockMode.BLOCK_ALL)
                            }
                            ModeRadioRow("Allow completely", config.browserMode == BrowserBlockMode.ALLOW_ALL) {
                                onSetBrowserMode(BrowserBlockMode.ALLOW_ALL)
                            }
                        }
                    }
                }

                // All Installed User Apps (smooth lazy list with real Android app icons)
                item(key = "installed_apps_header") {
                    Text("Installed Apps (${filteredApps.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                items(filteredApps, key = { "pick_${it.packageName}" }) { app ->
                    val isSelected = app.packageName in config.blockedAppPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleAppPackage(app.packageName) }
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AppBrandIcon(
                                packageName = app.packageName,
                                fallbackLabel = app.label,
                                size = 32.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        RadioButton(
                            selected = isSelected,
                            onClick = { onToggleAppPackage(app.packageName) },
                            colors = RadioButtonDefaults.colors(selectedColor = EmeraldBright)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Continue", fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
private fun ModeRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = EmeraldBright)
        )
    }
}

@Composable
private fun YouTubeStudyChannelsDialog(
    config: BlockerConfig,
    onToggleStrictWhitelist: (Boolean) -> Unit,
    onAddAllowedChannel: (String) -> Unit,
    onRemoveAllowedChannel: (String) -> Unit,
    onAddBlockedChannel: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var allowedInput by remember { mutableStateOf("") }
    var blockedInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("YouTube Study Channels", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Strict Study Channels Only", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text("Allow ONLY your whitelisted study teachers during focus", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    EmeraldPillSwitch(checked = config.strictWhitelistOnly, onCheckedChange = onToggleStrictWhitelist)
                }

                HorizontalDivider(color = GlassDivider)

                Text("Allowed Study Channels (${config.allowedStudyChannels.size})", fontWeight = FontWeight.Bold, color = EmeraldBright)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = allowedInput,
                        onValueChange = { allowedInput = it },
                        placeholder = { Text("e.g. Physics Wallah") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddAllowedChannel(allowedInput)
                            allowedInput = ""
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Add") }
                }

                config.allowedStudyChannels.sorted().take(12).forEach { ch ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✓ $ch", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onRemoveAllowedChannel(ch) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = RedInterrupted, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                HorizontalDivider(color = GlassDivider)

                Text("Blocked Distracting Channels", fontWeight = FontWeight.Bold, color = AmberWarning)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = blockedInput,
                        onValueChange = { blockedInput = it },
                        placeholder = { Text("Channel or keyword") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            onAddBlockedChannel(blockedInput)
                            blockedInput = ""
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Block") }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold) }
        },
        shape = RoundedCornerShape(22.dp)
    )
}

private fun friendlyPkgLabel(pkg: String): String {
    return when (pkg) {
        BlockerConfig.PKG_INSTAGRAM -> "Instagram"
        BlockerConfig.PKG_SNAPCHAT -> "Snapchat"
        BlockerConfig.PKG_FACEBOOK -> "Facebook"
        BlockerConfig.PKG_REDDIT -> "Reddit"
        BlockerConfig.PKG_TIKTOK -> "TikTok"
        BlockerConfig.PKG_TWITTER -> "X"
        BlockerConfig.PKG_YOUTUBE -> "YouTube"
        else -> pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
    }
}

private fun checkDeviceAdmin(context: Context): Boolean {
    return runCatching {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val comp = ComponentName(context, FocusDeviceAdminReceiver::class.java)
        dpm?.isAdminActive(comp) == true || dpm?.isDeviceOwnerApp(context.packageName) == true
    }.getOrDefault(false)
}

private fun openSafeSettings(context: Context, action: String) {
    openSafeIntent(context, Intent(action))
}

private fun openSafeIntent(context: Context, intent: Intent) {
    try {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}

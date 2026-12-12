package com.example.presentation.forest

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import com.example.presentation.tree.TreeArtworkCanvas
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Tree
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.MainViewModel
import com.example.presentation.tree.TreeSpeciesThumbnail
import com.example.ui.theme.AmberBannerBg
import com.example.ui.theme.AmberBannerBorder
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.CardMetricStyle
import com.example.ui.theme.DotMatrixTechnicalLabelStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.WhitePillCtaButton
import com.example.ui.theme.FocusGoalRing
import com.example.ui.theme.isObsidianDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ForestHomeScreen(
    viewModel: MainViewModel,
    isCanvasActive: Boolean = true,
    onStartFocusClicked: () -> Unit,
    onTreesCatalogClicked: () -> Unit = {},
    onAiCoachClicked: () -> Unit = {},
    onSanctuaryClicked: () -> Unit = {},
    onBlocksClicked: () -> Unit = {},
    onProfileClicked: () -> Unit = {},
    onOpenProPaywall: () -> Unit = {},
    onOpenScheduleTab: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val progress by viewModel.forestProgress.collectAsStateWithLifecycle()
    val allTrees by viewModel.allTrees.collectAsStateWithLifecycle()
    val todayStats by viewModel.todayStats.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotionFlow.collectAsStateWithLifecycle()
    val dailyGoalMinutes by viewModel.dailyGoalMinutesFlow.collectAsStateWithLifecycle()
    val lockState by viewModel.lockManager.lockState.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedModeFlow.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val customDisplayName by viewModel.profileDisplayName.collectAsStateWithLifecycle()
    val avatarTreeId by viewModel.profileAvatarTreeId.collectAsStateWithLifecycle()
    val ownedTrees by viewModel.ownedTrees
    val isDark = isObsidianDarkTheme()

    val isNightMode = isDark

    val totalTreesCount = maxOf(allTrees.size, progress.treeCount)
    val todayMinutes = todayStats?.focusedMinutes ?: 0
    var selectedTreeForDetails by remember { mutableStateOf<Tree?>(null) }
    var forestFilterActiveOnly by remember { mutableStateOf(false) }
    var forestPage by remember { mutableStateOf(0) }
    val allSessions by viewModel.allSessions.collectAsStateWithLifecycle()
    val focusJourney by viewModel.focusJourney.collectAsStateWithLifecycle()
    val activeSpeciesGrowth by viewModel.activeSpeciesGrowth.collectAsStateWithLifecycle()
    val isProUnlocked by viewModel.isProUnlocked.collectAsStateWithLifecycle()
    val ownerBilling by viewModel.ownerBillingConfig.collectAsStateWithLifecycle()
    val studySchedules by viewModel.studySchedules.collectAsStateWithLifecycle()
    val soundMix by viewModel.soundManager.sanctuaryMix.collectAsStateWithLifecycle()
    val activeTreeId by viewModel.activeTreeId
    val activeCatalogTree = remember(activeTreeId) { TreeCatalog.findById(activeTreeId) }
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(ownerBilling.promoEnabled, ownerBilling.promoEndsAtEpochMs) {
        while (ownerBilling.promoEnabled && ownerBilling.promoEndsAtEpochMs > System.currentTimeMillis()) {
            nowMs = System.currentTimeMillis()
            kotlinx.coroutines.delay(1000L)
        }
    }
    val nextUpcomingSchedule = remember(studySchedules, nowMs) {
        studySchedules
            .filter { it.isEnabled }
            .mapNotNull { sc ->
                com.example.notifications.ScheduleAlarmScheduler.computeNextTriggerMillis(sc, nowMs)
                    ?.let { sc to it }
            }
            .minByOrNull { it.second }
            ?.first
    }

    val userInitial = remember(customDisplayName, authState.user) {
        val raw = customDisplayName.takeIf { it.isNotBlank() }
            ?: authState.user?.displayName?.takeIf { it.isNotBlank() }
            ?: authState.user?.email?.takeIf { it.isNotBlank() }
            ?: "F"
        raw.first().uppercaseChar().toString()
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("forest_home_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Dashboard Status Bar (Avatar + Dark Glass Streak Pill + Cloud Sync + Level Emblem)
            item(key = "forest_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Circular User Avatar (opens unified Profile & Settings)
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clickable { onProfileClicked() }
                                .testTag("forest_auth_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            com.example.presentation.profile.ProfileAvatarView(
                                displayInitial = userInitial,
                                photoUrl = authState.user?.photoUrl,
                                avatarTreeId = avatarTreeId,
                                avatarSeed = authState.user?.uid ?: userInitial,
                                size = 44.dp,
                                isSignedIn = authState.user != null
                            )
                            // Genuine Cloud Sync status indicator dot
                            if (authState.user != null) {
                                val dotColor = when (cloudSyncStatus) {
                                    is com.example.data.sync.CloudSyncStatus.Synced -> EmeraldBright
                                    is com.example.data.sync.CloudSyncStatus.Syncing -> EmeraldElectric
                                    is com.example.data.sync.CloudSyncStatus.OfflinePending -> AmberWarning
                                    is com.example.data.sync.CloudSyncStatus.SyncError -> RedInterrupted
                                    com.example.data.sync.CloudSyncStatus.LocalOnly -> Color(0xFF849189)
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .border(1.5.dp, ObsidianSurface, CircleShape)
                                )
                            }
                        }

                        // Dark Glass Streak Pill (clean Inter tabular counter)
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (isDark) Color(0xCC18201B) else Color(0xF0FFFFFF),
                            border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x1F145A3E)),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = if (progress.currentStreakDays > 0) AmberWarning else Color(0xFF849189),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${progress.currentStreakDays}",
                                    style = BadgeNumericStyle.copy(fontSize = 15.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }

                        if (isProUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = com.example.ui.theme.GoldPro
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    ),
                                    color = ObsidianInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Right Glowing Golden-Emerald Level Emblem (with genuine dot-matrix level)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (isDark) Color(0xCC18201B) else Color(0xF0FFFFFF),
                            border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onTreesCatalogClicked() }
                                .testTag("forest_trees_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Eco,
                                    contentDescription = "Tree Collection",
                                    tint = EmeraldElectric,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "LVL ${progress.forestLevel.toString().padStart(2, '0')}",
                                    style = DotMatrixTechnicalLabelStyle.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        // Deep Flow Sanctuary (40Hz Gamma & Box-Breathing Portal)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    if (soundMix.isPlaying) EmeraldBright.copy(alpha = 0.24f) else Color(0xCC18201B)
                                )
                                .border(
                                    1.dp,
                                    if (soundMix.isPlaying) EmeraldBright else EmeraldElectric.copy(alpha = 0.28f),
                                    CircleShape
                                )
                                .clickable { onSanctuaryClicked() }
                                .testTag("forest_sanctuary_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = "Deep Flow Sanctuary",
                                tint = if (soundMix.isPlaying) EmeraldBright else EmeraldElectric,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Golden glowing shield orb
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            GoldPro.copy(alpha = 0.30f),
                                            Color(0xCC211B09)
                                        )
                                    )
                                )
                                .border(1.dp, GoldPro.copy(alpha = 0.42f), CircleShape)
                                .clickable { onTreesCatalogClicked() }
                                .testTag("forest_level_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = "Forest Rank Level ${progress.forestLevel}",
                                tint = GoldPro,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Centerpiece Focus Goal Ring (Screenshot 7 signature hero ring)
            item(key = "forest_goal_ring") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    FocusGoalRing(
                        focusedMinutes = todayMinutes,
                        goalMinutes = dailyGoalMinutes,
                        ringSize = 200.dp
                    )
                }
            }

            // 3. Premium PRO Promo Banner (Reference 2 — uses genuine OwnerBillingConfig, no fake countdown)
            if (!isProUnlocked) {
                item(key = "forest_pro_promo_banner") {
                    val hasLiveCountdown = ownerBilling.promoEnabled && ownerBilling.promoEndsAtEpochMs > nowMs
                    val discountPct = ownerBilling.promoDiscountPercent.coerceIn(5, 95)
                    val promoShape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(promoShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xFF3E3107), Color(0xFF4A3B09), Color(0xFF342A07))
                                )
                            )
                            .border(1.dp, AmberBannerBorder, promoShape)
                            .clickable { onOpenProPaywall() }
                            .testTag("forest_pro_promo_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(shape = RoundedCornerShape(8.dp), color = GoldPro) {
                                    Text(
                                        text = "PRO",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        color = ObsidianInk,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "Claim $discountPct% off",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color(0xFFF7F7F4),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hasLiveCountdown) {
                                    val remSec = ((ownerBilling.promoEndsAtEpochMs - nowMs) / 1000L).coerceAtLeast(0L)
                                    val h = remSec / 3600L
                                    val m = (remSec % 3600L) / 60L
                                    val s = remSec % 60L
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x55221B05)
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%02d : %02d : %02d", h, m, s),
                                            style = BadgeNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            color = Color(0xFFFFE082),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0x45221B05)
                                    ) {
                                        Text(
                                            text = "₹${ownerBilling.yearlyPriceInr}/yr",
                                            style = BadgeNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                            color = GoldPro,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Open FoXus PRO",
                                    tint = Color(0xFFD9C789),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Focus Breakdown Card
            item(key = "forest_breakdown_card") {
                val totalFocusDisplay = remember(progress.totalFocusMinutes) {
                    if (progress.totalFocusMinutes < 60L) {
                        "${progress.totalFocusMinutes}m"
                    } else {
                        val h = progress.totalFocusMinutes / 60L
                        val m = progress.totalFocusMinutes % 60L
                        if (m > 0L) "${h}h ${m}m" else "${h}h"
                    }
                }
                val todayFraction = (todayMinutes.toFloat() / dailyGoalMinutes).coerceIn(0.08f, 0.72f)
                val streakFraction = ((progress.currentStreakDays.coerceAtLeast(1) * 0.08f)).coerceIn(0.12f, 0.55f)

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = totalFocusDisplay,
                                    style = CardMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Total Focus · $totalTreesCount ${if (totalTreesCount == 1) "tree" else "trees"} planted",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldElectric.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.25f))
                            ) {
                                Text(
                                    text = "Today ${todayMinutes}m",
                                    style = BadgeNumericStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EmeraldElectric,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Segmented Horizontal Pill Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(todayFraction)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldBright)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(streakFraction)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(AmberWarning)
                            )
                            Box(
                                modifier = Modifier
                                    .weight((1f - todayFraction * 0.5f).coerceAtLeast(0.18f))
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xFF232A26) else Color(0xFFDDE5DF))
                            )
                        }
                    }
                }
            }

            // 5. Upcoming Schedule + Primary "Start focus timer" Pill CTA (Reference 2 hierarchy)
            item(key = "forest_upcoming_and_start_cta") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenScheduleTab() }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Upcoming schedule",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF8C9790)
                            )
                            if (nextUpcomingSchedule != null) {
                                val startsIn = com.example.notifications.ScheduleAlarmScheduler.formatStartsInCountdown(nextUpcomingSchedule, nowMs)
                                val timeRange = com.example.notifications.ScheduleAlarmScheduler.formatTimeRange12h(
                                    nextUpcomingSchedule.startHour,
                                    nextUpcomingSchedule.startMinute,
                                    nextUpcomingSchedule.durationMinutes
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = nextUpcomingSchedule.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$timeRange · ${nextUpcomingSchedule.daysOfWeek}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF98A39C),
                                            maxLines = 1
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF1A241E)
                                    ) {
                                        Text(
                                            text = startsIn,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = EmeraldElectric,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "No upcoming schedule — tap to create",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFB3BEB7)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Open Schedules",
                                        tint = EmeraldElectric,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    WhitePillCtaButton(
                        text = "Start focus timer",
                        onClick = onStartFocusClicked,
                        showPlayOrb = true,
                        testTagName = "start_focus_button"
                    )
                }
            }

            // 6. Active Tree Species Selector Bar (calm obsidian surface)
            item(key = "forest_tree_banner") {
                val shape = RoundedCornerShape(20.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (isDark) Brush.horizontalGradient(
                                colors = listOf(Color(0xFF0E1B14), Color(0xFF132219))
                            ) else Brush.horizontalGradient(
                                colors = listOf(Color(0xFFFFF8E1), Color(0xFFFFF2C2))
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = if (isDark) GlassBorderSubtle else Color(0x55D4A017),
                            shape = shape
                        )
                        .clickable { onTreesCatalogClicked() }
                        .testTag("forest_tree_collection_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(activeCatalogTree.palette.primaryFoliage.copy(alpha = 0.16f))
                                    .border(1.dp, activeCatalogTree.palette.primaryFoliage.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                TreeSpeciesThumbnail(
                                    tree = activeCatalogTree,
                                    stage = activeSpeciesGrowth.stage,
                                    stageProgress = activeSpeciesGrowth.stageProgress,
                                    isNight = isNightMode,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = activeCatalogTree.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Stage ${activeSpeciesGrowth.stage.stageNumber}/5 • ${activeSpeciesGrowth.stage.displayName} (${activeSpeciesGrowth.completedMinutes}m)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = EmeraldElectric.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("view_trees_action_pill")
                            ) {
                                Text(
                                    text = "${ownedTrees.size.toString().padStart(2, '0')} / ${TreeCatalog.ALL_TREES.size.toString().padStart(2, '0')}",
                                    style = BadgeNumericStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EmeraldElectric,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Open Tree Collection",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 5. Interactive Stylized Miniature 2.5D Forest Diorama (responsive to active tree & growth stages!)
            item(key = "forest_diorama") {
                val filteredBySpecies = remember(allTrees, forestFilterActiveOnly, activeCatalogTree.id) {
                    if (forestFilterActiveOnly) {
                        allTrees.filter {
                            TreeCatalog.findBySpeciesOrId(it.species.ifBlank { it.treeId }).id == activeCatalogTree.id
                        }
                    } else {
                        allTrees
                    }
                }
                val pageSize = 15
                val totalPages = ((filteredBySpecies.size - 1).coerceAtLeast(0) / pageSize) + 1
                val safePage = forestPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                val displayedTrees = remember(filteredBySpecies, safePage) {
                    if (filteredBySpecies.isEmpty()) emptyList()
                    else filteredBySpecies.drop(safePage * pageSize).take(pageSize)
                }

                val sanctuaryShape = RoundedCornerShape(28.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(355.dp)
                        .clip(sanctuaryShape)
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color(0x36FFFFFF), EmeraldElectric.copy(alpha = 0.25f))
                            ),
                            shape = sanctuaryShape
                        )
                ) {
                    LivingForestCanvas(
                        trees = displayedTrees,
                        treeCount = if (forestFilterActiveOnly || displayedTrees.isNotEmpty()) displayedTrees.size else totalTreesCount,
                        forestLevel = progress.forestLevel,
                        isNight = isNightMode,
                        selectedTreeId = selectedTreeForDetails?.id,
                        onTreeTapped = { tree ->
                            selectedTreeForDetails = tree
                        },
                        activeCatalogItem = activeCatalogTree,
                        activeSpeciesStage = activeSpeciesGrowth.stage,
                        activeSpeciesStageProgress = activeSpeciesGrowth.stageProgress,
                        reducedMotion = reducedMotion || !isCanvasActive,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top-Left Sanctuary Title Pill
                    Surface(
                        color = Color(0xAA0C1410),
                        border = BorderStroke(1.dp, GlassBorderSubtle),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Park,
                                contentDescription = null,
                                tint = EmeraldElectric,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "My Forest (${allTrees.size})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }

                    // Top-Right Diorama View Toggle + Inspect Hint
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (allTrees.isNotEmpty()) {
                            Surface(
                                color = if (forestFilterActiveOnly) EmeraldElectric.copy(alpha = 0.24f) else Color(0xAA0C1410),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        forestFilterActiveOnly = !forestFilterActiveOnly
                                        forestPage = 0
                                    }
                            ) {
                                Text(
                                    text = if (forestFilterActiveOnly) activeCatalogTree.speciesBaseName else "All Grove",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (forestFilterActiveOnly) EmeraldBright else Color(0xFFE8F5E9),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                color = Color(0xAA0C1410),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = EmeraldElectric,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tap tree",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFE8F5E9)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Vignette + Active Species / Grove Page Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xCC07100C))
                                )
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (totalPages > 1) {
                            Row(
                                modifier = Modifier.padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = Color(0xCC0B1510),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = safePage > 0) { forestPage = (safePage - 1).coerceAtLeast(0) }
                                ) {
                                    Text(
                                        text = "Prev",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (safePage > 0) EmeraldBright else Color(0xFF6B7770),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Text(
                                    text = "Grove ${safePage + 1} / $totalPages",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFDCE7DF)
                                )
                                Surface(
                                    color = Color(0xCC0B1510),
                                    border = BorderStroke(1.dp, GlassBorderSubtle),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = safePage < totalPages - 1) { forestPage = (safePage + 1).coerceAtMost(totalPages - 1) }
                                ) {
                                    Text(
                                        text = "Next",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (safePage < totalPages - 1) EmeraldBright else Color(0xFF6B7770),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        } else if (allTrees.isEmpty()) {
                            Surface(
                                color = Color(0xCC0B1510),
                                border = BorderStroke(1.dp, GlassBorderSubtle),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.padding(bottom = 14.dp)
                            ) {
                                Text(
                                    text = "${activeCatalogTree.name} • ${activeSpeciesGrowth.stage.displayName} • Focus to grow",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFDCE7DF),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 6. My Focus Journey Card (Liquid Glass Restyled)
            item(key = "forest_journey_card") {
                FocusJourneyCard(
                    journeyState = focusJourney,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 7. Secondary Quick Actions (Ekuu Coach & Blocks — Start Focus pill moved to hero position above)
            item(key = "forest_primary_actions") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xCC121D17),
                    border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.32f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onAiCoachClicked() }
                        .testTag("forest_ai_coach_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Spa,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Ekuu (Coach)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Task priorities, exam prep & schedule tips",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Ekuu (Coach)",
                            tint = EmeraldBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val blockSummary = remember(lockState, selectedMode) {
                    com.example.lock.FocusLockManager.summarizeBlockingStatus(
                        lockState = lockState,
                        isSessionActive = false,
                        isPlacementDefault = selectedMode == com.example.domain.model.FocusMode.PLACEMENT
                    )
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xCC121D17),
                    border = BorderStroke(
                        1.dp,
                        if (blockSummary.hasPermissionGap) AmberWarning.copy(alpha = 0.45f)
                        else EmeraldElectric.copy(alpha = 0.32f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onBlocksClicked() }
                        .testTag("forest_blocks_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                                tint = if (blockSummary.hasPermissionGap) AmberWarning else EmeraldBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Blocks • ${blockSummary.headline}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open Blocks & Focus Guard",
                            tint = EmeraldBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // Interactive Tree Inspector Modal Dialog (100% preserved)
    selectedTreeForDetails?.let { tree ->
        val speciesIdentifier = tree.species.ifBlank { tree.treeId }
        val catalogItem = TreeCatalog.findBySpeciesOrId(speciesIdentifier)
        val treeStage = resolveForestPlantedTreeStage(tree)
        val speciesGrowth = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = catalogItem.id,
            sessions = allSessions,
            trees = allTrees
        )
        val matchingSession = allSessions.find { it.id == tree.createdFromSessionId || it.startTime == tree.completedAt }

        val dateFormat = remember { SimpleDateFormat("MMMM d, yyyy • h:mm a", Locale.getDefault()) }
        val completionDateStr = if (tree.completedAt > 0L) {
            dateFormat.format(Date(tree.completedAt))
        } else if (matchingSession != null) {
            dateFormat.format(Date(matchingSession.endTime))
        } else {
            "Completed Focus Session"
        }

        val durationMins = if (tree.sessionDurationMinutes > 0) {
            tree.sessionDurationMinutes
        } else {
            matchingSession?.plannedDurationMinutes ?: 25
        }

        val focusReason = matchingSession?.note?.takeIf { it.isNotBlank() }
            ?: if (matchingSession != null) "${matchingSession.mode.name} Mode" else "Deep Focus Session"

        AlertDialog(
            onDismissRequest = { selectedTreeForDetails = null },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                Surface(
                    color = catalogItem.palette.primaryFoliage.copy(alpha = 0.14f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, catalogItem.palette.primaryFoliage.copy(alpha = 0.35f)),
                    modifier = Modifier.size(92.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        TreeArtworkCanvas(
                            tree = catalogItem,
                            modifier = Modifier.size(80.dp),
                            stage = treeStage,
                            isNight = true,
                            isAnimated = true
                        )
                    }
                }
            },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = catalogItem.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (tree.completionStatus.equals("COMPLETED", ignoreCase = true)) {
                            "Full Grown Tree • Species Stage ${speciesGrowth.stage.stageNumber}/5 (${speciesGrowth.stage.displayName})"
                        } else {
                            "Stage ${treeStage.stageNumber}/5 • ${treeStage.displayName}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = catalogItem.poeticDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Duration: ",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$durationMins minutes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Completed: ",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = completionDateStr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Spa,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Focus: ",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = focusReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { selectedTreeForDetails = null },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dismiss_tree_details_button")
                ) {
                    Text("Close", fontWeight = FontWeight.Bold, color = EmeraldElectric)
                }
            },
            shape = RoundedCornerShape(26.dp)
        )
    }
}

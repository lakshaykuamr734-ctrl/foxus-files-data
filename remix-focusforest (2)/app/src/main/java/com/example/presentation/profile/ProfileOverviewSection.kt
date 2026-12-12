package com.example.presentation.profile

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.AuthUser
import com.example.data.sync.CloudSyncStatus
import com.example.domain.analytics.ProductivityAnalyticsSummary
import com.example.domain.model.Achievement
import com.example.domain.model.ForestProgress
import com.example.domain.planner.PlannerStatsSummary
import com.example.domain.profile.CartoonAvatarCatalog
import com.example.domain.profile.GenuineRewardsSummary
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.auth.formatCloudSyncLabel
import com.example.presentation.tree.TreeSpeciesThumbnail
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.CompactMetricStyle
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.isObsidianDarkTheme

@Composable
fun ProfileOverviewCard(
    authUser: AuthUser?,
    customDisplayName: String,
    studyGoalNote: String,
    avatarTreeId: String,
    cloudSyncStatus: CloudSyncStatus,
    isProUnlocked: Boolean = false,
    progress: ForestProgress,
    analytics: ProductivityAnalyticsSummary,
    plannerStats: PlannerStatsSummary,
    rewardsSummary: GenuineRewardsSummary,
    achievements: List<Achievement>,
    onEditProfileClicked: () -> Unit,
    onCustomizeAvatarClicked: () -> Unit = onEditProfileClicked,
    onSyncNowClicked: () -> Unit = {},
    onSignOutClicked: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    val googleDisplayName = authUser?.displayName?.takeIf { it.isNotBlank() }
    val resolvedName = remember(customDisplayName, authUser) {
        when {
            customDisplayName.isNotBlank() -> customDisplayName
            googleDisplayName != null -> googleDisplayName
            authUser != null && !authUser.email.isNullOrBlank() -> authUser.email.substringBefore('@')
            authUser != null -> "Guest Explorer"
            else -> "Local Explorer"
        }
    }
    val initial = remember(resolvedName) {
        resolvedName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    }
    val syncStatusLabel = remember(authUser, cloudSyncStatus) {
        formatCloudSyncLabel(
            isAnonymous = authUser?.isAnonymous == true,
            isSignedIn = authUser != null,
            status = cloudSyncStatus
        )
    }
    val syncColor = when {
        authUser == null -> MaterialTheme.colorScheme.onSurfaceVariant
        cloudSyncStatus is CloudSyncStatus.Synced -> EmeraldBright
        cloudSyncStatus is CloudSyncStatus.Syncing -> EmeraldElectric
        cloudSyncStatus is CloudSyncStatus.OfflinePending -> AmberWarning
        cloudSyncStatus is CloudSyncStatus.SyncError -> RedInterrupted
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val totalFocusFormatted = remember(analytics.totalFocusMinutes) {
        val m = analytics.totalFocusMinutes
        if (m >= 60L) {
            val h = m / 60L
            val rem = m % 60L
            if (rem > 0L) "${h}h ${rem}m" else "${h}h"
        } else "${m}m"
    }
    val unlockedAchCount = remember(achievements) { achievements.count { it.isUnlocked } }

    LiquidGlassCard(
        cornerRadius = 26.dp,
        highlighted = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_overview_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .clickable { onCustomizeAvatarClicked() }
                        .testTag("profile_avatar_badge"),
                    contentAlignment = Alignment.Center
                ) {
                    ProfileAvatarView(
                        displayInitial = initial,
                        photoUrl = authUser?.photoUrl,
                        avatarTreeId = avatarTreeId,
                        avatarSeed = authUser?.uid ?: resolvedName,
                        size = 60.dp,
                        isSignedIn = authUser != null
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = resolvedName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (authUser != null && !authUser.isAnonymous && authUser.isEmailVerified) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified Google account",
                                tint = EmeraldBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (isProUnlocked) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = com.example.ui.theme.GoldPro
                            ) {
                                Text(
                                    text = "PRO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    ),
                                    color = ObsidianInk,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (googleDisplayName != null && customDisplayName.isNotBlank() && customDisplayName != googleDisplayName) {
                        Text(
                            text = "Google: $googleDisplayName",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldElectric,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!authUser?.email.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = authUser?.email.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (authUser?.isEmailVerified == true) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldBright.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (authUser.providerId == "google.com") "Google Verified" else "Verified",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                        color = EmeraldBright,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))

                    // Account Synchronization Status Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = authUser != null && !authUser.isAnonymous) {
                                onSyncNowClicked()
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        val syncIcon = when {
                            authUser == null || authUser.isAnonymous -> Icons.Rounded.CloudOff
                            cloudSyncStatus is CloudSyncStatus.Synced -> Icons.Rounded.CloudDone
                            cloudSyncStatus is CloudSyncStatus.Syncing -> Icons.Rounded.CloudSync
                            cloudSyncStatus is CloudSyncStatus.OfflinePending -> Icons.Rounded.CloudOff
                            cloudSyncStatus is CloudSyncStatus.SyncError -> Icons.Rounded.ErrorOutline
                            else -> Icons.Rounded.CloudSync
                        }
                        Icon(
                            imageVector = syncIcon,
                            contentDescription = "Sync status",
                            tint = syncColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = syncStatusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = syncColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (studyGoalNote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Goal: $studyGoalNote",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onEditProfileClicked,
                    modifier = Modifier.testTag("edit_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit profile",
                        tint = EmeraldElectric
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Compact Avatar Customization, Edit Profile & Sign-Out Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCustomizeAvatarClicked,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("customize_avatar_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp), tint = EmeraldBright)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Avatar", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                }

                OutlinedButton(
                    onClick = onEditProfileClicked,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = EmeraldElectric)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Edit Profile", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                }

                if (authUser != null) {
                    OutlinedButton(
                        onClick = onSignOutClicked,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("profile_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(14.dp), tint = AmberWarning)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sign Out", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Forest Rank & Personal XP Progress
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) Color(0x990A130E) else Color(0xFFEAF3ED),
                border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x1E145A3E)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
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
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "LVL ${rewardsSummary.rank.level} · ${rewardsSummary.rank.title}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${rewardsSummary.rank.xpInCurrentLevel}/${rewardsSummary.rank.xpPerLevel} XP",
                            style = BadgeNumericStyle.copy(fontSize = 11.sp),
                            color = EmeraldElectric
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { rewardsSummary.rank.progressRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = EmeraldBright,
                        trackColor = Color(0x22FFFFFF)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Genuine Productivity Summary 3-column metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProfileStatBox(
                    label = "Total Focus",
                    value = totalFocusFormatted,
                    sub = "${analytics.completedSessionsCount} sessions",
                    modifier = Modifier.weight(1f)
                )
                ProfileStatBox(
                    label = "Streak",
                    value = "${progress.currentStreakDays}d",
                    sub = "Best ${progress.bestStreakDays}d",
                    valueColor = AmberWarning,
                    modifier = Modifier.weight(1f)
                )
                ProfileStatBox(
                    label = "Progress",
                    value = "${rewardsSummary.ownedSpeciesCount}/${rewardsSummary.totalSpeciesCount} trees",
                    sub = "$unlockedAchCount/${achievements.size} ach.",
                    valueColor = GoldPro,
                    modifier = Modifier.weight(1f)
                )
            }

            if (plannerStats.totalTasks > 0 || analytics.todayFocusMinutes > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Today ${analytics.todayFocusMinutes}m focused · ${plannerStats.completedTasks}/${plannerStats.totalTasks} study tasks completed",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProfileStatBox(
    label: String,
    value: String,
    sub: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) Color(0x88101C15) else Color(0xFFF3F8F5),
        border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x14145A3E)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = CompactMetricStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AchievementsAndRewardsPreviewCard(
    achievements: List<Achievement>,
    rewardsSummary: GenuineRewardsSummary,
    onOpenAchievements: () -> Unit,
    onOpenRewards: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unlocked = remember(achievements) { achievements.filter { it.isUnlocked } }
    val nextLocked = remember(achievements) {
        achievements.firstOrNull { !it.isUnlocked }
    }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_achievements_rewards_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = GoldPro,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Achievements & Rewards",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = GoldPro.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${unlocked.size}/${achievements.size}",
                        style = BadgeNumericStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = GoldPro,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${rewardsSummary.matureSpeciesCount} mature species · ${rewardsSummary.milestoneBadges.count { it.unlocked }}/${rewardsSummary.milestoneBadges.size} sanctuary badges earned",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (nextLocked != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val target = nextLocked.targetProgress.coerceAtLeast(1)
                val ratio = (nextLocked.currentProgress.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x18FFFFFF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Next: ${nextLocked.title}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${nextLocked.currentProgress}/$target",
                                style = BadgeNumericStyle.copy(fontSize = 11.sp),
                                color = EmeraldElectric
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = EmeraldBright,
                            trackColor = Color(0x22FFFFFF)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenAchievements,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PureWhiteCta,
                        contentColor = ObsidianInk
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_achievements_button")
                ) {
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Achievements", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }

                OutlinedButton(
                    onClick = onOpenRewards,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_rewards_button")
                ) {
                    Icon(Icons.Rounded.Park, contentDescription = null, modifier = Modifier.size(16.dp), tint = EmeraldBright)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rewards", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
fun EditProfileDialog(
    initialName: String,
    initialStudyNote: String,
    initialAvatarTreeId: String,
    photoUrl: String? = null,
    avatarSeed: String? = null,
    ownedTreeIds: Set<String>,
    onSave: (displayName: String, studyNote: String, avatarTreeId: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var note by remember(initialStudyNote) { mutableStateOf(initialStudyNote) }
    val resolvedInitial = remember(initialAvatarTreeId, avatarSeed) {
        if (initialAvatarTreeId.isBlank()) {
            val def = CartoonAvatarCatalog.resolveOrDefault("", avatarSeed)
            CartoonAvatarCatalog.encode(def.character.id, def.backdrop.id)
        } else {
            initialAvatarTreeId
        }
    }
    var selectedAvatar by remember(resolvedInitial) { mutableStateOf(resolvedInitial) }
    val initialBackdropId = remember(resolvedInitial) {
        CartoonAvatarCatalog.parse(resolvedInitial)?.backdrop?.id ?: CartoonAvatarCatalog.DEFAULT_BACKDROP_ID
    }
    var selectedBackdropId by remember(initialBackdropId) { mutableStateOf(initialBackdropId) }
    val ownedItems = remember(ownedTreeIds) {
        TreeCatalog.ALL_TREES.filter { ownedTreeIds.contains(it.id) }
    }
    val previewInitial = remember(name) {
        name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile & Avatar", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileAvatarView(
                        displayInitial = previewInitial,
                        photoUrl = photoUrl,
                        avatarTreeId = selectedAvatar,
                        avatarSeed = avatarSeed,
                        size = 58.dp,
                        isSignedIn = !photoUrl.isNullOrBlank()
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val activeCartoon = CartoonAvatarCatalog.parse(selectedAvatar)
                        Text(
                            text = when {
                                activeCartoon != null -> activeCartoon.character.label
                                selectedAvatar == CartoonAvatarCatalog.GOOGLE_PHOTO_MODE -> "Google Account Photo"
                                selectedAvatar == CartoonAvatarCatalog.INITIAL_MODE -> "Monogram Initial"
                                else -> TreeCatalog.findById(selectedAvatar).name
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeCartoon?.character?.tagline ?: "Tap any avatar style below to customize",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    placeholder = { Text("e.g. Lakshay") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Study Goal / Focus Tagline") },
                    placeholder = { Text("e.g. Daily 2h Deep Work") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Cartoon Avatar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CartoonAvatarCatalog.CHARACTERS.forEach { character ->
                        val encoded = CartoonAvatarCatalog.encode(character.id, selectedBackdropId)
                        val active = CartoonAvatarCatalog.parse(selectedAvatar)?.character?.id == character.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) EmeraldBright.copy(alpha = 0.18f) else Color.Transparent)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) EmeraldBright else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedAvatar = encoded }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("cartoon_avatar_option_${character.id}")
                        ) {
                            CartoonAvatarCanvas(
                                avatar = CartoonAvatarCatalog.parse(encoded)!!,
                                size = 42.dp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = character.label.substringBefore(' '),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (active) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Avatar Ring & Backdrop",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CartoonAvatarCatalog.BACKDROPS.forEach { bg ->
                        val activeBg = selectedBackdropId == bg.id && CartoonAvatarCatalog.isCartoonAvatarId(selectedAvatar)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(bg.topColorArgb))
                                .border(
                                    width = if (activeBg) 2.5.dp else 1.dp,
                                    color = Color(bg.ringColorArgb),
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedBackdropId = bg.id
                                    val currentChar = CartoonAvatarCatalog.parse(selectedAvatar)?.character?.id
                                        ?: CartoonAvatarCatalog.DEFAULT_CHARACTER_ID
                                    selectedAvatar = CartoonAvatarCatalog.encode(currentChar, bg.id)
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Or Photo & Tree Emblems",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!photoUrl.isNullOrBlank()) {
                        val isPhoto = selectedAvatar == CartoonAvatarCatalog.GOOGLE_PHOTO_MODE
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isPhoto) EmeraldBright else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedAvatar = CartoonAvatarCatalog.GOOGLE_PHOTO_MODE }
                        ) {
                            Text(
                                text = "Google Photo",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isPhoto) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    val isInitial = selectedAvatar == CartoonAvatarCatalog.INITIAL_MODE
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isInitial) EmeraldBright else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedAvatar = CartoonAvatarCatalog.INITIAL_MODE }
                    ) {
                        Text(
                            text = "Initial",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isInitial) ObsidianInk else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }

                    ownedItems.forEach { item ->
                        val active = selectedAvatar == item.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) EmeraldBright.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, if (active) EmeraldBright else Color.Transparent),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedAvatar = item.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TreeSpeciesThumbnail(
                                    tree = item,
                                    stage = TreeGrowthStage.MATURE,
                                    stageProgress = 1f,
                                    isNight = true,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = item.speciesBaseName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, note, selectedAvatar)
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, shape = RoundedCornerShape(14.dp)) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

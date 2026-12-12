package com.example.presentation.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Achievement
import com.example.domain.profile.SanctuaryRewardBadge
import com.example.domain.profile.TreeRewardStatus
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.MainViewModel
import com.example.presentation.tree.TreeSpeciesThumbnail
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.CardMetricStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.isObsidianDarkTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsRewardsScreen(
    viewModel: MainViewModel,
    initialTab: Int = 0, // 0 = Achievements, 1 = Rewards
    onOpenTreeCollection: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val rewardsSummary by viewModel.rewardsSummary.collectAsStateWithLifecycle()
    val progress by viewModel.forestProgress.collectAsStateWithLifecycle()

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var achievementFilter by remember { mutableStateOf("ALL") } // ALL, UNLOCKED, LOCKED
    val isDark = isObsidianDarkTheme()

    val unlockedCount = remember(achievements) { achievements.count { it.isUnlocked } }
    val filteredAchievements = remember(achievements, achievementFilter) {
        when (achievementFilter) {
            "UNLOCKED" -> achievements.filter { it.isUnlocked }
            "LOCKED" -> achievements.filter { !it.isUnlocked }
            else -> achievements.sortedWith(compareByDescending<Achievement> { it.isUnlocked }.thenByDescending {
                it.currentProgress.toFloat() / it.targetProgress.coerceAtLeast(1)
            })
        }
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("achievements_rewards_screen")) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Achievements & Rewards",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$unlockedCount/${achievements.size} milestones · ${rewardsSummary.rank.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldElectric
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("achievements_back_button")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                )
            }
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Top Segmented Switcher
                item(key = "ach_rewards_switcher") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color(0xCC111D16) else Color(0xFFE7F0EA),
                        border = BorderStroke(1.dp, if (isDark) GlassBorderSubtle else Color(0x1E145A3E)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val tabs = listOf(
                                0 to "Achievements ($unlockedCount/${achievements.size})",
                                1 to "Rewards & Trees"
                            )
                            tabs.forEach { (idx, label) ->
                                val active = selectedTab == idx
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) EmeraldBright else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { selectedTab = idx }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (active) ObsidianInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    // Genuine Achievement Summary Card
                    item(key = "ach_overview_card") {
                        LiquidGlassCard(cornerRadius = 24.dp, highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "VERIFIED MILESTONES",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldElectric
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "$unlockedCount of ${achievements.size} Unlocked",
                                            style = CardMetricStyle.copy(fontSize = 22.sp),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(GoldPro.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = GoldPro,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                val ratio = if (achievements.isNotEmpty()) {
                                    (unlockedCount.toFloat() / achievements.size.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = EmeraldBright,
                                    trackColor = Color(0x22FFFFFF)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Achievements unlock strictly when real completed focus sessions, streaks, Study Planner tasks, or species growth stages meet their requirement.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Filter Chips
                    item(key = "ach_filters") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("ALL" to "All", "UNLOCKED" to "Unlocked", "LOCKED" to "In Progress").forEach { (key, label) ->
                                val selected = achievementFilter == key
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) EmeraldBright else MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, if (selected) EmeraldElectric else GlassBorderSubtle),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { achievementFilter = key }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) ObsidianInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredAchievements.isEmpty()) {
                        item(key = "ach_empty") {
                            LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (achievementFilter == "UNLOCKED") {
                                        "No achievements unlocked yet. Complete your first focus session or Study Planner task to earn your first badge."
                                    } else {
                                        "Every achievement in this category is complete!"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filteredAchievements, key = { it.id }) { ach ->
                            GenuineAchievementDetailCard(achievement = ach)
                        }
                    }
                } else {
                    // Rewards Tab: Forest Rank + Genuine Sanctuary Badges + Owned Species Evolution
                    item(key = "rewards_rank_card") {
                        val rank = rewardsSummary.rank
                        LiquidGlassCard(cornerRadius = 24.dp, highlighted = true, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "FOREST RANK · LVL ${rank.level}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldElectric
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = rank.title,
                                            style = CardMetricStyle.copy(fontSize = 22.sp),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = GoldPro.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${progress.totalXP} XP",
                                            style = BadgeNumericStyle.copy(fontWeight = FontWeight.Bold),
                                            color = GoldPro,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = { rank.progressRatio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = EmeraldBright,
                                    trackColor = Color(0x22FFFFFF)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${rank.xpInCurrentLevel} / ${rank.xpPerLevel} XP to Level ${rank.level + 1} (${rank.nextLevelTitle})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item(key = "rewards_badges_header") {
                        Text(
                            text = "Sanctuary Badges",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(rewardsSummary.milestoneBadges, key = { it.id }) { badge ->
                        SanctuaryBadgeRowCard(badge = badge)
                    }

                    item(key = "rewards_trees_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Tree Growth & Collection (${rewardsSummary.ownedSpeciesCount}/${rewardsSummary.totalSpeciesCount})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = onOpenTreeCollection,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Open Collection", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    items(rewardsSummary.speciesRewards, key = { it.tree.id }) { status ->
                        SpeciesGrowthRewardCard(
                            status = status,
                            onSelectActive = { viewModel.selectActiveTree(status.tree.id) },
                            onOpenCollection = onOpenTreeCollection
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenuineAchievementDetailCard(achievement: Achievement) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val target = achievement.targetProgress.coerceAtLeast(1)
    val ratio = (achievement.currentProgress.toFloat() / target.toFloat()).coerceIn(0f, 1f)

    LiquidGlassCard(
        cornerRadius = 20.dp,
        highlighted = achievement.isUnlocked,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (achievement.isUnlocked) GoldPro.copy(alpha = 0.18f) else Color(0x1EFFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (achievement.isUnlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Eco,
                    contentDescription = null,
                    tint = if (achievement.isUnlocked) GoldPro else Color(0xFF7D8A82),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = achievement.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (achievement.isUnlocked) EmeraldElectric.copy(alpha = 0.16f) else Color(0x18FFFFFF)
                    ) {
                        Text(
                            text = if (achievement.isUnlocked) "UNLOCKED · +${achievement.xpReward} XP"
                            else "${achievement.currentProgress}/$target · +${achievement.xpReward} XP",
                            style = BadgeNumericStyle.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = if (achievement.isUnlocked) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (achievement.isUnlocked && achievement.unlockedAt != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Earned ${dateFormatter.format(Date(achievement.unlockedAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldElectric
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = EmeraldBright,
                        trackColor = Color(0x22FFFFFF)
                    )
                }
            }
        }
    }
}

@Composable
private fun SanctuaryBadgeRowCard(badge: SanctuaryRewardBadge) {
    LiquidGlassCard(
        cornerRadius = 18.dp,
        highlighted = badge.unlocked,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (badge.unlocked) EmeraldElectric.copy(alpha = 0.18f) else Color(0x18FFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (badge.unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (badge.unlocked) EmeraldBright else Color(0xFF7D8A82),
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badge.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = badge.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (badge.unlocked) EmeraldBright.copy(alpha = 0.18f) else Color(0x18FFFFFF)
            ) {
                Text(
                    text = badge.progressText,
                    style = BadgeNumericStyle.copy(fontSize = 11.sp),
                    color = if (badge.unlocked) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SpeciesGrowthRewardCard(
    status: TreeRewardStatus,
    onSelectActive: () -> Unit,
    onOpenCollection: () -> Unit
) {
    LiquidGlassCard(
        cornerRadius = 20.dp,
        highlighted = status.isActive,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(status.tree.palette.primaryFoliage.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                TreeSpeciesThumbnail(
                    tree = status.tree,
                    stage = if (status.isOwned) status.stage else TreeGrowthStage.MATURE,
                    stageProgress = if (status.isOwned) status.stageProgress else 1f,
                    isNight = true,
                    modifier = Modifier.size(46.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = status.tree.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (status.isActive) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Active",
                            tint = EmeraldBright,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = if (status.isOwned) {
                        "Stage ${status.stage.stageNumber}/5 (${status.stage.displayName}) · ${status.completedMinutes}m focus"
                    } else {
                        "Locked in Tree Collection · Unlock with code"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (status.isOwned) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { status.stageProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = EmeraldBright,
                        trackColor = Color(0x22FFFFFF)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (status.isOwned) {
                if (status.isActive) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EmeraldElectric.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "Equipped",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = onSelectActive,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Equip", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onOpenCollection,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.Park, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Unlock", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

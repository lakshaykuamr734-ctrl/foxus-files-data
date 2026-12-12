package com.example.presentation.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.analytics.DayActivityPoint
import com.example.domain.analytics.ProductivityAnalyticsSummary
import com.example.domain.analytics.WeekTrendPoint
import com.example.domain.model.Achievement
import com.example.domain.tree.SpeciesGrowthProgress
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.MainViewModel
import com.example.presentation.forest.FocusJourneyCard
import com.example.presentation.tree.TreeArtworkCanvas
import com.example.presentation.tree.TreeSpeciesThumbnail
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BadgeNumericStyle
import com.example.ui.theme.CardMetricStyle
import com.example.ui.theme.DotMatrixTechnicalLabelStyle
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldAuroraTeal
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.RedInterrupted
import com.example.ui.theme.ScreenHeader
import com.example.ui.theme.isObsidianDarkTheme

@Composable
fun StatsScreen(
    viewModel: MainViewModel,
    onAiCoachClicked: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenAchievementsRewards: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val progress by viewModel.forestProgress.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val focusJourney by viewModel.focusJourney.collectAsStateWithLifecycle()
    val activeSpeciesGrowth by viewModel.activeSpeciesGrowth.collectAsStateWithLifecycle()
    val plannerStats by viewModel.plannerStats.collectAsStateWithLifecycle()
    val analytics by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotionFlow.collectAsStateWithLifecycle()
    val activeTreeId by viewModel.activeTreeId
    val activeTree = remember(activeTreeId) { TreeCatalog.findById(activeTreeId) }
    val isDark = isObsidianDarkTheme()
    var chartTab by remember { mutableIntStateOf(0) } // 0 = Daily (7d), 1 = Weekly (4w), 2 = Monthly (28d)

    val totalFocusFormatted = remember(analytics.totalFocusMinutes) {
        val m = analytics.totalFocusMinutes
        if (m >= 60L) {
            val hrs = m / 60L
            val rem = m % 60L
            if (rem > 0L) "${hrs}h ${rem}m" else "${hrs}h"
        } else "${m}m"
    }

    EmeraldAmbientBackdrop(modifier = modifier.testTag("stats_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 14.dp, bottom = 128.dp, start = 20.dp, end = 20.dp)
        ) {
            item(key = "stats_header") {
                ScreenHeader(
                    title = "Statistics & Insights",
                    subtitle = "Genuine focus trends, study consistency & completion patterns.",
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xCC16211A),
                                border = BorderStroke(1.dp, GlassBorderSubtle),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onOpenHistory)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = "Session History",
                                        tint = EmeraldBright,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "History",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = EmeraldElectric.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = "LVL ${progress.forestLevel.toString().padStart(2, '0')}",
                                    style = DotMatrixTechnicalLabelStyle.copy(fontSize = 11.sp),
                                    color = EmeraldElectric,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(18.dp))
            }

            // 1. Overview KPI 2x2 Grid (Total Focus, Completed, Consistency, Tasks)
            item(key = "stats_overview_kpis") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = "Total Focus",
                        value = totalFocusFormatted,
                        subtitle = "Today ${analytics.todayFocusMinutes}m • Week ${analytics.weeklyFocusMinutes}m",
                        icon = Icons.Rounded.Schedule,
                        tint = EmeraldBright,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Completed",
                        value = "${analytics.completedSessionsCount}",
                        subtitle = "${analytics.completionRatePercent}% completion rate",
                        icon = Icons.Rounded.CheckCircle,
                        tint = EmeraldElectric,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MetricCard(
                        title = "Consistency",
                        value = "${analytics.studyConsistencyPercent}%",
                        subtitle = "${analytics.activeDaysLast30}/30 days • Month ${analytics.monthlyFocusMinutes}m",
                        icon = Icons.Rounded.TrendingUp,
                        tint = GoldPro,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Tasks Done",
                        value = "${analytics.completedTasksCount}/${analytics.totalTasksCount}",
                        subtitle = if (analytics.totalTasksCount == 0) "Planner synced" else "${plannerStats.taskCompletionPercent}% completed",
                        icon = Icons.Rounded.TaskAlt,
                        tint = AmberWarning,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // 2. Interactive Visualizations: Daily / Weekly / Monthly Progress & Trends
            item(key = "stats_charts") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    modifier = Modifier.fillMaxWidth()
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
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = when (chartTab) {
                                        1 -> "Weekly Focus Trends"
                                        2 -> "Monthly Progress (28d)"
                                        else -> "Daily Focus Activity"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val subLabel = when (chartTab) {
                                    1 -> analytics.weeklyTrendDeltaPercent?.let { delta ->
                                        if (delta >= 0) "+$delta% vs previous 7 days" else "$delta% vs previous 7 days"
                                    } ?: "Last 4 calendar weeks"
                                    2 -> "${analytics.monthlyFocusMinutes}m total across ${analytics.activeDaysLast30} active days"
                                    else -> "${analytics.weeklyFocusMinutes}m across ${analytics.activeDaysLast7}/7 active days"
                                }
                                Text(
                                    text = subLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("Daily", "Weekly", "Month").forEachIndexed { idx, label ->
                                    val selected = chartTab == idx
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) EmeraldBright else Color(0x1EFFFFFF),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { chartTab = idx }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (selected) ObsidianInk else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        when (chartTab) {
                            0 -> DailyBarsVisualization(points = analytics.dailyActivity7Days, isDark = isDark)
                            1 -> WeeklyTrendsVisualization(weeks = analytics.weeklyTrends4Weeks, isDark = isDark)
                            else -> MonthlyHeatmapVisualization(days = analytics.monthlyActivity28Days, isDark = isDark)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }

            // 3. Focus Distribution, Completion Patterns & Subject Breakdown
            item(key = "stats_distribution") {
                FocusDistributionAndPatternsCard(analytics = analytics)
                Spacer(modifier = Modifier.height(14.dp))
            }

            // 4. Meaningful Insights Card (Strictly Grounded in Recorded Data)
            item(key = "stats_insights") {
                ProductivityInsightsCard(
                    insights = analytics.insights,
                    onAskCoachClicked = onAiCoachClicked
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // My Focus Journey
            item(key = "stats_journey") {
                FocusJourneyCard(
                    journeyState = focusJourney,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Connected Study Planner & Exam Statistics Card (Real Persisted Data)
            item {
                LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Study Planner Progress",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EmeraldElectric.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onAiCoachClicked() }
                                ) {
                                    Text(
                                        text = "Ask Ekuu (Coach)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldBright,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "${plannerStats.taskCompletionPercent}% Done",
                                    style = BadgeNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = EmeraldBright
                                )
                            }
                        }
                        if (plannerStats.totalTasks == 0 && plannerStats.totalSubjects == 0 && plannerStats.upcomingExamsCount == 0) {
                            Text(
                                text = "No study tasks or exams added yet. Visit Plan to organize your subjects, chapters, and deadlines.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { (plannerStats.taskCompletionPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = EmeraldBright,
                                trackColor = Color(0x22FFFFFF)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Tasks: ${plannerStats.completedTasks}/${plannerStats.totalTasks}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Chapters: ${plannerStats.completedChapters}/${plannerStats.totalChapters}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Exams: ${plannerStats.upcomingExamsCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (plannerStats.upcomingExamsCount > 0) GoldPro else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            plannerStats.nextExamTitle?.let { examTitle ->
                                val d = plannerStats.nextExamDaysLeft ?: 0
                                val countdown = if (d == 0) "Today" else if (d == 1) "Tomorrow" else "in ${d}d"
                                Text(
                                    text = "Next exam: $examTitle ($countdown) • ${plannerStats.upcomingDeadlinesCount} deadlines upcoming",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberWarning
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }

            // Achievements Section
            item(key = "stats_achievements_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your Achievements",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val unlockedCount = achievements.count { it.isUnlocked }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = EmeraldElectric.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenAchievementsRewards() }
                    ) {
                        Text(
                            text = "$unlockedCount / ${achievements.size} · Rewards",
                            style = BadgeNumericStyle.copy(fontSize = 11.5.sp),
                            color = EmeraldElectric,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Active Species Growth Stage Card in Achievements
            item(key = "stats_active_growth_banner") {
                ActiveGrowthStageAchievementBanner(
                    activeTree = activeTree,
                    growthProgress = activeSpeciesGrowth,
                    reducedMotion = reducedMotion
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            items(achievements, key = { it.id }) { ach ->
                AchievementCard(
                    achievement = ach,
                    activeTree = activeTree
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ActiveGrowthStageAchievementBanner(
    activeTree: TreeCatalogItem,
    growthProgress: SpeciesGrowthProgress,
    reducedMotion: Boolean = false
) {
    LiquidGlassCard(
        highlighted = true,
        cornerRadius = 22.dp,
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
                    .size(74.dp)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                TreeArtworkCanvas(
                    tree = activeTree,
                    stage = growthProgress.stage,
                    stageProgress = growthProgress.stageProgress,
                    modifier = Modifier.fillMaxSize(),
                    isNight = true,
                    isAnimated = !reducedMotion
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${activeTree.name} • Stage ${growthProgress.stage.stageNumber}/5",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = growthProgress.nextStage?.let {
                        "${growthProgress.stage.displayName} • ${growthProgress.minutesToNextStage}m to ${it.displayName}"
                    } ?: "${growthProgress.stage.displayName} • Fully Grown (${growthProgress.completedMinutes}m)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { growthProgress.stageProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = EmeraldBright,
                    trackColor = Color(0x22FFFFFF)
                )
            }
        }
    }
}

@Composable
fun AchievementCard(
    achievement: Achievement,
    activeTree: TreeCatalogItem = TreeCatalog.DEFAULT_TREE,
    modifier: Modifier = Modifier
) {
    val stageForAchievement = when (achievement.id) {
        "stage_sprout" -> TreeGrowthStage.SPROUT
        "stage_young" -> TreeGrowthStage.YOUNG
        "stage_growing" -> TreeGrowthStage.GROWING
        "stage_mature" -> TreeGrowthStage.MATURE
        else -> null
    }
    LiquidGlassCard(
        highlighted = achievement.isUnlocked,
        cornerRadius = 20.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (achievement.isUnlocked) EmeraldElectric.copy(alpha = 0.18f)
                        else Color(0x1EFFFFFF)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (stageForAchievement != null) {
                    TreeSpeciesThumbnail(
                        tree = activeTree,
                        stage = stageForAchievement,
                        modifier = Modifier.size(42.dp),
                        isNight = true
                    )
                } else {
                    Icon(
                        imageVector = if (achievement.isUnlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Eco,
                        contentDescription = null,
                        tint = if (achievement.isUnlocked) GoldPro else Color(0xFF7C8881),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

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
                        color = EmeraldElectric.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "+${achievement.xpReward} XP",
                            style = BadgeNumericStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = EmeraldElectric,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!achievement.isUnlocked && achievement.targetProgress > 1) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val progress = (achievement.currentProgress.toFloat() / achievement.targetProgress.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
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
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        cornerRadius = 22.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = CardMetricStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DailyBarsVisualization(
    points: List<DayActivityPoint>,
    isDark: Boolean
) {
    val maxVal = (points.maxOfOrNull { it.focusedMinutes } ?: 0).coerceAtLeast(30).toFloat()
    val trackColor = if (isDark) Color(0xFF1D2520) else Color(0xFFE0EBE4)

    Box(modifier = Modifier.fillMaxWidth().height(128.dp)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (points.isEmpty()) return@Canvas
            val barWidth = size.width / (points.size * 2f)
            points.forEachIndexed { index, point ->
                val x = (index * 2f + 0.5f) * barWidth
                val maxH = size.height - 6.dp.toPx()
                val barHeight = (point.focusedMinutes / maxVal) * maxH
                val y = maxH - barHeight

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth * 0.85f, maxH),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                if (barHeight > 0f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(EmeraldBright, EmeraldAuroraTeal),
                            startY = y,
                            endY = maxH
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barWidth * 0.85f, barHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(modifier = Modifier.fillMaxWidth()) {
        points.forEach { point ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = point.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (point.focusedMinutes > 0) {
                    Text(
                        text = "${point.focusedMinutes}m",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = EmeraldBright
                    )
                }
            }
        }
    }
    if (points.all { it.focusedMinutes == 0 }) {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Complete a focus session to chart your genuine 7-day activity.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun WeeklyTrendsVisualization(
    weeks: List<WeekTrendPoint>,
    isDark: Boolean
) {
    val maxVal = (weeks.maxOfOrNull { it.focusedMinutes } ?: 0).coerceAtLeast(60).toFloat()
    val trackColor = if (isDark) Color(0xFF1D2520) else Color(0xFFE0EBE4)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        weeks.forEach { week ->
            val ratio = (week.focusedMinutes / maxVal).coerceIn(0f, 1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = week.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(54.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(trackColor)
                ) {
                    if (ratio > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio.coerceAtLeast(0.05f))
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Brush.horizontalGradient(listOf(EmeraldAuroraTeal, EmeraldBright)))
                        )
                    }
                }
                Text(
                    text = "${week.focusedMinutes}m",
                    style = BadgeNumericStyle.copy(fontSize = 11.5.sp),
                    color = if (week.focusedMinutes > 0) EmeraldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(46.dp),
                    textAlign = TextAlign.End
                )
            }
        }
        if (weeks.all { it.focusedMinutes == 0 }) {
            Text(
                text = "Weekly trend bars update automatically as sessions complete.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthlyHeatmapVisualization(
    days: List<DayActivityPoint>,
    isDark: Boolean
) {
    val maxDay = (days.maxOfOrNull { it.focusedMinutes } ?: 0).coerceAtLeast(30).toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val rows = days.chunked(7)
        rows.forEach { weekRow ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                weekRow.forEach { day ->
                    val intensity = (day.focusedMinutes / maxDay).coerceIn(0f, 1f)
                    val cellBg = when {
                        day.focusedMinutes == 0 -> if (isDark) Color(0xFF17201B) else Color(0xFFE6EEE9)
                        intensity >= 0.7f -> EmeraldBright
                        intensity >= 0.35f -> EmeraldElectric.copy(alpha = 0.72f)
                        else -> EmeraldAuroraTeal.copy(alpha = 0.55f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(cellBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = day.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = if (day.focusedMinutes > 0) FontWeight.Bold else FontWeight.Normal,
                            color = if (intensity >= 0.6f) ObsidianInk else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "28-day intensity calendar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Less  ▪  ▪  ▪  More",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldBright
            )
        }
    }
}

@Composable
private fun FocusDistributionAndPatternsCard(analytics: ProductivityAnalyticsSummary) {
    val totalModeMinutes = (analytics.placementFocusMinutes + analytics.standardFocusMinutes).coerceAtLeast(1)
    val placementRatio = (analytics.placementFocusMinutes.toFloat() / totalModeMinutes.toFloat()).coerceIn(0f, 1f)
    LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Focus Distribution & Patterns",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            // Placement vs Standard split bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Placement (${analytics.placementFocusMinutes}m • ${analytics.placementCompletedCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBright
                    )
                    Text(
                        text = "Standard (${analytics.standardFocusMinutes}m • ${analytics.standardCompletedCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldPro
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0x22FFFFFF))
                ) {
                    if (analytics.placementFocusMinutes + analytics.standardFocusMinutes > 0) {
                        if (placementRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(placementRatio.coerceAtLeast(0.05f))
                                    .height(10.dp)
                                    .background(EmeraldBright)
                            )
                        }
                        val stdRatio = 1f - placementRatio
                        if (stdRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(stdRatio.coerceAtLeast(0.05f))
                                    .height(10.dp)
                                    .background(GoldPro)
                            )
                        }
                    }
                }
            }

            // Completion pattern metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PatternPill(label = "Avg / Longest", value = "${analytics.averageSessionMinutes}m / ${analytics.longestSessionMinutes}m")
                PatternPill(label = "Early Stops", value = "${analytics.incompleteSessionsCount}")
                PatternPill(label = "Peak Window", value = analytics.peakFocusWindow)
            }

            if (analytics.subjectBreakdown.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Focus by Subject / Task",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    analytics.subjectBreakdown.take(4).forEach { subject ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = subject.subjectLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = "${subject.focusedMinutes}m (${subject.completedSessions})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldBright
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PatternPill(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0x18FFFFFF),
        border = BorderStroke(1.dp, GlassBorderSubtle)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProductivityInsightsCard(
    insights: List<com.example.domain.analytics.ProductivityInsight>,
    onAskCoachClicked: () -> Unit
) {
    LiquidGlassCard(
        highlighted = true,
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = EmeraldBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Productivity Insights",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldElectric.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onAskCoachClicked() }
                ) {
                    Text(
                        text = "Ask Ekuu (Coach)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldBright,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            insights.forEach { insight ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x990D1812),
                    border = BorderStroke(
                        1.dp,
                        if (insight.isPositive) EmeraldElectric.copy(alpha = 0.28f) else RedInterrupted.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = insight.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (insight.isPositive) EmeraldBright else AmberWarning
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = insight.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

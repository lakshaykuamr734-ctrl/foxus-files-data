package com.example.domain.profile

import com.example.domain.analytics.ProductivityAnalyticsSummary
import com.example.domain.model.Achievement
import com.example.domain.model.FocusMode
import com.example.domain.model.FocusSession
import com.example.domain.model.ForestProgress
import com.example.domain.model.Tree
import com.example.domain.planner.PlannerStatsSummary
import com.example.domain.tree.SpeciesGrowthProgress
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage

data class ForestRankInfo(
    val level: Int,
    val title: String,
    val xpInCurrentLevel: Int,
    val xpPerLevel: Int = 200,
    val nextLevelTitle: String
) {
    val progressRatio: Float
        get() = (xpInCurrentLevel.toFloat() / xpPerLevel.toFloat()).coerceIn(0f, 1f)
}

data class TreeRewardStatus(
    val tree: TreeCatalogItem,
    val isOwned: Boolean,
    val isActive: Boolean,
    val stage: TreeGrowthStage,
    val completedMinutes: Int,
    val stageProgress: Float,
    val completedSessionsCount: Int
)

data class SanctuaryRewardBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val unlocked: Boolean,
    val progressText: String
)

data class GenuineRewardsSummary(
    val rank: ForestRankInfo,
    val ownedSpeciesCount: Int,
    val totalSpeciesCount: Int,
    val matureSpeciesCount: Int,
    val growingOrHigherSpeciesCount: Int,
    val speciesRewards: List<TreeRewardStatus>,
    val milestoneBadges: List<SanctuaryRewardBadge>
)

/**
 * Pure deterministic engine evaluating genuine Achievements and Sanctuary Rewards strictly
 * from real stored FocusSessions, Trees, ForestProgress, Study Planner items, and owned species.
 */
object ProfileRewardsEngine {

    fun resolveForestRank(progress: ForestProgress): ForestRankInfo {
        val level = progress.forestLevel.coerceAtLeast(1)
        val xpInLevel = progress.currentGrowth.coerceIn(0, 199)
        return ForestRankInfo(
            level = level,
            title = rankTitleForLevel(level),
            xpInCurrentLevel = xpInLevel,
            xpPerLevel = 200,
            nextLevelTitle = rankTitleForLevel(level + 1)
        )
    }

    fun rankTitleForLevel(level: Int): String = when {
        level >= 25 -> "Forest Legend"
        level >= 15 -> "Sanctuary Elder"
        level >= 10 -> "Ancient Keeper"
        level >= 6 -> "Woodland Guardian"
        level >= 3 -> "Canopy Caretaker"
        level >= 2 -> "Sprout Tender"
        else -> "Seedling Keeper"
    }

    /**
     * Evaluates an existing achievement catalog strictly against real stored metrics.
     * Unlocks happen ONLY when currentProgress >= targetProgress.
     */
    fun evaluateAchievements(
        existingCatalog: List<Achievement>,
        sessions: List<FocusSession>,
        trees: List<Tree>,
        progress: ForestProgress,
        speciesGrowthMap: Map<String, SpeciesGrowthProgress>,
        analytics: ProductivityAnalyticsSummary,
        plannerStats: PlannerStatsSummary,
        nowTimestamp: Long = System.currentTimeMillis()
    ): List<Achievement> {
        val completedSessions = sessions
            .filter { it.status == "COMPLETED" }
            .distinctBy { it.id.takeIf { id -> id > 0L } ?: "${it.startTime}_${it.sessionTreeId}" }

        val completedCount = maxOf(completedSessions.size, analytics.completedSessionsCount)
        val plantedTreesCount = maxOf(trees.size, progress.treeCount)
        val totalMinutes = maxOf(progress.totalFocusMinutes.toInt(), analytics.totalFocusMinutes.toInt())
        val bestStreak = maxOf(progress.bestStreakDays, progress.currentStreakDays)
        val placementCompletedCount = completedSessions.count { it.mode == FocusMode.PLACEMENT }
        val longestSingleMin = completedSessions.maxOfOrNull {
            val actMin = (it.actualDurationSeconds / 60L).toInt()
            if (actMin > 0) actMin else it.plannedDurationMinutes
        } ?: 0
        val maxSpeciesMins = speciesGrowthMap.values.maxOfOrNull { it.completedMinutes } ?: 0
        val weeklyFocusMins = analytics.weeklyFocusMinutes
        val completedTasks = plannerStats.completedTasks

        return existingCatalog.map { ach ->
            val measuredProgress = when (ach.id) {
                "first_tree" -> plantedTreesCount
                "first_session" -> completedCount
                "sessions_10" -> completedCount
                "one_hour", "five_hours", "ten_hours" -> totalMinutes
                "streak_3", "streak_7", "streak_30" -> bestStreak
                "trees_100" -> plantedTreesCount
                "first_placement", "placement_10" -> placementCompletedCount
                "deep_focus", "marathon_2h" -> longestSingleMin
                "stage_sprout", "stage_young", "stage_growing", "stage_mature" -> maxSpeciesMins
                "weekly_60", "weekly_300" -> weeklyFocusMins
                "first_task", "tasks_10" -> completedTasks
                else -> ach.currentProgress
            }

            val target = ach.targetProgress.coerceAtLeast(1)
            val effectiveProgress = if (ach.isUnlocked) {
                target
            } else {
                maxOf(ach.currentProgress, measuredProgress).coerceIn(0, target)
            }
            val nowUnlocked = ach.isUnlocked || effectiveProgress >= target
            ach.copy(
                currentProgress = effectiveProgress,
                isUnlocked = nowUnlocked,
                unlockedAt = when {
                    ach.isUnlocked -> ach.unlockedAt ?: nowTimestamp
                    nowUnlocked -> nowTimestamp
                    else -> null
                }
            )
        }
    }

    fun buildRewardsSummary(
        progress: ForestProgress,
        ownedTreeIds: Set<String>,
        activeTreeId: String,
        speciesGrowthMap: Map<String, SpeciesGrowthProgress>,
        achievements: List<Achievement>,
        analytics: ProductivityAnalyticsSummary,
        plannerStats: PlannerStatsSummary
    ): GenuineRewardsSummary {
        val rank = resolveForestRank(progress)
        val canonicalActiveId = TreeCatalog.findById(activeTreeId).id

        val speciesStatuses = TreeCatalog.ALL_TREES.map { catalogItem ->
            val isOwned = ownedTreeIds.contains(catalogItem.id)
            val growth = speciesGrowthMap[catalogItem.id] ?: SpeciesGrowthProgress(treeId = catalogItem.id)
            TreeRewardStatus(
                tree = catalogItem,
                isOwned = isOwned,
                isActive = canonicalActiveId == catalogItem.id,
                stage = growth.stage,
                completedMinutes = growth.completedMinutes,
                stageProgress = growth.stageProgress,
                completedSessionsCount = growth.completedSessionsCount
            )
        }

        val ownedOnly = speciesStatuses.filter { it.isOwned }
        val matureCount = ownedOnly.count { it.stage == TreeGrowthStage.MATURE }
        val growingOrHigher = ownedOnly.count { it.stage.stageNumber >= TreeGrowthStage.GROWING.stageNumber }
        val unlockedAchCount = achievements.count { it.isUnlocked }

        val badges = listOf(
            SanctuaryRewardBadge(
                id = "badge_rank",
                title = rank.title,
                subtitle = "Earned at Forest Level ${rank.level} (${progress.totalXP} XP)",
                unlocked = progress.totalXP > 0 || progress.forestLevel > 1,
                progressText = "${progress.totalXP} XP"
            ),
            SanctuaryRewardBadge(
                id = "badge_mature",
                title = "Mature Canopy Grower",
                subtitle = "Grow any owned species to Stage 5 Maturity (110+ min)",
                unlocked = matureCount >= 1,
                progressText = "$matureCount mature"
            ),
            SanctuaryRewardBadge(
                id = "badge_consistency",
                title = "Steady Study Rhythm",
                subtitle = "Build at least a 3-day focus streak",
                unlocked = maxOf(progress.bestStreakDays, progress.currentStreakDays) >= 3,
                progressText = "${maxOf(progress.bestStreakDays, progress.currentStreakDays)}/3 days"
            ),
            SanctuaryRewardBadge(
                id = "badge_scholar",
                title = "Planner & Focus Sync",
                subtitle = "Complete a focus session and 1+ Study Planner task",
                unlocked = analytics.completedSessionsCount >= 1 && plannerStats.completedTasks >= 1,
                progressText = "${analytics.completedSessionsCount}s · ${plannerStats.completedTasks}t"
            ),
            SanctuaryRewardBadge(
                id = "badge_achievements",
                title = "Milestone Collector",
                subtitle = "Unlock 5 or more genuine achievements",
                unlocked = unlockedAchCount >= 5,
                progressText = "$unlockedAchCount/${achievements.size.coerceAtLeast(1)}"
            )
        )

        return GenuineRewardsSummary(
            rank = rank,
            ownedSpeciesCount = ownedOnly.size,
            totalSpeciesCount = TreeCatalog.ALL_TREES.size,
            matureSpeciesCount = matureCount,
            growingOrHigherSpeciesCount = growingOrHigher,
            speciesRewards = speciesStatuses,
            milestoneBadges = badges
        )
    }
}

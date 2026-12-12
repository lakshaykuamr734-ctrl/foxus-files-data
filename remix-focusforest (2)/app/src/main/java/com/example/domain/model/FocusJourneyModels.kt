package com.example.domain.model

enum class JourneyMetricType {
    TREES_COUNT,
    COMPLETED_SESSIONS_COUNT,
    TOTAL_MINUTES,
    STREAK_DAYS
}

data class FocusJourneyMilestone(
    val id: String,
    val title: String,
    val requirementDescription: String,
    val inspirationalMessage: String,
    val narrativeDetail: String,
    val metricType: JourneyMetricType,
    val targetValue: Int,
    val currentProgress: Int,
    val isAchieved: Boolean,
    val achievedAt: Long? = null,
    val iconKey: String = "eco"
) {
    val progressRatio: Float
        get() = if (targetValue <= 0) 1f else (currentProgress.toFloat() / targetValue.toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressRatio * 100).toInt()
}

data class FocusJourneyState(
    val completedTreesCount: Int = 0,
    val completedSessionsCount: Int = 0,
    val totalFocusMinutes: Long = 0L,
    val currentStreakDays: Int = 0,
    val currentMilestone: FocusJourneyMilestone? = null,
    val milestones: List<FocusJourneyMilestone> = emptyList(),
    val totalMilestonesCount: Int = 0,
    val achievedMilestonesCount: Int = 0
) {
    val overallProgressPercent: Int
        get() = if (totalMilestonesCount == 0) 0 else ((achievedMilestonesCount.toFloat() / totalMilestonesCount.toFloat()) * 100).toInt()
}

object FocusJourneyEngine {

    /**
     * Builds the complete Focus Journey state using REAL persisted Forest trees and completed sessions.
     * Incomplete/interrupted sessions are strictly excluded from completed counts.
     */
    fun buildJourneyState(
        trees: List<Tree>,
        sessions: List<FocusSession>,
        progress: ForestProgress
    ): FocusJourneyState {
        // Strictly consider only completed sessions
        val completedSessions = sessions.filter { it.status == "COMPLETED" }
        val completedSessionsCount = completedSessions.size

        // Existing Forest tree count should match Journey's completed-tree progress
        val completedTreesCount = maxOf(trees.size, progress.treeCount)

        val totalMinutes = progress.totalFocusMinutes.coerceAtLeast(
            completedSessions.sumOf { it.plannedDurationMinutes.toLong() }
        )
        val streakDays = progress.currentStreakDays

        val milestones = listOf(
            FocusJourneyMilestone(
                id = "journey_tree_1",
                title = "The First Seedling",
                requirementDescription = "Plant your first completed forest tree",
                inspirationalMessage = "You planted your first tree.",
                narrativeDetail = "Every vast forest begins with a single moment of quiet dedication.",
                metricType = JourneyMetricType.TREES_COUNT,
                targetValue = 1,
                currentProgress = completedTreesCount.coerceAtMost(1),
                isAchieved = completedTreesCount >= 1,
                achievedAt = trees.firstOrNull()?.completedAt,
                iconKey = "park"
            ),
            FocusJourneyMilestone(
                id = "journey_sessions_3",
                title = "Finding the Rhythm",
                requirementDescription = "Complete 3 focus sessions",
                inspirationalMessage = "You kept showing up.",
                narrativeDetail = "Consistency takes root in gentle repetition. Three moments of dedicated calm.",
                metricType = JourneyMetricType.COMPLETED_SESSIONS_COUNT,
                targetValue = 3,
                currentProgress = completedSessionsCount.coerceAtMost(3),
                isAchieved = completedSessionsCount >= 3,
                achievedAt = completedSessions.getOrNull(2)?.endTime,
                iconKey = "schedule"
            ),
            FocusJourneyMilestone(
                id = "journey_sessions_7",
                title = "Rooted Practice",
                requirementDescription = "Complete 7 focus sessions",
                inspirationalMessage = "Habit becomes second nature.",
                narrativeDetail = "Seven sessions of intentional stillness. Your focus grows deeper and more natural.",
                metricType = JourneyMetricType.COMPLETED_SESSIONS_COUNT,
                targetValue = 7,
                currentProgress = completedSessionsCount.coerceAtMost(7),
                isAchieved = completedSessionsCount >= 7,
                achievedAt = completedSessions.getOrNull(6)?.endTime,
                iconKey = "eco"
            ),
            FocusJourneyMilestone(
                id = "journey_trees_10",
                title = "Young Grove",
                requirementDescription = "Grow 10 completed trees in your forest",
                inspirationalMessage = "Your forest is growing.",
                narrativeDetail = "Ten thriving trees stand proud in your forest sanctuary, living proof of your persistence.",
                metricType = JourneyMetricType.TREES_COUNT,
                targetValue = 10,
                currentProgress = completedTreesCount.coerceAtMost(10),
                isAchieved = completedTreesCount >= 10,
                achievedAt = trees.getOrNull(9)?.completedAt,
                iconKey = "nature"
            ),
            FocusJourneyMilestone(
                id = "journey_trees_20",
                title = "Deep Canopy",
                requirementDescription = "Grow 20 completed trees in your forest",
                inspirationalMessage = "Deep roots, branching wide.",
                narrativeDetail = "Twenty living trees canopying your mind. A shelter of serene productivity.",
                metricType = JourneyMetricType.TREES_COUNT,
                targetValue = 20,
                currentProgress = completedTreesCount.coerceAtMost(20),
                isAchieved = completedTreesCount >= 20,
                achievedAt = trees.getOrNull(19)?.completedAt,
                iconKey = "nature_people"
            ),
            FocusJourneyMilestone(
                id = "journey_sessions_30",
                title = "Forest Practitioner",
                requirementDescription = "Complete 30 focus sessions",
                inspirationalMessage = "Mastery through gentle persistence.",
                narrativeDetail = "Thirty focus sessions completed. Mindful presence has become an enduring habit.",
                metricType = JourneyMetricType.COMPLETED_SESSIONS_COUNT,
                targetValue = 30,
                currentProgress = completedSessionsCount.coerceAtMost(30),
                isAchieved = completedSessionsCount >= 30,
                achievedAt = completedSessions.getOrNull(29)?.endTime,
                iconKey = "workspace_premium"
            ),
            FocusJourneyMilestone(
                id = "journey_trees_50",
                title = "Flourishing Woodland",
                requirementDescription = "Grow 50 completed trees in your forest",
                inspirationalMessage = "A living ecosystem of calm.",
                narrativeDetail = "Fifty trees rustling in harmony. A monumental testament to continuous growth.",
                metricType = JourneyMetricType.TREES_COUNT,
                targetValue = 50,
                currentProgress = completedTreesCount.coerceAtMost(50),
                isAchieved = completedTreesCount >= 50,
                achievedAt = trees.getOrNull(49)?.completedAt,
                iconKey = "forest"
            ),
            FocusJourneyMilestone(
                id = "journey_trees_100",
                title = "Ancient Sanctuary",
                requirementDescription = "Grow 100 completed trees in your forest",
                inspirationalMessage = "A monument of mindful presence.",
                narrativeDetail = "One hundred living trees. An evergreen sanctuary built one breath, one minute, one tree at a time.",
                metricType = JourneyMetricType.TREES_COUNT,
                targetValue = 100,
                currentProgress = completedTreesCount.coerceAtMost(100),
                isAchieved = completedTreesCount >= 100,
                achievedAt = trees.getOrNull(99)?.completedAt,
                iconKey = "stars"
            )
        )

        val achievedCount = milestones.count { it.isAchieved }
        // The active milestone is the first unachieved one, or the last one if all are achieved
        val currentMilestone = milestones.firstOrNull { !it.isAchieved } ?: milestones.lastOrNull()

        return FocusJourneyState(
            completedTreesCount = completedTreesCount,
            completedSessionsCount = completedSessionsCount,
            totalFocusMinutes = totalMinutes,
            currentStreakDays = streakDays,
            currentMilestone = currentMilestone,
            milestones = milestones,
            totalMilestonesCount = milestones.size,
            achievedMilestonesCount = achievedCount
        )
    }
}

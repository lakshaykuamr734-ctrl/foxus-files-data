package com.example.domain.analytics

import com.example.domain.model.FocusMode
import com.example.domain.model.FocusSession
import com.example.domain.planner.PlannerStatsSummary
import com.example.domain.tree.TreeGrowthProgressionEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DayActivityPoint(
    val dateKey: String,
    val shortLabel: String,
    val focusedMinutes: Int,
    val completedSessions: Int
)

data class WeekTrendPoint(
    val label: String,
    val focusedMinutes: Int,
    val completedSessions: Int
)

data class SubjectFocusMetric(
    val subjectLabel: String,
    val focusedMinutes: Int,
    val completedSessions: Int
)

data class ProductivityInsight(
    val title: String,
    val detail: String,
    val isPositive: Boolean = true
)

data class ProductivityAnalyticsSummary(
    val totalFocusMinutes: Long = 0L,
    val completedSessionsCount: Int = 0,
    val incompleteSessionsCount: Int = 0,
    val todayFocusMinutes: Int = 0,
    val weeklyFocusMinutes: Int = 0,
    val previousWeekFocusMinutes: Int = 0,
    val weeklyTrendDeltaPercent: Int? = null,
    val monthlyFocusMinutes: Int = 0,
    val activeDaysLast7: Int = 0,
    val activeDaysLast30: Int = 0,
    val studyConsistencyPercent: Int = 0,
    val completionRatePercent: Int = 0,
    val averageSessionMinutes: Int = 0,
    val longestSessionMinutes: Int = 0,
    val placementCompletedCount: Int = 0,
    val placementFocusMinutes: Int = 0,
    val standardCompletedCount: Int = 0,
    val standardFocusMinutes: Int = 0,
    val peakFocusWindow: String = "Not enough data",
    val completedTasksCount: Int = 0,
    val totalTasksCount: Int = 0,
    val dailyActivity7Days: List<DayActivityPoint> = emptyList(),
    val weeklyTrends4Weeks: List<WeekTrendPoint> = emptyList(),
    val monthlyActivity28Days: List<DayActivityPoint> = emptyList(),
    val subjectBreakdown: List<SubjectFocusMetric> = emptyList(),
    val insights: List<ProductivityInsight> = emptyList()
)

/**
 * Pure, deterministic analytics & insights calculator strictly backed by persisted
 * [FocusSession] records and [PlannerStatsSummary]. Never fabricates sessions or stats.
 */
object FocusAnalyticsEngine {

    private const val DAY_MS = 86_400_000L

    fun buildAnalytics(
        sessions: List<FocusSession>,
        plannerStats: PlannerStatsSummary,
        nowTimestamp: Long = System.currentTimeMillis()
    ): ProductivityAnalyticsSummary {
        // Deduplicate strictly by id (or startTime+status signature if id == 0)
        val deduplicatedAll = deduplicateAllSessions(sessions)
        val completed = deduplicatedAll.filter { it.status.equals("COMPLETED", ignoreCase = true) }
        val incomplete = deduplicatedAll.filter {
            it.status.equals("INTERRUPTED", ignoreCase = true) ||
                it.status.equals("CANCELLED", ignoreCase = true)
        }

        val completedMinutesBySession = completed.associate {
            it.id to TreeGrowthProgressionEngine.calculateGenuineSessionMinutes(it)
        }
        val totalFocusMin = completed.sumOf { (completedMinutesBySession[it.id] ?: 0).toLong() }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val weekdayFormat = SimpleDateFormat("EEE", Locale.US)

        // Build contiguous 30-day calendar keys ending today
        val dayKeys30 = ArrayList<String>(30)
        val dayShortLabels30 = ArrayList<String>(30)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowTimestamp
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tempCal = cal.clone() as Calendar
        tempCal.add(Calendar.DAY_OF_YEAR, -29)
        for (i in 0 until 30) {
            dayKeys30.add(dateFormat.format(tempCal.time))
            dayShortLabels30.add(weekdayFormat.format(tempCal.time).take(3))
            tempCal.add(Calendar.DAY_OF_YEAR, 1)
        }

        val minutesPerDay = HashMap<String, Int>()
        val sessionsPerDay = HashMap<String, Int>()
        for (session in completed) {
            val ts = if (session.endTime > 0L) session.endTime else session.startTime
            if (ts <= 0L) continue
            val key = dateFormat.format(Date(ts))
            val mins = completedMinutesBySession[session.id] ?: 0
            minutesPerDay[key] = (minutesPerDay[key] ?: 0) + mins
            sessionsPerDay[key] = (sessionsPerDay[key] ?: 0) + 1
        }

        val todayKey = dayKeys30.last()
        val todayMinutes = minutesPerDay[todayKey] ?: 0

        val last7Days = (23..29).map { idx ->
            val key = dayKeys30[idx]
            DayActivityPoint(
                dateKey = key,
                shortLabel = dayShortLabels30[idx].take(1),
                focusedMinutes = minutesPerDay[key] ?: 0,
                completedSessions = sessionsPerDay[key] ?: 0
            )
        }
        val last28Days = (2..29).map { idx ->
            val key = dayKeys30[idx]
            DayActivityPoint(
                dateKey = key,
                shortLabel = key.takeLast(2),
                focusedMinutes = minutesPerDay[key] ?: 0,
                completedSessions = sessionsPerDay[key] ?: 0
            )
        }

        val weeklyMinutes = last7Days.sumOf { it.focusedMinutes }
        val prev7DaysMinutes = (16..22).sumOf { idx -> minutesPerDay[dayKeys30[idx]] ?: 0 }
        val monthlyMinutes = dayKeys30.sumOf { key -> minutesPerDay[key] ?: 0 }

        val activeDaysLast7 = last7Days.count { it.focusedMinutes > 0 }
        val activeDaysLast30 = dayKeys30.count { (minutesPerDay[it] ?: 0) > 0 }
        val consistencyPercent = ((activeDaysLast30.toFloat() / 30f) * 100f).roundToInt().coerceIn(0, 100)

        val totalAttempted = completed.size + incomplete.size
        val completionRate = if (totalAttempted > 0) {
            ((completed.size.toFloat() / totalAttempted.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else 0

        val avgMinutes = if (completed.isNotEmpty()) {
            (totalFocusMin.toFloat() / completed.size.toFloat()).roundToInt()
        } else 0
        val longestMinutes = completed.maxOfOrNull { completedMinutesBySession[it.id] ?: 0 } ?: 0

        val placementSessions = completed.filter { it.mode == FocusMode.PLACEMENT }
        val standardSessions = completed.filter { it.mode == FocusMode.STANDARD }
        val placementMinutes = placementSessions.sumOf { completedMinutesBySession[it.id] ?: 0 }
        val standardMinutes = standardSessions.sumOf { completedMinutesBySession[it.id] ?: 0 }

        // 4 contiguous 7-day buckets ending today (28 days)
        val weeklyTrends4 = listOf(
            buildWeekBucket("3w ago", dayKeys30.subList(2, 9), minutesPerDay, sessionsPerDay),
            buildWeekBucket("2w ago", dayKeys30.subList(9, 16), minutesPerDay, sessionsPerDay),
            buildWeekBucket("Last wk", dayKeys30.subList(16, 23), minutesPerDay, sessionsPerDay),
            buildWeekBucket("This wk", dayKeys30.subList(23, 30), minutesPerDay, sessionsPerDay)
        )

        val weeklyDelta = if (prev7DaysMinutes > 0) {
            (((weeklyMinutes - prev7DaysMinutes).toFloat() / prev7DaysMinutes.toFloat()) * 100f).roundToInt()
        } else null

        val peakWindow = computePeakFocusWindow(completed)

        // Subject / task breakdown from genuine stored session.note tags
        val subjectMap = LinkedHashMap<String, Pair<Int, Int>>()
        for (session in completed) {
            val tag = session.note.trim()
            if (tag.isNotBlank()) {
                val mins = completedMinutesBySession[session.id] ?: 0
                val prev = subjectMap[tag] ?: (0 to 0)
                subjectMap[tag] = (prev.first + mins) to (prev.second + 1)
            }
        }
        val subjectBreakdown = subjectMap.entries
            .map { SubjectFocusMetric(it.key, it.value.first, it.value.second) }
            .sortedByDescending { it.focusedMinutes }

        val insights = buildGenuineInsights(
            completed = completed,
            incompleteCount = incomplete.size,
            weeklyMinutes = weeklyMinutes,
            prevWeekMinutes = prev7DaysMinutes,
            activeDaysLast7 = activeDaysLast7,
            completionRate = completionRate,
            peakWindow = peakWindow,
            plannerStats = plannerStats
        )

        return ProductivityAnalyticsSummary(
            totalFocusMinutes = totalFocusMin,
            completedSessionsCount = completed.size,
            incompleteSessionsCount = incomplete.size,
            todayFocusMinutes = todayMinutes,
            weeklyFocusMinutes = weeklyMinutes,
            previousWeekFocusMinutes = prev7DaysMinutes,
            weeklyTrendDeltaPercent = weeklyDelta,
            monthlyFocusMinutes = monthlyMinutes,
            activeDaysLast7 = activeDaysLast7,
            activeDaysLast30 = activeDaysLast30,
            studyConsistencyPercent = consistencyPercent,
            completionRatePercent = completionRate,
            averageSessionMinutes = avgMinutes,
            longestSessionMinutes = longestMinutes,
            placementCompletedCount = placementSessions.size,
            placementFocusMinutes = placementMinutes,
            standardCompletedCount = standardSessions.size,
            standardFocusMinutes = standardMinutes,
            peakFocusWindow = peakWindow,
            completedTasksCount = plannerStats.completedTasks,
            totalTasksCount = plannerStats.totalTasks,
            dailyActivity7Days = last7Days,
            weeklyTrends4Weeks = weeklyTrends4,
            monthlyActivity28Days = last28Days,
            subjectBreakdown = subjectBreakdown,
            insights = insights
        )
    }

    fun deduplicateAllSessions(sessions: List<FocusSession>): List<FocusSession> {
        val seen = HashSet<String>(sessions.size)
        val result = ArrayList<FocusSession>(sessions.size)
        for (session in sessions) {
            val key = if (session.id > 0L) {
                "id:${session.id}"
            } else {
                "sig:${session.startTime}:${session.status}:${session.sessionTreeId}"
            }
            if (seen.add(key)) {
                result.add(session)
            }
        }
        return result
    }

    private fun buildWeekBucket(
        label: String,
        keys: List<String>,
        minutesPerDay: Map<String, Int>,
        sessionsPerDay: Map<String, Int>
    ): WeekTrendPoint {
        return WeekTrendPoint(
            label = label,
            focusedMinutes = keys.sumOf { minutesPerDay[it] ?: 0 },
            completedSessions = keys.sumOf { sessionsPerDay[it] ?: 0 }
        )
    }

    private fun computePeakFocusWindow(completed: List<FocusSession>): String {
        if (completed.isEmpty()) return "No data yet"
        var morning = 0
        var afternoon = 0
        var evening = 0
        var night = 0
        val cal = Calendar.getInstance()
        for (session in completed) {
            if (session.startTime <= 0L) continue
            cal.timeInMillis = session.startTime
            val mins = TreeGrowthProgressionEngine.calculateGenuineSessionMinutes(session)
            when (cal.get(Calendar.HOUR_OF_DAY)) {
                in 5..11 -> morning += mins
                in 12..16 -> afternoon += mins
                in 17..20 -> evening += mins
                else -> night += mins
            }
        }
        val top = maxOf(morning, afternoon, evening, night)
        if (top == 0) return "No data yet"
        return when (top) {
            morning -> "Morning (5am–12pm)"
            afternoon -> "Afternoon (12pm–5pm)"
            evening -> "Evening (5pm–9pm)"
            else -> "Night (9pm–5am)"
        }
    }

    private fun buildGenuineInsights(
        completed: List<FocusSession>,
        incompleteCount: Int,
        weeklyMinutes: Int,
        prevWeekMinutes: Int,
        activeDaysLast7: Int,
        completionRate: Int,
        peakWindow: String,
        plannerStats: PlannerStatsSummary
    ): List<ProductivityInsight> {
        if (completed.isEmpty() && incompleteCount == 0) {
            return listOf(
                ProductivityInsight(
                    title = "Ready to start your baseline",
                    detail = "Complete your first focus session so FoXus can measure your real focus rhythm, peak hours, and consistency.",
                    isPositive = true
                )
            )
        }

        val list = ArrayList<ProductivityInsight>(4)

        if (completed.isNotEmpty()) {
            val deltaText = when {
                prevWeekMinutes > 0 && weeklyMinutes > prevWeekMinutes -> {
                    val pct = (((weeklyMinutes - prevWeekMinutes).toFloat() / prevWeekMinutes.toFloat()) * 100f).roundToInt()
                    "Up $pct% compared to last week (${weeklyMinutes}m vs ${prevWeekMinutes}m)."
                }
                prevWeekMinutes > 0 && weeklyMinutes < prevWeekMinutes -> {
                    val pct = (((prevWeekMinutes - weeklyMinutes).toFloat() / prevWeekMinutes.toFloat()) * 100f).roundToInt()
                    "Down $pct% from last week (${weeklyMinutes}m vs ${prevWeekMinutes}m). Try scheduling one short Pomodoro block today."
                }
                else -> "You focused ${weeklyMinutes}m across $activeDaysLast7 of the last 7 days."
            }
            list.add(
                ProductivityInsight(
                    title = if (activeDaysLast7 >= 4) "Strong 7-day study rhythm" else "7-day focus activity",
                    detail = deltaText,
                    isPositive = prevWeekMinutes == 0 || weeklyMinutes >= prevWeekMinutes
                )
            )
        }

        if (completed.size + incompleteCount > 0) {
            list.add(
                ProductivityInsight(
                    title = if (completionRate >= 80) "High session follow-through ($completionRate%)" else "Session completion rate: $completionRate%",
                    detail = if (completionRate >= 80) {
                        "${completed.size} completed vs $incompleteCount ended early. Your pacing matches your session durations well."
                    } else {
                        "$incompleteCount session(s) were interrupted or cancelled early. Shortening blocks to 20–25m can improve completion."
                    },
                    isPositive = completionRate >= 70
                )
            )
        }

        if (peakWindow != "No data yet") {
            list.add(
                ProductivityInsight(
                    title = "Best focus window: $peakWindow",
                    detail = "Most of your completed focus minutes happen in the $peakWindow window — reserve tough chapters or tasks for this slot.",
                    isPositive = true
                )
            )
        }

        if (plannerStats.totalTasks > 0 || plannerStats.upcomingExamsCount > 0) {
            val detail = buildString {
                if (plannerStats.totalTasks > 0) {
                    append("${plannerStats.completedTasks}/${plannerStats.totalTasks} Study Planner tasks completed (${plannerStats.taskCompletionPercent}%).")
                }
                plannerStats.nextExamTitle?.let { exam ->
                    val days = plannerStats.nextExamDaysLeft ?: 0
                    val whenLabel = if (days == 0) "today" else if (days == 1) "tomorrow" else "in ${days}d"
                    if (isNotEmpty()) append(" ")
                    append("Upcoming exam \"$exam\" is $whenLabel.")
                }
            }
            list.add(
                ProductivityInsight(
                    title = "Study Planner alignment",
                    detail = detail,
                    isPositive = plannerStats.pendingTasks == 0 || (plannerStats.nextExamDaysLeft ?: 99) > 3
                )
            )
        }

        return list
    }
}

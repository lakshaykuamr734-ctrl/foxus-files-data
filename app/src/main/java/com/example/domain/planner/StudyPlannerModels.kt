package com.example.domain.planner

import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class PlannerViewMode(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class StudyTaskCategory(val key: String, val label: String) {
    TASK("TASK", "Study Task"),
    ASSIGNMENT("ASSIGNMENT", "Assignment"),
    HOMEWORK("HOMEWORK", "Homework"),
    DEADLINE("DEADLINE", "Deadline");

    companion object {
        fun fromKey(key: String): StudyTaskCategory {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TASK
        }
    }
}

enum class StudyPriority(val key: String, val label: String, val weight: Int) {
    HIGH("HIGH", "High", 0),
    MEDIUM("MEDIUM", "Medium", 1),
    LOW("LOW", "Low", 2);

    companion object {
        fun fromKey(key: String): StudyPriority {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: MEDIUM
        }
    }
}

data class CalendarDayCell(
    val dateKey: String,
    val dayOfMonth: Int,
    val isCurrentMonth: Boolean,
    val isToday: Boolean
)

data class PlannerStatsSummary(
    val totalSubjects: Int = 0,
    val totalChapters: Int = 0,
    val completedChapters: Int = 0,
    val totalTasks: Int = 0,
    val completedTasks: Int = 0,
    val pendingTasks: Int = 0,
    val overdueTasks: Int = 0,
    val upcomingDeadlinesCount: Int = 0,
    val upcomingExamsCount: Int = 0,
    val nextExamTitle: String? = null,
    val nextExamDaysLeft: Int? = null,
    val activeSchedulesCount: Int = 0
) {
    val taskCompletionPercent: Int
        get() = if (totalTasks == 0) 0 else ((completedTasks.toFloat() / totalTasks.toFloat()) * 100f).toInt()

    val chapterCompletionPercent: Int
        get() = if (totalChapters == 0) 0 else ((completedChapters.toFloat() / totalChapters.toFloat()) * 100f).toInt()
}

object StudyPlannerEngine {
    private fun newKeyFormatter(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
        return newKeyFormatter().format(Date(nowMs))
    }

    fun parseDateKeyToCalendar(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parts = dateKey.split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null) {
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, (m - 1).coerceIn(0, 11))
                cal.set(Calendar.DAY_OF_MONTH, d.coerceIn(1, 31))
            }
        }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun formatCalendarToKey(cal: Calendar): String {
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val cal = parseDateKeyToCalendar(dateKey)
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return formatCalendarToKey(cal)
    }

    fun formatDisplayDate(dateKey: String, todayKey: String = todayDateKey()): String {
        if (dateKey == todayKey) return "Today"
        if (dateKey == shiftDateKey(todayKey, 1)) return "Tomorrow"
        if (dateKey == shiftDateKey(todayKey, -1)) return "Yesterday"
        val cal = parseDateKeyToCalendar(dateKey)
        return SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(cal.time)
    }

    fun formatMonthHeader(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun weekDateKeys(anchorDateKey: String): List<String> {
        val cal = parseDateKeyToCalendar(anchorDateKey)
        cal.firstDayOfWeek = Calendar.MONDAY
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val diffToMon = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
        cal.add(Calendar.DAY_OF_YEAR, diffToMon)
        return (0..6).map { offset ->
            val dayCal = cal.clone() as Calendar
            dayCal.add(Calendar.DAY_OF_YEAR, offset)
            formatCalendarToKey(dayCal)
        }
    }

    fun shortWeekdayTag(dateKey: String): String {
        val cal = parseDateKeyToCalendar(dateKey)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> "Sun"
        }
    }

    fun monthGridDays(year: Int, monthZeroBased: Int, todayKey: String = todayDateKey()): List<CalendarDayCell> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstDow = cal.get(Calendar.DAY_OF_WEEK)
        val leadingEmpty = if (firstDow == Calendar.SUNDAY) 6 else (firstDow - Calendar.MONDAY)
        cal.add(Calendar.DAY_OF_YEAR, -leadingEmpty)

        return (0 until 42).map { _ ->
            val key = formatCalendarToKey(cal)
            val cell = CalendarDayCell(
                dateKey = key,
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                isCurrentMonth = cal.get(Calendar.MONTH) == monthZeroBased,
                isToday = key == todayKey
            )
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cell
        }
    }

    fun daysUntil(targetDateKey: String, fromDateKey: String = todayDateKey()): Int {
        val targetCal = parseDateKeyToCalendar(targetDateKey)
        val fromCal = parseDateKeyToCalendar(fromDateKey)
        val diffMs = targetCal.timeInMillis - fromCal.timeInMillis
        return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun formatCountdownLabel(daysLeft: Int): String {
        return when {
            daysLeft < 0 -> "${-daysLeft}d ago"
            daysLeft == 0 -> "Today"
            daysLeft == 1 -> "Tomorrow"
            else -> "In ${daysLeft}d"
        }
    }

    fun sortTasksForPlanner(tasks: List<StudyTaskEntity>): List<StudyTaskEntity> {
        return tasks.sortedWith(
            compareBy<StudyTaskEntity> { it.isCompleted }
                .thenBy { it.dueDateKey }
                .thenBy { StudyPriority.fromKey(it.priority).weight }
                .thenByDescending { it.id }
        )
    }

    fun scheduleAppliesToDate(schedule: FocusScheduleEntity, dateKey: String): Boolean {
        if (!schedule.isEnabled) return false
        if (schedule.scheduledDateKey.isNotBlank()) {
            return schedule.scheduledDateKey.trim() == dateKey.trim()
        }
        val dayTag = shortWeekdayTag(dateKey)
        return schedule.daysOfWeek
            .split(",")
            .map { it.trim() }
            .any { it.equals(dayTag, ignoreCase = true) || it.equals("Daily", ignoreCase = true) }
    }

    fun buildSummary(
        subjects: List<StudySubjectEntity>,
        chapters: List<StudyChapterEntity>,
        tasks: List<StudyTaskEntity>,
        exams: List<StudyExamEntity>,
        schedules: List<FocusScheduleEntity>,
        todayKey: String = todayDateKey()
    ): PlannerStatsSummary {
        val completedTasksCount = tasks.count { it.isCompleted }
        val pendingTasksCount = tasks.count { !it.isCompleted }
        val overdueTasksCount = tasks.count { !it.isCompleted && it.dueDateKey < todayKey }
        val upcomingDeadlines = tasks.count {
            !it.isCompleted &&
                (it.category.equals("DEADLINE", ignoreCase = true) || it.category.equals("ASSIGNMENT", ignoreCase = true)) &&
                it.dueDateKey >= todayKey
        }
        val upcomingExams = exams
            .filter { !it.isCompleted && it.examDateKey >= todayKey }
            .sortedBy { it.examDateKey }
        val nextExam = upcomingExams.firstOrNull()
        val nextExamDays = nextExam?.let { daysUntil(it.examDateKey, todayKey) }

        return PlannerStatsSummary(
            totalSubjects = subjects.size,
            totalChapters = chapters.size,
            completedChapters = chapters.count { it.isCompleted },
            totalTasks = tasks.size,
            completedTasks = completedTasksCount,
            pendingTasks = pendingTasksCount,
            overdueTasks = overdueTasksCount,
            upcomingDeadlinesCount = upcomingDeadlines,
            upcomingExamsCount = upcomingExams.size,
            nextExamTitle = nextExam?.title,
            nextExamDaysLeft = nextExamDays,
            activeSchedulesCount = schedules.count { it.isEnabled }
        )
    }
}

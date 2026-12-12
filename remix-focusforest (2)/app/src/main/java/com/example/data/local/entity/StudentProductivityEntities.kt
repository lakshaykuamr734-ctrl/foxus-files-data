package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "focus_schedules")
data class FocusScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectTag: String = "Deep Study",
    val startHour: Int = 9,
    val startMinute: Int = 0,
    val durationMinutes: Int = 45,
    val daysOfWeek: String = "Mon,Tue,Wed,Thu,Fri",
    val scheduledDateKey: String = "", // Empty = repeat weekly on daysOfWeek; non-empty YYYY-MM-DD = exact date alarm
    val mode: String = "PLACEMENT",
    val timerProfile: String = "STANDARD", // STANDARD, POMODORO, CUSTOM
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "focus_groups")
data class FocusGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val inviteCode: String,
    val dailyGoalMinutes: Int = 60,
    val memberCount: Int = 1,
    val isJoined: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "block_rules")
data class BlockRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appName: String,
    val category: String = "Social",
    val dailyLimitMinutes: Int = 30,
    val isBlockedDuringFocus: Boolean = true,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_subjects")
data class StudySubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long = 0xFF8DEB75,
    val targetWeeklyMinutes: Int = 180,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_chapters")
data class StudyChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val title: String,
    val estimatedMinutes: Int = 45,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_tasks")
data class StudyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val category: String = "TASK", // TASK, ASSIGNMENT, HOMEWORK, DEADLINE
    val subjectId: Long = 0L,
    val subjectName: String = "General",
    val chapterId: Long = 0L,
    val chapterTitle: String = "",
    val dueDateKey: String, // YYYY-MM-DD
    val dueTimeText: String = "",
    val priority: String = "MEDIUM", // HIGH, MEDIUM, LOW
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "study_exams")
data class StudyExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long = 0L,
    val subjectName: String,
    val examDateKey: String, // YYYY-MM-DD
    val examTimeText: String = "09:00",
    val locationOrNotes: String = "",
    val priority: String = "HIGH", // HIGH, MEDIUM, LOW
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_coach_messages")
data class AiCoachMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

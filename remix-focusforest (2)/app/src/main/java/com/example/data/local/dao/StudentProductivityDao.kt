package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AiCoachMessageEntity
import com.example.data.local.entity.BlockRuleEntity
import com.example.data.local.entity.FocusGroupEntity
import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentProductivityDao {
    // Schedules
    @Query("SELECT * FROM focus_schedules ORDER BY startHour ASC, startMinute ASC, id DESC")
    fun getAllSchedulesFlow(): Flow<List<FocusScheduleEntity>>

    @Query("SELECT * FROM focus_schedules WHERE isEnabled = 1")
    suspend fun getEnabledSchedulesSync(): List<FocusScheduleEntity>

    @Query("SELECT * FROM focus_schedules WHERE id = :id LIMIT 1")
    suspend fun findScheduleById(id: Long): FocusScheduleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: FocusScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: FocusScheduleEntity)

    @Delete
    suspend fun deleteSchedule(schedule: FocusScheduleEntity)

    // Groups
    @Query("SELECT * FROM focus_groups ORDER BY createdAt DESC")
    fun getAllGroupsFlow(): Flow<List<FocusGroupEntity>>

    @Query("SELECT * FROM focus_groups WHERE inviteCode = :code LIMIT 1")
    suspend fun findGroupByCode(code: String): FocusGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: FocusGroupEntity): Long

    @Update
    suspend fun updateGroup(group: FocusGroupEntity)

    @Delete
    suspend fun deleteGroup(group: FocusGroupEntity)

    // Block Rules
    @Query("SELECT * FROM block_rules ORDER BY createdAt DESC")
    fun getAllBlockRulesFlow(): Flow<List<BlockRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockRule(rule: BlockRuleEntity): Long

    @Update
    suspend fun updateBlockRule(rule: BlockRuleEntity)

    @Delete
    suspend fun deleteBlockRule(rule: BlockRuleEntity)

    // Study Subjects
    @Query("SELECT * FROM study_subjects ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun getAllSubjectsFlow(): Flow<List<StudySubjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: StudySubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: StudySubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: StudySubjectEntity)

    // Study Chapters
    @Query("SELECT * FROM study_chapters ORDER BY subjectId ASC, id ASC")
    fun getAllChaptersFlow(): Flow<List<StudyChapterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: StudyChapterEntity): Long

    @Update
    suspend fun updateChapter(chapter: StudyChapterEntity)

    @Delete
    suspend fun deleteChapter(chapter: StudyChapterEntity)

    @Query("DELETE FROM study_chapters WHERE subjectId = :subjectId")
    suspend fun deleteChaptersBySubject(subjectId: Long)

    // Study Tasks (Study tasks, Assignments, Homework, Deadlines)
    @Query("SELECT * FROM study_tasks ORDER BY isCompleted ASC, dueDateKey ASC, id DESC")
    fun getAllTasksFlow(): Flow<List<StudyTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: StudyTaskEntity): Long

    @Update
    suspend fun updateTask(task: StudyTaskEntity)

    @Delete
    suspend fun deleteTask(task: StudyTaskEntity)

    // Study Exams
    @Query("SELECT * FROM study_exams ORDER BY isCompleted ASC, examDateKey ASC, id DESC")
    fun getAllExamsFlow(): Flow<List<StudyExamEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: StudyExamEntity): Long

    @Update
    suspend fun updateExam(exam: StudyExamEntity)

    @Delete
    suspend fun deleteExam(exam: StudyExamEntity)

    // AI Coach Messages
    @Query("SELECT * FROM ai_coach_messages ORDER BY timestamp ASC, id ASC")
    fun getAllCoachMessagesFlow(): Flow<List<AiCoachMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCoachMessage(message: AiCoachMessageEntity): Long

    @Query("DELETE FROM ai_coach_messages")
    suspend fun clearCoachMessages()

    // Snapshot / Cloud Sync & Isolation Queries
    @Query("SELECT * FROM focus_schedules ORDER BY id ASC")
    suspend fun getAllSchedulesList(): List<FocusScheduleEntity>

    @Query("SELECT * FROM focus_groups ORDER BY id ASC")
    suspend fun getAllGroupsList(): List<FocusGroupEntity>

    @Query("SELECT * FROM block_rules ORDER BY id ASC")
    suspend fun getAllBlockRulesList(): List<BlockRuleEntity>

    @Query("SELECT * FROM study_subjects ORDER BY id ASC")
    suspend fun getAllSubjectsList(): List<StudySubjectEntity>

    @Query("SELECT * FROM study_chapters ORDER BY id ASC")
    suspend fun getAllChaptersList(): List<StudyChapterEntity>

    @Query("SELECT * FROM study_tasks ORDER BY id ASC")
    suspend fun getAllTasksList(): List<StudyTaskEntity>

    @Query("SELECT * FROM study_exams ORDER BY id ASC")
    suspend fun getAllExamsList(): List<StudyExamEntity>

    @Query("DELETE FROM focus_schedules")
    suspend fun clearSchedules()

    @Query("DELETE FROM focus_groups")
    suspend fun clearGroups()

    @Query("DELETE FROM block_rules")
    suspend fun clearBlockRules()

    @Query("DELETE FROM study_subjects")
    suspend fun clearSubjects()

    @Query("DELETE FROM study_chapters")
    suspend fun clearChapters()

    @Query("DELETE FROM study_tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM study_exams")
    suspend fun clearExams()
}

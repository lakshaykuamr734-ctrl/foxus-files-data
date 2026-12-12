package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.DailyStatsEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.ForestProgressEntity
import com.example.data.local.entity.TreeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusDao {
    // Sessions
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FocusSessionEntity): Long

    @Update
    suspend fun updateSession(session: FocusSessionEntity)

    @Query("SELECT * FROM focus_sessions ORDER BY startTime DESC")
    fun getAllSessionsFlow(): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE startTime = :startTime AND sessionTreeId = :treeId AND status = 'COMPLETED' LIMIT 1")
    suspend fun getCompletedSessionByStartAndTree(startTime: Long, treeId: String): FocusSessionEntity?

    @Query("SELECT * FROM focus_sessions WHERE status = :status ORDER BY startTime DESC")
    fun getSessionsByStatusFlow(status: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT * FROM focus_sessions WHERE mode = :mode ORDER BY startTime DESC")
    fun getSessionsByModeFlow(mode: String): Flow<List<FocusSessionEntity>>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE status = 'COMPLETED'")
    fun getCompletedSessionCountFlow(): Flow<Int>

    @Query("SELECT * FROM focus_sessions WHERE status = :status ORDER BY startTime ASC")
    suspend fun getSessionsByStatusList(status: String): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions ORDER BY startTime ASC")
    suspend fun getAllSessionsList(): List<FocusSessionEntity>

    // Trees
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTree(tree: TreeEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTreeIgnoreConflict(tree: TreeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTree(tree: TreeEntity): Long

    @Query("SELECT * FROM trees ORDER BY createdAt ASC, id ASC")
    suspend fun getAllTreesList(): List<TreeEntity>

    @Query("SELECT * FROM trees ORDER BY createdAt ASC, id ASC")
    fun getAllTreesFlow(): Flow<List<TreeEntity>>

    @Query("SELECT * FROM trees WHERE createdFromSessionId = :sessionId LIMIT 1")
    suspend fun getTreeBySessionId(sessionId: Long): TreeEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM trees WHERE createdFromSessionId = :sessionId)")
    suspend fun hasTreeForSession(sessionId: Long): Boolean

    @Query("SELECT COUNT(*) FROM trees")
    fun getTreeCountFlow(): Flow<Int>

    // Forest Progress
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setProgress(progress: ForestProgressEntity)

    @Query("SELECT * FROM forest_progress WHERE id = 1 LIMIT 1")
    fun getProgressFlow(): Flow<ForestProgressEntity?>

    @Query("SELECT * FROM forest_progress WHERE id = 1 LIMIT 1")
    suspend fun getProgressOnce(): ForestProgressEntity?

    // Daily Stats
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateDailyStats(stats: DailyStatsEntity)

    @Query("SELECT * FROM daily_stats WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDailyStats(dateKey: String): DailyStatsEntity?

    @Query("SELECT * FROM daily_stats WHERE dateKey = :dateKey LIMIT 1")
    fun getDailyStatsFlow(dateKey: String): Flow<DailyStatsEntity?>

    @Query("SELECT * FROM daily_stats ORDER BY dateKey DESC LIMIT 30")
    fun getRecentDailyStatsFlow(): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats ORDER BY dateKey ASC")
    suspend fun getAllDailyStatsList(): List<DailyStatsEntity>

    // Achievements
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievements(achievements: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(achievements: List<AchievementEntity>)

    @Update
    suspend fun updateAchievement(achievement: AchievementEntity)

    @Update
    suspend fun updateAchievements(achievements: List<AchievementEntity>)

    @Query("SELECT * FROM achievements ORDER BY id ASC")
    suspend fun getAllAchievementsList(): List<AchievementEntity>

    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, id ASC")
    fun getAllAchievementsFlow(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements WHERE id = :id LIMIT 1")
    suspend fun getAchievementById(id: String): AchievementEntity?

    @Query("DELETE FROM achievements")
    suspend fun clearAchievements()

    @Query("DELETE FROM focus_sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM trees")
    suspend fun clearTrees()

    @Query("DELETE FROM daily_stats")
    suspend fun clearDailyStats()

    // Focus Schedules
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedule(schedule: com.example.data.local.entity.FocusScheduleEntity): Long

    @Update
    suspend fun updateSchedule(schedule: com.example.data.local.entity.FocusScheduleEntity)

    @Query("DELETE FROM focus_schedules WHERE id = :id")
    suspend fun deleteSchedule(id: Long)

    @Query("SELECT * FROM focus_schedules ORDER BY isEnabled DESC, startHour ASC, startMinute ASC")
    fun getAllSchedulesFlow(): Flow<List<com.example.data.local.entity.FocusScheduleEntity>>

    // Focus Groups
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: com.example.data.local.entity.FocusGroupEntity): Long

    @Query("DELETE FROM focus_groups WHERE id = :id")
    suspend fun deleteGroup(id: Long)

    @Query("SELECT * FROM focus_groups ORDER BY createdAt DESC")
    fun getAllGroupsFlow(): Flow<List<com.example.data.local.entity.FocusGroupEntity>>

    // Distraction Block Rules
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockRule(rule: com.example.data.local.entity.BlockRuleEntity): Long

    @Update
    suspend fun updateBlockRule(rule: com.example.data.local.entity.BlockRuleEntity)

    @Query("DELETE FROM block_rules WHERE id = :id")
    suspend fun deleteBlockRule(id: Long)

    @Query("SELECT * FROM block_rules ORDER BY isEnabled DESC, createdAt DESC")
    fun getAllBlockRulesFlow(): Flow<List<com.example.data.local.entity.BlockRuleEntity>>
}

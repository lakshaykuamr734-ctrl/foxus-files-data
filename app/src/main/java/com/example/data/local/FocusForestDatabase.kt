package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.FocusDao
import com.example.data.local.dao.StudentProductivityDao
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.AiCoachMessageEntity
import com.example.data.local.entity.BlockRuleEntity
import com.example.data.local.entity.DailyStatsEntity
import com.example.data.local.entity.FocusGroupEntity
import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.ForestProgressEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import com.example.data.local.entity.TreeEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        FocusSessionEntity::class,
        TreeEntity::class,
        ForestProgressEntity::class,
        DailyStatsEntity::class,
        AchievementEntity::class,
        FocusScheduleEntity::class,
        FocusGroupEntity::class,
        BlockRuleEntity::class,
        StudySubjectEntity::class,
        StudyChapterEntity::class,
        StudyTaskEntity::class,
        StudyExamEntity::class,
        AiCoachMessageEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class FocusForestDatabase : RoomDatabase() {
    abstract fun focusDao(): FocusDao
    abstract fun studentProductivityDao(): StudentProductivityDao

    companion object {
        @Volatile
        private var INSTANCE: FocusForestDatabase? = null

        val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE focus_sessions ADD COLUMN sessionTreeId TEXT NOT NULL DEFAULT 'tree_default'")
                } catch (_: Exception) {}

                try {
                    db.execSQL("ALTER TABLE trees ADD COLUMN treeId TEXT NOT NULL DEFAULT 'tree_default'")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE trees ADD COLUMN completionStatus TEXT NOT NULL DEFAULT 'COMPLETED'")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE trees ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {}

                try {
                    db.execSQL("UPDATE trees SET completedAt = createdAt WHERE completedAt = 0")
                    db.execSQL("UPDATE trees SET treeId = species WHERE (treeId = 'tree_default' OR treeId = '') AND species != ''")
                } catch (_: Exception) {}

                try {
                    db.execSQL("""
                        INSERT OR IGNORE INTO trees (
                            growthLevel, growthXP, sessionDurationMinutes, createdFromSessionId, species, treeId, completionStatus, completedAt, createdAt
                        )
                        SELECT 
                            CASE WHEN treeGrowthLevel >= 4 THEN treeGrowthLevel ELSE 4 END,
                            earnedXP,
                            plannedDurationMinutes,
                            id,
                            sessionTreeId,
                            sessionTreeId,
                            'COMPLETED',
                            endTime,
                            endTime
                        FROM focus_sessions
                        WHERE status = 'COMPLETED'
                        AND id NOT IN (SELECT createdFromSessionId FROM trees WHERE createdFromSessionId IS NOT NULL AND createdFromSessionId != 0)
                    """.trimIndent())
                } catch (_: Exception) {}

                try {
                    db.execSQL("""
                        DELETE FROM trees 
                        WHERE id NOT IN (
                            SELECT MIN(id) 
                            FROM trees 
                            GROUP BY createdFromSessionId
                        ) AND createdFromSessionId != 0
                    """.trimIndent())
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_trees_createdFromSessionId ON trees(createdFromSessionId)")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_schedules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subjectTag` TEXT NOT NULL,
                        `startHour` INTEGER NOT NULL,
                        `startMinute` INTEGER NOT NULL,
                        `durationMinutes` INTEGER NOT NULL,
                        `daysOfWeek` TEXT NOT NULL,
                        `mode` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `focus_groups` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `inviteCode` TEXT NOT NULL,
                        `dailyGoalMinutes` INTEGER NOT NULL,
                        `memberCount` INTEGER NOT NULL,
                        `isJoined` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `block_rules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `appName` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `dailyLimitMinutes` INTEGER NOT NULL,
                        `isBlockedDuringFocus` INTEGER NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_subjects` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` INTEGER NOT NULL,
                        `targetWeeklyMinutes` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_chapters` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `estimatedMinutes` INTEGER NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_tasks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `subjectName` TEXT NOT NULL,
                        `chapterId` INTEGER NOT NULL,
                        `chapterTitle` TEXT NOT NULL,
                        `dueDateKey` TEXT NOT NULL,
                        `dueTimeText` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `completedAt` INTEGER,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `study_exams` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `subjectId` INTEGER NOT NULL,
                        `subjectName` TEXT NOT NULL,
                        `examDateKey` TEXT NOT NULL,
                        `examTimeText` TEXT NOT NULL,
                        `locationOrNotes` TEXT NOT NULL,
                        `priority` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_coach_messages` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `isUser` INTEGER NOT NULL,
                        `text` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL("ALTER TABLE focus_schedules ADD COLUMN scheduledDateKey TEXT NOT NULL DEFAULT ''")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE focus_schedules ADD COLUMN timerProfile TEXT NOT NULL DEFAULT 'STANDARD'")
                } catch (_: Exception) {}
            }
        }

        fun getInstance(context: Context): FocusForestDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FocusForestDatabase::class.java,
                    "focus_forest.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                val dao = getInstance(context).focusDao()
                                dao.setProgress(
                                    ForestProgressEntity(
                                        id = 1,
                                        totalXP = 0,
                                        totalFocusMinutes = 0,
                                        treeCount = 0,
                                        forestLevel = 1,
                                        currentGrowth = 0,
                                        currentStreakDays = 0,
                                        bestStreakDays = 0
                                    )
                                )
                                dao.insertAchievements(INITIAL_ACHIEVEMENTS)
                            }
                        }
                    }).build()
                INSTANCE = instance
                instance
            }
        }

        val INITIAL_ACHIEVEMENTS = listOf(
            AchievementEntity("first_tree", "First Seedling", "Plant your very first tree by completing a focus session.", "park", false, null, 0, 1, 50),
            AchievementEntity("first_session", "Focus Spark", "Complete your initial focus session without interrupting.", "timer", false, null, 0, 1, 50),
            AchievementEntity("sessions_10", "Steady Scholar", "Complete 10 focus sessions without interrupting.", "verified", false, null, 0, 10, 200),
            AchievementEntity("one_hour", "Hour of Zen", "Accumulate 60 minutes of uninterrupted focus.", "hourglass_full", false, null, 0, 60, 100),
            AchievementEntity("five_hours", "Canopy Builder", "Accumulate 5 hours (300 minutes) of deep work.", "nature", false, null, 0, 300, 250),
            AchievementEntity("ten_hours", "Ancient Grove", "Accumulate 10 hours (600 minutes) of deep work.", "forest", false, null, 0, 600, 500),
            AchievementEntity("weekly_60", "Weekly Explorer", "Accumulate 60 focus minutes within the past 7 days.", "calendar_today", false, null, 0, 60, 150),
            AchievementEntity("weekly_300", "Weekly Scholar", "Accumulate 300 focus minutes within the past 7 days.", "emoji_events", false, null, 0, 300, 400),
            AchievementEntity("streak_3", "3-Day Rhythm", "Maintain consistent focus across 3 consecutive days.", "local_fire_department", false, null, 0, 3, 120),
            AchievementEntity("streak_7", "Weekly Flow", "Maintain an uninterrupted 7-day focus streak.", "local_fire_department", false, null, 0, 7, 300),
            AchievementEntity("streak_30", "Forest Master", "Maintain an unbroken 30-day focus streak.", "workspace_premium", false, null, 0, 30, 1000),
            AchievementEntity("first_task", "Task Finisher", "Complete your first Study Planner task.", "task_alt", false, null, 0, 1, 60),
            AchievementEntity("tasks_10", "Planner Strategist", "Complete 10 Study Planner tasks.", "task_alt", false, null, 0, 10, 250),
            AchievementEntity("trees_100", "Century Forest", "Grow 100 trees in your permanent forest.", "eco", false, null, 0, 100, 1500),
            AchievementEntity("first_placement", "Physical Stillness", "Complete your first session using Placement Focus.", "phonelink_lock", false, null, 0, 1, 100),
            AchievementEntity("placement_10", "Master of Placement", "Complete 10 Placement Focus sessions successfully.", "verified_user", false, null, 0, 10, 500),
            AchievementEntity("deep_focus", "Marathon Mind", "Complete a single 60-minute focus session.", "psychology", false, null, 0, 60, 200),
            AchievementEntity("marathon_2h", "Royal 2-Hour Marathon", "Complete a 2-hour (120+ min) focus session to unlock Royal Peacock Celestia.", "workspace_premium", false, null, 0, 120, 1000),
            AchievementEntity("stage_sprout", "Stage 2 • Sprout", "Nurture a tree species to the Sprout stage (10+ completed min).", "stage_2", false, null, 0, 10, 75),
            AchievementEntity("stage_young", "Stage 3 • Young Sapling", "Grow a tree species to the Young stage (30+ completed min).", "stage_3", false, null, 0, 30, 150),
            AchievementEntity("stage_growing", "Stage 4 • Growing Canopy", "Develop a tree species to the Growing stage (65+ completed min).", "stage_4", false, null, 0, 65, 300),
            AchievementEntity("stage_mature", "Stage 5 • Mature Sanctuary", "Bring any tree species to full Mature bloom (110+ completed min).", "stage_5", false, null, 0, 110, 600)
        )
    }
}

package com.example.data.repository

import com.example.data.local.FocusForestDatabase
import com.example.data.local.dao.FocusDao
import com.example.data.local.entity.AchievementEntity
import com.example.data.local.entity.DailyStatsEntity
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.ForestProgressEntity
import com.example.data.local.entity.TreeEntity
import com.example.domain.model.Achievement
import com.example.domain.model.FocusMode
import com.example.domain.model.FocusSession
import com.example.domain.model.ForestProgress
import com.example.domain.model.Tree
import com.example.domain.model.TreeStage
import com.example.domain.repository.FocusRepository
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeGrowthProgressionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class FocusRepositoryImpl(
    private val focusDao: FocusDao
) : FocusRepository {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    init {
        // Safe, idempotent startup sync:
        // 1. Ensure stage achievements exist even on pre-existing installs
        // 2. Ensure all completed sessions have a corresponding forest tree without duplicates
        CoroutineScope(Dispatchers.IO).launch {
            try {
                focusDao.insertAchievements(FocusForestDatabase.INITIAL_ACHIEVEMENTS)
                val completedSessions = focusDao.getSessionsByStatusList("COMPLETED")
                val domainSessions = completedSessions.map { it.toDomain() }
                for (session in completedSessions) {
                    if (!focusDao.hasTreeForSession(session.id)) {
                        val treeSpecies = if (session.sessionTreeId.isNotBlank()) session.sessionTreeId else "tree_default"
                        val resolvedTreeId = TreeCatalog.findBySpeciesOrId(treeSpecies).id
                        val speciesProgress = TreeGrowthProgressionEngine.calculateSpeciesProgress(
                            treeId = resolvedTreeId,
                            sessions = domainSessions
                        )
                        val treeEntity = TreeEntity(
                            growthLevel = speciesProgress.stage.stageNumber,
                            growthXP = session.earnedXP,
                            sessionDurationMinutes = session.plannedDurationMinutes,
                            createdFromSessionId = session.id,
                            species = resolvedTreeId,
                            treeId = resolvedTreeId,
                            completionStatus = "COMPLETED",
                            completedAt = session.endTime,
                            createdAt = session.endTime
                        )
                        focusDao.insertTreeIgnoreConflict(treeEntity)
                    }
                }
                if (domainSessions.isNotEmpty()) {
                    val allProgress = TreeGrowthProgressionEngine.calculateAllSpeciesProgress(domainSessions)
                    val maxSpeciesMins = allProgress.values.maxOfOrNull { it.completedMinutes } ?: 0
                    val maxSingleMins = domainSessions.maxOfOrNull {
                        TreeGrowthProgressionEngine.calculateGenuineSessionMinutes(it)
                    } ?: 0
                    val placementCount = domainSessions.count { it.mode == FocusMode.PLACEMENT }
                    val currentProgress = focusDao.getProgressOnce()
                    checkAndUnlockAchievements(
                        totalMinutes = currentProgress?.totalFocusMinutes ?: domainSessions.sumOf {
                            TreeGrowthProgressionEngine.calculateGenuineSessionMinutes(it).toLong()
                        },
                        treeCount = currentProgress?.treeCount ?: domainSessions.size,
                        streakDays = currentProgress?.currentStreakDays ?: 0,
                        usedPlacement = placementCount > 0,
                        placementCompletedCount = placementCount,
                        longestSingleSessionMinutes = maxSingleMins,
                        maxSpeciesCompletedMinutes = maxSpeciesMins
                    )
                }
            } catch (_: Exception) {}
        }
    }

    override fun getAllSessions(): Flow<List<FocusSession>> {
        return focusDao.getAllSessionsFlow().map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getSessionsByFilter(filter: String): Flow<List<FocusSession>> {
        return when (filter.uppercase()) {
            "COMPLETED" -> focusDao.getSessionsByStatusFlow("COMPLETED").map { l -> l.map { it.toDomain() } }
            "INTERRUPTED" -> focusDao.getSessionsByStatusFlow("INTERRUPTED").map { l -> l.map { it.toDomain() } }
            "PLACEMENT" -> focusDao.getSessionsByModeFlow("PLACEMENT").map { l -> l.map { it.toDomain() } }
            "STANDARD" -> focusDao.getSessionsByModeFlow("STANDARD").map { l -> l.map { it.toDomain() } }
            else -> getAllSessions()
        }
    }

    override fun getAllTrees(): Flow<List<Tree>> {
        return focusDao.getAllTreesFlow().map { list ->
            list.map { it.toDomain() }
        }
    }

    override fun getForestProgress(): Flow<ForestProgress> {
        return focusDao.getProgressFlow().map { entity ->
            entity?.toDomain() ?: ForestProgress(
                totalXP = 0,
                totalFocusMinutes = 0,
                treeCount = 0,
                forestLevel = 1,
                currentGrowth = 0,
                currentStreakDays = 0,
                bestStreakDays = 0
            )
        }
    }

    override fun getTodayStats(): Flow<DailyStatsEntity?> {
        val todayKey = dateFormat.format(Date())
        return focusDao.getDailyStatsFlow(todayKey)
    }

    override fun getRecentStats(): Flow<List<DailyStatsEntity>> {
        return focusDao.getRecentDailyStatsFlow()
    }

    override fun getAchievements(): Flow<List<Achievement>> {
        return focusDao.getAllAchievementsFlow().map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun recordCompletedSession(
        startTime: Long,
        endTime: Long,
        plannedMinutes: Int,
        actualSeconds: Long,
        mode: FocusMode,
        movementEvents: Int,
        treeSpecies: String,
        sessionId: Long,
        note: String
    ): Pair<FocusSession, Tree> = withContext(Dispatchers.IO) {
        val treeStage = TreeStage.fromDuration(plannedMinutes)
        val earnedXP = treeStage.xpValue + if (mode == FocusMode.PLACEMENT) 30 else 0
        val actualMinutes = if (actualSeconds > 0L) {
            (actualSeconds / 60.0).roundToInt().coerceAtLeast(1)
        } else {
            plannedMinutes.coerceAtLeast(1)
        }

        // Normalize tree ID to valid TreeCatalog ID
        val validTreeItem = TreeCatalog.findBySpeciesOrId(treeSpecies)
        val resolvedTreeId = validTreeItem.id

        // 0. Strict duplicate prevention by sessionId OR identical completed (startTime + species)
        if (sessionId > 0L) {
            val existingById = focusDao.getSessionById(sessionId)
            val existingTreeById = focusDao.getTreeBySessionId(sessionId)
            if (existingById != null && existingById.status == "COMPLETED" && existingTreeById != null) {
                return@withContext Pair(existingById.toDomain(), existingTreeById.toDomain())
            }
        }
        val existingCompletedDuplicate = focusDao.getCompletedSessionByStartAndTree(startTime, resolvedTreeId)
        if (existingCompletedDuplicate != null) {
            val duplicateTree = focusDao.getTreeBySessionId(existingCompletedDuplicate.id)
            if (duplicateTree != null) {
                return@withContext Pair(existingCompletedDuplicate.toDomain(), duplicateTree.toDomain())
            }
        }

        // Compute genuine cumulative growth level (1..5: Seed -> Sprout -> Young -> Growing -> Mature)
        val priorCompleted = focusDao.getSessionsByStatusList("COMPLETED").map { it.toDomain() }
        val projectedSession = FocusSession(
            id = if (sessionId > 0L) sessionId else startTime,
            startTime = startTime,
            endTime = endTime,
            plannedDurationMinutes = plannedMinutes,
            actualDurationSeconds = actualSeconds,
            mode = mode,
            status = "COMPLETED",
            movementEvents = movementEvents,
            earnedXP = earnedXP,
            sessionTreeId = resolvedTreeId
        )
        val allCompletedIncludingNew = priorCompleted + projectedSession
        val speciesGrowthAfterSession = TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = resolvedTreeId,
            sessions = allCompletedIncludingNew
        )
        val resolvedGrowthLevel = speciesGrowthAfterSession.stage.stageNumber
        val maxSpeciesMinutes = TreeGrowthProgressionEngine.calculateAllSpeciesProgress(allCompletedIncludingNew)
            .values.maxOfOrNull { it.completedMinutes } ?: speciesGrowthAfterSession.completedMinutes
        val placementCompletedCount = allCompletedIncludingNew.count { it.mode == FocusMode.PLACEMENT }

        // 1. Insert or update Session
        val targetSessionId: Long
        val sessionEntity: FocusSessionEntity
        if (sessionId > 0L) {
            val existing = focusDao.getSessionById(sessionId)
            if (existing != null) {
                targetSessionId = existing.id
                sessionEntity = existing.copy(
                    endTime = endTime,
                    actualDurationSeconds = if (actualSeconds > 0L) actualSeconds else existing.actualDurationSeconds,
                    status = "COMPLETED",
                    treeGrowthLevel = resolvedGrowthLevel,
                    earnedXP = earnedXP,
                    note = note.trim().ifBlank { existing.note },
                    sessionTreeId = resolvedTreeId
                )
                focusDao.updateSession(sessionEntity)
            } else {
                sessionEntity = FocusSessionEntity(
                    id = sessionId,
                    startTime = startTime,
                    endTime = endTime,
                    plannedDurationMinutes = plannedMinutes,
                    actualDurationSeconds = actualSeconds,
                    mode = mode.name,
                    status = "COMPLETED",
                    movementEvents = movementEvents,
                    treeGrowthLevel = resolvedGrowthLevel,
                    earnedXP = earnedXP,
                    note = note.trim(),
                    sessionTreeId = resolvedTreeId
                )
                targetSessionId = focusDao.insertSession(sessionEntity)
            }
        } else {
            sessionEntity = FocusSessionEntity(
                startTime = startTime,
                endTime = endTime,
                plannedDurationMinutes = plannedMinutes,
                actualDurationSeconds = actualSeconds,
                mode = mode.name,
                status = "COMPLETED",
                movementEvents = movementEvents,
                treeGrowthLevel = resolvedGrowthLevel,
                earnedXP = earnedXP,
                note = note.trim(),
                sessionTreeId = resolvedTreeId
            )
            targetSessionId = focusDao.insertSession(sessionEntity)
        }

        // 2. Duplicate tree prevention: check if tree already exists for this sessionId
        val existingTree = focusDao.getTreeBySessionId(targetSessionId)
        val finalTree: TreeEntity = if (existingTree != null) {
            existingTree
        } else {
            val newTree = TreeEntity(
                growthLevel = resolvedGrowthLevel,
                growthXP = earnedXP,
                sessionDurationMinutes = actualMinutes,
                createdFromSessionId = targetSessionId,
                species = resolvedTreeId,
                treeId = resolvedTreeId,
                completionStatus = "COMPLETED",
                completedAt = endTime,
                createdAt = endTime
            )
            val newTreeId = focusDao.insertTreeIgnoreConflict(newTree)
            if (newTreeId > 0) {
                newTree.copy(id = newTreeId)
            } else {
                focusDao.getTreeBySessionId(targetSessionId) ?: newTree
            }
        }

        // 3. Update Progress & Streaks & Achievements (strictly once per genuinely completed session)
        if (existingTree == null) {
            updateForestProgressAndStats(
                focusedMinutes = actualMinutes,
                earnedXP = earnedXP,
                isCompleted = true,
                isPlacement = mode == FocusMode.PLACEMENT,
                movementEvents = movementEvents,
                placementCompletedCount = placementCompletedCount,
                singleSessionMinutes = actualMinutes,
                maxSpeciesCompletedMinutes = maxSpeciesMinutes
            )
        }

        val savedSession = sessionEntity.copy(id = targetSessionId).toDomain()
        val savedTree = finalTree.toDomain()
        Pair(savedSession, savedTree)
    }

    override suspend fun recordInterruptedSession(
        startTime: Long,
        endTime: Long,
        plannedMinutes: Int,
        actualSeconds: Long,
        mode: FocusMode,
        movementEvents: Int,
        treeSpecies: String,
        sessionId: Long,
        note: String
    ): FocusSession = withContext(Dispatchers.IO) {
        val actualMinutes = (actualSeconds / 60).toInt().coerceAtLeast(0)
        // Cancelled / incomplete sessions must NEVER grant tree growth, XP, streaks, or trees.
        val resolvedStatus = if (actualSeconds <= 2L) "CANCELLED" else "INTERRUPTED"
        val validTreeItem = TreeCatalog.findBySpeciesOrId(treeSpecies)
        val resolvedTreeId = validTreeItem.id

        val targetSessionId: Long
        val sessionEntity: FocusSessionEntity
        if (sessionId > 0L) {
            val existing = focusDao.getSessionById(sessionId)
            if (existing != null) {
                if (existing.status == "COMPLETED") {
                    return@withContext existing.toDomain()
                }
                targetSessionId = existing.id
                sessionEntity = existing.copy(
                    endTime = endTime,
                    status = resolvedStatus,
                    actualDurationSeconds = actualSeconds,
                    treeGrowthLevel = 1,
                    earnedXP = 0,
                    note = note.trim().ifBlank { existing.note },
                    sessionTreeId = resolvedTreeId
                )
                focusDao.updateSession(sessionEntity)
            } else {
                sessionEntity = FocusSessionEntity(
                    id = sessionId,
                    startTime = startTime,
                    endTime = endTime,
                    plannedDurationMinutes = plannedMinutes,
                    actualDurationSeconds = actualSeconds,
                    mode = mode.name,
                    status = resolvedStatus,
                    movementEvents = movementEvents,
                    treeGrowthLevel = 1,
                    earnedXP = 0,
                    note = note.trim(),
                    sessionTreeId = resolvedTreeId
                )
                targetSessionId = focusDao.insertSession(sessionEntity)
            }
        } else {
            sessionEntity = FocusSessionEntity(
                startTime = startTime,
                endTime = endTime,
                plannedDurationMinutes = plannedMinutes,
                actualDurationSeconds = actualSeconds,
                mode = mode.name,
                status = resolvedStatus,
                movementEvents = movementEvents,
                treeGrowthLevel = 1,
                earnedXP = 0,
                note = note.trim(),
                sessionTreeId = resolvedTreeId
            )
            targetSessionId = focusDao.insertSession(sessionEntity)
        }

        updateForestProgressAndStats(
            focusedMinutes = actualMinutes,
            earnedXP = 0,
            isCompleted = false,
            isPlacement = mode == FocusMode.PLACEMENT,
            movementEvents = movementEvents
        )

        sessionEntity.copy(id = targetSessionId).toDomain()
    }

    private suspend fun updateForestProgressAndStats(
        focusedMinutes: Int,
        earnedXP: Int,
        isCompleted: Boolean,
        isPlacement: Boolean,
        movementEvents: Int,
        placementCompletedCount: Int = 0,
        singleSessionMinutes: Int = 0,
        maxSpeciesCompletedMinutes: Int = 0
    ) {
        val todayKey = dateFormat.format(Date())

        // 1. Daily Stats (cancelled/interrupted sessions do not add focused tree minutes)
        val existingDaily = focusDao.getDailyStats(todayKey) ?: DailyStatsEntity(dateKey = todayKey)
        val updatedDaily = existingDaily.copy(
            focusedMinutes = existingDaily.focusedMinutes + if (isCompleted) focusedMinutes else 0,
            completedSessions = existingDaily.completedSessions + if (isCompleted) 1 else 0,
            interruptedSessions = existingDaily.interruptedSessions + if (!isCompleted) 1 else 0,
            treesGrown = existingDaily.treesGrown + if (isCompleted) 1 else 0,
            placementSessions = existingDaily.placementSessions + if (isCompleted && isPlacement) 1 else 0,
            movementInterruptedCount = existingDaily.movementInterruptedCount + movementEvents,
            lastUpdated = System.currentTimeMillis()
        )
        focusDao.insertOrUpdateDailyStats(updatedDaily)

        // 2. Forest Progress & Growth (strictly updated ONLY on genuinely completed sessions)
        if (!isCompleted) return

        val currentProgress = focusDao.getProgressOnce() ?: ForestProgressEntity(id = 1)
        val newTotalXP = currentProgress.totalXP + earnedXP
        val newTotalMinutes = currentProgress.totalFocusMinutes + focusedMinutes
        val newTreeCount = currentProgress.treeCount + 1
        val newLevel = (newTotalXP / 200) + 1
        val currentGrowth = newTotalXP % 200

        var currentStreak = currentProgress.currentStreakDays
        val lastDate = currentProgress.lastFocusDate
        if (lastDate.isEmpty()) {
            currentStreak = 1
        } else if (lastDate != todayKey) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterdayKey = dateFormat.format(cal.time)
            if (lastDate == yesterdayKey) {
                currentStreak += 1
            } else {
                currentStreak = 1
            }
        }
        val newLastDate = todayKey
        val bestStreak = maxOf(currentProgress.bestStreakDays, currentStreak)

        val updatedProgress = currentProgress.copy(
            totalXP = newTotalXP,
            totalFocusMinutes = newTotalMinutes,
            treeCount = newTreeCount,
            forestLevel = newLevel,
            currentGrowth = currentGrowth,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            lastFocusDate = newLastDate,
            updatedAt = System.currentTimeMillis()
        )
        focusDao.setProgress(updatedProgress)

        // 3. Evaluate Achievements strictly from completed data
        checkAndUnlockAchievements(
            totalMinutes = newTotalMinutes,
            treeCount = newTreeCount,
            streakDays = currentStreak,
            usedPlacement = isPlacement,
            placementCompletedCount = placementCompletedCount,
            longestSingleSessionMinutes = singleSessionMinutes,
            maxSpeciesCompletedMinutes = maxSpeciesCompletedMinutes
        )
    }

    private suspend fun checkAndUnlockAchievements(
        totalMinutes: Long,
        treeCount: Int,
        streakDays: Int,
        usedPlacement: Boolean,
        placementCompletedCount: Int = 0,
        longestSingleSessionMinutes: Int = 0,
        maxSpeciesCompletedMinutes: Int = 0
    ) {
        val now = System.currentTimeMillis()

        suspend fun updateAch(id: String, curProgress: Int, targetProgress: Int) {
            val ach = focusDao.getAchievementById(id) ?: return
            if (!ach.isUnlocked) {
                val newProgress = curProgress.coerceAtMost(targetProgress).coerceAtLeast(ach.currentProgress)
                val isUnlocked = newProgress >= targetProgress
                focusDao.updateAchievement(
                    ach.copy(
                        currentProgress = newProgress,
                        isUnlocked = isUnlocked,
                        unlockedAt = if (isUnlocked) now else null
                    )
                )
            }
        }

        if (treeCount >= 1) updateAch("first_tree", treeCount, 1)
        if (treeCount >= 1 || totalMinutes >= 1) updateAch("first_session", 1, 1)
        updateAch("one_hour", totalMinutes.toInt(), 60)
        updateAch("five_hours", totalMinutes.toInt(), 300)
        updateAch("ten_hours", totalMinutes.toInt(), 600)
        updateAch("streak_7", streakDays, 7)
        updateAch("streak_30", streakDays, 30)
        updateAch("trees_100", treeCount, 100)
        if (usedPlacement || placementCompletedCount > 0) {
            updateAch("first_placement", 1, 1)
            if (placementCompletedCount > 0) {
                updateAch("placement_10", placementCompletedCount, 10)
            }
        }
        if (longestSingleSessionMinutes > 0) {
            updateAch("deep_focus", longestSingleSessionMinutes, 60)
        }
        updateAch("stage_sprout", maxSpeciesCompletedMinutes, 10)
        updateAch("stage_young", maxSpeciesCompletedMinutes, 30)
        updateAch("stage_growing", maxSpeciesCompletedMinutes, 65)
        updateAch("stage_mature", maxSpeciesCompletedMinutes, 110)
    }

    override suspend fun syncAchievements(evaluated: List<Achievement>) = withContext(Dispatchers.IO) {
        if (evaluated.isEmpty()) return@withContext
        focusDao.insertAchievements(FocusForestDatabase.INITIAL_ACHIEVEMENTS)
        val updates = evaluated.map { ach ->
            AchievementEntity(
                id = ach.id,
                title = ach.title,
                description = ach.description,
                iconKey = ach.iconKey,
                isUnlocked = ach.isUnlocked,
                unlockedAt = ach.unlockedAt,
                currentProgress = ach.currentProgress,
                targetProgress = ach.targetProgress,
                xpReward = ach.xpReward
            )
        }
        focusDao.updateAchievements(updates)
    }

    override suspend fun clearAllData() = withContext(Dispatchers.IO) {
        focusDao.clearSessions()
        focusDao.clearTrees()
        focusDao.clearDailyStats()
        focusDao.clearAchievements()
        focusDao.insertAchievements(FocusForestDatabase.INITIAL_ACHIEVEMENTS)
        focusDao.setProgress(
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
    }

    private fun FocusSessionEntity.toDomain(): FocusSession {
        return FocusSession(
            id = id,
            startTime = startTime,
            endTime = endTime,
            plannedDurationMinutes = plannedDurationMinutes,
            actualDurationSeconds = actualDurationSeconds,
            mode = if (mode == "PLACEMENT") FocusMode.PLACEMENT else FocusMode.STANDARD,
            status = status,
            movementEvents = movementEvents,
            treeGrowthLevel = treeGrowthLevel,
            earnedXP = earnedXP,
            note = note,
            sessionTreeId = sessionTreeId,
            createdAt = createdAt
        )
    }

    private fun TreeEntity.toDomain(): Tree {
        val resolvedTreeId = if (treeId.isNotBlank()) treeId else species
        return Tree(
            id = id,
            growthLevel = growthLevel,
            growthXP = growthXP,
            sessionDurationMinutes = sessionDurationMinutes,
            createdFromSessionId = createdFromSessionId,
            species = resolvedTreeId,
            treeId = resolvedTreeId,
            completionStatus = completionStatus,
            completedAt = completedAt,
            createdAt = createdAt
        )
    }

    private fun ForestProgressEntity.toDomain(): ForestProgress {
        return ForestProgress(
            totalXP = totalXP,
            totalFocusMinutes = totalFocusMinutes,
            treeCount = treeCount,
            forestLevel = forestLevel,
            currentGrowth = currentGrowth,
            currentStreakDays = currentStreakDays,
            bestStreakDays = bestStreakDays,
            lastFocusDate = lastFocusDate
        )
    }

    private fun AchievementEntity.toDomain(): Achievement {
        return Achievement(
            id = id,
            title = title,
            description = description,
            iconKey = iconKey,
            isUnlocked = isUnlocked,
            unlockedAt = unlockedAt,
            currentProgress = currentProgress,
            targetProgress = targetProgress,
            xpReward = xpReward
        )
    }
}

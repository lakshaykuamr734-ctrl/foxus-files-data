package com.example.data.sync

import com.example.auth.AuthUser
import com.example.data.local.FocusForestDatabase
import com.example.data.local.entity.AchievementEntity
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class CloudSyncStatus {
    data object LocalOnly : CloudSyncStatus()
    data class Syncing(val message: String = "Syncing with Firebase...") : CloudSyncStatus()
    data class Synced(val lastSyncAtMillis: Long) : CloudSyncStatus()
    data class OfflinePending(
        val pendingCount: Int,
        val lastSyncAtMillis: Long = 0L
    ) : CloudSyncStatus()
    data class SyncError(
        val message: String,
        val pendingCount: Int = 0,
        val lastSyncAtMillis: Long = 0L
    ) : CloudSyncStatus()
}

data class CloudUserSnapshot(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val studyGoalNote: String = "",
    val avatarTreeId: String = "",
    val activeTreeId: String = "tree_default",
    val ownedTrees: Set<String> = setOf("tree_default"),
    val dailyGoalMinutes: Int = 120,
    val forestProgress: ForestProgressEntity = ForestProgressEntity(id = 1),
    val sessions: List<FocusSessionEntity> = emptyList(),
    val trees: List<TreeEntity> = emptyList(),
    val dailyStats: List<DailyStatsEntity> = emptyList(),
    val achievements: List<AchievementEntity> = emptyList(),
    val schedules: List<FocusScheduleEntity> = emptyList(),
    val groups: List<FocusGroupEntity> = emptyList(),
    val blockRules: List<BlockRuleEntity> = emptyList(),
    val subjects: List<StudySubjectEntity> = emptyList(),
    val chapters: List<StudyChapterEntity> = emptyList(),
    val tasks: List<StudyTaskEntity> = emptyList(),
    val exams: List<StudyExamEntity> = emptyList(),
    val updatedAt: Long = 0L
) {
    fun hasMeaningfulUserData(): Boolean {
        return sessions.isNotEmpty() ||
            trees.isNotEmpty() ||
            forestProgress.totalFocusMinutes > 0L ||
            forestProgress.totalXP > 0 ||
            subjects.isNotEmpty() ||
            tasks.isNotEmpty() ||
            exams.isNotEmpty() ||
            schedules.isNotEmpty() ||
            displayName.isNotBlank() ||
            studyGoalNote.isNotBlank() ||
            avatarTreeId.isNotBlank() ||
            ownedTrees.size > 1
    }
}

interface CloudSyncBackend {
    suspend fun fetchUserSnapshot(uid: String): Result<CloudUserSnapshot?>
    suspend fun uploadUserSnapshot(snapshot: CloudUserSnapshot): Result<Long>
}

interface LocalSyncStore {
    suspend fun getLastOwnerUid(): String?
    suspend fun setLastOwnerUid(uid: String)
    suspend fun getPendingSyncCount(): Int
    suspend fun getLastSyncAt(): Long
    suspend fun markSyncPending(increment: Int = 1)
    suspend fun markSyncCompleted(uid: String, timestampMs: Long)
    suspend fun exportLocalSnapshot(uid: String, email: String): CloudUserSnapshot
    suspend fun applyCloudSnapshot(snapshot: CloudUserSnapshot, targetUid: String)
    suspend fun clearAllLocalUserDataAndPrefs()
}

object CloudSnapshotMerger {

    fun sessionDedupKey(session: FocusSessionEntity): String {
        return "${session.startTime}_${session.status}_${session.sessionTreeId}"
    }

    fun treeDedupKey(tree: TreeEntity): String {
        return "${tree.completedAt}_${tree.treeId}_${tree.sessionDurationMinutes}"
    }

    fun mergeSnapshots(
        uid: String,
        email: String,
        local: CloudUserSnapshot,
        cloud: CloudUserSnapshot?,
        preferLocalMetadata: Boolean
    ): CloudUserSnapshot {
        if (cloud == null) {
            return local.copy(
                uid = uid,
                email = email.ifBlank { local.email },
                updatedAt = maxOf(local.updatedAt, 1L)
            )
        }

        // If local store is cleanly empty (e.g. fresh reinstall or just switched accounts),
        // restore cloud data directly.
        if (!local.hasMeaningfulUserData() && !preferLocalMetadata) {
            return cloud.copy(
                uid = uid,
                email = email.ifBlank { cloud.email }
            )
        }

        val preferLocalProfile = preferLocalMetadata || local.updatedAt > cloud.updatedAt
        val mergedDisplayName = if (preferLocalProfile) {
            local.displayName.ifBlank { cloud.displayName }
        } else {
            cloud.displayName.ifBlank { local.displayName }
        }
        val mergedGoalNote = if (preferLocalProfile) {
            local.studyGoalNote.ifBlank { cloud.studyGoalNote }
        } else {
            cloud.studyGoalNote.ifBlank { local.studyGoalNote }
        }
        val mergedAvatar = if (preferLocalProfile) {
            local.avatarTreeId.ifBlank { cloud.avatarTreeId }
        } else {
            cloud.avatarTreeId.ifBlank { local.avatarTreeId }
        }
        val mergedOwnedTrees = (local.ownedTrees + cloud.ownedTrees + "tree_default").toSet()
        val candidateActive = if (preferLocalProfile) local.activeTreeId else cloud.activeTreeId
        val mergedActiveTree = if (candidateActive in mergedOwnedTrees) candidateActive else "tree_default"
        val mergedDailyGoal = if (preferLocalProfile && local.dailyGoalMinutes > 0) {
            local.dailyGoalMinutes
        } else {
            cloud.dailyGoalMinutes.takeIf { it > 0 } ?: local.dailyGoalMinutes
        }

        // Merge & deduplicate sessions
        val sessionMap = linkedMapOf<String, FocusSessionEntity>()
        (cloud.sessions + local.sessions).forEach { candidate ->
            val key = sessionDedupKey(candidate)
            val existing = sessionMap[key]
            if (existing == null || candidate.actualDurationSeconds >= existing.actualDurationSeconds) {
                sessionMap[key] = candidate
            }
        }
        val orderedSessions = sessionMap.values
            .sortedBy { it.startTime }
            .mapIndexed { idx, session ->
                if (session.id > 0L) session else session.copy(id = (idx + 1).toLong())
            }
        val sessionIdByStartAndTree = orderedSessions.associateBy { "${it.startTime}_${it.sessionTreeId}" }

        // Merge & deduplicate trees
        val treeMap = linkedMapOf<String, TreeEntity>()
        (cloud.trees + local.trees).forEach { candidate ->
            val key = treeDedupKey(candidate)
            val existing = treeMap[key]
            if (existing == null || candidate.growthXP >= existing.growthXP) {
                treeMap[key] = candidate
            }
        }
        val mergedTrees = treeMap.values
            .sortedBy { it.completedAt }
            .map { tree ->
                val matchedSession = orderedSessions.firstOrNull {
                    it.id == tree.createdFromSessionId ||
                        (it.endTime == tree.completedAt && it.sessionTreeId == tree.treeId)
                }
                if (matchedSession != null) tree.copy(createdFromSessionId = matchedSession.id) else tree
            }

        // Merge Daily Stats by dateKey cleanly taking highest verified daily totals
        val statsMap = linkedMapOf<String, DailyStatsEntity>()
        (cloud.dailyStats + local.dailyStats).forEach { stat ->
            val existing = statsMap[stat.dateKey]
            if (existing == null) {
                statsMap[stat.dateKey] = stat
            } else {
                statsMap[stat.dateKey] = existing.copy(
                    focusedMinutes = maxOf(existing.focusedMinutes, stat.focusedMinutes),
                    completedSessions = maxOf(existing.completedSessions, stat.completedSessions),
                    interruptedSessions = maxOf(existing.interruptedSessions, stat.interruptedSessions),
                    treesGrown = maxOf(existing.treesGrown, stat.treesGrown),
                    placementSessions = maxOf(existing.placementSessions, stat.placementSessions),
                    movementInterruptedCount = maxOf(existing.movementInterruptedCount, stat.movementInterruptedCount),
                    lastUpdated = maxOf(existing.lastUpdated, stat.lastUpdated)
                )
            }
        }

        // Recompute authoritative cumulative ForestProgress from deduplicated COMPLETED sessions + existing progress
        val completedSessions = orderedSessions.filter { it.status == "COMPLETED" }
        val sumSessionXP = completedSessions.sumOf { it.earnedXP }
        val sumSessionMinutes = completedSessions.sumOf {
            maxOf(it.plannedDurationMinutes.toLong(), it.actualDurationSeconds / 60L)
        }
        val totalXP = maxOf(maxOf(local.forestProgress.totalXP, cloud.forestProgress.totalXP), sumSessionXP)
        val totalMinutes = maxOf(maxOf(local.forestProgress.totalFocusMinutes, cloud.forestProgress.totalFocusMinutes), sumSessionMinutes)
        val treeCount = maxOf(maxOf(local.forestProgress.treeCount, cloud.forestProgress.treeCount), mergedTrees.size)
        val forestLevel = (totalXP / 200) + 1
        val currentGrowth = totalXP % 200
        val useLocalStreak = local.forestProgress.lastFocusDate >= cloud.forestProgress.lastFocusDate
        val mergedProgress = ForestProgressEntity(
            id = 1,
            totalXP = totalXP,
            totalFocusMinutes = totalMinutes,
            treeCount = treeCount,
            forestLevel = maxOf(forestLevel, maxOf(local.forestProgress.forestLevel, cloud.forestProgress.forestLevel)),
            currentGrowth = currentGrowth,
            currentStreakDays = if (useLocalStreak) {
                maxOf(local.forestProgress.currentStreakDays, if (local.forestProgress.lastFocusDate == cloud.forestProgress.lastFocusDate) cloud.forestProgress.currentStreakDays else 0)
            } else {
                cloud.forestProgress.currentStreakDays
            },
            bestStreakDays = maxOf(local.forestProgress.bestStreakDays, cloud.forestProgress.bestStreakDays),
            lastFocusDate = maxOf(local.forestProgress.lastFocusDate, cloud.forestProgress.lastFocusDate),
            updatedAt = maxOf(local.forestProgress.updatedAt, cloud.forestProgress.updatedAt)
        )

        // Merge Achievements cleanly
        val baseline = FocusForestDatabase.INITIAL_ACHIEVEMENTS.associateBy { it.id }.toMutableMap()
        (cloud.achievements + local.achievements).forEach { ach ->
            val cur = baseline[ach.id]
            baseline[ach.id] = if (cur == null) {
                ach
            } else {
                cur.copy(
                    isUnlocked = cur.isUnlocked || ach.isUnlocked,
                    unlockedAt = listOfNotNull(cur.unlockedAt, ach.unlockedAt).minOrNull(),
                    currentProgress = maxOf(cur.currentProgress, ach.currentProgress)
                )
            }
        }

        // Merge Planner Entities cleanly without breaking IDs
        val mergedSubjects = mergeByKey(cloud.subjects, local.subjects) { "${it.id}_${it.name.lowercase()}" }
        val mergedChapters = mergeByKey(cloud.chapters, local.chapters) { "${it.id}_${it.subjectId}_${it.title.lowercase()}" }
        val mergedTasks = mergeByKey(cloud.tasks, local.tasks) { "${it.id}_${it.createdAt}_${it.title.lowercase()}" }
        val mergedExams = mergeByKey(cloud.exams, local.exams) { "${it.id}_${it.createdAt}_${it.title.lowercase()}" }
        val mergedSchedules = mergeByKey(cloud.schedules, local.schedules) { "${it.id}_${it.createdAt}_${it.title.lowercase()}" }
        val mergedGroups = mergeByKey(cloud.groups, local.groups) { "${it.inviteCode}_${it.createdAt}" }
        val mergedBlockRules = mergeByKey(cloud.blockRules, local.blockRules) { "${it.appName.lowercase()}_${it.createdAt}" }

        // Keep map keys referenced cleanly to avoid unused warning if needed
        sessionIdByStartAndTree.size

        return CloudUserSnapshot(
            uid = uid,
            email = email.ifBlank { cloud.email.ifBlank { local.email } },
            displayName = mergedDisplayName,
            studyGoalNote = mergedGoalNote,
            avatarTreeId = mergedAvatar,
            activeTreeId = mergedActiveTree,
            ownedTrees = mergedOwnedTrees,
            dailyGoalMinutes = mergedDailyGoal,
            forestProgress = mergedProgress,
            sessions = orderedSessions,
            trees = mergedTrees,
            dailyStats = statsMap.values.sortedBy { it.dateKey },
            achievements = baseline.values.toList(),
            schedules = mergedSchedules,
            groups = mergedGroups,
            blockRules = mergedBlockRules,
            subjects = mergedSubjects,
            chapters = mergedChapters,
            tasks = mergedTasks,
            exams = mergedExams,
            updatedAt = maxOf(maxOf(local.updatedAt, cloud.updatedAt), 1L)
        )
    }

    private inline fun <T> mergeByKey(
        first: List<T>,
        second: List<T>,
        keySelector: (T) -> String
    ): List<T> {
        val map = linkedMapOf<String, T>()
        first.forEach { map[keySelector(it)] = it }
        second.forEach { map[keySelector(it)] = it }
        return map.values.toList()
    }
}

/**
 * Coordinates cloud backup, offline queueing, account isolation, and cross-reinstall recovery.
 * Designed with pure Kotlin dependencies so every isolation/sync scenario can be unit-tested cleanly.
 */
class AccountSyncCoordinator(
    private val localStore: LocalSyncStore,
    private val cloudBackend: CloudSyncBackend,
    private val isOnlineProvider: () -> Boolean,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val mutex = Mutex()
    private var activeUser: AuthUser? = null

    private val _syncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.LocalOnly)
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    suspend fun onAuthUserChanged(user: AuthUser?) = mutex.withLock {
        activeUser = user
        if (user == null || user.isAnonymous) {
            _syncStatus.value = CloudSyncStatus.LocalOnly
            return@withLock
        }

        val lastOwner = localStore.getLastOwnerUid().orEmpty()
        if (lastOwner.isNotBlank() && lastOwner != user.uid) {
            // Strict account isolation: never leak previous user's local caches into another account.
            localStore.clearAllLocalUserDataAndPrefs()
        }
        localStore.setLastOwnerUid(user.uid)

        syncLocked(user)
    }

    suspend fun notifyLocalMutation() = mutex.withLock {
        localStore.markSyncPending(1)
        val user = activeUser
        if (user == null || user.isAnonymous) {
            _syncStatus.value = CloudSyncStatus.LocalOnly
            return@withLock
        }

        val pending = localStore.getPendingSyncCount()
        val lastSync = localStore.getLastSyncAt()
        if (!isOnlineProvider()) {
            _syncStatus.value = CloudSyncStatus.OfflinePending(pendingCount = pending, lastSyncAtMillis = lastSync)
            return@withLock
        }

        syncLocked(user)
    }

    suspend fun onNetworkConnectivityChanged(isOnline: Boolean) = mutex.withLock {
        val user = activeUser
        if (user == null || user.isAnonymous) {
            _syncStatus.value = CloudSyncStatus.LocalOnly
            return@withLock
        }
        val pending = localStore.getPendingSyncCount()
        val lastSync = localStore.getLastSyncAt()
        if (!isOnline) {
            _syncStatus.value = if (pending > 0) {
                CloudSyncStatus.OfflinePending(pendingCount = pending, lastSyncAtMillis = lastSync)
            } else if (lastSync > 0L) {
                CloudSyncStatus.Synced(lastSyncAtMillis = lastSync)
            } else {
                CloudSyncStatus.OfflinePending(pendingCount = 0, lastSyncAtMillis = 0L)
            }
            return@withLock
        }

        if (pending > 0 || lastSync == 0L) {
            syncLocked(user)
        }
    }

    suspend fun syncNow(): Result<Long> = mutex.withLock {
        val user = activeUser
        if (user == null || user.isAnonymous) {
            _syncStatus.value = CloudSyncStatus.LocalOnly
            return@withLock Result.failure(IllegalStateException("Sign in with Google or email to sync to cloud."))
        }
        syncLocked(user)
    }

    /**
     * Best-effort flush if online, then completely clears local private data without touching Firestore cloud data.
     */
    suspend fun signOutAndIsolate(flushPendingIfOnline: Boolean = true) = mutex.withLock {
        val user = activeUser
        if (flushPendingIfOnline && user != null && !user.isAnonymous && isOnlineProvider()) {
            runCatching { syncLocked(user) }
        }
        activeUser = null
        localStore.clearAllLocalUserDataAndPrefs()
        _syncStatus.value = CloudSyncStatus.LocalOnly
    }

    private suspend fun syncLocked(user: AuthUser): Result<Long> {
        val pending = localStore.getPendingSyncCount()
        val lastSync = localStore.getLastSyncAt()

        if (!isOnlineProvider()) {
            val offlineCount = pending.coerceAtLeast(if (lastSync == 0L) 1 else 0)
            _syncStatus.value = CloudSyncStatus.OfflinePending(pendingCount = offlineCount, lastSyncAtMillis = lastSync)
            return Result.failure(IllegalStateException("Offline: $offlineCount changes queued locally."))
        }

        _syncStatus.value = CloudSyncStatus.Syncing("Syncing ${user.email ?: "account"}...")

        val fetchResult = cloudBackend.fetchUserSnapshot(user.uid)
        if (fetchResult.isFailure) {
            val msg = fetchResult.exceptionOrNull()?.localizedMessage ?: "Cloud fetch failed"
            _syncStatus.value = if (isConnectivityFailure(msg)) {
                CloudSyncStatus.OfflinePending(pendingCount = pending.coerceAtLeast(1), lastSyncAtMillis = lastSync)
            } else {
                CloudSyncStatus.SyncError(message = msg, pendingCount = pending, lastSyncAtMillis = lastSync)
            }
            return Result.failure(fetchResult.exceptionOrNull() ?: IllegalStateException(msg))
        }

        val cloudSnapshot = fetchResult.getOrNull()
        val localSnapshot = localStore.exportLocalSnapshot(uid = user.uid, email = user.email.orEmpty())
        val merged = CloudSnapshotMerger.mergeSnapshots(
            uid = user.uid,
            email = user.email.orEmpty(),
            local = localSnapshot,
            cloud = cloudSnapshot,
            preferLocalMetadata = pending > 0
        )

        localStore.applyCloudSnapshot(merged, user.uid)

        val shouldUpload = cloudSnapshot == null ||
            pending > 0 ||
            merged.sessions.size > (cloudSnapshot.sessions.size) ||
            merged.trees.size > (cloudSnapshot.trees.size) ||
            merged.ownedTrees.size > (cloudSnapshot.ownedTrees.size) ||
            merged.forestProgress.totalXP > cloudSnapshot.forestProgress.totalXP ||
            merged.updatedAt > cloudSnapshot.updatedAt

        val syncedAt = if (shouldUpload) {
            val snapshotToPush = merged.copy(updatedAt = maxOf(merged.updatedAt, nowProvider()))
            val uploadResult = cloudBackend.uploadUserSnapshot(snapshotToPush)
            if (uploadResult.isFailure) {
                val msg = uploadResult.exceptionOrNull()?.localizedMessage ?: "Cloud upload failed"
                _syncStatus.value = if (isConnectivityFailure(msg)) {
                    CloudSyncStatus.OfflinePending(pendingCount = pending.coerceAtLeast(1), lastSyncAtMillis = lastSync)
                } else {
                    CloudSyncStatus.SyncError(message = msg, pendingCount = pending, lastSyncAtMillis = lastSync)
                }
                return Result.failure(uploadResult.exceptionOrNull() ?: IllegalStateException(msg))
            }
            uploadResult.getOrDefault(nowProvider())
        } else {
            nowProvider()
        }

        localStore.markSyncCompleted(user.uid, syncedAt)
        _syncStatus.value = CloudSyncStatus.Synced(lastSyncAtMillis = syncedAt)
        return Result.success(syncedAt)
    }

    private fun isConnectivityFailure(message: String): Boolean {
        return message.contains("unavailable", ignoreCase = true) ||
            message.contains("offline", ignoreCase = true) ||
            message.contains("network", ignoreCase = true) ||
            message.contains("timed out", ignoreCase = true)
    }
}

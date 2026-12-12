package com.example.data.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.example.auth.AuthUser
import com.example.data.local.DataStoreManager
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
import com.example.domain.repository.FocusRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

class RoomDataStoreLocalSyncStore(
    private val database: FocusForestDatabase,
    private val repository: FocusRepository,
    private val dataStore: DataStoreManager
) : LocalSyncStore {

    private val focusDao = database.focusDao()
    private val plannerDao = database.studentProductivityDao()

    override suspend fun getLastOwnerUid(): String? = dataStore.lastSyncOwnerUid.firstOrNull()

    override suspend fun setLastOwnerUid(uid: String) = dataStore.setLastSyncOwnerUid(uid)

    override suspend fun getPendingSyncCount(): Int = dataStore.pendingCloudSyncCount.firstOrNull() ?: 0

    override suspend fun getLastSyncAt(): Long = dataStore.lastCloudSyncAt.firstOrNull() ?: 0L

    override suspend fun markSyncPending(increment: Int) = dataStore.markCloudSyncPending(increment)

    override suspend fun markSyncCompleted(uid: String, timestampMs: Long) =
        dataStore.markCloudSyncCompleted(uid, timestampMs)

    override suspend fun exportLocalSnapshot(uid: String, email: String): CloudUserSnapshot {
        val displayName = dataStore.profileDisplayName.firstOrNull().orEmpty()
        val studyNote = dataStore.profileStudyGoalNote.firstOrNull().orEmpty()
        val avatarTreeId = dataStore.profileAvatarTreeId.firstOrNull().orEmpty()
        val ownedTrees = dataStore.ownedTrees.firstOrNull() ?: setOf("tree_default")
        val activeTree = dataStore.activeTreeId.firstOrNull() ?: "tree_default"
        val dailyGoal = dataStore.dailyGoalMinutes.firstOrNull() ?: 120
        val progress = focusDao.getProgressOnce() ?: ForestProgressEntity(id = 1)

        return CloudUserSnapshot(
            uid = uid,
            email = email,
            displayName = displayName,
            studyGoalNote = studyNote,
            avatarTreeId = avatarTreeId,
            activeTreeId = activeTree,
            ownedTrees = ownedTrees,
            dailyGoalMinutes = dailyGoal,
            forestProgress = progress,
            sessions = focusDao.getAllSessionsList(),
            trees = focusDao.getAllTreesList(),
            dailyStats = focusDao.getAllDailyStatsList(),
            achievements = focusDao.getAllAchievementsList(),
            schedules = plannerDao.getAllSchedulesList(),
            groups = plannerDao.getAllGroupsList(),
            blockRules = plannerDao.getAllBlockRulesList(),
            subjects = plannerDao.getAllSubjectsList(),
            chapters = plannerDao.getAllChaptersList(),
            tasks = plannerDao.getAllTasksList(),
            exams = plannerDao.getAllExamsList(),
            updatedAt = maxOf(progress.updatedAt, System.currentTimeMillis())
        )
    }

    override suspend fun applyCloudSnapshot(snapshot: CloudUserSnapshot, targetUid: String) {
        dataStore.saveProfileDetails(
            displayName = snapshot.displayName,
            studyGoalNote = snapshot.studyGoalNote,
            avatarTreeId = snapshot.avatarTreeId
        )
        dataStore.setOwnedTreesAndActive(snapshot.ownedTrees, snapshot.activeTreeId)
        dataStore.setDailyGoalMinutes(snapshot.dailyGoalMinutes)
        dataStore.setLastSyncOwnerUid(targetUid)

        focusDao.clearSessions()
        snapshot.sessions.forEach { focusDao.insertSession(it) }

        focusDao.clearTrees()
        snapshot.trees.forEach { focusDao.upsertTree(it) }

        focusDao.clearDailyStats()
        snapshot.dailyStats.forEach { focusDao.insertOrUpdateDailyStats(it) }

        focusDao.setProgress(snapshot.forestProgress.copy(id = 1))

        focusDao.insertAchievements(FocusForestDatabase.INITIAL_ACHIEVEMENTS)
        if (snapshot.achievements.isNotEmpty()) {
            focusDao.upsertAchievements(snapshot.achievements)
        }

        plannerDao.clearSchedules()
        snapshot.schedules.forEach { plannerDao.insertSchedule(it) }

        plannerDao.clearGroups()
        snapshot.groups.forEach { plannerDao.insertGroup(it) }

        plannerDao.clearBlockRules()
        snapshot.blockRules.forEach { plannerDao.insertBlockRule(it) }

        plannerDao.clearSubjects()
        snapshot.subjects.forEach { plannerDao.insertSubject(it) }

        plannerDao.clearChapters()
        snapshot.chapters.forEach { plannerDao.insertChapter(it) }

        plannerDao.clearTasks()
        snapshot.tasks.forEach { plannerDao.insertTask(it) }

        plannerDao.clearExams()
        snapshot.exams.forEach { plannerDao.insertExam(it) }
    }

    override suspend fun clearAllLocalUserDataAndPrefs() {
        repository.clearAllData()
        plannerDao.clearSchedules()
        plannerDao.clearGroups()
        plannerDao.clearBlockRules()
        plannerDao.clearSubjects()
        plannerDao.clearChapters()
        plannerDao.clearTasks()
        plannerDao.clearExams()
        plannerDao.clearCoachMessages()
        dataStore.clearUserPrivatePreferences()
    }
}

private data class CloudFetchBundle(
    val sessions: com.google.firebase.firestore.QuerySnapshot,
    val trees: com.google.firebase.firestore.QuerySnapshot,
    val dailyStats: com.google.firebase.firestore.QuerySnapshot,
    val achievements: com.google.firebase.firestore.QuerySnapshot,
    val plannerDoc: com.google.firebase.firestore.DocumentSnapshot
)

class FirestoreCloudSyncBackend : CloudSyncBackend {

    private val firestore: FirebaseFirestore? = try {
        FirebaseFirestore.getInstance()
    } catch (_: Exception) {
        null
    }

    override suspend fun fetchUserSnapshot(uid: String): Result<CloudUserSnapshot?> {
        val db = firestore ?: return Result.failure(IllegalStateException("Cloud Firestore is not initialized."))
        return try {
            withTimeout(15_000L) {
                val userDocRef = db.collection("users").document(uid)
                val rootSnap = userDocRef.get().await()
                if (!rootSnap.exists()) {
                    return@withTimeout Result.success(null)
                }

                val (sessionsSnap, treesSnap, dailyStatsSnap, achievementsSnap, plannerDocSnap) = coroutineScope {
                    val sDef = async { userDocRef.collection("sessions").get().await() }
                    val tDef = async { userDocRef.collection("trees").get().await() }
                    val dDef = async { userDocRef.collection("daily_stats").get().await() }
                    val aDef = async { userDocRef.collection("achievements").get().await() }
                    val pDef = async { userDocRef.collection("planner_state").document("snapshot").get().await() }
                    CloudFetchBundle(
                        sessions = sDef.await(),
                        trees = tDef.await(),
                        dailyStats = dDef.await(),
                        achievements = aDef.await(),
                        plannerDoc = pDef.await()
                    )
                }

                val sessions = sessionsSnap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    FocusSessionEntity(
                        id = (data["id"] as? Number)?.toLong() ?: 0L,
                        startTime = (data["startTime"] as? Number)?.toLong() ?: 0L,
                        endTime = (data["endTime"] as? Number)?.toLong() ?: 0L,
                        plannedDurationMinutes = (data["plannedDurationMinutes"] as? Number)?.toInt() ?: 25,
                        actualDurationSeconds = (data["actualDurationSeconds"] as? Number)?.toLong() ?: 0L,
                        mode = (data["mode"] as? String) ?: "STANDARD",
                        status = (data["status"] as? String) ?: "COMPLETED",
                        movementEvents = (data["movementEvents"] as? Number)?.toInt() ?: 0,
                        treeGrowthLevel = (data["treeGrowthLevel"] as? Number)?.toInt() ?: 4,
                        earnedXP = (data["earnedXP"] as? Number)?.toInt() ?: 0,
                        note = (data["note"] as? String) ?: "",
                        sessionTreeId = (data["sessionTreeId"] as? String) ?: "tree_default",
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L
                    )
                }

                val trees = treesSnap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val sp = (data["species"] as? String) ?: "tree_default"
                    val tid = (data["treeId"] as? String) ?: sp
                    TreeEntity(
                        id = (data["id"] as? Number)?.toLong() ?: 0L,
                        growthLevel = (data["growthLevel"] as? Number)?.toInt() ?: 4,
                        growthXP = (data["growthXP"] as? Number)?.toInt() ?: 0,
                        sessionDurationMinutes = (data["sessionDurationMinutes"] as? Number)?.toInt() ?: 25,
                        createdFromSessionId = (data["createdFromSessionId"] as? Number)?.toLong() ?: 0L,
                        species = sp,
                        treeId = tid,
                        completionStatus = (data["completionStatus"] as? String) ?: "COMPLETED",
                        completedAt = (data["completedAt"] as? Number)?.toLong() ?: 0L,
                        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L
                    )
                }

                val dailyStats = dailyStatsSnap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    DailyStatsEntity(
                        dateKey = (data["dateKey"] as? String) ?: doc.id,
                        focusedMinutes = (data["focusedMinutes"] as? Number)?.toInt() ?: 0,
                        completedSessions = (data["completedSessions"] as? Number)?.toInt() ?: 0,
                        interruptedSessions = (data["interruptedSessions"] as? Number)?.toInt() ?: 0,
                        treesGrown = (data["treesGrown"] as? Number)?.toInt() ?: 0,
                        placementSessions = (data["placementSessions"] as? Number)?.toInt() ?: 0,
                        movementInterruptedCount = (data["movementInterruptedCount"] as? Number)?.toInt() ?: 0,
                        lastUpdated = (data["lastUpdated"] as? Number)?.toLong() ?: 0L
                    )
                }

                val achievements = achievementsSnap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    AchievementEntity(
                        id = (data["id"] as? String) ?: doc.id,
                        title = (data["title"] as? String) ?: "",
                        description = (data["description"] as? String) ?: "",
                        iconKey = (data["iconKey"] as? String) ?: "",
                        isUnlocked = (data["isUnlocked"] as? Boolean) ?: false,
                        unlockedAt = (data["unlockedAt"] as? Number)?.toLong(),
                        currentProgress = (data["currentProgress"] as? Number)?.toInt() ?: 0,
                        targetProgress = (data["targetProgress"] as? Number)?.toInt() ?: 1,
                        xpReward = (data["xpReward"] as? Number)?.toInt() ?: 50
                    )
                }

                val plannerData = plannerDocSnap.data.orEmpty()
                val subjects = mapList(plannerData["subjects"]) { m ->
                    StudySubjectEntity(
                        id = m.longVal("id"),
                        name = m.strVal("name"),
                        colorHex = m.longVal("colorHex", 0xFF8DEB75L),
                        targetWeeklyMinutes = m.intVal("targetWeeklyMinutes", 180),
                        createdAt = m.longVal("createdAt")
                    )
                }
                val chapters = mapList(plannerData["chapters"]) { m ->
                    StudyChapterEntity(
                        id = m.longVal("id"),
                        subjectId = m.longVal("subjectId"),
                        title = m.strVal("title"),
                        estimatedMinutes = m.intVal("estimatedMinutes", 45),
                        isCompleted = m.boolVal("isCompleted"),
                        completedAt = (m["completedAt"] as? Number)?.toLong(),
                        createdAt = m.longVal("createdAt")
                    )
                }
                val tasks = mapList(plannerData["tasks"]) { m ->
                    StudyTaskEntity(
                        id = m.longVal("id"),
                        title = m.strVal("title"),
                        notes = m.strVal("notes"),
                        category = m.strVal("category", "TASK"),
                        subjectId = m.longVal("subjectId"),
                        subjectName = m.strVal("subjectName", "General"),
                        chapterId = m.longVal("chapterId"),
                        chapterTitle = m.strVal("chapterTitle"),
                        dueDateKey = m.strVal("dueDateKey"),
                        dueTimeText = m.strVal("dueTimeText"),
                        priority = m.strVal("priority", "MEDIUM"),
                        isCompleted = m.boolVal("isCompleted"),
                        completedAt = (m["completedAt"] as? Number)?.toLong(),
                        createdAt = m.longVal("createdAt")
                    )
                }
                val exams = mapList(plannerData["exams"]) { m ->
                    StudyExamEntity(
                        id = m.longVal("id"),
                        title = m.strVal("title"),
                        subjectId = m.longVal("subjectId"),
                        subjectName = m.strVal("subjectName"),
                        examDateKey = m.strVal("examDateKey"),
                        examTimeText = m.strVal("examTimeText", "09:00"),
                        locationOrNotes = m.strVal("locationOrNotes"),
                        priority = m.strVal("priority", "HIGH"),
                        isCompleted = m.boolVal("isCompleted"),
                        createdAt = m.longVal("createdAt")
                    )
                }
                val schedules = mapList(plannerData["schedules"]) { m ->
                    FocusScheduleEntity(
                        id = m.longVal("id"),
                        title = m.strVal("title"),
                        subjectTag = m.strVal("subjectTag", "Deep Study"),
                        startHour = m.intVal("startHour", 9),
                        startMinute = m.intVal("startMinute", 0),
                        durationMinutes = m.intVal("durationMinutes", 45),
                        daysOfWeek = m.strVal("daysOfWeek", "Mon,Tue,Wed,Thu,Fri"),
                        scheduledDateKey = m.strVal("scheduledDateKey", ""),
                        mode = m.strVal("mode", "PLACEMENT"),
                        timerProfile = m.strVal("timerProfile", "STANDARD"),
                        isEnabled = m.boolVal("isEnabled", true),
                        createdAt = m.longVal("createdAt")
                    )
                }
                val groups = mapList(plannerData["groups"]) { m ->
                    FocusGroupEntity(
                        id = m.longVal("id"),
                        name = m.strVal("name"),
                        description = m.strVal("description"),
                        inviteCode = m.strVal("inviteCode"),
                        dailyGoalMinutes = m.intVal("dailyGoalMinutes", 60),
                        memberCount = m.intVal("memberCount", 1),
                        isJoined = m.boolVal("isJoined", true),
                        createdAt = m.longVal("createdAt")
                    )
                }
                val blockRules = mapList(plannerData["blockRules"]) { m ->
                    BlockRuleEntity(
                        id = m.longVal("id"),
                        appName = m.strVal("appName"),
                        category = m.strVal("category", "Social"),
                        dailyLimitMinutes = m.intVal("dailyLimitMinutes", 30),
                        isBlockedDuringFocus = m.boolVal("isBlockedDuringFocus", true),
                        isEnabled = m.boolVal("isEnabled", true),
                        createdAt = m.longVal("createdAt")
                    )
                }

                val rootData = rootSnap.data.orEmpty()
                val ownedList = (rootData["ownedTrees"] as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.toSet()
                    ?: setOf("tree_default")

                val progress = ForestProgressEntity(
                    id = 1,
                    totalXP = (rootData["totalXP"] as? Number)?.toInt() ?: 0,
                    totalFocusMinutes = (rootData["totalFocusMinutes"] as? Number)?.toLong() ?: 0L,
                    treeCount = (rootData["treeCount"] as? Number)?.toInt() ?: 0,
                    forestLevel = (rootData["forestLevel"] as? Number)?.toInt() ?: 1,
                    currentGrowth = (rootData["currentGrowth"] as? Number)?.toInt() ?: 0,
                    currentStreakDays = (rootData["currentStreakDays"] as? Number)?.toInt() ?: 0,
                    bestStreakDays = (rootData["bestStreakDays"] as? Number)?.toInt() ?: 0,
                    lastFocusDate = (rootData["lastFocusDate"] as? String) ?: "",
                    updatedAt = (rootData["progressUpdatedAt"] as? Number)?.toLong() ?: 0L
                )

                Result.success(
                    CloudUserSnapshot(
                        uid = uid,
                        email = (rootData["email"] as? String) ?: "",
                        displayName = (rootData["displayName"] as? String) ?: "",
                        studyGoalNote = (rootData["studyGoalNote"] as? String) ?: "",
                        avatarTreeId = (rootData["avatarTreeId"] as? String) ?: "",
                        activeTreeId = (rootData["activeTreeId"] as? String) ?: "tree_default",
                        ownedTrees = ownedList + "tree_default",
                        dailyGoalMinutes = (rootData["dailyGoalMinutes"] as? Number)?.toInt() ?: 120,
                        forestProgress = progress,
                        sessions = sessions,
                        trees = trees,
                        dailyStats = dailyStats,
                        achievements = achievements,
                        schedules = schedules,
                        groups = groups,
                        blockRules = blockRules,
                        subjects = subjects,
                        chapters = chapters,
                        tasks = tasks,
                        exams = exams,
                        updatedAt = (rootData["updatedAt"] as? Number)?.toLong() ?: 0L
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(mapFirestoreError(e))
        }
    }

    override suspend fun uploadUserSnapshot(snapshot: CloudUserSnapshot): Result<Long> {
        val db = firestore ?: return Result.failure(IllegalStateException("Cloud Firestore is not initialized."))
        return try {
            val now = System.currentTimeMillis()
            withTimeout(15_000L) {
                val userDocRef = db.collection("users").document(snapshot.uid)
                val rootPayload = hashMapOf(
                    "uid" to snapshot.uid,
                    "email" to snapshot.email,
                    "displayName" to snapshot.displayName,
                    "studyGoalNote" to snapshot.studyGoalNote,
                    "avatarTreeId" to snapshot.avatarTreeId,
                    "activeTreeId" to snapshot.activeTreeId,
                    "ownedTrees" to snapshot.ownedTrees.toList(),
                    "dailyGoalMinutes" to snapshot.dailyGoalMinutes,
                    "totalXP" to snapshot.forestProgress.totalXP,
                    "totalFocusMinutes" to snapshot.forestProgress.totalFocusMinutes,
                    "treeCount" to snapshot.forestProgress.treeCount,
                    "forestLevel" to snapshot.forestProgress.forestLevel,
                    "currentGrowth" to snapshot.forestProgress.currentGrowth,
                    "currentStreakDays" to snapshot.forestProgress.currentStreakDays,
                    "bestStreakDays" to snapshot.forestProgress.bestStreakDays,
                    "lastFocusDate" to snapshot.forestProgress.lastFocusDate,
                    "progressUpdatedAt" to snapshot.forestProgress.updatedAt,
                    "updatedAt" to now
                )

                val writeOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any?>>>()
                writeOps += userDocRef to rootPayload

                snapshot.sessions.forEach { s ->
                    val key = CloudSnapshotMerger.sessionDedupKey(s)
                    writeOps += userDocRef.collection("sessions").document(key) to hashMapOf(
                        "id" to s.id,
                        "startTime" to s.startTime,
                        "endTime" to s.endTime,
                        "plannedDurationMinutes" to s.plannedDurationMinutes,
                        "actualDurationSeconds" to s.actualDurationSeconds,
                        "mode" to s.mode,
                        "status" to s.status,
                        "movementEvents" to s.movementEvents,
                        "treeGrowthLevel" to s.treeGrowthLevel,
                        "earnedXP" to s.earnedXP,
                        "note" to s.note,
                        "sessionTreeId" to s.sessionTreeId,
                        "createdAt" to s.createdAt
                    )
                }

                snapshot.trees.forEach { t ->
                    val key = CloudSnapshotMerger.treeDedupKey(t)
                    writeOps += userDocRef.collection("trees").document(key) to hashMapOf(
                        "id" to t.id,
                        "growthLevel" to t.growthLevel,
                        "growthXP" to t.growthXP,
                        "sessionDurationMinutes" to t.sessionDurationMinutes,
                        "createdFromSessionId" to t.createdFromSessionId,
                        "species" to t.species,
                        "treeId" to t.treeId,
                        "completionStatus" to t.completionStatus,
                        "completedAt" to t.completedAt,
                        "createdAt" to t.createdAt
                    )
                }

                snapshot.dailyStats.forEach { d ->
                    writeOps += userDocRef.collection("daily_stats").document(d.dateKey) to hashMapOf(
                        "dateKey" to d.dateKey,
                        "focusedMinutes" to d.focusedMinutes,
                        "completedSessions" to d.completedSessions,
                        "interruptedSessions" to d.interruptedSessions,
                        "treesGrown" to d.treesGrown,
                        "placementSessions" to d.placementSessions,
                        "movementInterruptedCount" to d.movementInterruptedCount,
                        "lastUpdated" to d.lastUpdated
                    )
                }

                snapshot.achievements.forEach { a ->
                    writeOps += userDocRef.collection("achievements").document(a.id) to hashMapOf(
                        "id" to a.id,
                        "title" to a.title,
                        "description" to a.description,
                        "iconKey" to a.iconKey,
                        "isUnlocked" to a.isUnlocked,
                        "unlockedAt" to a.unlockedAt,
                        "currentProgress" to a.currentProgress,
                        "targetProgress" to a.targetProgress,
                        "xpReward" to a.xpReward
                    )
                }

                val plannerPayload = hashMapOf(
                    "subjects" to snapshot.subjects.map {
                        mapOf("id" to it.id, "name" to it.name, "colorHex" to it.colorHex, "targetWeeklyMinutes" to it.targetWeeklyMinutes, "createdAt" to it.createdAt)
                    },
                    "chapters" to snapshot.chapters.map {
                        mapOf("id" to it.id, "subjectId" to it.subjectId, "title" to it.title, "estimatedMinutes" to it.estimatedMinutes, "isCompleted" to it.isCompleted, "completedAt" to it.completedAt, "createdAt" to it.createdAt)
                    },
                    "tasks" to snapshot.tasks.map {
                        mapOf("id" to it.id, "title" to it.title, "notes" to it.notes, "category" to it.category, "subjectId" to it.subjectId, "subjectName" to it.subjectName, "chapterId" to it.chapterId, "chapterTitle" to it.chapterTitle, "dueDateKey" to it.dueDateKey, "dueTimeText" to it.dueTimeText, "priority" to it.priority, "isCompleted" to it.isCompleted, "completedAt" to it.completedAt, "createdAt" to it.createdAt)
                    },
                    "exams" to snapshot.exams.map {
                        mapOf("id" to it.id, "title" to it.title, "subjectId" to it.subjectId, "subjectName" to it.subjectName, "examDateKey" to it.examDateKey, "examTimeText" to it.examTimeText, "locationOrNotes" to it.locationOrNotes, "priority" to it.priority, "isCompleted" to it.isCompleted, "createdAt" to it.createdAt)
                    },
                    "schedules" to snapshot.schedules.map {
                        mapOf(
                            "id" to it.id,
                            "title" to it.title,
                            "subjectTag" to it.subjectTag,
                            "startHour" to it.startHour,
                            "startMinute" to it.startMinute,
                            "durationMinutes" to it.durationMinutes,
                            "daysOfWeek" to it.daysOfWeek,
                            "scheduledDateKey" to it.scheduledDateKey,
                            "mode" to it.mode,
                            "timerProfile" to it.timerProfile,
                            "isEnabled" to it.isEnabled,
                            "createdAt" to it.createdAt
                        )
                    },
                    "groups" to snapshot.groups.map {
                        mapOf("id" to it.id, "name" to it.name, "description" to it.description, "inviteCode" to it.inviteCode, "dailyGoalMinutes" to it.dailyGoalMinutes, "memberCount" to it.memberCount, "isJoined" to it.isJoined, "createdAt" to it.createdAt)
                    },
                    "blockRules" to snapshot.blockRules.map {
                        mapOf("id" to it.id, "appName" to it.appName, "category" to it.category, "dailyLimitMinutes" to it.dailyLimitMinutes, "isBlockedDuringFocus" to it.isBlockedDuringFocus, "isEnabled" to it.isEnabled, "createdAt" to it.createdAt)
                    },
                    "updatedAt" to now
                )
                writeOps += userDocRef.collection("planner_state").document("snapshot") to plannerPayload

                writeOps.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (ref, payload) ->
                        batch.set(ref, payload, SetOptions.merge())
                    }
                    batch.commit().await()
                }
            }
            Result.success(now)
        } catch (e: Exception) {
            Result.failure(mapFirestoreError(e))
        }
    }

    private fun mapFirestoreError(e: Exception): Exception {
        if (e is FirebaseFirestoreException) {
            return when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    IllegalStateException("Firestore permission denied: configure users/{uid} security rules in Firebase Console.")
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    IllegalStateException("Network unavailable: changes queued locally.")
                FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
                    IllegalStateException("Cloud Firestore database not yet enabled in Firebase Console.")
                else -> IllegalStateException(e.localizedMessage ?: "Cloud sync failed (${e.code.name}).")
            }
        }
        return e
    }

    private inline fun <T> mapList(raw: Any?, transform: (Map<*, *>) -> T): List<T> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item -> (item as? Map<*, *>)?.let(transform) }
    }

    private fun Map<*, *>.strVal(key: String, default: String = ""): String =
        (this[key] as? String) ?: default

    private fun Map<*, *>.intVal(key: String, default: Int = 0): Int =
        (this[key] as? Number)?.toInt() ?: default

    private fun Map<*, *>.longVal(key: String, default: Long = 0L): Long =
        (this[key] as? Number)?.toLong() ?: default

    private fun Map<*, *>.boolVal(key: String, default: Boolean = false): Boolean =
        (this[key] as? Boolean) ?: default
}

class CloudSyncManager(
    private val context: Context,
    database: FocusForestDatabase,
    repository: FocusRepository,
    dataStore: DataStoreManager,
    private val scope: CoroutineScope
) {
    private val localStore = RoomDataStoreLocalSyncStore(database, repository, dataStore)
    private val cloudBackend = FirestoreCloudSyncBackend()
    private var debouncedMutationJob: Job? = null

    val coordinator = AccountSyncCoordinator(
        localStore = localStore,
        cloudBackend = cloudBackend,
        isOnlineProvider = { isNetworkConnected() }
    )

    val syncStatus: StateFlow<CloudSyncStatus> = coordinator.syncStatus

    init {
        registerConnectivityObserver()
    }

    fun onAuthUserChanged(user: AuthUser?) {
        debouncedMutationJob?.cancel()
        scope.launch(Dispatchers.IO) {
            coordinator.onAuthUserChanged(user)
        }
    }

    fun notifyLocalMutation() {
        debouncedMutationJob?.cancel()
        debouncedMutationJob = scope.launch(Dispatchers.IO) {
            delay(850L)
            coordinator.notifyLocalMutation()
        }
    }

    fun syncNow() {
        if (coordinator.syncStatus.value is CloudSyncStatus.Syncing) return
        debouncedMutationJob?.cancel()
        scope.launch(Dispatchers.IO) {
            coordinator.syncNow()
        }
    }

    suspend fun signOutAndIsolate() {
        coordinator.signOutAndIsolate(flushPendingIfOnline = true)
    }

    private fun isNetworkConnected(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun registerConnectivityObserver() {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        scope.launch(Dispatchers.IO) {
                            coordinator.onNetworkConnectivityChanged(true)
                        }
                    }

                    override fun onLost(network: Network) {
                        scope.launch(Dispatchers.IO) {
                            coordinator.onNetworkConnectivityChanged(isNetworkConnected())
                        }
                    }
                }
            )
        } catch (_: Exception) {
            // Safe fallback on restricted test environments
        }
    }
}

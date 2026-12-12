package com.example.data.sync

import com.example.auth.AuthUser
import com.example.data.local.dao.StudentProductivityDao
import com.example.data.local.entity.FocusGroupEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

enum class GroupRoomStatus {
    WAITING,
    RUNNING,
    PAUSED,
    COMPLETED;

    companion object {
        fun fromString(raw: String?): GroupRoomStatus {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WAITING
        }
    }
}

data class GroupMemberInfo(
    val uid: String,
    val displayName: String,
    val avatarTreeId: String = "",
    val isHost: Boolean = false,
    val joinedAtMs: Long = 0L
)

data class GroupStudyRoomState(
    val roomCode: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val durationMinutes: Int = 25,
    val status: GroupRoomStatus = GroupRoomStatus.WAITING,
    val baseRemainingSeconds: Long = 25 * 60L,
    val startedAtServerMs: Long = 0L,
    val pausedRemainingSeconds: Long = 25 * 60L,
    val treeId: String = "tree_default",
    val isPublic: Boolean = true,
    val members: List<GroupMemberInfo> = emptyList(),
    val updatedAtMs: Long = 0L
)

data class GroupStudyUiState(
    val activeRoom: GroupStudyRoomState? = null,
    val publicRooms: List<GroupStudyRoomState> = emptyList(),
    val remainingSeconds: Long = 0L,
    val progress: Float = 0f,
    val isConnecting: Boolean = false,
    val errorMessage: String? = null,
    val completedSessionCredited: Boolean = false
)

object GroupRoomTimerCalculator {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateRoomCode(length: Int = 6): String {
        return buildString(length) {
            repeat(length) {
                append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    fun computeRemainingSeconds(
        room: GroupStudyRoomState,
        localNowMs: Long,
        serverOffsetMs: Long = 0L
    ): Long {
        return when (room.status) {
            GroupRoomStatus.WAITING, GroupRoomStatus.PAUSED -> {
                room.pausedRemainingSeconds.coerceAtLeast(0L)
            }
            GroupRoomStatus.RUNNING -> {
                if (room.startedAtServerMs <= 0L) {
                    room.baseRemainingSeconds.coerceAtLeast(0L)
                } else {
                    val estimatedServerNow = localNowMs + serverOffsetMs
                    val elapsedSec = ((estimatedServerNow - room.startedAtServerMs) / 1000L).coerceAtLeast(0L)
                    (room.baseRemainingSeconds - elapsedSec).coerceAtLeast(0L)
                }
            }
            GroupRoomStatus.COMPLETED -> 0L
        }
    }

    fun computeProgress(room: GroupStudyRoomState, remainingSeconds: Long): Float {
        val total = (room.durationMinutes * 60L).coerceAtLeast(1L)
        return ((total - remainingSeconds).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

class GroupStudyManager(
    private val studentDao: StudentProductivityDao,
    private val scope: CoroutineScope,
    private val onGroupFocusCompleted: suspend (room: GroupStudyRoomState) -> Unit = {}
) {
    private val firestore: FirebaseFirestore? = try {
        FirebaseFirestore.getInstance()
    } catch (_: Exception) {
        null
    }

    private val _uiState = MutableStateFlow(GroupStudyUiState())
    val uiState: StateFlow<GroupStudyUiState> = _uiState.asStateFlow()

    private var roomListener: ListenerRegistration? = null
    private var publicRoomsListener: ListenerRegistration? = null
    private var tickJob: Job? = null
    private var serverClockOffsetMs: Long = 0L
    private var lastCreditedRunTimestampMs: Long = 0L

    fun subscribeToPublicCompetitionRooms() {
        val db = firestore ?: return
        publicRoomsListener?.remove()
        publicRoomsListener = db.collection("study_rooms")
            .whereIn("status", listOf(GroupRoomStatus.WAITING.name, GroupRoomStatus.RUNNING.name))
            .addSnapshotListener { snap, _ ->
                if (snap == null) return@addSnapshotListener
                val now = System.currentTimeMillis()
                val staleCutoff = now - 6L * 60L * 60L * 1000L // Filter stale abandoned rooms > 6h old
                val rooms = snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val isPublic = (data["isPublic"] as? Boolean) ?: true
                    if (!isPublic) return@mapNotNull null
                    val updatedAt = (data["updatedAtMs"] as? Number)?.toLong() ?: 0L
                    if (updatedAt in 1 until staleCutoff) return@mapNotNull null
                    val membersMap = (data["members"] as? Map<*, *>).orEmpty()
                    val parsedMembers = membersMap.values.mapNotNull { entry ->
                        val m = entry as? Map<*, *> ?: return@mapNotNull null
                        val uid = m["uid"] as? String ?: return@mapNotNull null
                        GroupMemberInfo(
                            uid = uid,
                            displayName = (m["displayName"] as? String).orEmpty().ifBlank { "Member" },
                            avatarTreeId = (m["avatarTreeId"] as? String).orEmpty(),
                            isHost = (m["isHost"] as? Boolean) ?: false,
                            joinedAtMs = (m["joinedAtMs"] as? Number)?.toLong() ?: 0L
                        )
                    }.sortedByDescending { it.isHost }
                    GroupStudyRoomState(
                        roomCode = (data["roomCode"] as? String) ?: doc.id,
                        roomName = (data["roomName"] as? String) ?: "Focus Competition Room",
                        hostUid = (data["hostUid"] as? String).orEmpty(),
                        hostName = (data["hostName"] as? String).orEmpty(),
                        durationMinutes = (data["durationMinutes"] as? Number)?.toInt() ?: 25,
                        status = GroupRoomStatus.fromString(data["status"] as? String),
                        baseRemainingSeconds = (data["baseRemainingSeconds"] as? Number)?.toLong() ?: 1500L,
                        pausedRemainingSeconds = (data["pausedRemainingSeconds"] as? Number)?.toLong() ?: 1500L,
                        treeId = (data["treeId"] as? String) ?: "tree_default",
                        isPublic = true,
                        members = parsedMembers,
                        updatedAtMs = updatedAt
                    )
                }.sortedWith(
                    compareByDescending<GroupStudyRoomState> { it.status == GroupRoomStatus.RUNNING }
                        .thenByDescending { it.members.size }
                        .thenByDescending { it.updatedAtMs }
                )
                _uiState.value = _uiState.value.copy(publicRooms = rooms)
            }
    }

    fun stopPublicRoomsListener() {
        publicRoomsListener?.remove()
        publicRoomsListener = null
    }

    fun createRoom(
        roomName: String,
        durationMinutes: Int,
        treeId: String,
        user: AuthUser?,
        displayNameOverride: String,
        avatarTreeId: String
    ) {
        val db = firestore ?: run {
            _uiState.value = _uiState.value.copy(errorMessage = "Cloud Firestore is unavailable.")
            return
        }
        val safeUser = user ?: run {
            _uiState.value = _uiState.value.copy(errorMessage = "Sign in with Google or Email first to host a multi-device Group Study room.")
            return
        }

        val cleanName = roomName.trim().ifBlank { "Focus Study Room" }
        val safeDuration = durationMinutes.coerceIn(5, 180)
        val totalSec = safeDuration * 60L
        val code = GroupRoomTimerCalculator.generateRoomCode()
        val myName = resolveMemberName(displayNameOverride, safeUser)

        _uiState.value = _uiState.value.copy(isConnecting = true, errorMessage = null)

        scope.launch(Dispatchers.IO) {
            try {
                val now = System.currentTimeMillis()
                val memberPayload = hashMapOf(
                    "uid" to safeUser.uid,
                    "displayName" to myName,
                    "avatarTreeId" to avatarTreeId,
                    "isHost" to true,
                    "joinedAtMs" to now
                )
                val payload = hashMapOf(
                    "roomCode" to code,
                    "roomName" to cleanName,
                    "hostUid" to safeUser.uid,
                    "hostName" to myName,
                    "durationMinutes" to safeDuration,
                    "status" to GroupRoomStatus.WAITING.name,
                    "baseRemainingSeconds" to totalSec,
                    "pausedRemainingSeconds" to totalSec,
                    "startedAtServer" to null,
                    "heartbeatServer" to FieldValue.serverTimestamp(),
                    "treeId" to treeId,
                    "isPublic" to true,
                    "members" to mapOf(safeUser.uid to memberPayload),
                    "updatedAtMs" to now
                )

                db.collection("study_rooms").document(code).set(payload).await()
                studentDao.insertGroup(
                    FocusGroupEntity(
                        name = cleanName,
                        description = "Shared $safeDuration min room",
                        inviteCode = code,
                        dailyGoalMinutes = safeDuration,
                        memberCount = 1,
                        isJoined = true,
                        createdAt = now
                    )
                )
                subscribeToRoom(code)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isConnecting = false,
                    errorMessage = mapGroupError(e)
                )
            }
        }
    }

    fun joinRoom(
        rawCode: String,
        user: AuthUser?,
        displayNameOverride: String,
        avatarTreeId: String
    ) {
        val db = firestore ?: run {
            _uiState.value = _uiState.value.copy(errorMessage = "Cloud Firestore is unavailable.")
            return
        }
        val safeUser = user ?: run {
            _uiState.value = _uiState.value.copy(errorMessage = "Sign in with Google or Email first to join a multi-device Group Study room.")
            return
        }
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length < 4) {
            _uiState.value = _uiState.value.copy(errorMessage = "Enter a valid 6-character room code.")
            return
        }

        _uiState.value = _uiState.value.copy(isConnecting = true, errorMessage = null)

        scope.launch(Dispatchers.IO) {
            try {
                val docRef = db.collection("study_rooms").document(code)
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    _uiState.value = _uiState.value.copy(
                        isConnecting = false,
                        errorMessage = "Room \"$code\" not found. Check the invite code or ask the host to create it."
                    )
                    return@launch
                }

                val now = System.currentTimeMillis()
                val myName = resolveMemberName(displayNameOverride, safeUser)
                val isHost = snap.getString("hostUid") == safeUser.uid
                val memberPayload = hashMapOf(
                    "uid" to safeUser.uid,
                    "displayName" to myName,
                    "avatarTreeId" to avatarTreeId,
                    "isHost" to isHost,
                    "joinedAtMs" to now
                )
                docRef.set(
                    mapOf(
                        "members" to mapOf(safeUser.uid to memberPayload),
                        "heartbeatServer" to FieldValue.serverTimestamp(),
                        "updatedAtMs" to now
                    ),
                    SetOptions.merge()
                ).await()

                val rName = snap.getString("roomName") ?: "Group Study"
                val dur = (snap.getLong("durationMinutes") ?: 25L).toInt()
                studentDao.insertGroup(
                    FocusGroupEntity(
                        name = rName,
                        description = "Shared $dur min room",
                        inviteCode = code,
                        dailyGoalMinutes = dur,
                        memberCount = ((snap.get("members") as? Map<*, *>)?.size ?: 1).coerceAtLeast(1),
                        isJoined = true,
                        createdAt = now
                    )
                )

                subscribeToRoom(code)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isConnecting = false,
                    errorMessage = mapGroupError(e)
                )
            }
        }
    }

    fun startOrResumeRoom() {
        val room = _uiState.value.activeRoom ?: return
        val db = firestore ?: return
        scope.launch(Dispatchers.IO) {
            try {
                val currentRem = GroupRoomTimerCalculator.computeRemainingSeconds(room, System.currentTimeMillis(), serverClockOffsetMs)
                val baseRem = if (room.status == GroupRoomStatus.COMPLETED || currentRem <= 0L) {
                    (room.durationMinutes * 60L).coerceAtLeast(60L)
                } else {
                    currentRem
                }
                lastCreditedRunTimestampMs = 0L
                db.collection("study_rooms").document(room.roomCode).set(
                    mapOf(
                        "status" to GroupRoomStatus.RUNNING.name,
                        "baseRemainingSeconds" to baseRem,
                        "pausedRemainingSeconds" to baseRem,
                        "startedAtServer" to FieldValue.serverTimestamp(),
                        "heartbeatServer" to FieldValue.serverTimestamp(),
                        "updatedAtMs" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = mapGroupError(e))
            }
        }
    }

    fun pauseRoom() {
        val room = _uiState.value.activeRoom ?: return
        val db = firestore ?: return
        val rem = GroupRoomTimerCalculator.computeRemainingSeconds(room, System.currentTimeMillis(), serverClockOffsetMs)
        scope.launch(Dispatchers.IO) {
            try {
                db.collection("study_rooms").document(room.roomCode).set(
                    mapOf(
                        "status" to GroupRoomStatus.PAUSED.name,
                        "pausedRemainingSeconds" to rem,
                        "baseRemainingSeconds" to rem,
                        "heartbeatServer" to FieldValue.serverTimestamp(),
                        "updatedAtMs" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = mapGroupError(e))
            }
        }
    }

    fun resetRoom() {
        val room = _uiState.value.activeRoom ?: return
        val db = firestore ?: return
        val fullSec = (room.durationMinutes * 60L).coerceAtLeast(60L)
        lastCreditedRunTimestampMs = 0L
        scope.launch(Dispatchers.IO) {
            try {
                db.collection("study_rooms").document(room.roomCode).set(
                    mapOf(
                        "status" to GroupRoomStatus.WAITING.name,
                        "pausedRemainingSeconds" to fullSec,
                        "baseRemainingSeconds" to fullSec,
                        "startedAtServer" to null,
                        "heartbeatServer" to FieldValue.serverTimestamp(),
                        "updatedAtMs" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(errorMessage = mapGroupError(e))
            }
        }
    }

    fun leaveRoom(user: AuthUser?) {
        val room = _uiState.value.activeRoom
        roomListener?.remove()
        roomListener = null
        tickJob?.cancel()
        tickJob = null
        _uiState.value = GroupStudyUiState()

        if (room != null && user != null && firestore != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    firestore.collection("study_rooms").document(room.roomCode)
                        .update("members.${user.uid}", FieldValue.delete())
                }
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    private fun subscribeToRoom(roomCode: String) {
        val db = firestore ?: return
        roomListener?.remove()
        roomListener = db.collection("study_rooms").document(roomCode)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    _uiState.value = _uiState.value.copy(
                        isConnecting = false,
                        errorMessage = mapGroupError(err)
                    )
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) return@addSnapshotListener

                val data = snap.data.orEmpty()
                val heartbeatTs = (data["heartbeatServer"] as? Timestamp)?.toDate()?.time
                if (heartbeatTs != null && !snap.metadata.hasPendingWrites()) {
                    serverClockOffsetMs = heartbeatTs - System.currentTimeMillis()
                }

                val startedAtTs = (data["startedAtServer"] as? Timestamp)?.toDate()?.time
                    ?: (data["updatedAtMs"] as? Number)?.toLong()
                    ?: 0L

                val membersMap = (data["members"] as? Map<*, *>).orEmpty()
                val parsedMembers = membersMap.values.mapNotNull { entry ->
                    val m = entry as? Map<*, *> ?: return@mapNotNull null
                    val uid = m["uid"] as? String ?: return@mapNotNull null
                    GroupMemberInfo(
                        uid = uid,
                        displayName = (m["displayName"] as? String).orEmpty().ifBlank { "Member" },
                        avatarTreeId = (m["avatarTreeId"] as? String).orEmpty(),
                        isHost = (m["isHost"] as? Boolean) ?: false,
                        joinedAtMs = (m["joinedAtMs"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedByDescending { it.isHost }

                val roomState = GroupStudyRoomState(
                    roomCode = (data["roomCode"] as? String) ?: roomCode,
                    roomName = (data["roomName"] as? String) ?: "Group Study",
                    hostUid = (data["hostUid"] as? String) ?: "",
                    hostName = (data["hostName"] as? String) ?: "",
                    durationMinutes = (data["durationMinutes"] as? Number)?.toInt() ?: 25,
                    status = GroupRoomStatus.fromString(data["status"] as? String),
                    baseRemainingSeconds = (data["baseRemainingSeconds"] as? Number)?.toLong() ?: 1500L,
                    startedAtServerMs = startedAtTs,
                    pausedRemainingSeconds = (data["pausedRemainingSeconds"] as? Number)?.toLong() ?: 1500L,
                    treeId = (data["treeId"] as? String) ?: "tree_default",
                    members = parsedMembers,
                    updatedAtMs = (data["updatedAtMs"] as? Number)?.toLong() ?: 0L
                )

                val rem = GroupRoomTimerCalculator.computeRemainingSeconds(
                    room = roomState,
                    localNowMs = System.currentTimeMillis(),
                    serverOffsetMs = serverClockOffsetMs
                )
                val prog = GroupRoomTimerCalculator.computeProgress(roomState, rem)

                _uiState.value = _uiState.value.copy(
                    activeRoom = roomState,
                    remainingSeconds = rem,
                    progress = prog,
                    isConnecting = false,
                    errorMessage = null,
                    completedSessionCredited = lastCreditedRunTimestampMs == roomState.startedAtServerMs && roomState.startedAtServerMs > 0L
                )

                startTickerIfNeeded(roomState)
            }
    }

    private fun startTickerIfNeeded(roomState: GroupStudyRoomState) {
        tickJob?.cancel()
        if (roomState.status != GroupRoomStatus.RUNNING) return

        tickJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                val active = _uiState.value.activeRoom ?: break
                if (active.status != GroupRoomStatus.RUNNING) break
                val rem = GroupRoomTimerCalculator.computeRemainingSeconds(
                    room = active,
                    localNowMs = System.currentTimeMillis(),
                    serverOffsetMs = serverClockOffsetMs
                )
                val prog = GroupRoomTimerCalculator.computeProgress(active, rem)
                _uiState.value = _uiState.value.copy(
                    remainingSeconds = rem,
                    progress = prog
                )
                if (rem <= 0L) {
                    handleSharedCompletion(active)
                    break
                }
                delay(400L)
            }
        }
    }

    private suspend fun handleSharedCompletion(room: GroupStudyRoomState) {
        if (room.startedAtServerMs > 0L && lastCreditedRunTimestampMs == room.startedAtServerMs) return
        lastCreditedRunTimestampMs = room.startedAtServerMs.coerceAtLeast(1L)
        onGroupFocusCompleted(room)
        _uiState.value = _uiState.value.copy(completedSessionCredited = true)
        runCatching {
            firestore?.collection("study_rooms")?.document(room.roomCode)?.set(
                mapOf(
                    "status" to GroupRoomStatus.COMPLETED.name,
                    "pausedRemainingSeconds" to 0L,
                    "updatedAtMs" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            )
        }
    }

    private fun resolveMemberName(override: String, user: AuthUser): String {
        return override.trim().takeIf { it.isNotBlank() }
            ?: user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore('@')
            ?: "Explorer"
    }

    private fun mapGroupError(e: Exception): String {
        if (e is FirebaseFirestoreException) {
            return when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Firestore rules need access for `study_rooms/{roomCode}` (allow read, write when request.auth != null)."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Network unavailable. Reconnect to sync Group Study Room."
                else -> e.localizedMessage ?: "Group sync error (${e.code.name})."
            }
        }
        return e.localizedMessage ?: "Could not connect to Group Study Room."
    }
}

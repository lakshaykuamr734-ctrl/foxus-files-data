package com.example

import android.app.Application
import com.example.camera.PlacementCameraManager
import com.example.data.local.DataStoreManager
import com.example.data.local.FocusForestDatabase
import com.example.data.repository.FocusRepositoryImpl
import com.example.domain.repository.FocusRepository
import com.example.lock.FocusLockManager
import com.example.placement.MovementDetectionManager
import com.example.sensors.OrientationSensorManager
import com.example.timer.TimerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusForestApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var database: FocusForestDatabase
        private set

    lateinit var repository: FocusRepository
        private set

    lateinit var dataStoreManager: DataStoreManager
        private set

    lateinit var sensorManager: OrientationSensorManager
        private set

    lateinit var cameraManager: PlacementCameraManager
        private set

    lateinit var movementManager: MovementDetectionManager
        private set

    lateinit var timerEngine: TimerEngine
        private set

    lateinit var lockManager: FocusLockManager
        private set

    lateinit var soundManager: com.example.audio.SoundFeedbackManager
        private set

    lateinit var authManager: com.example.auth.FirebaseAuthManager
        private set

    lateinit var cloudSyncManager: com.example.data.sync.CloudSyncManager
        private set

    lateinit var groupStudyManager: com.example.data.sync.GroupStudyManager
        private set

    lateinit var aiCoachService: com.example.ai.FocusAiCoachService
        private set

    lateinit var playBillingManager: com.example.billing.PlayBillingManager
        private set

    override fun onCreate() {
        super.onCreate()
        // Install Firebase App Check before FirebaseAuth / FirebaseAI clients initialize
        com.example.ai.configureAppCheck(this, null)
        database = FocusForestDatabase.getInstance(this)
        repository = FocusRepositoryImpl(database.focusDao())
        dataStoreManager = DataStoreManager(this)

        authManager = com.example.auth.FirebaseAuthManager(this)
        cloudSyncManager = com.example.data.sync.CloudSyncManager(
            context = this,
            database = database,
            repository = repository,
            dataStore = dataStoreManager,
            scope = appScope
        )
        groupStudyManager = com.example.data.sync.GroupStudyManager(
            studentDao = database.studentProductivityDao(),
            scope = appScope,
            onGroupFocusCompleted = { room ->
                val endMs = System.currentTimeMillis()
                val startMs = room.startedAtServerMs.takeIf { it > 0L }
                    ?: (endMs - room.durationMinutes * 60_000L)
                repository.recordCompletedSession(
                    startTime = startMs,
                    endTime = endMs,
                    plannedMinutes = room.durationMinutes,
                    actualSeconds = (room.durationMinutes * 60L).coerceAtLeast(60L),
                    mode = com.example.domain.model.FocusMode.STANDARD,
                    movementEvents = 0,
                    treeSpecies = room.treeId.ifBlank { "tree_default" },
                    sessionId = startMs,
                    note = "Group: ${room.roomName} (${room.roomCode})"
                )
                cloudSyncManager.notifyLocalMutation()
            }
        )
        aiCoachService = com.example.ai.FocusAiCoachService()
        playBillingManager = com.example.billing.PlayBillingManager(
            context = this,
            scope = appScope,
            onVerifiedProductOwned = { productId ->
                when (productId) {
                    com.example.billing.PlayConsoleProducts.PRODUCT_PRO_YEARLY,
                    com.example.billing.PlayConsoleProducts.PRODUCT_PRO_MONTHLY,
                    com.example.billing.PlayConsoleProducts.PRODUCT_PRO_SANCTUARY -> {
                        com.example.blocking.BlockerPrefsStore.setProUnlocked(this, true, productId)
                    }
                    com.example.billing.PlayConsoleProducts.PRODUCT_PEACOCK_VIP -> {
                        appScope.launch(Dispatchers.IO) {
                            dataStoreManager.addOwnedTree(com.example.domain.tree.TreeCatalog.ROYAL_PEACOCK_TREE.id)
                            cloudSyncManager.notifyLocalMutation()
                        }
                    }
                    com.example.billing.PlayConsoleProducts.PRODUCT_ALL_TREES_BUNDLE -> {
                        appScope.launch(Dispatchers.IO) {
                            com.example.domain.tree.TreeCatalog.ALL_TREES.forEach { tree ->
                                dataStoreManager.addOwnedTree(tree.id)
                            }
                            cloudSyncManager.notifyLocalMutation()
                        }
                    }
                }
            }
        )
        sensorManager = OrientationSensorManager(this)
        cameraManager = PlacementCameraManager(this)
        movementManager = MovementDetectionManager(this, sensorManager, cameraManager, appScope)
        timerEngine = TimerEngine(appScope)
        lockManager = FocusLockManager(this)
        soundManager = com.example.audio.SoundFeedbackManager(this, appScope)
    }
}

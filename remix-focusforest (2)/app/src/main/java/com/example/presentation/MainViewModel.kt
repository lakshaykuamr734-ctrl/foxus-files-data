package com.example.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FocusForestApp
import com.example.ai.AiCoachStatus
import com.example.ai.CoachMessage
import com.example.ai.StudentFocusContext
import com.example.domain.model.Achievement
import com.example.domain.model.FocusMode
import com.example.domain.model.FocusSession
import com.example.domain.model.ForestProgress
import com.example.domain.model.MovementSensitivity
import com.example.domain.model.MovementState
import com.example.domain.model.SessionState
import com.example.domain.model.Tree
import com.example.domain.model.TreeStage
import com.example.domain.profile.GenuineRewardsSummary
import com.example.domain.profile.ProfileRewardsEngine
import com.example.placement.PlacementDiagnostics
import com.example.service.FocusForegroundService
import com.example.domain.analytics.FocusAnalyticsEngine
import com.example.domain.analytics.ProductivityAnalyticsSummary
import com.example.domain.model.FocusJourneyEngine
import com.example.domain.model.FocusJourneyState
import com.example.domain.planner.PlannerStatsSummary
import com.example.domain.planner.StudyPlannerEngine
import com.example.data.local.entity.AiCoachMessageEntity
import com.example.data.local.entity.FocusScheduleEntity
import com.example.data.local.entity.StudyChapterEntity
import com.example.data.local.entity.StudyExamEntity
import com.example.data.local.entity.StudySubjectEntity
import com.example.data.local.entity.StudyTaskEntity
import com.example.domain.planner.StudyTaskCategory
import com.example.domain.tree.SpeciesGrowthProgress
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeGrowthProgressionEngine
import com.example.domain.tree.TreeGrowthStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TimerProfile {
    STANDARD,
    POMODORO,
    CUSTOM
}

data class SessionCompletedResult(
    val session: FocusSession,
    val tree: Tree,
    val earnedXP: Int,
    val treeStage: TreeStage,
    val speciesStage: TreeGrowthStage = TreeGrowthStage.fromStageNumber(tree.growthLevel),
    val previousSpeciesStage: TreeGrowthStage = speciesStage,
    val completedMinutesAdded: Int = session.plannedDurationMinutes,
    val offerPomodoroBreakMinutes: Int = 0,
    val autoUnlockedTreeName: String? = null
)

data class MainUiState(
    val selectedDurationMinutes: Int = 25,
    val isCustomDuration: Boolean = false,
    val timerProfile: TimerProfile = TimerProfile.STANDARD,
    val pomodoroBreakMinutes: Int = 5,
    val isPomodoroBreakActive: Boolean = false,
    val pomodoroCyclesCompleted: Int = 0,
    val wasRecoveredFromBackground: Boolean = false,
    val selectedMode: FocusMode = FocusMode.PLACEMENT,
    val sessionState: SessionState = SessionState.IDLE,
    val movementState: MovementState = MovementState.IDLE,
    val remainingSeconds: Long = 25 * 60L,
    val elapsedSeconds: Long = 0L,
    val timerProgress: Float = 0f,
    val calibrationProgress: Float = 0f,
    val returnProgress: Float = 0f,
    val movementEventsCount: Int = 0,
    val showEndConfirmation: Boolean = false,
    val completedResult: SessionCompletedResult? = null,
    val cameraPermissionGranted: Boolean = false,
    val cameraPermissionExplanationNeeded: Boolean = false,
    val activeNavTab: Int = 0, // 0: Forest, 1: Focus, 2: Stats, 3: History, 4: Settings
    val historyFilter: String = "ALL",
    val sensitivity: MovementSensitivity = MovementSensitivity.MEDIUM,
    val autoResume: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val warningSoundEnabled: Boolean = true,
    val completionSoundEnabled: Boolean = true,
    val ambientSoundEnabled: Boolean = false,
    val treeStyle: String = "PINE",
    val reducedMotion: Boolean = false,
    val dayNightMode: String = "NIGHT",
    val onboardingCompleted: Boolean = false,
    val showCinematicIntro: Boolean = true,
    val dailyGoalMinutes: Int = 120,
    val strictLockEnabled: Boolean = false,
    val isStrictLockActive: Boolean = false,
    val dndDuringFocusEnabled: Boolean = false,
    val keepScreenAwakeEnabled: Boolean = true,
    val selectedFocusSubjectOrTask: String = "",
    val lockState: com.example.lock.FocusLockState = com.example.lock.FocusLockState(),
    val isDebugModeEnabled: Boolean = false,
    val diagnostics: PlacementDiagnostics = PlacementDiagnostics()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FocusForestApp
    private val repository = app.repository
    private val dataStore = app.dataStoreManager
    private val studentDao = app.database.studentProductivityDao()
    private val aiCoachService = app.aiCoachService
    private val timerEngine = app.timerEngine
    private val movementManager = app.movementManager
    val lockManager = app.lockManager
    val soundManager = app.soundManager
    val authManager = app.authManager
    val cloudSyncManager = app.cloudSyncManager
    val groupStudyManager = app.groupStudyManager
    val playBillingManager = app.playBillingManager
    private val adminRepo = com.example.data.sync.AdminFirestoreRepository()

    val authState = authManager.authState
    val cloudSyncStatus = cloudSyncManager.syncStatus
    val groupStudyState = groupStudyManager.uiState
    val playBillingState = playBillingManager.billingState

    private val _isProUnlocked = MutableStateFlow(com.example.blocking.BlockerPrefsStore.isProUnlocked(app))
    val isProUnlocked: StateFlow<Boolean> = _isProUnlocked.asStateFlow()

    private val _ownerBillingConfig = MutableStateFlow(
        com.example.data.sync.OwnerBillingConfig(
            upiId = com.example.blocking.BlockerPrefsStore.getOwnerUpiId(app),
            payeeName = com.example.blocking.BlockerPrefsStore.getOwnerPayeeName(app),
            yearlyPriceInr = com.example.blocking.BlockerPrefsStore.getProYearlyInr(app),
            monthlyPriceInr = com.example.blocking.BlockerPrefsStore.getProMonthlyInr(app)
        )
    )
    val ownerBillingConfig: StateFlow<com.example.data.sync.OwnerBillingConfig> = _ownerBillingConfig.asStateFlow()

    private val _appUpdateConfig = MutableStateFlow(com.example.data.sync.AppUpdateConfig())
    val appUpdateConfig: StateFlow<com.example.data.sync.AppUpdateConfig> = _appUpdateConfig.asStateFlow()
    private val _appUpdateDismissedVersion = MutableStateFlow(0)
    val appUpdateDismissedVersion: StateFlow<Int> = _appUpdateDismissedVersion.asStateFlow()

    data class AdminConsoleUiState(
        val users: List<com.example.data.sync.AdminUserRecord> = emptyList(),
        val rooms: List<com.example.data.sync.GroupStudyRoomState> = emptyList(),
        val pendingClaims: List<com.example.data.sync.PendingUpiClaim> = emptyList(),
        val auditLogs: List<com.example.data.sync.AdminAuditLogRecord> = emptyList(),
        val isLoading: Boolean = false,
        val isTransferringPro: Boolean = false,
        val transferResultMessage: String? = null,
        val errorMessage: String? = null
    )

    private val _isAdminUser = MutableStateFlow(false)
    val isAdminUser: StateFlow<Boolean> = _isAdminUser.asStateFlow()

    private val _adminConsoleState = MutableStateFlow(AdminConsoleUiState())
    val adminConsoleState: StateFlow<AdminConsoleUiState> = _adminConsoleState.asStateFlow()

    private val _liveIncomingPaymentClaim = MutableStateFlow<com.example.data.sync.PendingUpiClaim?>(null)
    val liveIncomingPaymentClaim: StateFlow<com.example.data.sync.PendingUpiClaim?> = _liveIncomingPaymentClaim.asStateFlow()
    private val seenIncomingClaimIds = mutableSetOf<String>()

    private val _razorpayPaymentStatus = MutableStateFlow<String?>(null)
    val razorpayPaymentStatus: StateFlow<String?> = _razorpayPaymentStatus.asStateFlow()
    private var pendingRazorpayPlanLabel: String = "PRO"

    private val unlockCodeService: com.example.domain.tree.UnlockCodeService =
        com.example.domain.tree.ProductionUnlockCodeService()

    val ownedTrees: androidx.compose.runtime.State<Set<String>> =
        androidx.compose.runtime.mutableStateOf(setOf("tree_default")).also { mutableState ->
            viewModelScope.launch {
                dataStore.ownedTrees.collectLatest { mutableState.value = it }
            }
        }

    val activeTreeId: androidx.compose.runtime.State<String> =
        androidx.compose.runtime.mutableStateOf("tree_default").also { mutableState ->
            viewModelScope.launch {
                dataStore.activeTreeId.collectLatest { mutableState.value = it }
            }
        }

    private val ownedTreesFlow: StateFlow<Set<String>> = dataStore.ownedTrees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), setOf("tree_default"))

    private val activeTreeIdFlow: StateFlow<String> = dataStore.activeTreeId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "tree_default")

    val profileDisplayName: StateFlow<String> = dataStore.profileDisplayName
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val profileStudyGoalNote: StateFlow<String> = dataStore.profileStudyGoalNote
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val profileAvatarTreeId: StateFlow<String> = dataStore.profileAvatarTreeId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val dailyGoalMinutesFlow: StateFlow<Int> = dataStore.dailyGoalMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 120)

    private val _currentSessionTreeId = MutableStateFlow("tree_default")
    val currentSessionTreeId: StateFlow<String> = _currentSessionTreeId.asStateFlow()

    private var activeSessionTrackingId: Long = 0L
    private var isCompletingSession: Boolean = false

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    // Narrow derived UI flows so 1s timer ticks / sensor diagnostics do NOT recompose outer chrome & idle tabs
    val isFocusingFlow: StateFlow<Boolean> = _uiState
        .map { state ->
            state.sessionState != SessionState.IDLE &&
                state.sessionState != SessionState.COMPLETED &&
                state.sessionState != SessionState.INTERRUPTED
        }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val dayNightModeFlow: StateFlow<String> = _uiState
        .map { it.dayNightMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "NIGHT")

    private val _systemReducedMotion = MutableStateFlow(false)

    val reducedMotionFlow: StateFlow<Boolean> = combine(
        _uiState.map { it.reducedMotion }.distinctUntilChanged(),
        _systemReducedMotion
    ) { userPref, systemPref -> userPref || systemPref }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val historyFilterFlow: StateFlow<String> = _uiState
        .map { it.historyFilter }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "ALL")

    val timerSnapshotFlow: StateFlow<com.example.timer.TimerSnapshot> = timerEngine.snapshot

    val activeNavTabFlow: StateFlow<Int> = _uiState
        .map { it.activeNavTab }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val onboardingCompletedFlow: StateFlow<Boolean> = _uiState
        .map { it.onboardingCompleted }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val showCinematicIntroFlow: StateFlow<Boolean> = _uiState
        .map { it.showCinematicIntro }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val selectedModeFlow: StateFlow<FocusMode> = _uiState
        .map { it.selectedMode }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FocusMode.PLACEMENT)

    val forestProgress: StateFlow<ForestProgress> = repository.getForestProgress()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ForestProgress()
        )

    val allTrees: StateFlow<List<Tree>> = repository.getAllTrees()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val todayStats = repository.getTodayStats()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            null
        )

    val recentStats = repository.getRecentStats()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val allSessions: StateFlow<List<FocusSession>> = repository.getAllSessions()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val achievements: StateFlow<List<Achievement>> = repository.getAchievements()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val focusJourney: StateFlow<FocusJourneyState> = combine(
        repository.getAllTrees(),
        repository.getAllSessions(),
        repository.getForestProgress()
    ) { trees, sessions, progress ->
        FocusJourneyEngine.buildJourneyState(
            trees = trees,
            sessions = sessions,
            progress = progress
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FocusJourneyState()
    )

    val speciesGrowthMap: StateFlow<Map<String, SpeciesGrowthProgress>> = combine(
        repository.getAllSessions(),
        repository.getAllTrees(),
        dataStore.speciesGrowthSnapshot
    ) { sessions, trees, snapshotRaw ->
        val decodedSnapshot = TreeGrowthProgressionEngine.decodeSnapshot(snapshotRaw)
        TreeGrowthProgressionEngine.calculateAllSpeciesProgress(
            sessions = sessions,
            trees = trees,
            snapshotMap = decodedSnapshot
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TreeCatalog.ALL_TREES.associate { it.id to SpeciesGrowthProgress(treeId = it.id) }
    )

    val activeSpeciesGrowth: StateFlow<SpeciesGrowthProgress> = combine(
        speciesGrowthMap,
        dataStore.activeTreeId
    ) { growthMap, currentActiveId ->
        val canonicalId = TreeCatalog.findBySpeciesOrId(currentActiveId).id
        growthMap[canonicalId] ?: SpeciesGrowthProgress(treeId = canonicalId)
    }.distinctUntilChanged().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SpeciesGrowthProgress(treeId = TreeCatalog.DEFAULT_TREE_ID)
    )

    val studySubjects: StateFlow<List<StudySubjectEntity>> = studentDao.getAllSubjectsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyChapters: StateFlow<List<StudyChapterEntity>> = studentDao.getAllChaptersFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyTasks: StateFlow<List<StudyTaskEntity>> = studentDao.getAllTasksFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studyExams: StateFlow<List<StudyExamEntity>> = studentDao.getAllExamsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val studySchedules: StateFlow<List<FocusScheduleEntity>> = studentDao.getAllSchedulesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val plannerStats: StateFlow<PlannerStatsSummary> = combine(
        studySubjects,
        studyChapters,
        studyTasks,
        studyExams,
        studySchedules
    ) { subjects, chapters, tasks, exams, schedules ->
        StudyPlannerEngine.buildSummary(
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            exams = exams,
            schedules = schedules
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        PlannerStatsSummary()
    )

    val analyticsSummary: StateFlow<ProductivityAnalyticsSummary> = combine(
        allSessions,
        plannerStats
    ) { sessions, planner ->
        FocusAnalyticsEngine.buildAnalytics(
            sessions = sessions,
            plannerStats = planner
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ProductivityAnalyticsSummary()
    )

    val rewardsSummary: StateFlow<GenuineRewardsSummary> = combine(
        combine(forestProgress, ownedTreesFlow, activeTreeIdFlow) { p, owned, active -> Triple(p, owned, active) },
        combine(speciesGrowthMap, achievements) { growth, ach -> growth to ach },
        combine(analyticsSummary, plannerStats) { analytics, planner -> analytics to planner }
    ) { (progress, owned, active), (growth, achList), (analytics, planner) ->
        ProfileRewardsEngine.buildRewardsSummary(
            progress = progress,
            ownedTreeIds = owned,
            activeTreeId = active,
            speciesGrowthMap = growth,
            achievements = achList,
            analytics = analytics,
            plannerStats = planner
        )
    }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ProfileRewardsEngine.buildRewardsSummary(
            progress = ForestProgress(),
            ownedTreeIds = setOf(TreeCatalog.DEFAULT_TREE_ID),
            activeTreeId = TreeCatalog.DEFAULT_TREE_ID,
            speciesGrowthMap = TreeCatalog.ALL_TREES.associate { it.id to SpeciesGrowthProgress(treeId = it.id) },
            achievements = emptyList(),
            analytics = ProductivityAnalyticsSummary(),
            plannerStats = PlannerStatsSummary()
        )
    )

    val recentGroups: StateFlow<List<com.example.data.local.entity.FocusGroupEntity>> =
        studentDao.getAllGroupsFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val streamingCoachMessage = MutableStateFlow<CoachMessage?>(null)
    private val _coachStatus = MutableStateFlow<AiCoachStatus>(AiCoachStatus.Ready)
    val coachStatus: StateFlow<AiCoachStatus> = _coachStatus.asStateFlow()

    private val _lastFailedCoachPrompt = MutableStateFlow<String?>(null)
    val lastFailedCoachPrompt: StateFlow<String?> = _lastFailedCoachPrompt.asStateFlow()

    private var coachStreamJob: kotlinx.coroutines.Job? = null

    val coachMessages: StateFlow<List<CoachMessage>> = combine(
        studentDao.getAllCoachMessagesFlow(),
        streamingCoachMessage
    ) { persisted, liveStream ->
        val mapped = persisted.map { entity ->
            CoachMessage(
                id = entity.id,
                isUser = entity.isUser,
                text = entity.text,
                timestamp = entity.timestamp,
                isStreaming = false
            )
        }
        if (liveStream != null) mapped + liveStream else mapped
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private var hasUserExplicitlySelectedDuration: Boolean = false
    private var hasCheckedCinematicIntro: Boolean = false
    private var billingConfigListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var appUpdateListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var userProStatusListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var pendingClaimsListener: com.google.firebase.firestore.ListenerRegistration? = null

    init {
        // Real-time owner pricing / UPI updates across ALL online user devices
        billingConfigListener = adminRepo.observeBillingConfig { cfg ->
            _ownerBillingConfig.value = cfg
            com.example.blocking.BlockerPrefsStore.saveOwnerPaymentConfig(
                context = app,
                upiId = cfg.upiId,
                payeeName = cfg.payeeName,
                yearlyInr = cfg.yearlyPriceInr,
                monthlyInr = cfg.monthlyPriceInr
            )
        }
        // Live OTA App Update listener + initial fetch so older APKs receive notification & persistent popup immediately
        appUpdateListener = adminRepo.observeAppUpdateConfig { upd ->
            handleRemoteAppUpdateConfig(upd)
        }
        viewModelScope.launch(Dispatchers.IO) {
            adminRepo.fetchAppUpdateConfig().onSuccess { upd ->
                handleRemoteAppUpdateConfig(upd)
            }
        }
        com.example.notifications.MotivationalNotificationScheduler.schedulePeriodic(app)

        // Automatically unlock PRO & record verified receipt when Google Play Billing confirms a PRO SKU
        viewModelScope.launch {
            playBillingManager.billingState
                .collect { pb ->
                    val ownsProSku = pb.ownedProductIds.any {
                        it == com.example.billing.PlayConsoleProducts.PRODUCT_PRO_YEARLY ||
                            it == com.example.billing.PlayConsoleProducts.PRODUCT_PRO_MONTHLY ||
                            it == com.example.billing.PlayConsoleProducts.PRODUCT_PRO_SANCTUARY
                    }
                    if (ownsProSku) {
                        val receipt = pb.latestVerifiedReceipt
                        if (!_isProUnlocked.value) {
                            markProUnlockedFromVerifiedPayment(
                                planLabel = receipt?.productId ?: "PLAY_PRO",
                                purchaseToken = receipt?.purchaseToken.orEmpty(),
                                orderId = receipt?.orderId.orEmpty(),
                                productId = receipt?.productId.orEmpty()
                            )
                        } else if (receipt != null && receipt.purchaseToken.isNotBlank()) {
                            authState.value.user?.let { u ->
                                adminRepo.recordVerifiedPlayPurchaseReceipt(
                                    uid = u.uid,
                                    email = u.email.orEmpty(),
                                    purchaseToken = receipt.purchaseToken,
                                    orderId = receipt.orderId,
                                    productId = receipt.productId,
                                    planLabel = receipt.productId
                                )
                            }
                        }
                    }
                }
        }

        // Coordinate cloud sync, real-time Admin PRO status, Global Competition Rooms & account isolation
        viewModelScope.launch {
            authManager.authState
                .map { it.user }
                .distinctUntilChanged { a, b -> a?.uid == b?.uid }
                .collect { user ->
                    cloudSyncManager.onAuthUserChanged(user)
                    userProStatusListener?.remove()
                    userProStatusListener = null
                    if (user != null) {
                        userProStatusListener = adminRepo.observeUserProStatus(user.uid) { unlocked, explicitlyRevoked ->
                            if (unlocked) {
                                com.example.blocking.BlockerPrefsStore.setProUnlocked(app, true, "CLOUD_PRO")
                                _isProUnlocked.value = true
                            } else if (explicitlyRevoked) {
                                com.example.blocking.BlockerPrefsStore.setProUnlocked(app, false, "")
                                _isProUnlocked.value = false
                            }
                        }
                        groupStudyManager.subscribeToPublicCompetitionRooms()
                        val initialEmailAdmin = com.example.domain.admin.OwnerAdminPolicy.isVerifiedOwnerEmail(user.email)
                        _isAdminUser.value = initialEmailAdmin
                        viewModelScope.launch(Dispatchers.IO) {
                            val serverVerified = adminRepo.verifyServerAdminRole(user.uid, user.email)
                            _isAdminUser.value = initialEmailAdmin || serverVerified
                            syncOwnerPendingClaimsListener(user.email, initialEmailAdmin || serverVerified)
                        }
                    } else {
                        _isAdminUser.value = false
                        pendingClaimsListener?.remove()
                        pendingClaimsListener = null
                        _liveIncomingPaymentClaim.value = null
                        groupStudyManager.stopPublicRoomsListener()
                    }
                }
        }

        // Evaluate and sync genuine achievements whenever stored activity changes (sessions, trees, tasks, growth)
        viewModelScope.launch {
            combine(
                combine(achievements, allSessions, allTrees) { ach, sessions, trees -> Triple(ach, sessions, trees) },
                combine(forestProgress, speciesGrowthMap) { prog, growth -> prog to growth },
                combine(analyticsSummary, plannerStats) { analytics, planner -> analytics to planner }
            ) { (existingAch, sessions, trees), (progress, growth), (analytics, planner) ->
                if (existingAch.isEmpty()) {
                    existingAch
                } else {
                    val evaluated = ProfileRewardsEngine.evaluateAchievements(
                        existingCatalog = existingAch,
                        sessions = sessions,
                        trees = trees,
                        progress = progress,
                        speciesGrowthMap = growth,
                        analytics = analytics,
                        plannerStats = planner
                    )
                    if (evaluated != existingAch) evaluated else emptyList()
                }
            }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collectLatest { updates ->
                    if (updates.isNotEmpty()) {
                        repository.syncAchievements(updates)
                    }
                }
        }

        // Keep DataStore growth snapshot synced directly from authoritative Room completed sessions on background thread
        viewModelScope.launch {
            combine(
                repository.getAllSessions(),
                repository.getAllTrees()
            ) { sessions, trees ->
                val map = TreeGrowthProgressionEngine.calculateAllSpeciesProgress(sessions = sessions, trees = trees)
                TreeGrowthProgressionEngine.encodeSnapshot(map)
            }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collectLatest { encoded ->
                    if (encoded.isNotBlank()) {
                        dataStore.saveSpeciesGrowthSnapshot(encoded)
                    }
                }
        }
        // Automatically unlock Royal Peacock Celestia whenever any genuinely COMPLETED session reaches >= 120 minutes (2 hours)
        viewModelScope.launch {
            allSessions
                .collectLatest { sessions ->
                    val qualified2h = sessions.any {
                        it.status == "COMPLETED" && (
                            it.plannedDurationMinutes >= 120 ||
                                TreeGrowthProgressionEngine.calculateGenuineSessionMinutes(it) >= 120
                            )
                    }
                    if (qualified2h && !ownedTrees.value.contains(TreeCatalog.ROYAL_PEACOCK_TREE.id)) {
                        dataStore.addOwnedTree(TreeCatalog.ROYAL_PEACOCK_TREE.id)
                    }
                }
        }

        // Batched single DataStore observer (prevents ~20 redundant UI state recompositions on startup)
        viewModelScope.launch {
            dataStore.rawPreferencesFlow.collectLatest { prefs ->
                val defaultDur = prefs[com.example.data.local.DataStoreManager.KEY_DEFAULT_DURATION] ?: 25
                val placementDef = prefs[com.example.data.local.DataStoreManager.KEY_PLACEMENT_DEFAULT] ?: true
                val sensStr = prefs[com.example.data.local.DataStoreManager.KEY_MOVEMENT_SENSITIVITY] ?: "MEDIUM"
                val sens = try { MovementSensitivity.valueOf(sensStr) } catch (_: Exception) { MovementSensitivity.MEDIUM }
                val autoRes = prefs[com.example.data.local.DataStoreManager.KEY_AUTO_RESUME] ?: true
                val vib = prefs[com.example.data.local.DataStoreManager.KEY_VIBRATION_ENABLED] ?: true
                val warnSound = prefs[com.example.data.local.DataStoreManager.KEY_WARNING_SOUND_ENABLED] ?: true
                val compSound = prefs[com.example.data.local.DataStoreManager.KEY_COMPLETION_SOUND_ENABLED] ?: true
                val ambSound = prefs[com.example.data.local.DataStoreManager.KEY_AMBIENT_SOUND_ENABLED] ?: false
                val dnm = "NIGHT"
                val dailyGoal = (prefs[com.example.data.local.DataStoreManager.KEY_DAILY_GOAL_MINUTES] ?: 120).coerceIn(15, 720)
                val treeSt = prefs[com.example.data.local.DataStoreManager.KEY_TREE_STYLE] ?: "PINE"
                val redMotion = prefs[com.example.data.local.DataStoreManager.KEY_REDUCED_MOTION] ?: false
                val onbVer = prefs[com.example.data.local.DataStoreManager.KEY_ONBOARDING_VERSION] ?: 0
                val onbCompleted = (prefs[com.example.data.local.DataStoreManager.KEY_ONBOARDING_COMPLETED] ?: false) &&
                    onbVer >= com.example.data.local.DataStoreManager.CURRENT_ONBOARDING_VERSION
                val introSeen = prefs[com.example.data.local.DataStoreManager.KEY_CINEMATIC_INTRO_SEEN] ?: false
                val strict = prefs[com.example.data.local.DataStoreManager.KEY_STRICT_LOCK_ENABLED] ?: false
                val dnd = prefs[com.example.data.local.DataStoreManager.KEY_DND_DURING_FOCUS_ENABLED] ?: false
                val awake = prefs[com.example.data.local.DataStoreManager.KEY_KEEP_SCREEN_AWAKE_ENABLED] ?: true
                val dbg = prefs[com.example.data.local.DataStoreManager.KEY_DEBUG_DIAGNOSTICS_ENABLED] ?: false

                movementManager.sensitivity = sens
                movementManager.isVibrationEnabled = vib
                movementManager.isDiagnosticsEnabled = dbg
                lockManager.setStrictLockPreference(strict)
                lockManager.setDndPreference(dnd)
                lockManager.setKeepScreenAwakePreference(awake)

                val current = _uiState.value
                val showIntroNow = if (!hasCheckedCinematicIntro) {
                    hasCheckedCinematicIntro = true
                    current.sessionState == SessionState.IDLE
                } else {
                    current.showCinematicIntro
                }

                val shouldUpdateDuration = !hasUserExplicitlySelectedDuration && current.sessionState == SessionState.IDLE
                if (shouldUpdateDuration && current.selectedDurationMinutes != defaultDur) {
                    timerEngine.configure(defaultDur)
                }

                if (current.sessionState == SessionState.ACTIVE) {
                    soundManager.startAmbientSound(ambSound)
                } else {
                    soundManager.stopFocusAmbientOnly()
                }

                _uiState.value = current.copy(
                    selectedDurationMinutes = if (shouldUpdateDuration) defaultDur else current.selectedDurationMinutes,
                    isCustomDuration = if (shouldUpdateDuration) false else current.isCustomDuration,
                    selectedMode = if (current.sessionState == SessionState.IDLE) {
                        if (placementDef) FocusMode.PLACEMENT else FocusMode.STANDARD
                    } else current.selectedMode,
                    sensitivity = sens,
                    autoResume = autoRes,
                    vibrationEnabled = vib,
                    warningSoundEnabled = warnSound,
                    completionSoundEnabled = compSound,
                    ambientSoundEnabled = ambSound,
                    dayNightMode = dnm,
                    dailyGoalMinutes = dailyGoal,
                    treeStyle = treeSt,
                    reducedMotion = redMotion,
                    onboardingCompleted = onbCompleted,
                    showCinematicIntro = showIntroNow,
                    strictLockEnabled = strict,
                    dndDuringFocusEnabled = dnd,
                    keepScreenAwakeEnabled = awake,
                    isDebugModeEnabled = dbg
                )
            }
        }

        viewModelScope.launch {
            lockManager.lockState.collectLatest { state ->
                _uiState.value = _uiState.value.copy(
                    isStrictLockActive = state.isLockActive,
                    lockState = state
                )
            }
        }

        // Observe Timer Engine
        viewModelScope.launch {
            timerEngine.snapshot.collectLatest { snapshot ->
                _uiState.value = _uiState.value.copy(
                    remainingSeconds = snapshot.remainingSeconds,
                    elapsedSeconds = snapshot.elapsedSeconds,
                    timerProgress = snapshot.progress,
                    sessionState = snapshot.sessionState
                )
            }
        }

        // Recover any interrupted active focus session across process restart
        viewModelScope.launch {
            recoverPersistedSessionIfAny()
        }

        // Observe Movement Detection
        viewModelScope.launch {
            movementManager.movementState.collectLatest { moveState ->
                _uiState.value = _uiState.value.copy(movementState = moveState)
                handleMovementStateChange(moveState)
            }
        }

        viewModelScope.launch {
            movementManager.calibrationProgress.collectLatest { prog ->
                _uiState.value = _uiState.value.copy(calibrationProgress = prog)
            }
        }

        viewModelScope.launch {
            movementManager.returnProgress.collectLatest { prog ->
                _uiState.value = _uiState.value.copy(returnProgress = prog)
            }
        }

        viewModelScope.launch {
            movementManager.diagnostics.collectLatest { diag ->
                if (_uiState.value.isDebugModeEnabled) {
                    _uiState.value = _uiState.value.copy(diagnostics = diag)
                }
            }
        }

        // Refresh lock & OS notification capabilities off Main thread after startup
        viewModelScope.launch(Dispatchers.IO) {
            lockManager.refreshCapabilities()
        }

        viewModelScope.launch {
            movementManager.movementEventsCount.collectLatest { count ->
                _uiState.value = _uiState.value.copy(movementEventsCount = count)
            }
        }

        // Observe Foreground Service remote actions
        viewModelScope.launch {
            FocusForegroundService.serviceActions.collectLatest { action ->
                when (action) {
                    "PAUSE" -> pauseSession()
                    "RESUME" -> resumeSession()
                    "STOP" -> confirmEndSession()
                }
            }
        }

        // Keep session preview tree synced with active tree while no session is active
        viewModelScope.launch {
            dataStore.activeTreeId.collectLatest { savedTreeId ->
                if (!isSessionActive()) {
                    _currentSessionTreeId.value = TreeCatalog.findBySpeciesOrId(savedTreeId).id
                }
            }
        }
    }

    private fun handleMovementStateChange(moveState: MovementState) {
        val currentSessionState = _uiState.value.sessionState
        if (currentSessionState == SessionState.ACTIVE && moveState == MovementState.MOVED) {
            soundManager.playWarningChime(_uiState.value.warningSoundEnabled)
            timerEngine.pause(isMovementWarning = true)
        } else if ((currentSessionState == SessionState.MOVED_WARNING || currentSessionState == SessionState.RESTORED) && moveState == MovementState.NORMAL) {
            if (_uiState.value.autoResume) {
                resumeSession()
            } else {
                timerEngine.markRestored()
            }
        } else if (currentSessionState == SessionState.MOVED_WARNING && moveState == MovementState.RETURNING) {
            // Keep timer paused but mark position restored so UI reflects returning verification
            timerEngine.markRestored()
        } else if (currentSessionState == SessionState.RESTORED && moveState == MovementState.MOVED) {
            // Moved again during return verification
            soundManager.playWarningChime(_uiState.value.warningSoundEnabled)
            timerEngine.pause(isMovementWarning = true)
        }
    }

    private fun isSessionActive(): Boolean {
        return when (_uiState.value.sessionState) {
            SessionState.ACTIVE,
            SessionState.PAUSED,
            SessionState.CALIBRATING,
            SessionState.MOVED_WARNING,
            SessionState.RESTORED -> true
            SessionState.IDLE,
            SessionState.COMPLETED,
            SessionState.INTERRUPTED -> false
        }
    }

    fun selectDuration(minutes: Int) {
        if (isSessionActive()) return
        hasUserExplicitlySelectedDuration = true
        val safeMinutes = minutes.coerceIn(1, 720)
        val isCustom = !listOf(15, 25, 45, 60).contains(safeMinutes)
        _uiState.value = _uiState.value.copy(
            selectedDurationMinutes = safeMinutes,
            isCustomDuration = isCustom,
            timerProfile = if (isCustom) TimerProfile.CUSTOM else TimerProfile.STANDARD
        )
        timerEngine.configure(safeMinutes)
    }

    fun selectPresetDuration(minutes: Int) {
        if (isSessionActive()) return
        hasUserExplicitlySelectedDuration = true
        val safeMinutes = minutes.coerceIn(1, 720)
        _uiState.value = _uiState.value.copy(
            selectedDurationMinutes = safeMinutes,
            isCustomDuration = false,
            timerProfile = TimerProfile.STANDARD
        )
        timerEngine.configure(safeMinutes)
    }

    fun applyCustomDuration(minutes: Int) {
        if (isSessionActive()) return
        hasUserExplicitlySelectedDuration = true
        val safeMinutes = minutes.coerceIn(1, 720)
        _uiState.value = _uiState.value.copy(
            selectedDurationMinutes = safeMinutes,
            isCustomDuration = true,
            timerProfile = TimerProfile.CUSTOM
        )
        timerEngine.configure(safeMinutes)
    }

    fun selectTimerProfile(
        profile: TimerProfile,
        pomodoroFocusMin: Int? = null,
        pomodoroBreakMin: Int? = null
    ) {
        if (isSessionActive()) return
        hasUserExplicitlySelectedDuration = true
        if (profile == TimerProfile.POMODORO && !_isProUnlocked.value) {
            return
        }
        when (profile) {
            TimerProfile.STANDARD -> {
                val safeMin = (pomodoroFocusMin ?: _uiState.value.selectedDurationMinutes).coerceIn(1, 720)
                _uiState.value = _uiState.value.copy(
                    timerProfile = TimerProfile.STANDARD,
                    isCustomDuration = false,
                    selectedDurationMinutes = safeMin
                )
                timerEngine.configure(safeMin)
            }
            TimerProfile.POMODORO -> {
                val focusMin = (pomodoroFocusMin ?: 25).coerceIn(5, 90)
                val breakMin = (pomodoroBreakMin ?: 5).coerceIn(1, 30)
                _uiState.value = _uiState.value.copy(
                    timerProfile = TimerProfile.POMODORO,
                    isCustomDuration = false,
                    selectedDurationMinutes = focusMin,
                    pomodoroBreakMinutes = breakMin
                )
                timerEngine.configure(focusMin)
            }
            TimerProfile.CUSTOM -> {
                _uiState.value = _uiState.value.copy(
                    timerProfile = TimerProfile.CUSTOM,
                    isCustomDuration = true
                )
            }
        }
    }

    fun syncTimerOnForegroundResume() {
        timerEngine.syncNow()
    }

    fun selectMode(mode: FocusMode) {
        if (isSessionActive()) return
        _uiState.value = _uiState.value.copy(selectedMode = mode)
    }

    fun setActiveTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(activeNavTab = tabIndex)
    }

    fun setHistoryFilter(filter: String) {
        _uiState.value = _uiState.value.copy(historyFilter = filter)
    }

    fun setSystemReducedMotion(enabled: Boolean) {
        if (_systemReducedMotion.value != enabled) {
            _systemReducedMotion.value = enabled
        }
    }

    fun setCameraPermission(granted: Boolean) {
        _uiState.value = _uiState.value.copy(
            cameraPermissionGranted = granted,
            cameraPermissionExplanationNeeded = !granted
        )
    }

    fun startPlacementCalibration(onComplete: () -> Unit) {
        // Freeze current active tree for this entire session
        _currentSessionTreeId.value = activeTreeId.value
        activeSessionTrackingId = System.currentTimeMillis()
        isCompletingSession = false

        val duration = _uiState.value.selectedDurationMinutes
        timerEngine.configure(duration)

        _uiState.value = _uiState.value.copy(
            sessionState = SessionState.CALIBRATING,
            selectedMode = FocusMode.PLACEMENT
        )
        movementManager.startCalibration(
            durationMs = 2500L,
            onCalibrationComplete = {
                onComplete()
            },
            onError = { _ ->
                // Do NOT fallback to Standard mode. Keep user in CALIBRATING state
                // so they can read the guidance and tap Retry.
                _uiState.value = _uiState.value.copy(
                    sessionState = SessionState.CALIBRATING,
                    selectedMode = FocusMode.PLACEMENT
                )
            }
        )
    }

    fun startFocusSession() {
        // Freeze current active tree for this entire session
        _currentSessionTreeId.value = TreeCatalog.findBySpeciesOrId(activeTreeId.value).id
        if (activeSessionTrackingId == 0L) {
            activeSessionTrackingId = System.currentTimeMillis()
        }
        isCompletingSession = false
        _uiState.value = _uiState.value.copy(
            isPomodoroBreakActive = false,
            wasRecoveredFromBackground = false
        )

        val duration = _uiState.value.selectedDurationMinutes
        val isPlacement = _uiState.value.selectedMode == FocusMode.PLACEMENT

        soundManager.startAmbientSound(_uiState.value.ambientSoundEnabled)

        timerEngine.configure(duration)

        timerEngine.start {
            onSessionCompleted()
        }
        persistActiveSessionState()

        FocusForegroundService.startService(
            app,
            duration * 60L,
            isPlacement = isPlacement
        )
    }

    fun startPomodoroBreak() {
        val breakMinutes = _uiState.value.pomodoroBreakMinutes.coerceIn(1, 30)
        isCompletingSession = false
        activeSessionTrackingId = 0L
        _uiState.value = _uiState.value.copy(
            completedResult = null,
            isPomodoroBreakActive = true,
            wasRecoveredFromBackground = false
        )
        timerEngine.configure(breakMinutes)
        timerEngine.start {
            finishOrSkipBreak()
        }
        FocusForegroundService.startService(
            app,
            breakMinutes * 60L,
            isPlacement = false
        )
    }

    fun finishOrSkipBreak() {
        soundManager.stopFocusAmbientOnly()
        FocusForegroundService.stopService(app)
        timerEngine.reset()
        movementManager.reset()
        val plannedFocusMin = _uiState.value.selectedDurationMinutes
        _uiState.value = _uiState.value.copy(
            isPomodoroBreakActive = false,
            sessionState = SessionState.IDLE,
            showEndConfirmation = false
        )
        timerEngine.configure(plannedFocusMin)
    }

    fun pauseSession() {
        soundManager.stopFocusAmbientOnly()
        timerEngine.pause(isMovementWarning = false)
        persistActiveSessionState()
    }

    fun resumeSession() {
        if (_uiState.value.selectedMode == FocusMode.PLACEMENT) {
            movementManager.manualResumeFromRestored()
        }
        soundManager.startAmbientSound(_uiState.value.ambientSoundEnabled)
        timerEngine.resume()
        persistActiveSessionState()
    }

    fun requestEndSessionConfirmation() {
        if (_uiState.value.strictLockEnabled && _uiState.value.sessionState == SessionState.ACTIVE) {
            return
        }
        _uiState.value = _uiState.value.copy(showEndConfirmation = true)
    }

    fun dismissEndConfirmation() {
        _uiState.value = _uiState.value.copy(showEndConfirmation = false)
    }

    fun cancelPlacementCalibration() {
        movementManager.stopMonitoring()
        timerEngine.reset()
        activeSessionTrackingId = 0L
        isCompletingSession = false
        viewModelScope.launch { dataStore.clearActiveSessionRecovery() }
        _uiState.value = _uiState.value.copy(
            sessionState = SessionState.IDLE,
            movementState = MovementState.IDLE,
            calibrationProgress = 0f,
            wasRecoveredFromBackground = false
        )
    }

    fun retryPlacementCalibration() {
        startPlacementCalibration {
            startFocusSession()
        }
    }

    fun confirmEndSession() {
        _uiState.value = _uiState.value.copy(showEndConfirmation = false)
        if (_uiState.value.isPomodoroBreakActive) {
            finishOrSkipBreak()
            return
        }

        val startTime = timerEngine.getStartTimestamp()
        val actualSeconds = timerEngine.getActualElapsedSeconds()
        val plannedMinutes = _uiState.value.selectedDurationMinutes
        val mode = _uiState.value.selectedMode
        val movements = _uiState.value.movementEventsCount
        val targetSessionId = activeSessionTrackingId

        soundManager.stopFocusAmbientOnly()
        timerEngine.endManually(isInterrupted = true)
        movementManager.stopMonitoring()
        FocusForegroundService.stopService(app)

        viewModelScope.launch {
            dataStore.clearActiveSessionRecovery()
            try {
                if (startTime > 0L) {
                    repository.recordInterruptedSession(
                        startTime = startTime,
                        endTime = System.currentTimeMillis(),
                        plannedMinutes = plannedMinutes,
                        actualSeconds = actualSeconds,
                        mode = mode,
                        movementEvents = movements,
                        treeSpecies = _currentSessionTreeId.value,
                        sessionId = targetSessionId,
                        note = _uiState.value.selectedFocusSubjectOrTask
                    )
                    cloudSyncManager.notifyLocalMutation()
                }
            } finally {
                activeSessionTrackingId = 0L
                isCompletingSession = false
                _uiState.value = _uiState.value.copy(wasRecoveredFromBackground = false)
                timerEngine.reset()
                movementManager.reset()
            }
        }
    }

    private fun onSessionCompleted() {
        if (_uiState.value.isPomodoroBreakActive) {
            finishOrSkipBreak()
            return
        }
        if (isCompletingSession) return
        isCompletingSession = true

        val startTime = timerEngine.getStartTimestamp()
        val actualSeconds = timerEngine.getActualElapsedSeconds()
        val plannedMinutes = _uiState.value.selectedDurationMinutes
        val mode = _uiState.value.selectedMode
        val movements = _uiState.value.movementEventsCount
        val targetSessionId = if (activeSessionTrackingId > 0L) activeSessionTrackingId else startTime
        activeSessionTrackingId = 0L

        val sessionTreeId = TreeCatalog.findBySpeciesOrId(_currentSessionTreeId.value).id
        val priorStage = speciesGrowthMap.value[sessionTreeId]?.stage ?: TreeGrowthStage.SEED
        val isPomodoro = _uiState.value.timerProfile == TimerProfile.POMODORO

        soundManager.stopFocusAmbientOnly()
        soundManager.playCompletionChime(_uiState.value.completionSoundEnabled)
        movementManager.stopMonitoring()
        FocusForegroundService.stopService(app)

        viewModelScope.launch {
            dataStore.clearActiveSessionRecovery()
            try {
                val (session, tree) = repository.recordCompletedSession(
                    startTime = startTime,
                    endTime = System.currentTimeMillis(),
                    plannedMinutes = plannedMinutes,
                    actualSeconds = actualSeconds,
                    mode = mode,
                    movementEvents = movements,
                    treeSpecies = sessionTreeId,
                    sessionId = targetSessionId,
                    note = _uiState.value.selectedFocusSubjectOrTask
                )
                val addedMinutes = TreeGrowthProgressionEngine.calculateGenuineSessionMinutes(session)
                val updatedSpeciesStage = TreeGrowthStage.fromStageNumber(tree.growthLevel)
                val qualifiedForPeacock = addedMinutes >= 120 || plannedMinutes >= 120
                val wasPeacockAlreadyOwned = ownedTrees.value.contains(TreeCatalog.ROYAL_PEACOCK_TREE.id)
                var autoUnlockedName: String? = null
                if (qualifiedForPeacock && !wasPeacockAlreadyOwned) {
                    dataStore.addOwnedTree(TreeCatalog.ROYAL_PEACOCK_TREE.id)
                    autoUnlockedName = TreeCatalog.ROYAL_PEACOCK_TREE.name
                }
                cloudSyncManager.notifyLocalMutation()
                _uiState.value = _uiState.value.copy(
                    wasRecoveredFromBackground = false,
                    pomodoroCyclesCompleted = _uiState.value.pomodoroCyclesCompleted + if (isPomodoro) 1 else 0,
                    completedResult = SessionCompletedResult(
                        session = session,
                        tree = tree,
                        earnedXP = session.earnedXP,
                        treeStage = TreeStage.MATURE_TREE,
                        speciesStage = updatedSpeciesStage,
                        previousSpeciesStage = priorStage,
                        completedMinutesAdded = addedMinutes,
                        offerPomodoroBreakMinutes = if (isPomodoro) _uiState.value.pomodoroBreakMinutes else 0,
                        autoUnlockedTreeName = autoUnlockedName
                    )
                )
            } finally {
                activeSessionTrackingId = 0L
            }
        }
    }

    private fun persistActiveSessionState() {
        if (_uiState.value.isPomodoroBreakActive) return
        val startTs = timerEngine.getStartTimestamp()
        if (startTs <= 0L) return
        val record = listOf(
            activeSessionTrackingId.toString(),
            _currentSessionTreeId.value,
            startTs.toString(),
            timerEngine.getPlannedDurationMinutes().toString(),
            timerEngine.getPausedAtTimestamp().toString(),
            timerEngine.getTotalPausedDurationMs().toString(),
            _uiState.value.selectedMode.name,
            _uiState.value.timerProfile.name,
            _uiState.value.pomodoroBreakMinutes.toString()
        ).joinToString("|")
        viewModelScope.launch {
            dataStore.saveActiveSessionRecovery(record)
        }
    }

    private suspend fun recoverPersistedSessionIfAny() {
        val raw = dataStore.activeSessionRecovery.firstOrNull() ?: return
        if (raw.isBlank()) return
        val parts = raw.split("|")
        if (parts.size < 7) {
            dataStore.clearActiveSessionRecovery()
            return
        }
        val trackingId = parts[0].toLongOrNull() ?: 0L
        val treeId = TreeCatalog.findBySpeciesOrId(parts[1]).id
        val startTs = parts[2].toLongOrNull() ?: 0L
        val plannedMin = parts[3].toIntOrNull()?.coerceIn(1, 720) ?: 25
        val pausedAt = parts[4].toLongOrNull() ?: 0L
        val totalPausedMs = parts[5].toLongOrNull() ?: 0L
        val mode = try { FocusMode.valueOf(parts[6]) } catch (_: Exception) { FocusMode.STANDARD }
        val profile = parts.getOrNull(7)?.let {
            try { TimerProfile.valueOf(it) } catch (_: Exception) { TimerProfile.STANDARD }
        } ?: TimerProfile.STANDARD
        val breakMin = parts.getOrNull(8)?.toIntOrNull()?.coerceIn(1, 30) ?: 5

        if (startTs <= 0L) {
            dataStore.clearActiveSessionRecovery()
            return
        }

        // Only auto-recover active timers if process was killed/restarted within 24 hours
        val now = System.currentTimeMillis()
        if (now - startTs > 24 * 60 * 60 * 1000L) {
            dataStore.clearActiveSessionRecovery()
            return
        }

        _currentSessionTreeId.value = treeId
        activeSessionTrackingId = if (trackingId > 0L) trackingId else startTs
        _uiState.value = _uiState.value.copy(
            selectedDurationMinutes = plannedMin,
            selectedMode = mode,
            timerProfile = profile,
            pomodoroBreakMinutes = breakMin,
            isCustomDuration = profile == TimerProfile.CUSTOM,
            wasRecoveredFromBackground = true
        )

        val alreadyCompleted = timerEngine.recover(
            persistedStartTimestamp = startTs,
            plannedMinutes = plannedMin,
            persistedTotalPausedMs = totalPausedMs,
            persistedPausedAtTimestamp = pausedAt,
            nowTimestamp = now,
            onComplete = { onSessionCompleted() }
        )

        if (alreadyCompleted) {
            // Finalize the genuinely completed focus duration (capped strictly to planned duration)
            onSessionCompleted()
        } else if (pausedAt == 0L) {
            val remaining = timerEngine.snapshot.value.remainingSeconds
            FocusForegroundService.startService(
                app,
                remaining,
                isPlacement = mode == FocusMode.PLACEMENT
            )
        }
    }

    fun dismissCompletedModal() {
        _uiState.value = _uiState.value.copy(completedResult = null)
        timerEngine.reset()
        movementManager.reset()
    }

    fun completeOnboarding() {
        _uiState.value = _uiState.value.copy(onboardingCompleted = true)
        viewModelScope.launch {
            dataStore.setOnboardingCompleted(true)
        }
    }

    fun restartOnboardingAndIntro() {
        _uiState.value = _uiState.value.copy(
            showCinematicIntro = true,
            onboardingCompleted = false
        )
        viewModelScope.launch {
            dataStore.setOnboardingCompleted(false)
        }
    }

    fun updateSensitivity(sens: MovementSensitivity) {
        viewModelScope.launch {
            dataStore.setMovementSensitivity(sens.name)
        }
    }

    fun updateAutoResume(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setAutoResume(enabled)
        }
    }

    fun updateVibration(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setVibrationEnabled(enabled)
        }
    }

    fun updateReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setReducedMotion(enabled)
        }
    }

    fun updateDefaultDuration(minutes: Int) {
        hasUserExplicitlySelectedDuration = false
        viewModelScope.launch {
            dataStore.setDefaultDuration(minutes)
        }
    }

    fun updateDayNightMode(mode: String) {
        viewModelScope.launch {
            dataStore.setDayNightMode(mode)
        }
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            dataStore.setDailyGoalMinutes(minutes)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun saveProfileDetails(
        displayName: String,
        studyGoalNote: String,
        avatarTreeId: String
    ) {
        viewModelScope.launch {
            dataStore.saveProfileDetails(
                displayName = displayName,
                studyGoalNote = studyGoalNote,
                avatarTreeId = avatarTreeId
            )
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun buildProductivityExportSummary(): String {
        val user = authState.value.user
        val customName = profileDisplayName.value.takeIf { it.isNotBlank() }
        val resolvedName = customName ?: user?.displayName ?: user?.email ?: "Local Explorer"
        val progress = forestProgress.value
        val analytics = analyticsSummary.value
        val planner = plannerStats.value
        val unlockedAch = achievements.value.filter { it.isUnlocked }
        val sessions = FocusAnalyticsEngine.deduplicateAllSessions(allSessions.value)
        val df = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())

        return buildString {
            appendLine("FoXus Productivity Report")
            appendLine("Generated: ${df.format(java.util.Date())}")
            appendLine("Profile: $resolvedName (${user?.providerId ?: "local"})")
            if (profileStudyGoalNote.value.isNotBlank()) {
                appendLine("Study Focus: ${profileStudyGoalNote.value}")
            }
            appendLine()
            appendLine("=== Focus & Forest Summary ===")
            appendLine("Total Focus Time: ${analytics.totalFocusMinutes} min")
            appendLine("Daily / Weekly / Monthly: ${analytics.todayFocusMinutes}m / ${analytics.weeklyFocusMinutes}m / ${analytics.monthlyFocusMinutes}m")
            appendLine("Completed Sessions: ${analytics.completedSessionsCount} (Completion Rate: ${analytics.completionRatePercent}%)")
            appendLine("Planted Trees: ${maxOf(allTrees.value.size, progress.treeCount)} | Forest Level: ${progress.forestLevel} (${progress.totalXP} XP)")
            appendLine("Streak: ${progress.currentStreakDays}d current | ${progress.bestStreakDays}d best")
            appendLine("Study Planner: ${planner.completedTasks}/${planner.totalTasks} tasks done | ${planner.completedChapters}/${planner.totalChapters} chapters")
            appendLine("Achievements Unlocked: ${unlockedAch.size}/${achievements.value.size}")
            if (sessions.isNotEmpty()) {
                appendLine()
                appendLine("=== Recent Sessions (up to 15) ===")
                sessions.take(15).forEach { s ->
                    val tag = if (s.note.isNotBlank()) " [${s.note}]" else ""
                    val durMin = maxOf((s.actualDurationSeconds / 60L).toInt(), if (s.status == "COMPLETED") s.plannedDurationMinutes else 0)
                    appendLine("- ${df.format(java.util.Date(s.startTime))} | ${s.mode.name} | ${s.status} | ${durMin}m$tag")
                }
            }
        }
    }

    fun updateStrictLock(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setStrictLockEnabled(enabled)
            com.example.blocking.BlockerPrefsStore.updateFocusSessionState(
                context = app,
                isActive = isSessionActive(),
                isStrictMode = enabled
            )
        }
    }

    fun updateDndDuringFocus(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setDndDuringFocusEnabled(enabled)
        }
    }

    fun updateKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setKeepScreenAwakeEnabled(enabled)
        }
    }

    fun refreshDistractionCapabilities() {
        lockManager.refreshCapabilities()
    }

    fun updateWarningSound(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setWarningSoundEnabled(enabled)
        }
    }

    fun updateCompletionSound(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setCompletionSoundEnabled(enabled)
        }
    }

    fun updateAmbientSound(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setAmbientSoundEnabled(enabled)
        }
    }

    fun updateTreeStyle(style: String) {
        viewModelScope.launch {
            dataStore.setTreeStyle(style)
        }
    }

    fun updatePlacementDefault(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setPlacementDefault(enabled)
        }
    }

    fun updateDebugMode(enabled: Boolean) {
        viewModelScope.launch {
            dataStore.setDebugDiagnosticsEnabled(enabled)
        }
    }

    fun completeCinematicIntro() {
        _uiState.value = _uiState.value.copy(showCinematicIntro = false)
        viewModelScope.launch {
            dataStore.setCinematicIntroSeen(true)
        }
    }

    fun replayCinematicIntro() {
        _uiState.value = _uiState.value.copy(showCinematicIntro = true)
    }

    fun clearAllUserData() {
        viewModelScope.launch {
            repository.clearAllData()
            dataStore.clearSpeciesGrowthSnapshot()
            dataStore.clearActiveSessionRecovery()
            timerEngine.reset()
            movementManager.reset()
        }
    }

    fun signInWithGoogle(context: android.content.Context, serverClientId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = authManager.signInWithGoogle(context, serverClientId)
            if (result.isSuccess) {
                onSuccess()
            }
        }
    }

    fun signInAnonymously(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = authManager.signInAnonymously()
            if (result.isSuccess) {
                onSuccess()
            }
        }
    }

    fun signInWithEmail(email: String, pass: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = authManager.signInWithEmail(email, pass)
            if (result.isSuccess) {
                onSuccess()
            }
        }
    }

    fun signUpWithEmail(email: String, pass: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = authManager.signUpWithEmail(email, pass)
            if (result.isSuccess) {
                onSuccess()
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            cloudSyncManager.signOutAndIsolate()
            timerEngine.reset()
            movementManager.reset()
            authManager.signOut()
        }
    }

    fun syncCloudNow() {
        cloudSyncManager.syncNow()
    }

    // -------------------------------------------------------------------------
    // Multi-Device Synchronized Group Study Room Controls
    // -------------------------------------------------------------------------

    fun createGroupRoom(roomName: String, durationMinutes: Int) {
        groupStudyManager.createRoom(
            roomName = roomName,
            durationMinutes = durationMinutes,
            treeId = activeTreeId.value,
            user = authState.value.user,
            displayNameOverride = profileDisplayName.value,
            avatarTreeId = profileAvatarTreeId.value
        )
    }

    fun joinGroupRoom(roomCode: String) {
        groupStudyManager.joinRoom(
            rawCode = roomCode,
            user = authState.value.user,
            displayNameOverride = profileDisplayName.value,
            avatarTreeId = profileAvatarTreeId.value
        )
    }

    fun startOrResumeGroupRoom() {
        groupStudyManager.startOrResumeRoom()
    }

    fun pauseGroupRoom() {
        groupStudyManager.pauseRoom()
    }

    fun resetGroupRoom() {
        groupStudyManager.resetRoom()
    }

    fun leaveGroupRoom() {
        groupStudyManager.leaveRoom(authState.value.user)
    }

    fun clearAuthError() {
        authManager.clearError()
    }

    fun reconnectPlayBilling() {
        playBillingManager.connect()
    }

    fun restorePlayPurchases(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
        playBillingManager.restorePurchases(onResult)
    }

    fun selectActiveTree(treeId: String) {
        val canonicalId = TreeCatalog.findBySpeciesOrId(treeId).id
        if (!isSessionActive()) {
            _currentSessionTreeId.value = canonicalId
        }
        viewModelScope.launch {
            dataStore.setActiveTreeId(canonicalId)
            // Also keep treeStyle string in sync for legacy compatibility
            val styleKey = when (canonicalId) {
                "tree_love" -> "LOVE"
                "tree_sakura" -> "SAKURA"
                "tree_golden" -> "GOLDEN"
                "tree_autumn" -> "AUTUMN"
                "tree_moonlight" -> "MOONLIGHT"
                "tree_mystic" -> "MYSTIC"
                "tree_blossom" -> "BLOSSOM"
                "tree_birch" -> "BIRCH"
                "tree_scarlet" -> "SCARLET"
                "tree_spirit" -> "SPIRIT"
                "tree_peacock" -> "PEACOCK"
                else -> "PINE"
            }
            dataStore.setTreeStyle(styleKey)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun redeemUnlockCode(
        rawCode: String,
        onResult: (com.example.domain.tree.CodeRedemptionResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = unlockCodeService.redeemCode(rawCode)
            if (result is com.example.domain.tree.CodeRedemptionResult.Success) {
                // Persist new unlocked tree in local storage
                dataStore.addOwnedTree(result.treeId)
                cloudSyncManager.notifyLocalMutation()
            }
            onResult(result)
        }
    }

    // -------------------------------------------------------------------------
    // Study Planner & Exam Manager CRUD (Persisted via Room StudentProductivityDao)
    // -------------------------------------------------------------------------

    fun saveSubject(subject: StudySubjectEntity) {
        if (subject.name.isBlank()) return
        viewModelScope.launch {
            if (subject.id > 0L) {
                studentDao.updateSubject(subject.copy(name = subject.name.trim()))
            } else {
                studentDao.insertSubject(subject.copy(name = subject.name.trim()))
            }
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun deleteSubject(subject: StudySubjectEntity) {
        viewModelScope.launch {
            studentDao.deleteChaptersBySubject(subject.id)
            studentDao.deleteSubject(subject)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun saveChapter(chapter: StudyChapterEntity) {
        if (chapter.title.isBlank()) return
        viewModelScope.launch {
            if (chapter.id > 0L) {
                studentDao.updateChapter(chapter.copy(title = chapter.title.trim()))
            } else {
                studentDao.insertChapter(chapter.copy(title = chapter.title.trim()))
            }
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun toggleChapterCompleted(chapter: StudyChapterEntity) {
        viewModelScope.launch {
            val nextDone = !chapter.isCompleted
            studentDao.updateChapter(
                chapter.copy(
                    isCompleted = nextDone,
                    completedAt = if (nextDone) System.currentTimeMillis() else null
                )
            )
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun deleteChapter(chapter: StudyChapterEntity) {
        viewModelScope.launch {
            studentDao.deleteChapter(chapter)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun saveStudyTask(task: StudyTaskEntity) {
        if (task.title.isBlank()) return
        viewModelScope.launch {
            val clean = task.copy(
                title = task.title.trim(),
                notes = task.notes.trim(),
                subjectName = task.subjectName.ifBlank { "General" }
            )
            if (clean.id > 0L) {
                studentDao.updateTask(clean)
            } else {
                studentDao.insertTask(clean)
            }
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun toggleStudyTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch {
            val nextDone = !task.isCompleted
            studentDao.updateTask(
                task.copy(
                    isCompleted = nextDone,
                    completedAt = if (nextDone) System.currentTimeMillis() else null
                )
            )
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun deleteStudyTask(task: StudyTaskEntity) {
        viewModelScope.launch {
            studentDao.deleteTask(task)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun saveStudyExam(exam: StudyExamEntity) {
        if (exam.title.isBlank()) return
        viewModelScope.launch {
            val clean = exam.copy(
                title = exam.title.trim(),
                subjectName = exam.subjectName.ifBlank { "General" },
                locationOrNotes = exam.locationOrNotes.trim()
            )
            if (clean.id > 0L) {
                studentDao.updateExam(clean)
            } else {
                studentDao.insertExam(clean)
            }
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun toggleStudyExamCompleted(exam: StudyExamEntity) {
        viewModelScope.launch {
            studentDao.updateExam(exam.copy(isCompleted = !exam.isCompleted))
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun deleteStudyExam(exam: StudyExamEntity) {
        viewModelScope.launch {
            studentDao.deleteExam(exam)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun saveStudySchedule(schedule: FocusScheduleEntity) {
        if (schedule.title.isBlank()) return
        viewModelScope.launch {
            val clean = schedule.copy(
                title = schedule.title.trim(),
                subjectTag = schedule.subjectTag.ifBlank { "General" }
            )
            val savedId = if (clean.id > 0L) {
                studentDao.updateSchedule(clean)
                clean.id
            } else {
                studentDao.insertSchedule(clean)
            }
            val persisted = clean.copy(id = savedId)
            if (persisted.isEnabled) {
                com.example.notifications.ScheduleAlarmScheduler.scheduleAlarm(app, persisted)
            } else {
                com.example.notifications.ScheduleAlarmScheduler.cancelAlarm(app, persisted.id)
            }
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun toggleStudyScheduleEnabled(schedule: FocusScheduleEntity) {
        viewModelScope.launch {
            val toggled = schedule.copy(isEnabled = !schedule.isEnabled)
            studentDao.updateSchedule(toggled)
            if (toggled.isEnabled) {
                com.example.notifications.ScheduleAlarmScheduler.scheduleAlarm(app, toggled)
            } else {
                com.example.notifications.ScheduleAlarmScheduler.cancelAlarm(app, toggled.id)
            }
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun deleteStudySchedule(schedule: FocusScheduleEntity) {
        viewModelScope.launch {
            com.example.notifications.ScheduleAlarmScheduler.cancelAlarm(app, schedule.id)
            studentDao.deleteSchedule(schedule)
            cloudSyncManager.notifyLocalMutation()
        }
    }

    fun selectFocusSubjectOrTask(label: String) {
        _uiState.value = _uiState.value.copy(selectedFocusSubjectOrTask = label.trim())
    }

    fun handleScheduleAlarmIntent(intent: android.content.Intent?) {
        val scheduleId = intent?.getLongExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID, 0L) ?: 0L
        val title = intent?.getStringExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_TITLE).orEmpty()
        if (scheduleId <= 0L && title.isBlank()) return

        com.example.notifications.ScheduleAlarmScheduler.stopRingingSound(app, scheduleId)
        val subject = intent?.getStringExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_SUBJECT).orEmpty().ifBlank { "Deep Study" }
        val duration = intent?.getIntExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_DURATION, 45) ?: 45
        val mode = intent?.getStringExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_MODE).orEmpty().ifBlank { "PLACEMENT" }
        val profile = intent?.getStringExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_PROFILE).orEmpty().ifBlank { "STANDARD" }

        intent?.removeExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID)
        intent?.removeExtra(com.example.notifications.ScheduleAlarmScheduler.EXTRA_SCHEDULE_TITLE)

        launchFocusForSchedule(
            schedule = FocusScheduleEntity(
                id = scheduleId,
                title = title.ifBlank { "Scheduled Focus" },
                subjectTag = subject,
                durationMinutes = duration,
                mode = mode,
                timerProfile = profile
            ),
            autoStartTimer = true
        )
    }

    fun launchFocusForSchedule(schedule: FocusScheduleEntity, autoStartTimer: Boolean = false) {
        if (!isSessionActive()) {
            val focusMode = if (schedule.mode.equals("STANDARD", ignoreCase = true)) {
                FocusMode.STANDARD
            } else {
                FocusMode.PLACEMENT
            }
            val label = if (schedule.subjectTag.isNotBlank() && !schedule.subjectTag.equals("General", ignoreCase = true)) {
                "${schedule.subjectTag} • ${schedule.title}"
            } else {
                schedule.title
            }
            selectFocusSubjectOrTask(label)
            selectMode(focusMode)
            val parsedProfile = runCatching { TimerProfile.valueOf(schedule.timerProfile.uppercase()) }
                .getOrNull() ?: TimerProfile.STANDARD
            val safeDuration = schedule.durationMinutes.coerceIn(1, 720)
            if (parsedProfile == TimerProfile.POMODORO && _isProUnlocked.value) {
                selectTimerProfile(TimerProfile.POMODORO, pomodoroFocusMin = safeDuration, pomodoroBreakMin = 5)
            } else {
                selectDuration(safeDuration)
            }
            setActiveTab(1)
            if (autoStartTimer) {
                if (focusMode == FocusMode.STANDARD) {
                    startFocusSession()
                } else {
                    val hasCamera = androidx.core.content.ContextCompat.checkSelfPermission(
                        app,
                        android.Manifest.permission.CAMERA
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (hasCamera) {
                        setCameraPermission(true)
                        startPlacementCalibration {
                            startFocusSession()
                        }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Genuine Firebase AI Study Coach & Strict Role-Based Admin Controls
    // -------------------------------------------------------------------------

    private fun syncOwnerPendingClaimsListener(userEmail: String?, hasServerRole: Boolean = _isAdminUser.value) {
        val isOwner = com.example.domain.admin.OwnerAdminPolicy.canAccessAdminConsole(userEmail, hasServerRole)
        pendingClaimsListener?.remove()
        pendingClaimsListener = null
        if (!isOwner) return
        pendingClaimsListener = adminRepo.observePendingUpiClaims { claims ->
            val currentList = _adminConsoleState.value.pendingClaims
            _adminConsoleState.value = _adminConsoleState.value.copy(pendingClaims = claims)
            val newest = claims.firstOrNull { it.claimId !in seenIncomingClaimIds }
            claims.forEach { seenIncomingClaimIds.add(it.claimId) }
            // Avoid firing notification for empty delta or already displayed claim
            if (newest != null && currentList.none { it.claimId == newest.claimId }) {
                _liveIncomingPaymentClaim.value = newest
                com.example.notifications.MotivationalNotificationScheduler.postOwnerPaymentAlertNotification(
                    context = app,
                    customerName = newest.displayName.ifBlank { "Student" },
                    customerEmail = newest.email,
                    amountInr = newest.amountInr,
                    planLabel = newest.planLabel.ifBlank { "PRO" },
                    utrNumber = newest.utrNumber
                )
            }
        }
    }

    fun dismissIncomingPaymentPopup() {
        _liveIncomingPaymentClaim.value = null
    }

    /**
     * Streams a conversational voice turn directly without writing messages to the Room text chat history.
     */
    fun streamVoiceOnlyTurn(
        spokenPrompt: String,
        voiceHistory: List<CoachMessage>
    ): kotlinx.coroutines.flow.Flow<String> {
        val contextSnapshot = buildRealStudentFocusContext()
        val plannerExecutor = com.example.ai.RoomEkuuPlannerExecutor(studentDao)
        return aiCoachService.streamAdvice(
            userPrompt = spokenPrompt,
            studentContext = contextSnapshot,
            conversationHistory = voiceHistory,
            toolExecutor = plannerExecutor,
            voiceConversationalMode = true
        )
    }

    fun sendCoachPrompt(rawPrompt: String, voiceConversationalMode: Boolean = false) {
        val cleanPrompt = rawPrompt.trim()
        if (cleanPrompt.isBlank()) return
        if (_coachStatus.value is AiCoachStatus.Thinking || _coachStatus.value is AiCoachStatus.Streaming) {
            return
        }

        coachStreamJob?.cancel()
        coachStreamJob = viewModelScope.launch {
            val historySnapshot = coachMessages.value.filter { !it.isStreaming }
            val userMsgEntity = AiCoachMessageEntity(
                isUser = true,
                text = cleanPrompt,
                timestamp = System.currentTimeMillis()
            )
            studentDao.insertCoachMessage(userMsgEntity)
            executeCoachRequest(
                promptText = cleanPrompt,
                historySnapshot = historySnapshot,
                voiceConversationalMode = voiceConversationalMode
            )
        }
    }

    fun retryLastCoachPrompt() {
        val failed = _lastFailedCoachPrompt.value ?: return
        if (_coachStatus.value is AiCoachStatus.Thinking || _coachStatus.value is AiCoachStatus.Streaming) {
            return
        }
        coachStreamJob?.cancel()
        coachStreamJob = viewModelScope.launch {
            val historyWithoutLastUser = coachMessages.value.dropLastWhile { it.isUser }
            executeCoachRequest(promptText = failed, historySnapshot = historyWithoutLastUser)
        }
    }

    fun dismissCoachError() {
        if (_coachStatus.value is AiCoachStatus.Error) {
            _coachStatus.value = AiCoachStatus.Ready
        }
    }

    fun clearCoachHistory() {
        coachStreamJob?.cancel()
        streamingCoachMessage.value = null
        _lastFailedCoachPrompt.value = null
        _coachStatus.value = AiCoachStatus.Ready
        viewModelScope.launch {
            studentDao.clearCoachMessages()
        }
    }

    private suspend fun executeCoachRequest(
        promptText: String,
        historySnapshot: List<CoachMessage>,
        voiceConversationalMode: Boolean = false
    ) {
        _lastFailedCoachPrompt.value = null
        _coachStatus.value = AiCoachStatus.Thinking
        streamingCoachMessage.value = null

        val contextSnapshot = buildRealStudentFocusContext()
        val plannerExecutor = com.example.ai.RoomEkuuPlannerExecutor(studentDao)
        val accumulated = StringBuilder()

        try {
            aiCoachService.streamAdvice(
                userPrompt = promptText,
                studentContext = contextSnapshot,
                conversationHistory = historySnapshot,
                toolExecutor = plannerExecutor,
                voiceConversationalMode = voiceConversationalMode
            ).collect { chunk ->
                if (_coachStatus.value != AiCoachStatus.Streaming) {
                    _coachStatus.value = AiCoachStatus.Streaming
                }
                accumulated.append(chunk)
                streamingCoachMessage.value = CoachMessage(
                    id = -1L,
                    isUser = false,
                    text = accumulated.toString(),
                    timestamp = System.currentTimeMillis(),
                    isStreaming = true
                )
            }

            val finalText = accumulated.toString().trim()
            if (finalText.isNotEmpty()) {
                studentDao.insertCoachMessage(
                    AiCoachMessageEntity(
                        isUser = false,
                        text = finalText,
                        timestamp = System.currentTimeMillis()
                    )
                )
                streamingCoachMessage.value = null
                _coachStatus.value = AiCoachStatus.Ready
            } else {
                streamingCoachMessage.value = null
                _lastFailedCoachPrompt.value = promptText
                _coachStatus.value = AiCoachStatus.Error("AI Coach returned an empty response. Please retry.")
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            streamingCoachMessage.value = null
            _coachStatus.value = AiCoachStatus.Ready
            throw e
        } catch (e: Exception) {
            streamingCoachMessage.value = null
            _lastFailedCoachPrompt.value = promptText
            _coachStatus.value = AiCoachStatus.Error(
                message = com.example.ai.FocusAiCoachService.classifyErrorMessage(e),
                isRetryable = true,
                isAppCheckError = com.example.ai.FocusAiCoachService.isAppCheckError(e)
            )
        }
    }

    private fun buildRealStudentFocusContext(): StudentFocusContext {
        val progress = forestProgress.value
        val sessions = allSessions.value
        val activeItem = TreeCatalog.findById(activeTreeId.value)
        val stageName = activeSpeciesGrowth.value.stage.displayName
        val todayKey = StudyPlannerEngine.todayDateKey()

        val completedCount = sessions.count { it.status == "COMPLETED" }
        val interruptedCount = sessions.count { it.status == "INTERRUPTED" || it.status == "CANCELLED" }

        val subjList = studySubjects.value
        val chapList = studyChapters.value
        val subjectsSummary = if (subjList.isEmpty()) {
            ""
        } else {
            subjList.take(12).joinToString("; ") { s ->
                val chs = chapList.filter { it.subjectId == s.id }
                val done = chs.count { it.isCompleted }
                if (chs.isEmpty()) "${s.name} [id=${s.id}, ${s.targetWeeklyMinutes}m/wk]"
                else "${s.name} [id=${s.id}, $done/${chs.size} chapters done]"
            }
        }

        val pendingTasks = StudyPlannerEngine.sortTasksForPlanner(studyTasks.value.filter { !it.isCompleted })
        val pendingTasksSummary = if (pendingTasks.isEmpty()) {
            ""
        } else {
            pendingTasks.take(12).joinToString("; ") { t ->
                val cat = StudyTaskCategory.fromKey(t.category).label
                "${t.title} [id=${t.id}, $cat, ${t.subjectName}, Priority:${t.priority}, Due:${t.dueDateKey}]"
            }
        }

        val upcomingExams = studyExams.value
            .filter { !it.isCompleted && it.examDateKey >= todayKey }
            .sortedBy { it.examDateKey }
        val examsSummary = if (upcomingExams.isEmpty()) {
            ""
        } else {
            upcomingExams.take(10).joinToString("; ") { ex ->
                val d = StudyPlannerEngine.daysUntil(ex.examDateKey, todayKey)
                "${ex.title} [id=${ex.id}, ${ex.subjectName}, Date:${ex.examDateKey} (${StudyPlannerEngine.formatCountdownLabel(d)}), Time:${ex.examTimeText}]"
            }
        }

        val allSchedulesList = studySchedules.value
        val schedulesSummary = if (allSchedulesList.isEmpty()) {
            null
        } else {
            allSchedulesList.take(10).joinToString("; ") { sc ->
                val statusTag = if (sc.isEnabled) "Active" else "Paused"
                "${sc.title} [id=${sc.id}, ${sc.subjectTag}, ${sc.startHour}:${sc.startMinute.toString().padStart(2, '0')}, ${sc.durationMinutes}m, ${sc.daysOfWeek}, $statusTag]"
            }
        }

        return StudentFocusContext(
            todayMinutes = todayStats.value?.focusedMinutes ?: 0,
            dailyGoalMinutes = dailyGoalMinutesFlow.value,
            totalFocusMinutes = progress.totalFocusMinutes,
            streakDays = progress.currentStreakDays,
            forestLevel = progress.forestLevel,
            totalTrees = maxOf(allTrees.value.size, progress.treeCount),
            activeTreeName = activeItem.name,
            activeTreeStageName = stageName,
            completedSessionsCount = completedCount,
            interruptedSessionsCount = interruptedCount,
            subjectsSummary = subjectsSummary,
            pendingTasksSummary = pendingTasksSummary,
            upcomingExamsSummary = examsSummary,
            upcomingScheduleSummary = schedulesSummary,
            currentDateKey = todayKey,
            currentDayOfWeek = StudyPlannerEngine.shortWeekdayTag(todayKey)
        )
    }

    fun refreshOwnerBillingConfig() {
        viewModelScope.launch(Dispatchers.IO) {
            adminRepo.fetchBillingConfig().onSuccess { cfg ->
                _ownerBillingConfig.value = cfg
                com.example.blocking.BlockerPrefsStore.saveOwnerPaymentConfig(
                    context = app,
                    upiId = cfg.upiId,
                    payeeName = cfg.payeeName,
                    yearlyInr = cfg.yearlyPriceInr,
                    monthlyInr = cfg.monthlyPriceInr
                )
            }
        }
    }

    fun saveOwnerBillingConfig(config: com.example.data.sync.OwnerBillingConfig) {
        if (!_isAdminUser.value) {
            _adminConsoleState.value = _adminConsoleState.value.copy(
                errorMessage = "Access denied: Admin privileges required."
            )
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _ownerBillingConfig.value = config
            com.example.blocking.BlockerPrefsStore.saveOwnerPaymentConfig(
                context = app,
                upiId = config.upiId,
                payeeName = config.payeeName,
                yearlyInr = config.yearlyPriceInr,
                monthlyInr = config.monthlyPriceInr
            )
            adminRepo.saveBillingConfig(config).onFailure { err ->
                _adminConsoleState.value = _adminConsoleState.value.copy(
                    errorMessage = err.localizedMessage ?: "Failed to save payment config to Firestore."
                )
            }
        }
    }

    fun refreshAdminDashboard() {
        val user = authState.value.user
        if (user == null || !_isAdminUser.value) {
            _adminConsoleState.value = AdminConsoleUiState(
                errorMessage = "Access denied: Admin account required."
            )
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _adminConsoleState.value = _adminConsoleState.value.copy(isLoading = true, errorMessage = null)
            val hasRole = adminRepo.verifyServerAdminRole(user.uid, user.email)
            _isAdminUser.value = hasRole
            if (!hasRole) {
                _adminConsoleState.value = AdminConsoleUiState(
                    isLoading = false,
                    errorMessage = "Access denied: Server-side Admin role not found for ${user.email ?: user.uid}."
                )
                return@launch
            }
            refreshOwnerBillingConfig()
            val usersRes = adminRepo.fetchAllUsers()
            val roomsRes = adminRepo.fetchActiveStudyRooms()
            val claimsRes = adminRepo.fetchPendingUpiClaims()
            val auditRes = adminRepo.fetchAdminAuditLogs(50L)
            val err = usersRes.exceptionOrNull()?.localizedMessage ?: roomsRes.exceptionOrNull()?.localizedMessage
            _adminConsoleState.value = AdminConsoleUiState(
                users = usersRes.getOrDefault(emptyList()),
                rooms = roomsRes.getOrDefault(emptyList()),
                pendingClaims = claimsRes.getOrDefault(emptyList()),
                auditLogs = auditRes.getOrDefault(emptyList()),
                isLoading = false,
                errorMessage = err
            )
        }
    }

    fun adminToggleUserPro(targetUid: String, unlocked: Boolean) {
        if (!_isAdminUser.value) return
        viewModelScope.launch(Dispatchers.IO) {
            adminRepo.setUserProStatus(targetUid, unlocked)
                .onSuccess {
                    if (targetUid == authState.value.user?.uid) {
                        com.example.blocking.BlockerPrefsStore.setProUnlocked(app, unlocked, if (unlocked) "ADMIN_GRANT" else "")
                        _isProUnlocked.value = unlocked
                    }
                    refreshAdminDashboard()
                }
                .onFailure { e ->
                    _adminConsoleState.value = _adminConsoleState.value.copy(errorMessage = e.localizedMessage)
                }
        }
    }

    fun adminTransferPro(fromEmailOrUid: String?, toEmailOrUid: String, note: String) {
        if (!_isAdminUser.value) {
            _adminConsoleState.value = _adminConsoleState.value.copy(
                transferResultMessage = "Access denied: Admin privileges required."
            )
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _adminConsoleState.value = _adminConsoleState.value.copy(
                isTransferringPro = true,
                transferResultMessage = null,
                errorMessage = null
            )
            val res = adminRepo.transferProAccess(fromEmailOrUid, toEmailOrUid, note)
            res.onSuccess { msg ->
                _adminConsoleState.value = _adminConsoleState.value.copy(
                    isTransferringPro = false,
                    transferResultMessage = msg
                )
                refreshAdminDashboard()
            }.onFailure { err ->
                _adminConsoleState.value = _adminConsoleState.value.copy(
                    isTransferringPro = false,
                    transferResultMessage = err.localizedMessage ?: "PRO transfer failed."
                )
            }
        }
    }

    fun clearAdminTransferMessage() {
        _adminConsoleState.value = _adminConsoleState.value.copy(transferResultMessage = null)
    }

    fun submitUpiClaimForAdminApproval(
        amountInr: Int,
        planLabel: String,
        utrNumber: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        val user = authState.value.user
        if (user == null) {
            onResult(Result.failure(IllegalStateException("Sign in first so we know which account to unlock PRO on.")))
            return
        }
        val displayName = profileDisplayName.value.ifBlank { user.displayName ?: "FoXus Student" }
        val billingCfg = _ownerBillingConfig.value
        viewModelScope.launch(Dispatchers.IO) {
            val res = adminRepo.submitUpiPaymentClaim(
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = displayName,
                amountInr = amountInr,
                planLabel = planLabel,
                utrNumber = utrNumber
            )
            if (res.isSuccess) {
                val safeEmail = user.email.orEmpty().ifBlank { "No email" }
                adminRepo.dispatchOrderEmailNotification(
                    webhookUrl = billingCfg.receiptWebhookUrl,
                    toEmail = billingCfg.ownerNotificationEmail,
                    subject = "[FoXus Payment Waiting] ₹$amountInr from $displayName (UTR: $utrNumber)",
                    htmlBody = "<h2>New FoXus PRO Payment Waiting for Approval</h2><p><b>Customer:</b> $displayName ($safeEmail)</p><p><b>Plan:</b> $planLabel • <b>Amount:</b> ₹$amountInr</p><p><b>UTR / Transaction ID:</b> $utrNumber</p><p>Open FoXus Admin Console (or tap the instant popup) to approve & grant PRO.</p>",
                    plainText = "New FoXus PRO payment waiting: $displayName ($safeEmail), ₹$amountInr ($planLabel), UTR: $utrNumber."
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun adminResolveUpiClaim(claimId: String, targetUid: String, approve: Boolean) {
        if (!_isAdminUser.value) {
            _liveIncomingPaymentClaim.value = null
            return
        }
        val matchedClaim = _adminConsoleState.value.pendingClaims.firstOrNull { it.claimId == claimId }
            ?: _liveIncomingPaymentClaim.value?.takeIf { it.claimId == claimId }
        val billingCfg = _ownerBillingConfig.value
        if (_liveIncomingPaymentClaim.value?.claimId == claimId) {
            _liveIncomingPaymentClaim.value = null
        }
        viewModelScope.launch(Dispatchers.IO) {
            adminRepo.resolveUpiClaim(claimId, targetUid, approve)
                .onSuccess {
                    if (approve && matchedClaim != null) {
                        sendOrderConfirmationEmails(
                            customerName = matchedClaim.displayName.ifBlank { "FoXus Member" },
                            customerEmail = matchedClaim.email,
                            amountInr = matchedClaim.amountInr,
                            planLabel = matchedClaim.planLabel.ifBlank { "PRO" },
                            utrRef = matchedClaim.utrNumber,
                            billingCfg = billingCfg
                        )
                    }
                    refreshAdminDashboard()
                }
                .onFailure { e ->
                    _adminConsoleState.value = _adminConsoleState.value.copy(errorMessage = e.localizedMessage)
                }
        }
    }

    fun updateMotivationalNotifications(enabled: Boolean) {
        com.example.blocking.BlockerPrefsStore.setMotivationalNotificationsEnabled(app, enabled)
        if (enabled) {
            com.example.notifications.MotivationalNotificationScheduler.schedulePeriodic(app)

        // Automatically unlock PRO & record verified receipt when Google Play Billing confirms a PRO SKU
        viewModelScope.launch {
            playBillingManager.billingState
                .collect { pb ->
                    val ownsProSku = pb.ownedProductIds.any {
                        it == com.example.billing.PlayConsoleProducts.PRODUCT_PRO_YEARLY ||
                            it == com.example.billing.PlayConsoleProducts.PRODUCT_PRO_MONTHLY ||
                            it == com.example.billing.PlayConsoleProducts.PRODUCT_PRO_SANCTUARY
                    }
                    if (ownsProSku) {
                        val receipt = pb.latestVerifiedReceipt
                        if (!_isProUnlocked.value) {
                            markProUnlockedFromVerifiedPayment(
                                planLabel = receipt?.productId ?: "PLAY_PRO",
                                purchaseToken = receipt?.purchaseToken.orEmpty(),
                                orderId = receipt?.orderId.orEmpty(),
                                productId = receipt?.productId.orEmpty()
                            )
                        } else if (receipt != null && receipt.purchaseToken.isNotBlank()) {
                            authState.value.user?.let { u ->
                                adminRepo.recordVerifiedPlayPurchaseReceipt(
                                    uid = u.uid,
                                    email = u.email.orEmpty(),
                                    purchaseToken = receipt.purchaseToken,
                                    orderId = receipt.orderId,
                                    productId = receipt.productId,
                                    planLabel = receipt.productId
                                )
                            }
                        }
                    }
                }
        }
        } else {
            com.example.notifications.MotivationalNotificationScheduler.cancel(app)
        }
    }

    fun sendMotivationalNotificationPreview() {
        com.example.notifications.MotivationalNotificationScheduler.postMotivationalNotificationNow(app)
    }

    private fun handleRemoteAppUpdateConfig(upd: com.example.data.sync.AppUpdateConfig) {
        _appUpdateConfig.value = upd
        if (upd.latestVersionCode > com.example.BuildConfig.VERSION_CODE && upd.apkDownloadUrl.isNotBlank()) {
            val notifKey = "${upd.latestVersionCode}_${upd.updatedAtMs}"
            if (com.example.blocking.BlockerPrefsStore.getLastNotifiedAppUpdateKey(app) != notifKey) {
                com.example.blocking.BlockerPrefsStore.setLastNotifiedAppUpdateKey(app, notifKey)
                com.example.notifications.MotivationalNotificationScheduler.postAppUpdateNotification(
                    context = app,
                    versionName = upd.latestVersionName.ifBlank { upd.latestVersionCode.toString() },
                    releaseNotes = upd.releaseNotes
                )
            }
        }
    }

    fun prepareRazorpayCheckout(planLabel: String) {
        pendingRazorpayPlanLabel = planLabel
        _razorpayPaymentStatus.value = null
    }

    fun onRazorpayPaymentResult(success: Boolean, paymentIdOrError: String) {
        if (success) {
            val plan = pendingRazorpayPlanLabel.ifBlank { "PRO" }
            markProUnlockedFromVerifiedPayment("$plan (Razorpay $paymentIdOrError)")
            _razorpayPaymentStatus.value = "FoXus PRO unlocked! Payment ID: $paymentIdOrError"
        } else {
            _razorpayPaymentStatus.value = "Payment not completed: $paymentIdOrError"
        }
    }

    fun clearRazorpayPaymentStatus() {
        _razorpayPaymentStatus.value = null
    }

    fun uploadApkUriAndPushUpdate(
        apkUri: android.net.Uri,
        repoSlug: String,
        githubToken: String,
        versionCode: Int,
        versionName: String,
        releaseNotes: String,
        forceUpdate: Boolean,
        onProgress: (Float) -> Unit,
        onResult: (Result<String>) -> Unit
    ) {
        com.example.blocking.BlockerPrefsStore.saveGitHubReleaseConfig(app, repoSlug, githubToken)
        if (!_isAdminUser.value) {
            onResult(Result.failure(SecurityException("Access denied: Admin privileges required.")))
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val tempApk = java.io.File(app.cacheDir, "admin_upload/FoXus-upload.apk")
            tempApk.parentFile?.mkdirs()
            val copied = runCatching {
                app.contentResolver.openInputStream(apkUri)?.use { input ->
                    java.io.FileOutputStream(tempApk).use { out ->
                        input.copyTo(out, bufferSize = 16 * 1024)
                    }
                } ?: error("Cannot read selected APK file")
            }
            if (copied.isFailure) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(Result.failure(copied.exceptionOrNull() ?: IllegalStateException("Copy failed")))
                }
                return@launch
            }
            val uploadRes = adminRepo.uploadApkToGitHubRelease(
                repoSlug = repoSlug,
                githubToken = githubToken,
                versionName = versionName,
                releaseNotes = releaseNotes,
                apkFile = tempApk,
                onProgress = { pct ->
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                        onProgress(pct)
                    }
                }
            )
            runCatching { tempApk.delete() }
            val downloadUrl = uploadRes.getOrNull()
            if (downloadUrl.isNullOrBlank()) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("Upload failed")))
                }
                return@launch
            }
            val config = com.example.data.sync.AppUpdateConfig(
                latestVersionCode = versionCode,
                latestVersionName = versionName,
                apkDownloadUrl = downloadUrl,
                releaseNotes = releaseNotes,
                forceUpdate = forceUpdate,
                updatedAtMs = System.currentTimeMillis()
            )
            _appUpdateConfig.value = config
            val publishRes = adminRepo.saveAppUpdateConfig(config)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (publishRes.isSuccess) {
                    onResult(Result.success(downloadUrl))
                } else {
                    onResult(Result.failure(publishRes.exceptionOrNull() ?: IllegalStateException("Failed to push update config")))
                }
            }
        }
    }

    fun downloadUpdateApkForInstall(
        rawUrl: String,
        versionName: String,
        onProgress: (Float) -> Unit,
        onResult: (Result<java.io.File>) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val destFile = java.io.File(app.cacheDir, "updates/FoXus-v${versionName.ifBlank { "latest" }}.apk")
            val res = adminRepo.downloadApkWithProgress(
                rawUrl = rawUrl,
                destFile = destFile,
                onProgress = { pct ->
                    viewModelScope.launch(kotlinx.coroutines.Dispatchers.Main) {
                        onProgress(pct)
                    }
                }
            )
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun publishAppUpdateConfig(
        config: com.example.data.sync.AppUpdateConfig,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (!_isAdminUser.value) {
            onResult(Result.failure(SecurityException("Access denied: Admin privileges required.")))
            return
        }
        val normalized = config.copy(
            apkDownloadUrl = com.example.domain.admin.OtaUpdateUrlHelper.normalizeFreeHostUrl(config.apkDownloadUrl)
        )
        _appUpdateConfig.value = normalized
        viewModelScope.launch(Dispatchers.IO) {
            val res = adminRepo.saveAppUpdateConfig(normalized)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun dismissAppUpdatePrompt(versionCode: Int) {
        _appUpdateDismissedVersion.value = versionCode
    }

    fun resetAppUpdateDismissal() {
        _appUpdateDismissedVersion.value = 0
    }

    override fun onCleared() {
        super.onCleared()
        billingConfigListener?.remove()
        appUpdateListener?.remove()
        userProStatusListener?.remove()
        pendingClaimsListener?.remove()
    }

    fun markProUnlockedFromVerifiedPayment(
        planLabel: String,
        purchaseToken: String = "",
        orderId: String = "",
        productId: String = ""
    ) {
        com.example.blocking.BlockerPrefsStore.setProUnlocked(app, true, planLabel)
        _isProUnlocked.value = true
        val billingCfg = _ownerBillingConfig.value
        val currentUser = authState.value.user
        val customerName = profileDisplayName.value.ifBlank { currentUser?.displayName ?: "FoXus PRO Member" }
        val amountInr = if (planLabel.contains("Year", ignoreCase = true) || planLabel.contains("Annual", ignoreCase = true)) {
            billingCfg.yearlyPriceInr
        } else {
            billingCfg.monthlyPriceInr
        }
        viewModelScope.launch(Dispatchers.IO) {
            val uid = currentUser?.uid
            if (!uid.isNullOrBlank() && purchaseToken.isNotBlank()) {
                adminRepo.recordVerifiedPlayPurchaseReceipt(
                    uid = uid,
                    email = currentUser.email.orEmpty(),
                    purchaseToken = purchaseToken,
                    orderId = orderId,
                    productId = productId,
                    planLabel = planLabel
                )
            }
            sendOrderConfirmationEmails(
                customerName = customerName,
                customerEmail = currentUser?.email.orEmpty(),
                amountInr = amountInr,
                planLabel = planLabel,
                utrRef = orderId.ifBlank { "Verified ($planLabel)" },
                billingCfg = billingCfg
            )
            cloudSyncManager.notifyLocalMutation()
        }
    }

    private suspend fun sendOrderConfirmationEmails(
        customerName: String,
        customerEmail: String,
        amountInr: Int,
        planLabel: String,
        utrRef: String,
        billingCfg: com.example.data.sync.OwnerBillingConfig
    ) {
        val receiptHtml = """
            <div style="font-family:sans-serif;padding:20px;background:#0a0f0c;color:#eef6f0;border-radius:12px;">
              <h2 style="color:#10b981;margin:0 0 8px;">FoXus PRO — Order Confirmed!</h2>
              <p>Hi <b>$customerName</b>, thank you for upgrading to <b>FoXus PRO</b>.</p>
              <hr style="border-color:#1e2923;"/>
              <p><b>Plan:</b> $planLabel</p>
              <p><b>Amount Paid:</b> ₹$amountInr INR</p>
              <p><b>Reference / UTR:</b> $utrRef</p>
              <p><b>Status:</b> Active & Synced Across Devices</p>
              <hr style="border-color:#1e2923;"/>
              <p style="font-size:12px;color:#9ea8a2;">Support: ${billingCfg.ownerNotificationEmail}</p>
            </div>
        """.trimIndent()
        val receiptPlain = "FoXus PRO Order Confirmed! Customer: $customerName, Plan: $planLabel, Amount: ₹$amountInr INR, Ref: $utrRef."

        if (customerEmail.isNotBlank()) {
            adminRepo.dispatchOrderEmailNotification(
                webhookUrl = billingCfg.receiptWebhookUrl,
                toEmail = customerEmail,
                subject = "FoXus PRO Order Receipt — ₹$amountInr ($planLabel)",
                htmlBody = receiptHtml,
                plainText = receiptPlain
            )
        }
        adminRepo.dispatchOrderEmailNotification(
            webhookUrl = billingCfg.receiptWebhookUrl,
            toEmail = billingCfg.ownerNotificationEmail,
            subject = "[FoXus PRO Sale] ₹$amountInr from $customerName",
            htmlBody = receiptHtml,
            plainText = receiptPlain
        )
    }
}

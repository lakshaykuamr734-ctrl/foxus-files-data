package com.example

import com.example.domain.model.FocusMode
import com.example.domain.model.MovementSensitivity
import com.example.domain.model.SessionState
import com.example.domain.model.TreeStage
import com.example.sensors.OrientationSensorManager
import com.example.sensors.SensorReading
import com.example.timer.TimerEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.presentation.focus.formatRemainingTime

@OptIn(ExperimentalCoroutinesApi::class)
class FocusForestLogicTest {

    @Test
    fun testTreeStagesFromDuration() {
        assertEquals(TreeStage.SEED, TreeStage.fromDuration(10))
        assertEquals(TreeStage.SPROUT, TreeStage.fromDuration(15))
        assertEquals(TreeStage.YOUNG_TREE, TreeStage.fromDuration(25))
        assertEquals(TreeStage.MATURE_TREE, TreeStage.fromDuration(45))
        assertEquals(TreeStage.LARGE_TREE, TreeStage.fromDuration(60))
        assertEquals(TreeStage.LARGE_TREE, TreeStage.fromDuration(90))
    }

    @Test
    fun testSensorDistanceCalculation() {
        val baseline = SensorReading(
            accelX = 0f,
            accelY = 0f,
            accelZ = 9.8f,
            pitch = 0f,
            roll = 0f
        )
        val identical = SensorReading(
            accelX = 0f,
            accelY = 0f,
            accelZ = 9.8f,
            pitch = 0f,
            roll = 0f
        )
        val moved = SensorReading(
            accelX = 2.5f,
            accelY = 1.8f,
            accelZ = 7.0f,
            pitch = 0.4f,
            roll = 0.3f
        )

        val zeroDistance = OrientationSensorManager.calculateDistance(baseline, identical)
        val significantDistance = OrientationSensorManager.calculateDistance(baseline, moved)

        assertEquals(0f, zeroDistance, 0.001f)
        assertTrue(significantDistance > 3.0f)
    }

    @Test
    fun testGyroMagnitudeCalculation() {
        val still = SensorReading(gyroX = 0f, gyroY = 0f, gyroZ = 0f)
        val moving = SensorReading(gyroX = 1.0f, gyroY = 2.0f, gyroZ = 2.0f)

        assertEquals(0f, OrientationSensorManager.getGyroMagnitude(still), 0.001f)
        assertEquals(3.0f, OrientationSensorManager.getGyroMagnitude(moving), 0.001f)
    }

    @Test
    fun testSensitivityLevels() {
        val low = MovementSensitivity.LOW
        val med = MovementSensitivity.MEDIUM
        val high = MovementSensitivity.HIGH

        assertTrue(low.thresholdAccel > med.thresholdAccel)
        assertTrue(med.thresholdAccel > high.thresholdAccel)

        assertTrue(low.thresholdGyro > med.thresholdGyro)
        assertTrue(med.thresholdGyro > high.thresholdGyro)
    }

    @Test
    fun testTimerEngineConfigurationAndReset() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val testScope = TestScope(testDispatcher)
        val timer = TimerEngine(testScope)

        timer.configure(45)
        var snapshot = timer.snapshot.value
        assertEquals(45, snapshot.plannedDurationMinutes)
        assertEquals(45 * 60L, snapshot.remainingSeconds)
        assertEquals(SessionState.IDLE, snapshot.sessionState)

        timer.configure(15)
        snapshot = timer.snapshot.value
        assertEquals(15, snapshot.plannedDurationMinutes)
        assertEquals(15 * 60L, snapshot.remainingSeconds)

        timer.reset()
        snapshot = timer.snapshot.value
        assertEquals(SessionState.IDLE, snapshot.sessionState)
    }

    @Test
    fun testTimerEnginePauseAndResumeState() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val testScope = TestScope(testDispatcher)
        val timer = TimerEngine(testScope)

        timer.configure(25)
        timer.start {}
        assertEquals(SessionState.ACTIVE, timer.snapshot.value.sessionState)

        timer.pause(isMovementWarning = true)
        assertEquals(SessionState.MOVED_WARNING, timer.snapshot.value.sessionState)

        timer.markRestored()
        assertEquals(SessionState.RESTORED, timer.snapshot.value.sessionState)

        timer.resume()
        assertEquals(SessionState.ACTIVE, timer.snapshot.value.sessionState)

        timer.endManually(isInterrupted = true)
        assertEquals(SessionState.INTERRUPTED, timer.snapshot.value.sessionState)
    }

    @Test
    fun testVisualGridDifference() {
        val gridA = FloatArray(16) { 0.5f }
        val gridB = FloatArray(16) { 0.5f }
        val gridC = FloatArray(16) { 0.8f }

        val diffIdentical = com.example.camera.PlacementCameraManager.calculateVisualDifference(gridA, gridB)
        val diffChanged = com.example.camera.PlacementCameraManager.calculateVisualDifference(gridA, gridC)

        assertEquals(0f, diffIdentical, 0.001f)
        assertEquals(0.3f, diffChanged, 0.001f)
    }

    @Test
    fun testHysteresisThresholdDisparity() {
        for (sens in listOf(MovementSensitivity.LOW, MovementSensitivity.MEDIUM, MovementSensitivity.HIGH)) {
            // Move threshold MUST be strictly greater than return threshold to prevent boundary oscillation
            assertTrue(
                "Move tilt threshold (${sens.moveTiltThresholdDeg}) must exceed return tilt threshold (${sens.returnTiltThresholdDeg})",
                sens.moveTiltThresholdDeg > sens.returnTiltThresholdDeg
            )
            assertTrue(
                "Move rotation threshold (${sens.moveRotationThresholdDeg}) must exceed return rotation threshold (${sens.returnRotationThresholdDeg})",
                sens.moveRotationThresholdDeg > sens.returnRotationThresholdDeg
            )
        }
    }

    @Test
    fun testTiltAngleCalculation() {
        // Test flat resting position (gravity along Z axis)
        val flatGx = 0f
        val flatGy = 0f
        val flatGz = 1f

        // Same position should yield 0 tilt angle
        val zeroTilt = OrientationSensorManager.calculateTiltAngleDeg(
            flatGx, flatGy, flatGz,
            flatGx, flatGy, flatGz
        )
        assertEquals(0f, zeroTilt, 0.01f)

        // 30 degree tilt: gravity vector tilted by 30 degrees (cos(30 deg) = 0.866, sin(30 deg) = 0.5)
        val tilted30Gx = 0.5f
        val tilted30Gy = 0f
        val tilted30Gz = 0.866025f

        val angle30 = OrientationSensorManager.calculateTiltAngleDeg(
            flatGx, flatGy, flatGz,
            tilted30Gx, tilted30Gy, tilted30Gz
        )
        assertEquals(30f, angle30, 0.5f)

        // 90 degree tilt (standing upright)
        val uprightGx = 0f
        val uprightGy = 1f
        val uprightGz = 0f

        val angle90 = OrientationSensorManager.calculateTiltAngleDeg(
            flatGx, flatGy, flatGz,
            uprightGx, uprightGy, uprightGz
        )
        assertEquals(90f, angle90, 0.5f)
    }

    @Test
    fun testCircularRotationAngleCalculation() {
        val baseReading = SensorReading(azimuth = 0.1f, pitch = 0f, roll = 0f)
        val sameReading = SensorReading(azimuth = 0.1f, pitch = 0f, roll = 0f)
        val diffDeg = OrientationSensorManager.calculateRotationAngleDeg(baseReading, sameReading)
        assertEquals(0f, diffDeg, 0.1f)

        // Test angular delta wrapping around PI
        val readingA = SensorReading(azimuth = 3.10f, pitch = 0f, roll = 0f)
        val readingB = SensorReading(azimuth = -3.10f, pitch = 0f, roll = 0f)
        val wrapDiff = OrientationSensorManager.calculateRotationAngleDeg(readingA, readingB)
        // Difference should be ~0.083 rad (~4.7 deg), not ~6.2 rad (355 deg)
        assertTrue("Circular difference should handle pi boundary correctly, was: $wrapDiff", wrapDiff < 10f)
    }

    @Test
    fun testSelectedTreeGrowthSequenceSakura() {
        val sakura = com.example.domain.tree.TreeCatalog.findById("tree_sakura")
        assertEquals("Sakura Seed", sakura.getStageTitle(0f))
        assertEquals("Sakura Seed", sakura.getStageTitle(0.08f))
        assertEquals("Sakura Sprout", sakura.getStageTitle(0.15f))
        assertEquals("Sakura Sprout", sakura.getStageTitle(0.24f))
        assertEquals("Sakura Young Plant", sakura.getStageTitle(0.35f))
        assertEquals("Sakura Young Plant", sakura.getStageTitle(0.50f))
        assertEquals("Sakura Growing Tree", sakura.getStageTitle(0.65f))
        assertEquals("Sakura Growing Tree", sakura.getStageTitle(0.80f))
        assertEquals("Mature Sakura Tree", sakura.getStageTitle(0.95f))
        assertEquals("Mature Sakura Tree", sakura.getStageTitle(1.0f))
    }

    @Test
    fun testSelectedTreeWitherSequenceSakura() {
        val sakura = com.example.domain.tree.TreeCatalog.findById("tree_sakura")
        assertEquals("Wilted Sakura Sprout", sakura.getWitherTitle(0.05f))
        assertEquals("Wilted Sakura Sprout", sakura.getWitherTitle(0.20f))
        assertEquals("Wilted Sakura Plant", sakura.getWitherTitle(0.35f))
        assertEquals("Wilted Sakura Plant", sakura.getWitherTitle(0.48f))
        assertEquals("Withered Sakura Tree", sakura.getWitherTitle(0.60f))
        assertEquals("Withered Sakura Tree", sakura.getWitherTitle(0.72f))
        assertEquals("Damaged Sakura Tree", sakura.getWitherTitle(0.85f))
        assertEquals("Damaged Sakura Tree", sakura.getWitherTitle(0.98f))
    }

    @Test
    fun testTreeOfLovePreservesIdentity() {
        val loveTree = com.example.domain.tree.TreeCatalog.findById("tree_love")
        assertEquals("Love Seed", loveTree.getStageTitle(0.02f))
        assertEquals("Love Sprout", loveTree.getStageTitle(0.18f))
        assertEquals("Twin Heart Sapling", loveTree.getStageTitle(0.38f))
        assertEquals("Growing Heart Tree", loveTree.getStageTitle(0.68f))
        assertEquals("Mature Tree of LOVE", loveTree.getStageTitle(1.0f))

        assertEquals("Wilted Love Sprout", loveTree.getWitherTitle(0.12f))
        assertEquals("Wilted Heart Plant", loveTree.getWitherTitle(0.35f))
        assertEquals("Withered Tree of LOVE", loveTree.getWitherTitle(0.65f))
        assertEquals("Damaged Tree of LOVE", loveTree.getWitherTitle(0.88f))
    }

    @Test
    fun testAllCatalogItemsSupportDistinctStages() {
        for (item in com.example.domain.tree.TreeCatalog.ALL_TREES) {
            val seedTitle = item.getStageTitle(0f)
            val sproutTitle = item.getStageTitle(0.15f)
            val youngTitle = item.getStageTitle(0.35f)
            val growingTitle = item.getStageTitle(0.65f)
            val matureTitle = item.getStageTitle(1.0f)

            assertTrue("Seed title must not be empty for ${item.id}", seedTitle.isNotEmpty())
            assertTrue("Sprout title must not be empty for ${item.id}", sproutTitle.isNotEmpty())
            assertTrue("Young title must not be empty for ${item.id}", youngTitle.isNotEmpty())
            assertTrue("Growing title must not be empty for ${item.id}", growingTitle.isNotEmpty())
            assertTrue("Mature title must not be empty for ${item.id}", matureTitle.isNotEmpty())

            // Ensure stage progression has unique identity
            assertFalse("${item.id} sprout must differ from mature", sproutTitle == matureTitle)

            // Ensure wither titles exist
            assertTrue(item.getWitherTitle(0.1f).isNotEmpty())
            assertTrue(item.getWitherTitle(0.4f).isNotEmpty())
            assertTrue(item.getWitherTitle(0.7f).isNotEmpty())
            assertTrue(item.getWitherTitle(0.9f).isNotEmpty())
        }
    }

    @Test
    fun testFocusJourneyInitialState() {
        val journeyState = com.example.domain.model.FocusJourneyEngine.buildJourneyState(
            trees = emptyList(),
            sessions = emptyList(),
            progress = com.example.domain.model.ForestProgress()
        )

        assertEquals(0, journeyState.completedTreesCount)
        assertEquals(0, journeyState.completedSessionsCount)
        assertEquals(0, journeyState.achievedMilestonesCount)
        assertEquals("The First Seedling", journeyState.currentMilestone?.title)
        assertEquals("You planted your first tree.", journeyState.currentMilestone?.inspirationalMessage)
    }

    @Test
    fun testFocusJourneyMilestonesFromRealData() {
        val now = System.currentTimeMillis()
        val trees = listOf(
            com.example.domain.model.Tree(id = 1L, species = "tree_sakura", completedAt = now)
        )
        val sessions = listOf(
            com.example.domain.model.FocusSession(
                id = 1L,
                startTime = now - 1500_000L,
                endTime = now,
                plannedDurationMinutes = 25,
                actualDurationSeconds = 1500L,
                mode = FocusMode.PLACEMENT,
                status = "COMPLETED"
            ),
            com.example.domain.model.FocusSession(
                id = 2L,
                startTime = now - 3000_000L,
                endTime = now - 1500_000L,
                plannedDurationMinutes = 25,
                actualDurationSeconds = 1500L,
                mode = FocusMode.STANDARD,
                status = "COMPLETED"
            ),
            com.example.domain.model.FocusSession(
                id = 3L,
                startTime = now - 4500_000L,
                endTime = now - 3000_000L,
                plannedDurationMinutes = 25,
                actualDurationSeconds = 1500L,
                mode = FocusMode.PLACEMENT,
                status = "COMPLETED"
            )
        )
        val progress = com.example.domain.model.ForestProgress(
            treeCount = 1,
            totalFocusMinutes = 75L,
            currentStreakDays = 1
        )

        val journeyState = com.example.domain.model.FocusJourneyEngine.buildJourneyState(
            trees = trees,
            sessions = sessions,
            progress = progress
        )

        assertEquals(1, journeyState.completedTreesCount)
        assertEquals(3, journeyState.completedSessionsCount)

        // 1st tree planted milestone: achieved
        val firstTreeMilestone = journeyState.milestones.first { it.id == "journey_tree_1" }
        assertTrue(firstTreeMilestone.isAchieved)
        assertEquals("You planted your first tree.", firstTreeMilestone.inspirationalMessage)

        // 3 completed sessions milestone: achieved
        val sessions3Milestone = journeyState.milestones.first { it.id == "journey_sessions_3" }
        assertTrue(sessions3Milestone.isAchieved)
        assertEquals("You kept showing up.", sessions3Milestone.inspirationalMessage)

        // 7 completed sessions milestone: not yet achieved
        val sessions7Milestone = journeyState.milestones.first { it.id == "journey_sessions_7" }
        assertFalse(sessions7Milestone.isAchieved)
        assertEquals(3, sessions7Milestone.currentProgress)
        assertEquals(7, sessions7Milestone.targetValue)
    }

    @Test
    fun testFocusJourneyExcludesInterruptedSessions() {
        val now = System.currentTimeMillis()
        val trees = emptyList<com.example.domain.model.Tree>()
        val sessions = listOf(
            com.example.domain.model.FocusSession(
                id = 101L,
                startTime = now - 1000_000L,
                endTime = now,
                plannedDurationMinutes = 25,
                actualDurationSeconds = 300L,
                mode = FocusMode.PLACEMENT,
                status = "INTERRUPTED"
            ),
            com.example.domain.model.FocusSession(
                id = 102L,
                startTime = now - 2000_000L,
                endTime = now - 1000_000L,
                plannedDurationMinutes = 25,
                actualDurationSeconds = 600L,
                mode = FocusMode.STANDARD,
                status = "INTERRUPTED"
            )
        )
        val progress = com.example.domain.model.ForestProgress(treeCount = 0)

        val journeyState = com.example.domain.model.FocusJourneyEngine.buildJourneyState(
            trees = trees,
            sessions = sessions,
            progress = progress
        )

        // Incomplete sessions must NOT increment trees or completed sessions
        assertEquals(0, journeyState.completedTreesCount)
        assertEquals(0, journeyState.completedSessionsCount)
        assertEquals(0, journeyState.achievedMilestonesCount)
        assertFalse(journeyState.milestones.first().isAchieved)
    }

    @Test
    fun testFocusJourneyTenTreesMilestoneMessage() {
        val now = System.currentTimeMillis()
        val trees = (1..10).map { i ->
            com.example.domain.model.Tree(id = i.toLong(), species = "tree_sakura", completedAt = now)
        }
        val progress = com.example.domain.model.ForestProgress(treeCount = 10)

        val journeyState = com.example.domain.model.FocusJourneyEngine.buildJourneyState(
            trees = trees,
            sessions = emptyList(),
            progress = progress
        )

        val tenTreesMilestone = journeyState.milestones.first { it.id == "journey_trees_10" }
        assertTrue(tenTreesMilestone.isAchieved)
        assertEquals("Your forest is growing.", tenTreesMilestone.inspirationalMessage)
    }

    @Test
    fun testCustomDurationTreeStageMapping() {
        // Verify custom duration correctly determines tree growth stage
        assertEquals(TreeStage.SEED, TreeStage.fromDuration(1))
        assertEquals(TreeStage.SEED, TreeStage.fromDuration(14))
        assertEquals(TreeStage.SPROUT, TreeStage.fromDuration(15))
        assertEquals(TreeStage.SPROUT, TreeStage.fromDuration(24))
        assertEquals(TreeStage.YOUNG_TREE, TreeStage.fromDuration(25))
        assertEquals(TreeStage.YOUNG_TREE, TreeStage.fromDuration(44))
        assertEquals(TreeStage.MATURE_TREE, TreeStage.fromDuration(45))
        assertEquals(TreeStage.MATURE_TREE, TreeStage.fromDuration(59))
        assertEquals(TreeStage.LARGE_TREE, TreeStage.fromDuration(60))
        assertEquals(TreeStage.LARGE_TREE, TreeStage.fromDuration(90))
        assertEquals(TreeStage.LARGE_TREE, TreeStage.fromDuration(120))
        assertEquals(TreeStage.LARGE_TREE, TreeStage.fromDuration(720))
    }

    @Test
    fun testFormatTimeWithHoursAndMinutes() {
        fun formatTestTime(seconds: Long): String {
            val totalSeconds = seconds.coerceAtLeast(0L)
            val h = totalSeconds / 3600
            val m = (totalSeconds % 3600) / 60
            val s = totalSeconds % 60
            return if (h > 0) {
                "%d:%02d:%02d".format(h, m, s)
            } else {
                "%02d:%02d".format(m, s)
            }
        }

        // Standard 25 min timer
        assertEquals("25:00", formatTestTime(25 * 60L))
        // 1 hour timer
        assertEquals("1:00:00", formatTestTime(60 * 60L))
        // 1 hour 30 min timer
        assertEquals("1:30:00", formatTestTime(90 * 60L))
        // 2 hours 5 min 30 sec
        assertEquals("2:05:30", formatTestTime(2 * 3600L + 5 * 60L + 30L))
        // 0 seconds
        assertEquals("00:00", formatTestTime(0L))
    }

    @Test
    fun testCustomDurationValidation() {
        fun validate(hStr: String, mStr: String): Pair<Int?, String?> {
            val trimmedH = hStr.trim()
            val trimmedM = mStr.trim()
            if (trimmedH.isEmpty() && trimmedM.isEmpty()) return Pair(null, "Empty")
            if ((trimmedH.isNotEmpty() && !trimmedH.all { it.isDigit() }) ||
                (trimmedM.isNotEmpty() && !trimmedM.all { it.isDigit() })) return Pair(null, "Not digits")
            val h = if (trimmedH.isNotEmpty()) trimmedH.toIntOrNull() else 0
            val m = if (trimmedM.isNotEmpty()) trimmedM.toIntOrNull() else 0
            if (h == null || m == null) return Pair(null, "Invalid")
            if (h < 0 || m < 0) return Pair(null, "Negative")
            if (h > 12) return Pair(null, "Max 12h")
            if (h > 0 && m > 59) return Pair(null, "Minutes 0-59")
            val total = h * 60 + m
            if (total == 0) return Pair(null, "Min 1m")
            if (total > 720) return Pair(null, "Max 720m")
            return Pair(total, null)
        }

        // Valid custom durations
        assertEquals(30, validate("", "30").first)
        assertEquals(90, validate("1", "30").first)
        assertEquals(120, validate("2", "0").first)
        assertEquals(720, validate("12", "0").first)
        assertEquals(1, validate("0", "1").first)

        // Invalid inputs
        assertNotNull(validate("", "").second)
        assertNotNull(validate("0", "0").second)
        assertNotNull(validate("13", "0").second)
        assertNotNull(validate("1", "60").second)
        assertNotNull(validate("abc", "10").second)
    }

    @Test
    fun testCustomDurationIndependenceAcrossAllTreeSpecies() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val testScope = TestScope(testDispatcher)
        val timer = TimerEngine(testScope)

        // All tree species that must support custom timer
        val allTreeIds = listOf(
            com.example.domain.tree.TreeCatalog.DEFAULT_TREE_ID, // "tree_default" (Pine)
            "tree_sakura",
            "tree_golden",
            "tree_autumn",
            "tree_moonlight",
            "tree_mystic",
            "tree_blossom",
            "tree_spirit",
            "tree_love"
        )

        // Ensure every tree ID in TreeCatalog is accounted for
        val catalogIds = com.example.domain.tree.TreeCatalog.ALL_TREES.map { it.id }.toSet()
        for (treeId in allTreeIds) {
            assertTrue("Tree $treeId should exist in TreeCatalog", catalogIds.contains(treeId))
        }

        // Test custom durations and presets across all tree species
        val testDurations = listOf(5, 10, 15, 25, 37, 45, 60, 90, 120)

        for (treeId in allTreeIds) {
            val tree = com.example.domain.tree.TreeCatalog.findById(treeId)
            assertNotNull("Tree lookup for $treeId should succeed", tree)

            for (duration in testDurations) {
                // Configure timer with duration
                timer.configure(duration)
                val snapshot = timer.snapshot.value

                assertEquals(
                    "Timer planned duration must match $duration min for tree ${tree.name}",
                    duration,
                    snapshot.plannedDurationMinutes
                )
                assertEquals(
                    "Timer remaining seconds must match ${duration * 60L}s for tree ${tree.name}",
                    duration * 60L,
                    snapshot.remainingSeconds
                )

                // TreeStage forecast must derive purely from duration
                val stage = TreeStage.fromDuration(duration)
                val expectedStage = when {
                    duration >= 60 -> TreeStage.LARGE_TREE
                    duration >= 45 -> TreeStage.MATURE_TREE
                    duration >= 25 -> TreeStage.YOUNG_TREE
                    duration >= 15 -> TreeStage.SPROUT
                    else -> TreeStage.SEED
                }
                assertEquals("TreeStage must match for $duration min with tree ${tree.name}", expectedStage, stage)
            }
        }
    }

    @Test
    fun testSwitchingTreeDoesNotAlterSessionDuration() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val testScope = TestScope(testDispatcher)
        val timer = TimerEngine(testScope)

        // User sets custom duration of 10 minutes
        val customDuration = 10
        timer.configure(customDuration)
        assertEquals(10, timer.snapshot.value.plannedDurationMinutes)

        // User switches between different trees: Sakura -> Autumn -> Golden -> Moonlight -> Love
        val switchedTrees = listOf("tree_sakura", "tree_autumn", "tree_golden", "tree_moonlight", "tree_love")
        for (treeId in switchedTrees) {
            val tree = com.example.domain.tree.TreeCatalog.findById(treeId)
            assertNotNull(tree)
            // Duration remains the user-chosen custom duration
            assertEquals(10, timer.snapshot.value.plannedDurationMinutes)
            assertEquals(600L, timer.snapshot.value.remainingSeconds)
        }
    }

    @Test
    fun testFinalQATimerFlows() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val testScope = TestScope(testDispatcher)
        val timer = TimerEngine(testScope)

        // FINAL QA Scenario 1: Preset 25 min -> Begin Focus -> 25:00
        val presetDuration = 25
        timer.configure(presetDuration)
        assertEquals(25, timer.snapshot.value.plannedDurationMinutes)
        assertEquals(1500L, timer.snapshot.value.remainingSeconds)
        assertEquals("25:00", formatRemainingTime(timer.snapshot.value.remainingSeconds))

        // FINAL QA Scenario 2: Custom 10 min -> Set Custom Time -> Begin Focus -> 10:00
        val (custom10, err10) = com.example.presentation.focus.validateCustomInput("", "10")
        assertNull("Valid 10 min must have no error", err10)
        assertNotNull("Valid 10 min must produce integer", custom10)
        assertEquals(10, custom10)
        timer.configure(custom10!!)
        assertEquals(10, timer.snapshot.value.plannedDurationMinutes)
        assertEquals(600L, timer.snapshot.value.remainingSeconds)
        assertEquals("10:00", formatRemainingTime(timer.snapshot.value.remainingSeconds))

        // FINAL QA Scenario 3: Custom 1 hour 30 min -> Set Custom Time -> Begin Focus -> 1:30:00
        val (custom90, err90) = com.example.presentation.focus.validateCustomInput("1", "30")
        assertNull("Valid 1h 30m must have no error", err90)
        assertNotNull("Valid 1h 30m must produce integer", custom90)
        assertEquals(90, custom90)
        timer.configure(custom90!!)
        assertEquals(90, timer.snapshot.value.plannedDurationMinutes)
        assertEquals(5400L, timer.snapshot.value.remainingSeconds)
        assertEquals("1:30:00", formatRemainingTime(timer.snapshot.value.remainingSeconds))

        // FINAL QA Scenario 4: Invalid: 0 / empty / negative -> validation -> cannot start
        val (emptyRes, emptyErr) = com.example.presentation.focus.validateCustomInput("", "")
        assertNull("Empty input cannot produce minutes", emptyRes)
        assertNotNull("Empty input must return validation error", emptyErr)

        val (zeroRes, zeroErr) = com.example.presentation.focus.validateCustomInput("0", "0")
        assertNull("Zero duration cannot produce minutes", zeroRes)
        assertNotNull("Zero duration must return validation error", zeroErr)

        val (negRes, negErr) = com.example.presentation.focus.validateCustomInput("-1", "0")
        assertNull("Negative hours cannot produce minutes", negRes)
        assertNotNull("Negative hours must return validation error", negErr)

        val (negMinRes, negMinErr) = com.example.presentation.focus.validateCustomInput("0", "-15")
        assertNull("Negative minutes cannot produce minutes", negMinRes)
        assertNotNull("Negative minutes must return validation error", negMinErr)
    }

    @Test
    fun testTreeOfLove14CharUnlockCode() = runTest {
        val service1 = com.example.domain.tree.ProductionUnlockCodeService()
        val oldResult = service1.redeemCode("#RITIKSHAForever0001")
        assertTrue(oldResult is com.example.domain.tree.CodeRedemptionResult.Error)

        val directResult = service1.redeemCode("L9K4M7P2Q8R5X3")
        assertTrue(directResult is com.example.domain.tree.CodeRedemptionResult.Success)
        assertEquals("tree_love", (directResult as com.example.domain.tree.CodeRedemptionResult.Success).treeId)

        val service2 = com.example.domain.tree.ProductionUnlockCodeService()
        val groupedResult = service2.redeemCode("l9k4-m7p2q-8r5x3")
        assertTrue(groupedResult is com.example.domain.tree.CodeRedemptionResult.Success)
        assertEquals("tree_love", (groupedResult as com.example.domain.tree.CodeRedemptionResult.Success).treeId)
    }

    @Test
    fun testTreeGrowthProgressionSystem() {
        val now = System.currentTimeMillis()
        val initial = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = "tree_sakura",
            sessions = emptyList()
        )
        assertEquals(com.example.domain.tree.TreeGrowthStage.SEED, initial.stage)
        assertEquals(0, initial.completedMinutes)

        // Cancelled and interrupted sessions must grant zero growth
        val cancelledAndInterrupted = listOf(
            com.example.domain.model.FocusSession(
                id = 1L, startTime = now, endTime = now + 600_000L,
                plannedDurationMinutes = 25, actualDurationSeconds = 600L,
                mode = FocusMode.STANDARD, status = "INTERRUPTED", sessionTreeId = "tree_sakura"
            ),
            com.example.domain.model.FocusSession(
                id = 2L, startTime = now + 700_000L, endTime = now + 710_000L,
                plannedDurationMinutes = 45, actualDurationSeconds = 1200L,
                mode = FocusMode.PLACEMENT, status = "CANCELLED", sessionTreeId = "tree_sakura"
            )
        )
        val noGrowth = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = "tree_sakura",
            sessions = cancelledAndInterrupted
        )
        assertEquals(com.example.domain.tree.TreeGrowthStage.SEED, noGrowth.stage)
        assertEquals(0, noGrowth.completedMinutes)

        // Duplicate completed session ID must be deduplicated cleanly
        val completed10m = com.example.domain.model.FocusSession(
            id = 10L, startTime = now + 1000L, endTime = now + 601_000L,
            plannedDurationMinutes = 10, actualDurationSeconds = 600L,
            mode = FocusMode.STANDARD, status = "COMPLETED", sessionTreeId = "tree_sakura"
        )
        val sproutProgress = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = "tree_sakura",
            sessions = listOf(completed10m, completed10m.copy())
        )
        assertEquals(com.example.domain.tree.TreeGrowthStage.SPROUT, sproutProgress.stage)
        assertEquals(10, sproutProgress.completedMinutes)
        assertEquals(1, sproutProgress.completedSessionsCount)

        // Progressive stages: Young (30m), Growing (65m), Mature (110m)
        val session20m = com.example.domain.model.FocusSession(
            id = 11L, startTime = now + 2000L, endTime = now + 1202_000L,
            plannedDurationMinutes = 20, actualDurationSeconds = 1200L,
            mode = FocusMode.STANDARD, status = "COMPLETED", sessionTreeId = "tree_sakura"
        )
        val youngProgress = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = "tree_sakura",
            sessions = listOf(completed10m, session20m)
        )
        assertEquals(com.example.domain.tree.TreeGrowthStage.YOUNG, youngProgress.stage)
        assertEquals(30, youngProgress.completedMinutes)

        val session35m = com.example.domain.model.FocusSession(
            id = 12L, startTime = now + 3000L, endTime = now + 2103_000L,
            plannedDurationMinutes = 35, actualDurationSeconds = 2100L,
            mode = FocusMode.PLACEMENT, status = "COMPLETED", sessionTreeId = "tree_sakura"
        )
        val growingProgress = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = "tree_sakura",
            sessions = listOf(completed10m, session20m, session35m)
        )
        assertEquals(com.example.domain.tree.TreeGrowthStage.GROWING, growingProgress.stage)
        assertEquals(65, growingProgress.completedMinutes)

        val session45m = com.example.domain.model.FocusSession(
            id = 13L, startTime = now + 4000L, endTime = now + 2704_000L,
            plannedDurationMinutes = 45, actualDurationSeconds = 2700L,
            mode = FocusMode.PLACEMENT, status = "COMPLETED", sessionTreeId = "tree_sakura"
        )
        val matureProgress = com.example.domain.tree.TreeGrowthProgressionEngine.calculateSpeciesProgress(
            treeId = "tree_sakura",
            sessions = listOf(completed10m, session20m, session35m, session45m)
        )
        assertEquals(com.example.domain.tree.TreeGrowthStage.MATURE, matureProgress.stage)
        assertEquals(110, matureProgress.completedMinutes)

        // Snapshot encode/decode round-trip persistence
        val encoded = com.example.domain.tree.TreeGrowthProgressionEngine.encodeSnapshot(
            mapOf("tree_sakura" to matureProgress)
        )
        val decoded = com.example.domain.tree.TreeGrowthProgressionEngine.decodeSnapshot(encoded)
        assertEquals(110, decoded["tree_sakura"]?.first)
        assertEquals(4, decoded["tree_sakura"]?.second)
    }

    @Test
    fun testTimerRecoveryAndNoFabricatedTime() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val timer = TimerEngine(TestScope(dispatcher))
        val startTs = 1_000_000_000L

        // Active recovery after 10 min elapsed + 2 min paused in a 25 min session
        val completed1 = timer.recover(
            persistedStartTimestamp = startTs,
            plannedMinutes = 25,
            persistedTotalPausedMs = 120_000L,
            persistedPausedAtTimestamp = 0L,
            nowTimestamp = startTs + 720_000L, // 12m wall clock - 2m paused = 10m genuine focus
            onComplete = {}
        )
        assertFalse(completed1)
        assertEquals(SessionState.ACTIVE, timer.snapshot.value.sessionState)
        assertEquals(600L, timer.snapshot.value.elapsedSeconds)
        assertEquals(900L, timer.snapshot.value.remainingSeconds)

        // Completion recovery after 40m wall clock in a 25 min session: capped strictly at 25m (no fabricated time)
        val timer2 = TimerEngine(TestScope(dispatcher))
        val completed2 = timer2.recover(
            persistedStartTimestamp = startTs,
            plannedMinutes = 25,
            persistedTotalPausedMs = 0L,
            persistedPausedAtTimestamp = 0L,
            nowTimestamp = startTs + 2_400_000L,
            onComplete = {}
        )
        assertTrue(completed2)
        assertEquals(SessionState.COMPLETED, timer2.snapshot.value.sessionState)
        assertEquals(1500L, timer2.snapshot.value.elapsedSeconds)
        assertEquals(0L, timer2.snapshot.value.remainingSeconds)
        timer.reset()
        timer2.reset()
    }

    @Test
    fun testStudyPlannerSummaryAndCalendarEngine() {
        val today = "2026-12-04"
        val tomorrow = com.example.domain.planner.StudyPlannerEngine.shiftDateKey(today, 1)
        val yesterday = com.example.domain.planner.StudyPlannerEngine.shiftDateKey(today, -1)
        assertEquals("2026-12-05", tomorrow)
        assertEquals("2026-12-03", yesterday)

        val week = com.example.domain.planner.StudyPlannerEngine.weekDateKeys(today)
        assertEquals(7, week.size)
        val monthCells = com.example.domain.planner.StudyPlannerEngine.monthGridDays(2026, 11, today)
        assertEquals(42, monthCells.size)
        assertTrue(monthCells.any { it.isToday && it.dateKey == today && it.dayOfMonth == 4 })

        val emptySummary = com.example.domain.planner.StudyPlannerEngine.buildSummary(
            subjects = emptyList(),
            chapters = emptyList(),
            tasks = emptyList(),
            exams = emptyList(),
            schedules = emptyList(),
            todayKey = today
        )
        assertEquals(0, emptySummary.totalTasks)
        assertEquals(0, emptySummary.taskCompletionPercent)

        val subjects = listOf(com.example.data.local.entity.StudySubjectEntity(id = 1L, name = "Physics"))
        val chapters = listOf(
            com.example.data.local.entity.StudyChapterEntity(id = 1L, subjectId = 1L, title = "Mechanics", isCompleted = true),
            com.example.data.local.entity.StudyChapterEntity(id = 2L, subjectId = 1L, title = "Optics", isCompleted = false)
        )
        val tasks = listOf(
            com.example.data.local.entity.StudyTaskEntity(
                id = 1L, title = "Lab report", category = "ASSIGNMENT",
                subjectId = 1L, subjectName = "Physics", dueDateKey = tomorrow, isCompleted = false
            ),
            com.example.data.local.entity.StudyTaskEntity(
                id = 2L, title = "Problem Set 1", category = "HOMEWORK",
                subjectId = 1L, subjectName = "Physics", dueDateKey = yesterday, isCompleted = true
            )
        )
        val exams = listOf(
            com.example.data.local.entity.StudyExamEntity(
                id = 1L, title = "Physics Final", subjectId = 1L, subjectName = "Physics", examDateKey = "2026-12-10"
            )
        )
        val summary = com.example.domain.planner.StudyPlannerEngine.buildSummary(
            subjects = subjects,
            chapters = chapters,
            tasks = tasks,
            exams = exams,
            schedules = emptyList(),
            todayKey = today
        )
        assertEquals(1, summary.totalSubjects)
        assertEquals(2, summary.totalChapters)
        assertEquals(1, summary.completedChapters)
        assertEquals(50, summary.chapterCompletionPercent)
        assertEquals(2, summary.totalTasks)
        assertEquals(1, summary.completedTasks)
        assertEquals(50, summary.taskCompletionPercent)
        assertEquals(1, summary.upcomingExamsCount)
        assertEquals("Physics Final", summary.nextExamTitle)
        assertEquals(6, summary.nextExamDaysLeft)
    }

    @Test
    fun testAiCoachContextAndErrorHandling() {
        val emptyContext = com.example.ai.StudentFocusContext(
            todayMinutes = 0,
            dailyGoalMinutes = 120,
            activeTreeName = "Emerald Oak",
            activeTreeStageName = "Seed"
        )
        val prompt = com.example.ai.FocusAiCoachService.buildContextualPrompt(
            userPrompt = "What should I study today?",
            studentContext = emptyContext
        )
        assertTrue(prompt.contains("Today focused: 0 min / 120 min daily goal"))
        assertTrue(prompt.contains("Pending tasks / assignments / deadlines: None recorded"))
        assertTrue(prompt.contains("Upcoming exam dates: None recorded"))
        assertTrue(prompt.contains("Student Request: What should I study today?"))

        val netMsg = com.example.ai.FocusAiCoachService.classifyErrorMessage(
            java.net.UnknownHostException("Unable to resolve host")
        )
        assertTrue(netMsg.contains("Network error", ignoreCase = true))

        val quotaMsg = com.example.ai.FocusAiCoachService.classifyErrorMessage(
            RuntimeException("HTTP 429 quota exceeded")
        )
        assertTrue(quotaMsg.contains("quota", ignoreCase = true))

        val serverMsg = com.example.ai.FocusAiCoachService.classifyErrorMessage(
            IllegalStateException("Model models/gemini-2.5-flash not found")
        )
        assertTrue(serverMsg.contains("gemini-2.5-flash"))

        // History must enforce alternating user -> model and strip trailing user message
        val rawHistory = listOf(
            com.example.ai.CoachMessage(id = 1L, isUser = true, text = "First user"),
            com.example.ai.CoachMessage(id = 2L, isUser = false, text = "First reply"),
            com.example.ai.CoachMessage(id = 3L, isUser = true, text = "Retrying user")
        )
        val alternating = com.example.ai.FocusAiCoachService.buildAlternatingHistory(rawHistory)
        assertEquals(2, alternating.size)
        assertEquals("user", alternating[0].role)
        assertEquals("model", alternating[1].role)
    }

    @Test
    fun testCompletedForestTreesRenderAtMatureStageForAllSpecies() {
        for (item in com.example.domain.tree.TreeCatalog.ALL_TREES) {
            val plantedTree = com.example.domain.model.Tree(
                id = 1L,
                growthLevel = 2, // e.g., 1st 25m session stored species milestone Sprout
                species = item.id,
                treeId = item.id,
                completionStatus = "COMPLETED"
            )
            assertEquals(
                "Completed planted tree for ${item.id} must render as Mature tree in My Forest",
                com.example.domain.tree.TreeGrowthStage.MATURE,
                com.example.presentation.forest.resolveForestPlantedTreeStage(plantedTree)
            )
        }
        val (_, _, heroScale) = com.example.presentation.forest.getStableTreeSlot(0, 1)
        assertTrue("Single hero tree scale must be >= 0.40f, was $heroScale", heroScale >= 0.40f)
    }

    @Test
    fun testBlocksStatusReflectsRealPermissionsHonestly() {
        val dndDenied = com.example.lock.FocusLockState(
            isDndEnabledByUser = true,
            isDndPermissionGranted = false,
            areNotificationsGranted = true
        )
        val gapSummary = com.example.lock.FocusLockManager.summarizeBlockingStatus(
            lockState = dndDenied,
            isSessionActive = false,
            isPlacementDefault = false
        )
        assertTrue(gapSummary.hasPermissionGap)
        assertTrue(gapSummary.headline.contains("Permission Required", ignoreCase = true))
        assertFalse(gapSummary.detail.contains("Priority DND •"))

        val activeFull = com.example.lock.FocusLockState(
            isStrictEnabledByUser = true,
            isDndEnabledByUser = true,
            isDndPermissionGranted = true,
            isDndCurrentlyActive = true,
            areNotificationsGranted = true,
            isLockActive = true,
            lockMode = android.app.ActivityManager.LOCK_TASK_MODE_PINNED
        )
        val liveSummary = com.example.lock.FocusLockManager.summarizeBlockingStatus(
            lockState = activeFull,
            isSessionActive = true,
            isPlacementDefault = true
        )
        assertFalse(liveSummary.hasPermissionGap)
        assertEquals("Focus Shield Active", liveSummary.headline)
        assertTrue(liveSummary.detail.contains("Priority DND"))
        assertTrue(liveSummary.detail.contains("Screen Pinning"))
        assertTrue(liveSummary.detail.contains("Placement Guard"))
    }

    @Test
    fun testFocusAnalyticsEngineUsesOnlyGenuineDataAndDeduplicates() {
        val now = System.currentTimeMillis()
        val emptyPlanner = com.example.domain.planner.PlannerStatsSummary()

        // Empty state: zero invented numbers and onboarding insight
        val emptyAnalytics = com.example.domain.analytics.FocusAnalyticsEngine.buildAnalytics(
            sessions = emptyList(),
            plannerStats = emptyPlanner,
            nowTimestamp = now
        )
        assertEquals(0L, emptyAnalytics.totalFocusMinutes)
        assertEquals(0, emptyAnalytics.completedSessionsCount)
        assertEquals(0, emptyAnalytics.todayFocusMinutes)
        assertEquals(7, emptyAnalytics.dailyActivity7Days.size)
        assertTrue(emptyAnalytics.dailyActivity7Days.all { it.focusedMinutes == 0 })
        assertEquals(4, emptyAnalytics.weeklyTrends4Weeks.size)
        assertEquals(28, emptyAnalytics.monthlyActivity28Days.size)
        assertNull(emptyAnalytics.weeklyTrendDeltaPercent)

        // Completed, duplicate, and cancelled sessions + subject tags + planner tasks
        val dayMs = 86_400_000L
        val session1 = com.example.domain.model.FocusSession(
            id = 10L,
            startTime = now - 1_500_000L,
            endTime = now,
            plannedDurationMinutes = 25,
            actualDurationSeconds = 1500L,
            mode = FocusMode.PLACEMENT,
            status = "COMPLETED",
            note = "Physics • Mechanics"
        )
        val session2 = com.example.domain.model.FocusSession(
            id = 11L,
            startTime = now - 8 * dayMs,
            endTime = now - 8 * dayMs + 1_800_000L,
            plannedDurationMinutes = 30,
            actualDurationSeconds = 1800L,
            mode = FocusMode.STANDARD,
            status = "COMPLETED",
            note = "Math"
        )
        val cancelled = com.example.domain.model.FocusSession(
            id = 12L,
            startTime = now - 500_000L,
            endTime = now - 498_000L,
            plannedDurationMinutes = 45,
            actualDurationSeconds = 2L,
            mode = FocusMode.STANDARD,
            status = "CANCELLED"
        )
        val planner = com.example.domain.planner.PlannerStatsSummary(
            totalTasks = 4,
            completedTasks = 3,
            pendingTasks = 1
        )
        // Include duplicate session1 to verify deduplication
        val realAnalytics = com.example.domain.analytics.FocusAnalyticsEngine.buildAnalytics(
            sessions = listOf(session1, session1.copy(), session2, cancelled),
            plannerStats = planner,
            nowTimestamp = now
        )
        assertEquals(55L, realAnalytics.totalFocusMinutes)
        assertEquals(2, realAnalytics.completedSessionsCount)
        assertEquals(1, realAnalytics.incompleteSessionsCount)
        assertEquals(25, realAnalytics.todayFocusMinutes)
        assertEquals(25, realAnalytics.weeklyFocusMinutes)
        assertEquals(30, realAnalytics.previousWeekFocusMinutes)
        assertEquals(55, realAnalytics.monthlyFocusMinutes)
        assertEquals(67, realAnalytics.completionRatePercent)
        assertEquals(3, realAnalytics.completedTasksCount)
        assertEquals(4, realAnalytics.totalTasksCount)
        assertEquals(2, realAnalytics.subjectBreakdown.size)
        assertEquals("Math", realAnalytics.subjectBreakdown[0].subjectLabel)
        assertEquals(30, realAnalytics.subjectBreakdown[0].focusedMinutes)
        assertEquals("Physics • Mechanics", realAnalytics.subjectBreakdown[1].subjectLabel)
        assertEquals(25, realAnalytics.subjectBreakdown[1].focusedMinutes)
    }

    @Test
    fun testProfileRewardsAndGenuineAchievementsOnlyUnlockWhenMet() {
        val now = System.currentTimeMillis()
        val catalog = com.example.data.local.FocusForestDatabase.INITIAL_ACHIEVEMENTS.map {
            com.example.domain.model.Achievement(
                id = it.id,
                title = it.title,
                description = it.description,
                iconKey = it.iconKey,
                isUnlocked = false,
                unlockedAt = null,
                currentProgress = 0,
                targetProgress = it.targetProgress,
                xpReward = it.xpReward
            )
        }
        val emptyProgress = com.example.domain.model.ForestProgress()
        val emptyGrowth = com.example.domain.tree.TreeCatalog.ALL_TREES.associate {
            it.id to com.example.domain.tree.SpeciesGrowthProgress(treeId = it.id)
        }
        val emptyAnalytics = com.example.domain.analytics.ProductivityAnalyticsSummary()
        val emptyPlanner = com.example.domain.planner.PlannerStatsSummary()

        // 1. Fresh user: zero achievements should unlock
        val zeroEval = com.example.domain.profile.ProfileRewardsEngine.evaluateAchievements(
            existingCatalog = catalog,
            sessions = emptyList(),
            trees = emptyList(),
            progress = emptyProgress,
            speciesGrowthMap = emptyGrowth,
            analytics = emptyAnalytics,
            plannerStats = emptyPlanner,
            nowTimestamp = now
        )
        assertTrue(zeroEval.none { it.isUnlocked })
        assertTrue(zeroEval.all { it.currentProgress == 0 })

        // 2. Real completed placement session (75m -> reaches stage_sprout, stage_young, stage_growing, weekly_60, one_hour, deep_focus)
        // plus 3-day streak & 2 planner tasks -> genuine selective unlock without false positives
        val realSession = com.example.domain.model.FocusSession(
            id = 1L,
            startTime = now - 4_500_000L,
            endTime = now,
            plannedDurationMinutes = 75,
            actualDurationSeconds = 4500L,
            mode = FocusMode.PLACEMENT,
            status = "COMPLETED",
            sessionTreeId = "tree_default"
        )
        val plantedTree = com.example.domain.model.Tree(
            id = 1L,
            growthLevel = 4,
            species = "tree_default",
            treeId = "tree_default",
            createdFromSessionId = 1L,
            completedAt = now
        )
        val realProgress = com.example.domain.model.ForestProgress(
            totalXP = 225,
            totalFocusMinutes = 75L,
            treeCount = 1,
            forestLevel = 2,
            currentGrowth = 25,
            currentStreakDays = 3,
            bestStreakDays = 3
        )
        val realPlanner = com.example.domain.planner.PlannerStatsSummary(
            totalTasks = 5,
            completedTasks = 2,
            pendingTasks = 3
        )
        val realGrowth = com.example.domain.tree.TreeGrowthProgressionEngine.calculateAllSpeciesProgress(
            sessions = listOf(realSession),
            trees = listOf(plantedTree)
        )
        val realAnalytics = com.example.domain.analytics.FocusAnalyticsEngine.buildAnalytics(
            sessions = listOf(realSession),
            plannerStats = realPlanner,
            nowTimestamp = now
        )

        val evaluated = com.example.domain.profile.ProfileRewardsEngine.evaluateAchievements(
            existingCatalog = catalog,
            sessions = listOf(realSession),
            trees = listOf(plantedTree),
            progress = realProgress,
            speciesGrowthMap = realGrowth,
            analytics = realAnalytics,
            plannerStats = realPlanner,
            nowTimestamp = now
        ).associateBy { it.id }

        assertTrue(evaluated["first_session"]!!.isUnlocked)
        assertTrue(evaluated["first_tree"]!!.isUnlocked)
        assertTrue(evaluated["first_placement"]!!.isUnlocked)
        assertTrue(evaluated["one_hour"]!!.isUnlocked)
        assertTrue(evaluated["weekly_60"]!!.isUnlocked)
        assertTrue(evaluated["streak_3"]!!.isUnlocked)
        assertTrue(evaluated["first_task"]!!.isUnlocked)
        assertTrue(evaluated["deep_focus"]!!.isUnlocked)
        assertTrue(evaluated["stage_growing"]!!.isUnlocked)

        // Higher thresholds must remain strictly locked with genuine partial progress
        assertFalse(evaluated["sessions_10"]!!.isUnlocked)
        assertEquals(1, evaluated["sessions_10"]!!.currentProgress)
        assertFalse(evaluated["streak_7"]!!.isUnlocked)
        assertEquals(3, evaluated["streak_7"]!!.currentProgress)
        assertFalse(evaluated["tasks_10"]!!.isUnlocked)
        assertEquals(2, evaluated["tasks_10"]!!.currentProgress)
        assertFalse(evaluated["stage_mature"]!!.isUnlocked)
        assertEquals(75, evaluated["stage_mature"]!!.currentProgress)

        // 3. Genuine rewards summary connected to owned species & rank
        val rewards = com.example.domain.profile.ProfileRewardsEngine.buildRewardsSummary(
            progress = realProgress,
            ownedTreeIds = setOf("tree_default"),
            activeTreeId = "tree_default",
            speciesGrowthMap = realGrowth,
            achievements = evaluated.values.toList(),
            analytics = realAnalytics,
            plannerStats = realPlanner
        )
        assertEquals(2, rewards.rank.level)
        assertEquals("Sprout Tender", rewards.rank.title)
        assertEquals(1, rewards.ownedSpeciesCount)
        assertEquals(0, rewards.matureSpeciesCount)
        assertEquals(1, rewards.growingOrHigherSpeciesCount)
        val badgesById = rewards.milestoneBadges.associateBy { it.id }
        assertTrue(badgesById["badge_consistency"]!!.unlocked)
        assertTrue(badgesById["badge_scholar"]!!.unlocked)
        assertFalse(badgesById["badge_mature"]!!.unlocked)
    }

    @Test
    fun testRoyalPeacockTreeUnlockCodeAnd2HourMarathonUnlock() = kotlinx.coroutines.test.runTest {
        val peacock = com.example.domain.tree.TreeCatalog.findById("tree_peacock")
        assertEquals("tree_peacock", peacock.id)
        assertEquals("Royal Peacock Celestia", peacock.name)
        assertEquals("PCK2H", peacock.codePrefix)

        // Special unique code unlocks ONLY tree_peacock once atomically
        val service = com.example.domain.tree.ProductionUnlockCodeService()
        val redeem1 = service.redeemCode("ROYAL-PCK-120M-CELESTIA")
        assertTrue(redeem1 is com.example.domain.tree.CodeRedemptionResult.Success)
        assertEquals("tree_peacock", (redeem1 as com.example.domain.tree.CodeRedemptionResult.Success).treeId)

        val redeemTwice = service.redeemCode("ROYAL-PCK-120M-CELESTIA")
        assertTrue(redeemTwice is com.example.domain.tree.CodeRedemptionResult.Error)

        // Verify 2-hour marathon achievement requires full 120 completed minutes (strictly locked at 90m)
        val now = System.currentTimeMillis()
        val catalog = com.example.data.local.FocusForestDatabase.INITIAL_ACHIEVEMENTS.map {
            com.example.domain.model.Achievement(
                id = it.id,
                title = it.title,
                description = it.description,
                iconKey = it.iconKey,
                isUnlocked = false,
                unlockedAt = null,
                currentProgress = 0,
                targetProgress = it.targetProgress,
                xpReward = it.xpReward
            )
        }
        val session90 = com.example.domain.model.FocusSession(
            id = 50L,
            startTime = now - 5_400_000L,
            endTime = now,
            plannedDurationMinutes = 90,
            actualDurationSeconds = 5400L,
            mode = FocusMode.STANDARD,
            status = "COMPLETED",
            sessionTreeId = "tree_default"
        )
        val eval90 = com.example.domain.profile.ProfileRewardsEngine.evaluateAchievements(
            existingCatalog = catalog,
            sessions = listOf(session90),
            trees = emptyList(),
            progress = com.example.domain.model.ForestProgress(totalFocusMinutes = 90L),
            speciesGrowthMap = emptyMap(),
            analytics = com.example.domain.analytics.FocusAnalyticsEngine.buildAnalytics(listOf(session90), com.example.domain.planner.PlannerStatsSummary(), now),
            plannerStats = com.example.domain.planner.PlannerStatsSummary(),
            nowTimestamp = now
        ).associateBy { it.id }
        assertFalse(eval90["marathon_2h"]!!.isUnlocked)
        assertEquals(90, eval90["marathon_2h"]!!.currentProgress)

        val session120 = session90.copy(
            id = 51L,
            startTime = now - 7_200_000L,
            plannedDurationMinutes = 120,
            actualDurationSeconds = 7200L
        )
        val eval120 = com.example.domain.profile.ProfileRewardsEngine.evaluateAchievements(
            existingCatalog = catalog,
            sessions = listOf(session120),
            trees = emptyList(),
            progress = com.example.domain.model.ForestProgress(totalFocusMinutes = 120L),
            speciesGrowthMap = emptyMap(),
            analytics = com.example.domain.analytics.FocusAnalyticsEngine.buildAnalytics(listOf(session120), com.example.domain.planner.PlannerStatsSummary(), now),
            plannerStats = com.example.domain.planner.PlannerStatsSummary(),
            nowTimestamp = now
        ).associateBy { it.id }
        assertTrue(eval120["marathon_2h"]!!.isUnlocked)
        assertEquals(120, eval120["marathon_2h"]!!.currentProgress)
    }

    @Test
    fun testEkuuPlannerExecutorFullCrudAcrossSubjectsChaptersTasksExamsAndSchedules() = runTest {
        val subjectsFlow = MutableStateFlow<List<com.example.data.local.entity.StudySubjectEntity>>(emptyList())
        val chaptersFlow = MutableStateFlow<List<com.example.data.local.entity.StudyChapterEntity>>(emptyList())
        val tasksFlow = MutableStateFlow<List<com.example.data.local.entity.StudyTaskEntity>>(emptyList())
        val examsFlow = MutableStateFlow<List<com.example.data.local.entity.StudyExamEntity>>(emptyList())
        val schedulesFlow = MutableStateFlow<List<com.example.data.local.entity.FocusScheduleEntity>>(emptyList())
        var nextId = 1L

        val fakeDao = object : com.example.data.local.dao.StudentProductivityDao {
            override fun getAllSchedulesFlow(): Flow<List<com.example.data.local.entity.FocusScheduleEntity>> = schedulesFlow
            override suspend fun getEnabledSchedulesSync() = schedulesFlow.value.filter { it.isEnabled }
            override suspend fun findScheduleById(id: Long) = schedulesFlow.value.firstOrNull { it.id == id }
            override suspend fun insertSchedule(schedule: com.example.data.local.entity.FocusScheduleEntity): Long {
                val id = nextId++; schedulesFlow.value = schedulesFlow.value + schedule.copy(id = id); return id
            }
            override suspend fun updateSchedule(schedule: com.example.data.local.entity.FocusScheduleEntity) {
                schedulesFlow.value = schedulesFlow.value.map { if (it.id == schedule.id) schedule else it }
            }
            override suspend fun deleteSchedule(schedule: com.example.data.local.entity.FocusScheduleEntity) {
                schedulesFlow.value = schedulesFlow.value.filterNot { it.id == schedule.id }
            }

            override fun getAllGroupsFlow(): Flow<List<com.example.data.local.entity.FocusGroupEntity>> = MutableStateFlow(emptyList())
            override suspend fun findGroupByCode(code: String) = null
            override suspend fun insertGroup(group: com.example.data.local.entity.FocusGroupEntity) = 0L
            override suspend fun updateGroup(group: com.example.data.local.entity.FocusGroupEntity) {}
            override suspend fun deleteGroup(group: com.example.data.local.entity.FocusGroupEntity) {}

            override fun getAllBlockRulesFlow(): Flow<List<com.example.data.local.entity.BlockRuleEntity>> = MutableStateFlow(emptyList())
            override suspend fun insertBlockRule(rule: com.example.data.local.entity.BlockRuleEntity) = 0L
            override suspend fun updateBlockRule(rule: com.example.data.local.entity.BlockRuleEntity) {}
            override suspend fun deleteBlockRule(rule: com.example.data.local.entity.BlockRuleEntity) {}

            override fun getAllSubjectsFlow(): Flow<List<com.example.data.local.entity.StudySubjectEntity>> = subjectsFlow
            override suspend fun insertSubject(subject: com.example.data.local.entity.StudySubjectEntity): Long {
                val id = nextId++; subjectsFlow.value = subjectsFlow.value + subject.copy(id = id); return id
            }
            override suspend fun updateSubject(subject: com.example.data.local.entity.StudySubjectEntity) {
                subjectsFlow.value = subjectsFlow.value.map { if (it.id == subject.id) subject else it }
            }
            override suspend fun deleteSubject(subject: com.example.data.local.entity.StudySubjectEntity) {
                subjectsFlow.value = subjectsFlow.value.filterNot { it.id == subject.id }
            }

            override fun getAllChaptersFlow(): Flow<List<com.example.data.local.entity.StudyChapterEntity>> = chaptersFlow
            override suspend fun insertChapter(chapter: com.example.data.local.entity.StudyChapterEntity): Long {
                val id = nextId++; chaptersFlow.value = chaptersFlow.value + chapter.copy(id = id); return id
            }
            override suspend fun updateChapter(chapter: com.example.data.local.entity.StudyChapterEntity) {
                chaptersFlow.value = chaptersFlow.value.map { if (it.id == chapter.id) chapter else it }
            }
            override suspend fun deleteChapter(chapter: com.example.data.local.entity.StudyChapterEntity) {
                chaptersFlow.value = chaptersFlow.value.filterNot { it.id == chapter.id }
            }
            override suspend fun deleteChaptersBySubject(subjectId: Long) {
                chaptersFlow.value = chaptersFlow.value.filterNot { it.subjectId == subjectId }
            }

            override fun getAllTasksFlow(): Flow<List<com.example.data.local.entity.StudyTaskEntity>> = tasksFlow
            override suspend fun insertTask(task: com.example.data.local.entity.StudyTaskEntity): Long {
                val id = nextId++; tasksFlow.value = tasksFlow.value + task.copy(id = id); return id
            }
            override suspend fun updateTask(task: com.example.data.local.entity.StudyTaskEntity) {
                tasksFlow.value = tasksFlow.value.map { if (it.id == task.id) task else it }
            }
            override suspend fun deleteTask(task: com.example.data.local.entity.StudyTaskEntity) {
                tasksFlow.value = tasksFlow.value.filterNot { it.id == task.id }
            }

            override fun getAllExamsFlow(): Flow<List<com.example.data.local.entity.StudyExamEntity>> = examsFlow
            override suspend fun insertExam(exam: com.example.data.local.entity.StudyExamEntity): Long {
                val id = nextId++; examsFlow.value = examsFlow.value + exam.copy(id = id); return id
            }
            override suspend fun updateExam(exam: com.example.data.local.entity.StudyExamEntity) {
                examsFlow.value = examsFlow.value.map { if (it.id == exam.id) exam else it }
            }
            override suspend fun deleteExam(exam: com.example.data.local.entity.StudyExamEntity) {
                examsFlow.value = examsFlow.value.filterNot { it.id == exam.id }
            }

            override fun getAllCoachMessagesFlow(): Flow<List<com.example.data.local.entity.AiCoachMessageEntity>> = MutableStateFlow(emptyList())
            override suspend fun insertCoachMessage(message: com.example.data.local.entity.AiCoachMessageEntity) = 0L
            override suspend fun clearCoachMessages() {}

            override suspend fun getAllSchedulesList() = schedulesFlow.value
            override suspend fun getAllGroupsList() = emptyList<com.example.data.local.entity.FocusGroupEntity>()
            override suspend fun getAllBlockRulesList() = emptyList<com.example.data.local.entity.BlockRuleEntity>()
            override suspend fun getAllSubjectsList() = subjectsFlow.value
            override suspend fun getAllChaptersList() = chaptersFlow.value
            override suspend fun getAllTasksList() = tasksFlow.value
            override suspend fun getAllExamsList() = examsFlow.value
            override suspend fun clearSchedules() { schedulesFlow.value = emptyList() }
            override suspend fun clearGroups() {}
            override suspend fun clearBlockRules() {}
            override suspend fun clearSubjects() { subjectsFlow.value = emptyList() }
            override suspend fun clearChapters() { chaptersFlow.value = emptyList() }
            override suspend fun clearTasks() { tasksFlow.value = emptyList() }
            override suspend fun clearExams() { examsFlow.value = emptyList() }
        }

        val executor = com.example.ai.RoomEkuuPlannerExecutor(fakeDao)

        // 1. Create & update Subject
        val subRes = executor.execute(
            "upsert_subject",
            mapOf("name" to JsonPrimitive("Physics"), "targetWeeklyMinutes" to JsonPrimitive(300))
        )
        assertTrue(subRes["ok"]!!.jsonPrimitive.boolean)
        assertEquals(1, subjectsFlow.first().size)
        assertEquals(300, subjectsFlow.first()[0].targetWeeklyMinutes)

        // 2. Add Chapter under new auto-created Chemistry subject & mark completed
        val chapRes = executor.execute(
            "upsert_chapter",
            mapOf(
                "subjectName" to JsonPrimitive("Chemistry"),
                "title" to JsonPrimitive("Organic Reactions"),
                "estimatedMinutes" to JsonPrimitive(60)
            )
        )
        assertTrue(chapRes["ok"]!!.jsonPrimitive.boolean)
        assertEquals(2, subjectsFlow.first().size)
        assertEquals(1, chaptersFlow.first().size)

        val chapDone = executor.execute(
            "upsert_chapter",
            mapOf("title" to JsonPrimitive("Organic Reactions"), "isCompleted" to JsonPrimitive(true))
        )
        assertTrue(chapDone["isCompleted"]!!.jsonPrimitive.boolean)

        // 3. Add, update, and complete Task
        val taskRes = executor.execute(
            "upsert_task",
            mapOf(
                "title" to JsonPrimitive("Solve Kinematics Sheet"),
                "subjectName" to JsonPrimitive("Physics"),
                "category" to JsonPrimitive("ASSIGNMENT"),
                "dueDateKey" to JsonPrimitive("2026-12-10"),
                "priority" to JsonPrimitive("HIGH")
            )
        )
        assertTrue(taskRes["ok"]!!.jsonPrimitive.boolean)
        assertEquals("Physics", tasksFlow.first()[0].subjectName)
        assertEquals(subjectsFlow.first()[0].id, tasksFlow.first()[0].subjectId)

        val taskUpdate = executor.execute(
            "upsert_task",
            mapOf(
                "existingTitle" to JsonPrimitive("Solve Kinematics Sheet"),
                "title" to JsonPrimitive("Solve Kinematics Sheet v2"),
                "dueDateKey" to JsonPrimitive("2026-12-12"),
                "isCompleted" to JsonPrimitive(true)
            )
        )
        assertTrue(taskUpdate["ok"]!!.jsonPrimitive.boolean)
        assertEquals("Solve Kinematics Sheet v2", tasksFlow.first()[0].title)
        assertTrue(tasksFlow.first()[0].isCompleted)

        // 4. Add & reschedule Exam
        val examRes = executor.execute(
            "upsert_exam",
            mapOf(
                "title" to JsonPrimitive("Physics Mid-Term"),
                "subjectName" to JsonPrimitive("Physics"),
                "examDateKey" to JsonPrimitive("2026-12-18"),
                "examTimeText" to JsonPrimitive("10:00 AM")
            )
        )
        assertTrue(examRes["ok"]!!.jsonPrimitive.boolean)
        executor.execute(
            "upsert_exam",
            mapOf(
                "existingTitle" to JsonPrimitive("Physics Mid-Term"),
                "title" to JsonPrimitive("Physics Mid-Term"),
                "examDateKey" to JsonPrimitive("2026-12-21"),
                "examTimeText" to JsonPrimitive("09:30 AM")
            )
        )
        assertEquals("2026-12-21", examsFlow.first()[0].examDateKey)
        assertEquals("09:30 AM", examsFlow.first()[0].examTimeText)

        // 5. Add & update Class / Focus Schedule
        val schedRes = executor.execute(
            "upsert_schedule",
            mapOf(
                "title" to JsonPrimitive("Physics Live Class"),
                "subjectTag" to JsonPrimitive("Physics"),
                "startHour" to JsonPrimitive(7),
                "startMinute" to JsonPrimitive(30),
                "durationMinutes" to JsonPrimitive(60),
                "daysOfWeek" to JsonPrimitive("monday wednesday friday"),
                "mode" to JsonPrimitive("PLACEMENT")
            )
        )
        assertTrue(schedRes["ok"]!!.jsonPrimitive.boolean)
        val sched = schedulesFlow.first()[0]
        assertEquals(7, sched.startHour)
        assertEquals(30, sched.startMinute)
        assertEquals("Mon,Wed,Fri", sched.daysOfWeek)

        // 6. Snapshot verification + Deletes
        val snap = executor.execute("get_planner_snapshot", emptyMap())
        assertTrue(snap["ok"]!!.jsonPrimitive.boolean)
        assertEquals(2, snap["subjects"]!!.jsonArray.size)
        assertEquals(1, snap["schedules"]!!.jsonArray.size)

        assertTrue(executor.execute("delete_exam", mapOf("title" to JsonPrimitive("Physics Mid-Term")))["ok"]!!.jsonPrimitive.boolean)
        assertTrue(examsFlow.first().isEmpty())
        assertTrue(executor.execute("delete_schedule", mapOf("title" to JsonPrimitive("Physics Live Class")))["ok"]!!.jsonPrimitive.boolean)
        assertTrue(schedulesFlow.first().isEmpty())
        assertTrue(executor.execute("delete_task", mapOf("title" to JsonPrimitive("Solve Kinematics Sheet v2")))["ok"]!!.jsonPrimitive.boolean)
        assertTrue(tasksFlow.first().isEmpty())
        assertTrue(executor.execute("delete_subject", mapOf("name" to JsonPrimitive("Chemistry")))["ok"]!!.jsonPrimitive.boolean)
        assertTrue(chaptersFlow.first().isEmpty())

        // Verify prompt context includes currentDateKey
        val promptWithDate = com.example.ai.FocusAiCoachService.buildContextualPrompt(
            userPrompt = "Shift exam to tomorrow",
            studentContext = com.example.ai.StudentFocusContext(
                currentDateKey = "2026-12-06",
                currentDayOfWeek = "Sun"
            )
        )
        assertTrue(promptWithDate.contains("Current Date: 2026-12-06 (Sun)"))
    }

    @Test
    fun testCartoonAvatarCatalogAndEncoding() {
        val chars = com.example.domain.profile.CartoonAvatarCatalog.CHARACTERS
        val backdrops = com.example.domain.profile.CartoonAvatarCatalog.BACKDROPS
        assertEquals(8, chars.size)
        assertEquals(6, backdrops.size)

        for (ch in chars) {
            for (bg in backdrops) {
                val encoded = com.example.domain.profile.CartoonAvatarCatalog.encode(ch.id, bg.id)
                assertTrue(com.example.domain.profile.CartoonAvatarCatalog.isCartoonAvatarId(encoded))
                val parsed = com.example.domain.profile.CartoonAvatarCatalog.parse(encoded)
                assertNotNull(parsed)
                assertEquals(ch.id, parsed!!.character.id)
                assertEquals(bg.id, parsed.backdrop.id)
            }
        }

        // Deterministic seed resolution & legacy ID mapping
        val seededA1 = com.example.domain.profile.CartoonAvatarCatalog.resolveOrDefault("", seed = "uid_user_a")
        val seededA2 = com.example.domain.profile.CartoonAvatarCatalog.resolveOrDefault("", seed = "uid_user_a")
        assertEquals(seededA1, seededA2)
        assertEquals("scholar_glasses", com.example.domain.profile.CartoonAvatarCatalog.findCharacter("owl_sage").id)
        assertNull(com.example.domain.profile.CartoonAvatarCatalog.parse("tree_sakura"))
    }

    @Test
    fun testCloudSyncOfflineQueueReconnectReinstallAndUserIsolation() = runTest {
        class InMemoryCloudBackend : com.example.data.sync.CloudSyncBackend {
            val remoteByUid = linkedMapOf<String, com.example.data.sync.CloudUserSnapshot>()
            override suspend fun fetchUserSnapshot(uid: String): Result<com.example.data.sync.CloudUserSnapshot?> =
                Result.success(remoteByUid[uid])
            override suspend fun uploadUserSnapshot(snapshot: com.example.data.sync.CloudUserSnapshot): Result<Long> {
                remoteByUid[snapshot.uid] = snapshot
                return Result.success(snapshot.updatedAt.coerceAtLeast(1000L))
            }
        }

        class InMemoryLocalStore : com.example.data.sync.LocalSyncStore {
            var ownerUid: String? = null
            var pendingCount: Int = 0
            var lastSyncAt: Long = 0L
            var snapshot = com.example.data.sync.CloudUserSnapshot()

            override suspend fun getLastOwnerUid(): String? = ownerUid
            override suspend fun setLastOwnerUid(uid: String) { ownerUid = uid }
            override suspend fun getPendingSyncCount(): Int = pendingCount
            override suspend fun getLastSyncAt(): Long = lastSyncAt
            override suspend fun markSyncPending(increment: Int) { pendingCount += increment }
            override suspend fun markSyncCompleted(uid: String, timestampMs: Long) {
                ownerUid = uid
                pendingCount = 0
                lastSyncAt = timestampMs
            }
            override suspend fun exportLocalSnapshot(uid: String, email: String): com.example.data.sync.CloudUserSnapshot =
                snapshot.copy(uid = uid, email = email)
            override suspend fun applyCloudSnapshot(snapshot: com.example.data.sync.CloudUserSnapshot, targetUid: String) {
                this.snapshot = snapshot
                this.ownerUid = targetUid
            }
            override suspend fun clearAllLocalUserDataAndPrefs() {
                ownerUid = null
                pendingCount = 0
                lastSyncAt = 0L
                snapshot = com.example.data.sync.CloudUserSnapshot()
            }
        }

        val cloud = InMemoryCloudBackend()
        var local = InMemoryLocalStore()
        var online = true
        var clock = 10_000L
        var coordinator = com.example.data.sync.AccountSyncCoordinator(
            localStore = local,
            cloudBackend = cloud,
            isOnlineProvider = { online },
            nowProvider = { clock++ }
        )

        val userA = com.example.auth.AuthUser(
            uid = "uid_user_a",
            email = "usera@gmail.com",
            displayName = "Alice",
            isEmailVerified = true,
            providerId = "google.com"
        )
        val userB = com.example.auth.AuthUser(
            uid = "uid_user_b",
            email = "userb@gmail.com",
            displayName = "Bob",
            isEmailVerified = true,
            providerId = "google.com"
        )

        // 1. User A signs in, records session 1 online with customized toon avatar
        local.snapshot = com.example.data.sync.CloudUserSnapshot(
            displayName = "Alice A",
            avatarTreeId = com.example.domain.profile.CartoonAvatarCatalog.encode("cool_shades", "sunny_yellow"),
            ownedTrees = setOf("tree_default", "tree_sakura"),
            activeTreeId = "tree_sakura",
            sessions = listOf(
                com.example.data.local.entity.FocusSessionEntity(
                    id = 1L, startTime = 1000L, endTime = 2500_000L,
                    plannedDurationMinutes = 25, actualDurationSeconds = 1500L,
                    mode = "PLACEMENT", status = "COMPLETED", earnedXP = 75, sessionTreeId = "tree_sakura"
                )
            ),
            forestProgress = com.example.data.local.entity.ForestProgressEntity(
                id = 1, totalXP = 75, totalFocusMinutes = 25L, treeCount = 1, forestLevel = 1, currentGrowth = 75
            ),
            updatedAt = 5000L
        )
        local.markSyncPending(1)
        coordinator.onAuthUserChanged(userA)
        assertTrue(coordinator.syncStatus.value is com.example.data.sync.CloudSyncStatus.Synced)
        assertEquals(1, cloud.remoteByUid["uid_user_a"]?.sessions?.size)

        // 2. Disconnect internet -> record session 2 offline -> verify OfflinePending queue
        online = false
        local.snapshot = local.snapshot.copy(
            studyGoalNote = "NEET 2027 Physics",
            sessions = local.snapshot.sessions + com.example.data.local.entity.FocusSessionEntity(
                id = 2L, startTime = 5000L, endTime = 7700_000L,
                plannedDurationMinutes = 45, actualDurationSeconds = 2700L,
                mode = "STANDARD", status = "COMPLETED", earnedXP = 110, sessionTreeId = "tree_default"
            ),
            updatedAt = 9000L
        )
        coordinator.notifyLocalMutation()
        val offlineStatus = coordinator.syncStatus.value as com.example.data.sync.CloudSyncStatus.OfflinePending
        assertEquals(1, offlineStatus.pendingCount)

        // 3. Reconnect internet -> queue drains cleanly without duplicating session 1
        online = true
        coordinator.onNetworkConnectivityChanged(true)
        assertTrue(coordinator.syncStatus.value is com.example.data.sync.CloudSyncStatus.Synced)
        val syncedA = cloud.remoteByUid["uid_user_a"]!!
        assertEquals(2, syncedA.sessions.size)
        assertEquals(70L, syncedA.forestProgress.totalFocusMinutes)
        assertEquals("NEET 2027 Physics", syncedA.studyGoalNote)
        assertEquals("cartoon:cool_shades:sunny_yellow", syncedA.avatarTreeId)

        // 4. Sign out User A -> local wiped, cloud preserved
        coordinator.signOutAndIsolate()
        assertEquals(com.example.data.sync.CloudSyncStatus.LocalOnly, coordinator.syncStatus.value)
        assertTrue(local.snapshot.sessions.isEmpty())
        assertEquals("", local.snapshot.displayName)
        assertEquals(2, cloud.remoteByUid["uid_user_a"]?.sessions?.size)

        // 5. User B signs in -> receives only User B's data, zero bleed from User A
        cloud.remoteByUid["uid_user_b"] = com.example.data.sync.CloudUserSnapshot(
            uid = "uid_user_b",
            email = "userb@gmail.com",
            displayName = "Bob",
            avatarTreeId = com.example.domain.profile.CartoonAvatarCatalog.encode("zen_monk", "mint"),
            sessions = listOf(
                com.example.data.local.entity.FocusSessionEntity(
                    id = 10L, startTime = 9999L, endTime = 10999L,
                    plannedDurationMinutes = 15, actualDurationSeconds = 900L,
                    mode = "STANDARD", status = "COMPLETED", earnedXP = 40, sessionTreeId = "tree_default"
                )
            ),
            forestProgress = com.example.data.local.entity.ForestProgressEntity(
                id = 1, totalXP = 40, totalFocusMinutes = 15L, treeCount = 1, forestLevel = 1, currentGrowth = 40
            ),
            updatedAt = 12000L
        )
        coordinator.onAuthUserChanged(userB)
        assertEquals(1, local.snapshot.sessions.size)
        assertEquals("Bob", local.snapshot.displayName)
        assertEquals("cartoon:zen_monk:mint", local.snapshot.avatarTreeId)
        assertFalse(local.snapshot.studyGoalNote.contains("NEET"))

        // 6. Simulate Uninstall + Reinstall on fresh store + User A sign in -> full cloud restore!
        local = InMemoryLocalStore()
        coordinator = com.example.data.sync.AccountSyncCoordinator(
            localStore = local,
            cloudBackend = cloud,
            isOnlineProvider = { true },
            nowProvider = { clock++ }
        )
        coordinator.onAuthUserChanged(userA)
        assertTrue(coordinator.syncStatus.value is com.example.data.sync.CloudSyncStatus.Synced)
        assertEquals(2, local.snapshot.sessions.size)
        assertEquals("Alice A", local.snapshot.displayName)
        assertEquals("cartoon:cool_shades:sunny_yellow", local.snapshot.avatarTreeId)
        assertEquals("NEET 2027 Physics", local.snapshot.studyGoalNote)
        assertTrue(local.snapshot.ownedTrees.contains("tree_sakura"))
    }

    @Test
    fun testGroupRoomSynchronizedTimerAcrossDevices() {
        val code = com.example.data.sync.GroupRoomTimerCalculator.generateRoomCode()
        assertEquals(6, code.length)
        assertTrue(code.all { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" })

        val startedAtServerMs = 1_000_000L
        val runningRoom = com.example.data.sync.GroupStudyRoomState(
            roomCode = code,
            roomName = "Shared Accounts Revision",
            hostUid = "host_1",
            durationMinutes = 25,
            status = com.example.data.sync.GroupRoomStatus.RUNNING,
            baseRemainingSeconds = 1500L,
            startedAtServerMs = startedAtServerMs
        )

        // Device A clock equals server time; Device B clock is +45s ahead of server time
        val deviceALocalNowMs = 1_120_000L // +120s elapsed -> 1380s remaining
        val deviceBLocalNowMs = 1_165_000L // +45s skew -> serverOffset = -45_000L -> same 1380s remaining
        val remA = com.example.data.sync.GroupRoomTimerCalculator.computeRemainingSeconds(
            room = runningRoom,
            localNowMs = deviceALocalNowMs,
            serverOffsetMs = 0L
        )
        val remB = com.example.data.sync.GroupRoomTimerCalculator.computeRemainingSeconds(
            room = runningRoom,
            localNowMs = deviceBLocalNowMs,
            serverOffsetMs = -45_000L
        )
        assertEquals(1380L, remA)
        assertEquals(remA, remB)

        // Paused state preserves exact frozen remaining seconds
        val pausedRoom = runningRoom.copy(
            status = com.example.data.sync.GroupRoomStatus.PAUSED,
            pausedRemainingSeconds = 1380L
        )
        assertEquals(1380L, com.example.data.sync.GroupRoomTimerCalculator.computeRemainingSeconds(pausedRoom, 5_000_000L))

        // Completed state always returns 0
        val completedRoom = runningRoom.copy(status = com.example.data.sync.GroupRoomStatus.COMPLETED)
        assertEquals(0L, com.example.data.sync.GroupRoomTimerCalculator.computeRemainingSeconds(completedRoom, 5_000_000L))
    }

    @Test
    fun testAdultContentFilterEngineStrictBlockingAndEducationalException() {
        // Explicit domains and porn search queries must always be blocked
        assertTrue(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("https://pornhub.com"))
        assertTrue(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("xvideos.com search"))
        assertTrue(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("hardcore sex video"))
        assertTrue(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("onlyfans leak"))

        // Clear biology / NCERT educational queries must remain allowed
        assertFalse(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("human reproduction chapter ncert biology"))
        assertFalse(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("sex education class 12 biology"))
        assertFalse(com.example.domain.blocking.AdultContentFilterEngine.isAdultTextOrUrl("physics wallah electrostatics lecture"))
    }

    @Test
    fun testYouTubeStudyFilterAndShortsBlocking() {
        val studyConfig = com.example.domain.blocking.BlockerConfig(
            isFocusSessionActive = true,
            youtubeMode = com.example.domain.blocking.YouTubeBlockMode.STUDY_MODE,
            blockYouTubeShorts = true
        )

        // Shorts player view IDs are blocked immediately
        val shortsReason = com.example.domain.blocking.YouTubeStudyFilterEngine.evaluateYouTubeContent(
            config = studyConfig,
            viewIds = listOf("com.google.android.youtube:id/reel_player_page_container"),
            textNodes = listOf("Shorts")
        )
        assertEquals(com.example.domain.blocking.BlockReason.YOUTUBE_SHORTS, shortsReason)

        // Study lectures & whitelisted channels are allowed during active focus in Study Mode
        val lectureReason = com.example.domain.blocking.YouTubeStudyFilterEngine.evaluateYouTubeContent(
            config = studyConfig,
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            textNodes = listOf("Physics Wallah - Rotational Motion One Shot Lecture NCERT")
        )
        assertNull(lectureReason)

        // Distracting creators & gaming streams are blocked in Study Mode
        val distractingReason = com.example.domain.blocking.YouTubeStudyFilterEngine.evaluateYouTubeContent(
            config = studyConfig,
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            textNodes = listOf("CarryMinati New Roast Funny Moments")
        )
        assertEquals(com.example.domain.blocking.BlockReason.YOUTUBE_DISTRACTING_CHANNEL, distractingReason)

        // Full YouTube block overrides Study Mode during active focus
        val blockAllReason = com.example.domain.blocking.YouTubeStudyFilterEngine.evaluateYouTubeContent(
            config = studyConfig.copy(youtubeMode = com.example.domain.blocking.YouTubeBlockMode.BLOCK_ALL),
            viewIds = listOf("com.google.android.youtube:id/watch_player"),
            textNodes = listOf("Physics Wallah - Rotational Motion")
        )
        assertEquals(com.example.domain.blocking.BlockReason.APP_BLOCKED_FOCUS, blockAllReason)
    }

    @Test
    fun testAppBlockerDecisionEngineStrictLockAndDailyLimits() {
        val config = com.example.domain.blocking.BlockerConfig(
            isFocusSessionActive = true,
            isStrictMode = true,
            blockedAppPackages = setOf(com.example.domain.blocking.BlockerConfig.PKG_INSTAGRAM),
            exceededLimitPackages = setOf(com.example.domain.blocking.BlockerConfig.PKG_SNAPCHAT),
            adultContentBlockerEnabled = true
        )

        // Blocked app during focus -> blocked
        assertEquals(
            com.example.domain.blocking.BlockReason.APP_BLOCKED_FOCUS,
            com.example.domain.blocking.AppBlockerDecisionEngine.evaluateForegroundEvent(
                config = config,
                packageName = com.example.domain.blocking.BlockerConfig.PKG_INSTAGRAM,
                viewIds = emptyList(),
                textNodes = emptyList()
            )
        )

        // Daily limit exceeded even outside focus -> blocked
        assertEquals(
            com.example.domain.blocking.BlockReason.APP_DAILY_LIMIT_EXCEEDED,
            com.example.domain.blocking.AppBlockerDecisionEngine.evaluateForegroundEvent(
                config = config.copy(isFocusSessionActive = false),
                packageName = com.example.domain.blocking.BlockerConfig.PKG_SNAPCHAT,
                viewIds = emptyList(),
                textNodes = emptyList()
            )
        )

        // Strict Focus mode protects Device Admin & Uninstall attempts
        assertEquals(
            com.example.domain.blocking.BlockReason.DEVICE_ADMIN_PROTECTED,
            com.example.domain.blocking.AppBlockerDecisionEngine.evaluateForegroundEvent(
                config = config,
                packageName = com.example.domain.blocking.BlockerConfig.PKG_SETTINGS,
                viewIds = emptyList(),
                textNodes = listOf("FoXus Focus Lock", "Deactivate this device admin app?")
            )
        )

        // 24/7 Adult shield blocks explicit content on Chrome even when focus is inactive
        assertEquals(
            com.example.domain.blocking.BlockReason.ADULT_CONTENT,
            com.example.domain.blocking.AppBlockerDecisionEngine.evaluateForegroundEvent(
                config = config.copy(isFocusSessionActive = false),
                packageName = "com.android.chrome",
                viewIds = emptyList(),
                textNodes = listOf("xnxx.com")
            )
        )
    }

    @Test
    fun testOwnerAdminPolicyAndUpiPaymentHelper() {
        assertTrue(com.example.domain.admin.OwnerAdminPolicy.isVerifiedOwnerEmail("LakshayKumar734@gmail.com"))
        assertFalse(com.example.domain.admin.OwnerAdminPolicy.isVerifiedOwnerEmail("random.student@gmail.com"))

        // Strict RBAC dual-account check: Admin vs Normal User
        assertTrue(com.example.domain.admin.OwnerAdminPolicy.canAccessAdminConsole("LakshayKumar734@gmail.com", hasServerAdminRole = false))
        assertTrue(com.example.domain.admin.OwnerAdminPolicy.canAccessAdminConsole("staff@foxus.app", hasServerAdminRole = true))
        assertFalse(com.example.domain.admin.OwnerAdminPolicy.canAccessAdminConsole("normal.student@gmail.com", hasServerAdminRole = false))
        assertFalse(com.example.domain.admin.OwnerAdminPolicy.canAccessAdminConsole(null, hasServerAdminRole = false))

        val personalUpiUri = com.example.domain.admin.UpiPaymentHelper.buildUpiPaymentUri(
            payeeVpa = "Sunita0101@mufin",
            payeeName = "Lakshay Kumar",
            amountInr = 299,
            planLabel = "Yearly",
            transactionRef = "FX20261208"
        )
        assertTrue(personalUpiUri.startsWith("upi://pay?pa=Sunita0101@mufin"))
        assertTrue(personalUpiUri.contains("pn=Lakshay%20Kumar"))
        assertTrue(personalUpiUri.contains("am=299.00"))
        assertTrue(personalUpiUri.contains("cu=INR"))
        assertFalse(personalUpiUri.contains("tr="))

        val merchantUpiUri = com.example.domain.admin.UpiPaymentHelper.buildUpiPaymentUri(
            payeeVpa = "merchant@upi",
            payeeName = "Lakshay Kumar",
            amountInr = 99,
            planLabel = "Monthly",
            transactionRef = "FX20261208",
            merchantCode = "5817"
        )
        assertTrue(merchantUpiUri.contains("mc=5817"))
        assertTrue(merchantUpiUri.contains("tr=FX20261208"))
        assertTrue(merchantUpiUri.contains("am=99.00"))

        val successRes = com.example.domain.admin.UpiPaymentHelper.parseUpiResponse("txnId=UPI123&Status=SUCCESS&txnRef=FX20261208")
        assertTrue(successRes.isSuccess)
        assertEquals("FX20261208", successRes.transactionRef)

        val cancelledRes = com.example.domain.admin.UpiPaymentHelper.parseUpiResponse("Status=FAILURE")
        assertFalse(cancelledRes.isSuccess)

        val rules = com.example.domain.admin.OwnerAdminPolicy.buildFirestoreSecurityRules(
            currentEmail = "owner@gmail.com",
            currentUid = "uid_owner_1"
        )
        assertTrue(rules.contains("owner@gmail.com"))
        assertTrue(rules.contains("uid_owner_1"))
        // Legacy client PIN bypass disabled & strict server collections enforced
        assertFalse(rules.contains("hasValidAdminPinGrant"))
        assertTrue(rules.contains("match /admins/{uid}"))
        assertTrue(rules.contains("match /entitlements/{uid}"))
        assertTrue(rules.contains("match /admin_audit_logs/{logId}"))
        assertTrue(rules.contains("hasAny(['proUnlocked', 'proRevokedByAdmin', 'proGrantedBy', 'proPlanLabel', 'proUpdatedAt', 'role'])"))
        assertTrue(rules.contains("request.resource.data.status == \"PENDING\""))
        assertTrue(rules.contains("app_config"))
        assertTrue(rules.contains("match /mail/{docId}"))
        assertTrue(com.example.domain.admin.OwnerAdminPolicy.GOOGLE_APPS_SCRIPT_EMAIL_TEMPLATE.contains("MailApp.sendEmail"))

        val normDrive = com.example.domain.admin.OtaUpdateUrlHelper.normalizeFreeHostUrl("https://drive.google.com/file/d/1aBcDeFgHiJ/view?usp=sharing")
        assertEquals("https://drive.usercontent.google.com/download?id=1aBcDeFgHiJ&export=download&confirm=t", normDrive)
        assertTrue(com.example.domain.admin.OtaUpdateUrlHelper.isDirectDownloadableApk(normDrive))

        val githubApk = "https://github.com/lakshay/foxus/releases/download/v1.0.15/FoXus-Latest-Release.apk"
        assertTrue(com.example.domain.admin.OtaUpdateUrlHelper.isDirectDownloadableApk(githubApk))
        assertEquals(
            "https://github.com/lakshay/repo/raw/main/FoXus.apk",
            com.example.domain.admin.OtaUpdateUrlHelper.normalizeFreeHostUrl("https://github.com/lakshay/repo/blob/main/FoXus.apk")
        )
    }

    @Test
    fun testMufinPayNotificationAutoVerifyParser() {
        assertTrue(com.example.notifications.OwnerUpiNotificationListener.isSupportedPaymentPackage("com.mufinpay.app"))
        assertTrue(com.example.notifications.OwnerUpiNotificationListener.isSupportedPaymentPackage("com.hindon.mufinpay"))
        assertFalse(com.example.notifications.OwnerUpiNotificationListener.isSupportedPaymentPackage("com.aistudio.focusforest.urlfep"))

        val mufinCredit = com.example.notifications.OwnerUpiNotificationListener.parseCreditNotification(
            packageName = "com.mufinpay.app",
            title = "MufinPay Money Received",
            text = "₹299.00 received in your MufinPay wallet. UTR: 432198765432"
        )
        assertNotNull(mufinCredit)
        assertEquals(299, mufinCredit?.amountInr)
        assertEquals("432198765432", mufinCredit?.utrNumber)

        val labeledRefCredit = com.example.notifications.OwnerUpiNotificationListener.parseCreditNotification(
            packageName = "com.hindon.mufinpay.superapp",
            title = "UPI Credit",
            text = "INR 99 credited to Sunita0101@mufin Ref: MFN99887766"
        )
        assertNotNull(labeledRefCredit)
        assertEquals(99, labeledRefCredit?.amountInr)
        assertEquals("MFN99887766", labeledRefCredit?.utrNumber)

        val outgoingPayment = com.example.notifications.OwnerUpiNotificationListener.parseCreditNotification(
            packageName = "com.mufinpay.app",
            title = "MufinPay Payment Sent",
            text = "Rs. 299 paid to Amazon via UPI"
        )
        assertNull(outgoingPayment)

        val safeP2pQr = com.example.domain.admin.UpiPaymentHelper.buildSafePersonalQrUri(
            payeeVpa = "Sunita0101@mufin",
            payeeName = "Lakshay Kumar"
        )
        assertEquals("upi://pay?pa=Sunita0101@mufin&pn=Lakshay%20Kumar&cu=INR", safeP2pQr)
        assertFalse(safeP2pQr.contains("am="))
        assertFalse(safeP2pQr.contains("tr="))

        assertEquals(
            "432198765432",
            com.example.domain.admin.UpiPaymentHelper.extractUtrFromText("Paid Rs.15.00 to Sunita0101@mufin via UPI. Ref No: 432198765432")
        )
    }

    @Test
    fun testScheduleAlarmTriggerAndDateMatching() {
        val calNow = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 9, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val todaySpecific = com.example.data.local.entity.FocusScheduleEntity(
            id = 11L,
            title = "Physics Night Drill",
            subjectTag = "Physics",
            startHour = 21,
            startMinute = 30,
            durationMinutes = 55,
            scheduledDateKey = "2026-12-09",
            mode = "PLACEMENT",
            timerProfile = "STANDARD",
            isEnabled = true
        )
        assertTrue(com.example.domain.planner.StudyPlannerEngine.scheduleAppliesToDate(todaySpecific, "2026-12-09"))
        assertFalse(com.example.domain.planner.StudyPlannerEngine.scheduleAppliesToDate(todaySpecific, "2026-12-10"))

        val triggerMs = com.example.notifications.ScheduleAlarmScheduler.computeNextTriggerMillis(
            todaySpecific,
            nowMs = calNow.timeInMillis
        )
        assertNotNull(triggerMs)
        val expectedCal = (calNow.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 21)
            set(java.util.Calendar.MINUTE, 30)
        }
        assertEquals(expectedCal.timeInMillis, triggerMs)

        val pastSpecific = todaySpecific.copy(startHour = 8, startMinute = 0)
        assertNull(
            com.example.notifications.ScheduleAlarmScheduler.computeNextTriggerMillis(
                pastSpecific,
                nowMs = calNow.timeInMillis
            )
        )

        val morningRange = com.example.notifications.ScheduleAlarmScheduler.formatTimeRange12h(
            startHour = 6,
            startMinute = 0,
            durationMinutes = 120
        )
        assertEquals("06:00 AM - 08:00 AM", morningRange)
        val countdown = com.example.notifications.ScheduleAlarmScheduler.formatStartsInCountdown(
            todaySpecific,
            nowMs = calNow.timeInMillis
        )
        assertEquals("Starts in 11h", countdown)

        val defaultBillingCfg = com.example.data.sync.OwnerBillingConfig()
        assertFalse(defaultBillingCfg.promoEnabled)
        assertEquals(0L, defaultBillingCfg.promoEndsAtEpochMs)
    }
}

package com.example.domain.tree

import com.example.domain.model.FocusSession
import com.example.domain.model.Tree
import kotlin.math.roundToInt

/**
 * Canonical 5-stage tree growth progression system shared across:
 * - Focus Session
 * - My Forest
 * - Tree Collection
 * - History
 * - Achievements
 */
enum class TreeGrowthStage(
    val stageNumber: Int,
    val displayName: String,
    val requiredMinutes: Int,
    val representativeProgress: Float,
    val botanicalSummary: String
) {
    SEED(
        stageNumber = 1,
        displayName = "Seed",
        requiredMinutes = 0,
        representativeProgress = 0.08f,
        botanicalSummary = "Dormant species seed resting in fertile soil, awaiting steady focus."
    ),
    SPROUT(
        stageNumber = 2,
        displayName = "Sprout",
        requiredMinutes = 10,
        representativeProgress = 0.24f,
        botanicalSummary = "First tender shoot and species cotyledons emerging into the light."
    ),
    YOUNG(
        stageNumber = 3,
        displayName = "Young",
        requiredMinutes = 30,
        representativeProgress = 0.48f,
        botanicalSummary = "Slender woody sapling forming asymmetric primary branches and early buds."
    ),
    GROWING(
        stageNumber = 4,
        displayName = "Growing",
        requiredMinutes = 65,
        representativeProgress = 0.72f,
        botanicalSummary = "Strengthening trunk with layered secondary boughs and opening foliage."
    ),
    MATURE(
        stageNumber = 5,
        displayName = "Mature",
        requiredMinutes = 110,
        representativeProgress = 1.0f,
        botanicalSummary = "Full iconic 2.5D canopy alive with luminous foliage and ambient particles."
    );

    companion object {
        val MAX_MINUTES_FOR_MATURITY: Int = MATURE.requiredMinutes

        fun fromStageNumber(level: Int): TreeGrowthStage {
            return when {
                level >= 5 -> MATURE
                level == 4 -> GROWING
                level == 3 -> YOUNG
                level == 2 -> SPROUT
                else -> SEED
            }
        }

        fun fromCompletedMinutes(minutes: Int): TreeGrowthStage {
            val safe = minutes.coerceAtLeast(0)
            return when {
                safe >= MATURE.requiredMinutes -> MATURE
                safe >= GROWING.requiredMinutes -> GROWING
                safe >= YOUNG.requiredMinutes -> YOUNG
                safe >= SPROUT.requiredMinutes -> SPROUT
                else -> SEED
            }
        }

        fun fromGrowthProgress(progress: Float): TreeGrowthStage {
            val p = progress.coerceIn(0f, 1f)
            return when {
                p >= 0.88f -> MATURE
                p >= 0.62f -> GROWING
                p >= 0.36f -> YOUNG
                p >= 0.14f -> SPROUT
                else -> SEED
            }
        }

        fun nextStageOrNull(stage: TreeGrowthStage): TreeGrowthStage? {
            return entries.getOrNull(stage.ordinal + 1)
        }
    }
}

/**
 * Computed, persistent growth status for a specific tree species.
 */
data class SpeciesGrowthProgress(
    val treeId: String,
    val stage: TreeGrowthStage = TreeGrowthStage.SEED,
    val completedMinutes: Int = 0,
    val completedSessionsCount: Int = 0,
    val overallProgress: Float = 0f,
    val stageProgress: Float = 0f,
    val nextStage: TreeGrowthStage? = TreeGrowthStage.SPROUT,
    val minutesToNextStage: Int = TreeGrowthStage.SPROUT.requiredMinutes
) {
    val isMature: Boolean get() = stage == TreeGrowthStage.MATURE
}

/**
 * Deterministic growth calculator backed strictly by genuine COMPLETED focus sessions.
 * Cancelled and interrupted sessions never grant tree growth, and duplicate session records
 * are filtered out so progress is strictly idempotent across restarts.
 */
object TreeGrowthProgressionEngine {

    /**
     * Extracts real focused minutes from a single session.
     * Returns 0 for any session whose status is not strictly COMPLETED.
     */
    fun calculateGenuineSessionMinutes(session: FocusSession): Int {
        if (!session.status.equals("COMPLETED", ignoreCase = true)) return 0
        return if (session.actualDurationSeconds > 0L) {
            (session.actualDurationSeconds / 60.0).roundToInt().coerceAtLeast(1)
        } else {
            session.plannedDurationMinutes.coerceAtLeast(1)
        }
    }

    /**
     * Deduplicates completed sessions using session ID (or startTime + canonical treeId for unsaved rows).
     */
    fun deduplicateCompletedSessions(sessions: List<FocusSession>): List<FocusSession> {
        val seenKeys = HashSet<String>()
        val unique = ArrayList<FocusSession>(sessions.size)
        for (session in sessions) {
            if (!session.status.equals("COMPLETED", ignoreCase = true)) continue
            val canonicalTree = TreeCatalog.findBySpeciesOrId(session.sessionTreeId).id
            val key = if (session.id > 0L) {
                "id:${session.id}"
            } else {
                "sig:${session.startTime}:$canonicalTree"
            }
            if (seenKeys.add(key)) {
                unique.add(session)
            }
        }
        return unique
    }

    /**
     * Builds the authoritative growth progress for [treeId] using real persisted sessions and trees.
     */
    fun calculateSpeciesProgress(
        treeId: String,
        sessions: List<FocusSession>,
        trees: List<Tree> = emptyList(),
        persistedSnapshotMinutes: Int = 0
    ): SpeciesGrowthProgress {
        val normalizedId = TreeCatalog.findBySpeciesOrId(treeId).id
        val completedSessions = deduplicateCompletedSessions(sessions)
        val matchingSessions = completedSessions.filter {
            TreeCatalog.findBySpeciesOrId(it.sessionTreeId).id == normalizedId
        }

        val accountedSessionIds = HashSet<Long>(matchingSessions.size)
        var minutesFromSessions = 0
        var count = 0
        for (session in matchingSessions) {
            if (session.id > 0L) accountedSessionIds.add(session.id)
            minutesFromSessions += calculateGenuineSessionMinutes(session)
            count += 1
        }

        // Preserve legacy completed Tree rows that predate FocusSession linking without duplicating
        var legacyMinutes = 0
        var legacyCount = 0
        for (tree in trees) {
            if (!tree.completionStatus.equals("COMPLETED", ignoreCase = true)) continue
            val treeCanonicalId = TreeCatalog.findBySpeciesOrId(tree.species.ifBlank { tree.treeId }).id
            if (treeCanonicalId != normalizedId) continue
            if (tree.createdFromSessionId > 0L && accountedSessionIds.contains(tree.createdFromSessionId)) {
                continue
            }
            if (tree.createdFromSessionId > 0L) {
                accountedSessionIds.add(tree.createdFromSessionId)
            }
            legacyMinutes += tree.sessionDurationMinutes.coerceAtLeast(1)
            legacyCount += 1
        }

        val totalMinutes = maxOf(minutesFromSessions + legacyMinutes, persistedSnapshotMinutes.coerceAtLeast(0))
        val totalSessions = maxOf(count + legacyCount, if (totalMinutes > 0 && count + legacyCount == 0) 1 else 0)
        return buildFromTotals(
            treeId = normalizedId,
            completedMinutes = totalMinutes,
            completedSessionsCount = totalSessions
        )
    }

    /**
     * Computes progress for every species in [TreeCatalog.ALL_TREES].
     */
    fun calculateAllSpeciesProgress(
        sessions: List<FocusSession>,
        trees: List<Tree> = emptyList(),
        snapshotMap: Map<String, Pair<Int, Int>> = emptyMap()
    ): Map<String, SpeciesGrowthProgress> {
        val result = LinkedHashMap<String, SpeciesGrowthProgress>(TreeCatalog.ALL_TREES.size)
        for (item in TreeCatalog.ALL_TREES) {
            val snapMins = snapshotMap[item.id]?.first ?: 0
            val progress = calculateSpeciesProgress(
                treeId = item.id,
                sessions = sessions,
                trees = trees,
                persistedSnapshotMinutes = snapMins
            )
            result[item.id] = progress
        }
        return result
    }

    fun buildFromTotals(
        treeId: String,
        completedMinutes: Int,
        completedSessionsCount: Int
    ): SpeciesGrowthProgress {
        val safeMinutes = completedMinutes.coerceAtLeast(0)
        val stage = TreeGrowthStage.fromCompletedMinutes(safeMinutes)
        val nextStage = TreeGrowthStage.nextStageOrNull(stage)
        val stageProgress = if (nextStage == null) {
            1f
        } else {
            val span = (nextStage.requiredMinutes - stage.requiredMinutes).coerceAtLeast(1)
            ((safeMinutes - stage.requiredMinutes).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        val overallProgress = (safeMinutes.toFloat() / TreeGrowthStage.MAX_MINUTES_FOR_MATURITY.toFloat()).coerceIn(0f, 1f)
        val minutesToNext = if (nextStage == null) 0 else (nextStage.requiredMinutes - safeMinutes).coerceAtLeast(0)

        return SpeciesGrowthProgress(
            treeId = treeId,
            stage = stage,
            completedMinutes = safeMinutes,
            completedSessionsCount = completedSessionsCount,
            overallProgress = overallProgress,
            stageProgress = stageProgress,
            nextStage = nextStage,
            minutesToNextStage = minutesToNext
        )
    }

    /**
     * Compact DataStore serialization format: "treeId=minutes:sessions|..."
     */
    fun encodeSnapshot(progressMap: Map<String, SpeciesGrowthProgress>): String {
        return progressMap.values
            .filter { it.completedMinutes > 0 || it.completedSessionsCount > 0 }
            .joinToString("|") { "${it.treeId}=${it.completedMinutes}:${it.completedSessionsCount}" }
    }

    fun decodeSnapshot(raw: String?): Map<String, Pair<Int, Int>> {
        if (raw.isNullOrBlank()) return emptyMap()
        val parsed = LinkedHashMap<String, Pair<Int, Int>>()
        for (entry in raw.split("|")) {
            val eqIdx = entry.indexOf('=')
            if (eqIdx <= 0) continue
            val treeId = entry.substring(0, eqIdx).trim()
            val counts = entry.substring(eqIdx + 1).split(":")
            val mins = counts.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val sess = counts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            if (treeId.isNotBlank()) {
                parsed[treeId] = mins to sess
            }
        }
        return parsed
    }
}

package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "focus_forest_prefs")

class DataStoreManager(private val context: Context) {

    companion object {
        val KEY_DEFAULT_DURATION = intPreferencesKey("default_duration_min")
        val KEY_PLACEMENT_DEFAULT = booleanPreferencesKey("placement_default")
        val KEY_MOVEMENT_SENSITIVITY = stringPreferencesKey("movement_sensitivity") // LOW, MEDIUM, HIGH
        val KEY_AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val KEY_VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val KEY_WARNING_SOUND_ENABLED = booleanPreferencesKey("warning_sound_enabled")
        val KEY_COMPLETION_SOUND_ENABLED = booleanPreferencesKey("completion_sound_enabled")
        val KEY_AMBIENT_SOUND_ENABLED = booleanPreferencesKey("ambient_sound_enabled")
        val KEY_DAY_NIGHT_MODE = stringPreferencesKey("day_night_mode") // SYSTEM, DAY, NIGHT
        val KEY_TREE_STYLE = stringPreferencesKey("tree_style") // PINE, OAK, CEDAR
        val KEY_REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_ONBOARDING_VERSION = intPreferencesKey("onboarding_version")
        const val CURRENT_ONBOARDING_VERSION = 2
        val KEY_CINEMATIC_INTRO_SEEN = booleanPreferencesKey("cinematic_intro_seen")
        val KEY_STRICT_LOCK_ENABLED = booleanPreferencesKey("strict_lock_enabled")
        val KEY_DND_DURING_FOCUS_ENABLED = booleanPreferencesKey("dnd_during_focus_enabled")
        val KEY_KEEP_SCREEN_AWAKE_ENABLED = booleanPreferencesKey("keep_screen_awake_enabled")
        val KEY_DEBUG_DIAGNOSTICS_ENABLED = booleanPreferencesKey("debug_diagnostics_enabled")
        val KEY_OWNED_TREES = androidx.datastore.preferences.core.stringSetPreferencesKey("owned_trees")
        val KEY_ACTIVE_TREE_ID = stringPreferencesKey("active_tree_id")
        val KEY_SPECIES_GROWTH_SNAPSHOT = stringPreferencesKey("species_growth_snapshot")
        val KEY_ACTIVE_SESSION_RECOVERY = stringPreferencesKey("active_session_recovery")
        val KEY_AUTH_UID = stringPreferencesKey("auth_uid")
        val KEY_AUTH_EMAIL = stringPreferencesKey("auth_email")
        val KEY_AUTH_DISPLAY_NAME = stringPreferencesKey("auth_display_name")
        val KEY_AUTH_PROVIDER = stringPreferencesKey("auth_provider")
        val KEY_AUTH_IS_ANONYMOUS = booleanPreferencesKey("auth_is_anonymous")
        val KEY_AUTH_PHOTO_URL = stringPreferencesKey("auth_photo_url")
        val KEY_SAVED_ACCOUNTS = stringPreferencesKey("saved_accounts_map")
        val KEY_PROFILE_DISPLAY_NAME = stringPreferencesKey("profile_display_name")
        val KEY_PROFILE_STUDY_GOAL_NOTE = stringPreferencesKey("profile_study_goal_note")
        val KEY_PROFILE_AVATAR_TREE_ID = stringPreferencesKey("profile_avatar_tree_id")
        val KEY_DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val KEY_LAST_SYNC_OWNER_UID = stringPreferencesKey("last_sync_owner_uid")
        val KEY_LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
        val KEY_PENDING_CLOUD_SYNC_COUNT = intPreferencesKey("pending_cloud_sync_count")
    }

    val rawPreferencesFlow: Flow<Preferences> = context.dataStore.data

    val savedAuthUid: Flow<String?> = context.dataStore.data.map { it[KEY_AUTH_UID] }.distinctUntilChanged()
    val savedAuthEmail: Flow<String?> = context.dataStore.data.map { it[KEY_AUTH_EMAIL] }.distinctUntilChanged()
    val savedAuthDisplayName: Flow<String?> = context.dataStore.data.map { it[KEY_AUTH_DISPLAY_NAME] }.distinctUntilChanged()
    val savedAuthProvider: Flow<String?> = context.dataStore.data.map { it[KEY_AUTH_PROVIDER] }.distinctUntilChanged()
    val savedAuthIsAnonymous: Flow<Boolean> = context.dataStore.data.map { it[KEY_AUTH_IS_ANONYMOUS] ?: false }.distinctUntilChanged()
    val savedAuthPhotoUrl: Flow<String?> = context.dataStore.data.map { it[KEY_AUTH_PHOTO_URL] }.distinctUntilChanged()
    val savedAccountsMap: Flow<String?> = context.dataStore.data.map { it[KEY_SAVED_ACCOUNTS] }.distinctUntilChanged()
    val profileDisplayName: Flow<String> = context.dataStore.data.map { it[KEY_PROFILE_DISPLAY_NAME] ?: "" }.distinctUntilChanged()
    val profileStudyGoalNote: Flow<String> = context.dataStore.data.map { it[KEY_PROFILE_STUDY_GOAL_NOTE] ?: "" }.distinctUntilChanged()
    val profileAvatarTreeId: Flow<String> = context.dataStore.data.map { it[KEY_PROFILE_AVATAR_TREE_ID] ?: "" }.distinctUntilChanged()
    val dailyGoalMinutes: Flow<Int> = context.dataStore.data.map { (it[KEY_DAILY_GOAL_MINUTES] ?: 120).coerceIn(15, 720) }.distinctUntilChanged()
    val lastSyncOwnerUid: Flow<String?> = context.dataStore.data.map { it[KEY_LAST_SYNC_OWNER_UID] }.distinctUntilChanged()
    val lastCloudSyncAt: Flow<Long> = context.dataStore.data.map { it[KEY_LAST_CLOUD_SYNC_AT] ?: 0L }.distinctUntilChanged()
    val pendingCloudSyncCount: Flow<Int> = context.dataStore.data.map { (it[KEY_PENDING_CLOUD_SYNC_COUNT] ?: 0).coerceAtLeast(0) }.distinctUntilChanged()

    val defaultDurationMinutes: Flow<Int> = context.dataStore.data.map { it[KEY_DEFAULT_DURATION] ?: 25 }.distinctUntilChanged()
    val placementDefaultEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_PLACEMENT_DEFAULT] ?: true }.distinctUntilChanged()
    val movementSensitivity: Flow<String> = context.dataStore.data.map { it[KEY_MOVEMENT_SENSITIVITY] ?: "MEDIUM" }.distinctUntilChanged()
    val autoResume: Flow<Boolean> = context.dataStore.data.map { it[KEY_AUTO_RESUME] ?: true }.distinctUntilChanged()
    val vibrationEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_VIBRATION_ENABLED] ?: true }.distinctUntilChanged()
    val warningSoundEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_WARNING_SOUND_ENABLED] ?: true }.distinctUntilChanged()
    val completionSoundEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_COMPLETION_SOUND_ENABLED] ?: true }.distinctUntilChanged()
    val ambientSoundEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_AMBIENT_SOUND_ENABLED] ?: false }.distinctUntilChanged()
    val dayNightMode: Flow<String> = context.dataStore.data.map { it[KEY_DAY_NIGHT_MODE] ?: "SYSTEM" }.distinctUntilChanged()
    val treeStyle: Flow<String> = context.dataStore.data.map { it[KEY_TREE_STYLE] ?: "PINE" }.distinctUntilChanged()
    val reducedMotion: Flow<Boolean> = context.dataStore.data.map { it[KEY_REDUCED_MOTION] ?: false }.distinctUntilChanged()
    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map {
        (it[KEY_ONBOARDING_COMPLETED] ?: false) && ((it[KEY_ONBOARDING_VERSION] ?: 0) >= CURRENT_ONBOARDING_VERSION)
    }.distinctUntilChanged()
    val cinematicIntroSeen: Flow<Boolean> = context.dataStore.data.map { it[KEY_CINEMATIC_INTRO_SEEN] ?: false }.distinctUntilChanged()
    val strictLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_STRICT_LOCK_ENABLED] ?: false }.distinctUntilChanged()
    val dndDuringFocusEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_DND_DURING_FOCUS_ENABLED] ?: false }.distinctUntilChanged()
    val keepScreenAwakeEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_KEEP_SCREEN_AWAKE_ENABLED] ?: true }.distinctUntilChanged()
    val debugDiagnosticsEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_DEBUG_DIAGNOSTICS_ENABLED] ?: false }.distinctUntilChanged()
    val ownedTrees: Flow<Set<String>> = context.dataStore.data.map { it[KEY_OWNED_TREES] ?: setOf("tree_default") }.distinctUntilChanged()
    val activeTreeId: Flow<String> = context.dataStore.data.map { it[KEY_ACTIVE_TREE_ID] ?: "tree_default" }.distinctUntilChanged()
    val speciesGrowthSnapshot: Flow<String?> = context.dataStore.data.map { it[KEY_SPECIES_GROWTH_SNAPSHOT] }.distinctUntilChanged()
    val activeSessionRecovery: Flow<String?> = context.dataStore.data.map { it[KEY_ACTIVE_SESSION_RECOVERY] }.distinctUntilChanged()

    suspend fun setDefaultDuration(minutes: Int) {
        context.dataStore.edit { it[KEY_DEFAULT_DURATION] = minutes }
    }

    suspend fun setPlacementDefault(enabled: Boolean) {
        context.dataStore.edit { it[KEY_PLACEMENT_DEFAULT] = enabled }
    }

    suspend fun setMovementSensitivity(sensitivity: String) {
        context.dataStore.edit { it[KEY_MOVEMENT_SENSITIVITY] = sensitivity }
    }

    suspend fun setAutoResume(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_RESUME] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_VIBRATION_ENABLED] = enabled }
    }

    suspend fun setWarningSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_WARNING_SOUND_ENABLED] = enabled }
    }

    suspend fun setCompletionSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_COMPLETION_SOUND_ENABLED] = enabled }
    }

    suspend fun setAmbientSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AMBIENT_SOUND_ENABLED] = enabled }
    }

    suspend fun setDayNightMode(mode: String) {
        context.dataStore.edit { it[KEY_DAY_NIGHT_MODE] = mode }
    }

    suspend fun setTreeStyle(style: String) {
        context.dataStore.edit { it[KEY_TREE_STYLE] = style }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { it[KEY_REDUCED_MOTION] = enabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit {
            it[KEY_ONBOARDING_COMPLETED] = completed
            it[KEY_ONBOARDING_VERSION] = if (completed) CURRENT_ONBOARDING_VERSION else 0
        }
    }

    suspend fun setCinematicIntroSeen(seen: Boolean) {
        context.dataStore.edit { it[KEY_CINEMATIC_INTRO_SEEN] = seen }
    }

    suspend fun setStrictLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_STRICT_LOCK_ENABLED] = enabled }
    }

    suspend fun setDndDuringFocusEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DND_DURING_FOCUS_ENABLED] = enabled }
    }

    suspend fun setKeepScreenAwakeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_KEEP_SCREEN_AWAKE_ENABLED] = enabled }
    }

    suspend fun setDebugDiagnosticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DEBUG_DIAGNOSTICS_ENABLED] = enabled }
    }

    suspend fun addOwnedTree(treeId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_OWNED_TREES] ?: setOf("tree_default")
            prefs[KEY_OWNED_TREES] = current + treeId
        }
    }

    suspend fun setActiveTreeId(treeId: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_TREE_ID] = treeId
        }
    }

    suspend fun saveSpeciesGrowthSnapshot(snapshot: String) {
        context.dataStore.edit { prefs ->
            if (prefs[KEY_SPECIES_GROWTH_SNAPSHOT] != snapshot) {
                prefs[KEY_SPECIES_GROWTH_SNAPSHOT] = snapshot
            }
        }
    }

    suspend fun clearSpeciesGrowthSnapshot() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_SPECIES_GROWTH_SNAPSHOT)
        }
    }

    suspend fun saveActiveSessionRecovery(serialized: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ACTIVE_SESSION_RECOVERY] = serialized
        }
    }

    suspend fun clearActiveSessionRecovery() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_ACTIVE_SESSION_RECOVERY)
        }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        context.dataStore.edit { it[KEY_DAILY_GOAL_MINUTES] = minutes.coerceIn(15, 720) }
    }

    suspend fun saveProfileDetails(
        displayName: String,
        studyGoalNote: String,
        avatarTreeId: String
    ) {
        context.dataStore.edit { prefs ->
            val cleanName = displayName.trim()
            val cleanNote = studyGoalNote.trim()
            val cleanTree = avatarTreeId.trim()
            if (cleanName.isNotEmpty()) prefs[KEY_PROFILE_DISPLAY_NAME] = cleanName else prefs.remove(KEY_PROFILE_DISPLAY_NAME)
            if (cleanNote.isNotEmpty()) prefs[KEY_PROFILE_STUDY_GOAL_NOTE] = cleanNote else prefs.remove(KEY_PROFILE_STUDY_GOAL_NOTE)
            if (cleanTree.isNotEmpty()) prefs[KEY_PROFILE_AVATAR_TREE_ID] = cleanTree else prefs.remove(KEY_PROFILE_AVATAR_TREE_ID)
        }
    }

    suspend fun saveAuthSession(
        uid: String,
        email: String?,
        displayName: String?,
        provider: String,
        isAnonymous: Boolean,
        photoUrl: String? = null
    ) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AUTH_UID] = uid
            if (email != null) prefs[KEY_AUTH_EMAIL] = email else prefs.remove(KEY_AUTH_EMAIL)
            if (displayName != null) prefs[KEY_AUTH_DISPLAY_NAME] = displayName else prefs.remove(KEY_AUTH_DISPLAY_NAME)
            prefs[KEY_AUTH_PROVIDER] = provider
            prefs[KEY_AUTH_IS_ANONYMOUS] = isAnonymous
            if (!photoUrl.isNullOrBlank()) prefs[KEY_AUTH_PHOTO_URL] = photoUrl else prefs.remove(KEY_AUTH_PHOTO_URL)
        }
    }

    suspend fun clearAuthSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_AUTH_UID)
            prefs.remove(KEY_AUTH_EMAIL)
            prefs.remove(KEY_AUTH_DISPLAY_NAME)
            prefs.remove(KEY_AUTH_PROVIDER)
            prefs.remove(KEY_AUTH_IS_ANONYMOUS)
            prefs.remove(KEY_AUTH_PHOTO_URL)
        }
    }

    suspend fun recordLocalAccount(email: String, passwordHash: String) {
        context.dataStore.edit { prefs ->
            val currentMap = prefs[KEY_SAVED_ACCOUNTS] ?: ""
            val pairs = currentMap.split(";").filter { it.isNotBlank() }.toMutableList()
            pairs.removeAll { it.startsWith("$email:") }
            pairs.add("$email:$passwordHash")
            prefs[KEY_SAVED_ACCOUNTS] = pairs.joinToString(";")
        }
    }

    suspend fun setLastSyncOwnerUid(ownerUid: String) {
        context.dataStore.edit { prefs ->
            if (ownerUid.isNotBlank()) prefs[KEY_LAST_SYNC_OWNER_UID] = ownerUid
            else prefs.remove(KEY_LAST_SYNC_OWNER_UID)
        }
    }

    suspend fun markCloudSyncPending(increment: Int = 1) {
        context.dataStore.edit { prefs ->
            val next = ((prefs[KEY_PENDING_CLOUD_SYNC_COUNT] ?: 0) + increment).coerceAtLeast(1)
            prefs[KEY_PENDING_CLOUD_SYNC_COUNT] = next
        }
    }

    suspend fun markCloudSyncCompleted(ownerUid: String, timestampMs: Long) {
        context.dataStore.edit { prefs ->
            if (ownerUid.isNotBlank()) prefs[KEY_LAST_SYNC_OWNER_UID] = ownerUid
            prefs[KEY_LAST_CLOUD_SYNC_AT] = timestampMs
            prefs[KEY_PENDING_CLOUD_SYNC_COUNT] = 0
        }
    }

    suspend fun setOwnedTreesAndActive(owned: Set<String>, activeTreeId: String) {
        context.dataStore.edit { prefs ->
            val safeOwned = (owned + "tree_default").toSet()
            prefs[KEY_OWNED_TREES] = safeOwned
            prefs[KEY_ACTIVE_TREE_ID] = if (activeTreeId in safeOwned) activeTreeId else "tree_default"
        }
    }

    /**
     * Clears user-private state on sign-out or account switch without wiping global app UX settings
     * (like theme, audio toggles, or onboarding completion).
     */
    suspend fun clearUserPrivatePreferences() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_AUTH_UID)
            prefs.remove(KEY_AUTH_EMAIL)
            prefs.remove(KEY_AUTH_DISPLAY_NAME)
            prefs.remove(KEY_AUTH_PROVIDER)
            prefs.remove(KEY_AUTH_IS_ANONYMOUS)
            prefs.remove(KEY_AUTH_PHOTO_URL)
            prefs.remove(KEY_SAVED_ACCOUNTS)
            prefs.remove(KEY_PROFILE_DISPLAY_NAME)
            prefs.remove(KEY_PROFILE_STUDY_GOAL_NOTE)
            prefs.remove(KEY_PROFILE_AVATAR_TREE_ID)
            prefs.remove(KEY_OWNED_TREES)
            prefs.remove(KEY_ACTIVE_TREE_ID)
            prefs.remove(KEY_DAILY_GOAL_MINUTES)
            prefs.remove(KEY_SPECIES_GROWTH_SNAPSHOT)
            prefs.remove(KEY_ACTIVE_SESSION_RECOVERY)
            prefs.remove(KEY_LAST_SYNC_OWNER_UID)
            prefs.remove(KEY_LAST_CLOUD_SYNC_AT)
            prefs.remove(KEY_PENDING_CLOUD_SYNC_COUNT)
        }
    }
}

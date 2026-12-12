package com.example.lock

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FocusLockState(
    val isStrictEnabledByUser: Boolean = false,
    val isDndEnabledByUser: Boolean = false,
    val keepScreenAwakeEnabled: Boolean = true,
    val isDndPermissionGranted: Boolean = false,
    val isDndCurrentlyActive: Boolean = false,
    val areNotificationsGranted: Boolean = true,
    val isCameraGranted: Boolean = false,
    val isDeviceOwner: Boolean = false,
    val isLockTaskPermitted: Boolean = false,
    val isLockActive: Boolean = false,
    val lockMode: Int = ActivityManager.LOCK_TASK_MODE_NONE,
    val statusMessage: String = "Standard Consumer Mode"
)

data class BlockingStatusSummary(
    val headline: String,
    val detail: String,
    val hasPermissionGap: Boolean,
    val activeShieldCount: Int
)

/**
 * FocusLockManager manages legitimate Android distraction-control capabilities:
 *
 * 1. Android Do Not Disturb (`NotificationManager.setInterruptionFilter(INTERRUPTION_FILTER_PRIORITY)`)
 *    when explicitly enabled by user AND `isNotificationPolicyAccessGranted == true`, always saving
 *    and restoring the prior interruption filter while preserving alarms & emergency calls.
 * 2. Android Lock Task / Screen Pinning (`Activity.startLockTask()` / `DevicePolicyManager`).
 * 3. Screen-awake flag (`FLAG_KEEP_SCREEN_ON`) & immersive transient system bars.
 * 4. Real OS permission inspection (`CAMERA`, `POST_NOTIFICATIONS`, DND Policy, Device Owner).
 */
class FocusLockManager(private val appContext: Context) {

    private val tag = "FocusLockManager"
    // Avoid synchronous Binder IPC queries during Application.onCreate(); refreshed asynchronously/onResume
    private val _lockState = MutableStateFlow(FocusLockState())
    val lockState: StateFlow<FocusLockState> = _lockState.asStateFlow()

    private var didEngageDnd = false
    private var previousInterruptionFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL

    fun refreshCapabilities() {
        val fresh = checkCapabilities(appContext)
        _lockState.value = fresh.copy(
            isStrictEnabledByUser = _lockState.value.isStrictEnabledByUser,
            isDndEnabledByUser = _lockState.value.isDndEnabledByUser,
            keepScreenAwakeEnabled = _lockState.value.keepScreenAwakeEnabled,
            isDndCurrentlyActive = didEngageDnd && fresh.isDndPermissionGranted,
            isLockActive = _lockState.value.isLockActive
        )
    }

    fun setStrictLockPreference(enabled: Boolean) {
        _lockState.value = _lockState.value.copy(isStrictEnabledByUser = enabled)
    }

    fun setDndPreference(enabled: Boolean) {
        _lockState.value = _lockState.value.copy(isDndEnabledByUser = enabled)
    }

    fun setKeepScreenAwakePreference(enabled: Boolean) {
        _lockState.value = _lockState.value.copy(keepScreenAwakeEnabled = enabled)
    }

    /**
     * Called when a focus session starts.
     * Engages enabled & OS-permitted restrictions cleanly without faking permissions or
     * interfering with emergency calls/alarms.
     */
    fun startFocusLock(activity: Activity, forceStrict: Boolean = false) {
        val currentPrefs = _lockState.value
        try {
            if (currentPrefs.keepScreenAwakeEnabled) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val insetsController = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } catch (e: Exception) {
            Log.w(tag, "Failed to configure window flags: ${e.message}")
        }

        // Engage Do Not Disturb (Priority mode — preserves alarms & emergency callers) only if permitted
        val dndActiveNow = engageDndIfEnabledAndPermitted(activity, currentPrefs.isDndEnabledByUser)

        val shouldAttemptLockTask = forceStrict || currentPrefs.isStrictEnabledByUser
        val capabilities = checkCapabilities(activity)

        if (!shouldAttemptLockTask) {
            _lockState.value = capabilities.copy(
                isStrictEnabledByUser = currentPrefs.isStrictEnabledByUser,
                isDndEnabledByUser = currentPrefs.isDndEnabledByUser,
                keepScreenAwakeEnabled = currentPrefs.keepScreenAwakeEnabled,
                isDndCurrentlyActive = dndActiveNow,
                isLockActive = true,
                statusMessage = if (dndActiveNow) {
                    "In-App Guard + Priority DND Active"
                } else {
                    "In-App Focus Guard Active"
                }
            )
            return
        }

        try {
            if (capabilities.isDeviceOwner) {
                val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                val adminComponent = ComponentName(activity, FocusDeviceAdminReceiver::class.java)
                dpm?.setLockTaskPackages(adminComponent, arrayOf(activity.packageName))
            }

            activity.startLockTask()
            val currentMode = getLockTaskMode(activity)
            val msg = when (currentMode) {
                ActivityManager.LOCK_TASK_MODE_LOCKED ->
                    if (dndActiveNow) "Strict Kiosk Lock + DND Active" else "Strict Kiosk Lock Active"
                ActivityManager.LOCK_TASK_MODE_PINNED ->
                    if (dndActiveNow) "Screen Pinning + DND Active" else "Screen Pinning Lock Active"
                else ->
                    if (dndActiveNow) "Lock Task Initiated + DND Active" else "Lock Task Initiated"
            }
            _lockState.value = capabilities.copy(
                isStrictEnabledByUser = currentPrefs.isStrictEnabledByUser,
                isDndEnabledByUser = currentPrefs.isDndEnabledByUser,
                keepScreenAwakeEnabled = currentPrefs.keepScreenAwakeEnabled,
                isDndCurrentlyActive = dndActiveNow,
                isLockActive = true,
                lockMode = currentMode,
                statusMessage = msg
            )
            Log.i(tag, "Focus Lock initiated mode=$currentMode dnd=$dndActiveNow")
        } catch (e: Exception) {
            Log.w(tag, "startLockTask unavailable: ${e.message}. Using In-App Guard.")
            _lockState.value = capabilities.copy(
                isStrictEnabledByUser = currentPrefs.isStrictEnabledByUser,
                isDndEnabledByUser = currentPrefs.isDndEnabledByUser,
                keepScreenAwakeEnabled = currentPrefs.keepScreenAwakeEnabled,
                isDndCurrentlyActive = dndActiveNow,
                isLockActive = true,
                lockMode = ActivityManager.LOCK_TASK_MODE_NONE,
                statusMessage = if (dndActiveNow) "In-App Guard + DND Active" else "In-App Focus Guard Active"
            )
        }
    }

    /**
     * Called when a focus session finishes or ends.
     * Reliably releases Lock Task, FLAG_KEEP_SCREEN_ON, and restores prior Do Not Disturb filter.
     */
    fun stopFocusLock(activity: Activity) {
        try {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } catch (e: Exception) {
            Log.w(tag, "Failed to clear KEEP_SCREEN_ON flag: ${e.message}")
        }

        restoreDndIfEngaged(activity)

        val currentMode = getLockTaskMode(activity)
        if (currentMode != ActivityManager.LOCK_TASK_MODE_NONE) {
            try {
                activity.stopLockTask()
                Log.i(tag, "stopLockTask executed successfully")
            } catch (e: Exception) {
                Log.w(tag, "Error releasing Lock Task: ${e.message}")
            }
        }

        val fresh = checkCapabilities(activity)
        _lockState.value = fresh.copy(
            isStrictEnabledByUser = _lockState.value.isStrictEnabledByUser,
            isDndEnabledByUser = _lockState.value.isDndEnabledByUser,
            keepScreenAwakeEnabled = _lockState.value.keepScreenAwakeEnabled,
            isDndCurrentlyActive = false,
            isLockActive = false,
            lockMode = ActivityManager.LOCK_TASK_MODE_NONE,
            statusMessage = "Unlocked"
        )
    }

    fun syncCurrentMode(activity: Activity) {
        val currentMode = getLockTaskMode(activity)
        val fresh = checkCapabilities(activity)
        _lockState.value = fresh.copy(
            isStrictEnabledByUser = _lockState.value.isStrictEnabledByUser,
            isDndEnabledByUser = _lockState.value.isDndEnabledByUser,
            keepScreenAwakeEnabled = _lockState.value.keepScreenAwakeEnabled,
            isDndCurrentlyActive = didEngageDnd && fresh.isDndPermissionGranted,
            isLockActive = _lockState.value.isLockActive,
            lockMode = currentMode
        )
    }

    fun isDeviceOwner(context: Context): Boolean {
        return checkCapabilities(context).isDeviceOwner
    }

    private fun engageDndIfEnabledAndPermitted(context: Context, enabled: Boolean): Boolean {
        if (!enabled) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (!nm.isNotificationPolicyAccessGranted) {
            didEngageDnd = false
            return false
        }
        return try {
            if (!didEngageDnd) {
                previousInterruptionFilter = nm.currentInterruptionFilter
            }
            // Use PRIORITY filter so emergency callers, priority contacts, and alarms are preserved.
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            didEngageDnd = true
            true
        } catch (se: SecurityException) {
            Log.w(tag, "DND policy access denied/revoked: ${se.message}")
            didEngageDnd = false
            false
        } catch (e: Exception) {
            Log.w(tag, "Could not engage DND: ${e.message}")
            false
        }
    }

    private fun restoreDndIfEngaged(context: Context) {
        if (!didEngageDnd) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        try {
            if (nm != null && nm.isNotificationPolicyAccessGranted) {
                nm.setInterruptionFilter(previousInterruptionFilter)
            }
        } catch (e: Exception) {
            Log.w(tag, "Failed to restore DND filter: ${e.message}")
        } finally {
            didEngageDnd = false
        }
    }

    private fun checkCapabilities(context: Context): FocusLockState {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val isOwner = try {
            dpm?.isDeviceOwnerApp(context.packageName) == true
        } catch (_: Exception) { false }

        val isPermitted = try {
            dpm?.isLockTaskPermitted(context.packageName) == true
        } catch (_: Exception) { false }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndGranted = try {
            nm?.isNotificationPolicyAccessGranted == true
        } catch (_: Exception) { false }

        val notificationsGranted = try {
            val baseEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                baseEnabled && ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                baseEnabled
            }
        } catch (_: Exception) { true }

        val cameraGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mode = am?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE

        val statusMsg = when {
            isOwner -> "Device Owner provisioned (Kiosk Lock supported)"
            isPermitted -> "Lock Task permitted by Device Policy"
            else -> "Standard Android (Screen Pinning, Priority DND & In-App Guard)"
        }

        return FocusLockState(
            isDndPermissionGranted = dndGranted,
            areNotificationsGranted = notificationsGranted,
            isCameraGranted = cameraGranted,
            isDeviceOwner = isOwner,
            isLockTaskPermitted = isPermitted || isOwner,
            lockMode = mode,
            statusMessage = statusMsg
        )
    }

    private fun getLockTaskMode(context: Context): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        return am?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
    }

    companion object {
        /**
         * Pure, unit-testable summary of real current blocking & protection readiness.
         * Never claims a restriction is active unless both user preference and Android OS capability agree.
         */
        fun summarizeBlockingStatus(
            lockState: FocusLockState,
            isSessionActive: Boolean,
            isPlacementDefault: Boolean
        ): BlockingStatusSummary {
            val dndReady = lockState.isDndEnabledByUser && lockState.isDndPermissionGranted
            val dndNeedsPerm = lockState.isDndEnabledByUser && !lockState.isDndPermissionGranted
            val notifGap = !lockState.areNotificationsGranted

            // In-App Guard is always part of an active FocusForest session
            var shields = 1
            if (dndReady) shields += 1
            if (lockState.isStrictEnabledByUser) shields += 1
            if (isPlacementDefault) shields += 1
            if (lockState.keepScreenAwakeEnabled) shields += 1

            return when {
                isSessionActive && lockState.isLockActive -> {
                    val activeParts = buildList {
                        add("In-App Lock")
                        if (lockState.isDndCurrentlyActive) add("Priority DND")
                        if (lockState.lockMode != ActivityManager.LOCK_TASK_MODE_NONE) add("Screen Pinning")
                        if (isPlacementDefault) add("Placement Guard")
                    }.joinToString(" • ")
                    BlockingStatusSummary(
                        headline = "Focus Shield Active",
                        detail = activeParts,
                        hasPermissionGap = dndNeedsPerm,
                        activeShieldCount = shields
                    )
                }
                dndNeedsPerm -> BlockingStatusSummary(
                    headline = "Permission Required for DND",
                    detail = "DND Silence is enabled, but Android Do Not Disturb Access has not been granted yet.",
                    hasPermissionGap = true,
                    activeShieldCount = shields
                )
                else -> {
                    val armedParts = buildList {
                        add("In-App Lock")
                        if (dndReady) add("Priority DND")
                        if (lockState.isStrictEnabledByUser) add("Screen Pinning")
                        if (isPlacementDefault) add("Placement Guard")
                    }.joinToString(" • ")
                    BlockingStatusSummary(
                        headline = if (shields >= 2) "Armed for Next Session" else "Basic In-App Guard",
                        detail = armedParts,
                        hasPermissionGap = notifGap,
                        activeShieldCount = shields
                    )
                }
            }
        }
    }
}

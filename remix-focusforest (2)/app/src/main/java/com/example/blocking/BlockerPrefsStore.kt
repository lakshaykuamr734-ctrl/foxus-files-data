package com.example.blocking

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.text.TextUtils
import com.example.domain.blocking.BlockerConfig
import com.example.domain.blocking.BrowserBlockMode
import com.example.domain.blocking.YouTubeBlockMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class InstalledAppItem(
    val packageName: String,
    val label: String
)

data class BlockingRuntimeSnapshot(
    val config: BlockerConfig = BlockerConfig(),
    val blockedAttemptsTotal: Int = 0,
    val adultBlockedTotal: Int = 0,
    val shortsBlockedTotal: Int = 0,
    val isUsageStatsGranted: Boolean = false,
    val isOverlayGranted: Boolean = false,
    val isAccessibilityGranted: Boolean = false,
    val isIgnoringBatteryOpt: Boolean = false
)

/**
 * Synchronous SharedPreferences mirror of Focus blocking rules so the Android AccessibilityService
 * and UsageStats watchdog evaluate blocked packages, Shorts/Reels, YouTube Study Mode, and the
 * Adult Content Shield with sub-millisecond latency.
 */
object BlockerPrefsStore {
    private const val PREFS_NAME = "foxus_blocker_prefs"

    private const val KEY_FOCUS_ACTIVE = "focus_active"
    private const val KEY_STRICT_MODE = "strict_mode"
    private const val KEY_BLOCKED_PKGS = "blocked_pkgs"
    private const val KEY_EXCEEDED_PKGS = "exceeded_pkgs"
    private const val KEY_BLOCK_YT_SHORTS = "block_yt_shorts"
    private const val KEY_BLOCK_IG_REELS = "block_ig_reels"
    private const val KEY_BLOCK_SNAP_SPOT = "block_snap_spot"
    private const val KEY_BLOCK_FB_REELS = "block_fb_reels"
    private const val KEY_YT_MODE = "yt_mode"
    private const val KEY_YT_STRICT_WHITELIST = "yt_strict_whitelist"
    private const val KEY_YT_ALLOWED_CHANNELS = "yt_allowed_channels"
    private const val KEY_YT_BLOCKED_CHANNELS = "yt_blocked_channels"
    private const val KEY_ADULT_BLOCKER = "adult_blocker_enabled"
    private const val KEY_BROWSER_MODE = "browser_mode"
    private const val KEY_TOTAL_BLOCKED_COUNT = "total_blocked_count"
    private const val KEY_ADULT_BLOCKED_COUNT = "adult_blocked_count"
    private const val KEY_SHORTS_BLOCKED_COUNT = "shorts_blocked_count"

    // Owner Pro / Billing configuration (synced from Firestore app_config/billing & Owner Admin Console)
    private const val KEY_OWNER_UPI_ID = "owner_upi_id"
    private const val KEY_OWNER_PAYEE_NAME = "owner_payee_name"
    private const val KEY_PRO_YEARLY_INR = "pro_yearly_inr"
    private const val KEY_PRO_MONTHLY_INR = "pro_monthly_inr"
    private const val KEY_IS_PRO_UNLOCKED = "is_pro_unlocked"
    private const val KEY_PRO_PLAN_LABEL = "pro_plan_label"
    private const val KEY_MOTIVATIONAL_NOTIFS_ENABLED = "motivational_notifs_enabled"
    private const val KEY_GH_REPO_SLUG = "owner_gh_repo_slug"
    private const val KEY_GH_TOKEN = "owner_gh_token"
    private const val KEY_LAST_NOTIFIED_UPDATE_KEY = "last_notified_update_key"

    private val _runtimeFlow = MutableStateFlow(BlockingRuntimeSnapshot())
    val runtimeFlow: StateFlow<BlockingRuntimeSnapshot> = _runtimeFlow.asStateFlow()

    fun refreshRuntime(context: Context): BlockingRuntimeSnapshot {
        val cfg = loadConfig(context)
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val snap = BlockingRuntimeSnapshot(
            config = cfg,
            blockedAttemptsTotal = p.getInt(KEY_TOTAL_BLOCKED_COUNT, 0),
            adultBlockedTotal = p.getInt(KEY_ADULT_BLOCKED_COUNT, 0),
            shortsBlockedTotal = p.getInt(KEY_SHORTS_BLOCKED_COUNT, 0),
            isUsageStatsGranted = hasUsageStatsPermission(context),
            isOverlayGranted = hasOverlayPermission(context),
            isAccessibilityGranted = hasAccessibilityPermission(context),
            isIgnoringBatteryOpt = isIgnoringBatteryOptimizations(context)
        )
        _runtimeFlow.value = snap
        return snap
    }

    fun loadConfig(context: Context): BlockerConfig {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ytMode = p.getString(KEY_YT_MODE, YouTubeBlockMode.STUDY_MODE.name)?.let {
            runCatching { YouTubeBlockMode.valueOf(it) }.getOrNull()
        } ?: YouTubeBlockMode.STUDY_MODE
        val browserMode = p.getString(KEY_BROWSER_MODE, BrowserBlockMode.SAFE_FILTER_ONLY.name)?.let {
            runCatching { BrowserBlockMode.valueOf(it) }.getOrNull()
        } ?: BrowserBlockMode.SAFE_FILTER_ONLY

        return BlockerConfig(
            isFocusSessionActive = p.getBoolean(KEY_FOCUS_ACTIVE, false),
            isStrictMode = p.getBoolean(KEY_STRICT_MODE, false),
            blockedAppPackages = p.getStringSet(KEY_BLOCKED_PKGS, BlockerConfig.DEFAULT_BLOCKED_APPS)
                ?: BlockerConfig.DEFAULT_BLOCKED_APPS,
            exceededLimitPackages = p.getStringSet(KEY_EXCEEDED_PKGS, emptySet()) ?: emptySet(),
            blockYouTubeShorts = p.getBoolean(KEY_BLOCK_YT_SHORTS, true),
            blockInstagramReels = p.getBoolean(KEY_BLOCK_IG_REELS, true),
            blockSnapchatSpotlight = p.getBoolean(KEY_BLOCK_SNAP_SPOT, true),
            blockFacebookReels = p.getBoolean(KEY_BLOCK_FB_REELS, true),
            youtubeMode = ytMode,
            strictWhitelistOnly = p.getBoolean(KEY_YT_STRICT_WHITELIST, false),
            allowedStudyChannels = p.getStringSet(KEY_YT_ALLOWED_CHANNELS, BlockerConfig.DEFAULT_STUDY_CHANNELS)
                ?: BlockerConfig.DEFAULT_STUDY_CHANNELS,
            blockedYouTubeChannels = p.getStringSet(KEY_YT_BLOCKED_CHANNELS, BlockerConfig.DEFAULT_DISTRACTING_CHANNELS)
                ?: BlockerConfig.DEFAULT_DISTRACTING_CHANNELS,
            adultContentBlockerEnabled = p.getBoolean(KEY_ADULT_BLOCKER, true),
            browserMode = browserMode
        )
    }

    fun updateFocusSessionState(context: Context, isActive: Boolean, isStrictMode: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_FOCUS_ACTIVE, isActive)
            .putBoolean(KEY_STRICT_MODE, isStrictMode)
            .apply()
        refreshRuntime(context)
    }

    fun updateConfig(context: Context, transform: (BlockerConfig) -> BlockerConfig) {
        val next = transform(loadConfig(context))
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_FOCUS_ACTIVE, next.isFocusSessionActive)
            .putBoolean(KEY_STRICT_MODE, next.isStrictMode)
            .putStringSet(KEY_BLOCKED_PKGS, next.blockedAppPackages.toSet())
            .putStringSet(KEY_EXCEEDED_PKGS, next.exceededLimitPackages.toSet())
            .putBoolean(KEY_BLOCK_YT_SHORTS, next.blockYouTubeShorts)
            .putBoolean(KEY_BLOCK_IG_REELS, next.blockInstagramReels)
            .putBoolean(KEY_BLOCK_SNAP_SPOT, next.blockSnapchatSpotlight)
            .putBoolean(KEY_BLOCK_FB_REELS, next.blockFacebookReels)
            .putString(KEY_YT_MODE, next.youtubeMode.name)
            .putBoolean(KEY_YT_STRICT_WHITELIST, next.strictWhitelistOnly)
            .putStringSet(KEY_YT_ALLOWED_CHANNELS, next.allowedStudyChannels.toSet())
            .putStringSet(KEY_YT_BLOCKED_CHANNELS, next.blockedYouTubeChannels.toSet())
            .putBoolean(KEY_ADULT_BLOCKER, next.adultContentBlockerEnabled)
            .putString(KEY_BROWSER_MODE, next.browserMode.name)
            .apply()
        refreshRuntime(context)
    }

    fun recordBlockedAttempt(context: Context, isAdult: Boolean, isShortsOrReels: Boolean) {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = p.edit()
            .putInt(KEY_TOTAL_BLOCKED_COUNT, p.getInt(KEY_TOTAL_BLOCKED_COUNT, 0) + 1)
        if (isAdult) {
            editor.putInt(KEY_ADULT_BLOCKED_COUNT, p.getInt(KEY_ADULT_BLOCKED_COUNT, 0) + 1)
        }
        if (isShortsOrReels) {
            editor.putInt(KEY_SHORTS_BLOCKED_COUNT, p.getInt(KEY_SHORTS_BLOCKED_COUNT, 0) + 1)
        }
        editor.apply()
        refreshRuntime(context)
    }

    fun saveOwnerPaymentConfig(
        context: Context,
        upiId: String,
        payeeName: String,
        yearlyInr: Int,
        monthlyInr: Int
    ) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_OWNER_UPI_ID, upiId.trim())
            .putString(KEY_OWNER_PAYEE_NAME, payeeName.trim().ifBlank { "Lakshay Kumar" })
            .putInt(KEY_PRO_YEARLY_INR, yearlyInr.coerceIn(1, 99999))
            .putInt(KEY_PRO_MONTHLY_INR, monthlyInr.coerceIn(1, 99999))
            .apply()
    }

    fun getOwnerUpiId(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OWNER_UPI_ID, com.example.domain.admin.OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID)
            .orEmpty()
            .ifBlank { com.example.domain.admin.OwnerAdminPolicy.DEFAULT_OWNER_UPI_ID }

    fun getOwnerPayeeName(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_OWNER_PAYEE_NAME, "Lakshay Kumar")
            .orEmpty()
            .ifBlank { "Lakshay Kumar" }

    fun getProYearlyInr(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_PRO_YEARLY_INR, 299)

    fun getProMonthlyInr(context: Context): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_PRO_MONTHLY_INR, 99)

    fun setProUnlocked(context: Context, unlocked: Boolean, planLabel: String = "") {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_IS_PRO_UNLOCKED, unlocked)
            .putString(KEY_PRO_PLAN_LABEL, planLabel)
            .apply()
    }

    fun isProUnlocked(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_IS_PRO_UNLOCKED, false)

    fun getProPlanLabel(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PRO_PLAN_LABEL, "")
            .orEmpty()

    fun isMotivationalNotificationsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_MOTIVATIONAL_NOTIFS_ENABLED, true)

    fun setMotivationalNotificationsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_MOTIVATIONAL_NOTIFS_ENABLED, enabled)
            .apply()
    }

    fun saveGitHubReleaseConfig(context: Context, repoSlug: String, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_GH_REPO_SLUG, repoSlug.trim())
            .putString(KEY_GH_TOKEN, token.trim())
            .apply()
    }

    fun getGitHubRepoSlug(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GH_REPO_SLUG, "")
            .orEmpty()

    fun getGitHubToken(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_GH_TOKEN, "")
            .orEmpty()

    fun getLastNotifiedAppUpdateKey(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_NOTIFIED_UPDATE_KEY, "")
            .orEmpty()

    fun setLastNotifiedAppUpdateKey(context: Context, updateKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_NOTIFIED_UPDATE_KEY, updateKey)
            .apply()
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return try {
            Settings.canDrawOverlays(context)
        } catch (_: Exception) {
            false
        }
    }

    fun hasAccessibilityPermission(context: Context): Boolean {
        return try {
            val expectedComponent = ComponentName(context, FoXusBlockerAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val componentName = ComponentName.unflattenFromString(splitter.next())
                if (componentName == expectedComponent) return true
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Exception) {
            true
        }
    }

    fun queryForegroundAppViaUsageStats(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 10_000L, now)
            stats?.maxByOrNull { it.lastTimeUsed }?.packageName
        } catch (_: Exception) {
            null
        }
    }

    fun getLaunchableInstalledApps(context: Context): List<InstalledAppItem> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            val priorityPkgs = setOf(
                BlockerConfig.PKG_YOUTUBE,
                BlockerConfig.PKG_INSTAGRAM,
                BlockerConfig.PKG_SNAPCHAT,
                BlockerConfig.PKG_FACEBOOK,
                BlockerConfig.PKG_REDDIT,
                BlockerConfig.PKG_TWITTER,
                BlockerConfig.PKG_TIKTOK,
                "com.android.chrome"
            )
            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == context.packageName) return@mapNotNull null
                    val label = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                    InstalledAppItem(packageName = pkg, label = label)
                }
                .distinctBy { it.packageName }
                .sortedWith(
                    compareByDescending<InstalledAppItem> { it.packageName in priorityPkgs }
                        .thenBy { it.label.lowercase() }
                )
        } catch (_: Exception) {
            emptyList()
        }
    }
}

package com.example.blocking

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.domain.blocking.AppBlockerDecisionEngine
import com.example.domain.blocking.BlockReason
import com.example.domain.blocking.BlockerConfig

/**
 * Genuine Android AccessibilityService powering real-time:
 * - Selected App Blocking during Focus or Daily Limit exceeded
 * - YouTube Shorts, IG Reels, Snapchat Spotlight & Facebook Reels blocking
 * - YouTube Study Mode (blocks non-study channels & entertainment while letting lectures play)
 * - Strict 24/7 Adult / Porn Content Blocker across mobile browsers (including Incognito)
 * - Strict Mode anti-uninstall protection on Android Settings / Package Installer
 */
class FoXusBlockerAccessibilityService : AccessibilityService() {

    private var lastContentCheckMs = 0L
    private var lastTriggerMs = 0L
    private var lastTriggerReason: BlockReason? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isBlank() || pkg == applicationContext.packageName) return
        if (pkg.contains("systemui", ignoreCase = true) || pkg.contains("inputmethod", ignoreCase = true)) return

        val isWindowChange = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val now = System.currentTimeMillis()
        if (!isWindowChange && (now - lastContentCheckMs) < 350L) {
            return
        }
        lastContentCheckMs = now

        val config = BlockerPrefsStore.loadConfig(this)
        val viewIds = ArrayList<String>(24)
        val textNodes = ArrayList<String>(24)

        val root = try {
            rootInActiveWindow
        } catch (_: Exception) {
            null
        }
        if (root != null) {
            collectNodeMetadata(root, viewIds, textNodes, maxDepth = 9)
        } else {
            event.text?.forEach { t ->
                val s = t?.toString()?.trim().orEmpty()
                if (s.isNotEmpty()) textNodes.add(s)
            }
        }

        val reason = AppBlockerDecisionEngine.evaluateForegroundEvent(
            config = config,
            packageName = pkg,
            viewIds = viewIds,
            textNodes = textNodes
        ) ?: return

        // Throttle duplicate shield launches within 1.2s for the same block reason
        if (reason == lastTriggerReason && (now - lastTriggerMs) < 1200L) {
            return
        }
        lastTriggerMs = now
        lastTriggerReason = reason

        val isShortsOrReels = reason == BlockReason.YOUTUBE_SHORTS ||
            reason == BlockReason.INSTAGRAM_REELS ||
            reason == BlockReason.SNAPCHAT_SPOTLIGHT ||
            reason == BlockReason.FACEBOOK_REELS

        BlockerPrefsStore.recordBlockedAttempt(
            context = this,
            isAdult = reason == BlockReason.ADULT_CONTENT,
            isShortsOrReels = isShortsOrReels
        )

        // Back out of the Shorts player / adult browser page / blocked screen immediately
        performGlobalAction(GLOBAL_ACTION_BACK)

        val shieldIntent = Intent(this, BlockingShieldActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(BlockingShieldActivity.EXTRA_BLOCKED_PACKAGE, pkg)
            putExtra(BlockingShieldActivity.EXTRA_BLOCK_REASON, reason.name)
        }
        runCatching { startActivity(shieldIntent) }
    }

    override fun onInterrupt() {
        // Required override
    }

    private fun collectNodeMetadata(
        node: AccessibilityNodeInfo,
        viewIds: MutableList<String>,
        texts: MutableList<String>,
        maxDepth: Int,
        depth: Int = 0
    ) {
        if (depth > maxDepth || (viewIds.size >= 40 && texts.size >= 40)) return
        val resId = node.viewIdResourceName
        if (!resId.isNullOrBlank() && viewIds.size < 40) {
            viewIds.add(resId)
        }
        val text = node.text?.toString()?.trim()
        if (!text.isNullOrBlank() && texts.size < 40) {
            texts.add(text)
        }
        val desc = node.contentDescription?.toString()?.trim()
        if (!desc.isNullOrBlank() && desc != text && texts.size < 40) {
            texts.add(desc)
        }
        val count = node.childCount
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            collectNodeMetadata(child, viewIds, texts, maxDepth, depth + 1)
        }
    }
}

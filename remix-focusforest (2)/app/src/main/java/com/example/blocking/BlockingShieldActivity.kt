package com.example.blocking

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.MainActivity
import com.example.domain.blocking.BlockReason
import com.example.domain.blocking.BlockerConfig
import com.example.domain.profile.CartoonAvatarCatalog
import com.example.presentation.profile.CartoonAvatarCanvas
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AppBrandIcon
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhiteCta
import com.example.ui.theme.RedInterrupted

/**
 * Full-screen interception shield displayed when a blocked app, Shorts/Reels,
 * distracting YouTube channel, or adult content triggers during protection.
 * Styled to match the clean Focus Shield reference (`Stay in Focus`).
 */
class BlockingShieldActivity : ComponentActivity() {

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_BLOCK_REASON = "extra_block_reason"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val blockedPkg = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        val reason = intent.getStringExtra(EXTRA_BLOCK_REASON)?.let { raw ->
            runCatching { BlockReason.valueOf(raw) }.getOrNull()
        } ?: BlockReason.APP_BLOCKED_FOCUS

        val appLabel = resolveFriendlyAppName(blockedPkg)

        setContent {
            MyApplicationTheme(darkTheme = true) {
                BlockingShieldScreen(
                    blockedPackage = blockedPkg,
                    appName = appLabel,
                    isYouTube = blockedPkg == BlockerConfig.PKG_YOUTUBE,
                    reason = reason,
                    onStayInFocus = {
                        val mainIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(mainIntent)
                        finish()
                    }
                )
            }
        }
    }

    private fun resolveFriendlyAppName(packageName: String): String {
        if (packageName.isBlank()) return "Distracting App"
        return when (packageName) {
            BlockerConfig.PKG_YOUTUBE -> "YouTube"
            BlockerConfig.PKG_INSTAGRAM -> "Instagram"
            BlockerConfig.PKG_SNAPCHAT -> "Snapchat"
            BlockerConfig.PKG_FACEBOOK -> "Facebook"
            BlockerConfig.PKG_REDDIT -> "Reddit"
            BlockerConfig.PKG_TIKTOK -> "TikTok"
            BlockerConfig.PKG_TWITTER -> "X"
            else -> runCatching {
                val ai = packageManager.getApplicationInfo(packageName, 0)
                packageManager.getApplicationLabel(ai).toString()
            }.getOrDefault("Blocked App")
        }
    }
}

@Composable
private fun BlockingShieldScreen(
    blockedPackage: String,
    appName: String,
    isYouTube: Boolean,
    reason: BlockReason,
    onStayInFocus: () -> Unit
) {
    val badgeColor = if (reason.isStrictAdult) RedInterrupted else AmberWarning
    val headlineText = when (reason) {
        BlockReason.APP_BLOCKED_FOCUS -> "$appName ${reason.title}"
        BlockReason.APP_DAILY_LIMIT_EXCEEDED -> "$appName ${reason.title}"
        else -> reason.title
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        // Top FoXus Wordmark
        Row(
            modifier = Modifier.align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CartoonAvatarCanvas(
                avatar = CartoonAvatarCatalog.resolveOrDefault("cartoon:cyber_ace:emerald"),
                size = 26.dp
            )
            Text(
                text = "FoXus",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Center Shield Card
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (blockedPackage.isNotBlank() && !reason.isStrictAdult && reason != BlockReason.DEVICE_ADMIN_PROTECTED) {
                    AppBrandIcon(
                        packageName = blockedPackage,
                        fallbackLabel = appName,
                        size = 54.dp
                    )
                } else {
                    Icon(
                        imageVector = when {
                            reason.isStrictAdult -> Icons.Rounded.Security
                            isYouTube -> Icons.Rounded.PlayCircle
                            reason == BlockReason.DEVICE_ADMIN_PROTECTED -> Icons.Rounded.Lock
                            else -> Icons.Rounded.Shield
                        },
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = headlineText,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Text(
                text = reason.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            LiquidGlassCard(
                highlighted = !reason.isStrictAdult,
                accentBorderColor = if (reason.isStrictAdult) RedInterrupted else null,
                cornerRadius = 22.dp,
                onClick = onStayInFocus,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = when {
                            reason.isStrictAdult -> "Protect Your Dopamine Baseline"
                            isYouTube -> "Want to study on YouTube?"
                            else -> "Return to Your Growing Tree"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when {
                                reason.isStrictAdult -> "Strict Adult Shield blocked this page automatically"
                                isYouTube -> "Switch to Study Mode in FoXus Blocks"
                                else -> "Keep your focus streak intact"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (reason.isStrictAdult) RedInterrupted else EmeraldBright
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = if (reason.isStrictAdult) RedInterrupted else EmeraldBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Bottom Pure-White Pill CTA (`Stay in Focus`)
        Button(
            onClick = onStayInFocus,
            shape = RoundedCornerShape(30.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PureWhiteCta,
                contentColor = ObsidianInk
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(58.dp)
        ) {
            Text(
                text = "Stay in Focus",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

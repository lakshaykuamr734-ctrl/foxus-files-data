package com.example.presentation.focus

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import com.example.presentation.tree.TreeArtworkCanvas
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.presentation.SessionCompletedResult
import com.example.ui.theme.CompactMetricStyle
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.WhitePillCtaButton
import com.example.ui.theme.isObsidianDarkTheme

@Composable
fun SessionCompletedDialog(
    result: SessionCompletedResult,
    onDismiss: () -> Unit,
    onStartPomodoroBreak: () -> Unit = {}
) {
    var isAnimated by remember { mutableStateOf(false) }
    val isDark = isObsidianDarkTheme()

    LaunchedEffect(Unit) {
        isAnimated = true
    }

    val treeScale by animateFloatAsState(
        targetValue = if (isAnimated) 1f else 0.25f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "tree_bloom"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .padding(12.dp)
                .testTag("session_completed_dialog"),
            shape = RoundedCornerShape(30.dp),
            color = if (isDark) Color(0xF2101713) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val treeCatalogItem = remember(result.tree.species) {
                    com.example.domain.tree.TreeCatalog.findBySpeciesOrId(result.tree.species)
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldElectric.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "Session Complete",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldElectric,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(treeScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    treeCatalogItem.palette.primaryFoliage.copy(alpha = 0.32f),
                                    Color(0xFF0C1810)
                                )
                            )
                        )
                        .border(1.5.dp, treeCatalogItem.palette.primaryFoliage.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    TreeArtworkCanvas(
                        tree = treeCatalogItem,
                        modifier = Modifier.size(96.dp),
                        stage = result.speciesStage,
                        isNight = true,
                        isAnimated = true
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = if (result.speciesStage.stageNumber > result.previousSpeciesStage.stageNumber) {
                        "Stage Up! ${result.speciesStage.displayName}"
                    } else {
                        "Forest Flourished"
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (result.speciesStage.stageNumber > result.previousSpeciesStage.stageNumber) {
                        "${treeCatalogItem.name} evolved from ${result.previousSpeciesStage.displayName} to ${result.speciesStage.displayName} (+${result.completedMinutesAdded}m)!"
                    } else {
                        "Grew ${treeCatalogItem.name} at Stage ${result.speciesStage.stageNumber}/5 (${result.speciesStage.displayName})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = treeCatalogItem.palette.primaryFoliage,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (result.autoUnlockedTreeName != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0E2C36),
                        border = BorderStroke(1.dp, Color(0xFFFFD86B).copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "2-HOUR MARATHON REWARD UNLOCKED!",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color(0xFFFFD86B)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${result.autoUnlockedTreeName} is now yours in Tree Collection!",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF8FF5EB),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RewardPill(
                        label = "Actual Focus",
                        value = "${result.completedMinutesAdded}m",
                        icon = Icons.Rounded.WorkspacePremium,
                        tint = EmeraldElectric,
                        modifier = Modifier.weight(1f)
                    )
                    RewardPill(
                        label = "XP Earned",
                        value = "+${result.earnedXP}",
                        icon = Icons.Rounded.Star,
                        tint = GoldPro,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (result.offerPomodoroBreakMinutes > 0) {
                    Button(
                        onClick = onStartPomodoroBreak,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldElectric.copy(alpha = 0.22f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_pomodoro_break_button")
                    ) {
                        Text(
                            text = "Start ${result.offerPomodoroBreakMinutes}m Pomodoro Break",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                WhitePillCtaButton(
                    text = "View Forest",
                    onClick = onDismiss,
                    showPlayOrb = false,
                    testTagName = "return_to_forest_button"
                )
            }
        }
    }
}

@Composable
private fun RewardPill(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val isDark = isObsidianDarkTheme()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDark) Color(0xCC17201B) else Color(0xFFEFF6F1),
        border = BorderStroke(1.dp, GlassBorderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = CompactMetricStyle.copy(fontSize = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

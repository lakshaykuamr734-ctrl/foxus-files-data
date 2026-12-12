package com.example.presentation.focus

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import com.example.presentation.TimerProfile
import com.example.presentation.tree.TreeSpeciesThumbnail
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.FocusMode
import com.example.domain.model.SessionState
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeGrowthStage
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.DotMatrixTechnicalLabelStyle
import com.example.ui.theme.EmeraldAuroraBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.TimerDisplayStyle

@Composable
fun FocusActiveView(
    remainingSeconds: Long,
    elapsedSeconds: Long = 0L,
    progress: Float,
    sessionState: SessionState,
    focusMode: FocusMode,
    timerProfile: TimerProfile = TimerProfile.STANDARD,
    pomodoroBreakMinutes: Int = 5,
    isPomodoroBreakActive: Boolean = false,
    wasRecovered: Boolean = false,
    movementEventsCount: Int,
    isStrictLockActive: Boolean = false,
    reducedMotion: Boolean = false,
    treeStyle: String = "PINE",
    activeTreeId: String = "tree_default",
    speciesStage: TreeGrowthStage = TreeGrowthStage.SEED,
    dayNightMode: String = "SYSTEM",
    onPauseClicked: () -> Unit,
    onResumeClicked: () -> Unit,
    onEndSessionClicked: () -> Unit,
    onOpenLiveTutor: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isPaused = sessionState == SessionState.PAUSED
    val activeTree = remember(activeTreeId) { TreeCatalog.findById(activeTreeId) }
    val liveStage = remember(progress) { TreeGrowthStage.fromGrowthProgress(progress) }
    val timeFormatted = formatRemainingTime(remainingSeconds)
    val elapsedFormatted = formatRemainingTime(elapsedSeconds)
    val growthPercent = (progress.coerceIn(0f, 1f) * 100).toInt()
    val animatedArcProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "timer_arc_progress"
    )

    val growthPhaseQuote = when {
        isPomodoroBreakActive -> "Take a calm ${pomodoroBreakMinutes}m breath before your next Pomodoro focus block."
        isPaused -> "Session paused at $elapsedFormatted elapsed. Resume whenever ready."
        progress < 0.08f -> "Focus starts now! Your ${activeTree.name} seed is awakening."
        progress < 0.25f -> "Deep roots forming. Stay present and build unstoppable momentum."
        progress < 0.50f -> "A tender shoot rises. Every calm minute strengthens your sanctuary."
        progress < 0.78f -> "Your canopy is expanding. Stay anchored in quiet focus."
        else -> "Almost there! Your ${activeTree.name} is flourishing into full bloom."
    }

    val pauseInteraction = remember { MutableInteractionSource() }
    val isPausePressed by pauseInteraction.collectIsPressedAsState()
    val pauseScale by animateFloatAsState(
        targetValue = if (isPausePressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pause_pill_scale"
    )

    EmeraldAuroraBackdrop(
        isAnimated = !reducedMotion,
        isPaused = isPaused,
        modifier = modifier.testTag("focus_active_view")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Smoked-Glass Session Status Pill (Screenshot 1 top pill aesthetic)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xB30D1711),
                border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                modifier = Modifier.testTag("session_mode_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(EmeraldElectric.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (focusMode == FocusMode.PLACEMENT) Icons.Rounded.Lock else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = EmeraldElectric,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = when {
                            isPomodoroBreakActive -> "Pomodoro Break · Rest"
                            timerProfile == TimerProfile.POMODORO -> "Pomodoro · ${activeTree.name}"
                            focusMode == FocusMode.PLACEMENT -> "Position Locked · ${activeTree.name}"
                            else -> "Standard Focus · ${activeTree.name}"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFF0F7F2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (wasRecovered && !isPomodoroBreakActive) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EmeraldElectric.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = "Resumed",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EmeraldBright,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    }
                    if (isPaused) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AmberWarning.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "Paused",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = AmberWarning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    } else if (isStrictLockActive) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = GoldPro.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = "Locked",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = GoldPro,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Circular Sweep Progress Arc + Luminous Dark Emerald Timer Orb
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 6.dp.toPx()
                    val pad = strokePx / 2f + 2.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)

                    drawArc(
                        color = Color(0x28FFFFFF),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    val sweep = (animatedArcProgress * 360f).coerceIn(0f, 360f)
                    if (sweep > 0.5f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = if (isPomodoroBreakActive) {
                                    listOf(GoldPro, AmberWarning, GoldPro)
                                } else {
                                    listOf(EmeraldElectric, EmeraldBright, Color(0xFFB5FF9E), EmeraldElectric)
                                }
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        val tipAngleRad = ((-90f + sweep) * PI / 180.0)
                        val radius = arcSize.width / 2f
                        val cx = size.width / 2f + cos(tipAngleRad).toFloat() * radius
                        val cy = size.height / 2f + sin(tipAngleRad).toFloat() * radius
                        drawCircle(
                            color = if (isPomodoroBreakActive) GoldPro else Color(0xFFD6FFD0),
                            radius = strokePx * 0.85f,
                            center = Offset(cx, cy)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(204.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xD4112418),
                                    Color(0xE80A150E)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Color(0x2EFFFFFF),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = when {
                                isPomodoroBreakActive -> "POMODORO BREAK"
                                timerProfile == TimerProfile.POMODORO -> "POMODORO"
                                focusMode == FocusMode.PLACEMENT -> "PLACEMENT"
                                else -> "DEEP FOCUS"
                            },
                            style = DotMatrixTechnicalLabelStyle.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.0.sp
                            ),
                            color = Color(0xFFB5C9BC)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = timeFormatted,
                            style = TimerDisplayStyle.copy(
                                fontSize = if (timeFormatted.length > 5) 32.sp else 44.sp
                            ),
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Elapsed $elapsedFormatted",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = Color(0xFF9FB8A8),
                            maxLines = 1
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0x30FFFFFF),
                            border = BorderStroke(0.7.dp, Color(0x2EFFFFFF))
                        ) {
                            Text(
                                text = when {
                                    isPomodoroBreakActive -> "Rest · $growthPercent%"
                                    isPaused -> "Paused · $growthPercent%"
                                    else -> "${liveStage.displayName} · $growthPercent%"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFFEAF6EE),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // 3. Living Procedural Seed-To-Tree Growth Canvas (100% preserved & bathed in aurora)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                val seedVar = when (treeStyle.uppercase()) {
                    "OAK" -> 108L
                    "CEDAR" -> 256L
                    else -> 42L
                }
                ProceduralTreeGrowthCanvas(
                    progress = progress,
                    isPaused = isPaused,
                    isNight = true,
                    reducedMotion = reducedMotion,
                    seedVariation = seedVar,
                    treeId = activeTreeId,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 4. Smoked-Glass Motivational Banner + Live AI Tutor Pill
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0x9E0A130D),
                border = BorderStroke(1.dp, Color(0x1EFFFFFF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = growthPhaseQuote,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            lineHeight = 18.sp
                        ),
                        color = Color(0xFFE9F2EC),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GoldPro.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, GoldPro.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onOpenLiveTutor() }
                            .testTag("live_ai_tutor_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "Live AI Tutor", tint = GoldPro, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("AI Tutor", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = GoldPro)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 5. Three-Orb Glass Utility Row (End Session | Active Tree Halo | Glowing Lock Shield)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // End Session Early Circular Glass Orb (Locked when Strict Mode is active!)
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (isStrictLockActive) Color(0xCC241C0A) else Color(0xA6101913))
                        .border(1.dp, if (isStrictLockActive) AmberWarning.copy(alpha = 0.5f) else GlassBorderSubtle, CircleShape)
                        .clickable(enabled = !isStrictLockActive) { onEndSessionClicked() }
                        .testTag("end_session_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isStrictLockActive) Icons.Rounded.Lock else Icons.Rounded.Close,
                        contentDescription = if (isStrictLockActive) "Strict Mode Locked" else "End Session",
                        tint = if (isStrictLockActive) AmberWarning else Color(0xFFE5EFE8),
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Center Active Tree Emblem Halo
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    activeTree.palette.primaryFoliage.copy(alpha = 0.32f),
                                    Color(0xB30D1912)
                                )
                            )
                        )
                        .border(1.dp, activeTree.palette.primaryFoliage.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    TreeSpeciesThumbnail(
                        tree = activeTree,
                        modifier = Modifier.size(44.dp),
                        stage = speciesStage,
                        isNight = true
                    )
                }

                // Glowing Golden/Emerald Lock Shield Indicator
                val lockHighlight = if (isStrictLockActive || focusMode == FocusMode.PLACEMENT) GoldPro else EmeraldElectric
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    lockHighlight.copy(alpha = 0.34f),
                                    Color(0xB319180B)
                                )
                            )
                        )
                        .border(1.dp, lockHighlight.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (focusMode == FocusMode.PLACEMENT || isStrictLockActive) Icons.Rounded.Lock else Icons.Rounded.Shield,
                        contentDescription = "Focus Lock Active",
                        tint = lockHighlight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 6. Full-Width Smoked Emerald Glass Pill CTA: Pause / Resume (Screenshot 1 bottom pill)
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (isPaused) EmeraldBright else Color(0xB30D1711),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isPaused) EmeraldElectric else Color(0x33FFFFFF)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .scale(pauseScale)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(
                        interactionSource = pauseInteraction,
                        indication = androidx.compose.material3.ripple()
                    ) {
                        if (isPaused) onResumeClicked() else onPauseClicked()
                    }
                    .testTag("pause_resume_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = if (isPaused) "Resume" else "Pause",
                        tint = if (isPaused) Color(0xFF07110A) else Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPaused) "Resume" else "Pause",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = if (isPaused) Color(0xFF07110A) else Color.White
                    )
                }
            }
        }
    }
}

internal fun formatRemainingTime(remainingSeconds: Long): String {
    val safeSeconds = remainingSeconds.coerceAtLeast(0L)
    val hours = safeSeconds / 3600
    val minutes = (safeSeconds % 3600) / 60
    val seconds = safeSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

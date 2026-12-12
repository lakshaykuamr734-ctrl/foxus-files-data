package com.example.presentation.sanctuary

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.presentation.MainViewModel
import com.example.ui.theme.EmeraldAmbientBackdrop
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GoldPro
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhiteCta
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class BreathPhase(val label: String, val hint: String, val targetScale: Float) {
    INHALE("Inhale Slowly", "Fill your lungs gently", 1f),
    HOLD_FULL("Hold Deeply", "Let thoughts settle", 1f),
    EXHALE("Exhale Smoothly", "Release phone urge & tension", 0.45f),
    HOLD_EMPTY("Rest Quietly", "Calm neural clarity", 0.45f)
}

@Composable
fun FlowSanctuaryScreen(
    viewModel: MainViewModel,
    onStartDeepFocus: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val soundMix by viewModel.soundManager.sanctuaryMix.collectAsStateWithLifecycle()
    val view = LocalView.current

    var isBreathingActive by remember { mutableStateOf(false) }
    var breathCycleSeconds by remember { mutableIntStateOf(0) } // 0..15 per 16s box cycle
    var completedCycles by remember { mutableIntStateOf(0) }

    LaunchedEffect(isBreathingActive) {
        if (!isBreathingActive) return@LaunchedEffect
        while (true) {
            delay(1000L)
            val next = (breathCycleSeconds + 1) % 16
            if (next % 4 == 0) {
                runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            }
            if (next == 0) {
                completedCycles += 1
            }
            breathCycleSeconds = next
        }
    }

    val currentPhase = when (breathCycleSeconds / 4) {
        0 -> BreathPhase.INHALE
        1 -> BreathPhase.HOLD_FULL
        2 -> BreathPhase.EXHALE
        else -> BreathPhase.HOLD_EMPTY
    }
    val phaseSecondsLeft = 4 - (breathCycleSeconds % 4)
    val orbExpansion = when (currentPhase) {
        BreathPhase.INHALE -> 0.45f + 0.55f * ((breathCycleSeconds % 4 + 1) / 4f)
        BreathPhase.HOLD_FULL -> 1f
        BreathPhase.EXHALE -> 1f - 0.55f * ((breathCycleSeconds % 4 + 1) / 4f)
        BreathPhase.HOLD_EMPTY -> 0.45f
    }

    val infinite = rememberInfiniteTransition(label = "sanctuary_orbit")
    val orbitState: State<Float> = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "sanctuary_orbit_angle"
    )

    EmeraldAmbientBackdrop(modifier = modifier.testTag("flow_sanctuary_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp, start = 20.dp, end = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "sanctuary_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Deep Flow Sanctuary",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Surface(shape = RoundedCornerShape(8.dp), color = EmeraldBright.copy(alpha = 0.2f)) {
                                    Text(
                                        text = "LIVE DSP",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmeraldBright,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "40 Hz Gamma Study Waves · Offline Soundscape & Mind Reset",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldElectric
                            )
                        }
                    }
                }
            }

            // 1. Kinetic Glowing Box-Breathing Portal
            item(key = "sanctuary_breath_portal") {
                LiquidGlassCard(highlighted = true, cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(18.dp))
                                Text("60s Mind Reset Ritual", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            Text(
                                text = "Cycles: $completedCycles",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldPro
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(CircleShape)
                                .clickable { isBreathingActive = !isBreathingActive },
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val maxR = size.minDimension * 0.44f
                                val activeFactor = if (isBreathingActive) orbExpansion else 0.68f
                                val activeR = maxR * activeFactor
                                val angle = orbitState.value

                                // Outer soft emerald halo
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            EmeraldBright.copy(alpha = if (isBreathingActive) 0.45f else 0.22f),
                                            EmeraldElectric.copy(alpha = 0.08f),
                                            Color.Transparent
                                        ),
                                        center = Offset(cx, cy),
                                        radius = maxR * 1.15f
                                    ),
                                    radius = maxR * 1.15f,
                                    center = Offset(cx, cy)
                                )

                                // Box breathing guide ring
                                drawCircle(
                                    color = EmeraldBright.copy(alpha = 0.25f),
                                    radius = maxR,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 1.5.dp.toPx())
                                )

                                // Breathing core sphere
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            EmeraldBright.copy(alpha = 0.85f),
                                            EmeraldElectric.copy(alpha = 0.35f),
                                            Color(0xFF0A1710)
                                        ),
                                        center = Offset(cx, cy),
                                        radius = activeR
                                    ),
                                    radius = activeR,
                                    center = Offset(cx, cy)
                                )

                                // Orbiting golden focus spark
                                val ox = cx + cos(angle) * maxR
                                val oy = cy + sin(angle) * maxR
                                drawCircle(
                                    color = GoldPro,
                                    radius = 4.dp.toPx(),
                                    center = Offset(ox, oy)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (isBreathingActive) "$phaseSecondsLeft" else "START",
                                    fontSize = if (isBreathingActive) 34.sp else 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isBreathingActive) currentPhase.label else "4-4-4-4 Breath",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = EmeraldBright
                                )
                            }
                        }

                        Text(
                            text = if (isBreathingActive) currentPhase.hint else "Tap orb to clear phone cravings before studying",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB8C4BC),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // 2. Real-time Stereo 40Hz Binaural & Nature Soundscape Mixer
            item(key = "sanctuary_mixer") {
                LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = GoldPro)
                                Column {
                                    val mins = soundMix.elapsedSeconds / 60L
                                    val secs = soundMix.elapsedSeconds % 60L
                                    val elapsedLabel = "%02d:%02d".format(mins, secs)
                                    val stateText = when {
                                        soundMix.isBuffering -> "Initializing audio..."
                                        soundMix.isPlaying -> "Playing · $elapsedLabel"
                                        soundMix.isPaused -> "Paused · $elapsedLabel"
                                        else -> "Ready · Offline Stereo Engine"
                                    }
                                    Text("Neural Soundscape Studio", fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(
                                        "${soundMix.activePresetName} · $stateText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (soundMix.isPlaying) EmeraldBright else Color(0xFFA5AEA8)
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (soundMix.isPlaying || soundMix.isPaused) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFF1A241E),
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.soundManager.stopSanctuaryCompletely() }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Stop,
                                                contentDescription = "Stop Soundscape",
                                                tint = Color(0xFFD2DDD6),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (soundMix.isPlaying) EmeraldBright else Color(0xFF1A241E),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (soundMix.isPlaying) {
                                                viewModel.soundManager.pauseSanctuary()
                                            } else {
                                                viewModel.soundManager.resumeSanctuary()
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (soundMix.isBuffering) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = EmeraldBright
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (soundMix.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = "Play/Pause Soundscape",
                                                tint = if (soundMix.isPlaying) ObsidianInk else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (soundMix.isMediaVolumeZero) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x28FFA726),
                                border = BorderStroke(1.dp, Color(0x55FFA726)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.VolumeOff, contentDescription = null, tint = Color(0xFFFFA726), modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "Device Media volume is muted. Increase Media volume to hear audio.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFD180)
                                    )
                                }
                            }
                        }

                        soundMix.lastError?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x28EF5350),
                                border = BorderStroke(1.dp, Color(0x55EF5350)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFB4AB),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedButton(
                                        onClick = { viewModel.soundManager.resumeSanctuary() },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Retry", fontSize = 11.sp, color = Color.White)
                                    }
                                }
                            }
                        }

                        // Quick Presets Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SanctuaryPresetChip(
                                label = "40Hz Exam",
                                selected = soundMix.activePresetName == "Exam Lock-In",
                                modifier = Modifier.weight(1f)
                            ) {
                                viewModel.soundManager.applySanctuaryPreset("Exam Lock-In", 0.35f, 0.55f, 0.25f, 0.65f)
                            }
                            SanctuaryPresetChip(
                                label = "Monsoon",
                                selected = soundMix.activePresetName == "Monsoon Canopy",
                                modifier = Modifier.weight(1f)
                            ) {
                                viewModel.soundManager.applySanctuaryPreset("Monsoon Canopy", 0.85f, 0.35f, 0.55f, 0.15f)
                            }
                            SanctuaryPresetChip(
                                label = "Brown Shield",
                                selected = soundMix.activePresetName == "ADHD Brown",
                                modifier = Modifier.weight(1f)
                            ) {
                                viewModel.soundManager.applySanctuaryPreset("ADHD Brown", 0.10f, 0.92f, 0.20f, 0.20f)
                            }
                        }

                        SoundChannelSlider(
                            icon = Icons.Rounded.Headphones,
                            label = "Master Volume",
                            value = soundMix.masterVolume,
                            accent = PureWhiteCta,
                            onValueChange = { v -> viewModel.soundManager.updateSanctuaryMix { it.copy(masterVolume = v) } }
                        )
                        SoundChannelSlider(
                            icon = Icons.Rounded.WaterDrop,
                            label = "Forest Canopy Rain",
                            value = soundMix.rainLevel,
                            onValueChange = { v -> viewModel.soundManager.updateSanctuaryMix { it.copy(rainLevel = v) } }
                        )
                        SoundChannelSlider(
                            icon = Icons.Rounded.GraphicEq,
                            label = "ADHD Deep Brown Noise",
                            value = soundMix.brownNoiseLevel,
                            onValueChange = { v -> viewModel.soundManager.updateSanctuaryMix { it.copy(brownNoiseLevel = v) } }
                        )
                        SoundChannelSlider(
                            icon = Icons.Rounded.Air,
                            label = "Midnight Forest Wind",
                            value = soundMix.windLevel,
                            onValueChange = { v -> viewModel.soundManager.updateSanctuaryMix { it.copy(windLevel = v) } }
                        )
                        SoundChannelSlider(
                            icon = Icons.Rounded.Spa,
                            label = "40 Hz Gamma Binaural (Earphones)",
                            value = soundMix.gamma40HzLevel,
                            accent = GoldPro,
                            onValueChange = { v -> viewModel.soundManager.updateSanctuaryMix { it.copy(gamma40HzLevel = v) } }
                        )
                    }
                }
            }

            item(key = "sanctuary_cta") {
                Button(
                    onClick = onStartDeepFocus,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PureWhiteCta, contentColor = ObsidianInk),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("Enter Focus Timer with Soundscape Playing", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SanctuaryPresetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) EmeraldBright.copy(alpha = 0.22f) else Color(0xFF141B17),
        border = BorderStroke(1.dp, if (selected) EmeraldBright else GlassBorderSubtle),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) EmeraldBright else Color(0xFFCBD4CE),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SoundChannelSlider(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: Float,
    accent: Color = EmeraldBright,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE4ECE7))
            }
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF1F2A23)
            )
        )
    }
}

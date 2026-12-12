package com.example.presentation.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DotMatrixTechnicalLabelStyle
import com.example.ui.theme.EmeraldAuroraTeal
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.TextPrimaryDark

/**
 * Lightweight, zero-hang 60 FPS FoXus launch introduction (~1.8s normal / ~650ms reduced motion).
 * Uses GPU-only graphicsLayer transforms and pre-cached background gradients with zero RenderEffect blur passes
 * so mid-range and budget devices never drop frames or freeze on launch.
 */
@Composable
fun CinematicIntroScreen(
    reducedMotion: Boolean = false,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeline = remember { Animatable(0f) }
    var hasCompleted by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (!hasCompleted) {
            hasCompleted = true
            onFinished()
        }
    }

    LaunchedEffect(reducedMotion) {
        val totalDurationMs = if (reducedMotion) 550 else 1350
        timeline.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = totalDurationMs, easing = LinearEasing)
        )
        finishOnce()
    }

    val easeOutExpo = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF020704),
                        Color(0xFF071B10),
                        Color(0xFF05130B),
                        Color(0xFF030805)
                    )
                )
                val centerGlow = Brush.radialGradient(
                    colors = listOf(
                        EmeraldElectric.copy(alpha = 0.22f),
                        EmeraldAuroraTeal.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.44f),
                    radius = (w * 0.65f).coerceAtLeast(1f)
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawCircle(
                        brush = centerGlow,
                        radius = w * 0.65f,
                        center = Offset(w * 0.5f, h * 0.44f)
                    )
                }
            }
            .graphicsLayer {
                val exitProg = ((timeline.value - 0.84f) / 0.16f).coerceIn(0f, 1f)
                alpha = 1f - FastOutSlowInEasing.transform(exitProg)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { finishOnce() }
            .testTag("cinematic_intro_screen")
    ) {
        // Quick Skip Pill (ensures users can immediately enter without waiting)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0x80101D16),
            border = BorderStroke(1.dp, GlassBorderSubtle),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 14.dp, end = 20.dp)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(18.dp))
                .clickable { finishOnce() }
                .testTag("intro_skip_button")
        ) {
            Text(
                text = "Skip",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFFB5C7BD),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }

        // Center Brand Emblem + Luminous Growth Ring + Typography (all GPU-transformed)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val arcBrush = remember {
                Brush.sweepGradient(
                    colors = listOf(EmeraldAuroraTeal, EmeraldBright, EmeraldElectric, EmeraldAuroraTeal)
                )
            }

            // Emblem inside GPU-smooth progress halo
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .graphicsLayer {
                        val pop = easeOutExpo.transform((timeline.value / 0.36f).coerceIn(0f, 1f))
                        val s = if (reducedMotion) 1f else 0.88f + 0.12f * pop
                        scaleX = s
                        scaleY = s
                        alpha = pop
                    }
                    .drawBehind {
                        val strokeW = 3.dp.toPx()
                        val pad = strokeW / 2f
                        val arcSize = Size(size.width - strokeW, size.height - strokeW)
                        drawArc(
                            color = Color(0x26FFFFFF),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW)
                        )
                        val sweep = 360f * easeOutExpo.transform((timeline.value / 0.72f).coerceIn(0f, 1f))
                        if (sweep > 1f) {
                            drawArc(
                                brush = arcBrush,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF04140B),
                    border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.45f)),
                    modifier = Modifier.size(88.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.foxus_emblem),
                        contentDescription = "FoXus Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Wordmark & Pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    val reveal = easeOutExpo.transform(((timeline.value - 0.16f) / 0.34f).coerceIn(0f, 1f))
                    alpha = reveal
                    translationY = if (reducedMotion) 0f else (1f - reveal) * 14.dp.toPx()
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0x990B1510),
                    border = BorderStroke(1.dp, EmeraldElectric.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(EmeraldBright)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "FOCUS · STUDY · GROW",
                            style = DotMatrixTechnicalLabelStyle.copy(
                                fontSize = 10.sp,
                                letterSpacing = 1.0.sp
                            ),
                            color = EmeraldElectric
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "FoXus",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 38.sp,
                    letterSpacing = (-1.0).sp,
                    color = TextPrimaryDark
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Signature Tagline
            Text(
                text = "Because your future deserves more than another scroll.",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = Color(0xFFC2CEC7),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .graphicsLayer {
                        val tagReveal = easeOutExpo.transform(((timeline.value - 0.32f) / 0.34f).coerceIn(0f, 1f))
                        alpha = tagReveal
                        translationY = if (reducedMotion) 0f else (1f - tagReveal) * 10.dp.toPx()
                    }
            )
        }

        // GPU-only scaleX hairline progress bar (zero layout width recomposition per frame)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp, start = 48.dp, end = 48.dp)
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape)
                .background(Color(0x24FFFFFF))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = timeline.value.coerceIn(0f, 1f)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
                    .background(EmeraldBright)
            )
        }
    }
}

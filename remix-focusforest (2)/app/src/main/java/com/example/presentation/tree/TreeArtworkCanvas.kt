package com.example.presentation.tree

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage
import com.example.ui.theme.LocalAppInForeground

/**
 * Dedicated, cinematic 2.5D vector illustration showcase for every tree species
 * across all 5 growth stages in FoXus. Uses offscreen ImageBitmap caching when static
 * and pauses decorative loops automatically when app is backgrounded.
 */
@Composable
fun TreeArtworkCanvas(
    tree: TreeCatalogItem,
    modifier: Modifier = Modifier,
    stage: TreeGrowthStage = TreeGrowthStage.MATURE,
    stageProgress: Float = 1f,
    isNight: Boolean = true,
    isAnimated: Boolean = true
) {
    val shouldAnimate = isAnimated && LocalAppInForeground.current
    val wind: Float
    val pulse: Float
    if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "tree_art_anim_${tree.id}_${stage.name}")
        val windSway by infiniteTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wind_sway"
        )
        val ambientPulse by infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_pulse"
        )
        wind = windSway
        pulse = ambientPulse
    } else {
        wind = 0f
        pulse = 1f
    }

    var revealTarget by remember(tree.id, stage, shouldAnimate) { mutableFloatStateOf(if (shouldAnimate) 0f else 1f) }
    LaunchedEffect(tree.id, stage, shouldAnimate) {
        if (shouldAnimate) revealTarget = 1f
    }
    val revealFraction by animateFloatAsState(
        targetValue = revealTarget,
        animationSpec = tween(durationMillis = if (shouldAnimate) 500 else 0, easing = FastOutSlowInEasing),
        label = "stage_reveal"
    )

    val effectiveSubProgress = (stageProgress.coerceIn(0.35f, 1f) * (0.65f + 0.35f * revealFraction)).coerceIn(0f, 1f)

    // When static (e.g., non-active cards in Tree Collection grid or Reduced Motion), cache the entire artwork + backdrop into ImageBitmap!
    val staticBackdropMod = Modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val wPx = w.toInt().coerceAtLeast(1)
        val hPx = h.toInt().coerceAtLeast(1)

        if (!shouldAnimate) {
            val offscreenBitmap = ImageBitmap(width = wPx, height = hPx)
            val offscreenCanvas = androidx.compose.ui.graphics.Canvas(offscreenBitmap)
            val canvasDrawScope = CanvasDrawScope()
            canvasDrawScope.draw(
                density = this,
                layoutDirection = layoutDirection,
                canvas = offscreenCanvas,
                size = size
            ) {
                if (w <= 0f || h <= 0f) return@draw
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(tree.palette.auraColor.copy(alpha = 0.36f), Color(0xFF102018), Color(0xFF07100C)),
                        center = Offset(w * 0.5f, h * 0.45f),
                        radius = (w * 0.72f).coerceAtLeast(1f)
                    ),
                    size = size
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0x36000000), Color(0x9907100C)),
                        startY = 0f,
                        endY = h
                    ),
                    size = size
                )
                val groundY = h * 0.85f
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF21372B), Color(0xFF101D16)),
                        startY = groundY - h * 0.05f,
                        endY = h
                    ),
                    topLeft = Offset(w * 0.14f, groundY - h * 0.04f),
                    size = Size(w * 0.72f, h * 0.14f)
                )
                drawOval(
                    color = Color(0x288DEB75),
                    topLeft = Offset(w * 0.22f, groundY - h * 0.045f),
                    size = Size(w * 0.56f, h * 0.06f)
                )
                drawStylizedSpeciesTreeAtStage(
                    item = tree,
                    stage = stage,
                    baseX = w * 0.5f,
                    groundY = groundY,
                    areaHeight = h * 0.72f,
                    stageProgress = stageProgress.coerceIn(0.35f, 1f),
                    wind = 0f,
                    pulse = 1f,
                    isNight = isNight,
                    showAmbientParticles = false
                )
            }
            onDrawBehind {
                drawImage(offscreenBitmap)
            }
        } else {
            val backdropBrush = Brush.radialGradient(
                colors = listOf(
                    tree.palette.auraColor.copy(alpha = 0.36f),
                    Color(0xFF102018),
                    Color(0xFF07100C)
                ),
                center = Offset(w * 0.5f, h * 0.45f),
                radius = (w * 0.72f).coerceAtLeast(1f)
            )
            val vignetteBrush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x36000000), Color(0x9907100C)),
                startY = 0f,
                endY = h
            )
            val groundY = h * 0.85f
            val moundBrush = Brush.verticalGradient(
                colors = listOf(Color(0xFF21372B), Color(0xFF101D16)),
                startY = groundY - h * 0.05f,
                endY = h
            )
            onDrawBehind {
                drawRect(brush = backdropBrush, size = size)
                drawRect(brush = vignetteBrush, size = size)
                drawOval(
                    brush = moundBrush,
                    topLeft = Offset(w * 0.14f, groundY - h * 0.04f),
                    size = Size(w * 0.72f, h * 0.14f)
                )
                drawOval(
                    color = Color(0x288DEB75),
                    topLeft = Offset(w * 0.22f, groundY - h * 0.045f),
                    size = Size(w * 0.56f, h * 0.06f)
                )
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize().then(staticBackdropMod)) {
        if (!shouldAnimate) return@Canvas
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val groundY = h * 0.85f

        drawStylizedSpeciesTreeAtStage(
            item = tree,
            stage = stage,
            baseX = w * 0.5f,
            groundY = groundY,
            areaHeight = h * 0.72f,
            stageProgress = effectiveSubProgress,
            wind = wind,
            pulse = pulse,
            isNight = isNight,
            showAmbientParticles = true
        )
    }
}

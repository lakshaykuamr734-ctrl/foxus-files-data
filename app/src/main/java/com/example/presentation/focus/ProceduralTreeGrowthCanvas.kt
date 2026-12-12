package com.example.presentation.focus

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.tree.drawStylizedSpeciesTree
import com.example.presentation.tree.drawStylizedSpeciesTreeAtStage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ProceduralTreeGrowthCanvas renders a true live seed-to-tree organic growth cycle.
 *
 * Growth Stages (synchronized with focus timer progress):
 * - 0% - 5%: Seed resting quietly in fertile layered soil.
 * - 5% - 15%: Seed subtly shifts, cracks open with inner vital glow.
 * - 15% - 25%: Taproot and fine lateral roots push downward into the earth.
 * - 25% - 35%: Seed coat splits, tender embryonic cotyledon pushes upward.
 * - 35% - 45%: Green shoot arches through soil line, straightens toward the light.
 * - 45% - 60%: Main stem ascends with natural curvature, primary leaves unfold.
 * - 60% - 70%: First leaf pair fully expands with delicate veins, stem begins woody maturation.
 * - 70% - 85%: Stem thickens, primary lateral branches emerge gracefully at organic angles.
 * - 85% - 95%: Secondary canopy branches spread, lush leaf clusters blossom.
 * - 100%: Full majestic tree completes with subtle radiant spores and crown maturity.
 */
@Composable
fun ProceduralTreeGrowthCanvas(
    progress: Float, // 0.0f to 1.0f
    isPaused: Boolean,
    modifier: Modifier = Modifier,
    isNight: Boolean = false,
    reducedMotion: Boolean = false,
    seedVariation: Long = 42L,
    treeId: String = "tree_default",
    isWithered: Boolean = false
) {
    val clampedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "growth_progress_smooth"
    )
    val treeItem = remember(treeId) { com.example.domain.tree.TreeCatalog.findById(treeId) }
    val palette = treeItem.palette

    val shouldAnimate = !isPaused && !reducedMotion && com.example.ui.theme.LocalAppInForeground.current
    val windSway: Float
    val lifeGlow: Float
    if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "tree_ambient")
        val animWind by infiniteTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wind_sway"
        )
        val animGlow by infiniteTransition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "life_glow"
        )
        windSway = animWind
        lifeGlow = animGlow
    } else {
        windSway = 0f
        lifeGlow = 1f
    }

    // Seed-based procedural variations so each tree feels unique and organic
    val treeGen = remember(seedVariation) {
        val r = Random(seedVariation)
        TreeGenParams(
            stemCurveFactor = (r.nextFloat() - 0.5f) * 0.15f,
            branchAngleOffset = (r.nextFloat() - 0.5f) * 8f,
            leafJitter = r.nextFloat() * 4f,
            barkTone = r.nextInt(3)
        )
    }

    // Dynamic wind effect: freeze completely if paused, subdue if reducedMotion
    val activeWind = if (isPaused || reducedMotion) 0f else windSway

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Ground anchor coordinates
        val groundY = h * 0.72f
        val centerX = w * 0.5f

        // Draw underground soil layer & surface mound
        drawFertileSoil(w, h, groundY, isNight)

        // 1. Stage: Roots (active from 15% to 100%)
        if (clampedProgress > 0.12f) {
            val rootGrowth = ((clampedProgress - 0.12f) / 0.30f).coerceIn(0f, 1f)
            drawProceduralRoots(
                centerX = centerX,
                groundY = groundY,
                growth = rootGrowth,
                isNight = isNight
            )
        }

        // 2..5. Unified 5-Stage Progressive Rendering (when healthy) or Withered State
        if (!isWithered) {
            val activeStage = TreeGrowthStage.fromGrowthProgress(clampedProgress)
            val (stageAreaH, subProgress) = when (activeStage) {
                TreeGrowthStage.SEED -> h * 0.42f to (clampedProgress / 0.14f).coerceIn(0.15f, 1f)
                TreeGrowthStage.SPROUT -> h * 0.44f to ((clampedProgress - 0.14f) / 0.22f).coerceIn(0.15f, 1f)
                TreeGrowthStage.YOUNG -> h * 0.47f to ((clampedProgress - 0.36f) / 0.26f).coerceIn(0.18f, 1f)
                TreeGrowthStage.GROWING -> h * 0.49f to ((clampedProgress - 0.62f) / 0.26f).coerceIn(0.20f, 1f)
                TreeGrowthStage.MATURE -> h * 0.50f to ((clampedProgress - 0.88f) / 0.12f).coerceIn(0.35f, 1f)
            }

            drawStylizedSpeciesTreeAtStage(
                item = treeItem,
                stage = activeStage,
                baseX = centerX,
                groundY = groundY,
                areaHeight = stageAreaH,
                stageProgress = subProgress,
                wind = activeWind * 0.85f,
                pulse = lifeGlow,
                isNight = isNight,
                showAmbientParticles = clampedProgress > 0.65f && !reducedMotion
            )

            if (clampedProgress > 0.72f && !reducedMotion) {
                val sporeFactor = ((clampedProgress - 0.72f) / 0.28f).coerceIn(0f, 1f) * 0.55f
                drawSpeciesAmbientParticles(
                    treeId = treeId,
                    centerX = centerX,
                    treeTopY = groundY - stageAreaH,
                    sporeFactor = sporeFactor,
                    phase = windSway,
                    isNight = isNight,
                    palette = palette
                )
            }
        } else {
            if (clampedProgress <= 0.40f) {
                val seedFade = if (clampedProgress > 0.28f) {
                    1f - ((clampedProgress - 0.28f) / 0.12f).coerceIn(0f, 1f)
                } else 1f
                if (seedFade > 0f) {
                    drawSpeciesGerminatingSeed(
                        treeId = treeId,
                        centerX = centerX,
                        groundY = groundY + 4f,
                        progress = clampedProgress,
                        glowPulse = lifeGlow,
                        alpha = seedFade,
                        isNight = isNight,
                        palette = palette,
                        isWithered = true
                    )
                }
            }
            if (clampedProgress in 0.05f..0.32f) {
                val sproutFade = if (clampedProgress > 0.25f) {
                    1f - ((clampedProgress - 0.25f) / 0.07f).coerceIn(0f, 1f)
                } else 1f
                if (sproutFade > 0f) {
                    drawSpeciesSprout(
                        treeId = treeId,
                        centerX = centerX,
                        groundY = groundY,
                        progress = clampedProgress,
                        wind = activeWind * 0.2f,
                        palette = palette,
                        isWithered = true,
                        alpha = sproutFade
                    )
                }
            }
            if (clampedProgress > 0.25f) {
                if (treeId == "tree_love") {
                    drawLivingLoveTreeAboveGround(
                        centerX = centerX,
                        groundY = groundY,
                        width = w,
                        height = h,
                        progress = clampedProgress,
                        wind = activeWind * 0.2f,
                        glow = 0.5f,
                        params = treeGen,
                        isNight = isNight,
                        palette = palette,
                        isWithered = true
                    )
                } else {
                    drawLivingSpeciesTreeAboveGround(
                        treeId = treeId,
                        centerX = centerX,
                        groundY = groundY,
                        width = w,
                        height = h,
                        progress = clampedProgress,
                        wind = activeWind * 0.2f,
                        glow = 0.5f,
                        params = treeGen,
                        isNight = isNight,
                        isPaused = isPaused,
                        palette = palette,
                        isWithered = true
                    )
                }
            }
        }
    }
}

private class TreeGenParams(
    val stemCurveFactor: Float,
    val branchAngleOffset: Float,
    val leafJitter: Float,
    val barkTone: Int
)

/**
 * Draws rich, layered organic soil mound and underground cross-section.
 */
private fun DrawScope.drawFertileSoil(
    w: Float,
    h: Float,
    groundY: Float,
    isNight: Boolean
) {
    val undergroundBrush = if (isNight) {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF221A14), Color(0xFF16110D), Color(0xFF0F0B09)),
            startY = groundY,
            endY = h
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF533F31), Color(0xFF3F3025), Color(0xFF2C2219)),
            startY = groundY,
            endY = h
        )
    }

    // Underground soil block
    drawRect(
        brush = undergroundBrush,
        topLeft = Offset(0f, groundY),
        size = Size(w, h - groundY)
    )

    // Gentle organic surface mound
    val moundColor = if (isNight) Color(0xFF2D231B) else Color(0xFF6B513E)
    val grassColor = if (isNight) Color(0xFF234B38) else Color(0xFF43855E)

    val moundPath = Path().apply {
        moveTo(0f, groundY + 12f)
        cubicTo(
            w * 0.25f, groundY + 4f,
            w * 0.40f, groundY - 6f,
            w * 0.50f, groundY - 8f
        )
        cubicTo(
            w * 0.60f, groundY - 6f,
            w * 0.75f, groundY + 4f,
            w, groundY + 12f
        )
        lineTo(w, groundY + 24f)
        lineTo(0f, groundY + 24f)
        close()
    }
    drawPath(moundPath, color = moundColor)

    // Delicate moss / grass crest along the mound
    val crestPath = Path().apply {
        moveTo(w * 0.20f, groundY + 8f)
        cubicTo(
            w * 0.35f, groundY,
            w * 0.50f, groundY - 7f,
            w * 0.65f, groundY
        )
        cubicTo(
            w * 0.75f, groundY + 5f,
            w * 0.80f, groundY + 8f,
            w * 0.85f, groundY + 10f
        )
    }
    drawPath(
        path = crestPath,
        color = grassColor,
        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
    )
}

/**
 * Stage 1: Species-Specific Germinating Seed.
 * Each tree has its own signature botanical seed, aura, and germination fissures.
 */
private fun DrawScope.drawSpeciesGerminatingSeed(
    treeId: String,
    centerX: Float,
    groundY: Float,
    progress: Float,
    glowPulse: Float,
    alpha: Float,
    isNight: Boolean,
    palette: com.example.domain.tree.TreeVisualPalette,
    isWithered: Boolean
) {
    if (treeId == "tree_love") {
        drawGerminatingLoveSeed(centerX, groundY, progress, glowPulse, alpha, isNight, palette)
        return
    }

    val seedColor = if (isWithered) palette.witherBark else if (isNight) palette.seedColor.copy(alpha = 0.88f) else palette.seedColor
    val innerGlow = if (isWithered) Color.Transparent else if (isNight) palette.seedGlow else palette.foliageHighlight

    val seedTwitch = if (progress in 0.05f..0.18f && !isWithered) sin(progress * 80f) * 1.5f else 0f
    val seedCenter = Offset(centerX + seedTwitch, groundY - 4f)
    val seedRadiusX = 9f
    val seedRadiusY = 13f

    // Soft species vitality aura
    if (progress > 0.04f && !isWithered) {
        val auraAlpha = ((progress - 0.04f) / 0.20f).coerceIn(0f, 1f) * 0.38f * alpha
        drawCircle(
            color = innerGlow.copy(alpha = auraAlpha),
            radius = seedRadiusY * 2.2f * glowPulse,
            center = seedCenter
        )
    }

    // Species-specific seed coat geometry
    when (treeId) {
        "tree_sakura" -> {
            // Elegant cherry blossom seed with tender floral notch
            val cherrySeed = Path().apply {
                moveTo(seedCenter.x, seedCenter.y - seedRadiusY * 0.85f)
                cubicTo(
                    seedCenter.x + seedRadiusX * 1.1f, seedCenter.y - seedRadiusY * 0.4f,
                    seedCenter.x + seedRadiusX * 0.9f, seedCenter.y + seedRadiusY * 0.85f,
                    seedCenter.x, seedCenter.y + seedRadiusY * 0.7f
                )
                cubicTo(
                    seedCenter.x - seedRadiusX * 0.9f, seedCenter.y + seedRadiusY * 0.7f,
                    seedCenter.x - seedRadiusX * 1.1f, seedCenter.y - seedRadiusY * 0.4f,
                    seedCenter.x, seedCenter.y - seedRadiusY * 0.85f
                )
                close()
            }
            drawPath(cherrySeed, color = seedColor.copy(alpha = alpha))
        }
        "tree_golden" -> {
            // Solar acorn shape with distinct cupule cap
            val acornBody = Path().apply {
                moveTo(seedCenter.x - seedRadiusX * 0.85f, seedCenter.y - seedRadiusY * 0.2f)
                cubicTo(
                    seedCenter.x - seedRadiusX, seedCenter.y + seedRadiusY * 0.6f,
                    seedCenter.x + seedRadiusX, seedCenter.y + seedRadiusY * 0.6f,
                    seedCenter.x + seedRadiusX * 0.85f, seedCenter.y - seedRadiusY * 0.2f
                )
                close()
            }
            drawPath(acornBody, color = seedColor.copy(alpha = alpha))
            // Cupule cap
            drawOval(
                color = if (isWithered) palette.witherBark else palette.barkTone.copy(alpha = alpha),
                topLeft = Offset(seedCenter.x - seedRadiusX, seedCenter.y - seedRadiusY * 0.65f),
                size = Size(seedRadiusX * 2f, seedRadiusY * 0.65f)
            )
        }
        "tree_autumn" -> {
            // Winged maple samara seed
            val samaraPath = Path().apply {
                moveTo(seedCenter.x, seedCenter.y + seedRadiusY * 0.6f)
                cubicTo(
                    seedCenter.x + seedRadiusX * 0.7f, seedCenter.y + seedRadiusY * 0.2f,
                    seedCenter.x + seedRadiusX * 1.4f, seedCenter.y - seedRadiusY * 0.8f,
                    seedCenter.x + seedRadiusX * 0.6f, seedCenter.y - seedRadiusY * 1.1f
                )
                cubicTo(
                    seedCenter.x - seedRadiusX * 0.4f, seedCenter.y - seedRadiusY * 0.6f,
                    seedCenter.x - seedRadiusX * 0.8f, seedCenter.y + seedRadiusY * 0.2f,
                    seedCenter.x, seedCenter.y + seedRadiusY * 0.6f
                )
                close()
            }
            drawPath(samaraPath, color = seedColor.copy(alpha = alpha))
        }
        "tree_moonlight" -> {
            // Crescent teardrop lunar seed
            val moonSeed = Path().apply {
                moveTo(seedCenter.x, seedCenter.y - seedRadiusY * 1.1f)
                cubicTo(
                    seedCenter.x + seedRadiusX * 0.9f, seedCenter.y - seedRadiusY * 0.3f,
                    seedCenter.x + seedRadiusX * 0.7f, seedCenter.y + seedRadiusY * 0.9f,
                    seedCenter.x, seedCenter.y + seedRadiusY
                )
                cubicTo(
                    seedCenter.x - seedRadiusX * 0.5f, seedCenter.y + seedRadiusY * 0.5f,
                    seedCenter.x - seedRadiusX * 0.6f, seedCenter.y - seedRadiusY * 0.5f,
                    seedCenter.x, seedCenter.y - seedRadiusY * 1.1f
                )
                close()
            }
            drawPath(moonSeed, color = seedColor.copy(alpha = alpha))
        }
        else -> {
            // Default teardrop pine seed coat
            val seedCoatPath = Path().apply {
                moveTo(seedCenter.x, seedCenter.y - seedRadiusY)
                cubicTo(
                    seedCenter.x + seedRadiusX, seedCenter.y - seedRadiusY * 0.4f,
                    seedCenter.x + seedRadiusX, seedCenter.y + seedRadiusY * 0.8f,
                    seedCenter.x, seedCenter.y + seedRadiusY
                )
                cubicTo(
                    seedCenter.x - seedRadiusX, seedCenter.y + seedRadiusY * 0.8f,
                    seedCenter.x - seedRadiusX, seedCenter.y - seedRadiusY * 0.4f,
                    seedCenter.x, seedCenter.y - seedRadiusY
                )
                close()
            }
            drawPath(seedCoatPath, color = seedColor.copy(alpha = alpha))
        }
    }

    // Seed germination fissure
    if (progress > 0.08f) {
        val crackProgress = ((progress - 0.08f) / 0.16f).coerceIn(0f, 1f)
        val crackColor = if (isWithered) Color(0xFF2B211B) else innerGlow
        val crackPath = Path().apply {
            moveTo(seedCenter.x, seedCenter.y - seedRadiusY * 0.6f)
            lineTo(seedCenter.x + 2f, seedCenter.y - seedRadiusY * 0.1f)
            lineTo(seedCenter.x - 1.5f, seedCenter.y + seedRadiusY * 0.3f)
            lineTo(seedCenter.x + 1f, seedCenter.y + seedRadiusY * 0.6f * crackProgress)
        }
        drawPath(
            path = crackPath,
            color = crackColor.copy(alpha = alpha),
            style = Stroke(width = 2f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Stage 2: Species-Specific Sprout emerging through the soil (0.05f to 0.35f).
 * Each tree has its own distinctive sprout stem, cotyledon shapes, and bud tips.
 */
private fun DrawScope.drawSpeciesSprout(
    treeId: String,
    centerX: Float,
    groundY: Float,
    progress: Float,
    wind: Float,
    palette: com.example.domain.tree.TreeVisualPalette,
    isWithered: Boolean,
    alpha: Float
) {
    val sproutFactor = ((progress - 0.05f) / 0.22f).coerceIn(0.12f, 1.0f)
    val maxSproutH = 36f * sproutFactor
    val droop = if (isWithered) 10f * sproutFactor else 0f

    val barkColor = if (isWithered) palette.witherBark else palette.barkTender
    val leafColor = if (isWithered) palette.witherFoliage else palette.secondaryFoliage
    val tipHighlight = if (isWithered) palette.witherFoliage else palette.foliageHighlight

    val sway = wind * (maxSproutH * 0.18f)
    val sproutTop = Offset(centerX + sway, groundY - maxSproutH + droop)

    // Tender sprout stem emerging from ground
    val stemPath = Path().apply {
        moveTo(centerX, groundY)
        quadraticTo(
            centerX + sway * 0.4f, groundY - maxSproutH * 0.5f,
            sproutTop.x, sproutTop.y
        )
    }
    val stemStroke = if (isWithered) 1.8f else 2.6f
    drawPath(stemPath, color = barkColor.copy(alpha = alpha), style = Stroke(width = stemStroke, cap = StrokeCap.Round))

    // Species-specific cotyledons & embryonic foliage
    when (treeId) {
        "tree_love" -> {
            // Twin arching baby heart shoots
            val babyHeartL = Offset(sproutTop.x - 7f * sproutFactor, sproutTop.y - 3f * sproutFactor)
            val babyHeartR = Offset(sproutTop.x + 7f * sproutFactor, sproutTop.y - 3f * sproutFactor)
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(babyHeartL.x - 4f, babyHeartL.y - 3f),
                size = Size(8f * sproutFactor, 6f * sproutFactor)
            )
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(babyHeartR.x - 4f, babyHeartR.y - 3f),
                size = Size(8f * sproutFactor, 6f * sproutFactor)
            )
            // Rosebud center
            drawCircle(
                color = tipHighlight.copy(alpha = alpha),
                radius = 3.5f * sproutFactor,
                center = sproutTop
            )
        }
        "tree_sakura" -> {
            // Tender pink cherry shoot with delicate oval cotyledons and miniature rosebud tip
            val leafLen = 11f * sproutFactor
            val leafWid = 6f * sproutFactor
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x - leafLen - 1f, sproutTop.y - leafWid * 0.5f),
                size = Size(leafLen, leafWid)
            )
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x + 1f, sproutTop.y - leafWid * 0.5f),
                size = Size(leafLen, leafWid)
            )
            // Cherry bud tip
            drawCircle(
                color = tipHighlight.copy(alpha = alpha),
                radius = 3.2f * sproutFactor,
                center = Offset(sproutTop.x, sproutTop.y - 3f * sproutFactor)
            )
        }
        "tree_golden" -> {
            // Golden-amber shoot with luminous honey-tipped cotyledons
            val leafLen = 10f * sproutFactor
            val leafWid = 7f * sproutFactor
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x - leafLen - 1f, sproutTop.y - leafWid * 0.6f),
                size = Size(leafLen, leafWid)
            )
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x + 1f, sproutTop.y - leafWid * 0.6f),
                size = Size(leafLen, leafWid)
            )
            // Golden sunlit crown tip
            drawCircle(
                color = tipHighlight.copy(alpha = alpha),
                radius = 3.6f * sproutFactor,
                center = Offset(sproutTop.x, sproutTop.y - 2f * sproutFactor)
            )
        }
        "tree_autumn" -> {
            // Scarlet-edged dual lobed maple cotyledons
            val leafSize = 9f * sproutFactor
            drawCircle(
                color = leafColor.copy(alpha = alpha),
                radius = leafSize * 0.6f,
                center = Offset(sproutTop.x - 6f * sproutFactor, sproutTop.y - 2f)
            )
            drawCircle(
                color = leafColor.copy(alpha = alpha),
                radius = leafSize * 0.6f,
                center = Offset(sproutTop.x + 6f * sproutFactor, sproutTop.y - 2f)
            )
            drawCircle(
                color = tipHighlight.copy(alpha = alpha),
                radius = leafSize * 0.45f,
                center = Offset(sproutTop.x, sproutTop.y - 4f * sproutFactor)
            )
        }
        "tree_moonlight" -> {
            // Slender pale-slate stem with weeping cyan night tendrils
            val tendrilL = Offset(sproutTop.x - 8f * sproutFactor, sproutTop.y + 4f * sproutFactor)
            val tendrilR = Offset(sproutTop.x + 8f * sproutFactor, sproutTop.y + 4f * sproutFactor)
            drawLine(
                color = leafColor.copy(alpha = alpha),
                start = sproutTop,
                end = tendrilL,
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = leafColor.copy(alpha = alpha),
                start = sproutTop,
                end = tendrilR,
                strokeWidth = 2f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = tipHighlight.copy(alpha = alpha),
                radius = 2.8f * sproutFactor,
                center = sproutTop
            )
        }
        "tree_default" -> {
            // Emerald Oak sapling with broad rounded green sprout leaves
            val leafLen = 10f * sproutFactor
            val leafWid = 7.5f * sproutFactor
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x - leafLen - 1f, sproutTop.y - leafWid * 0.55f),
                size = Size(leafLen, leafWid)
            )
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x + 1f, sproutTop.y - leafWid * 0.55f),
                size = Size(leafLen, leafWid)
            )
            drawOval(
                color = tipHighlight.copy(alpha = alpha * 0.9f),
                topLeft = Offset(sproutTop.x - 4f * sproutFactor, sproutTop.y - 6f * sproutFactor),
                size = Size(8f * sproutFactor, 6.5f * sproutFactor)
            )
        }
        "tree_birch" -> {
            // Slender silver-barked sprout with serrated teardrop silver-green leaves
            val leafLen = 9f * sproutFactor
            val leafWid = 5.5f * sproutFactor
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x - leafLen - 1f, sproutTop.y - leafWid * 0.65f),
                size = Size(leafLen, leafWid)
            )
            drawOval(
                color = tipHighlight.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x + 1f, sproutTop.y - leafWid * 0.75f),
                size = Size(leafLen, leafWid)
            )
        }
        "tree_scarlet" -> {
            // Flame-tipped crimson sprout
            val flameBud = Path().apply {
                moveTo(sproutTop.x, sproutTop.y - 10f * sproutFactor)
                cubicTo(
                    sproutTop.x + 7f * sproutFactor, sproutTop.y - 4f * sproutFactor,
                    sproutTop.x + 6f * sproutFactor, sproutTop.y + 3f * sproutFactor,
                    sproutTop.x, sproutTop.y + 4f * sproutFactor
                )
                cubicTo(
                    sproutTop.x - 6f * sproutFactor, sproutTop.y + 3f * sproutFactor,
                    sproutTop.x - 7f * sproutFactor, sproutTop.y - 4f * sproutFactor,
                    sproutTop.x, sproutTop.y - 10f * sproutFactor
                )
                close()
            }
            drawPath(flameBud, color = leafColor.copy(alpha = alpha))
        }
        else -> {
            // Rounded cotyledons for mystic, blossom, spirit
            val leafLen = 9f * sproutFactor
            val leafWid = 6f * sproutFactor
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x - leafLen, sproutTop.y - leafWid * 0.5f),
                size = Size(leafLen, leafWid)
            )
            drawOval(
                color = leafColor.copy(alpha = alpha),
                topLeft = Offset(sproutTop.x, sproutTop.y - leafWid * 0.5f),
                size = Size(leafLen, leafWid)
            )
            drawCircle(
                color = tipHighlight.copy(alpha = alpha),
                radius = 3.0f * sproutFactor,
                center = sproutTop
            )
        }
    }

    // Withered ground litter if interrupted during sprout
    if (isWithered) {
        val litterColor = palette.witherFoliage.copy(alpha = alpha * 0.8f)
        drawCircle(color = litterColor, radius = 2.0f, center = Offset(centerX - 8f, groundY + 2f))
        drawCircle(color = litterColor, radius = 1.8f, center = Offset(centerX + 9f, groundY + 3f))
    }
}

/**
 * Stage 3, 4, 5: Living Species Above Ground Tree.
 * Tailored botanical growth architectures for Pine, Sakura, Golden, Autumn, Moonlight, Mystic, Blossom, Spirit.
 */
private fun DrawScope.drawLivingSpeciesTreeAboveGround(
    treeId: String,
    centerX: Float,
    groundY: Float,
    width: Float,
    height: Float,
    progress: Float,
    wind: Float,
    glow: Float,
    params: TreeGenParams,
    isNight: Boolean,
    isPaused: Boolean,
    palette: com.example.domain.tree.TreeVisualPalette,
    isWithered: Boolean
) {
    val growthFraction = ((progress - 0.25f) / 0.75f).coerceIn(0.08f, 1.0f)
    val maxTreeHeight = height * 0.46f
    val currentHeight = maxTreeHeight * growthFraction

    val stemWoodProgress = ((progress - 0.38f) / 0.55f).coerceIn(0f, 1f)
    val activeBarkColor = if (isWithered) palette.witherBark else lerpColor(palette.barkTender, palette.barkTone, stemWoodProgress)
    val activeFoliageColor = if (isWithered) palette.witherFoliage else lerpColor(palette.secondaryFoliage, palette.primaryFoliage, stemWoodProgress)
    val foliageHighlight = if (isWithered) palette.witherFoliage else palette.foliageHighlight

    val trunkBaseWidth = 4f + (14f * stemWoodProgress)
    val droop = if (isWithered) 12f * growthFraction else 0f

    // Scatter withered leaves/petals/needles on the ground mound anchor
    if (isWithered) {
        drawWitheredGroundLitter(centerX, groundY, treeId, palette)
    }

    // Trunk top coordinates with organic curvature and wind sway
    val topWindOffset = wind * (currentHeight * 0.08f)
    val curveOffset = params.stemCurveFactor * currentHeight
    val trunkTop = Offset(centerX + curveOffset + topWindOffset, groundY - currentHeight + droop)
    val trunkControl = Offset(centerX + (curveOffset * 0.4f) + (topWindOffset * 0.4f), groundY - (currentHeight * 0.55f) + droop * 0.5f)

    // 1. Draw Main Trunk
    val trunkPath = Path().apply {
        moveTo(centerX - trunkBaseWidth / 2f, groundY)
        quadraticTo(
            trunkControl.x - (trunkBaseWidth * 0.35f), trunkControl.y,
            trunkTop.x - (trunkBaseWidth * 0.15f), trunkTop.y
        )
        lineTo(trunkTop.x + (trunkBaseWidth * 0.15f), trunkTop.y)
        quadraticTo(
            trunkControl.x + (trunkBaseWidth * 0.35f), trunkControl.y,
            centerX + trunkBaseWidth / 2f, groundY
        )
        close()
    }
    drawPath(trunkPath, color = activeBarkColor)

    // 2. Early Young Plant Cotyledon Leaves (28% to 52%)
    if (progress in 0.28f..0.55f && !isWithered) {
        val cotyledonProgress = ((progress - 0.28f) / 0.24f).coerceIn(0f, 1f)
        drawCotyledonLeaves(
            stemTip = trunkTop,
            growth = cotyledonProgress,
            wind = wind,
            color = activeFoliageColor
        )
    }

    // 3. Species-Specific Architecture for Branches and Canopies
    when (treeId) {
        "tree_default" -> {
            // Broad Emerald Oak early branching and organic canopy lobes (no triangles)
            if (progress > 0.46f) {
                val tier1 = ((progress - 0.46f) / 0.34f).coerceIn(0f, 1f)
                val boughY = groundY - (currentHeight * 0.46f) + droop
                drawOakBranchWithLobes(Offset(centerX, boughY), currentHeight * 0.36f * tier1, -46f, wind, activeBarkColor, activeFoliageColor, tier1, true)
                drawOakBranchWithLobes(Offset(centerX, boughY), currentHeight * 0.35f * tier1, 44f, wind, activeBarkColor, activeFoliageColor, tier1, false)
            }
            if (progress > 0.58f) {
                val crownGrowth = ((progress - 0.58f) / 0.42f).coerceIn(0f, 1f)
                drawCanopyCrown(trunkTop, crownGrowth * 1.1f, wind, activeFoliageColor, foliageHighlight, glow)
            }
        }
        "tree_sakura" -> {
            // Spreading weeping cherry boughs laden with soft pink blossom clouds
            if (progress > 0.45f) {
                val tier1Growth = ((progress - 0.45f) / 0.35f).coerceIn(0f, 1f)
                val boughY = groundY - (currentHeight * 0.46f) + droop
                // Left spreading cherry bough
                drawCherryBoughWithBlossoms(
                    origin = Offset(centerX - 2f, boughY),
                    length = (currentHeight * 0.42f) * tier1Growth,
                    angleDeg = -52f,
                    wind = wind,
                    barkColor = activeBarkColor,
                    foliageColor = activeFoliageColor,
                    highlightColor = foliageHighlight,
                    scale = tier1Growth,
                    isLeft = true,
                    isWithered = isWithered
                )
                // Right spreading cherry bough
                drawCherryBoughWithBlossoms(
                    origin = Offset(centerX + 2f, boughY),
                    length = (currentHeight * 0.40f) * tier1Growth,
                    angleDeg = 50f,
                    wind = wind,
                    barkColor = activeBarkColor,
                    foliageColor = activeFoliageColor,
                    highlightColor = foliageHighlight,
                    scale = tier1Growth,
                    isLeft = false,
                    isWithered = isWithered
                )
            }
            if (progress > 0.65f) {
                val tier2Growth = ((progress - 0.65f) / 0.35f).coerceIn(0f, 1f)
                val bough2Y = groundY - (currentHeight * 0.72f) + droop
                drawCherryBoughWithBlossoms(
                    origin = Offset(centerX, bough2Y),
                    length = (currentHeight * 0.32f) * tier2Growth,
                    angleDeg = -38f,
                    wind = wind,
                    barkColor = activeBarkColor,
                    foliageColor = activeFoliageColor,
                    highlightColor = foliageHighlight,
                    scale = tier2Growth,
                    isLeft = true,
                    isWithered = isWithered
                )
                drawCherryBoughWithBlossoms(
                    origin = Offset(centerX, bough2Y),
                    length = (currentHeight * 0.30f) * tier2Growth,
                    angleDeg = 36f,
                    wind = wind,
                    barkColor = activeBarkColor,
                    foliageColor = activeFoliageColor,
                    highlightColor = foliageHighlight,
                    scale = tier2Growth,
                    isLeft = false,
                    isWithered = isWithered
                )
            }
            // Sakura Crown Blossoms
            if (progress > 0.58f) {
                val crownGrowth = ((progress - 0.58f) / 0.42f).coerceIn(0f, 1f)
                drawCherryCrownCanopy(
                    topCenter = trunkTop,
                    scale = crownGrowth,
                    wind = wind,
                    foliageColor = activeFoliageColor,
                    highlightColor = foliageHighlight,
                    isWithered = isWithered,
                    glow = glow
                )
            }
        }
        "tree_golden" -> {
            // Stately broad golden oak canopy
            if (progress > 0.48f) {
                val tier1 = ((progress - 0.48f) / 0.32f).coerceIn(0f, 1f)
                val boughY = groundY - (currentHeight * 0.44f) + droop
                drawOakBranchWithLobes(Offset(centerX, boughY), currentHeight * 0.38f * tier1, -44f, wind, activeBarkColor, activeFoliageColor, tier1, true)
                drawOakBranchWithLobes(Offset(centerX, boughY), currentHeight * 0.36f * tier1, 42f, wind, activeBarkColor, activeFoliageColor, tier1, false)
            }
            if (progress > 0.60f) {
                val crownGrowth = ((progress - 0.60f) / 0.40f).coerceIn(0f, 1f)
                drawCanopyCrown(trunkTop, crownGrowth * 1.15f, wind, activeFoliageColor, foliageHighlight, glow)
            }
        }
        "tree_autumn" -> {
            // Dynamic angular maple branching with rich crimson/amber clusters
            if (progress > 0.48f) {
                val tier1 = ((progress - 0.48f) / 0.32f).coerceIn(0f, 1f)
                val boughY = groundY - (currentHeight * 0.45f) + droop
                drawBranchWithFoliage(Offset(centerX, boughY), currentHeight * 0.38f * tier1, -48f, wind, activeBarkColor, activeFoliageColor, tier1, true)
                drawBranchWithFoliage(Offset(centerX, boughY), currentHeight * 0.35f * tier1, 46f, wind, activeBarkColor, activeFoliageColor, tier1, false)
            }
            if (progress > 0.68f) {
                val tier2 = ((progress - 0.68f) / 0.30f).coerceIn(0f, 1f)
                val boughY = groundY - (currentHeight * 0.70f) + droop
                drawBranchWithFoliage(Offset(centerX, boughY), currentHeight * 0.28f * tier2, -34f, wind, activeBarkColor, activeFoliageColor, tier2, true)
                drawBranchWithFoliage(Offset(centerX, boughY), currentHeight * 0.26f * tier2, 36f, wind, activeBarkColor, activeFoliageColor, tier2, false)
            }
            if (progress > 0.60f) {
                val crownGrowth = ((progress - 0.60f) / 0.40f).coerceIn(0f, 1f)
                drawCanopyCrown(trunkTop, crownGrowth, wind, activeFoliageColor, foliageHighlight, glow)
            }
        }
        "tree_moonlight" -> {
            // Weeping willow branches cascading downward in luminous ribbons
            if (progress > 0.48f) {
                val tierGrowth = ((progress - 0.48f) / 0.40f).coerceIn(0f, 1f)
                val willowBoughY = groundY - (currentHeight * 0.65f) + droop
                drawWeepingWillowStrands(
                    trunkTop = Offset(centerX, willowBoughY),
                    length = (currentHeight * 0.40f) * tierGrowth,
                    wind = wind,
                    color = activeFoliageColor,
                    highlight = foliageHighlight,
                    isWithered = isWithered
                )
            }
            if (progress > 0.60f) {
                val crownGrowth = ((progress - 0.60f) / 0.40f).coerceIn(0f, 1f)
                drawCanopyCrown(trunkTop, crownGrowth * 0.95f, wind, activeFoliageColor, foliageHighlight, glow)
            }
        }
        else -> {
            // Classic branching architecture for mystic, blossom, spirit
            if (progress > 0.50f) {
                val tier1Growth = ((progress - 0.50f) / 0.30f).coerceIn(0f, 1f)
                val b1Origin = Offset(centerX + (curveOffset * 0.35f), groundY - (currentHeight * 0.42f) + droop)
                drawBranchWithFoliage(b1Origin, (currentHeight * 0.36f) * tier1Growth, -42f + params.branchAngleOffset, wind * 0.6f, activeBarkColor, activeFoliageColor, tier1Growth, true)
                drawBranchWithFoliage(b1Origin.copy(x = b1Origin.x + 2f), (currentHeight * 0.34f) * tier1Growth, 40f - params.branchAngleOffset, wind * 0.6f, activeBarkColor, activeFoliageColor, tier1Growth, false)
            }
            if (progress > 0.70f) {
                val tier2Growth = ((progress - 0.70f) / 0.24f).coerceIn(0f, 1f)
                val b2Origin = Offset(centerX + (curveOffset * 0.65f), groundY - (currentHeight * 0.68f) + droop)
                drawBranchWithFoliage(b2Origin, (currentHeight * 0.30f) * tier2Growth, -34f + params.branchAngleOffset * 0.5f, wind * 0.8f, activeBarkColor, activeFoliageColor, tier2Growth, true)
                drawBranchWithFoliage(b2Origin.copy(x = b2Origin.x + 1f), (currentHeight * 0.28f) * tier2Growth, 36f - params.branchAngleOffset * 0.5f, wind * 0.8f, activeBarkColor, activeFoliageColor, tier2Growth, false)
            }
            if (progress > 0.62f) {
                val crownGrowth = ((progress - 0.62f) / 0.38f).coerceIn(0f, 1f)
                drawCanopyCrown(trunkTop, crownGrowth, wind, activeFoliageColor, foliageHighlight, glow)
            }
        }
    }
}

/**
 * Draws realistic withered leaves/petals/needles scattered on the ground mound anchor.
 */
private fun DrawScope.drawWitheredGroundLitter(
    centerX: Float,
    groundY: Float,
    treeId: String,
    palette: com.example.domain.tree.TreeVisualPalette
) {
    val litterColor = palette.witherFoliage.copy(alpha = 0.78f)
    when (treeId) {
        "tree_sakura" -> {
            // Withered cherry blossom petals on ground
            drawOval(color = litterColor, topLeft = Offset(centerX - 24f, groundY + 2f), size = Size(6f, 4f))
            drawOval(color = litterColor, topLeft = Offset(centerX + 18f, groundY + 4f), size = Size(5f, 3.5f))
            drawOval(color = litterColor, topLeft = Offset(centerX - 10f, groundY + 6f), size = Size(6.5f, 4.2f))
            drawOval(color = litterColor, topLeft = Offset(centerX + 28f, groundY + 3f), size = Size(5.5f, 3.8f))
        }
        "tree_default" -> {
            // Fallen dry pine needles
            drawLine(color = litterColor, start = Offset(centerX - 20f, groundY + 3f), end = Offset(centerX - 12f, groundY + 4f), strokeWidth = 1.6f)
            drawLine(color = litterColor, start = Offset(centerX + 14f, groundY + 2f), end = Offset(centerX + 22f, groundY + 5f), strokeWidth = 1.6f)
            drawLine(color = litterColor, start = Offset(centerX - 6f, groundY + 6f), end = Offset(centerX + 2f, groundY + 7f), strokeWidth = 1.6f)
        }
        else -> {
            // Generic fallen dry leaves
            drawCircle(color = litterColor, radius = 3.2f, center = Offset(centerX - 18f, groundY + 3f))
            drawCircle(color = litterColor, radius = 2.8f, center = Offset(centerX + 20f, groundY + 4f))
            drawCircle(color = litterColor, radius = 2.5f, center = Offset(centerX - 8f, groundY + 6f))
            drawCircle(color = litterColor, radius = 3.0f, center = Offset(centerX + 11f, groundY + 5f))
        }
    }
}

/**
 * Draws Sakura-specific sweeping cherry boughs with delicate blossom clouds and petal accents.
 */
private fun DrawScope.drawCherryBoughWithBlossoms(
    origin: Offset,
    length: Float,
    angleDeg: Float,
    wind: Float,
    barkColor: Color,
    foliageColor: Color,
    highlightColor: Color,
    scale: Float,
    isLeft: Boolean,
    isWithered: Boolean
) {
    if (length <= 2f) return
    val rad = (angleDeg * PI / 180f).toFloat()
    val tipX = origin.x + sin(rad) * length + wind * 0.5f
    val tipY = origin.y - cos(rad) * length
    val tip = Offset(tipX, tipY)

    // Winding cherry branch
    drawLine(
        color = barkColor,
        start = origin,
        end = tip,
        strokeWidth = (2.6f * scale).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )

    if (scale > 0.22f) {
        val blossomRadius = (16f * scale).coerceAtLeast(4f)
        // Main soft pink blossom cloud
        drawCircle(
            color = foliageColor.copy(alpha = if (isWithered) 0.85f else 0.92f),
            radius = blossomRadius,
            center = tip
        )
        // Secondary delicate blossom lobe
        val offX = if (isLeft) -4f else 4f
        drawCircle(
            color = foliageColor.copy(alpha = 0.78f),
            radius = blossomRadius * 0.75f,
            center = Offset(tip.x + offX, tip.y - 3f)
        )
        // Cherry blossom highlight petals
        if (!isWithered && scale > 0.50f) {
            drawCircle(
                color = highlightColor.copy(alpha = 0.85f),
                radius = blossomRadius * 0.38f,
                center = Offset(tip.x + (if (isLeft) -2f else 2f), tip.y - 2f)
            )
        }
    }
}

/**
 * Draws the Sakura crown canopy: lush cherry blossom domes with petal clusters.
 */
private fun DrawScope.drawCherryCrownCanopy(
    topCenter: Offset,
    scale: Float,
    wind: Float,
    foliageColor: Color,
    highlightColor: Color,
    isWithered: Boolean,
    glow: Float
) {
    val baseRadius = 26f * scale
    // Primary central cherry blossom cloud
    drawCircle(
        color = foliageColor,
        radius = baseRadius,
        center = Offset(topCenter.x + wind * 0.5f, topCenter.y - baseRadius * 0.35f)
    )
    // Left cherry lobe
    drawCircle(
        color = foliageColor.copy(alpha = 0.90f),
        radius = baseRadius * 0.82f,
        center = Offset(topCenter.x - baseRadius * 0.60f + wind * 0.4f, topCenter.y - baseRadius * 0.15f)
    )
    // Right cherry lobe
    drawCircle(
        color = foliageColor.copy(alpha = 0.90f),
        radius = baseRadius * 0.82f,
        center = Offset(topCenter.x + baseRadius * 0.60f + wind * 0.4f, topCenter.y - baseRadius * 0.15f)
    )
    // Sun-kissed cherry blossom top
    drawCircle(
        color = highlightColor.copy(alpha = if (isWithered) 0.35f else 0.75f),
        radius = baseRadius * 0.55f,
        center = Offset(topCenter.x + wind * 0.6f, topCenter.y - baseRadius * 0.70f)
    )
    // Mature radiant vitality glow
    if (scale >= 0.95f && !isWithered) {
        drawCircle(
            color = highlightColor.copy(alpha = 0.22f * glow),
            radius = baseRadius * 1.55f,
            center = Offset(topCenter.x + wind * 0.5f, topCenter.y - baseRadius * 0.35f)
        )
    }
}

/**
 * Draws sturdy oak branch with broad lobed golden foliage.
 */
private fun DrawScope.drawOakBranchWithLobes(
    origin: Offset,
    length: Float,
    angleDeg: Float,
    wind: Float,
    barkColor: Color,
    foliageColor: Color,
    scale: Float,
    isLeft: Boolean
) {
    if (length <= 2f) return
    val rad = (angleDeg * PI / 180f).toFloat()
    val tipX = origin.x + sin(rad) * length + wind * 0.4f
    val tipY = origin.y - cos(rad) * length
    val tip = Offset(tipX, tipY)

    drawLine(color = barkColor, start = origin, end = tip, strokeWidth = (3.0f * scale).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    if (scale > 0.25f) {
        val r = (18f * scale).coerceAtLeast(5f)
        drawCircle(color = foliageColor.copy(alpha = 0.92f), radius = r, center = tip)
        val offX = if (isLeft) -5f else 5f
        drawCircle(color = foliageColor.copy(alpha = 0.80f), radius = r * 0.80f, center = Offset(tip.x + offX, tip.y - 3f))
    }
}

/**
 * Draws cascading weeping willow strands for the Moonlight Tree.
 */
private fun DrawScope.drawWeepingWillowStrands(
    trunkTop: Offset,
    length: Float,
    wind: Float,
    color: Color,
    highlight: Color,
    isWithered: Boolean
) {
    val strandCount = 6
    for (i in 0 until strandCount) {
        val xOffset = (-24f + (i * 9.6f)) + wind * 2f
        val startPt = Offset(trunkTop.x + xOffset, trunkTop.y)
        val endPt = Offset(trunkTop.x + xOffset + wind * 4f, trunkTop.y + length + (i % 2) * 8f)
        drawLine(
            color = if (isWithered) color.copy(alpha = 0.6f) else highlight.copy(alpha = 0.80f),
            start = startPt,
            end = endPt,
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Draws species-specific ambient airborne particles around mature healthy trees.
 */
private fun DrawScope.drawSpeciesAmbientParticles(
    treeId: String,
    centerX: Float,
    treeTopY: Float,
    sporeFactor: Float,
    phase: Float,
    isNight: Boolean,
    palette: com.example.domain.tree.TreeVisualPalette
) {
    when (treeId) {
        "tree_love" -> {
            drawAmbientLovePetals(
                centerX = centerX,
                treeTopY = treeTopY,
                sporeFactor = sporeFactor,
                phase = phase,
                isNight = isNight,
                color = palette.customParticleColor ?: Color(0xFFFF4081)
            )
        }
        "tree_sakura" -> {
            // Floating soft pink sakura blossom petals
            val petalColor = palette.customParticleColor ?: Color(0xFFF8BBD0)
            for (i in 0..8) {
                val angle = (i * 42f) + (phase * 26f)
                val rad = (angle * PI / 180f).toFloat()
                val dist = 34f + (i * 9f) * sporeFactor
                val px = centerX + cos(rad) * dist
                val py = treeTopY + sin(rad) * (dist * 0.60f) - (sporeFactor * 12f)
                drawOval(
                    color = petalColor.copy(alpha = 0.82f),
                    topLeft = Offset(px - 3.5f, py - 2.5f),
                    size = Size(7f, 5f)
                )
            }
        }
        "tree_autumn" -> {
            // Drifting multi-toned autumn leaves
            val colors = listOf(Color(0xFFD84315), Color(0xFFEF6C00), Color(0xFFFFB300))
            for (i in 0..7) {
                val angle = (i * 45f) + (phase * 22f)
                val rad = (angle * PI / 180f).toFloat()
                val dist = 32f + (i * 10f) * sporeFactor
                val px = centerX + cos(rad) * dist
                val py = treeTopY + sin(rad) * (dist * 0.65f) - (sporeFactor * 10f)
                drawOval(
                    color = colors[i % colors.size].copy(alpha = 0.85f),
                    topLeft = Offset(px - 3.8f, py - 2.8f),
                    size = Size(7.6f, 5.6f)
                )
            }
        }
        else -> {
            drawAmbientPollenSpores(
                centerX = centerX,
                treeTopY = treeTopY,
                sporeFactor = sporeFactor,
                phase = phase,
                isNight = isNight,
                customColor = palette.customParticleColor
            )
        }
    }
}

/**
 * Draws procedural root network branching downward through the soil.
 */
private fun DrawScope.drawProceduralRoots(
    centerX: Float,
    groundY: Float,
    growth: Float,
    isNight: Boolean
) {
    val rootColor = if (isNight) Color(0xFFB09B82) else Color(0xFFD7CCC8)
    val rootAlpha = growth.coerceIn(0.2f, 0.85f)

    // Taproot (main deep root)
    val taprootDepth = 55f * growth
    val taprootPath = Path().apply {
        moveTo(centerX, groundY + 4f)
        cubicTo(
            centerX + 3f, groundY + taprootDepth * 0.35f,
            centerX - 2f, groundY + taprootDepth * 0.70f,
            centerX + 1f, groundY + taprootDepth
        )
    }
    drawPath(
        path = taprootPath,
        color = rootColor.copy(alpha = rootAlpha),
        style = Stroke(width = 2.4f * growth.coerceAtLeast(0.4f), cap = StrokeCap.Round)
    )

    // Lateral Root 1 (Left spreading)
    if (growth > 0.25f) {
        val lat1Growth = ((growth - 0.25f) / 0.65f).coerceIn(0f, 1f)
        val lat1Path = Path().apply {
            moveTo(centerX - 1f, groundY + taprootDepth * 0.30f)
            cubicTo(
                centerX - 12f * lat1Growth, groundY + taprootDepth * 0.42f,
                centerX - 22f * lat1Growth, groundY + taprootDepth * 0.60f,
                centerX - 28f * lat1Growth, groundY + taprootDepth * 0.75f
            )
        }
        drawPath(
            path = lat1Path,
            color = rootColor.copy(alpha = rootAlpha * 0.8f),
            style = Stroke(width = 1.6f, cap = StrokeCap.Round)
        )
    }

    // Lateral Root 2 (Right spreading)
    if (growth > 0.40f) {
        val lat2Growth = ((growth - 0.40f) / 0.55f).coerceIn(0f, 1f)
        val lat2Path = Path().apply {
            moveTo(centerX + 1f, groundY + taprootDepth * 0.45f)
            cubicTo(
                centerX + 10f * lat2Growth, groundY + taprootDepth * 0.55f,
                centerX + 18f * lat2Growth, groundY + taprootDepth * 0.72f,
                centerX + 26f * lat2Growth, groundY + taprootDepth * 0.85f
            )
        }
        drawPath(
            path = lat2Path,
            color = rootColor.copy(alpha = rootAlpha * 0.8f),
            style = Stroke(width = 1.4f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Draws embryonic cotyledon seedling leaves at the shoot tip.
 */
private fun DrawScope.drawCotyledonLeaves(
    stemTip: Offset,
    growth: Float,
    wind: Float,
    color: Color
) {
    val leafLen = 14f * growth
    val leafWid = 9f * growth

    val leftCenter = Offset(stemTip.x - leafLen * 0.7f + wind, stemTip.y - leafLen * 0.3f)
    drawOval(
        color = color,
        topLeft = Offset(leftCenter.x - leafWid / 2f, leftCenter.y - leafWid / 2f),
        size = Size(leafLen, leafWid)
    )

    val rightCenter = Offset(stemTip.x + leafLen * 0.7f + wind, stemTip.y - leafLen * 0.3f)
    drawOval(
        color = color,
        topLeft = Offset(rightCenter.x - leafWid / 2f, rightCenter.y - leafWid / 2f),
        size = Size(leafLen, leafWid)
    )
}

/**
 * Draws a tapering branch with organic leaf clusters attached at its extremity.
 */
private fun DrawScope.drawBranchWithFoliage(
    origin: Offset,
    length: Float,
    angleDeg: Float,
    wind: Float,
    barkColor: Color,
    foliageColor: Color,
    leafScale: Float,
    isLeft: Boolean
) {
    if (length <= 2f) return

    val rad = (angleDeg * PI / 180f).toFloat()
    val tipX = origin.x + sin(rad) * length + wind
    val tipY = origin.y - cos(rad) * length
    val tip = Offset(tipX, tipY)

    drawLine(
        color = barkColor,
        start = origin,
        end = tip,
        strokeWidth = (2.8f * leafScale).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )

    if (leafScale > 0.25f) {
        val clusterRadius = (16f * leafScale).coerceAtLeast(4f)
        drawCircle(
            color = foliageColor.copy(alpha = 0.90f),
            radius = clusterRadius,
            center = tip
        )
        val offsetDir = if (isLeft) -4f else 4f
        drawCircle(
            color = foliageColor.copy(alpha = 0.75f),
            radius = clusterRadius * 0.75f,
            center = Offset(tip.x + offsetDir, tip.y - 4f)
        )
    }
}

/**
 * Draws the lush crown canopy at the peak of the tree.
 */
private fun DrawScope.drawCanopyCrown(
    topCenter: Offset,
    scale: Float,
    wind: Float,
    color: Color,
    highlightColor: Color,
    glow: Float
) {
    val baseRadius = 24f * scale

    drawCircle(
        color = color,
        radius = baseRadius,
        center = Offset(topCenter.x + wind * 0.5f, topCenter.y - baseRadius * 0.4f)
    )

    drawCircle(
        color = color.copy(alpha = 0.92f),
        radius = baseRadius * 0.85f,
        center = Offset(topCenter.x - baseRadius * 0.65f + wind * 0.4f, topCenter.y - baseRadius * 0.2f)
    )

    drawCircle(
        color = color.copy(alpha = 0.92f),
        radius = baseRadius * 0.85f,
        center = Offset(topCenter.x + baseRadius * 0.65f + wind * 0.4f, topCenter.y - baseRadius * 0.2f)
    )

    drawCircle(
        color = highlightColor.copy(alpha = 0.75f),
        radius = baseRadius * 0.60f,
        center = Offset(topCenter.x + wind * 0.6f, topCenter.y - baseRadius * 0.75f)
    )

    if (scale >= 0.95f) {
        drawCircle(
            color = highlightColor.copy(alpha = 0.22f * glow),
            radius = baseRadius * 1.55f,
            center = Offset(topCenter.x + wind * 0.5f, topCenter.y - baseRadius * 0.4f)
        )
    }
}

/**
 * Draws delicate ambient pollen/spore particles floating around mature tree.
 */
private fun DrawScope.drawAmbientPollenSpores(
    centerX: Float,
    treeTopY: Float,
    sporeFactor: Float,
    phase: Float,
    isNight: Boolean,
    customColor: Color? = null
) {
    val sporeColor = if (customColor != null && customColor != Color.Unspecified) {
        customColor.copy(alpha = 0.70f)
    } else if (isNight) {
        Color(0x99B8F8D3)
    } else {
        Color(0x99FFD54F)
    }
    for (i in 0..7) {
        val angle = (i * 45f) + (phase * 20f)
        val rad = (angle * PI / 180f).toFloat()
        val dist = 32f + (i * 9f) * sporeFactor
        val sx = centerX + cos(rad) * dist
        val sy = treeTopY + sin(rad) * (dist * 0.65f) - (sporeFactor * 12f)
        drawCircle(
            color = sporeColor,
            radius = 1.8f + (i % 2),
            center = Offset(sx, sy)
        )
    }
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * f,
        green = start.green + (end.green - start.green) * f,
        blue = start.blue + (end.blue - start.blue) * f,
        alpha = start.alpha + (end.alpha - start.alpha) * f
    )
}

/**
 * Stage 1: Love Seed — A special romantic seed with heart-tapered contours and soft inner glow.
 */
private fun DrawScope.drawGerminatingLoveSeed(
    centerX: Float,
    groundY: Float,
    progress: Float,
    glowPulse: Float,
    alpha: Float,
    isNight: Boolean,
    palette: com.example.domain.tree.TreeVisualPalette
) {
    val seedColor = if (isNight) palette.seedColor.copy(alpha = 0.9f) else palette.seedColor
    val glowColor = palette.seedGlow

    val seedTwitch = if (progress in 0.05f..0.18f) sin(progress * 80f) * 1.5f else 0f
    val seedCenter = Offset(centerX + seedTwitch, groundY - 4f)
    val seedRadiusX = 10f
    val seedRadiusY = 14f

    // Soft romantic vitality aura
    if (progress > 0.04f) {
        val auraAlpha = ((progress - 0.04f) / 0.20f).coerceIn(0f, 1f) * 0.40f * alpha
        drawCircle(
            color = glowColor.copy(alpha = auraAlpha),
            radius = seedRadiusY * 2.4f * glowPulse,
            center = seedCenter
        )
    }

    // Heart-contoured seed coat
    val seedPath = Path().apply {
        moveTo(seedCenter.x, seedCenter.y + seedRadiusY * 0.85f)
        // Left lobe curve
        cubicTo(
            seedCenter.x - seedRadiusX * 1.2f, seedCenter.y + seedRadiusY * 0.3f,
            seedCenter.x - seedRadiusX * 1.1f, seedCenter.y - seedRadiusY * 0.8f,
            seedCenter.x, seedCenter.y - seedRadiusY * 0.4f
        )
        // Right lobe curve
        cubicTo(
            seedCenter.x + seedRadiusX * 1.1f, seedCenter.y - seedRadiusY * 0.8f,
            seedCenter.x + seedRadiusX * 1.2f, seedCenter.y + seedRadiusY * 0.3f,
            seedCenter.x, seedCenter.y + seedRadiusY * 0.85f
        )
        close()
    }
    drawPath(seedPath, color = seedColor.copy(alpha = alpha))

    // Delicate fissure of inner pink-rose life (8% - 30%)
    if (progress > 0.08f) {
        val crackProgress = ((progress - 0.08f) / 0.18f).coerceIn(0f, 1f)
        val crackPath = Path().apply {
            moveTo(seedCenter.x, seedCenter.y - seedRadiusY * 0.35f)
            lineTo(seedCenter.x - 2f, seedCenter.y - seedRadiusY * 0.05f)
            lineTo(seedCenter.x + 2f, seedCenter.y + seedRadiusY * 0.25f)
            lineTo(seedCenter.x, seedCenter.y + seedRadiusY * 0.65f * crackProgress)
        }
        drawPath(
            path = crackPath,
            color = palette.foliageHighlight.copy(alpha = alpha),
            style = Stroke(width = 2.2f, cap = StrokeCap.Round)
        )
    }
}

/**
 * Organic growth engine for the Tree of LOVE (tree_love).
 * Branches, foliage, and canopy naturally grow into a magnificent, large heart ♥.
 */
private fun DrawScope.drawLivingLoveTreeAboveGround(
    centerX: Float,
    groundY: Float,
    width: Float,
    height: Float,
    progress: Float,
    wind: Float,
    glow: Float,
    params: TreeGenParams,
    isNight: Boolean,
    palette: com.example.domain.tree.TreeVisualPalette,
    isWithered: Boolean
) {
    val growthFraction = ((progress - 0.28f) / 0.72f).coerceIn(0.08f, 1.0f)
    val maxTreeHeight = height * 0.50f
    val currentHeight = maxTreeHeight * growthFraction

    // Bark and Foliage color transitions
    val stemWoodProgress = ((progress - 0.42f) / 0.52f).coerceIn(0f, 1f)
    val barkColor = if (isWithered) palette.witherBark else lerpColor(palette.barkTender, palette.barkTone, stemWoodProgress)
    val foliageBase = if (isWithered) palette.witherFoliage else lerpColor(palette.secondaryFoliage, palette.primaryFoliage, stemWoodProgress)
    val foliageHighlight = if (isWithered) Color(0xFF5D4037) else palette.foliageHighlight
    val deepShadowFoliage = if (isWithered) Color(0xFF3E2723) else Color(0xFF880E4F)

    // Fallen withered petals on soil if interrupted
    if (isWithered) {
        val dryPetalColor = palette.witherFoliage.copy(alpha = 0.75f)
        drawCircle(color = dryPetalColor, radius = 3.5f, center = Offset(centerX - 16f, groundY + 3f))
        drawCircle(color = dryPetalColor, radius = 3.0f, center = Offset(centerX + 22f, groundY + 5f))
        drawCircle(color = dryPetalColor, radius = 2.8f, center = Offset(centerX - 8f, groundY + 7f))
        drawCircle(color = dryPetalColor, radius = 3.2f, center = Offset(centerX + 12f, groundY + 4f))
    }

    // Stage 2: Love Sprout (progress 28% to 42%)
    if (progress <= 0.42f) {
        val sproutGrowth = ((progress - 0.28f) / 0.14f).coerceIn(0f, 1f)
        val sproutH = 34f * sproutGrowth
        val sway = wind * 0.5f

        // Tender twin curving shoots that arch toward each other like an embryonic baby heart
        val leftShoot = Path().apply {
            moveTo(centerX - 2f, groundY)
            cubicTo(
                centerX - 10f * sproutGrowth + sway, groundY - sproutH * 0.4f,
                centerX - 12f * sproutGrowth + sway, groundY - sproutH * 0.85f,
                centerX - 1f + sway, groundY - sproutH
            )
        }
        val rightShoot = Path().apply {
            moveTo(centerX + 2f, groundY)
            cubicTo(
                centerX + 10f * sproutGrowth + sway, groundY - sproutH * 0.4f,
                centerX + 12f * sproutGrowth + sway, groundY - sproutH * 0.85f,
                centerX + 1f + sway, groundY - sproutH
            )
        }
        val sproutStroke = if (isWithered) 2.0f else 2.6f
        drawPath(leftShoot, color = barkColor, style = Stroke(width = sproutStroke, cap = StrokeCap.Round))
        drawPath(rightShoot, color = barkColor, style = Stroke(width = sproutStroke, cap = StrokeCap.Round))

        // Baby rose leaves at shoot tips
        val leafSize = (8f * sproutGrowth).coerceAtLeast(2f)
        val leftTip = Offset(centerX - 1f + sway, groundY - sproutH)
        val rightTip = Offset(centerX + 1f + sway, groundY - sproutH)

        val droopOffset = if (isWithered) 6f else 0f
        drawOval(
            color = foliageBase,
            topLeft = Offset(leftTip.x - leafSize * 1.2f, leftTip.y - leafSize * 0.5f + droopOffset),
            size = Size(leafSize * 1.4f, leafSize * 0.9f)
        )
        drawOval(
            color = foliageBase,
            topLeft = Offset(rightTip.x - leafSize * 0.2f, rightTip.y - leafSize * 0.5f + droopOffset),
            size = Size(leafSize * 1.4f, leafSize * 0.9f)
        )
        return
    }

    // Above-ground living tree structure for Stages 3, 4, 5
    val trunkBaseWidth = 5f + (14f * stemWoodProgress)
    val splitY = groundY - (currentHeight * 0.34f)
    val trunkTop = Offset(centerX + (wind * currentHeight * 0.04f), splitY)

    // 1. Natural Elegant Main Trunk
    val trunkPath = Path().apply {
        moveTo(centerX - trunkBaseWidth / 2f, groundY)
        quadraticTo(
            centerX - trunkBaseWidth * 0.35f, groundY - (currentHeight * 0.17f),
            trunkTop.x - trunkBaseWidth * 0.22f, trunkTop.y
        )
        lineTo(trunkTop.x + trunkBaseWidth * 0.22f, trunkTop.y)
        quadraticTo(
            centerX + trunkBaseWidth * 0.35f, groundY - (currentHeight * 0.17f),
            centerX + trunkBaseWidth / 2f, groundY
        )
        close()
    }
    drawPath(trunkPath, color = barkColor)

    // Branch width scaling
    val branchThick = (3.5f + (4.5f * stemWoodProgress)).coerceAtLeast(1.8f)

    // Stage 3, 4, 5: Symmetrical Heart-Forming Boughs
    // Crown center where the heart is positioned
    val heartCrownH = currentHeight * 0.66f
    val heartCrownW = (currentHeight * 0.72f).coerceAtLeast(40f)
    val heartCenterY = splitY - (heartCrownH * 0.45f)
    val heartTopY = splitY - heartCrownH
    val sway = wind * (currentHeight * 0.07f)

    // Wither droop factor: branches droop downward if session was interrupted
    val droop = if (isWithered) 12f * growthFraction else 0f

    // LEFT PRIMARY BOUGH (forms the left curve and upper left lobe of heart)
    val leftBoughPath = Path().apply {
        moveTo(trunkTop.x, trunkTop.y)
        // Curves outward wide to the left, arcs up into the top left lobe, and curls back toward top center
        cubicTo(
            centerX - heartCrownW * 0.48f + (sway * 0.6f), splitY - heartCrownH * 0.15f + droop,
            centerX - heartCrownW * 0.52f + sway, heartCenterY - heartCrownH * 0.10f + droop,
            centerX - heartCrownW * 0.25f + sway, heartTopY + (heartCrownH * 0.06f) + droop
        )
    }
    drawPath(
        path = leftBoughPath,
        color = barkColor,
        style = Stroke(width = branchThick, cap = StrokeCap.Round)
    )

    // RIGHT PRIMARY BOUGH (forms the right curve and upper right lobe of heart)
    val rightBoughPath = Path().apply {
        moveTo(trunkTop.x, trunkTop.y)
        // Curves outward wide to the right, arcs up into the top right lobe, and curls back toward top center
        cubicTo(
            centerX + heartCrownW * 0.48f + (sway * 0.6f), splitY - heartCrownH * 0.15f + droop,
            centerX + heartCrownW * 0.52f + sway, heartCenterY - heartCrownH * 0.10f + droop,
            centerX + heartCrownW * 0.25f + sway, heartTopY + (heartCrownH * 0.06f) + droop
        )
    }
    drawPath(
        path = rightBoughPath,
        color = barkColor,
        style = Stroke(width = branchThick, cap = StrokeCap.Round)
    )

    // Lower interior support branches filling the bottom "V" of the heart
    if (progress > 0.50f) {
        val innerGrowth = ((progress - 0.50f) / 0.50f).coerceIn(0f, 1f)
        val leftInner = Path().apply {
            moveTo(trunkTop.x, trunkTop.y - 2f)
            quadraticTo(
                centerX - heartCrownW * 0.22f * innerGrowth + sway * 0.4f,
                splitY - heartCrownH * 0.35f + droop,
                centerX - heartCrownW * 0.10f * innerGrowth + sway * 0.5f,
                heartCenterY + droop
            )
        }
        val rightInner = Path().apply {
            moveTo(trunkTop.x, trunkTop.y - 2f)
            quadraticTo(
                centerX + heartCrownW * 0.22f * innerGrowth + sway * 0.4f,
                splitY - heartCrownH * 0.35f + droop,
                centerX + heartCrownW * 0.10f * innerGrowth + sway * 0.5f,
                heartCenterY + droop
            )
        }
        drawPath(leftInner, color = barkColor, style = Stroke(width = branchThick * 0.7f, cap = StrokeCap.Round))
        drawPath(rightInner, color = barkColor, style = Stroke(width = branchThick * 0.7f, cap = StrokeCap.Round))
    }

    // 2. Heart Blossom Canopy
    // Sample points along an organic parametric heart curve to populate lush blossom clusters
    // Parametric heart formula:
    // x = 16 sin^3(t) / 16  [-1..1]
    // y = -(13 cos(t) - 5 cos(2t) - 2 cos(3t) - cos(4t)) / 17  [-0.95..1]
    // Scale the blossom clusters across Stages 3, 4, 5
    val foliageDensity = when {
        progress >= 0.85f -> 1.0f  // Stage 5: Full Mature Big Heart
        progress >= 0.60f -> 0.70f // Stage 4: Growing Heart
        else -> 0.40f              // Stage 3: Young Heart
    }

    val clusterScale = (heartCrownW * 0.14f * foliageDensity).coerceAtLeast(7f)

    // Soft radiant aura behind mature heart tree
    if (progress > 0.80f && !isWithered) {
        val auraAlpha = ((progress - 0.80f) / 0.20f) * 0.28f * glow
        drawCircle(
            color = palette.foliageHighlight.copy(alpha = auraAlpha),
            radius = heartCrownW * 0.58f,
            center = Offset(centerX + sway, heartCenterY - heartCrownH * 0.08f)
        )
    }

    // Parametric sample angles along the heart silhouette: t from -PI to PI
    val heartSamples = listOf(
        -2.9f, -2.5f, -2.1f, -1.7f, -1.3f, -0.9f, -0.5f, -0.15f,
        0.15f, 0.5f, 0.9f, 1.3f, 1.7f, 2.1f, 2.5f, 2.9f
    )

    // Layer 1: Deep shadow blossoms underneath for organic volume & depth
    for (t in heartSamples) {
        val sinT = sin(t)
        val cosT = cos(t)
        val sin3 = sinT * sinT * sinT
        val normX = sin3
        val normY = -(13f * cosT - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)) / 17f

        val hx = centerX + normX * (heartCrownW * 0.50f) + sway * (0.5f + normY * 0.3f)
        val hy = heartCenterY + normY * (heartCrownH * 0.46f) + droop

        drawCircle(
            color = deepShadowFoliage.copy(alpha = 0.85f),
            radius = clusterScale * 1.05f,
            center = Offset(hx, hy + 2f)
        )
    }

    // Layer 2: Main vibrant rose blossoms along the heart perimeter
    for (t in heartSamples) {
        val sinT = sin(t)
        val cosT = cos(t)
        val sin3 = sinT * sinT * sinT
        val normX = sin3
        val normY = -(13f * cosT - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)) / 17f

        val hx = centerX + normX * (heartCrownW * 0.50f) + sway * (0.5f + normY * 0.3f)
        val hy = heartCenterY + normY * (heartCrownH * 0.46f) + droop

        drawCircle(
            color = foliageBase.copy(alpha = 0.92f),
            radius = clusterScale,
            center = Offset(hx, hy)
        )

        // Delicate petals highlight
        if (progress > 0.65f) {
            val hHighlightX = hx + (if (normX < 0) -2f else 2f)
            drawCircle(
                color = foliageHighlight.copy(alpha = if (isWithered) 0.4f else 0.75f),
                radius = clusterScale * 0.52f,
                center = Offset(hHighlightX, hy - clusterScale * 0.28f)
            )
        }
    }

    // Layer 3: Interior filling clusters (creates lush living body without empty gap)
    if (progress > 0.55f) {
        val interiorPoints = listOf(
            Offset(-0.25f, -0.35f), Offset(0.25f, -0.35f),
            Offset(-0.28f, 0.05f), Offset(0.28f, 0.05f),
            Offset(0.0f, -0.10f), Offset(0.0f, 0.25f),
            Offset(-0.15f, 0.45f), Offset(0.15f, 0.45f)
        )
        for (pt in interiorPoints) {
            val ix = centerX + pt.x * heartCrownW * 0.46f + sway * 0.6f
            val iy = heartCenterY + pt.y * heartCrownH * 0.42f + droop
            drawCircle(
                color = foliageBase.copy(alpha = 0.94f),
                radius = clusterScale * 1.15f,
                center = Offset(ix, iy)
            )
            if (progress > 0.75f && !isWithered) {
                drawCircle(
                    color = foliageHighlight.copy(alpha = 0.60f),
                    radius = clusterScale * 0.55f,
                    center = Offset(ix, iy - 2f)
                )
            }
        }
    }

    // Top center heart indentation blossom accent (ensures top cleft is beautifully defined)
    val cleftX = centerX + sway * 0.8f
    val cleftY = heartCenterY - (heartCrownH * 0.20f) + droop
    drawCircle(
        color = deepShadowFoliage.copy(alpha = 0.70f),
        radius = clusterScale * 0.70f,
        center = Offset(cleftX, cleftY)
    )
}

/**
 * Draws floating rose blossom petals and romantic heart spores around mature Tree of LOVE.
 */
private fun DrawScope.drawAmbientLovePetals(
    centerX: Float,
    treeTopY: Float,
    sporeFactor: Float,
    phase: Float,
    isNight: Boolean,
    color: Color
) {
    val petalColor = color.copy(alpha = 0.80f)
    for (i in 0..8) {
        val angle = (i * 40f) + (phase * 28f)
        val rad = (angle * PI / 180f).toFloat()
        val dist = 36f + (i * 10f) * sporeFactor
        val px = centerX + cos(rad) * dist
        val py = treeTopY + sin(rad) * (dist * 0.55f) - (sporeFactor * 14f)

        // Draw delicate floating petal (tilted oval with petal contour)
        drawOval(
            color = petalColor,
            topLeft = Offset(px - 3.5f, py - 2.5f),
            size = Size(7f, 5f)
        )
    }
}

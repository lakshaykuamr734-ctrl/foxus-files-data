package com.example.presentation.tree

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage
import com.example.domain.tree.TreeVisualPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws any of the 11 catalog species at an explicit [TreeGrowthStage] (1..5):
 * 1. Seed    — sculpted species-specific seed in fertile earth + emergence pulse
 * 2. Sprout  — tender arched stem + species cotyledon leaves & bud
 * 3. Young   — slender woody trunk with sparse, open primary branches & first buds
 * 4. Growing — thickening trunk, forked limbs & partial layered canopy with open sky gaps
 * 5. Mature  — full 2.5D hero illustration via [drawStylizedSpeciesTree]
 *
 * Each stage has a genuinely distinct botanical morphology — never simple uniform scaling
 * of the same mature illustration.
 */
fun DrawScope.drawStylizedSpeciesTreeAtStage(
    item: TreeCatalogItem,
    stage: TreeGrowthStage,
    baseX: Float,
    groundY: Float,
    areaHeight: Float,
    stageProgress: Float = 1f,
    wind: Float = 0f,
    pulse: Float = 1f,
    isNight: Boolean = true,
    showAmbientParticles: Boolean = true
) {
    val sub = stageProgress.coerceIn(0f, 1f)
    when (stage) {
        TreeGrowthStage.SEED -> drawStageSeed25D(
            item = item,
            cx = baseX,
            gy = groundY,
            h = areaHeight,
            emergence = (0.65f + 0.35f * sub),
            pulse = pulse,
            isNight = isNight
        )
        TreeGrowthStage.SPROUT -> drawStageSprout25D(
            item = item,
            cx = baseX,
            gy = groundY,
            h = areaHeight,
            sproutFactor = (0.72f + 0.28f * sub),
            wind = wind,
            pulse = pulse,
            isNight = isNight
        )
        TreeGrowthStage.YOUNG -> drawStageYoungSapling25D(
            item = item,
            cx = baseX,
            gy = groundY,
            h = areaHeight,
            branchGrowth = (0.76f + 0.24f * sub),
            wind = wind,
            pulse = pulse
        )
        TreeGrowthStage.GROWING -> drawStageGrowingTree25D(
            item = item,
            cx = baseX,
            gy = groundY,
            h = areaHeight,
            canopyFill = (0.75f + 0.25f * sub),
            wind = wind,
            pulse = pulse,
            showParticles = showAmbientParticles
        )
        TreeGrowthStage.MATURE -> drawStylizedSpeciesTree(
            item = item,
            baseX = baseX,
            groundY = groundY,
            treeHeight = areaHeight,
            wind = wind,
            pulse = pulse,
            isNight = isNight,
            showAmbientParticles = showAmbientParticles
        )
    }
}

// =================================================================================================
// STAGE 1 — SEED (Sculpted species seed nestled in soil + emergence aura)
// =================================================================================================
private fun DrawScope.drawStageSeed25D(
    item: TreeCatalogItem,
    cx: Float,
    gy: Float,
    h: Float,
    emergence: Float,
    pulse: Float,
    isNight: Boolean
) {
    val palette = item.palette
    val moundW = (h * 0.44f).coerceAtLeast(24f)
    val moundH = (h * 0.11f).coerceAtLeast(7f)

    // Soft fertile soil mound
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(
                if (isNight) Color(0xFF33261E) else Color(0xFF5D4334),
                if (isNight) Color(0xFF1A1410) else Color(0xFF3A281E)
            ),
            startY = gy - moundH,
            endY = gy + moundH * 0.5f
        ),
        topLeft = Offset(cx - moundW * 0.5f, gy - moundH * 0.45f),
        size = Size(moundW, moundH)
    )

    // Seed emergence aura ring
    val auraR = (h * 0.20f * pulse * emergence).coerceAtLeast(10f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.seedGlow.copy(alpha = 0.52f), Color.Transparent),
            center = Offset(cx, gy - h * 0.10f),
            radius = auraR
        ),
        radius = auraR,
        center = Offset(cx, gy - h * 0.10f)
    )

    // Tiny subterranean rootlet spark
    val rootAlpha = (0.35f + 0.35f * emergence).coerceIn(0f, 1f)
    val radicle = Path().apply {
        moveTo(cx, gy - h * 0.02f)
        quadraticTo(cx - h * 0.03f, gy + h * 0.03f, cx - h * 0.01f, gy + h * 0.06f)
    }
    drawPath(
        radicle,
        color = palette.foliageHighlight.copy(alpha = rootAlpha),
        style = Stroke(width = (h * 0.016f).coerceIn(1.2f, 3.2f), cap = StrokeCap.Round)
    )

    val seedRx = (h * 0.095f * emergence).coerceAtLeast(5f)
    val seedRy = (h * 0.125f * emergence).coerceAtLeast(6.5f)
    val seedY = gy - seedRy * 0.72f

    when (item.id) {
        TreeCatalog.DEFAULT_TREE_ID, "tree_golden", "tree_spirit" -> {
            // Sculpted Acorn seed with cross-hatched cupule cap
            val body = Path().apply {
                moveTo(cx - seedRx * 0.85f, seedY - seedRy * 0.1f)
                cubicTo(
                    cx - seedRx * 0.92f, seedY + seedRy * 0.78f,
                    cx - seedRx * 0.18f, seedY + seedRy * 1.05f,
                    cx, seedY + seedRy * 1.1f
                )
                cubicTo(
                    cx + seedRx * 0.18f, seedY + seedRy * 1.05f,
                    cx + seedRx * 0.92f, seedY + seedRy * 0.78f,
                    cx + seedRx * 0.85f, seedY - seedRy * 0.1f
                )
                close()
            }
            drawPath(
                body,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.foliageHighlight, palette.seedColor),
                    startY = seedY - seedRy * 0.1f,
                    endY = seedY + seedRy * 1.1f
                )
            )
            // Acorn cap
            drawOval(
                color = palette.barkTone,
                topLeft = Offset(cx - seedRx * 0.95f, seedY - seedRy * 0.52f),
                size = Size(seedRx * 1.9f, seedRy * 0.56f)
            )
        }
        "tree_autumn" -> {
            // Winged Maple Samara Seed
            val wing = Path().apply {
                moveTo(cx - seedRx * 0.2f, seedY + seedRy * 0.65f)
                cubicTo(
                    cx + seedRx * 1.1f, seedY + seedRy * 0.2f,
                    cx + seedRx * 1.45f, seedY - seedRy * 0.85f,
                    cx + seedRx * 0.55f, seedY - seedRy * 1.15f
                )
                cubicTo(
                    cx - seedRx * 0.35f, seedY - seedRy * 0.7f,
                    cx - seedRx * 0.65f, seedY + seedRy * 0.25f,
                    cx - seedRx * 0.2f, seedY + seedRy * 0.65f
                )
                close()
            }
            drawPath(
                wing,
                brush = Brush.linearGradient(
                    colors = listOf(palette.foliageHighlight, palette.seedColor),
                    start = Offset(cx + seedRx, seedY - seedRy),
                    end = Offset(cx - seedRx * 0.3f, seedY + seedRy)
                )
            )
        }
        "tree_moonlight" -> {
            // Luminous crescent night-willow seed
            val crescent = Path().apply {
                moveTo(cx, seedY - seedRy * 1.05f)
                cubicTo(cx + seedRx * 0.95f, seedY - seedRy * 0.3f, cx + seedRx * 0.7f, seedY + seedRy * 0.95f, cx, seedY + seedRy)
                cubicTo(cx - seedRx * 0.45f, seedY + seedRy * 0.55f, cx - seedRx * 0.5f, seedY - seedRy * 0.45f, cx, seedY - seedRy * 1.05f)
                close()
            }
            drawPath(
                crescent,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.foliageHighlight, palette.seedColor),
                    startY = seedY - seedRy,
                    endY = seedY + seedRy
                )
            )
        }
        "tree_blossom" -> {
            // Faceted crystal gem seed
            val crystal = Path().apply {
                moveTo(cx, seedY - seedRy * 1.1f)
                lineTo(cx + seedRx * 0.78f, seedY - seedRy * 0.1f)
                lineTo(cx + seedRx * 0.55f, seedY + seedRy * 0.85f)
                lineTo(cx, seedY + seedRy * 1.05f)
                lineTo(cx - seedRx * 0.55f, seedY + seedRy * 0.85f)
                lineTo(cx - seedRx * 0.78f, seedY - seedRy * 0.1f)
                close()
            }
            drawPath(
                crystal,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, palette.secondaryFoliage, palette.primaryFoliage),
                    start = Offset(cx - seedRx * 0.4f, seedY - seedRy),
                    end = Offset(cx + seedRx * 0.5f, seedY + seedRy)
                )
            )
        }
        "tree_love" -> {
            // Sculpted crimson heart seed
            val heart = Path().apply {
                moveTo(cx, seedY + seedRy * 0.9f)
                cubicTo(cx - seedRx * 1.35f, seedY + seedRy * 0.15f, cx - seedRx * 1.1f, seedY - seedRy * 0.9f, cx, seedY - seedRy * 0.25f)
                cubicTo(cx + seedRx * 1.1f, seedY - seedRy * 0.9f, cx + seedRx * 1.35f, seedY + seedRy * 0.15f, cx, seedY + seedRy * 0.9f)
                close()
            }
            drawPath(
                heart,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.foliageHighlight, palette.primaryFoliage),
                    startY = seedY - seedRy,
                    endY = seedY + seedRy
                )
            )
        }
        else -> {
            // Sculpted teardrop botanical seed (Sakura, Mystic, Birch, Scarlet)
            val drop = Path().apply {
                moveTo(cx, seedY - seedRy * 1.05f)
                cubicTo(cx + seedRx * 0.95f, seedY - seedRy * 0.2f, cx + seedRx * 0.95f, seedY + seedRy * 0.9f, cx, seedY + seedRy * 0.95f)
                cubicTo(cx - seedRx * 0.95f, seedY + seedRy * 0.9f, cx - seedRx * 0.95f, seedY - seedRy * 0.2f, cx, seedY - seedRy * 1.05f)
                close()
            }
            drawPath(
                drop,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.foliageHighlight.copy(alpha = 0.9f), palette.seedColor),
                    startY = seedY - seedRy,
                    endY = seedY + seedRy
                )
            )
        }
    }

    // Glowing emergence seam highlight
    drawLine(
        color = palette.foliageHighlight.copy(alpha = (0.55f + 0.35f * (pulse - 0.9f)).coerceIn(0.3f, 0.95f)),
        start = Offset(cx, seedY - seedRy * 0.55f),
        end = Offset(cx + seedRx * 0.12f, seedY + seedRy * 0.45f),
        strokeWidth = (h * 0.015f).coerceIn(1.2f, 2.8f),
        cap = StrokeCap.Round
    )
}

// =================================================================================================
// STAGE 2 — SPROUT (Curved young stem + species-distinct unfolding cotyledons & bud)
// =================================================================================================
private fun DrawScope.drawStageSprout25D(
    item: TreeCatalogItem,
    cx: Float,
    gy: Float,
    h: Float,
    sproutFactor: Float,
    wind: Float,
    pulse: Float,
    isNight: Boolean
) {
    val palette = item.palette
    val stemH = (h * 0.34f * sproutFactor).coerceAtLeast(14f)
    val swayX = wind * h * 0.025f
    val top = Offset(cx + swayX, gy - stemH)
    val ctrl = Offset(cx - h * 0.025f + swayX * 0.4f, gy - stemH * 0.52f)
    val stemW = (h * 0.032f).coerceIn(2f, 7f)

    drawGroundAmbientShadow(cx, gy, h * 0.30f)

    // Small split seed hull at stem base
    drawOval(
        color = palette.barkTone.copy(alpha = 0.85f),
        topLeft = Offset(cx - h * 0.045f, gy - h * 0.03f),
        size = Size(h * 0.09f, h * 0.04f)
    )

    // Arched tender shoot
    val stem = Path().apply {
        moveTo(cx, gy)
        quadraticTo(ctrl.x, ctrl.y, top.x, top.y)
    }
    drawPath(
        path = stem,
        brush = Brush.verticalGradient(
            colors = listOf(palette.secondaryFoliage, palette.barkTender),
            startY = top.y,
            endY = gy
        ),
        style = Stroke(width = stemW, cap = StrokeCap.Round)
    )

    val leafLen = (h * 0.15f * sproutFactor).coerceAtLeast(6f)
    val leafWid = (h * 0.085f * sproutFactor).coerceAtLeast(3.5f)
    val leftLeaf = Path().apply {
        moveTo(top.x, top.y + leafWid * 0.15f)
        cubicTo(
            top.x - leafLen * 0.45f, top.y - leafWid * 0.9f,
            top.x - leafLen * 1.05f, top.y - leafWid * 0.25f,
            top.x - leafLen, top.y + leafWid * 0.2f
        )
        cubicTo(
            top.x - leafLen * 0.55f, top.y + leafWid * 0.65f,
            top.x - leafLen * 0.15f, top.y + leafWid * 0.35f,
            top.x, top.y + leafWid * 0.15f
        )
        close()
    }
    val rightLeaf = Path().apply {
        moveTo(top.x, top.y + leafWid * 0.15f)
        cubicTo(
            top.x + leafLen * 0.45f, top.y - leafWid * 0.9f,
            top.x + leafLen * 1.05f, top.y - leafWid * 0.25f,
            top.x + leafLen, top.y + leafWid * 0.2f
        )
        cubicTo(
            top.x + leafLen * 0.55f, top.y + leafWid * 0.65f,
            top.x + leafLen * 0.15f, top.y + leafWid * 0.35f,
            top.x, top.y + leafWid * 0.15f
        )
        close()
    }

    drawPath(
        leftLeaf,
        brush = Brush.linearGradient(
            colors = listOf(palette.foliageHighlight, palette.primaryFoliage),
            start = Offset(top.x - leafLen, top.y - leafWid),
            end = top
        )
    )
    drawPath(
        rightLeaf,
        brush = Brush.linearGradient(
            colors = listOf(palette.foliageHighlight, palette.secondaryFoliage),
            start = Offset(top.x + leafLen, top.y - leafWid),
            end = top
        )
    )

    // Species-specific central bud crest
    when (item.id) {
        "tree_sakura" -> {
            drawBlossomRosette(Offset(top.x, top.y - leafWid * 0.45f), (h * 0.045f).coerceAtLeast(3f), palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_blossom" -> {
            drawCrystalBloomCluster(Offset(top.x, top.y - leafWid * 0.45f), (h * 0.06f).coerceAtLeast(3.5f), palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_moonlight" -> {
            // Two slender drooping willow shoots
            drawOrganicBough(top, Offset(top.x - leafLen * 0.6f, top.y + leafWid * 0.3f), Offset(top.x - leafLen * 0.85f, top.y + leafWid * 1.3f), stemW * 0.55f, stemW * 0.25f, palette.foliageHighlight)
            drawOrganicBough(top, Offset(top.x + leafLen * 0.6f, top.y + leafWid * 0.3f), Offset(top.x + leafLen * 0.85f, top.y + leafWid * 1.3f), stemW * 0.55f, stemW * 0.25f, palette.foliageHighlight)
        }
        "tree_love" -> {
            val heartBud = Path().apply {
                val r = (h * 0.055f).coerceAtLeast(3.2f)
                val by = top.y - r * 0.2f
                moveTo(top.x, by + r * 0.7f)
                cubicTo(top.x - r * 1.2f, by, top.x - r, by - r, top.x, by - r * 0.35f)
                cubicTo(top.x + r, by - r, top.x + r * 1.2f, by, top.x, by + r * 0.7f)
                close()
            }
            drawPath(heartBud, color = palette.foliageHighlight)
        }
        "tree_peacock" -> {
            drawPeacockOcellus(
                center = Offset(top.x, top.y - leafWid * 0.55f),
                radius = (h * 0.052f).coerceAtLeast(3.0f),
                goldColor = palette.foliageHighlight,
                cyanColor = palette.secondaryFoliage,
                sapphireColor = Color(0xFF142A6E)
            )
        }
        else -> {
            // Glowing apical shoot tip
            val budR = (h * 0.036f * pulse).coerceIn(2.2f, 7f)
            drawCircle(color = palette.foliageHighlight, radius = budR, center = Offset(top.x, top.y - budR * 0.6f))
        }
    }
}

// =================================================================================================
// STAGE 3 — YOUNG SAPLING (Slender woody trunk + 2-3 sparse forked limbs + initial buds)
// =================================================================================================
private fun DrawScope.drawStageYoungSapling25D(
    item: TreeCatalogItem,
    cx: Float,
    gy: Float,
    h: Float,
    branchGrowth: Float,
    wind: Float,
    pulse: Float
) {
    val palette = item.palette
    val saplingH = h * 0.64f * branchGrowth
    val trunkTopY = gy - saplingH * 0.72f
    val sway = wind * h * 0.022f
    val baseHalfW = h * 0.048f

    drawGroundAmbientShadow(cx, gy, h * 0.36f)

    // Slender sapling trunk (noticeably leaner and taller-necked than Growing/Mature)
    drawSculptedTrunk(
        cx = cx,
        gy = gy,
        topX = cx + sway * 0.5f,
        topY = trunkTopY,
        baseHalfW = baseHalfW,
        topHalfW = baseHalfW * 0.38f,
        bendX = -h * 0.02f,
        barkTone = palette.barkTone,
        barkHighlight = palette.barkTender,
        rootSpread = h * 0.06f
    )

    if (item.id == "tree_birch") {
        // Horizontal dark birch striations
        for (i in 1..4) {
            val ly = gy - saplingH * (0.14f * i)
            drawLine(
                color = Color(0xFF2E3833).copy(alpha = 0.65f),
                start = Offset(cx - baseHalfW * 0.5f, ly),
                end = Offset(cx + baseHalfW * 0.25f, ly),
                strokeWidth = (h * 0.01f).coerceIn(1f, 2.5f),
                cap = StrokeCap.Round
            )
        }
    }

    // Three sparse asymmetric primary limbs (clear open silhouette!)
    val b1Origin = Offset(cx + sway * 0.25f, gy - saplingH * 0.42f)
    val b1Tip = Offset(cx - h * 0.19f + sway * 0.8f, gy - saplingH * 0.62f)
    val b2Origin = Offset(cx + sway * 0.35f, gy - saplingH * 0.56f)
    val b2Tip = Offset(cx + h * 0.18f + sway * 0.8f, gy - saplingH * 0.76f)
    val crownTip = Offset(cx + sway, gy - saplingH * 0.96f)

    drawOrganicBough(b1Origin, Offset(cx - h * 0.09f, gy - saplingH * 0.48f), b1Tip, h * 0.024f, h * 0.008f, palette.barkTone)
    drawOrganicBough(b2Origin, Offset(cx + h * 0.09f, gy - saplingH * 0.62f), b2Tip, h * 0.022f, h * 0.008f, palette.barkTone)
    drawOrganicBough(Offset(cx + sway * 0.5f, trunkTopY), Offset(cx + h * 0.02f + sway * 0.7f, gy - saplingH * 0.84f), crownTip, h * 0.020f, h * 0.007f, palette.barkTone)

    // Species-specific sparse young foliage clusters at branch ends ONLY (branches stay exposed!)
    drawYoungBranchTipFoliage(item, b1Tip, h * 0.11f, wind, pulse, seed = 1.2f)
    drawYoungBranchTipFoliage(item, b2Tip, h * 0.105f, wind, pulse, seed = 2.7f)
    drawYoungBranchTipFoliage(item, crownTip, h * 0.125f, wind, pulse, seed = 4.1f)
}

private fun DrawScope.drawYoungBranchTipFoliage(
    item: TreeCatalogItem,
    tip: Offset,
    radius: Float,
    wind: Float,
    pulse: Float,
    seed: Float
) {
    val palette = item.palette
    val deep = lerp(palette.primaryFoliage, Color.Black, 0.32f)
    when (item.id) {
        "tree_sakura" -> {
            drawPainterlyCanopyTuft(tip.x, tip.y, radius * 1.15f, radius * 0.85f, palette.primaryFoliage, palette.secondaryFoliage, palette.foliageHighlight, seed = seed)
            drawBlossomRosette(tip, radius * 0.36f, palette.foliageHighlight, Color(0xFFFFF8E1))
        }
        "tree_moonlight" -> {
            drawPainterlyCanopyTuft(tip.x, tip.y, radius * 0.95f, radius * 0.72f, deep, palette.secondaryFoliage, palette.foliageHighlight, seed = seed)
            // 2 short drooping willow wisps
            for (d in -1..1 step 2) {
                val endX = tip.x + d * radius * 0.35f + wind * radius * 0.3f
                val endY = tip.y + radius * 1.35f
                drawLine(
                    color = palette.foliageHighlight.copy(alpha = 0.82f),
                    start = tip,
                    end = Offset(endX, endY),
                    strokeWidth = (radius * 0.15f).coerceIn(1.2f, 3.2f),
                    cap = StrokeCap.Round
                )
            }
        }
        "tree_mystic" -> {
            drawPainterlyCanopyTuft(tip.x, tip.y, radius, radius * 0.78f, deep, palette.secondaryFoliage, palette.foliageHighlight, seed = seed)
            drawCircle(color = palette.foliageHighlight, radius = radius * 0.25f, center = Offset(tip.x, tip.y + radius * 0.85f))
        }
        "tree_blossom" -> {
            drawCrystalBloomCluster(tip, radius * 0.92f, palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_birch" -> {
            drawBirchSprigCluster(tip.x, tip.y, radius * 1.05f, deep, palette.secondaryFoliage, palette.foliageHighlight, seed = seed)
        }
        "tree_scarlet" -> {
            drawFlamePlume(tip.x, tip.y, radius * 0.78f, radius * 1.15f, tilt = 0.15f, deep, palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_love" -> {
            val r = radius * 0.85f
            val heartLeaf = Path().apply {
                moveTo(tip.x, tip.y + r * 0.7f)
                cubicTo(tip.x - r * 1.2f, tip.y, tip.x - r, tip.y - r, tip.x, tip.y - r * 0.35f)
                cubicTo(tip.x + r, tip.y - r, tip.x + r * 1.2f, tip.y, tip.x, tip.y + r * 0.7f)
                close()
            }
            drawPath(
                heartLeaf,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.foliageHighlight, palette.primaryFoliage),
                    startY = tip.y - r,
                    endY = tip.y + r
                )
            )
        }
        else -> {
            // Emerald Oak, Golden Sunlight, Autumn Maple, Ancient Guardian
            drawPainterlyCanopyTuft(tip.x, tip.y, radius * 1.1f, radius * 0.86f, deep, palette.secondaryFoliage, palette.foliageHighlight, seed = seed)
        }
    }
}

// =================================================================================================
// STAGE 4 — GROWING TREE (Developed trunk + secondary branches + mid-density layered canopy)
// =================================================================================================
private fun DrawScope.drawStageGrowingTree25D(
    item: TreeCatalogItem,
    cx: Float,
    gy: Float,
    h: Float,
    canopyFill: Float,
    wind: Float,
    pulse: Float,
    showParticles: Boolean
) {
    val palette = item.palette
    val growingH = h * 0.86f * canopyFill
    val trunkTopY = gy - growingH * 0.56f
    val sway = wind * growingH * 0.02f
    val baseHalfW = growingH * 0.068f

    drawGroundAmbientShadow(cx, gy, growingH * 0.52f)

    // Strengthening trunk with early buttress roots
    drawSculptedTrunk(
        cx = cx,
        gy = gy,
        topX = cx + sway * 0.45f,
        topY = trunkTopY,
        baseHalfW = baseHalfW,
        topHalfW = baseHalfW * 0.42f,
        bendX = -growingH * 0.022f,
        barkTone = palette.barkTone,
        barkHighlight = palette.barkTender,
        rootSpread = growingH * 0.11f
    )

    if (item.id == "tree_birch") {
        for (i in 1..5) {
            val ly = gy - growingH * (0.09f * i)
            drawLine(
                color = Color(0xFF2E3833).copy(alpha = 0.68f),
                start = Offset(cx - baseHalfW * 0.55f, ly),
                end = Offset(cx + baseHalfW * 0.32f, ly),
                strokeWidth = (growingH * 0.01f).coerceIn(1.2f, 2.8f),
                cap = StrokeCap.Round
            )
        }
    }

    // 4 well-developed secondary boughs (still leaving breathing gaps compared to Mature)
    val leftLow = Offset(cx - growingH * 0.27f + sway * 0.7f, gy - growingH * 0.58f)
    val rightLow = Offset(cx + growingH * 0.26f + sway * 0.7f, gy - growingH * 0.56f)
    val leftHigh = Offset(cx - growingH * 0.16f + sway * 0.9f, gy - growingH * 0.78f)
    val rightHigh = Offset(cx + growingH * 0.17f + sway * 0.9f, gy - growingH * 0.76f)
    val apex = Offset(cx + sway, gy - growingH * 0.92f)

    drawOrganicBough(Offset(cx + sway * 0.25f, gy - growingH * 0.44f), Offset(cx - growingH * 0.14f, gy - growingH * 0.50f), leftLow, growingH * 0.032f, growingH * 0.010f, palette.barkTone)
    drawOrganicBough(Offset(cx + sway * 0.25f, gy - growingH * 0.42f), Offset(cx + growingH * 0.14f, gy - growingH * 0.48f), rightLow, growingH * 0.032f, growingH * 0.010f, palette.barkTone)
    drawOrganicBough(Offset(cx + sway * 0.45f, trunkTopY), Offset(cx - growingH * 0.08f, gy - growingH * 0.67f), leftHigh, growingH * 0.026f, growingH * 0.009f, palette.barkTone)
    drawOrganicBough(Offset(cx + sway * 0.45f, trunkTopY), Offset(cx + growingH * 0.08f, gy - growingH * 0.65f), rightHigh, growingH * 0.026f, growingH * 0.009f, palette.barkTone)

    val deep = lerp(palette.primaryFoliage, Color.Black, 0.34f)
    val clusterR = growingH * 0.16f

    // Spaced canopy clouds revealing underlying branch structure
    drawGrowingCanopyNode(item, leftLow, clusterR * 0.95f, deep, wind, pulse, 1.3f)
    drawGrowingCanopyNode(item, rightLow, clusterR * 0.92f, deep, wind, pulse, 2.5f)
    drawGrowingCanopyNode(item, leftHigh, clusterR * 1.0f, deep, wind, pulse, 3.8f)
    drawGrowingCanopyNode(item, rightHigh, clusterR * 0.98f, deep, wind, pulse, 4.7f)
    drawGrowingCanopyNode(item, apex, clusterR * 1.15f, deep, wind, pulse, 5.9f)

    if (showParticles && growingH >= 70f) {
        drawAmbientLeafMotes(cx, gy - growingH * 0.72f, growingH * 0.32f, palette.foliageHighlight.copy(alpha = 0.55f * pulse.coerceAtMost(1f)), wind, 3)
    }
}

private fun DrawScope.drawGrowingCanopyNode(
    item: TreeCatalogItem,
    center: Offset,
    radius: Float,
    deepShadow: Color,
    wind: Float,
    pulse: Float,
    seed: Float
) {
    val palette = item.palette
    when (item.id) {
        "tree_sakura" -> {
            drawPainterlyCanopyTuft(center.x, center.y, radius * 1.25f, radius * 0.85f, palette.primaryFoliage, palette.secondaryFoliage, palette.foliageHighlight, seed)
            drawBlossomRosette(Offset(center.x - radius * 0.35f, center.y), radius * 0.25f, palette.foliageHighlight, Color(0xFFFFF8E1))
            drawBlossomRosette(Offset(center.x + radius * 0.32f, center.y - radius * 0.18f), radius * 0.22f, Color.White, palette.secondaryFoliage)
        }
        "tree_moonlight" -> {
            drawPainterlyCanopyTuft(center.x, center.y, radius * 1.1f, radius * 0.8f, deepShadow, palette.primaryFoliage, palette.foliageHighlight, seed)
            for (s in -1..1) {
                val sx = center.x + s * radius * 0.38f
                val ctrl = Offset(sx + wind * radius * 0.25f, center.y + radius * 0.9f)
                val end = Offset(sx + wind * radius * 0.5f, center.y + radius * 1.85f)
                drawPath(
                    Path().apply { moveTo(sx, center.y); quadraticTo(ctrl.x, ctrl.y, end.x, end.y) },
                    brush = Brush.verticalGradient(listOf(palette.secondaryFoliage, palette.foliageHighlight.copy(alpha = 0.7f)), startY = center.y, endY = end.y),
                    style = Stroke(width = (radius * 0.13f).coerceIn(1.5f, 4f), cap = StrokeCap.Round)
                )
            }
        }
        "tree_mystic" -> {
            drawPainterlyCanopyTuft(center.x, center.y, radius * 1.15f, radius * 0.8f, deepShadow, palette.primaryFoliage, palette.foliageHighlight, seed)
            drawWisteriaRaceme(Offset(center.x - radius * 0.28f, center.y + radius * 0.2f), radius * 1.25f, radius * 0.26f, wind, deepShadow, palette.secondaryFoliage, palette.foliageHighlight)
            drawWisteriaRaceme(Offset(center.x + radius * 0.26f, center.y + radius * 0.22f), radius * 1.1f, radius * 0.24f, wind, deepShadow, palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_blossom" -> {
            drawPainterlyCanopyTuft(center.x, center.y, radius * 1.05f, radius * 0.8f, deepShadow, palette.primaryFoliage, palette.foliageHighlight, seed)
            drawCrystalBloomCluster(center, radius * 0.72f, palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_birch" -> {
            drawBirchSprigCluster(center.x, center.y, radius * 1.12f, deepShadow, palette.secondaryFoliage, palette.foliageHighlight, seed)
        }
        "tree_scarlet" -> {
            drawFlamePlume(center.x, center.y, radius * 0.85f, radius * 1.18f, tilt = 0.16f + wind * 0.08f, deepShadow, palette.secondaryFoliage, palette.foliageHighlight)
        }
        "tree_love" -> {
            val r = radius * 0.92f
            val heart = Path().apply {
                moveTo(center.x, center.y + r * 0.8f)
                cubicTo(center.x - r * 1.3f, center.y, center.x - r * 1.05f, center.y - r * 1.05f, center.x, center.y - r * 0.35f)
                cubicTo(center.x + r * 1.05f, center.y - r * 1.05f, center.x + r * 1.3f, center.y, center.x, center.y + r * 0.8f)
                close()
            }
            drawPath(heart, brush = Brush.verticalGradient(listOf(palette.foliageHighlight, palette.primaryFoliage), startY = center.y - r, endY = center.y + r))
        }
        "tree_peacock" -> {
            drawPainterlyCanopyTuft(center.x, center.y, radius * 1.2f, radius * 0.88f, deepShadow, palette.secondaryFoliage, palette.foliageHighlight, seed)
            drawPeacockOcellus(
                center = center,
                radius = radius * 0.34f,
                goldColor = palette.foliageHighlight,
                cyanColor = palette.secondaryFoliage,
                sapphireColor = Color(0xFF142A6E)
            )
        }
        else -> {
            drawPainterlyCanopyTuft(center.x, center.y, radius * 1.18f, radius * 0.9f, deepShadow, palette.secondaryFoliage, palette.foliageHighlight, seed)
        }
    }
}

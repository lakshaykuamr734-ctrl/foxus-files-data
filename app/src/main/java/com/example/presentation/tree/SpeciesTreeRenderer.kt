package com.example.presentation.tree

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage
import com.example.domain.tree.TreeVisualPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact, static 2.5D species illustration thumbnail for reuse across
 * Focus Session forecast cards, History logs, Active Session halos, and Dialogs.
 * Shares the exact same underlying [drawStylizedSpeciesTree] renderer as
 * Tree Collection and My Forest.
 */
@Composable
fun TreeSpeciesThumbnail(
    tree: TreeCatalogItem,
    modifier: Modifier = Modifier,
    stage: TreeGrowthStage = TreeGrowthStage.MATURE,
    stageProgress: Float = 1f,
    isNight: Boolean = true
) {
    // Rasterize thumbnail ONCE into an offscreen ImageBitmap per key so scrolling History/Stats/Profile/Rewards is O(1) GPU blit
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val wPx = w.toInt().coerceAtLeast(1)
                val hPx = h.toInt().coerceAtLeast(1)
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
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                tree.palette.auraColor.copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.5f, h * 0.46f),
                            radius = (w * 0.52f).coerceAtLeast(1f)
                        ),
                        radius = w * 0.52f,
                        center = Offset(w * 0.5f, h * 0.46f)
                    )

                    val groundY = h * 0.86f
                    val moundW = w * 0.62f
                    drawOval(
                        color = Color(0xFF192B22),
                        topLeft = Offset((w - moundW) * 0.5f, groundY - h * 0.04f),
                        size = Size(moundW, h * 0.11f)
                    )

                    drawStylizedSpeciesTreeAtStage(
                        item = tree,
                        stage = stage,
                        baseX = w * 0.5f,
                        groundY = groundY,
                        areaHeight = h * 0.74f,
                        stageProgress = stageProgress,
                        wind = 0f,
                        pulse = 1f,
                        isNight = isNight,
                        showAmbientParticles = false
                    )
                }

                onDrawBehind {
                    drawImage(offscreenBitmap)
                }
            }
    ) {
        // Rendered via offscreen ImageBitmap cache above
    }
}

/**
 * Unified 2.5D stylized game-art botanical renderer used consistently across:
 * - Tree Collection (`TreeArtworkCanvas`)
 * - My Forest (`LivingForestCanvas`)
 * - Focus Session (`ProceduralTreeGrowthCanvas`, `FocusScreen`, `FocusActiveView`)
 * - History (`HistoryScreen`)
 *
 * Every species has an unmistakable silhouette, custom branch architecture,
 * multi-depth painterly shading (ambient shadow, midtone gradient, sunlit rim),
 * and organic foliage patterns without primitive circles, triangles, or rectangles.
 */
fun DrawScope.drawStylizedSpeciesTree(
    item: TreeCatalogItem,
    baseX: Float,
    groundY: Float,
    treeHeight: Float,
    wind: Float = 0f,
    pulse: Float = 1f,
    isNight: Boolean = true,
    showAmbientParticles: Boolean = true
) {
    val palette = item.palette
    val detailParticles = showAmbientParticles && treeHeight >= 72f

    when (item.id) {
        TreeCatalog.DEFAULT_TREE_ID -> drawEmeraldOak25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_sakura" -> drawSakuraBlossom25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_golden" -> drawGoldenSunlight25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_autumn" -> drawAutumnMaple25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_moonlight" -> drawMoonlightWillow25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_mystic" -> drawMysticWisteria25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_blossom" -> drawCrystalBloom25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_birch" -> drawSilverBirch25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_scarlet" -> drawScarletFlame25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_spirit" -> drawAncientGuardian25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_love" -> drawTreeOfLove25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        "tree_peacock" -> drawRoyalPeacockCelestia25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
        else -> drawEmeraldOak25D(
            cx = baseX, gy = groundY, h = treeHeight, wind = wind, pulse = pulse,
            palette = palette, showParticles = detailParticles
        )
    }
}

// =================================================================================================
// 1. EMERALD OAK — Broad, dense layered green canopy with gnarled spreading limbs
// =================================================================================================
private fun DrawScope.drawEmeraldOak25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.018f
    val trunkTopY = gy - h * 0.44f
    val baseW = h * 0.16f

    drawGroundAmbientShadow(cx, gy, h * 0.56f)

    // Broad sturdy trunk with flared root buttresses & directional bark lighting
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = cx + sway * 0.35f, topY = trunkTopY,
        baseHalfW = baseW * 0.5f, topHalfW = baseW * 0.24f,
        bendX = -h * 0.025f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.14f
    )

    // 4 spreading oak limbs
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, trunkTopY + h * 0.06f),
        ctrl = Offset(cx - h * 0.14f, trunkTopY - h * 0.04f),
        end = Offset(cx - h * 0.26f + sway * 0.7f, trunkTopY - h * 0.15f),
        startW = h * 0.042f, endW = h * 0.014f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, trunkTopY + h * 0.04f),
        ctrl = Offset(cx + h * 0.15f, trunkTopY - h * 0.05f),
        end = Offset(cx + h * 0.27f + sway * 0.7f, trunkTopY - h * 0.14f),
        startW = h * 0.042f, endW = h * 0.014f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, trunkTopY),
        ctrl = Offset(cx - h * 0.04f, trunkTopY - h * 0.14f),
        end = Offset(cx - h * 0.08f + sway, trunkTopY - h * 0.28f),
        startW = h * 0.036f, endW = h * 0.012f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, trunkTopY),
        ctrl = Offset(cx + h * 0.06f, trunkTopY - h * 0.15f),
        end = Offset(cx + h * 0.10f + sway, trunkTopY - h * 0.26f),
        startW = h * 0.034f, endW = h * 0.012f, color = palette.barkTone
    )

    val deepShadow = Color(0xFF0A2E1A)
    val midEmerald = palette.primaryFoliage
    val lushLeaf = palette.secondaryFoliage
    val sunRim = palette.foliageHighlight

    // Layered broad scalloped oak foliage pads (back-to-front depth)
    drawPainterlyCanopyTuft(cx - h * 0.23f + sway * 0.7f, gy - h * 0.56f, h * 0.22f, h * 0.17f, deepShadow, midEmerald, sunRim, seed = 1.1f)
    drawPainterlyCanopyTuft(cx + h * 0.24f + sway * 0.7f, gy - h * 0.55f, h * 0.22f, h * 0.17f, deepShadow, midEmerald, sunRim, seed = 2.4f)
    drawPainterlyCanopyTuft(cx + sway * 0.8f, gy - h * 0.62f, h * 0.28f, h * 0.21f, deepShadow, lushLeaf, sunRim, seed = 3.7f)
    drawPainterlyCanopyTuft(cx - h * 0.14f + sway * 0.9f, gy - h * 0.73f, h * 0.22f, h * 0.17f, deepShadow, lushLeaf, sunRim, seed = 4.9f)
    drawPainterlyCanopyTuft(cx + h * 0.14f + sway * 0.9f, gy - h * 0.72f, h * 0.21f, h * 0.16f, deepShadow, lushLeaf, sunRim, seed = 5.6f)
    drawPainterlyCanopyTuft(cx + sway, gy - h * 0.83f, h * 0.23f, h * 0.17f, midEmerald, lushLeaf, sunRim, seed = 6.3f)

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.68f, h * 0.42f, sunRim.copy(alpha = 0.68f * pulse.coerceAtMost(1f)), wind, 5)
    }
}

// =================================================================================================
// 2. SAKURA BLOSSOM — Asymmetric curved branches & ruffled pink 5-petal blossom clouds
// =================================================================================================
private fun DrawScope.drawSakuraBlossom25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.024f
    val forkY = gy - h * 0.40f
    val forkX = cx - h * 0.04f + sway * 0.4f

    drawGroundAmbientShadow(cx, gy, h * 0.52f)

    // Soft blossom glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = 0.36f * pulse), Color.Transparent),
            center = Offset(cx + sway, gy - h * 0.66f),
            radius = h * 0.44f
        ),
        radius = h * 0.44f,
        center = Offset(cx + sway, gy - h * 0.66f)
    )

    // Graceful S-curved dark cherry trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = forkX, topY = forkY,
        baseHalfW = h * 0.068f, topHalfW = h * 0.032f,
        bendX = -h * 0.075f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.11f
    )

    // Sweeping horizontal cherry boughs
    drawOrganicBough(
        start = Offset(forkX, forkY + h * 0.02f),
        ctrl = Offset(cx - h * 0.18f, forkY - h * 0.08f),
        end = Offset(cx - h * 0.32f + sway * 0.8f, forkY - h * 0.22f),
        startW = h * 0.038f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(forkX, forkY),
        ctrl = Offset(cx + h * 0.14f, forkY - h * 0.10f),
        end = Offset(cx + h * 0.30f + sway * 0.9f, forkY - h * 0.24f),
        startW = h * 0.036f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(forkX, forkY),
        ctrl = Offset(cx - h * 0.02f, forkY - h * 0.18f),
        end = Offset(cx + h * 0.06f + sway, gy - h * 0.80f),
        startW = h * 0.034f, endW = h * 0.010f, color = palette.barkTone
    )

    val deepRose = Color(0xFF8C1D4B)
    val midPink = palette.primaryFoliage
    val softPink = palette.secondaryFoliage
    val petalCream = palette.foliageHighlight

    // Tiered sweeping blossom shelves
    drawPainterlyCanopyTuft(cx - h * 0.26f + sway * 0.8f, forkY - h * 0.24f, h * 0.20f, h * 0.13f, deepRose, midPink, petalCream, seed = 1.8f)
    drawPainterlyCanopyTuft(cx + h * 0.25f + sway * 0.9f, forkY - h * 0.25f, h * 0.19f, h * 0.12f, deepRose, midPink, petalCream, seed = 3.1f)
    drawPainterlyCanopyTuft(cx - h * 0.10f + sway * 0.9f, gy - h * 0.72f, h * 0.23f, h * 0.15f, deepRose, softPink, petalCream, seed = 4.4f)
    drawPainterlyCanopyTuft(cx + h * 0.12f + sway, gy - h * 0.77f, h * 0.22f, h * 0.14f, midPink, softPink, petalCream, seed = 5.9f)
    drawPainterlyCanopyTuft(cx + sway, gy - h * 0.86f, h * 0.18f, h * 0.12f, midPink, softPink, petalCream, seed = 7.2f)

    // Delicate 5-petal sakura blossom accents (rendered at medium/large scale)
    if (h >= 64f) {
        val rosettes = listOf(
            Offset(cx - h * 0.28f + sway * 0.8f, forkY - h * 0.27f),
            Offset(cx - h * 0.13f + sway * 0.9f, gy - h * 0.75f),
            Offset(cx + h * 0.04f + sway, gy - h * 0.88f),
            Offset(cx + h * 0.22f + sway * 0.9f, forkY - h * 0.28f),
            Offset(cx + h * 0.14f + sway, gy - h * 0.73f)
        )
        rosettes.forEach { pos ->
            drawBlossomRosette(pos, h * 0.026f, petalCream, Color(0xFFFFD54F))
        }
    }

    if (showParticles) {
        // Drifting diagonal petals
        for (i in 0..5) {
            val px = cx + (i - 2.5f) * h * 0.14f + wind * (4f + i * 1.4f)
            val py = gy - h * (0.14f + (i % 3) * 0.16f)
            drawOval(
                color = petalCream.copy(alpha = 0.82f),
                topLeft = Offset(px, py),
                size = Size(h * 0.030f, h * 0.017f)
            )
        }
    }
}

// =================================================================================================
// 3. GOLDEN SUNLIGHT — Chalice-like ascending boughs, golden foliage fans & warm dawn light rays
// =================================================================================================
private fun DrawScope.drawGoldenSunlight25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.018f
    val forkY = gy - h * 0.42f

    drawGroundAmbientShadow(cx, gy, h * 0.50f)

    // Warm dawn solar halo + soft diagonal light beams
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.foliageHighlight.copy(alpha = 0.36f * pulse), palette.auraColor.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(cx, gy - h * 0.70f),
            radius = h * 0.48f
        ),
        radius = h * 0.48f,
        center = Offset(cx, gy - h * 0.70f)
    )

    if (h >= 70f) {
        val beamPath = Path().apply {
            moveTo(cx - h * 0.34f, gy - h * 0.96f)
            lineTo(cx - h * 0.14f, gy - h * 0.96f)
            lineTo(cx + h * 0.14f, gy - h * 0.12f)
            lineTo(cx - h * 0.04f, gy - h * 0.12f)
            close()
        }
        drawPath(
            beamPath,
            brush = Brush.verticalGradient(
                colors = listOf(palette.foliageHighlight.copy(alpha = 0.16f * pulse), Color.Transparent),
                startY = gy - h * 0.96f,
                endY = gy - h * 0.12f
            )
        )
    }

    // Tall graceful warm chestnut trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = cx + sway * 0.35f, topY = forkY,
        baseHalfW = h * 0.068f, topHalfW = h * 0.032f,
        bendX = h * 0.02f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.11f
    )

    // Ascending V/Y-forked chalice limbs reaching skyward
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, forkY + h * 0.04f),
        ctrl = Offset(cx - h * 0.12f, forkY - h * 0.12f),
        end = Offset(cx - h * 0.22f + sway * 0.8f, gy - h * 0.68f),
        startW = h * 0.034f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, forkY + h * 0.04f),
        ctrl = Offset(cx + h * 0.12f, forkY - h * 0.12f),
        end = Offset(cx + h * 0.22f + sway * 0.8f, gy - h * 0.68f),
        startW = h * 0.034f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, forkY),
        ctrl = Offset(cx, forkY - h * 0.16f),
        end = Offset(cx + sway, gy - h * 0.84f),
        startW = h * 0.030f, endW = h * 0.010f, color = palette.barkTone
    )

    val deepAmber = Color(0xFF9C5400)
    val warmGold = palette.primaryFoliage
    val brightGold = palette.secondaryFoliage
    val sunHighlight = palette.foliageHighlight

    // Layered golden canopy fans
    drawPainterlyCanopyTuft(cx - h * 0.21f + sway * 0.8f, gy - h * 0.64f, h * 0.18f, h * 0.16f, deepAmber, warmGold, sunHighlight, seed = 2.0f)
    drawPainterlyCanopyTuft(cx + h * 0.21f + sway * 0.8f, gy - h * 0.64f, h * 0.18f, h * 0.16f, deepAmber, warmGold, sunHighlight, seed = 3.2f)
    drawPainterlyCanopyTuft(cx + sway * 0.9f, gy - h * 0.72f, h * 0.24f, h * 0.19f, deepAmber, brightGold, sunHighlight, seed = 4.5f)
    drawPainterlyCanopyTuft(cx - h * 0.11f + sway, gy - h * 0.81f, h * 0.17f, h * 0.14f, warmGold, brightGold, sunHighlight, seed = 5.7f)
    drawPainterlyCanopyTuft(cx + h * 0.11f + sway, gy - h * 0.81f, h * 0.17f, h * 0.14f, warmGold, brightGold, sunHighlight, seed = 6.9f)
    drawPainterlyCanopyTuft(cx + sway, gy - h * 0.89f, h * 0.16f, h * 0.13f, warmGold, sunHighlight, Color.White, seed = 8.1f)

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.68f, h * 0.40f, sunHighlight.copy(alpha = 0.85f), wind, 6)
    }
}

// =================================================================================================
// 4. AUTUMN MAPLE — High-shouldered angular boughs & pointed maple leaf clusters in amber/orange/red
// =================================================================================================
private fun DrawScope.drawAutumnMaple25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.020f
    val forkY = gy - h * 0.40f

    drawGroundAmbientShadow(cx, gy, h * 0.52f)

    drawSculptedTrunk(
        cx = cx, gy = gy, topX = cx + sway * 0.35f, topY = forkY,
        baseHalfW = h * 0.072f, topHalfW = h * 0.032f,
        bendX = -h * 0.015f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.12f
    )

    // Angular maple limbs
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, forkY + h * 0.03f),
        ctrl = Offset(cx - h * 0.14f, forkY - h * 0.08f),
        end = Offset(cx - h * 0.25f + sway * 0.8f, gy - h * 0.62f),
        startW = h * 0.036f, endW = h * 0.012f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, forkY + h * 0.02f),
        ctrl = Offset(cx + h * 0.15f, forkY - h * 0.09f),
        end = Offset(cx + h * 0.25f + sway * 0.8f, gy - h * 0.64f),
        startW = h * 0.036f, endW = h * 0.012f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, forkY),
        ctrl = Offset(cx + h * 0.02f, forkY - h * 0.16f),
        end = Offset(cx + sway, gy - h * 0.82f),
        startW = h * 0.032f, endW = h * 0.010f, color = palette.barkTone
    )

    val deepCrimson = Color(0xFF7D190E)
    val mapleRed = palette.primaryFoliage
    val burntOrange = palette.secondaryFoliage
    val amberGold = palette.foliageHighlight

    // Jagged multi-pointed maple foliage clusters
    drawMapleLeafCluster(cx - h * 0.23f + sway * 0.8f, gy - h * 0.59f, h * 0.19f, deepCrimson, mapleRed, burntOrange, seed = 1.4f)
    drawMapleLeafCluster(cx + h * 0.23f + sway * 0.8f, gy - h * 0.60f, h * 0.19f, deepCrimson, burntOrange, amberGold, seed = 2.6f)
    drawMapleLeafCluster(cx + sway * 0.85f, gy - h * 0.66f, h * 0.24f, deepCrimson, mapleRed, burntOrange, seed = 3.8f)
    drawMapleLeafCluster(cx - h * 0.13f + sway * 0.9f, gy - h * 0.77f, h * 0.19f, mapleRed, burntOrange, amberGold, seed = 5.0f)
    drawMapleLeafCluster(cx + h * 0.13f + sway * 0.9f, gy - h * 0.76f, h * 0.18f, mapleRed, burntOrange, amberGold, seed = 6.2f)
    drawMapleLeafCluster(cx + sway, gy - h * 0.87f, h * 0.17f, burntOrange, amberGold, Color(0xFFFFE599), seed = 7.5f)

    // Fallen autumn maple leaves resting near roots
    if (h >= 60f) {
        val leafOffsets = listOf(-0.22f, -0.10f, 0.12f, 0.25f)
        leafOffsets.forEachIndexed { idx, xOff ->
            drawOval(
                color = if (idx % 2 == 0) burntOrange else mapleRed,
                topLeft = Offset(cx + xOff * h, gy + h * (0.01f + (idx % 2) * 0.02f)),
                size = Size(h * 0.042f, h * 0.022f)
            )
        }
    }

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.55f, h * 0.36f, amberGold.copy(alpha = 0.78f), wind, 5)
    }
}

// =================================================================================================
// 5. MOONLIGHT WILLOW — Vaulted arched canopy & flowing cascading cool-blue weeping fronds
// =================================================================================================
private fun DrawScope.drawMoonlightWillow25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.028f
    val crownHubY = gy - h * 0.62f
    val crownHubX = cx + sway * 0.35f

    drawGroundAmbientShadow(cx, gy, h * 0.54f)

    // Cool nocturnal halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = 0.34f * pulse), Color.Transparent),
            center = Offset(cx, gy - h * 0.56f),
            radius = h * 0.48f
        ),
        radius = h * 0.48f,
        center = Offset(cx, gy - h * 0.56f)
    )

    // Graceful curved silver-slate trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = crownHubX, topY = crownHubY,
        baseHalfW = h * 0.068f, topHalfW = h * 0.030f,
        bendX = h * 0.04f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.12f
    )

    // Vaulted umbrella willow ribs arching left and right
    val ribOffsets = listOf(-0.26f, -0.14f, 0.0f, 0.14f, 0.26f)
    ribOffsets.forEach { rx ->
        drawOrganicBough(
            start = Offset(crownHubX, crownHubY),
            ctrl = Offset(cx + rx * h * 0.6f + sway * 0.6f, crownHubY - h * 0.18f),
            end = Offset(cx + rx * h + sway * 0.8f, crownHubY - h * 0.06f + abs(rx) * h * 0.16f),
            startW = h * 0.026f, endW = h * 0.009f, color = palette.barkTone
        )
    }

    val deepIndigo = Color(0xFF163254)
    val coolBlue = palette.primaryFoliage
    val moonBlue = palette.secondaryFoliage
    val silverMist = palette.foliageHighlight

    // Upper dome crown before tendrils cascade
    drawPainterlyCanopyTuft(cx - h * 0.14f + sway * 0.7f, gy - h * 0.74f, h * 0.18f, h * 0.13f, deepIndigo, coolBlue, silverMist, seed = 2.1f)
    drawPainterlyCanopyTuft(cx + h * 0.14f + sway * 0.7f, gy - h * 0.74f, h * 0.18f, h * 0.13f, deepIndigo, coolBlue, silverMist, seed = 3.5f)
    drawPainterlyCanopyTuft(cx + sway * 0.85f, gy - h * 0.82f, h * 0.22f, h * 0.15f, coolBlue, moonBlue, silverMist, seed = 4.9f)

    // Flowing cascading willow frond ribbons (13 layered weeping strands)
    val strandCount = 13
    for (i in 0 until strandCount) {
        val t = i.toFloat() / (strandCount - 1) - 0.5f // -0.5 .. 0.5
        val anchorX = cx + t * h * 0.66f + sway * 0.65f
        val anchorY = gy - h * 0.74f + abs(t) * h * 0.16f
        val dropLen = h * (0.56f - abs(t) * 0.22f)
        val endX = anchorX + sway * (1.25f + (i % 3) * 0.22f) + t * h * 0.06f
        val endY = (anchorY + dropLen).coerceAtMost(gy - h * 0.06f)

        val strandColor = when (i % 3) {
            0 -> deepIndigo.copy(alpha = 0.90f)
            1 -> moonBlue.copy(alpha = 0.88f)
            else -> silverMist.copy(alpha = 0.78f)
        }

        val strandPath = Path().apply {
            moveTo(anchorX, anchorY)
            cubicTo(
                anchorX + t * h * 0.08f + sway * 0.5f, anchorY + dropLen * 0.35f,
                endX - sway * 0.3f, anchorY + dropLen * 0.72f,
                endX, endY
            )
        }
        drawPath(
            path = strandPath,
            color = strandColor,
            style = Stroke(width = (h * 0.022f).coerceAtLeast(2f), cap = StrokeCap.Round)
        )

        // Tapered silver-blue leaf droplet at frond tip
        if (h >= 58f) {
            drawOval(
                color = if (i % 2 == 0) moonBlue else silverMist.copy(alpha = 0.88f),
                topLeft = Offset(endX - h * 0.012f, endY - h * 0.012f),
                size = Size(h * 0.024f, h * 0.042f)
            )
        }
    }

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.52f, h * 0.40f, silverMist.copy(alpha = 0.85f), wind, 6)
    }
}

// =================================================================================================
// 6. MYSTIC WISTERIA — Sculptural twisted trunk, pergola-like boughs & hanging violet racemes
// =================================================================================================
private fun DrawScope.drawMysticWisteria25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.022f
    val forkY = gy - h * 0.48f
    val forkX = cx + h * 0.03f + sway * 0.3f

    drawGroundAmbientShadow(cx, gy, h * 0.54f)

    // Twilight violet glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = 0.34f * pulse), Color.Transparent),
            center = Offset(cx, gy - h * 0.62f),
            radius = h * 0.45f
        ),
        radius = h * 0.45f,
        center = Offset(cx, gy - h * 0.62f)
    )

    // Sculptural gnarled twisting trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = forkX, topY = forkY,
        baseHalfW = h * 0.078f, topHalfW = h * 0.034f,
        bendX = -h * 0.065f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.13f
    )

    // Broad spreading pergola-style boughs
    drawOrganicBough(
        start = Offset(forkX, forkY + h * 0.02f),
        ctrl = Offset(cx - h * 0.18f, forkY - h * 0.10f),
        end = Offset(cx - h * 0.34f + sway * 0.7f, forkY - h * 0.12f),
        startW = h * 0.036f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(forkX, forkY),
        ctrl = Offset(cx + h * 0.20f, forkY - h * 0.12f),
        end = Offset(cx + h * 0.34f + sway * 0.7f, forkY - h * 0.10f),
        startW = h * 0.036f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(forkX, forkY),
        ctrl = Offset(cx - h * 0.04f, forkY - h * 0.18f),
        end = Offset(cx + sway, gy - h * 0.80f),
        startW = h * 0.032f, endW = h * 0.010f, color = palette.barkTone
    )

    val deepLeaf = Color(0xFF28204B)
    val midViolet = palette.primaryFoliage
    val brightViolet = palette.secondaryFoliage
    val lilacGlow = palette.foliageHighlight

    // Upper broad wisteria leaf crown
    drawPainterlyCanopyTuft(cx - h * 0.22f + sway * 0.7f, gy - h * 0.66f, h * 0.20f, h * 0.12f, deepLeaf, midViolet, lilacGlow, seed = 1.7f)
    drawPainterlyCanopyTuft(cx + h * 0.22f + sway * 0.7f, gy - h * 0.66f, h * 0.20f, h * 0.12f, deepLeaf, midViolet, lilacGlow, seed = 2.9f)
    drawPainterlyCanopyTuft(cx + sway * 0.9f, gy - h * 0.78f, h * 0.26f, h * 0.14f, deepLeaf, brightViolet, lilacGlow, seed = 4.1f)

    // Hanging tapering violet wisteria flower racemes (signature silhouette!)
    val racemes = listOf(
        Triple(-0.30f, -0.58f, 0.22f),
        Triple(-0.21f, -0.60f, 0.27f),
        Triple(-0.12f, -0.62f, 0.24f),
        Triple(-0.03f, -0.64f, 0.28f),
        Triple(0.06f, -0.63f, 0.25f),
        Triple(0.15f, -0.61f, 0.27f),
        Triple(0.24f, -0.59f, 0.23f),
        Triple(0.32f, -0.57f, 0.19f)
    )
    racemes.forEachIndexed { idx, (rx, ry, rLen) ->
        val topX = cx + rx * h + sway * 0.75f
        val topY = gy + ry * h
        val len = rLen * h
        val tipShift = sway * (0.9f + (idx % 3) * 0.25f)
        drawWisteriaRaceme(
            top = Offset(topX, topY),
            length = len,
            maxHalfW = h * 0.034f,
            tipShiftX = tipShift,
            darkViolet = midViolet,
            midViolet = brightViolet,
            tipLilac = lilacGlow
        )
    }

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.56f, h * 0.40f, lilacGlow.copy(alpha = 0.80f), wind, 5)
    }
}

// =================================================================================================
// 7. CRYSTAL BLOOM — Asymmetrical silver-jade boughs & subtle luminous fantasy crystal-petal blooms
// =================================================================================================
private fun DrawScope.drawCrystalBloom25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.020f
    val forkY = gy - h * 0.44f
    val forkX = cx + h * 0.02f + sway * 0.35f

    drawGroundAmbientShadow(cx, gy, h * 0.48f)

    // Controlled luminous fantasy aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = 0.38f * pulse), Color.Transparent),
            center = Offset(cx, gy - h * 0.66f),
            radius = h * 0.45f
        ),
        radius = h * 0.45f,
        center = Offset(cx, gy - h * 0.66f)
    )

    // Slender crystalline-jade trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = forkX, topY = forkY,
        baseHalfW = h * 0.056f, topHalfW = h * 0.024f,
        bendX = h * 0.035f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.10f
    )

    // Delicate asymmetrical forked limbs
    drawOrganicBough(
        start = Offset(forkX, forkY + h * 0.03f),
        ctrl = Offset(cx - h * 0.14f, forkY - h * 0.08f),
        end = Offset(cx - h * 0.25f + sway * 0.8f, gy - h * 0.66f),
        startW = h * 0.026f, endW = h * 0.008f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(forkX, forkY),
        ctrl = Offset(cx + h * 0.13f, forkY - h * 0.12f),
        end = Offset(cx + h * 0.24f + sway * 0.8f, gy - h * 0.72f),
        startW = h * 0.026f, endW = h * 0.008f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(forkX, forkY),
        ctrl = Offset(cx - h * 0.03f, forkY - h * 0.20f),
        end = Offset(cx - h * 0.04f + sway, gy - h * 0.84f),
        startW = h * 0.024f, endW = h * 0.008f, color = palette.barkTone
    )

    val deepTeal = Color(0xFF0E5C59)
    val midCrystal = palette.primaryFoliage
    val mintBloom = palette.secondaryFoliage
    val prismGlow = palette.foliageHighlight
    val orchidAccent = Color(0xFFD5B8FF)

    // Soft botanical petal base layers
    drawPainterlyCanopyTuft(cx - h * 0.22f + sway * 0.8f, gy - h * 0.64f, h * 0.16f, h * 0.13f, deepTeal, midCrystal, prismGlow, seed = 1.5f)
    drawPainterlyCanopyTuft(cx + h * 0.21f + sway * 0.8f, gy - h * 0.68f, h * 0.16f, h * 0.13f, deepTeal, mintBloom, prismGlow, seed = 2.7f)
    drawPainterlyCanopyTuft(cx + sway * 0.9f, gy - h * 0.78f, h * 0.20f, h * 0.16f, midCrystal, mintBloom, prismGlow, seed = 4.2f)

    // Faceted crystal-petal bloom clusters for signature silhouette
    val crystalCenters = listOf(
        Triple(cx - h * 0.24f + sway * 0.8f, gy - h * 0.65f, h * 0.085f),
        Triple(cx + h * 0.23f + sway * 0.8f, gy - h * 0.70f, h * 0.080f),
        Triple(cx - h * 0.06f + sway, gy - h * 0.85f, h * 0.095f),
        Triple(cx + h * 0.09f + sway * 0.9f, gy - h * 0.76f, h * 0.075f),
        Triple(cx - h * 0.11f + sway * 0.85f, gy - h * 0.71f, h * 0.070f)
    )
    crystalCenters.forEachIndexed { idx, (bx, by, br) ->
        drawCrystalBloomCluster(
            center = Offset(bx, by),
            radius = br,
            coreColor = if (idx % 2 == 0) mintBloom else orchidAccent,
            highlightColor = prismGlow
        )
    }

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.68f, h * 0.42f, prismGlow.copy(alpha = 0.85f), wind, 6)
    }
}

// =================================================================================================
// 8. SILVER BIRCH — Slender white-silver trunk with dark striations & airy silver-green foliage
// =================================================================================================
private fun DrawScope.drawSilverBirch25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.025f
    val mainTopY = gy - h * 0.74f
    val secTopY = gy - h * 0.62f

    drawGroundAmbientShadow(cx, gy, h * 0.42f)

    // Secondary slender companion birch stem (iconic birch grove silhouette)
    drawSculptedTrunk(
        cx = cx + h * 0.05f, gy = gy, topX = cx + h * 0.13f + sway * 0.8f, topY = secTopY,
        baseHalfW = h * 0.032f, topHalfW = h * 0.011f,
        bendX = h * 0.03f, barkTone = Color(0xFFBFC9C2), barkHighlight = Color(0xFFF2F6F3),
        rootSpread = h * 0.06f
    )

    // Primary tall slender silver birch trunk
    drawSculptedTrunk(
        cx = cx - h * 0.02f, gy = gy, topX = cx - h * 0.05f + sway * 0.7f, topY = mainTopY,
        baseHalfW = h * 0.044f, topHalfW = h * 0.013f,
        bendX = -h * 0.025f, barkTone = palette.barkTone, barkHighlight = Color(0xFFF6FAF7),
        rootSpread = h * 0.08f
    )

    // Iconic dark horizontal papery birch bark striations
    val striationColor = Color(0xFF2B3530)
    for (i in 1..6) {
        val frac = i * 0.11f
        val sy = gy - h * frac
        val sx = cx - h * 0.022f - h * 0.01f * frac + sway * frac * 0.5f
        val sw = h * (0.040f - frac * 0.024f)
        drawLine(
            color = striationColor.copy(alpha = 0.78f),
            start = Offset(sx - sw * 0.4f, sy),
            end = Offset(sx + sw * 0.6f, sy - h * 0.004f),
            strokeWidth = (h * 0.009f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }

    // Fine upright birch twigs
    val twigColor = Color(0xFF6B7D72)
    drawOrganicBough(Offset(cx - h * 0.04f + sway * 0.5f, gy - h * 0.46f), Offset(cx - h * 0.13f, gy - h * 0.58f), Offset(cx - h * 0.18f + sway * 0.8f, gy - h * 0.70f), h * 0.016f, h * 0.006f, twigColor)
    drawOrganicBough(Offset(cx - h * 0.04f + sway * 0.6f, gy - h * 0.56f), Offset(cx + h * 0.04f, gy - h * 0.68f), Offset(cx + h * 0.08f + sway * 0.9f, gy - h * 0.82f), h * 0.014f, h * 0.005f, twigColor)
    drawOrganicBough(Offset(cx + h * 0.10f + sway * 0.6f, gy - h * 0.44f), Offset(cx + h * 0.18f, gy - h * 0.54f), Offset(cx + h * 0.22f + sway * 0.9f, gy - h * 0.66f), h * 0.014f, h * 0.005f, twigColor)

    val deepSage = Color(0xFF28593E)
    val midSage = palette.primaryFoliage
    val lightSage = palette.secondaryFoliage
    val silverGreen = palette.foliageHighlight

    // Airy, feathered silver-green leaf sprigs (distinct open crown vs dense oak!)
    drawBirchSprigCluster(cx - h * 0.17f + sway * 0.8f, gy - h * 0.68f, h * 0.13f, deepSage, lightSage, silverGreen, seed = 1.2f)
    drawBirchSprigCluster(cx + h * 0.20f + sway * 0.9f, gy - h * 0.64f, h * 0.12f, deepSage, lightSage, silverGreen, seed = 2.5f)
    drawBirchSprigCluster(cx - h * 0.05f + sway * 0.9f, gy - h * 0.78f, h * 0.15f, midSage, lightSage, silverGreen, seed = 3.8f)
    drawBirchSprigCluster(cx + h * 0.09f + sway, gy - h * 0.77f, h * 0.13f, midSage, lightSage, silverGreen, seed = 5.1f)
    drawBirchSprigCluster(cx + sway, gy - h * 0.89f, h * 0.12f, midSage, lightSage, silverGreen, seed = 6.4f)

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.68f, h * 0.34f, silverGreen.copy(alpha = 0.74f), wind, 4)
    }
}

// =================================================================================================
// 9. SCARLET FLAME — Sweeping sinuous trunk & distinctive red-orange layered flame plumes
// =================================================================================================
private fun DrawScope.drawScarletFlame25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.022f
    val forkY = gy - h * 0.42f

    drawGroundAmbientShadow(cx, gy, h * 0.54f)

    // Warm ember glow behind canopy
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = 0.35f * pulse), Color.Transparent),
            center = Offset(cx, gy - h * 0.64f),
            radius = h * 0.46f
        ),
        radius = h * 0.46f,
        center = Offset(cx, gy - h * 0.64f)
    )

    // Sculptural dark charcoal-umber trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = cx + sway * 0.35f, topY = forkY,
        baseHalfW = h * 0.072f, topHalfW = h * 0.030f,
        bendX = h * 0.03f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.12f
    )

    // Wide sweeping sinuous flame-like boughs
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, forkY + h * 0.03f),
        ctrl = Offset(cx - h * 0.16f, forkY - h * 0.06f),
        end = Offset(cx - h * 0.31f + sway * 0.8f, gy - h * 0.58f),
        startW = h * 0.034f, endW = h * 0.010f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.3f, forkY + h * 0.02f),
        ctrl = Offset(cx + h * 0.18f, forkY - h * 0.08f),
        end = Offset(cx + h * 0.31f + sway * 0.8f, gy - h * 0.60f),
        startW = h * 0.034f, endW = h * 0.010f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, forkY),
        ctrl = Offset(cx - h * 0.02f, forkY - h * 0.18f),
        end = Offset(cx + sway, gy - h * 0.86f),
        startW = h * 0.030f, endW = h * 0.009f, color = palette.barkTone
    )

    val deepCrimson = Color(0xFF700D0D)
    val scarlet = palette.primaryFoliage
    val emberOrange = palette.secondaryFoliage
    val goldSpark = palette.foliageHighlight

    // Layered flame-swept horizontal & ascending foliage plumes
    drawFlamePlume(cx - h * 0.25f + sway * 0.8f, gy - h * 0.56f, h * 0.21f, h * 0.15f, -0.35f, deepCrimson, scarlet, emberOrange)
    drawFlamePlume(cx + h * 0.25f + sway * 0.8f, gy - h * 0.58f, h * 0.21f, h * 0.15f, 0.35f, deepCrimson, scarlet, emberOrange)
    drawFlamePlume(cx + sway * 0.85f, gy - h * 0.68f, h * 0.25f, h * 0.20f, 0.0f, scarlet, emberOrange, goldSpark)
    drawFlamePlume(cx - h * 0.12f + sway * 0.95f, gy - h * 0.78f, h * 0.18f, h * 0.16f, -0.18f, scarlet, emberOrange, goldSpark)
    drawFlamePlume(cx + h * 0.12f + sway * 0.95f, gy - h * 0.78f, h * 0.18f, h * 0.16f, 0.18f, scarlet, emberOrange, goldSpark)
    drawFlamePlume(cx + sway, gy - h * 0.90f, h * 0.15f, h * 0.15f, 0.0f, emberOrange, goldSpark, Color(0xFFFFE0A3))

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.66f, h * 0.42f, goldSpark.copy(alpha = 0.82f), wind, 6)
    }
}

// =================================================================================================
// 10. ANCIENT GUARDIAN — Monumental elder trunk, buttress roots, intricate branches & broad canopy
// =================================================================================================
private fun DrawScope.drawAncientGuardian25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.014f
    val forkY = gy - h * 0.42f

    drawGroundAmbientShadow(cx, gy, h * 0.64f)

    // Subtle emerald sanctuary aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = 0.36f * pulse), Color.Transparent),
            center = Offset(cx, gy - h * 0.62f),
            radius = h * 0.52f
        ),
        radius = h * 0.52f,
        center = Offset(cx, gy - h * 0.62f)
    )

    // Massive buttressed ancient trunk
    drawSculptedTrunk(
        cx = cx, gy = gy, topX = cx + sway * 0.25f, topY = forkY,
        baseHalfW = h * 0.115f, topHalfW = h * 0.048f,
        bendX = -h * 0.015f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.20f
    )

    // Glowing emerald heartwood fissure along trunk center
    if (h >= 54f) {
        val runePath = Path().apply {
            moveTo(cx - h * 0.01f, gy - h * 0.08f)
            quadraticTo(cx + h * 0.018f, gy - h * 0.22f, cx + sway * 0.2f, forkY + h * 0.04f)
        }
        drawPath(
            runePath,
            color = palette.foliageHighlight.copy(alpha = 0.55f * pulse.coerceAtMost(1.1f)),
            style = Stroke(width = (h * 0.014f).coerceAtLeast(1.5f), cap = StrokeCap.Round)
        )
    }

    // Intricate multi-tiered gnarled guardian boughs
    drawOrganicBough(Offset(cx, forkY + h * 0.06f), Offset(cx - h * 0.20f, forkY - h * 0.02f), Offset(cx - h * 0.34f + sway * 0.6f, gy - h * 0.52f), h * 0.048f, h * 0.014f, palette.barkTone)
    drawOrganicBough(Offset(cx, forkY + h * 0.05f), Offset(cx + h * 0.20f, forkY - h * 0.02f), Offset(cx + h * 0.34f + sway * 0.6f, gy - h * 0.52f), h * 0.048f, h * 0.014f, palette.barkTone)
    drawOrganicBough(Offset(cx, forkY), Offset(cx - h * 0.12f, forkY - h * 0.14f), Offset(cx - h * 0.18f + sway * 0.8f, gy - h * 0.72f), h * 0.040f, h * 0.012f, palette.barkTone)
    drawOrganicBough(Offset(cx, forkY), Offset(cx + h * 0.12f, forkY - h * 0.14f), Offset(cx + h * 0.18f + sway * 0.8f, gy - h * 0.72f), h * 0.040f, h * 0.012f, palette.barkTone)

    val deepCanopy = Color(0xFF082E24)
    val midTeal = palette.primaryFoliage
    val lushEmerald = palette.secondaryFoliage
    val mossRim = palette.foliageHighlight

    // Broad multi-tiered majestic elder canopy
    drawPainterlyCanopyTuft(cx - h * 0.28f + sway * 0.6f, gy - h * 0.55f, h * 0.22f, h * 0.14f, deepCanopy, midTeal, mossRim, seed = 1.3f)
    drawPainterlyCanopyTuft(cx + h * 0.28f + sway * 0.6f, gy - h * 0.55f, h * 0.22f, h * 0.14f, deepCanopy, midTeal, mossRim, seed = 2.7f)
    drawPainterlyCanopyTuft(cx + sway * 0.75f, gy - h * 0.65f, h * 0.32f, h * 0.19f, deepCanopy, lushEmerald, mossRim, seed = 4.1f)
    drawPainterlyCanopyTuft(cx - h * 0.16f + sway * 0.85f, gy - h * 0.76f, h * 0.23f, h * 0.15f, midTeal, lushEmerald, mossRim, seed = 5.4f)
    drawPainterlyCanopyTuft(cx + h * 0.16f + sway * 0.85f, gy - h * 0.76f, h * 0.23f, h * 0.15f, midTeal, lushEmerald, mossRim, seed = 6.8f)
    drawPainterlyCanopyTuft(cx + sway, gy - h * 0.86f, h * 0.24f, h * 0.16f, midTeal, lushEmerald, mossRim, seed = 8.0f)

    // Delicate hanging sanctuary moss strands beneath outer boughs
    if (h >= 62f) {
        val mossAnchors = listOf(-0.30f, -0.22f, 0.22f, 0.30f)
        mossAnchors.forEachIndexed { idx, rx ->
            val mx = cx + rx * h + sway * 0.7f
            val my = gy - h * 0.51f
            val mLen = h * (0.09f + (idx % 2) * 0.04f)
            drawLine(
                color = mossRim.copy(alpha = 0.52f),
                start = Offset(mx, my),
                end = Offset(mx + sway * 0.8f, my + mLen),
                strokeWidth = (h * 0.012f).coerceAtLeast(1.4f),
                cap = StrokeCap.Round
            )
        }
    }

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.68f, h * 0.45f, mossRim.copy(alpha = 0.85f), wind, 7)
    }
}

// =================================================================================================
// VIP SPECIES: TREE OF LOVE — Woven heart boughs & scalloped rose-blossom crown
// =================================================================================================
private fun DrawScope.drawTreeOfLove25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.020f
    val splitY = gy - h * 0.36f
    val crownH = h * 0.64f
    val crownW = h * 0.72f
    val heartCenterY = splitY - crownH * 0.46f

    drawGroundAmbientShadow(cx, gy, h * 0.50f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.seedGlow.copy(alpha = 0.34f * pulse), Color.Transparent),
            center = Offset(cx + sway, heartCenterY),
            radius = crownW * 0.62f
        ),
        radius = crownW * 0.62f,
        center = Offset(cx + sway, heartCenterY)
    )

    drawSculptedTrunk(
        cx = cx, gy = gy, topX = cx + sway * 0.35f, topY = splitY,
        baseHalfW = h * 0.072f, topHalfW = h * 0.034f,
        bendX = 0f, barkTone = palette.barkTone, barkHighlight = palette.barkTender,
        rootSpread = h * 0.11f
    )

    // Woven heart-forming boughs
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, splitY),
        ctrl = Offset(cx - crownW * 0.44f, splitY - crownH * 0.24f),
        end = Offset(cx - crownW * 0.20f + sway * 0.8f, splitY - crownH * 0.84f),
        startW = h * 0.036f, endW = h * 0.011f, color = palette.barkTone
    )
    drawOrganicBough(
        start = Offset(cx + sway * 0.35f, splitY),
        ctrl = Offset(cx + crownW * 0.44f, splitY - crownH * 0.24f),
        end = Offset(cx + crownW * 0.20f + sway * 0.8f, splitY - crownH * 0.84f),
        startW = h * 0.036f, endW = h * 0.011f, color = palette.barkTone
    )

    val deepRose = Color(0xFF880E4F)
    val roseMid = palette.primaryFoliage
    val roseLight = palette.secondaryFoliage
    val highlight = palette.foliageHighlight

    // Sculpted heart silhouette base + layered scalloped rose lobes
    val heartTopY = heartCenterY - crownH * 0.48f
    val heartBottomY = splitY + crownH * 0.04f
    val leftX = cx + sway - crownW * 0.48f
    val rightX = cx + sway + crownW * 0.48f

    val heartPath = Path().apply {
        moveTo(cx + sway, heartTopY + crownH * 0.24f)
        cubicTo(cx + sway - crownW * 0.24f, heartTopY, leftX, heartTopY, leftX, heartTopY + crownH * 0.34f)
        cubicTo(leftX, heartTopY + crownH * 0.64f, cx + sway - crownW * 0.24f, heartBottomY - crownH * 0.14f, cx + sway, heartBottomY)
        cubicTo(cx + sway + crownW * 0.24f, heartBottomY - crownH * 0.14f, rightX, heartTopY + crownH * 0.64f, rightX, heartTopY + crownH * 0.34f)
        cubicTo(rightX, heartTopY, cx + sway + crownW * 0.24f, heartTopY, cx + sway, heartTopY + crownH * 0.24f)
        close()
    }
    drawPath(
        heartPath,
        brush = Brush.verticalGradient(
            colors = listOf(roseLight, roseMid, deepRose),
            startY = heartTopY,
            endY = heartBottomY
        )
    )

    // Sculpted scalloped blossom tufts framing the heart lobes
    drawPainterlyCanopyTuft(cx - crownW * 0.24f + sway * 0.8f, heartCenterY - crownH * 0.20f, crownW * 0.22f, crownH * 0.18f, roseMid, roseLight, highlight, seed = 2.2f)
    drawPainterlyCanopyTuft(cx + crownW * 0.24f + sway * 0.8f, heartCenterY - crownH * 0.20f, crownW * 0.22f, crownH * 0.18f, roseMid, roseLight, highlight, seed = 4.5f)
    drawPainterlyCanopyTuft(cx + sway * 0.7f, heartCenterY + crownH * 0.14f, crownW * 0.20f, crownH * 0.16f, deepRose, roseMid, roseLight, seed = 6.1f)

    if (showParticles) {
        drawAmbientLeafMotes(cx, heartCenterY, crownW * 0.52f, highlight.copy(alpha = 0.85f), wind, 5)
    }
}

// =================================================================================================
// 12. ROYAL PEACOCK CELESTIA — Iridescent sapphire-teal fan crown, golden sap veins & perched peacock
// =================================================================================================
internal fun DrawScope.drawRoyalPeacockCelestia25D(
    cx: Float,
    gy: Float,
    h: Float,
    wind: Float,
    pulse: Float,
    palette: TreeVisualPalette,
    showParticles: Boolean
) {
    val sway = wind * h * 0.015f
    val trunkTopY = gy - h * 0.48f
    val deepSapphire = Color(0xFF04394A)
    val tealMid = palette.primaryFoliage
    val cyanBright = palette.secondaryFoliage
    val imperialGold = palette.foliageHighlight
    val royalPlum = Color(0xFF5D2D8C)

    drawGroundAmbientShadow(cx, gy, h * 0.58f)

    // Radiant celestial floor glow under the royal sanctuary tree
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                cyanBright.copy(alpha = 0.22f * pulse),
                imperialGold.copy(alpha = 0.08f),
                Color.Transparent
            ),
            center = Offset(cx, gy - h * 0.02f),
            radius = h * 0.36f
        ),
        topLeft = Offset(cx - h * 0.36f, gy - h * 0.10f),
        size = Size(h * 0.72f, h * 0.20f)
    )

    // Sculpted twilight-indigo trunk with sinuous posture
    drawSculptedTrunk(
        cx = cx,
        gy = gy,
        topX = cx - h * 0.02f + sway * 0.3f,
        topY = trunkTopY,
        baseHalfW = h * 0.080f,
        topHalfW = h * 0.036f,
        bendX = -h * 0.032f,
        barkTone = palette.barkTone,
        barkHighlight = palette.barkTender,
        rootSpread = h * 0.145f
    )

    // Golden celestial sap veins tracing elegantly up the indigo bark
    val goldVeinPath = Path().apply {
        moveTo(cx - h * 0.018f, gy - h * 0.04f)
        cubicTo(
            cx - h * 0.055f, gy - h * 0.19f,
            cx + h * 0.012f, gy - h * 0.33f,
            cx - h * 0.018f + sway * 0.25f, trunkTopY + h * 0.03f
        )
    }
    drawPath(
        path = goldVeinPath,
        brush = Brush.verticalGradient(
            colors = listOf(imperialGold.copy(alpha = 0.85f), cyanBright.copy(alpha = 0.55f), imperialGold.copy(alpha = 0.45f)),
            startY = trunkTopY,
            endY = gy
        ),
        style = Stroke(width = (h * 0.011f).coerceIn(1.2f, 3.2f), cap = StrokeCap.Round)
    )

    // Spreading primary boughs
    val crownBoughLeft = Offset(cx - h * 0.24f + sway * 0.75f, gy - h * 0.67f)
    val crownBoughMidLeft = Offset(cx - h * 0.11f + sway * 0.85f, gy - h * 0.80f)
    val crownApex = Offset(cx + sway, gy - h * 0.88f)
    val crownBoughRight = Offset(cx + h * 0.16f + sway * 0.85f, gy - h * 0.74f)

    // Dedicated sweeping right imperial perch branch (kept exposed so the sitting peacock is crystal-clear!)
    val perchOrigin = Offset(cx + sway * 0.25f, gy - h * 0.42f)
    val perchMid = Offset(cx + h * 0.17f + sway * 0.40f, gy - h * 0.46f)
    val perchTip = Offset(cx + h * 0.33f + sway * 0.55f, gy - h * 0.43f)

    drawOrganicBough(
        Offset(cx - h * 0.01f + sway * 0.3f, trunkTopY + h * 0.04f),
        Offset(cx - h * 0.15f, gy - h * 0.54f),
        crownBoughLeft,
        h * 0.036f, h * 0.012f, palette.barkTone
    )
    drawOrganicBough(
        Offset(cx - h * 0.02f + sway * 0.3f, trunkTopY),
        Offset(cx - h * 0.07f, gy - h * 0.68f),
        crownBoughMidLeft,
        h * 0.032f, h * 0.011f, palette.barkTone
    )
    drawOrganicBough(
        Offset(cx - h * 0.02f + sway * 0.3f, trunkTopY),
        Offset(cx + h * 0.02f, gy - h * 0.70f),
        crownApex,
        h * 0.030f, h * 0.010f, palette.barkTone
    )
    drawOrganicBough(
        Offset(cx + sway * 0.3f, trunkTopY + h * 0.02f),
        Offset(cx + h * 0.10f, gy - h * 0.62f),
        crownBoughRight,
        h * 0.032f, h * 0.011f, palette.barkTone
    )

    // Draw the sturdy right-hand perch limb + golden bark highlight
    drawOrganicBough(perchOrigin, perchMid, perchTip, h * 0.034f, h * 0.012f, palette.barkTone)
    drawOrganicBough(
        Offset(perchOrigin.x, perchOrigin.y - h * 0.008f),
        Offset(perchMid.x, perchMid.y - h * 0.006f),
        perchTip,
        h * 0.011f, h * 0.004f, palette.barkTender
    )

    // Back canopy depth tufts
    drawPeacockFeatherCanopyTuft(cx - h * 0.03f + sway * 0.8f, gy - h * 0.74f, h * 0.25f, h * 0.18f, deepSapphire, tealMid, cyanBright, seed = 1.4f)
    drawPeacockFeatherCanopyTuft(crownBoughLeft.x, crownBoughLeft.y, h * 0.18f, h * 0.14f, deepSapphire, tealMid, cyanBright, seed = 2.6f)
    drawPeacockFeatherCanopyTuft(crownBoughRight.x, crownBoughRight.y, h * 0.17f, h * 0.135f, deepSapphire, tealMid, royalPlum, seed = 3.9f)

    // Front iridescent layered crown lobes + glowing peacock-eye medallions (ocelli)
    drawPeacockFeatherCanopyTuft(crownBoughMidLeft.x, crownBoughMidLeft.y, h * 0.19f, h * 0.145f, tealMid, cyanBright, imperialGold, seed = 4.8f)
    drawPeacockFeatherCanopyTuft(crownApex.x, crownApex.y + h * 0.02f, h * 0.21f, h * 0.155f, deepSapphire, tealMid, imperialGold, seed = 5.7f)
    drawPeacockFeatherCanopyTuft(crownBoughRight.x + h * 0.04f, crownBoughRight.y + h * 0.05f, h * 0.13f, h * 0.105f, tealMid, cyanBright, imperialGold, seed = 6.5f)

    // Decorative luminous peacock-eye medallions nestled across the canopy
    val ocelliPositions = listOf(
        Offset(cx - h * 0.23f + sway * 0.8f, gy - h * 0.67f) to h * 0.030f,
        Offset(cx - h * 0.11f + sway * 0.9f, gy - h * 0.82f) to h * 0.034f,
        Offset(cx + sway, gy - h * 0.90f) to h * 0.036f,
        Offset(cx + h * 0.16f + sway * 0.9f, gy - h * 0.75f) to h * 0.032f,
        Offset(cx - h * 0.02f + sway * 0.8f, gy - h * 0.72f) to h * 0.028f
    )
    ocelliPositions.forEach { (pos, rad) ->
        drawPeacockOcellus(
            center = pos,
            radius = rad * (0.94f + 0.06f * pulse),
            goldColor = imperialGold,
            cyanColor = cyanBright,
            sapphireColor = Color(0xFF142A6E)
        )
    }

    // Hero feature: Royal Peacock perched serenely on the right imperial branch!
    val perchSeat = Offset(
        x = (perchOrigin.x * 0.20f + perchMid.x * 0.50f + perchTip.x * 0.30f),
        y = (perchOrigin.y * 0.20f + perchMid.y * 0.50f + perchTip.y * 0.30f) - h * 0.012f
    )
    drawPerchedPeacockOnBranch(
        perch = perchSeat,
        scale = h * 0.24f,
        pulse = pulse,
        wind = wind
    )

    if (showParticles) {
        drawAmbientLeafMotes(cx, gy - h * 0.74f, h * 0.34f, imperialGold.copy(alpha = 0.85f), wind, 5)
        drawAmbientLeafMotes(cx + h * 0.08f, gy - h * 0.58f, h * 0.24f, cyanBright.copy(alpha = 0.75f), -wind, 4)
    }
}

private fun DrawScope.drawPeacockFeatherCanopyTuft(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    shadowColor: Color,
    midColor: Color,
    iridescentHighlight: Color,
    seed: Float
) {
    drawPainterlyCanopyTuft(
        cx = cx,
        cy = cy,
        rx = rx,
        ry = ry,
        shadowColor = shadowColor,
        midColor = midColor,
        highlightColor = iridescentHighlight,
        seed = seed
    )
}

internal fun DrawScope.drawPeacockOcellus(
    center: Offset,
    radius: Float,
    goldColor: Color,
    cyanColor: Color,
    sapphireColor: Color
) {
    val r = radius.coerceAtLeast(2.2f)
    drawOval(
        color = goldColor.copy(alpha = 0.88f),
        topLeft = Offset(center.x - r * 0.92f, center.y - r * 1.1f),
        size = Size(r * 1.84f, r * 2.2f)
    )
    drawOval(
        color = cyanColor,
        topLeft = Offset(center.x - r * 0.64f, center.y - r * 0.76f),
        size = Size(r * 1.28f, r * 1.52f)
    )
    drawOval(
        color = sapphireColor,
        topLeft = Offset(center.x - r * 0.36f, center.y - r * 0.42f),
        size = Size(r * 0.72f, r * 0.84f)
    )
}

internal fun DrawScope.drawPerchedPeacockOnBranch(
    perch: Offset,
    scale: Float,
    pulse: Float,
    wind: Float
) {
    val s = scale.coerceAtLeast(16f)
    val peacockCobalt = Color(0xFF154CA8)
    val peacockNeckCyan = Color(0xFF19A9D8)
    val wingEmerald = Color(0xFF0E7A74)
    val wingTealLight = Color(0xFF2FE0C8)
    val royalGold = Color(0xFFFFD86B)
    val deepSapphireEye = Color(0xFF13225E)

    val tailSway = wind * s * 0.06f

    // 1. Flowing iridescent tail train draping gracefully below the perched branch
    val tailBase = Offset(perch.x + s * 0.08f, perch.y + s * 0.02f)
    for (strand in -1..1) {
        val spread = strand * s * 0.14f
        val trainEnd = Offset(perch.x + s * 0.48f + spread + tailSway, perch.y + s * 0.92f + strand * s * 0.04f)
        val trainCtrl = Offset(perch.x + s * 0.36f + spread * 0.5f, perch.y + s * 0.42f)
        val trainPath = Path().apply {
            moveTo(tailBase.x - s * 0.04f, tailBase.y)
            quadraticTo(trainCtrl.x - s * 0.06f, trainCtrl.y, trainEnd.x, trainEnd.y)
            quadraticTo(trainCtrl.x + s * 0.09f, trainCtrl.y, tailBase.x + s * 0.05f, tailBase.y + s * 0.03f)
            close()
        }
        drawPath(
            path = trainPath,
            brush = Brush.verticalGradient(
                colors = listOf(wingEmerald, peacockNeckCyan.copy(alpha = 0.92f), Color(0xFF0B5C68)),
                startY = tailBase.y,
                endY = trainEnd.y
            )
        )
        // Peacock eye medallions along each flowing tail plume
        val midPt = Offset(
            (tailBase.x + trainCtrl.x + trainEnd.x) / 3f + spread * 0.25f,
            (tailBase.y + trainCtrl.y + trainEnd.y) / 3f + s * 0.08f
        )
        drawPeacockOcellus(midPt, s * 0.055f, royalGold, wingTealLight, deepSapphireEye)
        drawPeacockOcellus(
            Offset(trainEnd.x - s * 0.02f, trainEnd.y - s * 0.05f),
            s * 0.065f * (0.95f + 0.05f * pulse),
            royalGold,
            wingTealLight,
            deepSapphireEye
        )
    }

    // 2. Golden legs & talons gripping the branch cleanly
    drawLine(
        color = royalGold,
        start = Offset(perch.x - s * 0.04f, perch.y - s * 0.04f),
        end = Offset(perch.x - s * 0.03f, perch.y + s * 0.03f),
        strokeWidth = (s * 0.025f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = royalGold,
        start = Offset(perch.x + s * 0.05f, perch.y - s * 0.04f),
        end = Offset(perch.x + s * 0.06f, perch.y + s * 0.03f),
        strokeWidth = (s * 0.025f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )

    // 3. Sculpted plump body resting on branch
    val bodyPath = Path().apply {
        moveTo(perch.x - s * 0.16f, perch.y - s * 0.12f)
        cubicTo(
            perch.x - s * 0.10f, perch.y - s * 0.28f,
            perch.x + s * 0.14f, perch.y - s * 0.24f,
            perch.x + s * 0.22f, perch.y - s * 0.04f
        )
        cubicTo(
            perch.x + s * 0.12f, perch.y + s * 0.03f,
            perch.x - s * 0.12f, perch.y + s * 0.02f,
            perch.x - s * 0.16f, perch.y - s * 0.12f
        )
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.linearGradient(
            colors = listOf(peacockNeckCyan, peacockCobalt, deepSapphireEye),
            start = Offset(perch.x - s * 0.16f, perch.y - s * 0.26f),
            end = Offset(perch.x + s * 0.20f, perch.y)
        )
    )

    // Folded iridescent emerald-gold wing
    val wingPath = Path().apply {
        moveTo(perch.x - s * 0.06f, perch.y - s * 0.16f)
        cubicTo(
            perch.x + s * 0.05f, perch.y - s * 0.21f,
            perch.x + s * 0.18f, perch.y - s * 0.14f,
            perch.x + s * 0.22f, perch.y - s * 0.02f
        )
        quadraticTo(perch.x + s * 0.06f, perch.y - s * 0.02f, perch.x - s * 0.06f, perch.y - s * 0.16f)
        close()
    }
    drawPath(
        path = wingPath,
        brush = Brush.linearGradient(
            colors = listOf(wingTealLight, wingEmerald, royalGold.copy(alpha = 0.72f)),
            start = Offset(perch.x - s * 0.06f, perch.y - s * 0.18f),
            end = Offset(perch.x + s * 0.22f, perch.y - s * 0.02f)
        )
    )

    // 4. Graceful S-curved sapphire neck & head (facing left toward the trunk canopy!)
    val headCenter = Offset(perch.x - s * 0.16f, perch.y - s * 0.42f)
    val neckPath = Path().apply {
        moveTo(perch.x - s * 0.15f, perch.y - s * 0.12f)
        cubicTo(
            perch.x - s * 0.22f, perch.y - s * 0.24f,
            perch.x - s * 0.08f, perch.y - s * 0.34f,
            headCenter.x, headCenter.y
        )
    }
    drawPath(
        path = neckPath,
        brush = Brush.verticalGradient(
            colors = listOf(peacockNeckCyan, peacockCobalt),
            startY = headCenter.y,
            endY = perch.y - s * 0.12f
        ),
        style = Stroke(width = (s * 0.095f).coerceAtLeast(3.5f), cap = StrokeCap.Round)
    )

    // Sculpted head + white eye patch + eye + golden beak
    drawCircle(color = peacockCobalt, radius = (s * 0.075f).coerceAtLeast(2.8f), center = headCenter)
    drawOval(
        color = Color(0xFFF5FFFA),
        topLeft = Offset(headCenter.x - s * 0.048f, headCenter.y - s * 0.028f),
        size = Size(s * 0.056f, s * 0.040f)
    )
    drawCircle(color = Color(0xFF0A0D18), radius = (s * 0.018f).coerceAtLeast(1f), center = Offset(headCenter.x - s * 0.022f, headCenter.y - s * 0.008f))

    val beakPath = Path().apply {
        moveTo(headCenter.x - s * 0.06f, headCenter.y - s * 0.01f)
        lineTo(headCenter.x - s * 0.155f, headCenter.y + s * 0.022f)
        lineTo(headCenter.x - s * 0.055f, headCenter.y + s * 0.032f)
        close()
    }
    drawPath(beakPath, color = royalGold)

    // 5. Three royal golden-tipped crown crest plumes on the peacock's head
    for (c in -1..1) {
        val crestTip = Offset(headCenter.x + c * s * 0.045f + s * 0.03f, headCenter.y - s * 0.18f + kotlin.math.abs(c) * s * 0.02f)
        drawLine(
            color = royalGold,
            start = Offset(headCenter.x, headCenter.y - s * 0.055f),
            end = crestTip,
            strokeWidth = (s * 0.014f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = wingTealLight,
            radius = (s * 0.024f).coerceAtLeast(1.4f),
            center = crestTip
        )
        drawCircle(
            color = royalGold,
            radius = (s * 0.012f).coerceAtLeast(0.8f),
            center = crestTip
        )
    }
}

// =================================================================================================
// SHARED 2.5D PAINTERLY BOTANICAL PRIMITIVES (Zero plain rectangles, circles, or triangles)
// =================================================================================================

internal fun DrawScope.drawGroundAmbientShadow(cx: Float, gy: Float, width: Float) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66040906), Color.Transparent),
            center = Offset(cx, gy + width * 0.04f),
            radius = width * 0.55f
        ),
        topLeft = Offset(cx - width * 0.5f, gy - width * 0.07f),
        size = Size(width, width * 0.18f)
    )
}

internal fun DrawScope.drawSculptedTrunk(
    cx: Float,
    gy: Float,
    topX: Float,
    topY: Float,
    baseHalfW: Float,
    topHalfW: Float,
    bendX: Float,
    barkTone: Color,
    barkHighlight: Color,
    rootSpread: Float
) {
    val h = gy - topY
    val barkShadow = lerp(barkTone, Color.Black, 0.42f)

    // Root buttress flares gripping the ground
    val rootPath = Path().apply {
        moveTo(cx - rootSpread, gy + baseHalfW * 0.20f)
        quadraticTo(cx - baseHalfW * 1.05f, gy - h * 0.06f, cx - baseHalfW * 0.75f, gy - h * 0.26f)
        lineTo(cx + baseHalfW * 0.75f, gy - h * 0.26f)
        quadraticTo(cx + baseHalfW * 1.05f, gy - h * 0.06f, cx + rootSpread, gy + baseHalfW * 0.20f)
        quadraticTo(cx, gy + baseHalfW * 0.34f, cx - rootSpread, gy + baseHalfW * 0.20f)
        close()
    }
    drawPath(
        path = rootPath,
        brush = Brush.horizontalGradient(
            colors = listOf(barkHighlight.copy(alpha = 0.7f), barkTone, barkShadow),
            startX = cx - rootSpread,
            endX = cx + rootSpread
        )
    )

    // Curved tapered trunk body with 3D cylindrical bark shading
    val trunkPath = Path().apply {
        moveTo(cx - baseHalfW, gy)
        cubicTo(
            cx - baseHalfW * 0.75f + bendX, gy - h * 0.34f,
            topX - topHalfW * 1.25f - bendX * 0.4f, gy - h * 0.70f,
            topX - topHalfW, topY
        )
        lineTo(topX + topHalfW, topY)
        cubicTo(
            topX + topHalfW * 1.25f - bendX * 0.4f, gy - h * 0.70f,
            cx + baseHalfW * 0.75f + bendX, gy - h * 0.34f,
            cx + baseHalfW, gy
        )
        close()
    }
    drawPath(
        path = trunkPath,
        brush = Brush.horizontalGradient(
            colors = listOf(barkHighlight, barkTone, barkShadow),
            startX = cx - baseHalfW,
            endX = cx + baseHalfW
        )
    )
}

internal fun DrawScope.drawOrganicBough(
    start: Offset,
    ctrl: Offset,
    end: Offset,
    startW: Float,
    endW: Float,
    color: Color
) {
    val mid = Offset(
        0.25f * start.x + 0.5f * ctrl.x + 0.25f * end.x,
        0.25f * start.y + 0.5f * ctrl.y + 0.25f * end.y
    )
    val bough1 = Path().apply {
        moveTo(start.x, start.y)
        quadraticTo((start.x + ctrl.x) * 0.5f, (start.y + ctrl.y) * 0.5f, mid.x, mid.y)
    }
    val bough2 = Path().apply {
        moveTo(mid.x, mid.y)
        quadraticTo((ctrl.x + end.x) * 0.5f, (ctrl.y + end.y) * 0.5f, end.x, end.y)
    }
    drawPath(bough1, color = color, style = Stroke(width = startW.coerceAtLeast(1.8f), cap = StrokeCap.Round))
    drawPath(bough2, color = color, style = Stroke(width = ((startW + endW) * 0.5f).coerceAtLeast(1.2f), cap = StrokeCap.Round))
}

/**
 * Draws an organic multi-scalloped foliage tuft (3-layer 2.5D painterly depth):
 * 1. Deep underside shadow lobe
 * 2. Directional midtone botanical crown
 * 3. Sunlit upper-left leaf crest highlight
 */
internal fun DrawScope.drawPainterlyCanopyTuft(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    shadowColor: Color,
    midColor: Color,
    highlightColor: Color,
    seed: Float
) {
    val shadowPath = buildScallopedLobePath(cx + rx * 0.05f, cy + ry * 0.14f, rx * 1.03f, ry * 0.98f, lobes = 7, seed = seed)
    drawPath(shadowPath, color = shadowColor)

    val mainPath = buildScallopedLobePath(cx, cy, rx, ry, lobes = 7, seed = seed)
    drawPath(
        path = mainPath,
        brush = Brush.verticalGradient(
            colors = listOf(lerp(midColor, highlightColor, 0.22f), midColor, shadowColor.copy(alpha = 0.85f)),
            startY = cy - ry,
            endY = cy + ry
        )
    )

    val rimPath = buildScallopedLobePath(cx - rx * 0.12f, cy - ry * 0.24f, rx * 0.66f, ry * 0.52f, lobes = 5, seed = seed + 0.7f)
    drawPath(
        path = rimPath,
        brush = Brush.verticalGradient(
            colors = listOf(highlightColor.copy(alpha = 0.78f), midColor.copy(alpha = 0.08f)),
            startY = cy - ry * 0.75f,
            endY = cy + ry * 0.20f
        )
    )
}

private fun buildScallopedLobePath(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    lobes: Int,
    seed: Float
): Path {
    val path = Path()
    val step = (2.0 * PI / lobes).toFloat()
    val pts = List(lobes) { i ->
        val angle = i * step + seed * 0.3f
        val jitter = 0.90f + 0.18f * sin(i * 2.1f + seed)
        Offset(cx + cos(angle) * rx * jitter, cy + sin(angle) * ry * jitter)
    }
    val startMid = Offset((pts.last().x + pts.first().x) * 0.5f, (pts.last().y + pts.first().y) * 0.5f)
    path.moveTo(startMid.x, startMid.y)
    for (i in pts.indices) {
        val curr = pts[i]
        val next = pts[(i + 1) % pts.size]
        val mid = Offset((curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
        val bulge = 1.18f + 0.08f * cos(i * 1.7f + seed)
        val ctrl = Offset(cx + (curr.x - cx) * bulge, cy + (curr.y - cy) * bulge)
        path.quadraticTo(ctrl.x, ctrl.y, mid.x, mid.y)
    }
    path.close()
    return path
}

/**
 * Pointed jagged maple leaf cluster for Autumn Maple.
 */
private fun DrawScope.drawMapleLeafCluster(
    cx: Float,
    cy: Float,
    r: Float,
    shadowColor: Color,
    midColor: Color,
    tipColor: Color,
    seed: Float
) {
    val tips = 9
    fun buildStarPath(ox: Float, oy: Float, rad: Float): Path {
        val p = Path()
        val total = tips * 2
        for (i in 0 until total) {
            val angle = (i * PI / tips).toFloat() + seed
            val isPeak = i % 2 == 0
            val scale = if (isPeak) (0.94f + 0.16f * sin(i + seed)) else 0.62f
            val px = ox + cos(angle) * rad * scale
            val py = oy + sin(angle) * rad * scale * 0.84f
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        return p
    }

    drawPath(buildStarPath(cx + r * 0.06f, cy + r * 0.10f, r * 1.02f), color = shadowColor)
    drawPath(
        buildStarPath(cx, cy, r),
        brush = Brush.verticalGradient(
            colors = listOf(tipColor, midColor, shadowColor),
            startY = cy - r,
            endY = cy + r
        )
    )
}

/**
 * Hanging tapering wisteria raceme flower cluster for Mystic Wisteria.
 */
internal fun DrawScope.drawWisteriaRaceme(
    top: Offset,
    length: Float,
    maxHalfW: Float,
    tipShiftX: Float,
    darkViolet: Color,
    midViolet: Color,
    tipLilac: Color
) {
    val tip = Offset(top.x + tipShiftX, top.y + length)
    val racemePath = Path().apply {
        moveTo(top.x - maxHalfW * 0.65f, top.y)
        cubicTo(
            top.x - maxHalfW * 1.15f, top.y + length * 0.28f,
            tip.x - maxHalfW * 0.55f, top.y + length * 0.72f,
            tip.x, tip.y
        )
        cubicTo(
            tip.x + maxHalfW * 0.55f, top.y + length * 0.72f,
            top.x + maxHalfW * 1.15f, top.y + length * 0.28f,
            top.x + maxHalfW * 0.65f, top.y
        )
        close()
    }
    drawPath(
        path = racemePath,
        brush = Brush.verticalGradient(
            colors = listOf(darkViolet, midViolet, tipLilac),
            startY = top.y,
            endY = tip.y
        )
    )
}

/**
 * Faceted crystal-petal bloom cluster for Crystal Bloom.
 */
internal fun DrawScope.drawCrystalBloomCluster(
    center: Offset,
    radius: Float,
    coreColor: Color,
    highlightColor: Color
) {
    val petals = 6
    for (i in 0 until petals) {
        val angle = (i * 2.0 * PI / petals).toFloat()
        val tip = Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius)
        val left = Offset(center.x + cos(angle - 0.38f) * radius * 0.45f, center.y + sin(angle - 0.38f) * radius * 0.45f)
        val right = Offset(center.x + cos(angle + 0.38f) * radius * 0.45f, center.y + sin(angle + 0.38f) * radius * 0.45f)
        val facet = Path().apply {
            moveTo(center.x, center.y)
            lineTo(left.x, left.y)
            lineTo(tip.x, tip.y)
            lineTo(right.x, right.y)
            close()
        }
        drawPath(
            facet,
            brush = Brush.linearGradient(
                colors = listOf(highlightColor.copy(alpha = 0.92f), coreColor.copy(alpha = 0.85f)),
                start = tip,
                end = center
            )
        )
    }
    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = radius * 0.16f, center = center)
}

/**
 * Airy diamond-leaf sprig cluster for Silver Birch.
 */
internal fun DrawScope.drawBirchSprigCluster(
    cx: Float,
    cy: Float,
    r: Float,
    deepColor: Color,
    midColor: Color,
    lightColor: Color,
    seed: Float
) {
    val leaves = 7
    for (i in 0 until leaves) {
        val angle = (i * 2.0 * PI / leaves).toFloat() + seed
        val dist = r * (0.35f + 0.35f * sin(i * 1.9f + seed).let { (it + 1f) * 0.5f })
        val lx = cx + cos(angle) * dist
        val ly = cy + sin(angle) * dist * 0.78f
        val leafLen = r * 0.52f
        val leafW = r * 0.28f

        val leafPath = Path().apply {
            moveTo(lx, ly - leafLen * 0.5f)
            quadraticTo(lx + leafW, ly, lx, ly + leafLen * 0.5f)
            quadraticTo(lx - leafW, ly, lx, ly - leafLen * 0.5f)
            close()
        }
        val fill = when (i % 3) {
            0 -> deepColor
            1 -> midColor
            else -> lightColor
        }
        drawPath(leafPath, color = fill.copy(alpha = 0.92f))
    }
}

/**
 * Wind-swept flame leaf plume for Scarlet Flame.
 */
internal fun DrawScope.drawFlamePlume(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    tilt: Float,
    deepColor: Color,
    midColor: Color,
    tipColor: Color
) {
    val plumePath = Path().apply {
        moveTo(cx, cy + ry * 0.65f)
        cubicTo(
            cx - rx * 1.05f, cy + ry * 0.25f,
            cx - rx * 0.75f + tilt * rx, cy - ry * 0.55f,
            cx + tilt * rx * 1.4f, cy - ry
        )
        cubicTo(
            cx + rx * 0.75f + tilt * rx, cy - ry * 0.45f,
            cx + rx * 1.05f, cy + ry * 0.25f,
            cx, cy + ry * 0.65f
        )
        close()
    }
    drawPath(
        path = plumePath,
        brush = Brush.verticalGradient(
            colors = listOf(tipColor, midColor, deepColor),
            startY = cy - ry,
            endY = cy + ry * 0.65f
        )
    )
}

/**
 * Individual 5-petal sakura blossom rosette accent.
 */
internal fun DrawScope.drawBlossomRosette(
    center: Offset,
    petalRadius: Float,
    petalColor: Color,
    stamenColor: Color
) {
    for (i in 0 until 5) {
        val angle = (i * 2.0 * PI / 5.0).toFloat()
        val px = center.x + cos(angle) * petalRadius * 0.85f
        val py = center.y + sin(angle) * petalRadius * 0.85f
        drawCircle(color = petalColor, radius = petalRadius * 0.62f, center = Offset(px, py))
    }
    drawCircle(color = stamenColor, radius = petalRadius * 0.34f, center = center)
}

internal fun DrawScope.drawAmbientLeafMotes(
    cx: Float,
    cy: Float,
    spread: Float,
    color: Color,
    wind: Float,
    count: Int
) {
    for (i in 0 until count) {
        val angle = (i * 2.0 * PI / count).toFloat() + wind * 0.18f
        val mx = cx + cos(angle) * spread * (0.65f + (i % 2) * 0.22f)
        val my = cy + sin(angle) * spread * 0.55f
        drawCircle(
            color = color,
            radius = (spread * 0.028f).coerceIn(1.8f, 4.2f),
            center = Offset(mx, my)
        )
    }
}

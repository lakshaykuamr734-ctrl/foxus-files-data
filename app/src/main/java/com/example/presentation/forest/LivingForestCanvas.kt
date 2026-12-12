package com.example.presentation.forest

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.input.pointer.pointerInput
import com.example.domain.model.Tree
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeCatalogItem
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.tree.drawStylizedSpeciesTreeAtStage
import kotlin.math.cos
import kotlin.math.sin

/**
 * Stylized 2.5D miniature forest diorama rendering the user's actual planted
 * trees at their genuine growth stages alongside the currently selected species,
 * complete with layered terrain, winding emerald stream, mossy stepping stones,
 * atmospheric mist, and subtle sun/moon volumetric light shafts.
 */
@Composable
fun LivingForestCanvas(
    trees: List<Tree>,
    treeCount: Int,
    forestLevel: Int,
    isNight: Boolean,
    selectedTreeId: Long? = null,
    onTreeTapped: ((Tree) -> Unit)? = null,
    activeCatalogItem: TreeCatalogItem = TreeCatalog.DEFAULT_TREE,
    activeSpeciesStage: TreeGrowthStage = TreeGrowthStage.SEED,
    activeSpeciesStageProgress: Float = 0f,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shouldAnimate = !reducedMotion && com.example.ui.theme.LocalAppInForeground.current
    val staticZeroState = remember { mutableFloatStateOf(0f) }
    val staticQuarterState = remember { mutableFloatStateOf(0.25f) }
    val staticOneState = remember { mutableFloatStateOf(1f) }

    val windSwayState: State<Float>
    val leafPhaseState: State<Float>
    val sunPulseState: State<Float>

    if (shouldAnimate) {
        val infiniteTransition = rememberInfiniteTransition(label = "forest_ambient")
        windSwayState = infiniteTransition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wind"
        )
        leafPhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "leaf_phase"
        )
        sunPulseState = infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sun_pulse"
        )
    } else {
        windSwayState = staticZeroState
        leafPhaseState = staticQuarterState
        sunPulseState = staticOneState
    }

    // Concrete list of trees earned from real completed focus sessions
    val effectiveTrees = remember(trees, treeCount, activeCatalogItem.id, activeSpeciesStage) {
        when {
            trees.isNotEmpty() -> trees
            treeCount > 0 -> List(treeCount) { index ->
                Tree(id = (index + 1).toLong(), species = activeCatalogItem.id, growthLevel = activeSpeciesStage.stageNumber)
            }
            else -> emptyList()
        }
    }

    val renderItems = remember(effectiveTrees) {
        effectiveTrees.mapIndexed { index, tree ->
            val (slotX, slotY, slotScale) = getStableTreeSlot(index, effectiveTrees.size)
            val treeIdentifier = tree.species.ifBlank { tree.treeId }
            val item = TreeCatalog.findBySpeciesOrId(treeIdentifier)
            ForestTreeRenderItem(
                tree = tree,
                catalogItem = item,
                relX = slotX,
                relY = slotY,
                scale = slotScale,
                treeIndex = index
            )
        }.sortedBy { it.relY }
    }

    val gestureModifier = if (onTreeTapped != null && effectiveTrees.isNotEmpty()) {
        modifier
            .fillMaxSize()
            .pointerInput(effectiveTrees) {
                detectTapGestures { tapOffset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (w <= 0f || h <= 0f) return@detectTapGestures

                    val slotsWithTrees = effectiveTrees.mapIndexed { index, tree ->
                        val (slotX, slotY, slotScale) = getStableTreeSlot(index, effectiveTrees.size)
                        val treeCenterX = w * slotX
                        val treeBaseY = h * slotY
                        val treeH = h * slotScale
                        val treeW = treeH * 0.72f
                        val topY = treeBaseY - treeH

                        val left = treeCenterX - (treeW / 2f).coerceAtLeast(32f)
                        val right = treeCenterX + (treeW / 2f).coerceAtLeast(32f)
                        val bottom = treeBaseY + 18f
                        val top = topY - 16f

                        Triple(tree, slotY, tapOffset.x in left..right && tapOffset.y in top..bottom)
                    }.sortedByDescending { it.second }

                    val tapped = slotsWithTrees.firstOrNull { it.third }?.first
                    if (tapped != null) {
                        onTreeTapped(tapped)
                    }
                }
            }
    } else {
        modifier.fillMaxSize()
    }

    // Pre-render the static landscape AND multi-layer procedural trees into a hardware-backed offscreen ImageBitmap.
    // Rebuilt ONLY when size, trees, isNight, selection, or active species change -> 1 GPU blit per frame!
    val sceneCacheModifier = Modifier.drawWithCache {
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
            val skyBrush = if (isNight) {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF060E0A), Color(0xFF0C1C15), Color(0xFF132920), Color(0xFF193529)),
                    startY = 0f,
                    endY = h * 0.76f
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFCCE6DA), Color(0xFFE3F2EB), Color(0xFFF3FAF6)),
                    startY = 0f,
                    endY = h * 0.76f
                )
            }
            val mountainBrush = Brush.verticalGradient(
                colors = if (isNight) listOf(Color(0xFF10221A), Color(0xFF172F24))
                else listOf(Color(0xFF9EC3B2), Color(0xFFBBD7CA)),
                startY = h * 0.42f,
                endY = h * 0.68f
            )
            val mountainPath = Path().apply {
                moveTo(0f, h * 0.58f)
                cubicTo(w * 0.18f, h * 0.46f, w * 0.36f, h * 0.53f, w * 0.54f, h * 0.43f)
                cubicTo(w * 0.72f, h * 0.38f, w * 0.88f, h * 0.48f, w, h * 0.45f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val mistBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    if (isNight) Color(0x388DEB75) else Color(0x45FFFFFF),
                    Color.Transparent
                ),
                startY = h * 0.50f,
                endY = h * 0.65f
            )
            val midHillBrush = Brush.verticalGradient(
                colors = if (isNight) listOf(Color(0xFF163024), Color(0xFF11261C))
                else listOf(Color(0xFF7CA792), Color(0xFF5D8A74)),
                startY = h * 0.56f,
                endY = h * 0.78f
            )
            val hillPath = Path().apply {
                moveTo(0f, h * 0.63f)
                cubicTo(w * 0.28f, h * 0.56f, w * 0.66f, h * 0.66f, w, h * 0.59f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val plateauTopBrush = Brush.verticalGradient(
                colors = if (isNight) listOf(Color(0xFF214A35), Color(0xFF173627), Color(0xFF0E2118))
                else listOf(Color(0xFF478365), Color(0xFF33634B), Color(0xFF234736)),
                startY = h * 0.67f,
                endY = h * 0.94f
            )
            val fgPath = Path().apply {
                moveTo(0f, h * 0.72f)
                cubicTo(w * 0.24f, h * 0.66f, w * 0.62f, h * 0.73f, w, h * 0.68f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val ridgeHighlightPath = Path().apply {
                moveTo(0f, h * 0.72f)
                cubicTo(w * 0.24f, h * 0.66f, w * 0.62f, h * 0.73f, w, h * 0.68f)
            }
            val soilStrataPath = Path().apply {
                moveTo(0f, h * 0.93f)
                cubicTo(w * 0.35f, h * 0.91f, w * 0.68f, h * 0.95f, w, h * 0.92f)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }
            val soilBrush = Brush.verticalGradient(
                colors = if (isNight) listOf(Color(0xFF1A2920), Color(0xFF0A120E))
                else listOf(Color(0xFF3A4D3E), Color(0xFF212D23)),
                startY = h * 0.91f,
                endY = h
            )
            val brookPath = Path().apply {
                moveTo(w * 0.16f, h * 0.71f)
                cubicTo(w * 0.34f, h * 0.76f, w * 0.18f, h * 0.84f, w * 0.44f, h * 0.89f)
                cubicTo(w * 0.64f, h * 0.93f, w * 0.82f, h * 0.90f, w * 0.96f, h * 0.95f)
            }
            val brookInnerBrush = Brush.linearGradient(
                colors = if (isNight) listOf(Color(0x4D54C7AC), Color(0x708DEB75), Color(0x4454C7AC))
                else listOf(Color(0x8881DFD0), Color(0xAAAEFFF0), Color(0x8881DFD0)),
                start = Offset(w * 0.16f, h * 0.71f),
                end = Offset(w * 0.96f, h * 0.95f)
            )

            drawRect(brush = skyBrush, size = size)
            drawPath(mountainPath, brush = mountainBrush)
            drawRect(brush = mistBrush, topLeft = Offset(0f, h * 0.50f), size = Size(w, h * 0.15f))
            drawPath(hillPath, brush = midHillBrush)
            drawPath(fgPath, brush = plateauTopBrush)
            drawPath(
                path = ridgeHighlightPath,
                color = if (isNight) Color(0x448DEB75) else Color(0x55C8F5CF),
                style = Stroke(width = 2.6f, cap = StrokeCap.Round)
            )
            drawPath(path = soilStrataPath, brush = soilBrush)
            drawPath(
                path = brookPath,
                color = if (isNight) Color(0x332D8B74) else Color(0x4452B7A8),
                style = Stroke(width = (w * 0.042f).coerceIn(10f, 22f), cap = StrokeCap.Round)
            )
            drawPath(
                path = brookPath,
                brush = brookInnerBrush,
                style = Stroke(width = (w * 0.020f).coerceIn(4f, 10f), cap = StrokeCap.Round)
            )
            drawMossyStoneCluster(w * 0.13f, h * 0.84f, w * 0.045f, isNight)
            drawMossyStoneCluster(w * 0.85f, h * 0.81f, w * 0.042f, isNight)
            drawMossyStoneCluster(w * 0.60f, h * 0.89f, w * 0.036f, isNight)

            // Volumetric rays (static beam layer)
            val orbCenter = Offset(w * 0.76f, h * 0.20f)
            val baseOrbRadius = w * 0.068f
            val orbColor = if (isNight) Color(0xFFE8FAEC) else Color(0xFFFFE590)
            drawCircle(color = orbColor, radius = baseOrbRadius, center = orbCenter)
            val rayColor = if (isNight) Color(0x168DEB75) else Color(0x1DFFF5C0)
            for (r in 0..2) {
                val spreadX = w * (0.18f + r * 0.24f)
                val rayPath = Path().apply {
                    moveTo(orbCenter.x - baseOrbRadius * 0.4f, orbCenter.y + baseOrbRadius * 0.3f)
                    lineTo(orbCenter.x + baseOrbRadius * 0.5f, orbCenter.y + baseOrbRadius * 0.3f)
                    lineTo(spreadX + w * 0.16f, h * 0.88f)
                    lineTo(spreadX - w * 0.04f, h * 0.88f)
                    close()
                }
                drawPath(
                    path = rayPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(rayColor, Color.Transparent),
                        startY = orbCenter.y,
                        endY = h * 0.88f
                    )
                )
            }

            // Distant organic woodland treeline
            val distantCanopyColor = if (isNight) Color(0xFF12271D) else Color(0xFF567F6C)
            for (i in 0..9) {
                val px = w * (0.05f + i * 0.105f)
                val py = h * (0.60f + sin(i * 1.4f) * 0.025f)
                val treeH = h * (0.068f + (i % 3) * 0.012f)
                drawDistantWoodlandCrown(px, py, treeH, distantCanopyColor, 0f)
            }

            // Planted trees (cached cleanly into the offscreen bitmap!)
            val activeAlreadyPlanted = effectiveTrees.any {
                TreeCatalog.findBySpeciesOrId(it.species.ifBlank { it.treeId }).id == activeCatalogItem.id
            }

            if (effectiveTrees.isEmpty()) {
                val heroX = w * 0.50f
                val heroY = h * 0.82f
                drawSanctuaryPedestalGlow(heroX, heroY, h * 0.28f, activeCatalogItem.palette.auraColor, 1f)
                drawStylizedSpeciesTreeAtStage(
                    item = activeCatalogItem,
                    stage = activeSpeciesStage,
                    baseX = heroX,
                    groundY = heroY,
                    areaHeight = h * 0.44f,
                    stageProgress = activeSpeciesStageProgress.coerceAtLeast(0.45f),
                    wind = 0f,
                    pulse = 1f,
                    isNight = isNight,
                    showAmbientParticles = false
                )
            } else {
                for (renderItem in renderItems) {
                    val posX = w * renderItem.relX
                    val posY = h * renderItem.relY
                    val treeHeight = h * renderItem.scale
                    val isSelected = selectedTreeId != null && renderItem.tree.id == selectedTreeId
                    val matchesActiveSpecies = renderItem.catalogItem.id == activeCatalogItem.id

                    val shadowW = treeHeight * 0.42f
                    val shadowH = treeHeight * 0.09f
                    drawOval(
                        color = if (isNight) Color(0x73060E0A) else Color(0x3D10261E),
                        topLeft = Offset(posX - shadowW / 2f, posY - shadowH * 0.4f),
                        size = Size(shadowW, shadowH)
                    )

                    if (isSelected) {
                        drawCircle(
                            color = Color(0x558DEB75),
                            radius = treeHeight * 0.56f,
                            center = Offset(posX, posY - treeHeight * 0.5f)
                        )
                        drawCircle(
                            color = Color(0xFFD8F7DC),
                            radius = treeHeight * 0.58f,
                            center = Offset(posX, posY - treeHeight * 0.5f),
                            style = Stroke(width = 2.5f)
                        )
                    } else if (matchesActiveSpecies) {
                        drawOval(
                            color = activeCatalogItem.palette.auraColor.copy(alpha = 0.35f),
                            topLeft = Offset(posX - treeHeight * 0.28f, posY - treeHeight * 0.06f),
                            size = Size(treeHeight * 0.56f, treeHeight * 0.14f)
                        )
                    }

                    val treeStage = resolveForestPlantedTreeStage(renderItem.tree)
                    drawStylizedSpeciesTreeAtStage(
                        item = renderItem.catalogItem,
                        stage = treeStage,
                        baseX = posX,
                        groundY = posY,
                        areaHeight = treeHeight,
                        stageProgress = 1f,
                        wind = ((renderItem.treeIndex % 3) - 1) * 0.25f,
                        pulse = 1f,
                        isNight = isNight,
                        showAmbientParticles = false
                    )
                }

                if (!activeAlreadyPlanted) {
                    val nurseryX = w * 0.50f
                    val nurseryY = h * 0.88f
                    drawSanctuaryPedestalGlow(nurseryX, nurseryY, h * 0.22f, activeCatalogItem.palette.auraColor, 1f)
                    drawStylizedSpeciesTreeAtStage(
                        item = activeCatalogItem,
                        stage = activeSpeciesStage,
                        baseX = nurseryX,
                        groundY = nurseryY,
                        areaHeight = h * 0.27f,
                        stageProgress = activeSpeciesStageProgress.coerceAtLeast(0.45f),
                        wind = 0f,
                        pulse = 1f,
                        isNight = isNight,
                        showAmbientParticles = false
                    )
                }

                val floraCount = minOf(effectiveTrees.size * 2 + 4, 30)
                val flowerColors = if (isNight) {
                    listOf(Color(0xFFCE93D8), Color(0xFF8DEB75), Color(0xFFFFF59D), Color(0xFF80CBC4))
                } else {
                    listOf(Color(0xFFE91E63), Color(0xFFFFB300), Color(0xFF8E24AA), Color(0xFF43A047))
                }
                for (f in 0 until floraCount) {
                    val fX = w * (0.07f + ((f * 0.173f) % 0.86f))
                    val fY = h * (0.79f + ((f * 0.137f) % 0.11f))
                    val fColor = flowerColors[f % flowerColors.size]
                    val fRadius = 2.0f + (f % 3) * 0.55f
                    drawCircle(color = fColor.copy(alpha = 0.85f), radius = fRadius, center = Offset(fX, fY))
                    drawCircle(color = Color(0xFFFFF9C4), radius = fRadius * 0.42f, center = Offset(fX, fY))
                }
            }
        }

        onDrawBehind {
            drawImage(offscreenBitmap)
        }
    }

    val moteColor = activeCatalogItem.palette.customParticleColor
        ?: if (isNight) Color(0x998DEB75) else Color(0x9952B765)
    val orbHaloColor = if (isNight) Color(0x408DEB75) else Color(0x4DFFDF78)

    // Compose once; read animation States ONLY inside Canvas draw scope -> ZERO recompositions per second!
    Box(modifier = gestureModifier) {
        Canvas(modifier = Modifier.fillMaxSize().then(sceneCacheModifier)) {}
        ForestAtmosphereOverlay(
            isNight = isNight,
            reducedMotion = reducedMotion,
            forestLevel = forestLevel,
            moteColor = moteColor,
            orbHaloColor = orbHaloColor,
            windSwayState = windSwayState,
            leafPhaseState = leafPhaseState,
            sunPulseState = sunPulseState,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun ForestAtmosphereOverlay(
    isNight: Boolean,
    reducedMotion: Boolean,
    forestLevel: Int,
    moteColor: Color,
    orbHaloColor: Color,
    windSwayState: State<Float>,
    leafPhaseState: State<Float>,
    sunPulseState: State<Float>,
    modifier: Modifier = Modifier
) {
    val frondPath = remember { Path() }
    Canvas(
        modifier = modifier.graphicsLayer {
            // Isolate dynamic atmosphere particles into its own hardware layer
        }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val windSway = windSwayState.value
        val leafPhase = leafPhaseState.value
        val sunPulse = sunPulseState.value

        if (isNight) {
            for (s in 0..10) {
                val sx = w * (0.07f + ((s * 0.193f) % 0.86f))
                val sy = h * (0.06f + ((s * 0.137f) % 0.34f))
                val twinkle = if (!reducedMotion) {
                    0.25f + 0.45f * ((sin(leafPhase * 6.28f + s * 1.4f) + 1f) * 0.5f)
                } else 0.55f
                drawCircle(
                    color = Color(0xFFD8F5E0).copy(alpha = twinkle),
                    radius = if (s % 3 == 0) 1.8f else 1.1f,
                    center = Offset(sx, sy)
                )
            }
        }

        val orbCenter = Offset(w * 0.76f, h * 0.20f)
        val haloRadius = (w * 0.068f * sunPulse * 2.5f).coerceAtLeast(1f)
        drawCircle(
            color = orbHaloColor.copy(alpha = if (isNight) 0.18f else 0.22f),
            radius = haloRadius,
            center = orbCenter
        )

        drawCornerFernClump(frondPath, w * 0.05f, h * 0.91f, h * 0.08f, true, isNight, windSway)
        drawCornerFernClump(frondPath, w * 0.95f, h * 0.91f, h * 0.075f, false, isNight, windSway)

        val particleCount = (6 + forestLevel.coerceAtMost(6))
        for (i in 0 until particleCount) {
            val progressOffset = (leafPhase + (i * (1f / particleCount))) % 1f
            val lx = w * ((progressOffset * 1.15f - 0.08f))
            val ly = h * (0.38f + sin((progressOffset * 6.28f) + i * 1.1f) * 0.18f)
            val radius = 1.6f + (i % 3) * 0.7f
            drawCircle(color = moteColor, radius = radius, center = Offset(lx, ly))
        }
    }
}

private fun DrawScope.drawSanctuaryPedestalGlow(
    cx: Float,
    gy: Float,
    width: Float,
    auraColor: Color,
    pulse: Float
) {
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(auraColor.copy(alpha = 0.45f * pulse), Color.Transparent),
            center = Offset(cx, gy - width * 0.04f),
            radius = width * 0.65f
        ),
        topLeft = Offset(cx - width * 0.65f, gy - width * 0.20f),
        size = Size(width * 1.3f, width * 0.36f)
    )
    drawOval(
        color = Color(0x448DEB75),
        topLeft = Offset(cx - width * 0.36f, gy - width * 0.06f),
        size = Size(width * 0.72f, width * 0.12f),
        style = Stroke(width = 1.6f)
    )
}

private fun DrawScope.drawMossyStoneCluster(cx: Float, gy: Float, scale: Float, isNight: Boolean) {
    val stoneDark = if (isNight) Color(0xFF1D2D27) else Color(0xFF5D6B64)
    val stoneLight = if (isNight) Color(0xFF334B41) else Color(0xFF83968D)
    val moss = if (isNight) Color(0xFF2D6648) else Color(0xFF4CA273)

    drawOval(color = Color(0x44000000), topLeft = Offset(cx - scale * 0.8f, gy), size = Size(scale * 1.6f, scale * 0.4f))
    drawOval(
        brush = Brush.verticalGradient(listOf(stoneLight, stoneDark), startY = gy - scale * 0.5f, endY = gy + scale * 0.25f),
        topLeft = Offset(cx - scale * 0.65f, gy - scale * 0.42f),
        size = Size(scale * 1.3f, scale * 0.68f)
    )
    drawOval(
        color = moss.copy(alpha = 0.85f),
        topLeft = Offset(cx - scale * 0.48f, gy - scale * 0.45f),
        size = Size(scale * 0.85f, scale * 0.26f)
    )
    drawOval(
        color = stoneLight,
        topLeft = Offset(cx + scale * 0.42f, gy - scale * 0.22f),
        size = Size(scale * 0.56f, scale * 0.34f)
    )
}

private fun DrawScope.drawCornerFernClump(
    reusablePath: Path,
    cx: Float,
    gy: Float,
    height: Float,
    leanRight: Boolean,
    isNight: Boolean,
    wind: Float
) {
    val fernColor = if (isNight) Color(0xFF1E5238) else Color(0xFF3C7E5A)
    val dir = if (leanRight) 1f else -1f
    val strokeWidth = (height * 0.10f).coerceIn(2f, 4.5f)
    for (i in 0..2) {
        val spread = (0.35f + i * 0.35f) * dir
        val tipX = cx + height * spread * 0.9f + wind * height * 0.08f
        val tipY = gy - height * (0.95f - i * 0.16f)
        reusablePath.reset()
        reusablePath.moveTo(cx, gy)
        reusablePath.quadraticTo(cx + height * spread * 0.35f, gy - height * 0.7f, tipX, tipY)
        drawPath(
            path = reusablePath,
            color = fernColor.copy(alpha = 0.85f - i * 0.12f),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

/**
 * Deterministic and stable slot allocator for trees in the Personal Forest diorama.
 * Balanced across background ridge, mid meadow terraces, and foreground focal clearing.
 */
internal fun getStableTreeSlot(index: Int, totalTrees: Int): Triple<Float, Float, Float> {
    val primaryAnchors = listOf(
        Triple(0.50f, 0.80f, 0.27f), // Hero Center Terrace
        Triple(0.27f, 0.79f, 0.23f), // Left Front
        Triple(0.73f, 0.79f, 0.23f), // Right Front
        Triple(0.14f, 0.82f, 0.22f), // Far Left Front
        Triple(0.86f, 0.82f, 0.22f), // Far Right Front
        Triple(0.38f, 0.76f, 0.20f), // Mid Left
        Triple(0.62f, 0.76f, 0.20f), // Mid Right
        Triple(0.21f, 0.74f, 0.18f), // Upper Mid Left
        Triple(0.79f, 0.74f, 0.18f), // Upper Mid Right
        Triple(0.50f, 0.73f, 0.18f), // Upper Mid Center
        Triple(0.32f, 0.85f, 0.25f), // Foreground Left
        Triple(0.68f, 0.85f, 0.25f), // Foreground Right
        Triple(0.08f, 0.76f, 0.18f), // Outer Left
        Triple(0.92f, 0.76f, 0.18f), // Outer Right
        Triple(0.43f, 0.84f, 0.23f), // Foreground Mid Left
        Triple(0.57f, 0.84f, 0.23f), // Foreground Mid Right
        Triple(0.16f, 0.71f, 0.16f), // Deep Ridge Left
        Triple(0.84f, 0.71f, 0.16f), // Deep Ridge Right
        Triple(0.30f, 0.70f, 0.15f), // Far Slope Left
        Triple(0.70f, 0.70f, 0.15f), // Far Slope Right
        Triple(0.45f, 0.69f, 0.15f), // Back Crest Left
        Triple(0.55f, 0.69f, 0.15f), // Back Crest Right
        Triple(0.10f, 0.87f, 0.24f), // Low Left Edge
        Triple(0.90f, 0.87f, 0.24f), // Low Right Edge
        Triple(0.50f, 0.88f, 0.26f), // Front Center Stage
        Triple(0.24f, 0.88f, 0.23f), // Front Left Stage
        Triple(0.76f, 0.88f, 0.23f), // Front Right Stage
        Triple(0.38f, 0.87f, 0.24f), // Front Accent Left
        Triple(0.62f, 0.87f, 0.24f), // Front Accent Right
        Triple(0.50f, 0.68f, 0.14f)  // Peak Summit Anchor
    )

    if (index < primaryAnchors.size) {
        val anchor = primaryAnchors[index]
        val boostedScale = when {
            totalTrees <= 1 -> 0.42f
            totalTrees <= 3 -> (anchor.third * 1.32f).coerceAtMost(0.40f)
            totalTrees <= 6 -> (anchor.third * 1.15f).coerceAtMost(0.36f)
            else -> anchor.third
        }
        return Triple(anchor.first, anchor.second, boostedScale)
    }

    val offset = index - primaryAnchors.size
    val phiX = 0.61803398875f
    val phiY = 0.38196601125f
    val relX = 0.07f + ((offset * phiX) % 1f) * 0.86f
    val relY = 0.69f + ((offset * phiY) % 1f) * 0.18f
    val scale = 0.15f + (relY - 0.69f) * 0.55f
    return Triple(relX, relY, scale)
}

/**
 * Completed focus sessions grow the session's tree all the way to a full specimen,
 * so any completed tree planted in My Forest renders at its full species maturity.
 */
internal fun resolveForestPlantedTreeStage(tree: Tree): TreeGrowthStage {
    return if (tree.completionStatus.equals("COMPLETED", ignoreCase = true)) {
        TreeGrowthStage.MATURE
    } else {
        TreeGrowthStage.fromStageNumber(tree.growthLevel)
    }
}

private fun DrawScope.drawDistantWoodlandCrown(
    x: Float,
    baseY: Float,
    height: Float,
    color: Color,
    wind: Float
) {
    val crownW = height * 0.74f
    val swayX = x + wind
    val trunkPath = Path().apply {
        moveTo(x - height * 0.045f, baseY)
        lineTo(x + height * 0.045f, baseY)
        lineTo(x + wind * 0.3f + height * 0.02f, baseY - height * 0.35f)
        lineTo(x + wind * 0.3f - height * 0.02f, baseY - height * 0.35f)
        close()
    }
    drawPath(trunkPath, color = color.copy(alpha = 0.8f))

    val crownPath = Path().apply {
        moveTo(swayX - crownW * 0.48f, baseY - height * 0.25f)
        cubicTo(
            swayX - crownW * 0.60f, baseY - height * 0.62f,
            swayX - crownW * 0.25f, baseY - height * 0.96f,
            swayX, baseY - height * 1.02f
        )
        cubicTo(
            swayX + crownW * 0.26f, baseY - height * 0.96f,
            swayX + crownW * 0.60f, baseY - height * 0.62f,
            swayX + crownW * 0.48f, baseY - height * 0.25f
        )
        quadraticTo(swayX, baseY - height * 0.16f, swayX - crownW * 0.48f, baseY - height * 0.25f)
        close()
    }
    drawPath(crownPath, color = color)
}

private data class ForestTreeRenderItem(
    val tree: Tree,
    val catalogItem: TreeCatalogItem,
    val relX: Float,
    val relY: Float,
    val scale: Float,
    val treeIndex: Int
)

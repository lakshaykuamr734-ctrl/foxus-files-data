package com.example.presentation.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.profile.ParsedCartoonAvatar

/**
 * Hand-drawn comic-ink circular toon portrait renderer.
 * Styled with bold black ink outlines, flat comic fills, and vibrant circle backdrops,
 * cached cleanly inside `drawWithCache` for zero per-frame allocations.
 */
@Composable
fun CartoonAvatarCanvas(
    avatar: ParsedCartoonAvatar,
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val character = avatar.character
    val backdrop = avatar.backdrop

    val cachedDrawModifier = Modifier.drawWithCache {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val inkColor = Color(0xFF101214)
        val inkStrokeWidth = (w * 0.036f).coerceIn(1.6f, 4.5f)
        val inkStroke = Stroke(width = inkStrokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val detailStroke = Stroke(width = (inkStrokeWidth * 0.72f).coerceAtLeast(1.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)

        val bgBrush = Brush.verticalGradient(
            colors = listOf(Color(backdrop.topColorArgb), Color(backdrop.bottomColorArgb)),
            startY = 0f,
            endY = h
        )
        val ringColor = Color(backdrop.ringColorArgb)
        val skinColor = Color(character.skinColorArgb)
        val skinShadow = Color(
            red = (skinColor.red * 0.86f).coerceIn(0f, 1f),
            green = (skinColor.green * 0.84f).coerceIn(0f, 1f),
            blue = (skinColor.blue * 0.82f).coerceIn(0f, 1f),
            alpha = 1f
        )
        val hairColor = Color(character.hairColorArgb)
        val outfitColor = Color(character.outfitColorArgb)
        val detailColor = Color(character.detailColorArgb)

        val torsoPath = Path().apply {
            moveTo(cx - w * 0.34f, h * 1.03f)
            cubicTo(cx - w * 0.36f, h * 0.78f, cx - w * 0.25f, h * 0.67f, cx - w * 0.09f, h * 0.67f)
            lineTo(cx + w * 0.09f, h * 0.67f)
            cubicTo(cx + w * 0.25f, h * 0.67f, cx + w * 0.36f, h * 0.78f, cx + w * 0.34f, h * 1.03f)
            close()
        }

        val hairPath = buildToonHairPath(character.id, w, h)
        val armLeftPath = Path().apply {
            moveTo(cx - w * 0.25f, h * 0.86f)
            quadraticTo(cx - w * 0.08f, h * 0.83f, cx + w * 0.14f, h * 0.89f)
            lineTo(cx + w * 0.12f, h * 0.99f)
            lineTo(cx - w * 0.24f, h * 0.98f)
            close()
        }
        val armRightPath = Path().apply {
            moveTo(cx + w * 0.25f, h * 0.85f)
            quadraticTo(cx + w * 0.06f, h * 0.84f, cx - w * 0.12f, h * 0.91f)
            lineTo(cx - w * 0.08f, h * 1.02f)
            lineTo(cx + w * 0.27f, h * 0.99f)
            close()
        }
        val shadesPath = Path().apply {
            // Left chunky comic frame
            moveTo(cx - w * 0.18f, h * 0.40f)
            lineTo(cx - w * 0.02f, h * 0.40f)
            lineTo(cx - w * 0.04f, h * 0.49f)
            quadraticTo(cx - w * 0.11f, h * 0.51f, cx - w * 0.17f, h * 0.47f)
            close()
            // Right chunky comic frame
            moveTo(cx + w * 0.02f, h * 0.40f)
            lineTo(cx + w * 0.19f, h * 0.40f)
            lineTo(cx + w * 0.18f, h * 0.47f)
            quadraticTo(cx + w * 0.11f, h * 0.51f, cx + w * 0.04f, h * 0.49f)
            close()
        }

        onDrawBehind {
            // 1. Vibrant flat comic circle backdrop
            drawCircle(brush = bgBrush, radius = w * 0.5f, center = Offset(cx, cy))

            // Subtle comic halftone highlight dot cluster on top-left
            drawCircle(color = Color.White.copy(alpha = 0.14f), radius = w * 0.18f, center = Offset(w * 0.26f, h * 0.24f))

            // 2. Crewneck tee / hoodie torso + ink outline
            drawPath(path = torsoPath, color = outfitColor)
            drawPath(path = torsoPath, color = inkColor, style = inkStroke)

            // 3. Neck + chin cast shadow
            val neckW = w * 0.16f
            val neckH = h * 0.14f
            drawRoundRect(
                color = skinColor,
                topLeft = Offset(cx - neckW * 0.5f, h * 0.58f),
                size = Size(neckW, neckH),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = inkColor,
                topLeft = Offset(cx - neckW * 0.5f, h * 0.58f),
                size = Size(neckW, neckH),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
                style = inkStroke
            )

            // T-shirt / hoodie collar line
            if (character.id == "hoodie_coder") {
                drawLine(color = detailColor, start = Offset(cx - w * 0.06f, h * 0.69f), end = Offset(cx - w * 0.06f, h * 0.82f), strokeWidth = inkStrokeWidth * 0.8f, cap = StrokeCap.Round)
                drawLine(color = detailColor, start = Offset(cx + w * 0.06f, h * 0.69f), end = Offset(cx + w * 0.06f, h * 0.82f), strokeWidth = inkStrokeWidth * 0.8f, cap = StrokeCap.Round)
            } else {
                drawArc(
                    color = inkColor,
                    startAngle = 10f,
                    sweepAngle = 160f,
                    useCenter = false,
                    topLeft = Offset(cx - w * 0.11f, h * 0.64f),
                    size = Size(w * 0.22f, h * 0.09f),
                    style = detailStroke
                )
            }

            // Folded cool arms silhouette for cool_shades / cap_sprinter / beanie_artist
            if (character.id == "cool_shades" || character.id == "cap_sprinter" || character.id == "beanie_artist") {
                drawPath(path = armLeftPath, color = skinColor)
                drawPath(path = armLeftPath, color = inkColor, style = detailStroke)
                drawPath(path = armRightPath, color = skinColor)
                drawPath(path = armRightPath, color = inkColor, style = detailStroke)
            }

            // 4. Ears behind head with comic ink line
            val earY = h * 0.46f
            drawCircle(color = skinColor, radius = w * 0.062f, center = Offset(cx - w * 0.21f, earY))
            drawCircle(color = inkColor, radius = w * 0.062f, center = Offset(cx - w * 0.21f, earY), style = inkStroke)
            drawCircle(color = skinColor, radius = w * 0.062f, center = Offset(cx + w * 0.21f, earY))
            drawCircle(color = inkColor, radius = w * 0.062f, center = Offset(cx + w * 0.21f, earY), style = inkStroke)

            // 5. Toon head silhouette with crisp jawline + thick black ink border
            val headLeft = cx - w * 0.205f
            val headTop = h * 0.24f
            val headW = w * 0.41f
            val headH = h * 0.39f
            drawRoundRect(
                color = skinColor,
                topLeft = Offset(headLeft, headTop),
                size = Size(headW, headH),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.19f)
            )
            // Subtle jaw shadow accent
            drawArc(
                color = skinShadow.copy(alpha = 0.55f),
                startAngle = 25f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(headLeft + w * 0.04f, headTop + headH * 0.55f),
                size = Size(headW - w * 0.08f, headH * 0.36f),
                style = Stroke(width = inkStrokeWidth * 0.9f, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = inkColor,
                topLeft = Offset(headLeft, headTop),
                size = Size(headW, headH),
                cornerRadius = CornerRadius(w * 0.18f, w * 0.19f),
                style = inkStroke
            )

            // 6. Styled comic hair / cap / beanie / headphones
            drawPath(path = hairPath, color = hairColor)
            drawPath(path = hairPath, color = inkColor, style = detailStroke)
            drawToonHeadAccessory(
                characterId = character.id,
                w = w,
                h = h,
                hairColor = hairColor,
                detailColor = detailColor,
                inkColor = inkColor,
                inkStroke = detailStroke
            )

            // 7. Eyes / Comic Shades / Glasses + Smirk + Cheek puffs
            drawToonFaceFeatures(
                characterId = character.id,
                w = w,
                h = h,
                inkColor = inkColor,
                detailColor = detailColor,
                detailStroke = detailStroke,
                shadesPath = shadesPath
            )

            // 8. Outer crisp toon ring border
            drawCircle(
                color = ringColor.copy(alpha = 0.85f),
                radius = w * 0.485f,
                center = Offset(cx, cy),
                style = Stroke(width = inkStrokeWidth * 0.9f)
            )
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .then(cachedDrawModifier)
    ) {}
}

private fun buildToonHairPath(characterId: String, w: Float, h: Float): Path {
    val cx = w * 0.5f
    return Path().apply {
        when (characterId) {
            "cool_shades", "cap_sprinter" -> {
                // Bold boxy pompadour / cropped fade silhouette like classic toon avatar
                moveTo(cx - w * 0.21f, h * 0.36f)
                lineTo(cx - w * 0.19f, h * 0.18f)
                quadraticTo(cx, h * 0.14f, cx + w * 0.19f, h * 0.17f)
                lineTo(cx + w * 0.21f, h * 0.35f)
                quadraticTo(cx + w * 0.13f, h * 0.29f, cx, h * 0.30f)
                quadraticTo(cx - w * 0.13f, h * 0.29f, cx - w * 0.21f, h * 0.36f)
                close()
            }
            "focus_girl" -> {
                // Sleek bob & top bun
                moveTo(cx - w * 0.24f, h * 0.46f)
                cubicTo(cx - w * 0.25f, h * 0.17f, cx + w * 0.25f, h * 0.17f, cx + w * 0.24f, h * 0.46f)
                quadraticTo(cx + w * 0.12f, h * 0.28f, cx, h * 0.31f)
                quadraticTo(cx - w * 0.12f, h * 0.28f, cx - w * 0.24f, h * 0.46f)
                close()
            }
            "scholar_glasses", "beanie_artist" -> {
                // Curly/wavy side-swept top hair
                moveTo(cx - w * 0.22f, h * 0.38f)
                cubicTo(cx - w * 0.23f, h * 0.16f, cx + w * 0.23f, h * 0.16f, cx + w * 0.22f, h * 0.38f)
                quadraticTo(cx + w * 0.08f, h * 0.28f, cx - w * 0.02f, h * 0.33f)
                quadraticTo(cx - w * 0.14f, h * 0.29f, cx - w * 0.22f, h * 0.38f)
                close()
            }
            else -> {
                // Clean spiky / layered cut
                moveTo(cx - w * 0.21f, h * 0.37f)
                lineTo(cx - w * 0.17f, h * 0.20f)
                lineTo(cx - w * 0.04f, h * 0.16f)
                lineTo(cx + w * 0.09f, h * 0.18f)
                lineTo(cx + w * 0.20f, h * 0.22f)
                lineTo(cx + w * 0.21f, h * 0.37f)
                quadraticTo(cx, h * 0.28f, cx - w * 0.21f, h * 0.37f)
                close()
            }
        }
    }
}

private fun DrawScope.drawToonHeadAccessory(
    characterId: String,
    w: Float,
    h: Float,
    hairColor: Color,
    detailColor: Color,
    inkColor: Color,
    inkStroke: Stroke
) {
    val cx = w * 0.5f
    when (characterId) {
        "focus_girl" -> {
            drawCircle(color = hairColor, radius = w * 0.095f, center = Offset(cx + w * 0.08f, h * 0.16f))
            drawCircle(color = inkColor, radius = w * 0.095f, center = Offset(cx + w * 0.08f, h * 0.16f), style = inkStroke)
        }
        "beanie_artist" -> {
            drawArc(
                color = detailColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - w * 0.22f, h * 0.12f),
                size = Size(w * 0.44f, h * 0.34f)
            )
            drawRoundRect(
                color = detailColor,
                topLeft = Offset(cx - w * 0.23f, h * 0.24f),
                size = Size(w * 0.46f, h * 0.085f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = inkColor,
                topLeft = Offset(cx - w * 0.23f, h * 0.24f),
                size = Size(w * 0.46f, h * 0.085f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                style = inkStroke
            )
        }
        "cap_sprinter" -> {
            // Backward/side cap brim
            drawRoundRect(
                color = detailColor,
                topLeft = Offset(cx - w * 0.20f, h * 0.24f),
                size = Size(w * 0.50f, h * 0.065f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
            drawRoundRect(
                color = inkColor,
                topLeft = Offset(cx - w * 0.20f, h * 0.24f),
                size = Size(w * 0.50f, h * 0.065f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                style = inkStroke
            )
        }
        "hoodie_coder" -> {
            drawArc(
                color = detailColor,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.26f, h * 0.17f),
                size = Size(w * 0.52f, h * 0.46f),
                style = Stroke(width = inkStroke.width * 1.6f, cap = StrokeCap.Round)
            )
        }
    }
}

private fun DrawScope.drawToonFaceFeatures(
    characterId: String,
    w: Float,
    h: Float,
    inkColor: Color,
    detailColor: Color,
    detailStroke: Stroke,
    shadesPath: Path
) {
    val cx = w * 0.5f
    val eyeY = h * 0.445f
    val eyeSpan = w * 0.095f

    when (characterId) {
        "cool_shades", "cap_sprinter" -> {
            // Bold comic sunglasses like the attached toon character!
            drawPath(path = shadesPath, color = inkColor)
            drawLine(
                color = inkColor,
                start = Offset(cx - w * 0.21f, h * 0.415f),
                end = Offset(cx + w * 0.21f, h * 0.415f),
                strokeWidth = detailStroke.width * 1.35f,
                cap = StrokeCap.Round
            )
            // Crisp diagonal comic white lens glint
            drawLine(
                color = Color.White.copy(alpha = 0.72f),
                start = Offset(cx - w * 0.14f, h * 0.425f),
                end = Offset(cx - w * 0.10f, h * 0.465f),
                strokeWidth = (w * 0.018f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.72f),
                start = Offset(cx + w * 0.06f, h * 0.425f),
                end = Offset(cx + w * 0.10f, h * 0.465f),
                strokeWidth = (w * 0.018f).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
            // Nose contour + cool smirk like attached cartoon guy
            drawArc(
                color = inkColor,
                startAngle = 290f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.015f, h * 0.47f),
                size = Size(w * 0.045f, h * 0.05f),
                style = detailStroke
            )
            drawArc(
                color = inkColor,
                startAngle = 15f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.06f, h * 0.53f),
                size = Size(w * 0.11f, h * 0.055f),
                style = detailStroke
            )
        }
        "cyber_ace" -> {
            // Sleek glowing emerald visor over eyes
            drawRoundRect(
                color = inkColor,
                topLeft = Offset(cx - w * 0.17f, h * 0.39f),
                size = Size(w * 0.34f, h * 0.11f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = detailColor,
                topLeft = Offset(cx - w * 0.14f, h * 0.415f),
                size = Size(w * 0.28f, h * 0.055f),
                cornerRadius = CornerRadius(w * 0.025f, w * 0.025f)
            )
            drawArc(
                color = inkColor,
                startAngle = 20f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.06f, h * 0.53f),
                size = Size(w * 0.11f, h * 0.055f),
                style = detailStroke
            )
        }
        else -> {
            // Expressive hand-drawn brows + comic eyes
            drawLine(color = inkColor, start = Offset(cx - eyeSpan - w * 0.04f, eyeY - h * 0.055f), end = Offset(cx - eyeSpan + w * 0.04f, eyeY - h * 0.06f), strokeWidth = detailStroke.width, cap = StrokeCap.Round)
            drawLine(color = inkColor, start = Offset(cx + eyeSpan - w * 0.04f, eyeY - h * 0.06f), end = Offset(cx + eyeSpan + w * 0.04f, eyeY - h * 0.055f), strokeWidth = detailStroke.width, cap = StrokeCap.Round)
            val eyeR = (w * 0.028f).coerceAtLeast(1.4f)
            drawCircle(color = inkColor, radius = eyeR, center = Offset(cx - eyeSpan, eyeY))
            drawCircle(color = inkColor, radius = eyeR, center = Offset(cx + eyeSpan, eyeY))
            drawCircle(color = Color.White, radius = eyeR * 0.36f, center = Offset(cx - eyeSpan - eyeR * 0.25f, eyeY - eyeR * 0.25f))
            drawCircle(color = Color.White, radius = eyeR * 0.36f, center = Offset(cx + eyeSpan - eyeR * 0.25f, eyeY - eyeR * 0.25f))

            if (characterId == "scholar_glasses" || characterId == "focus_girl") {
                drawCircle(color = inkColor, radius = w * 0.068f, center = Offset(cx - eyeSpan, eyeY), style = detailStroke)
                drawCircle(color = inkColor, radius = w * 0.068f, center = Offset(cx + eyeSpan, eyeY), style = detailStroke)
                drawLine(color = inkColor, start = Offset(cx - eyeSpan + w * 0.068f, eyeY), end = Offset(cx + eyeSpan - w * 0.068f, eyeY), strokeWidth = detailStroke.width)
            }

            // Nose + confident toon smile
            drawArc(
                color = inkColor,
                startAngle = 290f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.015f, h * 0.47f),
                size = Size(w * 0.042f, h * 0.048f),
                style = detailStroke
            )
            drawArc(
                color = inkColor,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - w * 0.065f, h * 0.525f),
                size = Size(w * 0.13f, h * 0.065f),
                style = detailStroke
            )
        }
    }
}

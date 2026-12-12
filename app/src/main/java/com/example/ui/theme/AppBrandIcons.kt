package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.blocking.BlockerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object AppIconMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(pkg: String): ImageBitmap? = synchronized(cache) { cache.get(pkg) }

    fun put(pkg: String, bmp: ImageBitmap) {
        synchronized(cache) { cache.put(pkg, bmp) }
    }
}

private suspend fun loadInstalledIconBitmap(context: Context, packageName: String): ImageBitmap? {
    if (packageName.isBlank()) return null
    AppIconMemoryCache.get(packageName)?.let { return it }
    return withContext(Dispatchers.IO) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = drawableToBitmap(drawable, 96)
            val img = bitmap.asImageBitmap()
            AppIconMemoryCache.put(packageName, img)
            img
        } catch (_: Exception) {
            null
        }
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        val src = drawable.bitmap
        if (src.width <= sizePx && src.height <= sizePx) return src
        return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
    }
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

/**
 * Renders genuine installed Android app icons (cached off main thread) with crisp
 * custom vector brand artwork fallback for Instagram, Facebook, Snapchat, YouTube,
 * X, Reddit, TikTok, WhatsApp, and Chrome/browsers.
 */
@Composable
fun AppBrandIcon(
    packageName: String,
    fallbackLabel: String = "",
    size: Dp = 36.dp,
    preferBrandedVector: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val installedBitmap by produceState<ImageBitmap?>(
        initialValue = if (preferBrandedVector) null else AppIconMemoryCache.get(packageName),
        key1 = packageName,
        key2 = preferBrandedVector
    ) {
        value = if (preferBrandedVector) null else loadInstalledIconBitmap(context, packageName)
    }

    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    if (installedBitmap != null) {
        Image(
            bitmap = installedBitmap!!,
            contentDescription = fallbackLabel.ifBlank { packageName },
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
        )
        return
    }

    val normalized = packageName.lowercase()
    when {
        normalized == BlockerConfig.PKG_INSTAGRAM || normalized.contains("instagram") -> {
            InstagramBrandBadge(size = size, modifier = modifier)
        }
        normalized == BlockerConfig.PKG_FACEBOOK || normalized.contains("facebook") -> {
            FacebookBrandBadge(size = size, modifier = modifier)
        }
        normalized == BlockerConfig.PKG_SNAPCHAT || normalized.contains("snapchat") -> {
            SnapchatBrandBadge(size = size, modifier = modifier)
        }
        normalized == BlockerConfig.PKG_YOUTUBE || normalized.contains("youtube") -> {
            YouTubeBrandBadge(size = size, modifier = modifier)
        }
        normalized == BlockerConfig.PKG_TWITTER || normalized.contains("twitter") -> {
            BrandColorBadge(size = size, bg = Color(0xFF111417), border = Color(0x44FFFFFF), glyph = "X", fg = Color.White, modifier = modifier)
        }
        normalized == BlockerConfig.PKG_REDDIT || normalized.contains("reddit") -> {
            BrandColorBadge(size = size, bg = Color(0xFFFF4500), border = Color.Transparent, glyph = "R", fg = Color.White, modifier = modifier)
        }
        normalized == BlockerConfig.PKG_TIKTOK || normalized.contains("musically") || normalized.contains("tiktok") -> {
            BrandColorBadge(size = size, bg = Color(0xFF0A0A0A), border = Color(0xFF25F4EE), glyph = "♪", fg = Color.White, modifier = modifier)
        }
        normalized.contains("whatsapp") -> {
            BrandColorBadge(size = size, bg = Color(0xFF25D366), border = Color.Transparent, glyph = "WA", fg = Color.White, modifier = modifier)
        }
        normalized in BlockerConfig.BROWSER_PACKAGES || normalized.contains("chrome") || normalized.contains("browser") -> {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color(0xFF163322))
                    .border(1.dp, EmeraldBright.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = "Browser",
                    tint = EmeraldBright,
                    modifier = Modifier.size(size * 0.58f)
                )
            }
        }
        else -> {
            val letters = fallbackLabel.ifBlank { packageName.substringAfterLast('.') }.take(2).uppercase()
            Box(
                modifier = modifier
                    .size(size)
                    .clip(shape)
                    .background(EmeraldDeep)
                    .border(1.dp, EmeraldBright.copy(alpha = 0.35f), shape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = letters.ifBlank { "AP" },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.34f).sp,
                    color = EmeraldBright
                )
            }
        }
    }
}

@Composable
private fun InstagramBrandBadge(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF833AB4), Color(0xFFE1306C), Color(0xFFFCAF45))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.66f)) {
            val strokeW = this.size.minDimension * 0.12f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(this.size.width - strokeW, this.size.height - strokeW),
                cornerRadius = CornerRadius(this.size.minDimension * 0.28f, this.size.minDimension * 0.28f),
                style = Stroke(width = strokeW)
            )
            drawCircle(
                color = Color.White,
                radius = this.size.minDimension * 0.22f,
                center = center,
                style = Stroke(width = strokeW)
            )
            drawCircle(
                color = Color.White,
                radius = this.size.minDimension * 0.065f,
                center = Offset(this.size.width * 0.74f, this.size.height * 0.26f)
            )
        }
    }
}

@Composable
private fun FacebookBrandBadge(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF1877F2)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "f",
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * 0.68f).sp,
            color = Color.White
        )
    }
}

@Composable
private fun SnapchatBrandBadge(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFFFFFC00)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.66f)) {
            val w = this.size.width
            val h = this.size.height
            val ghost = Path().apply {
                moveTo(w * 0.50f, h * 0.12f)
                cubicTo(w * 0.72f, h * 0.12f, w * 0.75f, h * 0.34f, w * 0.72f, h * 0.50f)
                lineTo(w * 0.84f, h * 0.58f)
                lineTo(w * 0.73f, h * 0.66f)
                cubicTo(w * 0.78f, h * 0.78f, w * 0.88f, h * 0.83f, w * 0.86f, h * 0.88f)
                lineTo(w * 0.64f, h * 0.86f)
                lineTo(w * 0.50f, h * 0.92f)
                lineTo(w * 0.36f, h * 0.86f)
                lineTo(w * 0.14f, h * 0.88f)
                cubicTo(w * 0.12f, h * 0.83f, w * 0.22f, h * 0.78f, w * 0.27f, h * 0.66f)
                lineTo(w * 0.16f, h * 0.58f)
                lineTo(w * 0.28f, h * 0.50f)
                cubicTo(w * 0.25f, h * 0.34f, w * 0.28f, h * 0.12f, w * 0.50f, h * 0.12f)
                close()
            }
            drawPath(path = ghost, color = Color.White)
            drawPath(path = ghost, color = Color(0xFF111111), style = Stroke(width = w * 0.08f, cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun YouTubeBrandBadge(size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFFFF0000)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.45f)) {
            val w = this.size.width
            val h = this.size.height
            val tri = Path().apply {
                moveTo(w * 0.22f, h * 0.12f)
                lineTo(w * 0.88f, h * 0.50f)
                lineTo(w * 0.22f, h * 0.88f)
                close()
            }
            drawPath(tri, color = Color.White)
        }
    }
}

@Composable
private fun BrandColorBadge(
    size: Dp,
    bg: Color,
    border: Color,
    glyph: String,
    fg: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape((size.value * 0.28f).dp)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bg)
            .then(if (border != Color.Transparent) Modifier.border(1.dp, border, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = glyph,
            fontWeight = FontWeight.ExtraBold,
            fontSize = (size.value * (if (glyph.length > 1) 0.36f else 0.50f)).sp,
            color = fg
        )
    }
}

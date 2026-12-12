package com.example.presentation.profile

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.profile.CartoonAvatarCatalog
import com.example.domain.tree.TreeCatalog
import com.example.domain.tree.TreeGrowthStage
import com.example.presentation.tree.TreeSpeciesThumbnail
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.ObsidianInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Shared compact circular profile avatar used cleanly in ForestHomeScreen, Profile, and Auth Card:
 * 1. If the user selected a Cartoon Avatar (`cartoon:<id>:<backdrop>`), renders cached `CartoonAvatarCanvas`.
 * 2. If the user selected a Tree Species emblem (`tree_*`), renders that species thumbnail.
 * 3. If the user selected `"photo"` and `photoUrl` loads, displays their Google photo.
 * 4. If the user selected `"initial"`, displays a crisp monogram.
 * 5. Otherwise (`""` default), renders a crisp circular cartoon avatar seeded deterministically for the account.
 */
@Composable
fun ProfileAvatarView(
    displayInitial: String,
    photoUrl: String? = null,
    avatarTreeId: String = "",
    avatarSeed: String? = null,
    size: Dp = 54.dp,
    isSignedIn: Boolean = false,
    modifier: Modifier = Modifier
) {
    val parsedCartoon = CartoonAvatarCatalog.parse(avatarTreeId)
    val selectedEmblem = if (
        avatarTreeId.isNotBlank() &&
        parsedCartoon == null &&
        avatarTreeId != CartoonAvatarCatalog.GOOGLE_PHOTO_MODE &&
        avatarTreeId != CartoonAvatarCatalog.INITIAL_MODE
    ) {
        TreeCatalog.ALL_TREES.firstOrNull { it.id == avatarTreeId }
    } else null

    val wantsPhoto = avatarTreeId == CartoonAvatarCatalog.GOOGLE_PHOTO_MODE && !photoUrl.isNullOrBlank()
    val remoteBitmap: ImageBitmap? by produceState<ImageBitmap?>(initialValue = null, key1 = photoUrl, key2 = wantsPhoto) {
        value = if (wantsPhoto && !photoUrl.isNullOrBlank()) {
            loadAvatarBitmap(photoUrl)
        } else {
            null
        }
    }

    val defaultCartoon = parsedCartoon ?: CartoonAvatarCatalog.resolveOrDefault(
        raw = "",
        seed = avatarSeed ?: displayInitial
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF15251C))
            .border(
                width = 1.5.dp,
                color = if (isSignedIn) EmeraldElectric.copy(alpha = 0.65f) else GlassBorderSubtle,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            parsedCartoon != null -> {
                CartoonAvatarCanvas(
                    avatar = parsedCartoon,
                    size = size,
                    modifier = Modifier.fillMaxSize()
                )
            }
            selectedEmblem != null -> {
                TreeSpeciesThumbnail(
                    tree = selectedEmblem,
                    stage = TreeGrowthStage.MATURE,
                    stageProgress = 1f,
                    isNight = true,
                    modifier = Modifier
                        .size(size * 0.84f)
                        .clip(CircleShape)
                )
            }
            wantsPhoto && remoteBitmap != null -> {
                Image(
                    bitmap = remoteBitmap!!,
                    contentDescription = "Google Profile image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            avatarTreeId == CartoonAvatarCatalog.INITIAL_MODE -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (isSignedIn) {
                                    listOf(Color(0xFF8DEB75), Color(0xFF47C757))
                                } else {
                                    listOf(Color(0xFFB5E6FF), Color(0xFF81C7F5))
                                }
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = displayInitial.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = (size.value * 0.42f).sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = ObsidianInk
                    )
                }
            }
            else -> {
                CartoonAvatarCanvas(
                    avatar = defaultCartoon,
                    size = size,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private suspend fun loadAvatarBitmap(urlString: String): ImageBitmap? = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        val url = URL(urlString)
        connection = (url.openConnection() as? HttpURLConnection)?.apply {
            connectTimeout = 4500
            readTimeout = 4500
            instanceFollowRedirects = true
        }
        connection?.inputStream?.use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    } finally {
        try {
            connection?.disconnect()
        } catch (_: Exception) {}
    }
}

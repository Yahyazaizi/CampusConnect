package com.campusconnect.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.util.LruCache
import com.campusconnect.app.data.MessagingLogic
import com.campusconnect.app.data.ProfileRepository

/** Cache mémoire des photos de profil (petites images JPEG déjà compressées à l'envoi). */
private object AvatarCache {
    private val cache = LruCache<String, ImageBitmap>(40)
    private val failed = HashSet<String>()
    private val repo by lazy { ProfileRepository() }

    suspend fun get(url: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        if (url in failed) return null
        val bmp = runCatching { repo.loadPhoto(url)?.asImageBitmap() }.getOrNull()
        if (bmp != null) cache.put(url, bmp) else failed.add(url)
        return bmp
    }
}

private val avatarColors = listOf(
    Color(0xFF3F51B5), Color(0xFF009688), Color(0xFFE91E63), Color(0xFFFF9800),
    Color(0xFF795548), Color(0xFF607D8B), Color(0xFF8E24AA), Color(0xFF43A047)
)

/** Avatar : photo de profil si disponible, sinon initiales sur fond coloré stable. */
@Composable
fun Avatar(name: String, photoUrl: String, seed: String, size: Dp = 48.dp) {
    val photo by produceState<ImageBitmap?>(null, photoUrl) {
        value = if (photoUrl.isBlank()) null else AvatarCache.get(photoUrl)
    }
    val shape = Modifier.size(size).clip(CircleShape)
    val bmp = photo
    if (bmp != null) {
        Image(bmp, "Photo de $name", shape, contentScale = ContentScale.Crop)
    } else {
        Box(shape.background(avatarColors[MessagingLogic.colorIndex(seed, avatarColors.size)]), contentAlignment = Alignment.Center) {
            Text(MessagingLogic.initials(name), color = Color.White, fontSize = (size.value * 0.38f).sp)
        }
    }
}

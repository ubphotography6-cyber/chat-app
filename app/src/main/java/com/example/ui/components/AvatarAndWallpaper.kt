package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.WallpaperPreset
import com.example.ui.theme.DuskWallpaperDark
import com.example.ui.theme.DuskWallpaperLight
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LocalRandoChatColors
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.SageWallpaperDark
import com.example.ui.theme.SageWallpaperLight
import com.example.ui.theme.SunsetWallpaperDark
import com.example.ui.theme.SunsetWallpaperLight

fun resolveDrawableRes(key: String): Int? = when (key) {
    "res:sofia" -> R.drawable.img_avatar_sofia
    "res:lucas" -> R.drawable.img_avatar_lucas
    "res:aiko" -> R.drawable.img_avatar_aiko
    "res:amara" -> R.drawable.img_avatar_amara
    else -> null
}

@Composable
fun PhotoAssetImage(
    keyOrUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val resId = resolveDrawableRes(keyOrUrl)
    when {
        resId != null -> Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
        keyOrUrl.startsWith("http") || keyOrUrl.startsWith("content:") || keyOrUrl.startsWith("file:") -> AsyncImage(
            model = keyOrUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
        else -> Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

@Composable
fun PeerAvatar(
    avatarKey: String,
    name: String,
    size: Dp = 54.dp,
    favorited: Boolean = false,
    showOnlineDot: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val resId = resolveDrawableRes(avatarKey)
    val initialColor = if (avatarKey.startsWith("initials:")) {
        val parts = avatarKey.split(":")
        val hex = parts.getOrNull(2)?.removePrefix("#")?.toLongOrNull(16)
        if (hex != null) Color(0xFF000000 or hex) else MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(if (resId == null && !avatarKey.startsWith("http") && !avatarKey.startsWith("content:")) initialColor else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            when {
                resId != null -> Image(
                    painter = painterResource(id = resId),
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                avatarKey.startsWith("http") || avatarKey.startsWith("content:") || avatarKey.startsWith("file:") -> AsyncImage(
                    model = avatarKey,
                    contentDescription = "$name avatar",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                else -> Text(
                    text = initial,
                    color = Color.White,
                    fontSize = (size.value * 0.42f).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (favorited) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .paddingBadge(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(HeartRed),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Favorite",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        } else if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(OnlineGreen)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        }
    }
}

private fun Modifier.paddingBadge(): Modifier = this

@Composable
fun DoodleWallpaperBackground(
    wallpaperKey: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val extras = LocalRandoChatColors.current
    val baseColor = when (wallpaperKey) {
        WallpaperPreset.SAGE.key -> if (extras.isDark) SageWallpaperDark else SageWallpaperLight
        WallpaperPreset.DUSK.key -> if (extras.isDark) DuskWallpaperDark else DuskWallpaperLight
        WallpaperPreset.SUNSET.key -> if (extras.isDark) SunsetWallpaperDark else SunsetWallpaperLight
        else -> extras.chatWallpaper
    }
    val ink = extras.doodleInk.copy(alpha = if (extras.isDark) 0.52f else 0.45f)

    Box(modifier = modifier.background(baseColor)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 112.dp.toPx()
            val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            var row = 0
            var y = 24.dp.toPx()
            while (y < size.height + step) {
                var col = 0
                var x = if (row % 2 == 0) 20.dp.toPx() else 64.dp.toPx()
                while (x < size.width + step) {
                    when ((row + col) % 4) {
                        0 -> {
                            // Mini chat bubble doodle
                            drawRoundRect(
                                color = ink,
                                topLeft = Offset(x, y),
                                size = Size(24.dp.toPx(), 16.dp.toPx()),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
                                style = stroke,
                            )
                        }
                        1 -> {
                            // Mini heart/circle sparkle doodle
                            drawCircle(
                                color = ink,
                                radius = 7.dp.toPx(),
                                center = Offset(x + 10.dp.toPx(), y + 8.dp.toPx()),
                                style = stroke,
                            )
                        }
                        2 -> {
                            // Mini star cross
                            val cx = x + 12.dp.toPx()
                            val cy = y + 8.dp.toPx()
                            val r = 6.dp.toPx()
                            drawLine(ink, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(ink, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                        }
                        else -> {
                            // Mini curved smile arc
                            drawArc(
                                color = ink,
                                startAngle = 20f,
                                sweepAngle = 140f,
                                useCenter = false,
                                topLeft = Offset(x, y),
                                size = Size(20.dp.toPx(), 16.dp.toPx()),
                                style = stroke,
                            )
                        }
                    }
                    x += step
                    col++
                }
                y += step * 0.78f
                row++
            }
        }
        content()
    }
}

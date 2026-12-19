package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class RandoChatExtraColors(
    val chatWallpaper: Color,
    val doodleInk: Color,
    val bubbleIncoming: Color,
    val bubbleOutgoing: Color,
    val onBubbleOutgoing: Color,
    val bubbleTimeIncoming: Color,
    val bubbleTimeOutgoing: Color,
    val chipSelectedBg: Color,
    val chipSelectedText: Color,
    val subtleDivider: Color,
    val isDark: Boolean,
)

private val LightExtraColors = RandoChatExtraColors(
    chatWallpaper = LightChatWallpaper,
    doodleInk = LightDoodleInk,
    bubbleIncoming = LightBubbleIncoming,
    bubbleOutgoing = LightBubbleOutgoing,
    onBubbleOutgoing = LightTextPrimary,
    bubbleTimeIncoming = LightTextSecondary,
    bubbleTimeOutgoing = Color(0xFF9A3412),
    chipSelectedBg = LightChipSelectedBg,
    chipSelectedText = LightChipSelectedText,
    subtleDivider = Color(0xFFF0F2F5),
    isDark = false,
)

private val DarkExtraColors = RandoChatExtraColors(
    chatWallpaper = DarkChatWallpaper,
    doodleInk = DarkDoodleInk,
    bubbleIncoming = DarkBubbleIncoming,
    bubbleOutgoing = DarkBubbleOutgoing,
    onBubbleOutgoing = Color(0xFFE9EDEF),
    bubbleTimeIncoming = DarkTextSecondary,
    bubbleTimeOutgoing = Color(0xFFA7C7C0),
    chipSelectedBg = DarkChipSelectedBg,
    chipSelectedText = DarkChipSelectedText,
    subtleDivider = DarkBorder,
    isDark = true,
)

val LocalRandoChatColors = staticCompositionLocalOf { LightExtraColors }

private val RandoChatLightColorScheme = lightColorScheme(
    primary = BrandOrange,
    onPrimary = Color.White,
    primaryContainer = BrandOrangeSoft,
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = SearchPurple,
    onSecondary = Color.White,
    secondaryContainer = SearchPurpleSoft,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = OnlineGreen,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder,
    outlineVariant = Color(0xFFF0F2F5),
    error = HeartRed,
    onError = Color.White,
)

private val RandoChatDarkColorScheme = darkColorScheme(
    primary = BrandOrangeBright,
    onPrimary = Color.White,
    primaryContainer = BrandOrangeDarkContainer,
    onPrimaryContainer = Color(0xFFFDBA74),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF2E1065),
    onSecondaryContainer = Color(0xFFDDD6FE),
    tertiary = OnlineGreen,
    onTertiary = Color(0xFF052E16),
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder,
    outlineVariant = Color(0xFF222D35),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
)

private val RandoChatShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RandoChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RandoChatDarkColorScheme else RandoChatLightColorScheme
    val extras = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalRandoChatColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RandoChatTypography,
            shapes = RandoChatShapes,
            content = content,
        )
    }
}

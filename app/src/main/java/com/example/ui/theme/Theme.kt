package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.example.data.preferences.NekoAyuSettings
import com.example.data.preferences.ThemeMode

@Immutable
data class NekoAyuExtendedColors(
    val isDark: Boolean,
    val outgoingBubble: Color,
    val incomingBubble: Color,
    val onOutgoingBubble: Color,
    val onIncomingBubble: Color,
    val deletedBadgeBg: Color,
    val deletedBadgeFg: Color,
    val ghostActive: Color,
    val unreadBadge: Color,
    val headerContainer: Color,
    val onHeaderContainer: Color,
    val dividerSubtle: Color
)

val LocalNekoAyuColors = staticCompositionLocalOf {
    NekoAyuExtendedColors(
        isDark = true,
        outgoingBubble = Color(0xFF2B5278),
        incomingBubble = Color(0xFF182533),
        onOutgoingBubble = Color(0xFFF3F7FA),
        onIncomingBubble = Color(0xFFF3F7FA),
        deletedBadgeBg = Color(0x33E57373),
        deletedBadgeFg = Color(0xFFFF8A80),
        ghostActive = Color(0xFF26D0CE),
        unreadBadge = Color(0xFF4CA6FF),
        headerContainer = Color(0xFF17212B),
        onHeaderContainer = Color(0xFFF3F7FA),
        dividerSubtle = Color(0x1FFFFFFF)
    )
}

@Composable
fun NekoAyuTheme(
    settings: NekoAyuSettings = NekoAyuSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
    }

    val preset = if (isDark) settings.nightPreset else settings.dayPreset
    val primaryColor = settings.customAccentHex?.let { Color(it) } ?: Color(preset.primaryHex)
    val secondaryColor = Color(preset.secondaryHex)
    val bgColor = Color(preset.backgroundHex)
    val surfaceColor = Color(preset.surfaceHex)

    val colorScheme = if (settings.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (isDark) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = if (primaryColor.luminance() > 0.55f) Color(0xFF0A141E) else Color.White,
            primaryContainer = primaryColor.copy(alpha = 0.22f),
            onPrimaryContainer = Color(0xFFE6F2FF),
            secondary = secondaryColor,
            onSecondary = Color(0xFF061A1A),
            secondaryContainer = secondaryColor.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFD9FAF8),
            background = bgColor,
            onBackground = Color(0xFFEBF2F7),
            surface = surfaceColor,
            onSurface = Color(0xFFEBF2F7),
            surfaceVariant = Color(preset.incomingBubbleHex),
            onSurfaceVariant = Color(0xFF9EB0C2),
            outline = Color(0xFF2D3B4A),
            error = Color(0xFFFF6B6B),
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = Color.White,
            primaryContainer = primaryColor.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF0D2B45),
            secondary = secondaryColor,
            onSecondary = Color.White,
            secondaryContainer = secondaryColor.copy(alpha = 0.15f),
            onSecondaryContainer = Color(0xFF003D37),
            background = bgColor,
            onBackground = Color(0xFF141C24),
            surface = surfaceColor,
            onSurface = Color(0xFF141C24),
            surfaceVariant = Color(0xFFE9EFF5),
            onSurfaceVariant = Color(0xFF566676),
            outline = Color(0xFFD2DCE6),
            error = Color(0xFFD32F2F),
            onError = Color.White
        )
    }

    val extended = NekoAyuExtendedColors(
        isDark = isDark,
        outgoingBubble = Color(preset.outgoingBubbleHex),
        incomingBubble = Color(preset.incomingBubbleHex),
        onOutgoingBubble = if (isDark) Color(0xFFF3F7FA) else Color(0xFF121C26),
        onIncomingBubble = if (isDark) Color(0xFFEBF2F7) else Color(0xFF141C24),
        deletedBadgeBg = if (isDark) Color(0x33FF6B6B) else Color(0x1FD32F2F),
        deletedBadgeFg = if (isDark) Color(0xFFFF8A80) else Color(0xFFC62828),
        ghostActive = if (isDark) Color(0xFF26D0CE) else Color(0xFF00897B),
        unreadBadge = primaryColor,
        headerContainer = if (isDark) surfaceColor else primaryColor,
        onHeaderContainer = if (isDark) Color(0xFFEBF2F7) else Color.White,
        dividerSubtle = if (isDark) Color(0x18FFFFFF) else Color(0x14000000)
    )

    CompositionLocalProvider(LocalNekoAyuColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

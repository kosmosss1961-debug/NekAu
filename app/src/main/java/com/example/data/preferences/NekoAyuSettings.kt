package com.example.data.preferences

import androidx.compose.runtime.Immutable

enum class ThemeMode(val labelRu: String) {
    SYSTEM("Системная"),
    DAY("Дневная"),
    NIGHT("Ночная")
}

enum class NekoThemePreset(
    val displayName: String,
    val isDarkDefault: Boolean,
    val primaryHex: Long,
    val secondaryHex: Long,
    val backgroundHex: Long,
    val surfaceHex: Long,
    val outgoingBubbleHex: Long,
    val incomingBubbleHex: Long
) {
    NEKO_CLASSIC_DAY(
        displayName = "Neko Classic",
        isDarkDefault = false,
        primaryHex = 0xFF2B8AE8,
        secondaryHex = 0xFF26A69A,
        backgroundHex = 0xFFF4F7FB,
        surfaceHex = 0xFFFFFFFF,
        outgoingBubbleHex = 0xFFD9EEFF,
        incomingBubbleHex = 0xFFFFFFFF
    ),
    NEKO_SAKURA_DAY(
        displayName = "Sakura Bloom",
        isDarkDefault = false,
        primaryHex = 0xFFD84B84,
        secondaryHex = 0xFF7E57C2,
        backgroundHex = 0xFFFFF6F9,
        surfaceHex = 0xFFFFFFFF,
        outgoingBubbleHex = 0xFFFFDFEC,
        incomingBubbleHex = 0xFFFFFFFF
    ),
    NEKO_MINT_DAY(
        displayName = "Ayu Mint",
        isDarkDefault = false,
        primaryHex = 0xFF00897B,
        secondaryHex = 0xFF2B8AE8,
        backgroundHex = 0xFFF2FBF9,
        surfaceHex = 0xFFFFFFFF,
        outgoingBubbleHex = 0xFFD4F5EE,
        incomingBubbleHex = 0xFFFFFFFF
    ),
    NEKO_NIGHT_BLUE(
        displayName = "Neko Night",
        isDarkDefault = true,
        primaryHex = 0xFF4CA6FF,
        secondaryHex = 0xFF26D0CE,
        backgroundHex = 0xFF0E1621,
        surfaceHex = 0xFF17212B,
        outgoingBubbleHex = 0xFF2B5278,
        incomingBubbleHex = 0xFF182533
    ),
    AYU_EMERALD_DARK(
        displayName = "Ayu Emerald",
        isDarkDefault = true,
        primaryHex = 0xFF26D0CE,
        secondaryHex = 0xFF66BB6A,
        backgroundHex = 0xFF0B1416,
        surfaceHex = 0xFF132226,
        outgoingBubbleHex = 0xFF194B49,
        incomingBubbleHex = 0xFF17292D
    ),
    AMOLED_PURE_BLACK(
        displayName = "AMOLED Pure",
        isDarkDefault = true,
        primaryHex = 0xFF5EB5F7,
        secondaryHex = 0xFF26D0CE,
        backgroundHex = 0xFF000000,
        surfaceHex = 0xFF0D0D10,
        outgoingBubbleHex = 0xFF1C3A57,
        incomingBubbleHex = 0xFF141418
    ),
    NORDIC_SLATE(
        displayName = "Nordic Slate",
        isDarkDefault = true,
        primaryHex = 0xFF88C0D0,
        secondaryHex = 0xFF81A1C1,
        backgroundHex = 0xFF1D222B,
        surfaceHex = 0xFF262D38,
        outgoingBubbleHex = 0xFF364559,
        incomingBubbleHex = 0xFF2B3340
    )
}

@Immutable
data class NekoAyuSettings(
    // Design & Theme (Nekogram)
    val themeMode: ThemeMode = ThemeMode.NIGHT,
    val dayPreset: NekoThemePreset = NekoThemePreset.NEKO_CLASSIC_DAY,
    val nightPreset: NekoThemePreset = NekoThemePreset.NEKO_NIGHT_BLUE,
    val customAccentHex: Long? = null,
    val useDynamicColor: Boolean = false,
    val bubbleRadiusDp: Int = 16,
    val fontSizeSp: Int = 15,
    val showChatWallpaper: Boolean = true,
    val performanceLiteMode: Boolean = false,

    // AyuGram Privacy (Ghost Mode & Anti-Delete)
    val ghostModeEnabled: Boolean = true,
    val ghostDontSendRead: Boolean = true,
    val ghostDontSendTyping: Boolean = true,
    val ghostDontViewStories: Boolean = true,
    val ghostKeepOffline: Boolean = true,
    val ghostReadOnReply: Boolean = true,
    val saveDeletedMessages: Boolean = true,
    val saveEditHistory: Boolean = true,
    val hidePhoneNumber: Boolean = false,
    val bypassForwardRestriction: Boolean = true,

    // Nekogram & New Telegram Tweaks
    val doubleTapReaction: String = "❤️",
    val translateTargetLang: String = "ru",
    val autoTranslateChats: Boolean = false,
    val confirmSendMedia: Boolean = false,
    val showFolderTabs: Boolean = true,
    val showStoriesBar: Boolean = true
)

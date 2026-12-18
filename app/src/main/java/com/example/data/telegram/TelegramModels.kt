package com.example.data.telegram

sealed interface TelegramAuthState {
    data object Initializing : TelegramAuthState
    data object MissingApiCredentials : TelegramAuthState
    data class WaitPhoneNumber(
        val errorMessage: String? = null,
        val statusMessage: String? = null
    ) : TelegramAuthState
    data class WaitCode(
        val phoneNumber: String,
        val codeLength: Int = 5,
        val errorMessage: String? = null,
        val codeHint: String = "Введите код подтверждения"
    ) : TelegramAuthState
    data class WaitPassword(val passwordHint: String, val errorMessage: String? = null) : TelegramAuthState
    data class WaitQrCode(val link: String, val errorMessage: String? = null) : TelegramAuthState
    data object Ready : TelegramAuthState
    data class Error(val message: String) : TelegramAuthState
}

enum class ConnectionStatus(val labelRu: String) {
    CONNECTING("Соединение..."),
    UPDATING("Обновление..."),
    CONNECTED("В сети"),
    CONNECTING_PROXY("Через прокси...")
}

enum class ChatKind {
    PRIVATE,
    GROUP,
    CHANNEL,
    BOT
}

enum class FolderCategory(val id: Int, val title: String) {
    ALL(-1, "Все"),
    PERSONAL(-2, "Личные"),
    GROUPS(-3, "Группы"),
    CHANNELS(-4, "Каналы"),
    BOTS(-5, "Боты"),
    UNREAD(-6, "Непрочитанные")
}

data class TelegramUserProfile(
    val id: Long = 0L,
    val firstName: String = "",
    val lastName: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val bio: String = "",
    val avatarPath: String? = null,
    val isPremium: Boolean = false
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Пользователь" }
}

data class ChatFolderTab(
    val id: Int,
    val title: String,
    val unreadCount: Int = 0,
    val isCustomTdFolder: Boolean = false
)

data class ChatSummary(
    val id: Long,
    val title: String,
    val kind: ChatKind,
    val lastMessagePreview: String,
    val lastMessageTimeSec: Int,
    val unreadCount: Int,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isVerified: Boolean = false,
    val avatarPath: String? = null,
    val hasActiveStory: Boolean = false,
    val isOnline: Boolean = false,
    val lastMessageOutgoing: Boolean = false,
    val lastMessageRead: Boolean = false,
    val folderIds: List<Int> = emptyList(),
    val hasDeletedArchive: Boolean = false
)

data class StorySummary(
    val chatId: Long,
    val title: String,
    val avatarPath: String? = null,
    val hasUnviewed: Boolean = true,
    val storyCount: Int = 1,
    val latestStoryId: Int = 0,
    val caption: String = "",
    val mediaPath: String? = null,
    val dateSec: Int = 0
)

data class MessageReactionSummary(
    val emoji: String,
    val count: Int,
    val isChosen: Boolean
)

data class MessageEditSnapshot(
    val id: Long,
    val previousText: String,
    val editedAtMillis: Long
)

data class TextSpanRange(
    val start: Int,
    val end: Int,
    val kind: SpanKind
)

enum class SpanKind {
    BOLD,
    ITALIC,
    CODE,
    SPOILER,
    URL
}

data class ChatMessage(
    val id: Long,
    val chatId: Long,
    val senderId: Long,
    val senderName: String,
    val senderAvatarPath: String? = null,
    val text: String,
    val timestampSec: Int,
    val isOutgoing: Boolean,
    val isRead: Boolean = false,
    val isDeletedLocally: Boolean = false,
    val deletedAtMillis: Long? = null,
    val editCount: Int = 0,
    val editHistory: List<MessageEditSnapshot> = emptyList(),
    val translatedText: String? = null,
    val isTranslating: Boolean = false,
    val replyToMessageId: Long? = null,
    val replySenderName: String? = null,
    val replyPreviewText: String? = null,
    val reactions: List<MessageReactionSummary> = emptyList(),
    val mediaType: String = "TEXT",
    val mediaPath: String? = null,
    val voiceDurationSec: Int = 0,
    val spans: List<TextSpanRange> = emptyList(),
    val canForward: Boolean = true
)

enum class ProxyKind(val label: String) {
    MTPROTO("MTProto"),
    SOCKS5("SOCKS5"),
    HTTP("HTTP")
}

data class ProxyItem(
    val id: Int,
    val server: String,
    val port: Int,
    val kind: ProxyKind,
    val secretOrUsername: String = "",
    val isEnabled: Boolean = false,
    val pingMs: Long? = null,
    val isTesting: Boolean = false,
    val errorText: String? = null
)

package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import com.example.data.local.AyuArchiveRepository
import com.example.data.local.NekoAyuDatabase
import com.example.data.local.SavedMessageEntity
import com.example.data.preferences.NekoAyuSettings
import com.example.data.preferences.NekoThemePreset
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.ThemeMode
import com.example.data.telegram.ChatFolderTab
import com.example.data.telegram.ChatKind
import com.example.data.telegram.ChatMessage
import com.example.data.telegram.ChatSummary
import com.example.data.telegram.ConnectionStatus
import com.example.data.telegram.FolderCategory
import com.example.data.telegram.MessageEditSnapshot
import com.example.data.telegram.ProxyItem
import com.example.data.telegram.ProxyKind
import com.example.data.telegram.StorySummary
import com.example.data.telegram.TdLibClientManager
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramUserProfile
import com.example.vpn.NekoVpnService
import com.example.vpn.VpnConfigParser
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnProfile
import com.example.vpn.VpnProfileRepository
import com.example.vpn.VpnStatusSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NekoAyuViewModel(application: Application) {

    // A plain scope keeps the API-19 port independent of AndroidX Lifecycle.
    // MainActivity owns this object and calls clear() when it is finishing.
    private val viewModelScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val appContext = application.applicationContext

    private val settingsRepository = SettingsRepository(application)
    private val database = NekoAyuDatabase.getInstance(application)
    private val ayuArchiveRepository = AyuArchiveRepository(database.ayuArchiveDao())
    private val tdLibManager = TdLibClientManager.getInstance(application, ayuArchiveRepository)
    private val vpnRepository = VpnProfileRepository(application)

    val settings: StateFlow<NekoAyuSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, NekoAyuSettings())

    val authState: StateFlow<TelegramAuthState> = tdLibManager.authState
    val connectionStatus: StateFlow<ConnectionStatus> = tdLibManager.connectionStatus
    val operationErrors = tdLibManager.operationErrors
    val currentUser: StateFlow<TelegramUserProfile?> = tdLibManager.currentUser
    val stories: StateFlow<List<StorySummary>> = tdLibManager.stories
    val proxies: StateFlow<List<ProxyItem>> = tdLibManager.proxies

    val vpnProfiles: StateFlow<List<VpnProfile>> = vpnRepository.profiles
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val selectedVpnProfileId: StateFlow<String?> = vpnRepository.selectedProfileId
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val vpnStatus: StateFlow<VpnStatusSnapshot> = VpnProfileRepository.status

    val deletedMessagesArchive: StateFlow<List<SavedMessageEntity>> =
        ayuArchiveRepository.observeDeletedMessages()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deletedCount: StateFlow<Int> =
        ayuArchiveRepository.observeDeletedCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedFolderId = MutableStateFlow(FolderCategory.ALL.id)
    val selectedFolderId: StateFlow<Int> = _selectedFolderId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val folderTabs: StateFlow<List<ChatFolderTab>> = combine(
        tdLibManager.chats,
        tdLibManager.customFolders
    ) { chats, customFolders ->
        val builtIn = listOf(
            ChatFolderTab(FolderCategory.ALL.id, FolderCategory.ALL.title, chats.count { it.unreadCount > 0 }),
            ChatFolderTab(FolderCategory.PERSONAL.id, FolderCategory.PERSONAL.title, chats.count { it.kind == ChatKind.PRIVATE && it.unreadCount > 0 }),
            ChatFolderTab(FolderCategory.GROUPS.id, FolderCategory.GROUPS.title, chats.count { it.kind == ChatKind.GROUP && it.unreadCount > 0 }),
            ChatFolderTab(FolderCategory.CHANNELS.id, FolderCategory.CHANNELS.title, chats.count { it.kind == ChatKind.CHANNEL && it.unreadCount > 0 }),
            ChatFolderTab(FolderCategory.BOTS.id, FolderCategory.BOTS.title, chats.count { it.kind == ChatKind.BOT && it.unreadCount > 0 }),
            ChatFolderTab(FolderCategory.UNREAD.id, FolderCategory.UNREAD.title, chats.count { it.unreadCount > 0 })
        )
        val tdWithUnread = customFolders.map { folder ->
            folder.copy(unreadCount = chats.count { folder.id in it.folderIds && it.unreadCount > 0 })
        }
        builtIn + tdWithUnread
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredChats: StateFlow<List<ChatSummary>> = combine(
        tdLibManager.chats,
        _selectedFolderId,
        _searchQuery,
        deletedMessagesArchive
    ) { chats, folderId, query, deletedList ->
        val deletedChatIds = deletedList.map { it.chatId }.toSet()
        val q = query.trim().lowercase()
        chats
            .asSequence()
            .filter { chat ->
                when (folderId) {
                    FolderCategory.ALL.id -> true
                    FolderCategory.PERSONAL.id -> chat.kind == ChatKind.PRIVATE
                    FolderCategory.GROUPS.id -> chat.kind == ChatKind.GROUP
                    FolderCategory.CHANNELS.id -> chat.kind == ChatKind.CHANNEL
                    FolderCategory.BOTS.id -> chat.kind == ChatKind.BOT
                    FolderCategory.UNREAD.id -> chat.unreadCount > 0
                    else -> folderId in chat.folderIds
                }
            }
            .filter { chat ->
                q.isEmpty() ||
                    chat.title.lowercase().contains(q) ||
                    chat.lastMessagePreview.lowercase().contains(q)
            }
            .map { chat ->
                if (chat.id in deletedChatIds) chat.copy(hasDeletedArchive = true) else chat
            }
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        tdLibManager.initializeAsync()
        viewModelScope.launch {
            settings.collect { current ->
                tdLibManager.applySettings(current)
            }
        }
    }

    fun getChatSummary(chatId: Long): ChatSummary? =
        tdLibManager.chats.value.firstOrNull { it.id == chatId }

    fun observeChatMessages(chatId: Long): Flow<List<ChatMessage>> {
        return combine(
            tdLibManager.liveMessagesByChat,
            ayuArchiveRepository.observeMessagesForChat(chatId),
            ayuArchiveRepository.observeChatEditHistory(chatId),
            tdLibManager.translatedTexts,
            tdLibManager.translatingKeys
        ) { liveMap, savedEntities, editEntities, translations, translating ->
            val liveList = liveMap[chatId].orEmpty()
            val liveById = liveList.associateBy { it.id }.toMutableMap()
            val editsByMsgId = editEntities.groupBy { it.messageId }

            savedEntities.forEach { entity ->
                val existing = liveById[entity.messageId]
                val historySnapshots = editsByMsgId[entity.messageId].orEmpty().map {
                    MessageEditSnapshot(it.id, it.previousText, it.editedAtMillis)
                }
                if (existing == null) {
                    liveById[entity.messageId] = ChatMessage(
                        id = entity.messageId,
                        chatId = entity.chatId,
                        senderId = entity.senderId,
                        senderName = entity.senderName,
                        text = entity.textContent,
                        timestampSec = entity.timestampSeconds,
                        isOutgoing = entity.isOutgoing,
                        isDeletedLocally = entity.isDeleted,
                        deletedAtMillis = entity.deletedAtMillis,
                        editCount = entity.editCount,
                        editHistory = historySnapshots,
                        mediaType = entity.mediaType,
                        replyToMessageId = entity.replyToMessageId
                    )
                } else {
                    liveById[entity.messageId] = existing.copy(
                        isDeletedLocally = existing.isDeletedLocally || entity.isDeleted,
                        deletedAtMillis = existing.deletedAtMillis ?: entity.deletedAtMillis,
                        editCount = maxOf(existing.editCount, entity.editCount),
                        editHistory = historySnapshots
                    )
                }
            }

            liveById.values
                .map { msg ->
                    val key = "${chatId}_${msg.id}"
                    msg.copy(
                        translatedText = translations[key],
                        isTranslating = key in translating
                    )
                }
                .sortedWith(compareByDescending<ChatMessage> { it.timestampSec }.thenByDescending { it.id })
        }
    }

    fun selectFolder(folderId: Int) {
        _selectedFolderId.value = folderId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Auth Actions
    fun setTelegramApiCredentials(apiId: Int, apiHash: String) =
        tdLibManager.setApiCredentials(apiId, apiHash)

    fun submitPhone(phone: String) = tdLibManager.submitPhoneNumber(phone)
    fun submitCode(code: String) = tdLibManager.submitAuthCode(code)
    fun submitPassword(password: String) = tdLibManager.submitPassword(password)
    fun requestQrLogin() = tdLibManager.requestQrCodeLogin()
    fun cancelQrLogin() = tdLibManager.returnToPhoneLogin()
    fun logOut() = tdLibManager.logOut()

    // Chat & Message Actions
    fun refreshChats() = tdLibManager.loadChats(60)
    fun openChat(chatId: Long) = tdLibManager.loadChatHistory(chatId)
    fun loadOlderMessages(chatId: Long, oldestMsgId: Long) =
        tdLibManager.loadChatHistory(chatId, fromMessageId = oldestMsgId)

    fun markChatRead(chatId: Long, messageIds: LongArray, forceEvenInGhost: Boolean = false) =
        tdLibManager.markMessagesViewed(chatId, messageIds, forceEvenInGhost)

    fun notifyTyping(chatId: Long) = tdLibManager.sendTypingAction(chatId)

    fun sendMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) = tdLibManager.sendTextMessage(chatId, text, replyToMessageId, onResult)

    fun sendPhoto(
        chatId: Long,
        uri: Uri,
        caption: String = "",
        replyToMessageId: Long? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) = tdLibManager.sendPhotoUri(chatId, uri, caption, replyToMessageId, onResult)

    fun toggleReaction(chatId: Long, messageId: Long, emoji: String, isChosen: Boolean) =
        tdLibManager.toggleReaction(chatId, messageId, emoji, isChosen)

    fun translateMessage(chatId: Long, messageId: Long) =
        tdLibManager.translateMessage(chatId, messageId, settings.value.translateTargetLang)

    fun deleteMessage(chatId: Long, messageId: Long, revokeForAll: Boolean) =
        tdLibManager.deleteMessageForSelf(chatId, messageId, revokeForAll)

    fun openStory(story: StorySummary) =
        tdLibManager.openStoryRespectingGhost(story.chatId, story.latestStoryId)

    // Proxy Manager Actions
    fun addProxy(
        server: String,
        port: Int,
        kind: ProxyKind,
        secretOrUsername: String,
        password: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = try {
                tdLibManager.addProxy(server, port, kind, secretOrUsername, password)
            } catch (error: Throwable) {
                Result.failure(error)
            }
            onResult(res)
        }
    }

    fun enableProxy(id: Int) = tdLibManager.enableProxy(id)
    fun disableProxy() = tdLibManager.disableProxy()
    fun removeProxy(id: Int) = tdLibManager.removeProxy(id)
    fun pingProxy(id: Int) = tdLibManager.pingProxy(id)

    // System-wide VPN (Happ-compatible sing-box TUN) Actions
    fun importVpnOrSubscription(
        rawInput: String,
        onResult: (Result<String>) -> Unit
    ) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            onResult(Result.failure(IllegalArgumentException("Вставьте ключ VPN или ссылку подписки")))
            return
        }
        viewModelScope.launch {
            try {
                val payloadText = if (VpnConfigParser.isSubscriptionUrl(trimmed)) {
                    vpnRepository.fetchSubscriptionText(trimmed).getOrElse { err ->
                        onResult(Result.failure(IllegalStateException("Не удалось загрузить подписку: ${err.message}")))
                        return@launch
                    }
                } else {
                    trimmed
                }

                val parsed = VpnConfigParser.parseBatch(payloadText)
                if (parsed.vpnProfiles.isEmpty() && parsed.tgProxies.isEmpty()) {
                    onResult(
                        Result.failure(
                            IllegalArgumentException("Не распознан формат ключа. Поддерживаются vless://, vmess://, trojan://, ss://, hysteria2://, tuic://, socks://, tg://proxy, sing-box JSON и ссылки подписок.")
                        )
                    )
                    return@launch
                }

                if (parsed.vpnProfiles.isNotEmpty()) {
                    vpnRepository.addProfiles(parsed.vpnProfiles)
                }
                var addedTgCount = 0
                for (tg in parsed.tgProxies) {
                    val kind = if (tg.isSocks) ProxyKind.SOCKS5 else ProxyKind.MTPROTO
                    val secretOrUser = if (tg.isSocks) tg.username else tg.secret
                    val res = tdLibManager.addProxy(tg.server, tg.port, kind, secretOrUser, tg.password)
                    if (res.isSuccess) addedTgCount++
                }

                val summary = buildString {
                    if (parsed.vpnProfiles.isNotEmpty()) {
                        append("Добавлено VPN-ключей: ${parsed.vpnProfiles.size}")
                    }
                    if (addedTgCount > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("Прокси Telegram: $addedTgCount")
                    } else if (parsed.tgProxies.isNotEmpty() && parsed.vpnProfiles.isEmpty()) {
                        append("Войдите в TDLib или проверьте подключение для добавления MTProto/SOCKS")
                    }
                }.ifBlank { "Импорт выполнен" }

                onResult(Result.success(summary))
            } catch (t: Throwable) {
                onResult(Result.failure(t))
            }
        }
    }

    fun selectVpnProfile(profileId: String) {
        viewModelScope.launch {
            vpnRepository.selectProfile(profileId)
            val profile = vpnProfiles.value.firstOrNull { it.id == profileId } ?: return@launch
            val state = vpnStatus.value.state
            if (state == VpnConnectionState.CONNECTED || state == VpnConnectionState.CONNECTING) {
                NekoVpnService.startVpn(appContext, profile)
            }
        }
    }

    fun removeVpnProfile(profileId: String) {
        viewModelScope.launch {
            val activeName = vpnStatus.value.activeProfileName
            val target = vpnProfiles.value.firstOrNull { it.id == profileId }
            if (target != null && target.name == activeName &&
                (vpnStatus.value.state == VpnConnectionState.CONNECTED || vpnStatus.value.state == VpnConnectionState.CONNECTING)
            ) {
                NekoVpnService.stopVpn(appContext)
            }
            vpnRepository.removeProfile(profileId)
        }
    }

    fun startSelectedVpn(context: Context) {
        val list = vpnProfiles.value
        val selectedId = selectedVpnProfileId.value
        val profile = list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
        if (profile == null) {
            VpnProfileRepository.updateStatus(
                VpnStatusSnapshot(
                    state = VpnConnectionState.ERROR,
                    errorMessage = "Сначала импортируйте и выберите VPN-профиль"
                )
            )
            return
        }
        NekoVpnService.startVpn(context, profile)
    }

    fun stopVpn(context: Context) {
        NekoVpnService.stopVpn(context)
    }

    // Settings & Theme Actions
    fun toggleDayNightQuick() {
        viewModelScope.launch {
            val next = when (settings.value.themeMode) {
                ThemeMode.NIGHT -> ThemeMode.DAY
                ThemeMode.DAY, ThemeMode.SYSTEM -> ThemeMode.NIGHT
            }
            settingsRepository.setThemeMode(next)
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setDayPreset(preset: NekoThemePreset) = viewModelScope.launch { settingsRepository.setDayPreset(preset) }
    fun setNightPreset(preset: NekoThemePreset) = viewModelScope.launch { settingsRepository.setNightPreset(preset) }
    fun setCustomAccent(hex: Long?) = viewModelScope.launch { settingsRepository.setCustomAccent(hex) }
    fun setUseDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsRepository.setUseDynamicColor(enabled) }
    fun setBubbleRadius(radius: Int) = viewModelScope.launch { settingsRepository.setBubbleRadiusDp(radius) }
    fun setFontSize(size: Int) = viewModelScope.launch { settingsRepository.setFontSizeSp(size) }
    fun setShowChatWallpaper(show: Boolean) = viewModelScope.launch { settingsRepository.setShowChatWallpaper(show) }
    fun setPerformanceLiteMode(enabled: Boolean) = viewModelScope.launch { settingsRepository.setPerformanceLiteMode(enabled) }
    fun toggleGhostMode() = viewModelScope.launch {
        settingsRepository.setGhostModeEnabled(!settings.value.ghostModeEnabled)
    }

    fun setGhostModeEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setGhostModeEnabled(enabled)
    }

    fun updateBoolPref(key: String, value: Boolean) = viewModelScope.launch {
        settingsRepository.updateBooleanSetting(key, value)
    }

    fun setDoubleTapReaction(emoji: String) = viewModelScope.launch {
        settingsRepository.setDoubleTapReaction(emoji)
    }

    fun setTranslateTargetLang(lang: String) = viewModelScope.launch {
        settingsRepository.setTranslateTargetLang(lang)
    }

    fun clearDeletedArchive() = viewModelScope.launch {
        ayuArchiveRepository.clearDeletedArchive()
    }

    fun clear() {
        viewModelScope.cancel()
    }
}

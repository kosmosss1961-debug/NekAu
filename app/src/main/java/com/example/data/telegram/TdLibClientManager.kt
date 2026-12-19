package com.example.data.telegram

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.AyuArchiveRepository
import com.example.data.preferences.NekoAyuSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Collections
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

class TdLibClientManager private constructor(
    private val context: Context,
    private val ayuArchiveRepository: AyuArchiveRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val computeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val credentialsPrefs = context.getSharedPreferences("telegram_credentials", Context.MODE_PRIVATE)

    @Volatile
    private var client: Client? = null

    private val clientLock = Any()
    private val pendingClientUpdates = mutableListOf<TdApi.Object>()

    @Volatile
    private var isInitializing: Boolean = false

    // Invalidates callbacks from a client that is being replaced. In
    // particular, an old AuthorizationStateClosed update must not close the
    // newly initialized client.
    @Volatile
    private var clientGeneration: Int = 0

    @Volatile
    private var phoneRequestTimeout: Job? = null

    @Volatile
    private var phoneRequestId: Long = 0L

    @Volatile
    private var currentSettings: NekoAyuSettings = NekoAyuSettings()

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
    val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.CONNECTING)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _operationErrors = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val operationErrors: SharedFlow<String> = _operationErrors

    private val _currentUser = MutableStateFlow<TelegramUserProfile?>(null)
    val currentUser: StateFlow<TelegramUserProfile?> = _currentUser.asStateFlow()

    private val _chats = MutableStateFlow<List<ChatSummary>>(emptyList())
    val chats: StateFlow<List<ChatSummary>> = _chats.asStateFlow()

    private val _stories = MutableStateFlow<List<StorySummary>>(emptyList())
    val stories: StateFlow<List<StorySummary>> = _stories.asStateFlow()

    private val _customFolders = MutableStateFlow<List<ChatFolderTab>>(emptyList())
    val customFolders: StateFlow<List<ChatFolderTab>> = _customFolders.asStateFlow()

    private val _proxies = MutableStateFlow<List<ProxyItem>>(emptyList())
    val proxies: StateFlow<List<ProxyItem>> = _proxies.asStateFlow()

    private val _liveMessagesByChat = MutableStateFlow<Map<Long, List<ChatMessage>>>(emptyMap())
    val liveMessagesByChat: StateFlow<Map<Long, List<ChatMessage>>> = _liveMessagesByChat.asStateFlow()

    private val _translatedTexts = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedTexts: StateFlow<Map<String, String>> = _translatedTexts.asStateFlow()

    private val _translatingKeys = MutableStateFlow<Set<String>>(emptySet())
    val translatingKeys: StateFlow<Set<String>> = _translatingKeys.asStateFlow()

    private val rawChats = ConcurrentHashMap<Long, TdApi.Chat>()
    private val usersCache = ConcurrentHashMap<Long, TdApi.User>()
    private val userOnlineMap = ConcurrentHashMap<Long, Boolean>()
    private val basicGroupsCache = ConcurrentHashMap<Long, TdApi.BasicGroup>()
    private val supergroupsCache = ConcurrentHashMap<Long, TdApi.Supergroup>()
    private val activeStoriesMap = ConcurrentHashMap<Long, StorySummary>()
    private val requestedDownloads = Collections.newSetFromMap(ConcurrentHashMap<Int, Boolean>())

    private val chatRefreshSignals = Channel<Unit>(Channel.CONFLATED)
    private val ayuCacheQueue = Channel<TdApi.Message>(
        capacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    @Volatile
    private var lastSubmittedPhone: String = ""

    @Volatile
    private var lastCodeLength: Int = 5

    @Volatile
    private var activeOpenChatId: Long? = null

    init {
        computeScope.launch {
            for (signal in chatRefreshSignals) {
                delay(if (currentSettings.performanceLiteMode) 250L else 85L)
                while (chatRefreshSignals.tryReceive().isSuccess) {
                    // Drain coalesced signals
                }
                refreshChatListSnapshotInternal()
            }
        }
        scope.launch {
            for (msg in ayuCacheQueue) {
                runCatching { persistMessageToAyu(msg) }
            }
        }
    }

    fun hasValidApiCredentials(): Boolean {
        return TelegramInput.isValidApiId(parsedApiId()) &&
            TelegramInput.isValidApiHash(configuredApiHash())
    }

    private fun parsedApiId(): Int = credentialsPrefs.getInt(
        "api_id",
        BuildConfig.TELEGRAM_API_ID.trim().toIntOrNull() ?: 0
    )

    private fun configuredApiHash(): String = credentialsPrefs.getString(
        "api_hash",
        BuildConfig.TELEGRAM_API_HASH
    ).orEmpty()

    /** Allows the APK to be configured on the device without rebuilding it. */
    @Synchronized
    fun setApiCredentials(apiId: Int, apiHash: String) {
        if (!TelegramInput.isValidApiId(apiId) || !TelegramInput.isValidApiHash(apiHash)) return
        cancelPhoneRequestTimeout()
        credentialsPrefs.edit()
            .putInt("api_id", apiId)
            .putString("api_hash", apiHash.trim())
            .apply()
        val activeClient = synchronized(clientLock) {
            // Close the old client only after invalidating its callbacks. The
            // delayed initialize() call is guarded by clientGeneration as well.
            clientGeneration++
            pendingClientUpdates.clear()
            val previousClient = client
            client = null
            previousClient
        }
        _authState.value = TelegramAuthState.Initializing
        activeClient?.send(TdApi.Close()) {}
        scope.launch {
            delay(500L)
            initialize()
        }
    }

    /** Keep native TDLib startup off Android's main thread on slow API-19 devices. */
    fun initializeAsync() {
        scope.launch { initialize() }
    }

    @Synchronized
    fun initialize() {
        synchronized(clientLock) {
            if (client != null || isInitializing) return
            pendingClientUpdates.clear()
        }
        if (!hasValidApiCredentials()) {
            _authState.value = TelegramAuthState.MissingApiCredentials
            return
        }
        isInitializing = true
        try {
            Client.execute(TdApi.SetLogVerbosityLevel(0))
        } catch (t: Throwable) {
            Log.w(TAG, "SetLogVerbosityLevel failed", t)
        }

        try {
            val generation = synchronized(clientLock) { ++clientGeneration }
            val newClient = Client.create(
                { obj -> onClientUpdate(generation, obj) },
                { e -> Log.e(TAG, "TDLib update exception", e) },
                { e -> Log.e(TAG, "TDLib default exception", e) }
            )
            synchronized(clientLock) {
                if (generation == clientGeneration) {
                    client = newClient
                    val pending = pendingClientUpdates.toList()
                    pendingClientUpdates.clear()
                    pending.forEach { update ->
                        if (generation == clientGeneration) handleUpdate(update)
                    }
                } else {
                    newClient.send(TdApi.Close()) {}
                }
            }
        } catch (t: Throwable) {
            synchronized(clientLock) {
                pendingClientUpdates.clear()
                client = null
            }
            Log.e(TAG, "Failed to create TDLib client", t)
            _authState.value = TelegramAuthState.Error(t.message ?: "Ошибка инициализации TDLib")
        } finally {
            isInitializing = false
        }
    }

    fun applySettings(settings: NekoAyuSettings) {
        val previous = currentSettings
        currentSettings = settings
        val activeClient = client ?: return
        if (_authState.value == TelegramAuthState.Ready) {
            if (previous.ghostModeEnabled != settings.ghostModeEnabled ||
                previous.ghostKeepOffline != settings.ghostKeepOffline
            ) {
                val keepOffline = settings.ghostModeEnabled && settings.ghostKeepOffline
                activeClient.send(TdApi.SetOption("online", TdApi.OptionValueBoolean(!keepOffline))) {}
            }
        }
    }

    private fun requestChatListRefresh() {
        chatRefreshSignals.trySend(Unit)
    }

    private fun reportOperationError(action: String, result: TdApi.Object) {
        if (result is TdApi.Error) {
            _operationErrors.tryEmit(
                "$action: ${TelegramInput.errorMessage(result.code, result.message)}"
            )
        }
    }

    private fun onClientUpdate(generation: Int, obj: TdApi.Object) {
        synchronized(clientLock) {
            if (generation != clientGeneration) return
            val activeClient = client
            if (activeClient == null) {
                // Client.create starts its receiver thread before returning
                // the Client object. Buffer early updates until initialization
                // has published the client and can answer SetTdlibParameters.
                pendingClientUpdates.add(obj)
            } else {
                handleUpdate(obj)
            }
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj.constructor) {
            TdApi.UpdateAuthorizationState.CONSTRUCTOR -> {
                val state = (obj as TdApi.UpdateAuthorizationState).authorizationState
                onAuthorizationStateChanged(state)
            }
            TdApi.UpdateConnectionState.CONSTRUCTOR -> {
                val conn = (obj as TdApi.UpdateConnectionState).state
                _connectionStatus.value = when (conn.constructor) {
                    TdApi.ConnectionStateReady.CONSTRUCTOR -> ConnectionStatus.CONNECTED
                    TdApi.ConnectionStateUpdating.CONSTRUCTOR -> ConnectionStatus.UPDATING
                    TdApi.ConnectionStateConnectingToProxy.CONSTRUCTOR -> ConnectionStatus.CONNECTING_PROXY
                    else -> ConnectionStatus.CONNECTING
                }
            }
            TdApi.UpdateUser.CONSTRUCTOR -> {
                val user = (obj as TdApi.UpdateUser).user
                usersCache[user.id] = user
                userOnlineMap[user.id] = user.status is TdApi.UserStatusOnline
                if (_currentUser.value?.id == user.id) {
                    updateCurrentUserFromTd(user)
                }
                requestChatListRefresh()
            }
            TdApi.UpdateUserStatus.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateUserStatus
                userOnlineMap[upd.userId] = upd.status is TdApi.UserStatusOnline
                requestChatListRefresh()
            }
            TdApi.UpdateBasicGroup.CONSTRUCTOR -> {
                val bg = (obj as TdApi.UpdateBasicGroup).basicGroup
                basicGroupsCache[bg.id] = bg
            }
            TdApi.UpdateSupergroup.CONSTRUCTOR -> {
                val sg = (obj as TdApi.UpdateSupergroup).supergroup
                supergroupsCache[sg.id] = sg
                requestChatListRefresh()
            }
            TdApi.UpdateNewChat.CONSTRUCTOR -> {
                val chat = (obj as TdApi.UpdateNewChat).chat
                rawChats[chat.id] = chat
                if (rawChats.size <= if (currentSettings.performanceLiteMode) 30 else 80) {
                    ensureChatPhotoDownloaded(chat)
                }
                requestChatListRefresh()
            }
            TdApi.UpdateChatTitle.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatTitle
                rawChats[upd.chatId]?.let { it.title = upd.title }
                requestChatListRefresh()
            }
            TdApi.UpdateChatLastMessage.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatLastMessage
                rawChats[upd.chatId]?.let { chat ->
                    chat.lastMessage = upd.lastMessage
                    upd.positions.forEach { pos -> updateChatPosition(chat, pos) }
                }
                upd.lastMessage?.let { ayuCacheQueue.trySend(it) }
                requestChatListRefresh()
            }
            TdApi.UpdateChatPosition.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatPosition
                rawChats[upd.chatId]?.let { chat ->
                    updateChatPosition(chat, upd.position)
                }
                requestChatListRefresh()
            }
            TdApi.UpdateChatReadInbox.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatReadInbox
                rawChats[upd.chatId]?.let { chat ->
                    chat.unreadCount = upd.unreadCount
                    chat.lastReadInboxMessageId = upd.lastReadInboxMessageId
                }
                requestChatListRefresh()
            }
            TdApi.UpdateChatReadOutbox.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatReadOutbox
                rawChats[upd.chatId]?.let { chat ->
                    chat.lastReadOutboxMessageId = upd.lastReadOutboxMessageId
                }
                updateChatMessagesReadState(upd.chatId, upd.lastReadOutboxMessageId)
                requestChatListRefresh()
            }
            TdApi.UpdateChatFolders.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatFolders
                val folders = upd.chatFolders.map { info ->
                    ChatFolderTab(
                        id = info.id,
                        title = info.name.text.text.ifBlank { "Папка" },
                        isCustomTdFolder = true
                    )
                }
                _customFolders.value = folders
            }
            TdApi.UpdateChatActiveStories.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateChatActiveStories
                val active = upd.activeStories
                val chat = rawChats[active.chatId]
                if (active.stories.isNotEmpty()) {
                    val latest = active.stories.last()
                    val hasUnviewed = active.stories.any { it.storyId > active.maxReadStoryId }
                    activeStoriesMap[active.chatId] = StorySummary(
                        chatId = active.chatId,
                        title = chat?.title ?: "История",
                        avatarPath = chat?.photo?.small?.local?.path?.takeIf { it.isNotEmpty() },
                        hasUnviewed = hasUnviewed,
                        storyCount = active.stories.size,
                        latestStoryId = latest.storyId,
                        dateSec = 0
                    )
                } else {
                    activeStoriesMap.remove(active.chatId)
                }
                _stories.value = activeStoriesMap.values.sortedByDescending { it.hasUnviewed }
                requestChatListRefresh()
            }
            TdApi.UpdateNewMessage.CONSTRUCTOR -> {
                val msg = (obj as TdApi.UpdateNewMessage).message
                ayuCacheQueue.trySend(msg)
                if (activeOpenChatId == msg.chatId || _liveMessagesByChat.value.containsKey(msg.chatId)) {
                    appendOrUpdateLiveMessage(msg)
                }
            }
            TdApi.UpdateMessageContent.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateMessageContent
                val parsedText = extractMessageText(upd.newContent)
                val mediaType = extractMediaType(upd.newContent)
                scope.launch {
                    ayuArchiveRepository.recordMessageEdited(
                        chatId = upd.chatId,
                        messageId = upd.messageId,
                        newText = parsedText,
                        mediaType = mediaType,
                        saveHistory = currentSettings.saveEditHistory
                    )
                }
                updateLiveMessageContent(upd.chatId, upd.messageId, upd.newContent)
            }
            TdApi.UpdateDeleteMessages.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateDeleteMessages
                if (upd.isPermanent && currentSettings.saveDeletedMessages) {
                    scope.launch {
                        ayuArchiveRepository.markMessagesDeleted(upd.chatId, upd.messageIds)
                    }
                }
                if (upd.isPermanent) {
                    removeOrMarkLiveMessagesDeleted(upd.chatId, upd.messageIds)
                }
            }
            TdApi.UpdateMessageInteractionInfo.CONSTRUCTOR -> {
                val upd = obj as TdApi.UpdateMessageInteractionInfo
                updateLiveMessageReactions(upd.chatId, upd.messageId, upd.interactionInfo)
            }
            TdApi.UpdateFile.CONSTRUCTOR -> {
                val file = (obj as TdApi.UpdateFile).file
                if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
                    requestedDownloads.remove(file.id)
                    requestChatListRefresh()
                }
            }
        }
    }

    @Synchronized
    private fun cancelPhoneRequestTimeout() {
        phoneRequestId++
        phoneRequestTimeout?.cancel()
        phoneRequestTimeout = null
    }

    @Synchronized
    private fun schedulePhoneRequestTimeout(requestId: Long, phone: String) {
        phoneRequestTimeout = scope.launch {
            delay(30_000L)
            if (requestId == phoneRequestId && _authState.value is TelegramAuthState.WaitPhoneNumber) {
                _authState.value = TelegramAuthState.WaitPhoneNumber(
                    errorMessage = "Telegram не ответил на запрос кода для $phone. " +
                        "Проверьте соединение, прокси и попробуйте ещё раз."
                )
            }
        }
    }

    private fun onAuthorizationStateChanged(state: TdApi.AuthorizationState) {
        if (state.constructor != TdApi.AuthorizationStateWaitPhoneNumber.CONSTRUCTOR) {
            cancelPhoneRequestTimeout()
        }
        when (state.constructor) {
            TdApi.AuthorizationStateWaitTdlibParameters.CONSTRUCTOR -> {
                val dbDir = File(context.filesDir, "tdlib_db").apply { mkdirs() }
                val filesDir = File(context.filesDir, "tdlib_files").apply { mkdirs() }
                val params = TdApi.SetTdlibParameters().apply {
                    useTestDc = false
                    databaseDirectory = dbDir.absolutePath
                    filesDirectory = filesDir.absolutePath
                    databaseEncryptionKey = ByteArray(0)
                    useFileDatabase = true
                    useChatInfoDatabase = true
                    useMessageDatabase = true
                    useSecretChats = true
                    apiId = parsedApiId()
                    apiHash = configuredApiHash().trim()
                    systemLanguageCode = Locale.getDefault().language.ifBlank { "ru" }
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
                    systemVersion = "Android ${Build.VERSION.RELEASE}"
                    applicationVersion = "NekoAyu ${BuildConfig.VERSION_NAME}"
                }
                client?.send(params) { res ->
                    if (res is TdApi.Error) {
                        _authState.value = TelegramAuthState.Error(
                            TelegramInput.errorMessage(res.code, res.message)
                        )
                    }
                }
            }
            TdApi.AuthorizationStateWaitPhoneNumber.CONSTRUCTOR -> {
                val previousError = (_authState.value as? TelegramAuthState.WaitPhoneNumber)?.errorMessage
                _authState.value = TelegramAuthState.WaitPhoneNumber(errorMessage = previousError)
            }
            TdApi.AuthorizationStateWaitOtherDeviceConfirmation.CONSTRUCTOR -> {
                val link = (state as TdApi.AuthorizationStateWaitOtherDeviceConfirmation).link
                _authState.value = TelegramAuthState.WaitQrCode(link = link)
            }
            TdApi.AuthorizationStateWaitCode.CONSTRUCTOR -> {
                val info = (state as TdApi.AuthorizationStateWaitCode).codeInfo
                val (length, hint) = when (val type = info.type) {
                    is TdApi.AuthenticationCodeTypeTelegramMessage ->
                        type.length to "Код из Telegram: ${type.length} цифр"
                    is TdApi.AuthenticationCodeTypeSms ->
                        type.length to "SMS-код: ${type.length} цифр"
                    is TdApi.AuthenticationCodeTypeSmsWord ->
                        0 to "Введите код-слово из SMS${type.firstLetter.orEmpty().takeIf { it.isNotBlank() }?.let { " (начинается с $it)" }.orEmpty()}"
                    is TdApi.AuthenticationCodeTypeSmsPhrase ->
                        0 to "Введите код-фразу из SMS${type.firstWord.orEmpty().takeIf { it.isNotBlank() }?.let { " (начинается с $it)" }.orEmpty()}"
                    is TdApi.AuthenticationCodeTypeCall ->
                        type.length to "Цифровой код из телефонного звонка"
                    is TdApi.AuthenticationCodeTypeMissedCall ->
                        type.length to "Введите последние ${type.length} цифр из пропущенного вызова"
                    else -> 0 to "Введите код подтверждения"
                }
                lastCodeLength = length
                _authState.value = TelegramAuthState.WaitCode(
                    phoneNumber = info.phoneNumber.ifBlank { lastSubmittedPhone },
                    codeLength = lastCodeLength,
                    codeHint = hint
                )
            }
            TdApi.AuthorizationStateWaitPassword.CONSTRUCTOR -> {
                val hint = (state as TdApi.AuthorizationStateWaitPassword).passwordHint
                _authState.value = TelegramAuthState.WaitPassword(passwordHint = hint)
            }
            TdApi.AuthorizationStateReady.CONSTRUCTOR -> {
                _authState.value = TelegramAuthState.Ready
                onAuthorized()
            }
            TdApi.AuthorizationStateClosed.CONSTRUCTOR -> {
                synchronized(clientLock) {
                    clientGeneration++
                    pendingClientUpdates.clear()
                    client = null
                }
                rawChats.clear()
                usersCache.clear()
                _currentUser.value = null
                _chats.value = emptyList()
                _liveMessagesByChat.value = emptyMap()
                scope.launch {
                    delay(400L)
                    initialize()
                }
            }
        }
    }

    private fun onAuthorized() {
        val activeClient = client ?: return
        if (currentSettings.ghostModeEnabled && currentSettings.ghostKeepOffline) {
            activeClient.send(TdApi.SetOption("online", TdApi.OptionValueBoolean(false))) {}
        }
        activeClient.send(TdApi.GetMe()) { res ->
            if (res is TdApi.User) {
                usersCache[res.id] = res
                updateCurrentUserFromTd(res)
            }
        }
        loadChats(limit = 30)
        refreshProxies()
    }

    private fun updateCurrentUserFromTd(user: TdApi.User) {
        val smallPhoto = user.profilePhoto?.small
        if (smallPhoto != null && smallPhoto.local.path.isEmpty() && smallPhoto.local.canBeDownloaded) {
            if (requestedDownloads.add(smallPhoto.id)) {
                client?.send(TdApi.DownloadFile(smallPhoto.id, 16, 0, 0, true)) {}
            }
        }
        _currentUser.value = TelegramUserProfile(
            id = user.id,
            firstName = user.firstName,
            lastName = user.lastName,
            username = user.usernames?.activeUsernames?.firstOrNull().orEmpty(),
            phoneNumber = user.phoneNumber,
            avatarPath = smallPhoto?.local?.path?.takeIf { it.isNotEmpty() },
            isPremium = user.isPremium
        )
    }

    fun submitPhoneNumber(phone: String) {
        cancelPhoneRequestTimeout()
        // TDLib expects an international number. Keep the user's formatting
        // out of the request while preserving the country code and digits.
        val clean = TelegramInput.normalizePhoneNumber(phone)
        if (clean == null) {
            _authState.value = TelegramAuthState.WaitPhoneNumber(
                errorMessage = if (phone.isBlank()) {
                    "Введите номер телефона в международном формате."
                } else {
                    "Начните номер с плюса и кода страны, например +7999123456789."
                }
            )
            return
        }

        val activeClient = client
        if (activeClient == null) {
            _authState.value = TelegramAuthState.WaitPhoneNumber(
                errorMessage = "TDLib ещё не подключён. Дождитесь соединения с Telegram и попробуйте снова."
            )
            initializeAsync()
            return
        }

        lastSubmittedPhone = clean
        val requestId = phoneRequestId
        _authState.value = TelegramAuthState.WaitPhoneNumber(
            statusMessage = "Отправляем запрос кода в Telegram..."
        )
        schedulePhoneRequestTimeout(requestId, clean)
        val settings = TdApi.PhoneNumberAuthenticationSettings().apply {
            allowFlashCall = false
            allowMissedCall = false
            isCurrentPhoneNumber = false
        }
        activeClient.send(TdApi.SetAuthenticationPhoneNumber(clean, settings)) { res ->
            if (requestId != phoneRequestId) return@send
            when (res) {
                is TdApi.Error -> {
                    cancelPhoneRequestTimeout()
                    _authState.value = TelegramAuthState.WaitPhoneNumber(
                        errorMessage = TelegramInput.errorMessage(res.code, res.message)
                    )
                }
                is TdApi.Ok -> {
                    val current = _authState.value as? TelegramAuthState.WaitPhoneNumber
                    if (current != null) {
                        _authState.value = current.copy(
                            statusMessage = "Запрос отправлен. Ожидаем код из Telegram или SMS."
                        )
                    }
                }
                else -> {
                    cancelPhoneRequestTimeout()
                    _authState.value = TelegramAuthState.WaitPhoneNumber(
                        errorMessage = "Telegram вернул неожиданный ответ. Попробуйте ещё раз."
                    )
                }
            }
        }
    }

    fun requestQrCodeLogin() {
        cancelPhoneRequestTimeout()
        val activeClient = client
        if (activeClient == null) {
            _authState.value = TelegramAuthState.WaitPhoneNumber(
                errorMessage = "TDLib ещё не подключён. Попробуйте войти по номеру позже."
            )
            return
        }
        activeClient.send(TdApi.RequestQrCodeAuthentication(LongArray(0))) { res ->
            if (res is TdApi.Error) {
                val message = TelegramInput.errorMessage(res.code, res.message)
                val current = _authState.value
                _authState.value = if (current is TelegramAuthState.WaitQrCode) {
                    current.copy(errorMessage = message)
                } else {
                    TelegramAuthState.WaitPhoneNumber(errorMessage = message)
                }
            }
        }
    }

    fun returnToPhoneLogin() {
        val activeClient = client
        if (activeClient == null) {
            _authState.value = TelegramAuthState.WaitPhoneNumber(
                errorMessage = "TDLib ещё не подключён. Попробуйте позже."
            )
            return
        }
        activeClient.send(TdApi.LogOut()) { res ->
            if (res is TdApi.Error) {
                _authState.value = TelegramAuthState.WaitPhoneNumber(
                    errorMessage = TelegramInput.errorMessage(res.code, res.message)
                )
            }
        }
    }

    fun submitAuthCode(code: String) {
        val clean = code.trim()
        val current = _authState.value as? TelegramAuthState.WaitCode
        if (clean.isEmpty()) {
            if (current != null) {
                _authState.value = current.copy(errorMessage = "Введите код подтверждения.")
            }
            return
        }
        val activeClient = client
        if (activeClient == null) {
            if (current != null) {
                _authState.value = current.copy(
                    errorMessage = "TDLib ещё не подключён. Дождитесь соединения и попробуйте снова."
                )
            }
            return
        }
        activeClient.send(TdApi.CheckAuthenticationCode(clean)) { res ->
            if (res is TdApi.Error && _authState.value is TelegramAuthState.WaitCode) {
                val state = _authState.value as TelegramAuthState.WaitCode
                _authState.value = state.copy(
                    errorMessage = TelegramInput.errorMessage(res.code, res.message)
                )
            }
        }
    }

    fun submitPassword(password: String) {
        val current = _authState.value as? TelegramAuthState.WaitPassword
        if (password.isEmpty()) {
            if (current != null) {
                _authState.value = current.copy(errorMessage = "Введите двухфакторный пароль.")
            }
            return
        }
        val activeClient = client
        if (activeClient == null) {
            if (current != null) {
                _authState.value = current.copy(
                    errorMessage = "TDLib ещё не подключён. Дождитесь соединения и попробуйте снова."
                )
            }
            return
        }
        activeClient.send(TdApi.CheckAuthenticationPassword(password)) { res ->
            if (res is TdApi.Error && _authState.value is TelegramAuthState.WaitPassword) {
                val state = _authState.value as TelegramAuthState.WaitPassword
                _authState.value = state.copy(
                    errorMessage = TelegramInput.errorMessage(res.code, res.message)
                )
            }
        }
    }

    fun loadChats(limit: Int = 40) {
        val effectiveLimit = if (currentSettings.performanceLiteMode) minOf(limit, 20) else limit
        val activeClient = client ?: run {
            _operationErrors.tryEmit("TDLib ещё не подключён")
            return
        }
        activeClient.send(TdApi.LoadChats(TdApi.ChatListMain(), effectiveLimit)) { res ->
            reportOperationError("Не удалось загрузить чаты", res)
        }
    }

    fun loadChatHistory(chatId: Long, fromMessageId: Long = 0L, limit: Int = 35) {
        activeOpenChatId = chatId
        val activeClient = client ?: run {
            _operationErrors.tryEmit("TDLib ещё не подключён")
            return
        }
        activeClient.send(TdApi.GetChatHistory(chatId, fromMessageId, 0, limit, false)) { res ->
            if (res is TdApi.Error) {
                reportOperationError("Не удалось загрузить историю", res)
            }
            if (res is TdApi.Messages) {
                val parsed = res.messages.map { tdMsg ->
                    ayuCacheQueue.trySend(tdMsg)
                    mapTdMessage(tdMsg, chatId)
                }
                _liveMessagesByChat.update { current ->
                    val existing = current[chatId].orEmpty().associateBy { it.id }.toMutableMap()
                    parsed.forEach { existing[it.id] = it }
                    val sorted = existing.values
                        .sortedWith(compareByDescending<ChatMessage> { it.timestampSec }.thenByDescending { it.id })
                        .take(150)
                    val trimmedMap = if (current.size >= 5 && !current.containsKey(chatId)) {
                        val dropKey = current.keys.firstOrNull { it != chatId }
                        if (dropKey != null) current - dropKey else current
                    } else current
                    trimmedMap + (chatId to sorted)
                }
            }
        }
    }

    fun markMessagesViewed(chatId: Long, messageIds: LongArray, forceEvenInGhost: Boolean = false) {
        if (messageIds.isEmpty()) return
        if (!forceEvenInGhost && currentSettings.ghostModeEnabled && currentSettings.ghostDontSendRead) {
            return
        }
        client?.send(TdApi.ViewMessages(chatId, messageIds, TdApi.MessageSourceChatHistory(), true)) {}
    }

    fun sendTypingAction(chatId: Long) {
        if (currentSettings.ghostModeEnabled && currentSettings.ghostDontSendTyping) {
            return
        }
        client?.send(TdApi.SendChatAction(chatId, null, null, TdApi.ChatActionTyping())) {}
    }

    fun openStoryRespectingGhost(chatId: Long, storyId: Int) {
        if (currentSettings.ghostModeEnabled && currentSettings.ghostDontViewStories) {
            return
        }
        client?.send(TdApi.OpenStory(chatId, storyId)) { res ->
            reportOperationError("Не удалось открыть историю", res)
        }
    }

    fun sendTextMessage(
        chatId: Long,
        text: String,
        replyToMessageId: Long? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            notifyActionResult(onResult, Result.failure(IllegalArgumentException("Введите сообщение")))
            return
        }
        val activeClient = client
        if (activeClient == null) {
            notifyActionResult(
                onResult,
                Result.failure(IllegalStateException("TDLib ещё не подключён"))
            )
            return
        }
        val content = TdApi.InputMessageText().apply {
            this.text = TdApi.FormattedText(trimmed, emptyArray())
        }
        val replyTo = replyToMessageId?.let { id ->
            TdApi.InputMessageReplyToMessage().apply { messageId = id }
        }
        activeClient.send(TdApi.SendMessage(chatId, null, replyTo, null, null, content)) { res ->
            val result = when (res) {
                is TdApi.Message -> {
                    ayuCacheQueue.trySend(res)
                    appendOrUpdateLiveMessage(res)
                    if (currentSettings.ghostModeEnabled &&
                        currentSettings.ghostDontSendRead &&
                        currentSettings.ghostReadOnReply
                    ) {
                        val latestId = _liveMessagesByChat.value[chatId]?.firstOrNull()?.id ?: res.id
                        markMessagesViewed(chatId, longArrayOf(latestId), forceEvenInGhost = true)
                    }
                    Result.success(Unit)
                }
                is TdApi.Error -> Result.failure(
                    IllegalStateException(TelegramInput.errorMessage(res.code, res.message))
                )
                else -> Result.failure(IllegalStateException("Telegram вернул неожиданный ответ"))
            }
            notifyActionResult(onResult, result)
        }
    }

    fun sendPhotoUri(
        chatId: Long,
        uri: Uri,
        caption: String = "",
        replyToMessageId: Long? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        scope.launch {
            val tempFile = copyUriToCacheFile(uri)
            if (tempFile == null) {
                notifyActionResult(
                    onResult,
                    Result.failure(IllegalArgumentException("Не удалось открыть выбранную фотографию размером до 20 МБ"))
                )
                return@launch
            }
            val activeClient = client
            if (activeClient == null) {
                tempFile.delete()
                notifyActionResult(
                    onResult,
                    Result.failure(IllegalStateException("TDLib ещё не подключён"))
                )
                return@launch
            }
            val content = TdApi.InputMessagePhoto().apply {
                photo = TdApi.InputFileLocal(tempFile.absolutePath)
                this.caption = TdApi.FormattedText(caption.trim(), emptyArray())
            }
            val replyTo = replyToMessageId?.let { id ->
                TdApi.InputMessageReplyToMessage().apply { messageId = id }
            }
            val result = try {
                withTimeoutOrNull(45_000L) {
                    suspendCancellableCoroutine<Result<Unit>> { continuation ->
                        activeClient.send(TdApi.SendMessage(chatId, null, replyTo, null, null, content)) { res ->
                            if (!continuation.isActive) return@send
                            val sendResult = when (res) {
                                is TdApi.Message -> {
                                    ayuCacheQueue.trySend(res)
                                    appendOrUpdateLiveMessage(res)
                                    Result.success(Unit)
                                }
                                is TdApi.Error -> Result.failure(
                                    IllegalStateException(TelegramInput.errorMessage(res.code, res.message))
                                )
                                else -> Result.failure(IllegalStateException("Telegram вернул неожиданный ответ"))
                            }
                            continuation.resume(sendResult)
                        }
                    }
                } ?: Result.failure(IOException("Telegram не ответил на отправку фотографии"))
            } catch (error: Exception) {
                Result.failure(error)
            } finally {
                tempFile.delete()
            }
            notifyActionResult(onResult, result)
        }
    }

    private fun notifyActionResult(callback: (Result<Unit>) -> Unit, result: Result<Unit>) {
        scope.launch {
            withContext(Dispatchers.Main) { callback(result) }
        }
    }

    fun toggleReaction(chatId: Long, messageId: Long, emoji: String, currentlyChosen: Boolean) {
        val reactionType = TdApi.ReactionTypeEmoji(emoji)
        if (currentlyChosen) {
            client?.send(TdApi.RemoveMessageReaction(chatId, messageId, reactionType)) { res ->
                reportOperationError("Не удалось изменить реакцию", res)
            }
        } else {
            client?.send(TdApi.AddMessageReaction(chatId, messageId, reactionType, false, true)) { res ->
                reportOperationError("Не удалось изменить реакцию", res)
            }
        }
    }

    fun translateMessage(chatId: Long, messageId: Long, targetLang: String) {
        val key = "${chatId}_${messageId}"
        _translatingKeys.update { it + key }
        client?.send(TdApi.TranslateMessageText(chatId, messageId, targetLang)) { res ->
            _translatingKeys.update { it - key }
            if (res is TdApi.FormattedText) {
                _translatedTexts.update { it + (key to res.text) }
            } else {
                reportOperationError("Не удалось перевести сообщение", res)
            }
        }
    }

    fun deleteMessageForSelf(chatId: Long, messageId: Long, revokeForAll: Boolean) {
        client?.send(TdApi.DeleteMessages(chatId, longArrayOf(messageId), revokeForAll)) { res ->
            reportOperationError("Не удалось удалить сообщение", res)
        }
    }

    fun refreshProxies() {
        client?.send(TdApi.GetProxies()) { res ->
            reportOperationError("Не удалось загрузить прокси", res)
            if (res is TdApi.Proxies) {
                val mapped = res.proxies.map { tdProxy ->
                    val (kind, secret) = when (val type = tdProxy.type) {
                        is TdApi.ProxyTypeMtproto -> ProxyKind.MTPROTO to type.secret
                        is TdApi.ProxyTypeSocks5 -> ProxyKind.SOCKS5 to type.username
                        is TdApi.ProxyTypeHttp -> ProxyKind.HTTP to type.username
                        else -> ProxyKind.SOCKS5 to ""
                    }
                    ProxyItem(
                        id = tdProxy.id,
                        server = tdProxy.server,
                        port = tdProxy.port,
                        kind = kind,
                        secretOrUsername = secret,
                        isEnabled = tdProxy.isEnabled
                    )
                }
                _proxies.value = mapped
            }
        }
    }

    suspend fun addProxy(
        server: String,
        port: Int,
        kind: ProxyKind,
        secretOrUsername: String,
        password: String
    ): Result<Unit> = withTimeoutOrNull(15_000L) {
        suspendCancellableCoroutine { cont ->
        if (server.isBlank() || port !in 1..65535 ||
            (kind == ProxyKind.MTPROTO && secretOrUsername.isBlank())
        ) {
            cont.resume(Result.failure(IllegalArgumentException("Укажите корректные данные прокси")))
            return@suspendCancellableCoroutine
        }
        val activeClient = client
        if (activeClient == null) {
            cont.resume(Result.failure(IllegalStateException("TDLib не инициализирован")))
            return@suspendCancellableCoroutine
        }
        val proxyType = when (kind) {
            ProxyKind.MTPROTO -> TdApi.ProxyTypeMtproto(secretOrUsername.trim())
            ProxyKind.SOCKS5 -> TdApi.ProxyTypeSocks5(secretOrUsername.trim(), password)
            ProxyKind.HTTP -> TdApi.ProxyTypeHttp(secretOrUsername.trim(), password, false)
        }
        activeClient.send(TdApi.AddProxy(server.trim(), port, true, proxyType)) { res ->
            if (!cont.isActive) return@send
            when (res) {
                is TdApi.Proxy -> {
                    refreshProxies()
                    cont.resume(Result.success(Unit))
                }
                is TdApi.Error -> cont.resume(
                    Result.failure(IllegalStateException(TelegramInput.errorMessage(res.code, res.message)))
                )
                else -> cont.resume(Result.success(Unit))
            }
        }
        }
    } ?: Result.failure(IllegalStateException("Telegram не ответил на добавление прокси"))

    fun enableProxy(proxyId: Int) {
        client?.send(TdApi.EnableProxy(proxyId)) { res ->
            reportOperationError("Не удалось включить прокси", res)
            refreshProxies()
        }
    }

    fun disableProxy() {
        client?.send(TdApi.DisableProxy()) { res ->
            reportOperationError("Не удалось отключить прокси", res)
            refreshProxies()
        }
    }

    fun removeProxy(proxyId: Int) {
        client?.send(TdApi.RemoveProxy(proxyId)) { res ->
            reportOperationError("Не удалось удалить прокси", res)
            refreshProxies()
        }
    }

    fun pingProxy(proxyId: Int) {
        _proxies.update { list -> list.map { if (it.id == proxyId) it.copy(isTesting = true, errorText = null) else it } }
        client?.send(TdApi.PingProxy(proxyId)) { res ->
            _proxies.update { list ->
                list.map { item ->
                    if (item.id != proxyId) item
                    else when (res) {
                        is TdApi.Seconds -> item.copy(isTesting = false, pingMs = (res.seconds * 1000).toLong().coerceAtLeast(1L))
                        is TdApi.Error -> item.copy(
                            isTesting = false,
                            errorText = TelegramInput.errorMessage(res.code, res.message)
                        )
                        else -> item.copy(isTesting = false)
                    }
                }
            }
        }
    }

    fun logOut() {
        client?.send(TdApi.LogOut()) { res ->
            reportOperationError("Не удалось завершить сеанс", res)
        }
    }

    private fun updateChatPosition(chat: TdApi.Chat, pos: TdApi.ChatPosition) {
        val current = chat.positions.toMutableList()
        current.removeAll { sameChatList(it.list, pos.list) }
        if (pos.order != 0L) {
            current.add(pos)
        }
        chat.positions = current.toTypedArray()
    }

    private fun sameChatList(a: TdApi.ChatList, b: TdApi.ChatList): Boolean {
        if (a.constructor != b.constructor) return false
        return if (a is TdApi.ChatListFolder && b is TdApi.ChatListFolder) {
            a.chatFolderId == b.chatFolderId
        } else {
            true
        }
    }

    private fun ensureChatPhotoDownloaded(chat: TdApi.Chat) {
        val small = chat.photo?.small ?: return
        val downloadLimit = if (currentSettings.performanceLiteMode) 12 else 40
        if (small.local.path.isEmpty() && small.local.canBeDownloaded && requestedDownloads.size < downloadLimit) {
            if (requestedDownloads.add(small.id)) {
                client?.send(TdApi.DownloadFile(small.id, 4, 0, 0, true)) {}
            }
        }
    }

    private fun refreshChatListSnapshotInternal() {
        val list = rawChats.values.mapNotNull { chat ->
            val mainPos = chat.positions.firstOrNull { it.list is TdApi.ChatListMain && it.order != 0L }
                ?: return@mapNotNull null
            val kind = resolveChatKind(chat)
            val isOnline = when (val type = chat.type) {
                is TdApi.ChatTypePrivate -> userOnlineMap[type.userId] == true
                else -> false
            }
            val isVerified = when (val type = chat.type) {
                is TdApi.ChatTypePrivate -> usersCache[type.userId]?.verificationStatus?.isVerified == true
                is TdApi.ChatTypeSupergroup -> supergroupsCache[type.supergroupId]?.verificationStatus?.isVerified == true
                else -> false
            }
            val folderIds = chat.positions.mapNotNull { pos ->
                (pos.list as? TdApi.ChatListFolder)?.chatFolderId
            }
            val lastMsg = chat.lastMessage
            val preview = lastMsg?.let { extractMessageText(it.content).ifBlank { extractMediaLabel(it.content) } }.orEmpty()

            Pair(
                mainPos.order,
                ChatSummary(
                    id = chat.id,
                    title = chat.title.ifBlank { "Чат" },
                    kind = kind,
                    lastMessagePreview = preview,
                    lastMessageTimeSec = lastMsg?.date ?: 0,
                    unreadCount = chat.unreadCount,
                    isPinned = mainPos.isPinned,
                    isMuted = chat.notificationSettings.muteFor > 0,
                    isVerified = isVerified,
                    avatarPath = chat.photo?.small?.local?.path?.takeIf { it.isNotEmpty() },
                    hasActiveStory = activeStoriesMap.containsKey(chat.id),
                    isOnline = isOnline,
                    lastMessageOutgoing = lastMsg?.isOutgoing == true,
                    lastMessageRead = lastMsg != null && lastMsg.isOutgoing && lastMsg.id <= chat.lastReadOutboxMessageId,
                    folderIds = folderIds
                )
            )
        }
            .sortedByDescending { it.first }
            .map { it.second }

        _chats.value = list
    }

    private fun resolveChatKind(chat: TdApi.Chat): ChatKind {
        return when (val type = chat.type) {
            is TdApi.ChatTypePrivate -> {
                val user = usersCache[type.userId]
                if (user?.type is TdApi.UserTypeBot) ChatKind.BOT else ChatKind.PRIVATE
            }
            is TdApi.ChatTypeSecret -> ChatKind.PRIVATE
            is TdApi.ChatTypeBasicGroup -> ChatKind.GROUP
            is TdApi.ChatTypeSupergroup -> if (type.isChannel) ChatKind.CHANNEL else ChatKind.GROUP
            else -> ChatKind.PRIVATE
        }
    }

    private suspend fun persistMessageToAyu(msg: TdApi.Message) {
        val text = extractMessageText(msg.content)
        val mediaType = extractMediaType(msg.content)
        val senderId = resolveSenderId(msg.senderId)
        val senderName = resolveSenderName(msg.senderId)
        val replyToId = (msg.replyTo as? TdApi.MessageReplyToMessage)?.messageId
        ayuArchiveRepository.cacheIncomingOrLoadedMessage(
            chatId = msg.chatId,
            messageId = msg.id,
            senderId = senderId,
            senderName = senderName,
            textContent = text.ifBlank { extractMediaLabel(msg.content) },
            mediaType = mediaType,
            timestampSeconds = msg.date,
            isOutgoing = msg.isOutgoing,
            replyToMessageId = replyToId
        )
    }

    private fun appendOrUpdateLiveMessage(tdMsg: TdApi.Message) {
        val mapped = mapTdMessage(tdMsg, tdMsg.chatId)
        _liveMessagesByChat.update { current ->
            val list = current[tdMsg.chatId].orEmpty().toMutableList()
            val idx = list.indexOfFirst { it.id == mapped.id }
            if (idx >= 0) {
                list[idx] = mapped
            } else {
                list.add(mapped)
            }
            list.sortWith(compareByDescending<ChatMessage> { it.timestampSec }.thenByDescending { it.id })
            current + (tdMsg.chatId to list.take(150))
        }
    }

    private fun updateLiveMessageContent(chatId: Long, messageId: Long, content: TdApi.MessageContent) {
        val text = extractMessageText(content).ifBlank { extractMediaLabel(content) }
        val mediaType = extractMediaType(content)
        val spans = extractFormattedSpans(content)
        _liveMessagesByChat.update { current ->
            val list = current[chatId] ?: return@update current
            val updated = list.map { msg ->
                if (msg.id == messageId &&
                    (msg.text != text || msg.mediaType != mediaType || msg.spans != spans)
                ) {
                    msg.copy(
                        text = text,
                        mediaType = mediaType,
                        spans = spans,
                        editCount = msg.editCount + 1
                    )
                } else msg
            }
            current + (chatId to updated)
        }
    }

    private fun removeOrMarkLiveMessagesDeleted(chatId: Long, messageIds: LongArray) {
        val idSet = messageIds.toSet()
        _liveMessagesByChat.update { current ->
            val list = current[chatId] ?: return@update current
            val updated = list.map { msg ->
                if (msg.id in idSet) {
                    msg.copy(isDeletedLocally = true, deletedAtMillis = System.currentTimeMillis())
                } else msg
            }
            current + (chatId to updated)
        }
    }

    private fun updateChatMessagesReadState(chatId: Long, lastReadOutboxId: Long) {
        _liveMessagesByChat.update { current ->
            val list = current[chatId] ?: return@update current
            val updated = list.map { msg ->
                if (msg.isOutgoing && msg.id <= lastReadOutboxId && !msg.isRead) {
                    msg.copy(isRead = true)
                } else msg
            }
            current + (chatId to updated)
        }
    }

    private fun updateLiveMessageReactions(
        chatId: Long,
        messageId: Long,
        info: TdApi.MessageInteractionInfo?
    ) {
        val reactions = mapReactions(info)
        _liveMessagesByChat.update { current ->
            val list = current[chatId] ?: return@update current
            val updated = list.map { msg ->
                if (msg.id == messageId) msg.copy(reactions = reactions) else msg
            }
            current + (chatId to updated)
        }
    }

    private fun mapTdMessage(tdMsg: TdApi.Message, chatId: Long): ChatMessage {
        val chat = rawChats[chatId]
        val text = extractMessageText(tdMsg.content).ifBlank { extractMediaLabel(tdMsg.content) }
        val mediaType = extractMediaType(tdMsg.content)
        val mediaPath = extractMediaPath(tdMsg.content)
        val voiceSec = (tdMsg.content as? TdApi.MessageVoiceNote)?.voiceNote?.duration ?: 0
        val replyMsgId = (tdMsg.replyTo as? TdApi.MessageReplyToMessage)?.messageId
        return ChatMessage(
            id = tdMsg.id,
            chatId = chatId,
            senderId = resolveSenderId(tdMsg.senderId),
            senderName = resolveSenderName(tdMsg.senderId),
            text = text,
            timestampSec = tdMsg.date,
            isOutgoing = tdMsg.isOutgoing,
            isRead = tdMsg.isOutgoing && chat != null && tdMsg.id <= chat.lastReadOutboxMessageId,
            editCount = if (tdMsg.editDate > 0) 1 else 0,
            replyToMessageId = replyMsgId,
            reactions = mapReactions(tdMsg.interactionInfo),
            mediaType = mediaType,
            mediaPath = mediaPath,
            voiceDurationSec = voiceSec,
            spans = extractFormattedSpans(tdMsg.content),
            canForward = tdMsg.canBeSaved || currentSettings.bypassForwardRestriction
        )
    }

    private fun mapReactions(info: TdApi.MessageInteractionInfo?): List<MessageReactionSummary> {
        val reactions = info?.reactions?.reactions ?: return emptyList()
        return reactions.mapNotNull { r ->
            val emoji = (r.type as? TdApi.ReactionTypeEmoji)?.emoji ?: return@mapNotNull null
            MessageReactionSummary(
                emoji = emoji,
                count = r.totalCount,
                isChosen = r.isChosen
            )
        }
    }

    private fun resolveSenderId(sender: TdApi.MessageSender): Long {
        return when (sender) {
            is TdApi.MessageSenderUser -> sender.userId
            is TdApi.MessageSenderChat -> sender.chatId
            else -> 0L
        }
    }

    private fun resolveSenderName(sender: TdApi.MessageSender): String {
        return when (sender) {
            is TdApi.MessageSenderUser -> {
                val u = usersCache[sender.userId]
                if (u != null) listOf(u.firstName, u.lastName).filter { it.isNotBlank() }.joinToString(" ")
                else "Пользователь"
            }
            is TdApi.MessageSenderChat -> rawChats[sender.chatId]?.title ?: "Канал"
            else -> "Участник"
        }
    }

    private fun extractMessageText(content: TdApi.MessageContent): String {
        return when (content) {
            is TdApi.MessageText -> content.text.text
            is TdApi.MessagePhoto -> content.caption.text
            is TdApi.MessageVideo -> content.caption.text
            is TdApi.MessageDocument -> content.caption.text
            is TdApi.MessageVoiceNote -> content.caption.text
            is TdApi.MessageAudio -> content.caption.text
            is TdApi.MessageAnimation -> content.caption.text
            else -> ""
        }
    }

    private fun extractMediaType(content: TdApi.MessageContent): String {
        return when (content) {
            is TdApi.MessageText -> "TEXT"
            is TdApi.MessagePhoto -> "PHOTO"
            is TdApi.MessageVideo -> "VIDEO"
            is TdApi.MessageVoiceNote -> "VOICE"
            is TdApi.MessageVideoNote -> "VIDEO_NOTE"
            is TdApi.MessageSticker -> "STICKER"
            is TdApi.MessageAnimation -> "GIF"
            is TdApi.MessageDocument -> "DOCUMENT"
            else -> "OTHER"
        }
    }

    private fun extractMediaLabel(content: TdApi.MessageContent): String {
        return when (content) {
            is TdApi.MessagePhoto -> "📷 Фото"
            is TdApi.MessageVideo -> "🎬 Видео"
            is TdApi.MessageVoiceNote -> "🎤 Голосовое сообщение"
            is TdApi.MessageVideoNote -> "📹 Видеосообщение"
            is TdApi.MessageSticker -> "${content.sticker.emoji} Стикер"
            is TdApi.MessageAnimation -> "GIF-анимация"
            is TdApi.MessageDocument -> "📄 ${content.document.fileName}"
            else -> "Сообщение"
        }
    }

    private fun extractMediaPath(content: TdApi.MessageContent): String? {
        val file = when (content) {
            is TdApi.MessagePhoto -> content.photo.sizes.lastOrNull()?.photo
            is TdApi.MessageSticker -> content.sticker.thumbnail?.file
            else -> null
        } ?: return null
        if (file.local.path.isEmpty() && file.local.canBeDownloaded && requestedDownloads.add(file.id)) {
            client?.send(TdApi.DownloadFile(file.id, 12, 0, 0, true)) {}
        }
        return file.local.path.takeIf { it.isNotEmpty() }
    }

    private fun extractFormattedSpans(content: TdApi.MessageContent): List<TextSpanRange> {
        val formatted = when (content) {
            is TdApi.MessageText -> content.text
            is TdApi.MessagePhoto -> content.caption
            else -> null
        } ?: return emptyList()
        return formatted.entities.mapNotNull { entity ->
            val kind = when (entity.type.constructor) {
                TdApi.TextEntityTypeBold.CONSTRUCTOR -> SpanKind.BOLD
                TdApi.TextEntityTypeItalic.CONSTRUCTOR -> SpanKind.ITALIC
                TdApi.TextEntityTypeCode.CONSTRUCTOR,
                TdApi.TextEntityTypePre.CONSTRUCTOR,
                TdApi.TextEntityTypePreCode.CONSTRUCTOR -> SpanKind.CODE
                TdApi.TextEntityTypeSpoiler.CONSTRUCTOR -> SpanKind.SPOILER
                TdApi.TextEntityTypeUrl.CONSTRUCTOR,
                TdApi.TextEntityTypeTextUrl.CONSTRUCTOR -> SpanKind.URL
                else -> null
            } ?: return@mapNotNull null
            TextSpanRange(entity.offset, entity.offset + entity.length, kind)
        }
    }

    private fun copyUriToCacheFile(uri: Uri): File? {
        val outFile = try {
            File.createTempFile("upload_", ".jpg", context.cacheDir)
        } catch (error: Exception) {
            Log.e(TAG, "Failed to create upload cache file", error)
            return null
        }
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { source ->
                FileOutputStream(outFile).use { output ->
                    PhotoFileUtils.copyWithLimit(source, output)
                }
            }
            if (outFile.length() == 0L) {
                outFile.delete()
                null
            } else {
                outFile
            }
        } catch (e: Exception) {
            outFile.delete()
            Log.e(TAG, "Failed to copy picker URI", e)
            null
        }
    }

    companion object {
        private const val TAG = "TdLibClientManager"

        @Volatile
        private var instance: TdLibClientManager? = null

        fun getInstance(context: Context, ayuArchiveRepository: AyuArchiveRepository): TdLibClientManager {
            return instance ?: synchronized(this) {
                instance ?: TdLibClientManager(context.applicationContext, ayuArchiveRepository)
                    .also { instance = it }
            }
        }
    }
}

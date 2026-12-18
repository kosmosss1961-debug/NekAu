package com.example

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.example.data.local.SavedMessageEntity
import com.example.data.preferences.NekoAyuSettings
import com.example.data.preferences.NekoThemePreset
import com.example.data.preferences.ThemeMode
import com.example.data.telegram.ChatFolderTab
import com.example.data.telegram.ChatMessage
import com.example.data.telegram.ChatSummary
import com.example.data.telegram.FolderCategory
import com.example.data.telegram.ProxyItem
import com.example.data.telegram.ProxyKind
import com.example.data.telegram.StorySummary
import com.example.data.telegram.TelegramAuthState
import com.example.data.telegram.TelegramInput
import com.example.data.telegram.TelegramUserProfile
import com.example.ui.viewmodel.NekoAyuViewModel
import com.example.ui.views.NativePalette
import com.example.ui.views.NativeTheme
import com.example.ui.views.InputTypes
import com.example.ui.views.actionButton
import com.example.ui.views.dp
import com.example.ui.views.horizontalLayout
import com.example.ui.views.horizontalRule
import com.example.ui.views.roundedBackground
import com.example.ui.views.inputField
import com.example.ui.views.scrollContainer
import com.example.ui.views.switchRow
import com.example.ui.views.textView
import com.example.ui.views.verticalLayout
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Platform Views based UI. It deliberately does not use Jetpack Compose. */
class MainActivity : Activity() {
    private enum class Screen { AUTH, HOME, CHAT, SETTINGS, PROXIES, ARCHIVE }

    private lateinit var viewModel: NekoAyuViewModel
    private lateinit var root: FrameLayout
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var messageJob: Job? = null

    private var screen = Screen.AUTH
    private var showApiCredentials = false
    private var activeChatId: Long? = null
    private var authState: TelegramAuthState = TelegramAuthState.Initializing
    private var settings = NekoAyuSettings()
    private var currentUser: TelegramUserProfile? = null
    private var chats: List<ChatSummary> = emptyList()
    private var folders: List<ChatFolderTab> = emptyList()
    private var stories: List<StorySummary> = emptyList()
    private var selectedFolderId = FolderCategory.ALL.id
    private var searchQuery = ""
    private var proxies: List<ProxyItem> = emptyList()
    private var vpnProfiles: List<com.example.vpn.VpnProfile> = emptyList()
    private var selectedVpnProfileId: String? = null
    private var vpnStatus = com.example.vpn.VpnStatusSnapshot()
    private var deletedMessages: List<SavedMessageEntity> = emptyList()
    private var deletedCount = 0
    private var messages: List<ChatMessage> = emptyList()

    // Keep text across flow-driven re-renders.
    private var phoneInput = ""
    private var codeInput = ""
    private var passwordInput = ""
    private var apiIdInput = ""
    private var apiHashInput = ""
    private var messageInput = ""
    private var proxyServerInput = ""
    private var proxyPortInput = ""
    private var proxySecretInput = ""
    private var proxyPasswordInput = ""
    private var proxyKindIndex = 0
    private var importInput = ""
    private var markedChatId: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel = NekoAyuViewModel(application)
        root = FrameLayout(this)
        setContentView(root)
        collectFlows()
        render()
    }

    private fun collectFlows() {
        uiScope.launch {
            viewModel.authState.collect { value ->
                authState = value
                if (value !is TelegramAuthState.Ready && screen != Screen.AUTH && screen != Screen.PROXIES) {
                    screen = Screen.AUTH
                    activeChatId = null
                }
                if (value is TelegramAuthState.Ready && screen == Screen.AUTH) screen = Screen.HOME
                render()
            }
        }
        uiScope.launch { viewModel.settings.collect { settings = it; render() } }
        uiScope.launch { viewModel.connectionStatus.collect { render() } }
        uiScope.launch {
            viewModel.operationErrors.collect { message ->
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
            }
        }
        uiScope.launch { viewModel.currentUser.collect { currentUser = it; render() } }
        uiScope.launch { viewModel.filteredChats.collect { chats = it; render() } }
        uiScope.launch { viewModel.folderTabs.collect { folders = it; render() } }
        uiScope.launch { viewModel.stories.collect { stories = it; render() } }
        uiScope.launch { viewModel.selectedFolderId.collect { selectedFolderId = it; render() } }
        uiScope.launch { viewModel.searchQuery.collect { searchQuery = it; render() } }
        uiScope.launch { viewModel.proxies.collect { proxies = it; render() } }
        uiScope.launch {
            viewModel.vpnProfiles.collect {
                vpnProfiles = it
                render()
            }
        }
        uiScope.launch { viewModel.selectedVpnProfileId.collect { selectedVpnProfileId = it; render() } }
        uiScope.launch { viewModel.vpnStatus.collect { vpnStatus = it; render() } }
        uiScope.launch { viewModel.deletedMessagesArchive.collect { deletedMessages = it; render() } }
        uiScope.launch { viewModel.deletedCount.collect { deletedCount = it; render() } }
    }

    private fun observeMessages(chatId: Long) {
        messageJob?.cancel()
        markedChatId = null
        messageJob = uiScope.launch {
            viewModel.observeChatMessages(chatId).collect { values ->
                messages = values.sortedWith(compareBy<ChatMessage> { it.timestampSec }.thenBy { it.id })
                if (markedChatId != chatId && messages.isNotEmpty()) {
                    markedChatId = chatId
                    viewModel.markChatRead(chatId, messages.map { it.id }.toLongArray())
                }
                render()
            }
        }
    }

    private fun openChat(chatId: Long) {
        activeChatId = chatId
        screen = Screen.CHAT
        messages = emptyList()
        observeMessages(chatId)
        viewModel.openChat(chatId)
        render()
    }

    private fun openScreen(destination: Screen) {
        screen = destination
        render()
    }

    private val palette: NativePalette
        get() = NativeTheme.palette(settings)

    private fun render() {
        if (!::root.isInitialized) return
        val p = palette
        root.setBackgroundColor(p.background)
        root.removeAllViews()
        val content = when {
            screen == Screen.AUTH || (authState !is TelegramAuthState.Ready && screen != Screen.PROXIES) -> buildAuthScreen()
            screen == Screen.HOME -> buildHomeScreen()
            screen == Screen.CHAT && activeChatId != null -> buildChatScreen(activeChatId!!)
            screen == Screen.SETTINGS -> buildSettingsScreen()
            screen == Screen.PROXIES -> buildProxyScreen()
            screen == Screen.ARCHIVE -> buildArchiveScreen()
            else -> buildHomeScreen()
        }
        root.addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private val textScale: Float
        get() = settings.fontSizeSp.coerceIn(12, 22) / 15f

    private fun themedText(text: CharSequence, size: Float = 16f, bold: Boolean = false): TextView =
        textView(this, text, palette.text, size * textScale, bold)

    private fun themedButton(text: String, primary: Boolean = false, action: () -> Unit): Button {
        val p = palette
        return actionButton(this, text, if (primary) p.primary else p.surface, if (primary) Color.WHITE else p.text) {
            action()
        }.apply { textSize *= textScale }
    }

    private fun themedInput(
        hint: String,
        initial: String,
        type: Int = InputTypes.TEXT,
        singleLine: Boolean = true,
        onChange: (String) -> Unit
    ) = inputField(this, hint, initial, type, singleLine, onChange).apply {
        textSize *= textScale
    }

    private fun topBar(title: String, showBack: Boolean = true): LinearLayout {
        val p = palette
        val bar = horizontalLayout(this, 8)
        bar.setBackgroundColor(p.surface)
        if (showBack) bar.addView(themedButton("Назад") { onBackPressed() })
        val titleView = themedText(title, 20f, true)
        titleView.gravity = Gravity.CENTER_VERTICAL
        titleView.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        bar.addView(titleView)
        return bar
    }

    private fun sectionTitle(text: String): TextView = themedText(text, 18f, true).apply {
        setPadding(0, dp(14), 0, dp(4))
    }

    private fun buildAuthScreen(): View {
        val p = palette
        val box = verticalLayout(this, 24)
        box.addView(themedText("NekoAyu", 32f, true).apply { setTextColor(p.primary) })
        box.addView(themedText("Telegram для Android 4.4.4 (API 19)", 16f))
        box.addView(themedText(authStatusText(), 15f).apply { setPadding(0, dp(12), 0, dp(12)) })

        val state = authState
        when {
            showApiCredentials || state is TelegramAuthState.MissingApiCredentials -> {
                val required = state is TelegramAuthState.MissingApiCredentials
                box.addView(themedText("Введите свои Telegram API ID и API Hash (my.telegram.org). Они сохранятся только на этом устройстве.", 15f))
                box.addView(themedInput("Telegram API ID", apiIdInput, InputTypes.NUMBER) { apiIdInput = it })
                box.addView(themedInput(
                    "Telegram API Hash",
                    apiHashInput,
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                ) { apiHashInput = it })
                box.addView(themedButton("Сохранить и продолжить", primary = true) {
                    val id = apiIdInput.toIntOrNull() ?: 0
                    if (!TelegramInput.isValidApiId(id) || !TelegramInput.isValidApiHash(apiHashInput)) {
                        Toast.makeText(this, "Укажите корректные API ID и API Hash", Toast.LENGTH_LONG).show()
                    } else {
                        val hash = apiHashInput.trim()
                        showApiCredentials = false
                        apiHashInput = ""
                        viewModel.setTelegramApiCredentials(id, hash)
                    }
                })
                if (!required) {
                    box.addView(themedButton("Отмена") {
                        showApiCredentials = false
                        render()
                    })
                }
            }
            state is TelegramAuthState.WaitQrCode -> {
                    box.addView(sectionTitle("Вход по QR-коду"))
                    val bitmap = qrBitmap(state.link)
                    if (bitmap != null) {
                        box.addView(ImageView(this).apply {
                            setImageBitmap(bitmap)
                            layoutParams = LinearLayout.LayoutParams(dp(260), dp(260))
                            scaleType = ImageView.ScaleType.CENTER_INSIDE
                        })
                    } else {
                        box.addView(themedText("Не удалось создать QR-код. Попробуйте вход по номеру.", 15f))
                    }
                    box.addView(themedText(state.link, 13f))
                    box.addView(themedButton("Войти по номеру") {
                        viewModel.cancelQrLogin()
                        phoneInput = ""
                    })
                }
            state is TelegramAuthState.WaitCode -> {
                    box.addView(themedText("Код из Telegram: ${state.phoneNumber}", 15f))
                    box.addView(themedText(state.codeHint, 14f))
                    // Some TDLib authentication methods return a word or a
                    // phrase instead of digits, so a numeric keyboard is not
                    // a valid restriction here.
                    box.addView(themedInput("Код", codeInput, InputTypes.TEXT) { codeInput = it })
                    box.addView(themedButton("Отправить код", primary = true) {
                        viewModel.submitCode(codeInput)
                    })
                }
            state is TelegramAuthState.WaitPassword -> {
                    box.addView(themedText("Двухфакторный пароль. Подсказка: ${state.passwordHint}", 15f))
                    box.addView(themedInput("Пароль", passwordInput, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) {
                        passwordInput = it
                    })
                    box.addView(themedButton("Разблокировать", primary = true) {
                        viewModel.submitPassword(passwordInput)
                    })
                }
                else -> {
                    val phoneField = themedInput("Номер телефона, например +7 999 123-45-67", phoneInput, InputTypes.PHONE) {
                        phoneInput = it
                    }
                    box.addView(phoneField)
                    box.addView(themedButton("Получить код", primary = true) {
                        val number = phoneField.text.toString()
                        phoneInput = number
                        viewModel.submitPhone(number)
                    })
                    box.addView(themedButton("Войти по QR-коду") {
                        viewModel.requestQrLogin()
                    })
                    box.addView(themedButton("API ключи") {
                        showApiCredentials = true
                        render()
                    })
                }
        }

        (authState as? TelegramAuthState.Error)?.message?.let {
            box.addView(themedText(it, 15f))
        }
        (authState as? TelegramAuthState.WaitPhoneNumber)?.let { state ->
            state.errorMessage?.takeIf { it.isNotBlank() }?.let { box.addView(themedText(it, 15f)) }
            state.statusMessage?.takeIf { it.isNotBlank() }?.let { box.addView(themedText(it, 15f)) }
        }
        (authState as? TelegramAuthState.WaitCode)?.errorMessage?.takeIf { it.isNotBlank() }?.let {
            box.addView(themedText(it, 15f))
        }
        (authState as? TelegramAuthState.WaitPassword)?.errorMessage?.takeIf { it.isNotBlank() }?.let {
            box.addView(themedText(it, 15f))
        }
        (authState as? TelegramAuthState.WaitQrCode)?.errorMessage?.takeIf { it.isNotBlank() }?.let {
            box.addView(themedText(it, 15f))
        }
        box.addView(horizontalRule(this, p.divider))
        box.addView(themedButton("Прокси и VPN") { openScreen(Screen.PROXIES) })
        box.addView(themedButton("Сменить тему") { viewModel.toggleDayNightQuick() })
        return scrollContainer(this, box, p.background)
    }

    private fun authStatusText(): String = when (val state = authState) {
        is TelegramAuthState.Initializing -> "Инициализация TDLib..."
        is TelegramAuthState.MissingApiCredentials -> "Требуются API ключи Telegram"
        is TelegramAuthState.WaitPhoneNumber -> "Введите номер телефона"
        is TelegramAuthState.WaitCode -> "Введите код подтверждения"
        is TelegramAuthState.WaitPassword -> "Введите пароль"
        is TelegramAuthState.WaitQrCode -> "Отсканируйте QR-код в другом Telegram"
        is TelegramAuthState.Ready -> "Авторизован"
        is TelegramAuthState.Error -> "Ошибка: ${state.message}"
    }

    private fun buildHomeScreen(): View {
        val p = palette
        val box = verticalLayout(this, 0)
        box.addView(topBar("NekoAyu", showBack = false))
        val userName = currentUser?.fullName ?: "Не авторизован"
        box.addView(themedText("$userName • ${connectionLabel()}", 14f))
        val phoneNumber = currentUser?.phoneNumber
        if (!settings.hidePhoneNumber && !phoneNumber.isNullOrBlank()) {
            box.addView(themedText(phoneNumber, 14f))
        }
        box.addView(themedInput("Поиск чатов", searchQuery) {
            searchQuery = it
            viewModel.updateSearchQuery(it)
        })

        if (settings.showFolderTabs) {
            val folderScroll = HorizontalScrollView(this)
            val folderRow = horizontalLayout(this, 4)
            val folderItems = folders.ifEmpty {
                FolderCategory.values().map { ChatFolderTab(it.id, it.title) }
            }
            folderItems.forEach { folder ->
                folderRow.addView(themedButton(folder.title + if (folder.unreadCount > 0) " (${folder.unreadCount})" else "", primary = folder.id == selectedFolderId) {
                    viewModel.selectFolder(folder.id)
                })
            }
            folderScroll.addView(folderRow)
            box.addView(folderScroll)
        }

        if (settings.showStoriesBar && stories.isNotEmpty()) {
            val storyScroll = HorizontalScrollView(this)
            val storyRow = horizontalLayout(this, 4)
            stories.forEach { story ->
                storyRow.addView(themedButton("Истории: ${story.title}") { viewModel.openStory(story) })
            }
            storyScroll.addView(storyRow)
            box.addView(storyScroll)
        }

        val list = ListView(this)
        list.divider = null
        list.dividerHeight = 0
        list.adapter = ChatAdapter(chats)
        list.onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
            openChat(chats[position].id)
        }
        box.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val actionsScroll = HorizontalScrollView(this)
        val actions = horizontalLayout(this, 4)
        actions.addView(themedButton(if (settings.ghostModeEnabled) "Призрак: вкл" else "Призрак: выкл") {
            viewModel.toggleGhostMode()
        })
        actions.addView(themedButton("Тема") { viewModel.toggleDayNightQuick() })
        actions.addView(themedButton("Настройки") { openScreen(Screen.SETTINGS) })
        actions.addView(themedButton("Прокси") { openScreen(Screen.PROXIES) })
        actions.addView(themedButton("Архив ($deletedCount)") { openScreen(Screen.ARCHIVE) })
        actions.addView(themedButton("Обновить") { viewModel.refreshChats() })
        actions.addView(themedButton("Выйти") { viewModel.logOut() })
        actionsScroll.addView(actions)
        box.addView(actionsScroll)
        return box
    }

    private fun connectionLabel(): String = when (viewModel.connectionStatus.value) {
        com.example.data.telegram.ConnectionStatus.CONNECTED -> "в сети"
        com.example.data.telegram.ConnectionStatus.UPDATING -> "обновление"
        com.example.data.telegram.ConnectionStatus.CONNECTING_PROXY -> "через прокси"
        else -> "подключение"
    }

    private fun buildChatScreen(chatId: Long): View {
        val p = palette
        val box = verticalLayout(this, 0)
        if (settings.showChatWallpaper) {
            box.setBackgroundResource(R.drawable.img_chat_wallpaper_1797496400082)
        }
        val chat = chats.firstOrNull { it.id == chatId }
        box.addView(topBar(chat?.title ?: "Чат"))
        box.addView(themedButton("Загрузить раньше") {
            val oldest = messages.minByOrNull { it.id }?.id ?: 0L
            viewModel.loadOlderMessages(chatId, oldest)
        })
        val list = ListView(this)
        list.divider = null
        list.dividerHeight = 0
        list.adapter = MessageAdapter(messages)
        list.onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
            showMessageActions(messages[position])
        }
        box.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val inputRow = horizontalLayout(this, 4)
        val input = themedInput("Сообщение", messageInput, InputTypes.TEXT_MULTI_LINE, singleLine = false) {
            messageInput = it
        }
        input.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        inputRow.addView(input)
        inputRow.addView(themedButton("Фото") {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            startActivityForResult(intent, REQUEST_PHOTO)
        })
        inputRow.addView(themedButton("Отправить", primary = true) {
            if (messageInput.isBlank()) {
                Toast.makeText(this, "Введите сообщение", Toast.LENGTH_SHORT).show()
            } else {
                viewModel.sendMessage(chatId, messageInput) { result ->
                    if (result.isSuccess) {
                        messageInput = ""
                    } else {
                        Toast.makeText(
                            this,
                            result.exceptionOrNull()?.message ?: "Не удалось отправить сообщение",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    render()
                }
            }
        })
        box.addView(inputRow)
        return box
    }

    private fun showMessageActions(message: ChatMessage) {
        val chatId = message.chatId
        val options = mutableListOf("Перевести", "Реакция ${settings.doubleTapReaction}", "Удалить для себя", "Удалить для всех")
        AlertDialog.Builder(this)
            .setTitle(message.text.ifBlank { message.mediaType })
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> viewModel.translateMessage(chatId, message.id)
                    1 -> {
                        val chosen = message.reactions.any { it.emoji == settings.doubleTapReaction && it.isChosen }
                        viewModel.toggleReaction(chatId, message.id, settings.doubleTapReaction, chosen)
                    }
                    2 -> viewModel.deleteMessage(chatId, message.id, false)
                    3 -> viewModel.deleteMessage(chatId, message.id, true)
                }
            }
            .show()
    }

    private fun buildSettingsScreen(): View {
        val p = palette
        val box = verticalLayout(this, 16)
        box.addView(topBar("Настройки"))
        box.addView(sectionTitle("Оформление"))
        val themeRow = horizontalLayout(this, 4)
        ThemeMode.values().forEach { mode ->
            themeRow.addView(themedButton(mode.labelRu, primary = settings.themeMode == mode) {
                viewModel.setThemeMode(mode)
            })
        }
        box.addView(themeRow)
        box.addView(presetSpinner("Дневная палитра", NekoThemePreset.values().toList(), settings.dayPreset) { viewModel.setDayPreset(it) })
        box.addView(presetSpinner("Ночная палитра", NekoThemePreset.values().toList(), settings.nightPreset) { viewModel.setNightPreset(it) })
        box.addView(switchRow(this, "Системные цвета (Android 12+)", settings.useDynamicColor, p.text, android.os.Build.VERSION.SDK_INT >= 31) {
            viewModel.setUseDynamicColor(it)
        })
        box.addView(seekRow("Размер шрифта", settings.fontSizeSp, 12, 22) { viewModel.setFontSize(it) })
        box.addView(seekRow("Радиус сообщений", settings.bubbleRadiusDp, 4, 24) { viewModel.setBubbleRadius(it) })
        box.addView(switchRow(this, "Обои в чатах", settings.showChatWallpaper, p.text) { viewModel.setShowChatWallpaper(it) })
        box.addView(switchRow(this, "Лёгкий режим", settings.performanceLiteMode, p.text) { viewModel.setPerformanceLiteMode(it) })

        box.addView(sectionTitle("Приватность"))
        box.addView(switchRow(this, "Режим призрака", settings.ghostModeEnabled, p.text) { viewModel.setGhostModeEnabled(it) })
        box.addView(switchRow(this, "Не отправлять о прочтении", settings.ghostDontSendRead, p.text) {
            viewModel.updateBoolPref("ghost_read", it)
        })
        box.addView(switchRow(this, "Не отправлять набирается", settings.ghostDontSendTyping, p.text) {
            viewModel.updateBoolPref("ghost_typing", it)
        })
        box.addView(switchRow(this, "Не открывать истории", settings.ghostDontViewStories, p.text) {
            viewModel.updateBoolPref("ghost_stories", it)
        })
        box.addView(switchRow(this, "Оставаться офлайн", settings.ghostKeepOffline, p.text) {
            viewModel.updateBoolPref("ghost_offline", it)
        })
        box.addView(switchRow(this, "Сохранять удалённые сообщения", settings.saveDeletedMessages, p.text) {
            viewModel.updateBoolPref("save_deleted", it)
        })
        box.addView(switchRow(this, "Сохранять историю правок", settings.saveEditHistory, p.text) {
            viewModel.updateBoolPref("save_edits", it)
        })
        box.addView(switchRow(this, "Скрывать номер", settings.hidePhoneNumber, p.text) {
            viewModel.updateBoolPref("hide_phone", it)
        })

        box.addView(sectionTitle("Telegram"))
        box.addView(themedInput("Реакция по двойному тапу", settings.doubleTapReaction) {
            viewModel.setDoubleTapReaction(it)
        })
        box.addView(themedInput("Язык перевода (ru, en...)", settings.translateTargetLang) {
            viewModel.setTranslateTargetLang(it)
        })
        box.addView(switchRow(this, "Показывать папки", settings.showFolderTabs, p.text) {
            viewModel.updateBoolPref("show_folders", it)
        })
        box.addView(switchRow(this, "Показывать истории", settings.showStoriesBar, p.text) {
            viewModel.updateBoolPref("show_stories", it)
        })
        return scrollContainer(this, box, p.background)
    }

    private fun presetSpinner(
        label: String,
        values: List<NekoThemePreset>,
        selected: NekoThemePreset,
        onSelect: (NekoThemePreset) -> Unit
    ): LinearLayout {
        val row = verticalLayout(this, 4)
        row.addView(themedText(label, 15f))
        var last = values.indexOf(selected).coerceAtLeast(0)
        val spinner = Spinner(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, values.map { it.displayName })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(last)
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (last != position) {
                    last = position
                    onSelect(values[position])
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        row.addView(spinner)
        return row
    }

    private fun seekRow(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit): LinearLayout {
        val row = verticalLayout(this, 4)
        row.addView(themedText("$label: $value", 15f))
        val seek = SeekBar(this)
        seek.max = max - min
        seek.progress = value - min
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) onChange(min + progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })
        row.addView(seek)
        return row
    }

    private fun buildProxyScreen(): View {
        val p = palette
        val box = verticalLayout(this, 12)
        box.addView(topBar("Прокси и VPN"))
        box.addView(sectionTitle("Прокси Telegram"))
        if (proxies.isEmpty()) box.addView(themedText("Прокси не добавлены", 15f))
        proxies.forEach { proxy -> box.addView(proxyRow(proxy)) }
        val proxyActions = horizontalLayout(this, 4)
        proxyActions.addView(themedButton("Отключить текущий") { viewModel.disableProxy() })
        box.addView(proxyActions)

        box.addView(sectionTitle("Добавить прокси"))
        box.addView(themedInput("Сервер", proxyServerInput) { proxyServerInput = it })
        box.addView(themedInput("Порт", proxyPortInput, InputTypes.NUMBER) { proxyPortInput = it })
        val kindSpinner = Spinner(this)
        val kindAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, ProxyKind.values().map { it.label })
        kindAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        kindSpinner.adapter = kindAdapter
        kindSpinner.setSelection(proxyKindIndex)
        kindSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                proxyKindIndex = position
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        box.addView(kindSpinner)
        box.addView(themedInput("Секрет или логин", proxySecretInput) { proxySecretInput = it })
        box.addView(themedInput("Пароль", proxyPasswordInput, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            proxyPasswordInput = it
        })
        box.addView(themedButton("Добавить прокси", primary = true) {
            val port = proxyPortInput.toIntOrNull() ?: 0
            if (proxyServerInput.isBlank() || port !in 1..65535) {
                Toast.makeText(this, "Укажите сервер и корректный порт", Toast.LENGTH_LONG).show()
            } else {
                viewModel.addProxy(proxyServerInput, port, ProxyKind.values()[proxyKindIndex], proxySecretInput, proxyPasswordInput) { result ->
                    Toast.makeText(this, result.getOrNull()?.let { "Прокси добавлен" } ?: result.exceptionOrNull()?.message ?: "Ошибка", Toast.LENGTH_LONG).show()
                    render()
                }
            }
        })

        box.addView(sectionTitle("Импорт ключа или подписки"))
        box.addView(themedInput("vless://, tg://proxy, sing-box JSON или ссылка", importInput, InputTypes.TEXT_MULTI_LINE, singleLine = false) {
            importInput = it
        })
        box.addView(themedButton("Импортировать") {
            viewModel.importVpnOrSubscription(importInput) { result ->
                Toast.makeText(this, result.getOrNull() ?: result.exceptionOrNull()?.message ?: "Ошибка", Toast.LENGTH_LONG).show()
                render()
            }
        })

        box.addView(sectionTitle("Системный VPN"))
        box.addView(themedText("На Android 4.4 системный VPN недоступен: libbox требует более новой версии Android. Прокси Telegram продолжают работать.", 14f))
        vpnProfiles.forEach { profile ->
            val row = verticalLayout(this, 6)
            row.setBackgroundColor(p.surface)
            row.addView(themedText("${profile.name} • ${profile.protocol.badge}", 15f, true))
            val actions = horizontalLayout(this, 4)
            actions.addView(themedButton(if (selectedVpnProfileId == profile.id) "Выбран" else "Выбрать") {
                viewModel.selectVpnProfile(profile.id)
            })
            actions.addView(themedButton("Удалить") { viewModel.removeVpnProfile(profile.id) })
            row.addView(actions)
            box.addView(row)
        }
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            val vpnActions = horizontalLayout(this, 4)
            vpnActions.addView(themedButton("Подключить") { viewModel.startSelectedVpn(this) })
            vpnActions.addView(themedButton("Отключить") { viewModel.stopVpn(this) })
            box.addView(vpnActions)
        }
        vpnStatus.errorMessage?.let { box.addView(themedText(it, 14f)) }
        return scrollContainer(this, box, p.background)
    }

    private fun proxyRow(proxy: ProxyItem): View {
        val p = palette
        val row = verticalLayout(this, 6)
        row.setBackgroundColor(p.surface)
        row.addView(themedText("${proxy.server}:${proxy.port} • ${proxy.kind.label}", 15f, true))
        row.addView(themedText(if (proxy.isEnabled) "Включён" else "Выключен${proxy.pingMs?.let { " • ${it} мс" }.orEmpty()}", 14f))
        proxy.errorText?.let { row.addView(themedText(it, 13f)) }
        val actions = horizontalLayout(this, 4)
        actions.addView(themedButton(if (proxy.isEnabled) "Выключить" else "Включить") {
            if (proxy.isEnabled) viewModel.disableProxy() else viewModel.enableProxy(proxy.id)
        })
        actions.addView(themedButton("Проверить") { viewModel.pingProxy(proxy.id) })
        actions.addView(themedButton("Удалить") { viewModel.removeProxy(proxy.id) })
        row.addView(actions)
        return row
    }

    private fun buildArchiveScreen(): View {
        val p = palette
        val box = verticalLayout(this, 0)
        box.addView(topBar("Удалённые сообщения ($deletedCount)"))
        val list = ListView(this)
        list.divider = null
        list.adapter = ArchiveAdapter(deletedMessages)
        box.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        box.addView(themedButton("Очистить архив") { viewModel.clearDeletedArchive() })
        return box
    }

    private inner class ChatAdapter(private val items: List<ChatSummary>) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].id
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val p = palette
            val item = items[position]
            val row = verticalLayout(this@MainActivity, 10)
            row.setBackgroundColor(p.surface)
            row.addView(themedText(item.title + if (item.isVerified) " ✓" else "", 17f, true))
            row.addView(themedText(item.lastMessagePreview.ifBlank { "Нет сообщений" }, 14f))
            val meta = buildString {
                if (item.unreadCount > 0) append(" • ${item.unreadCount} новых")
                if (item.isPinned) append(" • закреплён")
                if (item.hasDeletedArchive) append(" • есть архив")
            }
            if (meta.isNotEmpty()) row.addView(themedText(meta, 13f))
            return row
        }
    }

    private inner class MessageAdapter(private val items: List<ChatMessage>) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].id
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val p = palette
            val item = items[position]
            val row = verticalLayout(this@MainActivity, 10)
            row.background = roundedBackground(
                this@MainActivity,
                if (item.isOutgoing) p.outgoing else p.incoming,
                settings.bubbleRadiusDp
            )
            if (!item.isOutgoing) row.addView(themedText(item.senderName.ifBlank { "Пользователь" }, 13f, true))
            val body = item.translatedText ?: item.text
            row.addView(themedText(body.ifBlank { mediaLabel(item.mediaType) }, 16f))
            if (item.translatedText != null && item.text.isNotBlank()) {
                row.addView(themedText("Оригинал: ${item.text}", 13f))
            }
            val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.timestampSec * 1000L))
            val badges = buildString {
                append(time)
                if (item.isOutgoing) append(if (item.isRead) " ✓✓" else " ✓")
                if (item.editCount > 0) append(" • изм.")
                if (item.isDeletedLocally) append(" • удалено")
                if (item.reactions.isNotEmpty()) append(" ${item.reactions.joinToString(" ") { "${it.emoji}${it.count}" }}")
            }
            row.addView(themedText(badges, 12f))
            return row
        }
    }

    private inner class ArchiveAdapter(private val items: List<SavedMessageEntity>) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val item = items[position]
            val row = verticalLayout(this@MainActivity, 10)
            row.setBackgroundColor(palette.surface)
            row.addView(themedText("Чат ${item.chatId} • сообщение ${item.messageId}", 14f, true))
            row.addView(themedText(item.textContent.ifBlank { mediaLabel(item.mediaType) }, 16f))
            return row
        }
    }

    private fun mediaLabel(type: String): String = when (type) {
        "PHOTO" -> "Фото"
        "VIDEO" -> "Видео"
        "VOICE" -> "Голосовое сообщение"
        "VIDEO_NOTE" -> "Видеосообщение"
        "STICKER" -> "Стикер"
        "GIF" -> "GIF"
        "DOCUMENT" -> "Документ"
        else -> "Сообщение"
    }

    private fun qrBitmap(text: String): Bitmap? = try {
        val size = 512
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (y in 0 until size) {
            for (x in 0 until size) bitmap.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
        }
        bitmap
    } catch (error: Exception) {
        null
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_PHOTO && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val chatId = activeChatId ?: return
            viewModel.sendPhoto(chatId, uri, messageInput) { result ->
                if (result.isSuccess) {
                    messageInput = ""
                    Toast.makeText(this, "Фотография отправлена", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(
                        this,
                        result.exceptionOrNull()?.message ?: "Не удалось отправить фотографию",
                        Toast.LENGTH_LONG
                    ).show()
                }
                render()
            }
        }
    }

    override fun onBackPressed() {
        when (screen) {
            Screen.CHAT, Screen.SETTINGS, Screen.PROXIES, Screen.ARCHIVE -> {
                activeChatId = null
                messageJob?.cancel()
                screen = if (authState is TelegramAuthState.Ready) Screen.HOME else Screen.AUTH
                render()
            }
            else -> super.onBackPressed()
        }
    }

    override fun onDestroy() {
        messageJob?.cancel()
        uiScope.cancel()
        viewModel.clear()
        super.onDestroy()
    }

    companion object {
        private const val REQUEST_PHOTO = 4404
    }
}

package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Badge
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.NekoAyuSettings
import com.example.data.telegram.ChatFolderTab
import com.example.data.telegram.ChatSummary
import com.example.data.telegram.ConnectionStatus
import com.example.data.telegram.StorySummary
import com.example.data.telegram.TelegramUserProfile
import com.example.ui.components.NekoAvatar
import com.example.ui.theme.AyuEmerald
import com.example.ui.theme.LocalNekoAyuColors
import com.example.ui.theme.VerifiedCheckBlue
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnStatusSnapshot
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsHomeScreen(
    settings: NekoAyuSettings,
    connectionStatus: ConnectionStatus,
    currentUser: TelegramUserProfile?,
    folders: List<ChatFolderTab>,
    selectedFolderId: Int,
    chats: List<ChatSummary>,
    stories: List<StorySummary>,
    searchQuery: String,
    deletedCount: Int,
    vpnStatus: VpnStatusSnapshot = VpnStatusSnapshot(),
    selectedChatId: Long? = null,
    onSelectFolder: (Int) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (Long) -> Unit,
    onOpenStory: (StorySummary) -> Unit,
    onToggleGhostMode: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProxyManager: () -> Unit,
    onOpenDeletedArchive: () -> Unit,
    onRefreshChats: () -> Unit,
    onLogOut: () -> Unit
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val extended = LocalNekoAyuColors.current
    var searchVisible by remember { mutableStateOf(false) }
    var activeStory by remember { mutableStateOf<StorySummary?>(null) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NekoDrawerContent(
                user = currentUser,
                settings = settings,
                deletedCount = deletedCount,
                vpnStatus = vpnStatus,
                onToggleTheme = onToggleTheme,
                onToggleGhostMode = onToggleGhostMode,
                onOpenDeletedArchive = {
                    scope.launch { drawerState.close() }
                    onOpenDeletedArchive()
                },
                onOpenProxyManager = {
                    scope.launch { drawerState.close() }
                    onOpenProxyManager()
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    onOpenSettings()
                },
                onLogOut = {
                    scope.launch { drawerState.close() }
                    onLogOut()
                }
            )
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                Column(modifier = Modifier.background(extended.headerContainer)) {
                    TopAppBar(
                        modifier = Modifier.statusBarsPadding(),
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = extended.headerContainer,
                            titleContentColor = extended.onHeaderContainer,
                            navigationIconContentColor = extended.onHeaderContainer,
                            actionIconContentColor = extended.onHeaderContainer
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("drawer_menu_button")
                            ) {
                                Icon(Icons.Outlined.Menu, contentDescription = "Открыть меню")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = "NekoAyu",
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1
                                )
                                val subtitleParts = buildList {
                                    add(connectionStatus.labelRu)
                                    if (settings.ghostModeEnabled) add("Призрак")
                                    if (vpnStatus.state == VpnConnectionState.CONNECTED) add("VPN")
                                }
                                Text(
                                    text = subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.onHeaderContainer.copy(alpha = 0.8f)
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onToggleGhostMode,
                                modifier = Modifier.testTag("header_ghost_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = "Режим призрака",
                                    tint = if (settings.ghostModeEnabled) {
                                        extended.ghostActive
                                    } else {
                                        extended.onHeaderContainer.copy(alpha = 0.65f)
                                    }
                                )
                            }
                            IconButton(
                                onClick = onOpenProxyManager,
                                modifier = Modifier.testTag("header_proxy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = "VPN и Прокси",
                                    tint = if (vpnStatus.state == VpnConnectionState.CONNECTED) {
                                        AyuEmerald
                                    } else {
                                        extended.onHeaderContainer
                                    }
                                )
                            }
                            IconButton(
                                onClick = {
                                    searchVisible = !searchVisible
                                    if (!searchVisible) onSearchQueryChange("")
                                },
                                modifier = Modifier.testTag("header_search_button")
                            ) {
                                Icon(
                                    imageVector = if (searchVisible) Icons.Outlined.Close else Icons.Outlined.Search,
                                    contentDescription = "Поиск"
                                )
                            }
                        }
                    )

                    AnimatedVisibility(visible = searchVisible) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Поиск по чатам и сообщениям...") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("chat_search_input")
                        )
                    }

                    if (settings.showFolderTabs && folders.isNotEmpty()) {
                        val selectedIndex = folders.indexOfFirst { it.id == selectedFolderId }.coerceAtLeast(0)
                        ScrollableTabRow(
                            selectedTabIndex = selectedIndex,
                            containerColor = extended.headerContainer,
                            contentColor = extended.onHeaderContainer,
                            edgePadding = 12.dp,
                            divider = {}
                        ) {
                            folders.forEach { folder ->
                                Tab(
                                    selected = folder.id == selectedFolderId,
                                    onClick = { onSelectFolder(folder.id) },
                                    modifier = Modifier.testTag("folder_tab_${folder.id}"),
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = folder.title,
                                                maxLines = 1,
                                                fontWeight = if (folder.id == selectedFolderId) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (folder.unreadCount > 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (folder.id == selectedFolderId) {
                                                        MaterialTheme.colorScheme.secondary
                                                    } else {
                                                        extended.onHeaderContainer.copy(alpha = 0.2f)
                                                    }
                                                ) {
                                                    Text(
                                                        text = folder.unreadCount.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (connectionStatus != ConnectionStatus.CONNECTED) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                }

                if (settings.showStoriesBar && stories.isNotEmpty()) {
                    StoriesStrip(
                        stories = stories,
                        ghostActive = settings.ghostModeEnabled && settings.ghostDontViewStories,
                        onStoryClick = { story ->
                            activeStory = story
                            onOpenStory(story)
                        }
                    )
                    HorizontalDivider(color = extended.dividerSubtle)
                }

                if (chats.isEmpty()) {
                    EmptyChatsState(onRefresh = onRefreshChats)
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chats_lazy_list"),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        items(
                            items = chats,
                            key = { it.id },
                            contentType = { "chat_summary_row" }
                        ) { chat ->
                            ChatRowItem(
                                chat = chat,
                                isSelected = chat.id == selectedChatId,
                                onClick = { onOpenChat(chat.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    activeStory?.let { story ->
        ModalBottomSheet(onDismissRequest = { activeStory = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NekoAvatar(
                        title = story.title,
                        avatarPath = story.avatarPath,
                        size = 48.dp,
                        hasStoryRing = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(story.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (settings.ghostModeEnabled && settings.ghostDontViewStories) {
                                "Анонимный просмотр (Призрак AyuGram)"
                            } else {
                                "Историй: ${story.storyCount}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.ghostActive
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = story.caption.ifBlank { "Активная история пользователя (${story.storyCount} шт.)." },
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun StoriesStrip(
    stories: List<StorySummary>,
    ghostActive: Boolean,
    onStoryClick: (StorySummary) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(stories, key = { it.chatId }) { story ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(66.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onStoryClick(story) }
                    .padding(vertical = 4.dp)
                    .testTag("story_item_${story.chatId}")
            ) {
                Box {
                    NekoAvatar(
                        title = story.title,
                        avatarPath = story.avatarPath,
                        size = 54.dp,
                        hasStoryRing = story.hasUnviewed
                    )
                    if (ghostActive) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(18.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = "Анонимный просмотр",
                                tint = LocalNekoAyuColors.current.ghostActive,
                                modifier = Modifier.padding(3.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = story.title,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ChatRowItem(
    chat: ChatSummary,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val extended = LocalNekoAyuColors.current
    val timeFormatted = remember(chat.lastMessageTimeSec) {
        formatShortTime(chat.lastMessageTimeSec)
    }

    Surface(
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("chat_row_${chat.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NekoAvatar(
                title = chat.title,
                avatarPath = chat.avatarPath,
                size = 52.dp,
                hasStoryRing = chat.hasActiveStory,
                isOnline = chat.isOnline
            )

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = chat.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (chat.isVerified) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Подтверждён",
                                tint = VerifiedCheckBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (chat.isMuted) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsOff,
                                contentDescription = "Без звука",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (chat.lastMessageOutgoing) {
                            Icon(
                                imageVector = if (chat.lastMessageRead) Icons.Filled.DoneAll else Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (timeFormatted.isNotEmpty()) {
                            Text(
                                text = timeFormatted,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chat.unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chat.lastMessagePreview.ifBlank { "Нет сообщений" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (chat.hasDeletedArchive) {
                            Surface(
                                shape = CircleShape,
                                color = extended.deletedBadgeBg
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = "Есть сохранённые удалённые",
                                    tint = extended.deletedBadgeFg,
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(13.dp)
                                )
                            }
                        }
                        if (chat.isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Закреплён",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        if (chat.unreadCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (chat.isMuted) MaterialTheme.colorScheme.outline else extended.unreadBadge
                            ) {
                                Text(
                                    text = chat.unreadCount.toString(),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatsState(onRefresh: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Refresh,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Чаты загружаются или папка пуста",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Нажмите кнопку ниже, чтобы обновить список диалогов из TDLib.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onRefresh)
            ) {
                Text(
                    text = "Обновить чаты",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun NekoDrawerContent(
    user: TelegramUserProfile?,
    settings: NekoAyuSettings,
    deletedCount: Int,
    vpnStatus: VpnStatusSnapshot,
    onToggleTheme: () -> Unit,
    onToggleGhostMode: () -> Unit,
    onOpenDeletedArchive: () -> Unit,
    onOpenProxyManager: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogOut: () -> Unit
) {
    val extended = LocalNekoAyuColors.current
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(extended.headerContainer)
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                NekoAvatar(
                    title = user?.fullName ?: "NekoAyu",
                    avatarPath = user?.avatarPath,
                    size = 60.dp
                )
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("drawer_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (extended.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Переключить день/ночь",
                        tint = extended.onHeaderContainer
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = user?.fullName ?: "Аккаунт Telegram",
                style = MaterialTheme.typography.titleMedium,
                color = extended.onHeaderContainer
            )
            val phoneDisplay = when {
                settings.hidePhoneNumber -> "Номер скрыт (Режим приватности)"
                user != null && user.phoneNumber.isNotBlank() -> "+${user.phoneNumber.trimStart('+')}"
                user != null && user.username.isNotBlank() -> "@${user.username}"
                else -> "Подключено через TDLib"
            }
            Text(
                text = phoneDisplay,
                style = MaterialTheme.typography.bodySmall,
                color = extended.onHeaderContainer.copy(alpha = 0.78f)
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleGhostMode)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VisibilityOff,
                    contentDescription = null,
                    tint = if (settings.ghostModeEnabled) extended.ghostActive else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column {
                    Text("Режим призрака", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (settings.ghostModeEnabled) "Невидимость активна" else "Обычный статус",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = settings.ghostModeEnabled,
                onCheckedChange = { onToggleGhostMode() },
                modifier = Modifier.testTag("drawer_ghost_switch")
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = extended.dividerSubtle)

        NavigationDrawerItem(
            label = { Text("Удалённые сообщения (AyuGram)") },
            icon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null) },
            badge = {
                if (deletedCount > 0) {
                    Badge { Text(deletedCount.toString()) }
                }
            },
            selected = false,
            onClick = onOpenDeletedArchive,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("drawer_deleted_archive")
        )

        NavigationDrawerItem(
            label = { Text("VPN и Прокси (Happ / Nekogram)") },
            icon = {
                Icon(
                    Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = if (vpnStatus.state == VpnConnectionState.CONNECTED) AyuEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            badge = {
                if (vpnStatus.state == VpnConnectionState.CONNECTED) {
                    Badge(containerColor = AyuEmerald, contentColor = Color.White) {
                        Text("ON")
                    }
                }
            },
            selected = false,
            onClick = onOpenProxyManager,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("drawer_proxy_manager")
        )

        NavigationDrawerItem(
            label = { Text("Настройки NekoAyu") },
            icon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
            selected = false,
            onClick = onOpenSettings,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("drawer_settings")
        )

        Spacer(Modifier.weight(1f))
        HorizontalDivider(color = extended.dividerSubtle)

        NavigationDrawerItem(
            label = { Text("Выйти из аккаунта") },
            icon = { Icon(Icons.Outlined.Logout, contentDescription = null) },
            selected = false,
            onClick = onLogOut,
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .testTag("drawer_logout")
        )
    }
}

private fun formatShortTime(epochSec: Int): String {
    if (epochSec <= 0) return ""
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date(epochSec * 1000L))
}

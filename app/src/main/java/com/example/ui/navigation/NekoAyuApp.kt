package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.telegram.TelegramAuthState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ChatsHomeScreen
import com.example.ui.screens.DeletedArchiveScreen
import com.example.ui.screens.NekoAyuSettingsScreen
import com.example.ui.screens.ProxyManagerScreen
import com.example.ui.theme.NekoAyuTheme
import com.example.ui.viewmodel.NekoAyuViewModel
import kotlinx.serialization.Serializable

@Serializable
sealed interface NekoAyuRoute {
    @Serializable data object Auth : NekoAyuRoute
    @Serializable data object Home : NekoAyuRoute
    @Serializable data class Chat(val chatId: Long) : NekoAyuRoute
    @Serializable data object Settings : NekoAyuRoute
    @Serializable data object ProxyManager : NekoAyuRoute
    @Serializable data object DeletedArchive : NekoAyuRoute
}

@Composable
fun NekoAyuApp(
    viewModel: NekoAyuViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val folders by viewModel.folderTabs.collectAsStateWithLifecycle()
    val selectedFolderId by viewModel.selectedFolderId.collectAsStateWithLifecycle()
    val chats by viewModel.filteredChats.collectAsStateWithLifecycle()
    val stories by viewModel.stories.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val proxies by viewModel.proxies.collectAsStateWithLifecycle()
    val vpnProfiles by viewModel.vpnProfiles.collectAsStateWithLifecycle()
    val selectedVpnProfileId by viewModel.selectedVpnProfileId.collectAsStateWithLifecycle()
    val vpnStatus by viewModel.vpnStatus.collectAsStateWithLifecycle()
    val deletedArchive by viewModel.deletedMessagesArchive.collectAsStateWithLifecycle()
    val deletedCount by viewModel.deletedCount.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val navController = rememberNavController()

    NekoAyuTheme(settings = settings) {
        val startDestination = remember {
            if (authState is TelegramAuthState.Ready) {
                NekoAyuRoute.Home
            } else {
                NekoAyuRoute.Auth
            }
        }

        NavHost(
            navController = navController,
            startDestination = startDestination
        ) {
            composable<NekoAyuRoute.Auth> {
                LaunchedEffect(authState) {
                    if (authState is TelegramAuthState.Ready) {
                        navController.navigate(NekoAyuRoute.Home) {
                            popUpTo(NekoAyuRoute.Auth) { inclusive = true }
                        }
                    }
                }
                if (authState !is TelegramAuthState.Ready) {
                    AuthScreen(
                        authState = authState,
                        vpnStatus = vpnStatus,
                        onSubmitPhone = viewModel::submitPhone,
                        onSubmitCode = viewModel::submitCode,
                        onSubmitPassword = viewModel::submitPassword,
                        onRequestQrLogin = viewModel::requestQrLogin,
                        onCancelQrLogin = viewModel::cancelQrLogin,
                        onOpenProxyManager = { navController.navigate(NekoAyuRoute.ProxyManager) },
                        onToggleTheme = viewModel::toggleDayNightQuick
                    )
                }
            }

            composable<NekoAyuRoute.Home> {
                LaunchedEffect(authState) {
                    if (authState !is TelegramAuthState.Ready) {
                        navController.navigate(NekoAyuRoute.Auth) {
                            popUpTo(NekoAyuRoute.Home) { inclusive = true }
                        }
                    }
                }
                if (authState is TelegramAuthState.Ready) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isExpanded = maxWidth >= 840.dp
                        var detailChatId by rememberSaveable { mutableStateOf<Long?>(null) }

                        if (isExpanded) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                                    ChatsHomeScreen(
                                        settings = settings,
                                        connectionStatus = connectionStatus,
                                        currentUser = currentUser,
                                        folders = folders,
                                        selectedFolderId = selectedFolderId,
                                        chats = chats,
                                        stories = stories,
                                        searchQuery = searchQuery,
                                        deletedCount = deletedCount,
                                        vpnStatus = vpnStatus,
                                        selectedChatId = detailChatId,
                                        onSelectFolder = viewModel::selectFolder,
                                        onSearchQueryChange = viewModel::updateSearchQuery,
                                        onOpenChat = { id -> detailChatId = id },
                                        onOpenStory = viewModel::openStory,
                                        onToggleGhostMode = viewModel::toggleGhostMode,
                                        onToggleTheme = viewModel::toggleDayNightQuick,
                                        onOpenSettings = { navController.navigate(NekoAyuRoute.Settings) },
                                        onOpenProxyManager = { navController.navigate(NekoAyuRoute.ProxyManager) },
                                        onOpenDeletedArchive = { navController.navigate(NekoAyuRoute.DeletedArchive) },
                                        onRefreshChats = viewModel::refreshChats,
                                        onLogOut = viewModel::logOut
                                    )
                                }
                                VerticalDivider()
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    val activeId = detailChatId
                                    if (activeId == null) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "Выберите чат для начала общения",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        val messages by remember(activeId) {
                                            viewModel.observeChatMessages(activeId)
                                        }.collectAsStateWithLifecycle(initialValue = emptyList())
                                        ChatThreadScreen(
                                            chat = viewModel.getChatSummary(activeId),
                                            chatId = activeId,
                                            messages = messages,
                                            settings = settings,
                                            showBackButton = false,
                                            onBack = { detailChatId = null },
                                            onOpenChat = viewModel::openChat,
                                            onLoadOlder = viewModel::loadOlderMessages,
                                            onSendText = viewModel::sendMessage,
                                            onSendPhoto = viewModel::sendPhoto,
                                            onTyping = viewModel::notifyTyping,
                                            onMarkRead = viewModel::markChatRead,
                                            onToggleReaction = viewModel::toggleReaction,
                                            onTranslateMessage = viewModel::translateMessage,
                                            onDeleteMessage = viewModel::deleteMessage
                                        )
                                    }
                                }
                            }
                        } else {
                            ChatsHomeScreen(
                                settings = settings,
                                connectionStatus = connectionStatus,
                                currentUser = currentUser,
                                folders = folders,
                                selectedFolderId = selectedFolderId,
                                chats = chats,
                                stories = stories,
                                searchQuery = searchQuery,
                                deletedCount = deletedCount,
                                vpnStatus = vpnStatus,
                                onSelectFolder = viewModel::selectFolder,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onOpenChat = { chatId -> navController.navigate(NekoAyuRoute.Chat(chatId)) },
                                onOpenStory = viewModel::openStory,
                                onToggleGhostMode = viewModel::toggleGhostMode,
                                onToggleTheme = viewModel::toggleDayNightQuick,
                                onOpenSettings = { navController.navigate(NekoAyuRoute.Settings) },
                                onOpenProxyManager = { navController.navigate(NekoAyuRoute.ProxyManager) },
                                onOpenDeletedArchive = { navController.navigate(NekoAyuRoute.DeletedArchive) },
                                onRefreshChats = viewModel::refreshChats,
                                onLogOut = viewModel::logOut
                            )
                        }
                    }
                }
            }

            composable<NekoAyuRoute.Chat> { backStackEntry ->
                val route = backStackEntry.toRoute<NekoAyuRoute.Chat>()
                val messages by remember(route.chatId) {
                    viewModel.observeChatMessages(route.chatId)
                }.collectAsStateWithLifecycle(initialValue = emptyList())

                ChatThreadScreen(
                    chat = viewModel.getChatSummary(route.chatId),
                    chatId = route.chatId,
                    messages = messages,
                    settings = settings,
                    showBackButton = true,
                    onBack = { navController.popBackStack() },
                    onOpenChat = viewModel::openChat,
                    onLoadOlder = viewModel::loadOlderMessages,
                    onSendText = viewModel::sendMessage,
                    onSendPhoto = viewModel::sendPhoto,
                    onTyping = viewModel::notifyTyping,
                    onMarkRead = viewModel::markChatRead,
                    onToggleReaction = viewModel::toggleReaction,
                    onTranslateMessage = viewModel::translateMessage,
                    onDeleteMessage = viewModel::deleteMessage
                )
            }

            composable<NekoAyuRoute.Settings> {
                NekoAyuSettingsScreen(
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onSetThemeMode = viewModel::setThemeMode,
                    onSetDayPreset = viewModel::setDayPreset,
                    onSetNightPreset = viewModel::setNightPreset,
                    onSetCustomAccent = viewModel::setCustomAccent,
                    onSetDynamicColor = viewModel::setUseDynamicColor,
                    onSetBubbleRadius = viewModel::setBubbleRadius,
                    onSetFontSize = viewModel::setFontSize,
                    onSetShowWallpaper = viewModel::setShowChatWallpaper,
                    onSetPerformanceLite = viewModel::setPerformanceLiteMode,
                    onSetGhostMode = viewModel::setGhostModeEnabled,
                    onUpdateBoolPref = viewModel::updateBoolPref,
                    onSetDoubleTapReaction = viewModel::setDoubleTapReaction,
                    onSetTranslateLang = viewModel::setTranslateTargetLang
                )
            }

            composable<NekoAyuRoute.ProxyManager> {
                ProxyManagerScreen(
                    proxies = proxies,
                    vpnProfiles = vpnProfiles,
                    selectedVpnProfileId = selectedVpnProfileId,
                    vpnStatus = vpnStatus,
                    onBack = { navController.popBackStack() },
                    onEnableProxy = viewModel::enableProxy,
                    onDisableProxy = viewModel::disableProxy,
                    onPingProxy = viewModel::pingProxy,
                    onRemoveProxy = viewModel::removeProxy,
                    onAddProxy = viewModel::addProxy,
                    onImportVpnOrSubscription = viewModel::importVpnOrSubscription,
                    onSelectVpnProfile = viewModel::selectVpnProfile,
                    onRemoveVpnProfile = viewModel::removeVpnProfile,
                    onStartVpn = { viewModel.startSelectedVpn(context) },
                    onStopVpn = { viewModel.stopVpn(context) }
                )
            }

            composable<NekoAyuRoute.DeletedArchive> {
                DeletedArchiveScreen(
                    deletedMessages = deletedArchive,
                    onBack = { navController.popBackStack() },
                    onOpenChat = { chatId ->
                        navController.navigate(NekoAyuRoute.Chat(chatId))
                    },
                    onClearArchive = viewModel::clearDeletedArchive
                )
            }
        }
    }
}

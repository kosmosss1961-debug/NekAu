package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.telegram.ProxyItem
import com.example.data.telegram.ProxyKind
import com.example.ui.theme.AyuEmerald
import com.example.ui.theme.LocalNekoAyuColors
import com.example.ui.theme.MonoFontFamily
import com.example.vpn.VpnConnectionState
import com.example.vpn.VpnProfile
import com.example.vpn.VpnStatusSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProxyManagerScreen(
    proxies: List<ProxyItem>,
    vpnProfiles: List<VpnProfile>,
    selectedVpnProfileId: String?,
    vpnStatus: VpnStatusSnapshot,
    onBack: () -> Unit,
    onEnableProxy: (Int) -> Unit,
    onDisableProxy: () -> Unit,
    onPingProxy: (Int) -> Unit,
    onRemoveProxy: (Int) -> Unit,
    onAddProxy: (String, Int, ProxyKind, String, String, (Result<Unit>) -> Unit) -> Unit,
    onImportVpnOrSubscription: (String, (Result<String>) -> Unit) -> Unit,
    onSelectVpnProfile: (String) -> Unit,
    onRemoveVpnProfile: (String) -> Unit,
    onStartVpn: () -> Unit,
    onStopVpn: () -> Unit
) {
    val extended = LocalNekoAyuColors.current
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddProxySheet by remember { mutableStateOf(false) }

    val anyProxyEnabled = proxies.any { it.isEnabled }
    val subtitleText = when {
        vpnStatus.state == VpnConnectionState.CONNECTED ->
            "VPN активен • ${vpnStatus.activeProfileName ?: "Весь телефон"}"
        vpnStatus.state == VpnConnectionState.CONNECTING ->
            "Подключение VPN..."
        anyProxyEnabled -> "Прокси Telegram подключён"
        else -> "Прямое соединение"
    }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            Column(modifier = Modifier.background(extended.headerContainer)) {
                TopAppBar(
                    modifier = Modifier.statusBarsPadding(),
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = extended.headerContainer,
                        titleContentColor = extended.onHeaderContainer,
                        navigationIconContentColor = extended.onHeaderContainer
                    ),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("proxy_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    },
                    title = {
                        Column {
                            Text("VPN и Прокси", style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (vpnStatus.state == VpnConnectionState.CONNECTED) {
                                    AyuEmerald
                                } else {
                                    extended.onHeaderContainer.copy(alpha = 0.8f)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = extended.headerContainer,
                    contentColor = extended.onHeaderContainer
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("tab_vpn"),
                        text = { Text("VPN (Весь телефон)") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("tab_telegram_proxy"),
                        text = { Text("Прокси Telegram") }
                    )
                }
            }
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = { showAddProxySheet = true },
                    modifier = Modifier.testTag("add_proxy_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Добавить прокси")
                }
            }
        }
    ) { innerPadding ->
        if (selectedTab == 0) {
            VpnHappTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                vpnProfiles = vpnProfiles,
                selectedVpnProfileId = selectedVpnProfileId,
                vpnStatus = vpnStatus,
                onImportVpnOrSubscription = onImportVpnOrSubscription,
                onSelectVpnProfile = onSelectVpnProfile,
                onRemoveVpnProfile = onRemoveVpnProfile,
                onStartVpn = onStartVpn,
                onStopVpn = onStopVpn
            )
        } else {
            TelegramProxyTab(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                proxies = proxies,
                anyProxyEnabled = anyProxyEnabled,
                onEnableProxy = onEnableProxy,
                onDisableProxy = onDisableProxy,
                onPingProxy = onPingProxy,
                onRemoveProxy = onRemoveProxy
            )
        }
    }

    if (showAddProxySheet) {
        var kind by remember { mutableStateOf(ProxyKind.MTPROTO) }
        var server by remember { mutableStateOf("") }
        var portText by remember { mutableStateOf("443") }
        var secretOrUser by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var isSaving by remember { mutableStateOf(false) }

        ModalBottomSheet(onDismissRequest = { showAddProxySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Новый прокси-сервер", style = MaterialTheme.typography.titleLarge)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text("Сервер (IP или домен)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = portText,
                    onValueChange = { portText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Порт") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = secretOrUser,
                    onValueChange = { secretOrUser = it },
                    label = {
                        Text(if (kind == ProxyKind.MTPROTO) "Secret (hex / ee...)" else "Логин (необязательно)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind != ProxyKind.MTPROTO) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Пароль (необязательно)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        val port = portText.toIntOrNull() ?: 443
                        isSaving = true
                        onAddProxy(server, port, kind, secretOrUser, password) { result ->
                            isSaving = false
                            result.onSuccess {
                                showAddProxySheet = false
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Ошибка прокси", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = server.isNotBlank() && !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(if (isSaving) "Сохранение..." else "Добавить и включить")
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun VpnHappTab(
    modifier: Modifier,
    vpnProfiles: List<VpnProfile>,
    selectedVpnProfileId: String?,
    vpnStatus: VpnStatusSnapshot,
    onImportVpnOrSubscription: (String, (Result<String>) -> Unit) -> Unit,
    onSelectVpnProfile: (String) -> Unit,
    onRemoveVpnProfile: (String) -> Unit,
    onStartVpn: () -> Unit,
    onStopVpn: () -> Unit
) {
    val context = LocalContext.current
    var keyInput by rememberSaveable { mutableStateOf("") }
    var isImporting by remember { mutableStateOf(false) }
    var askedNotificationsThisSession by remember { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onStartVpn()
        } else {
            Toast.makeText(context, "Разрешение на VPN отклонено", Toast.LENGTH_SHORT).show()
        }
    }

    val launchPrepareAndConnect: () -> Unit = {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            vpnPermissionLauncher.launch(prepareIntent)
        } else {
            onStartVpn()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Продолжаем запуск VPN независимо от выбора уведомлений
        launchPrepareAndConnect()
    }

    val handleConnectToggle: () -> Unit = {
        when (vpnStatus.state) {
            VpnConnectionState.CONNECTED, VpnConnectionState.CONNECTING -> {
                onStopVpn()
            }
            VpnConnectionState.DISCONNECTED, VpnConnectionState.ERROR -> {
                if (vpnProfiles.isEmpty()) {
                    Toast.makeText(context, "Сначала добавьте ключ VPN или подписку", Toast.LENGTH_SHORT).show()
                } else if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !askedNotificationsThisSession &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    askedNotificationsThisSession = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    launchPrepareAndConnect()
                }
            }
        }
    }

    val activeProfile = remember(vpnProfiles, selectedVpnProfileId) {
        vpnProfiles.firstOrNull { it.id == selectedVpnProfileId } ?: vpnProfiles.firstOrNull()
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Happ-style Hero Connect Card
        item(key = "vpn_hero_card") {
            val isConnected = vpnStatus.state == VpnConnectionState.CONNECTED
            val isConnecting = vpnStatus.state == VpnConnectionState.CONNECTING
            val isError = vpnStatus.state == VpnConnectionState.ERROR

            val borderColor = when {
                isConnected -> AyuEmerald
                isError -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outlineVariant
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(if (isConnected) 1.5.dp else 1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isConnected -> AyuEmerald.copy(alpha = 0.16f)
                                    isConnecting -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                    isError -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .clickable(onClick = handleConnectToggle)
                            .testTag("vpn_power_button")
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PowerSettingsNew,
                                contentDescription = if (isConnected) "Отключить VPN" else "Подключить VPN",
                                tint = when {
                                    isConnected -> AyuEmerald
                                    isError -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Text(
                        text = vpnStatus.state.labelRu,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isConnected) AyuEmerald else MaterialTheme.colorScheme.onSurface
                    )

                    val detailLine = when {
                        isError && !vpnStatus.errorMessage.isNullOrBlank() -> vpnStatus.errorMessage
                        isConnected -> "Весь трафик (Telegram, браузер и приложения) идёт через ${vpnStatus.activeProfileName ?: activeProfile?.name.orEmpty()}"
                        activeProfile != null -> "Выбран: ${activeProfile.name} (${activeProfile.protocol.badge})"
                        else -> "Вставьте любой ключ из Happ / v2ray / Clash или подписку ниже"
                    }

                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = handleConnectToggle,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isConnected || isConnecting) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("vpn_connect_button")
                    ) {
                        Icon(
                            imageVector = if (isConnected || isConnecting) {
                                Icons.Outlined.PowerSettingsNew
                            } else {
                                Icons.Outlined.Public
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                isConnected -> "Отключить VPN"
                                isConnecting -> "Остановить подключение"
                                else -> "Включить VPN для всего телефона"
                            }
                        )
                    }
                }
            }
        }

        // Happ-style Key / Subscription Importer
        item(key = "vpn_import_card") {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.VpnKey,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Импорт ключа или подписки (как в Happ)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Ключ VPN или URL подписки") },
                        placeholder = {
                            Text("vless://, vmess://, trojan://, ss://, hy2://, tuic://, https://...")
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vpn_key_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                                if (clipText.isBlank()) {
                                    Toast.makeText(context, "Буфер обмена пуст", Toast.LENGTH_SHORT).show()
                                } else {
                                    keyInput = clipText
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("vpn_paste_button")
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Вставить", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        Button(
                            onClick = {
                                isImporting = true
                                onImportVpnOrSubscription(keyInput) { result ->
                                    isImporting = false
                                    result.onSuccess { msg ->
                                        keyInput = ""
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.message ?: "Ошибка импорта", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            enabled = keyInput.isNotBlank() && !isImporting,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("vpn_import_button")
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Добавить", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Text(
                        text = "Поддержка: VLESS (Reality/WS/gRPC), VMess, Trojan, Shadowsocks, Hysteria2, TUIC, SOCKS5, HTTP, sing-box JSON, tg://proxy и ссылки подписок.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (vpnProfiles.isEmpty()) {
            item(key = "vpn_empty_state") {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text("Нет добавленных VPN-ключей", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Вставьте ключ или ссылку подписки выше — после подключения через VPN заработает и Telegram, и браузер.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item(key = "vpn_servers_header") {
                Text(
                    text = "Серверы (${vpnProfiles.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            items(vpnProfiles, key = { it.id }) { profile ->
                val isSelected = profile.id == (selectedVpnProfileId ?: vpnProfiles.firstOrNull()?.id)
                val isRunningThis = vpnStatus.state == VpnConnectionState.CONNECTED &&
                    vpnStatus.activeProfileName == profile.name

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = if (isRunningThis) BorderStroke(1.dp, AyuEmerald) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectVpnProfile(profile.id) }
                        .testTag("vpn_profile_${profile.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelectVpnProfile(profile.id) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = profile.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = profile.protocol.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                if (profile.securityTag.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = profile.securityTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${profile.server}:${profile.port}",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { onRemoveVpnProfile(profile.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Удалить сервер")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramProxyTab(
    modifier: Modifier,
    proxies: List<ProxyItem>,
    anyProxyEnabled: Boolean,
    onEnableProxy: (Int) -> Unit,
    onDisableProxy: () -> Unit,
    onPingProxy: (Int) -> Unit,
    onRemoveProxy: (Int) -> Unit
) {
    Column(modifier = modifier) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Прокси только для Telegram", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Поддержка MTProto, SOCKS5 и HTTP (TDLib)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = anyProxyEnabled,
                    onCheckedChange = { enable ->
                        if (!enable) onDisableProxy()
                        else proxies.firstOrNull()?.let { onEnableProxy(it.id) }
                    },
                    modifier = Modifier.testTag("proxy_master_switch")
                )
            }
        }

        if (proxies.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text("Список прокси пуст", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Нажмите +, чтобы добавить MTProto, SOCKS5 или HTTP-сервер, либо вставьте ссылку tg://proxy во вкладке VPN.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(proxies, key = { it.id }) { proxy ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEnableProxy(proxy.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = proxy.isEnabled,
                                onClick = { onEnableProxy(proxy.id) }
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${proxy.server}:${proxy.port}",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                val statusText = when {
                                    proxy.isTesting -> "Проверка пинга..."
                                    proxy.errorText != null -> "Ошибка: ${proxy.errorText}"
                                    proxy.pingMs != null -> "${proxy.kind.label} • ${proxy.pingMs} мс"
                                    else -> proxy.kind.label
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (proxy.errorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (proxy.isTesting) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                IconButton(onClick = { onPingProxy(proxy.id) }) {
                                    Icon(Icons.Outlined.NetworkCheck, contentDescription = "Проверить пинг")
                                }
                            }
                            IconButton(onClick = { onRemoveProxy(proxy.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Удалить прокси")
                            }
                        }
                    }
                }
            }
        }
    }
}

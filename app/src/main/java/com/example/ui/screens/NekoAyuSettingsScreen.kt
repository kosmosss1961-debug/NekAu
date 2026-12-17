package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.preferences.NekoAyuSettings
import com.example.data.preferences.NekoThemePreset
import com.example.data.preferences.ThemeMode
import com.example.ui.theme.AccentPaletteOptions
import com.example.ui.theme.LocalNekoAyuColors

private val ReactionOptions = listOf("❤️", "👍", "🔥", "😂", "👏")
private val TranslationLangs = listOf("ru" to "Русский", "en" to "English", "uk" to "Українська", "de" to "Deutsch", "es" to "Español")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NekoAyuSettingsScreen(
    settings: NekoAyuSettings,
    onBack: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetDayPreset: (NekoThemePreset) -> Unit,
    onSetNightPreset: (NekoThemePreset) -> Unit,
    onSetCustomAccent: (Long?) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetBubbleRadius: (Int) -> Unit,
    onSetFontSize: (Int) -> Unit,
    onSetShowWallpaper: (Boolean) -> Unit,
    onSetPerformanceLite: (Boolean) -> Unit,
    onSetGhostMode: (Boolean) -> Unit,
    onUpdateBoolPref: (String, Boolean) -> Unit,
    onSetDoubleTapReaction: (String) -> Unit,
    onSetTranslateLang: (String) -> Unit
) {
    val extended = LocalNekoAyuColors.current
    val dayPresets = NekoThemePreset.entries.filter { !it.isDarkDefault }
    val nightPresets = NekoThemePreset.entries.filter { it.isDarkDefault }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                modifier = Modifier
                    .background(extended.headerContainer)
                    .statusBarsPadding(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = extended.headerContainer,
                    titleContentColor = extended.onHeaderContainer,
                    navigationIconContentColor = extended.onHeaderContainer
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Column {
                        Text("Настройки NekoAyu", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Дизайн Nekogram • Приватность AyuGram",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.onHeaderContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Nekogram Themes & Design
            item {
                SettingsSectionHeader(
                    icon = Icons.Outlined.Palette,
                    title = "Оформление и темы (Nekogram)"
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Режим темы", style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.name}")
                                ) {
                                    Text(mode.labelRu, maxLines = 1)
                                }
                            }
                        }

                        Text("Дневная тема", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(dayPresets) { preset ->
                                ThemePresetCard(
                                    preset = preset,
                                    selected = settings.dayPreset == preset,
                                    onClick = { onSetDayPreset(preset) }
                                )
                            }
                        }

                        Text("Ночная тема", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(nightPresets) { preset ->
                                ThemePresetCard(
                                    preset = preset,
                                    selected = settings.nightPreset == preset,
                                    onClick = { onSetNightPreset(preset) }
                                )
                            }
                        }

                        Text("Акцентный цвет", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = settings.customAccentHex == null,
                                onClick = { onSetCustomAccent(null) },
                                label = { Text("Из темы") }
                            )
                            AccentPaletteOptions.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable { onSetCustomAccent(hex) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                            .then(
                                                if (settings.customAccentHex == hex) {
                                                    Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                } else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (settings.customAccentHex == hex) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = "Выбранный акцент",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            SettingsToggleRow(
                                title = "Material You (обои системы)",
                                subtitle = "Динамическая палитра Android 12+",
                                checked = settings.useDynamicColor,
                                onCheckedChange = onSetDynamicColor
                            )
                        }

                        Column {
                            Text(
                                text = "Скругление пузырей: ${settings.bubbleRadiusDp} dp",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(
                                value = settings.bubbleRadiusDp.toFloat(),
                                onValueChange = { onSetBubbleRadius(it.toInt()) },
                                valueRange = 4f..24f
                            )
                        }

                        Column {
                            Text(
                                text = "Размер текста сообщений: ${settings.fontSizeSp} sp",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(
                                value = settings.fontSizeSp.toFloat(),
                                onValueChange = { onSetFontSize(it.toInt()) },
                                valueRange = 12f..22f
                            )
                        }

                        SettingsToggleRow(
                            title = "Обои в окне переписки",
                            subtitle = "Фирменный узор NekoAyu",
                            checked = settings.showChatWallpaper,
                            onCheckedChange = onSetShowWallpaper
                        )
                    }
                }
            }

            // Section 2: AyuGram Ghost Mode & Anti-Delete
            item {
                SettingsSectionHeader(
                    icon = Icons.Outlined.VisibilityOff,
                    title = "Приватность и архив (AyuGram)"
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsToggleRow(
                            title = "Режим призрака (Главный)",
                            subtitle = "Максимальная невидимость в Telegram",
                            checked = settings.ghostModeEnabled,
                            onCheckedChange = onSetGhostMode
                        )
                        SettingsToggleRow(
                            title = "Не отправлять отчёт о прочтении",
                            subtitle = "Сообщения остаются непрочитанными",
                            checked = settings.ghostDontSendRead,
                            onCheckedChange = { onUpdateBoolPref("ghost_read", it) }
                        )
                        SettingsToggleRow(
                            title = "Скрывать статус «печатает...»",
                            subtitle = "Не показывать набор текста или запись голоса",
                            checked = settings.ghostDontSendTyping,
                            onCheckedChange = { onUpdateBoolPref("ghost_typing", it) }
                        )
                        SettingsToggleRow(
                            title = "Анонимный просмотр Stories",
                            subtitle = "Не отправлять факт просмотра историй",
                            checked = settings.ghostDontViewStories,
                            onCheckedChange = { onUpdateBoolPref("ghost_stories", it) }
                        )
                        SettingsToggleRow(
                            title = "Всегда оффлайн",
                            subtitle = "Не передавать статус «в сети»",
                            checked = settings.ghostKeepOffline,
                            onCheckedChange = { onUpdateBoolPref("ghost_offline", it) }
                        )
                        SettingsToggleRow(
                            title = "Читать только при ответе",
                            subtitle = "Отмечать прочитанным после отправки сообщения",
                            checked = settings.ghostReadOnReply,
                            onCheckedChange = { onUpdateBoolPref("ghost_read_reply", it) }
                        )
                        SettingsToggleRow(
                            title = "Сохранять удалённые сообщения",
                            subtitle = "Локальный архив в защищённой базе Room",
                            checked = settings.saveDeletedMessages,
                            onCheckedChange = { onUpdateBoolPref("save_deleted", it) }
                        )
                        SettingsToggleRow(
                            title = "История редактирования",
                            subtitle = "Запоминать старые версии изменённых сообщений",
                            checked = settings.saveEditHistory,
                            onCheckedChange = { onUpdateBoolPref("save_edits", it) }
                        )
                        SettingsToggleRow(
                            title = "Скрыть номер телефона",
                            subtitle = "Режим стримера в боковом меню",
                            checked = settings.hidePhoneNumber,
                            onCheckedChange = { onUpdateBoolPref("hide_phone", it) }
                        )
                        SettingsToggleRow(
                            title = "Копировать из защищённых чатов",
                            subtitle = "Локальное снятие запрета копирования",
                            checked = settings.bypassForwardRestriction,
                            onCheckedChange = { onUpdateBoolPref("bypass_forward", it) }
                        )
                    }
                }
            }

            // Section 3: Telegram & Translator Tweaks
            item {
                SettingsSectionHeader(
                    icon = Icons.Outlined.Translate,
                    title = "Функции Telegram и переводчик"
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Реакция по двойному нажатию", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReactionOptions.forEach { emoji ->
                                FilterChip(
                                    selected = settings.doubleTapReaction == emoji,
                                    onClick = { onSetDoubleTapReaction(emoji) },
                                    label = { Text(emoji) }
                                )
                            }
                        }

                        Text("Язык встроенного переводчика", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TranslationLangs.forEach { (code, label) ->
                                FilterChip(
                                    selected = settings.translateTargetLang == code,
                                    onClick = { onSetTranslateLang(code) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        SettingsToggleRow(
                            title = "Вкладки папок в списке чатов",
                            subtitle = "Панель Nekogram сверху над диалогами",
                            checked = settings.showFolderTabs,
                            onCheckedChange = { onUpdateBoolPref("show_folders", it) }
                        )
                        SettingsToggleRow(
                            title = "Панель Stories",
                            subtitle = "Лента активных историй сверху",
                            checked = settings.showStoriesBar,
                            onCheckedChange = { onUpdateBoolPref("show_stories", it) }
                        )
                    }
                }
            }

            // Section 4: Performance Optimization for older devices
            item {
                SettingsSectionHeader(
                    icon = Icons.Outlined.Speed,
                    title = "Оптимизация производительности"
                )
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SettingsToggleRow(
                            title = "Облегчённый режим (для старых телефонов)",
                            subtitle = "Отключает лишние эффекты для экономии ОЗУ и батареи",
                            checked = settings.performanceLiteMode,
                            onCheckedChange = onSetPerformanceLite
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ThemePresetCard(
    preset: NekoThemePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(preset.backgroundHex),
        modifier = Modifier
            .width(124.dp)
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                else Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            )
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(preset.primaryHex))
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(preset.outgoingBubbleHex))
                )
            }
            Text(
                text = preset.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = if (preset.isDarkDefault) Color.White else Color(0xFF141C24),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

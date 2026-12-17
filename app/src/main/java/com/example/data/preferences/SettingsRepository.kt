package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nekoAyuDataStore: DataStore<Preferences> by preferencesDataStore(name = "nekoayu_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAY_PRESET = stringPreferencesKey("day_preset")
        val NIGHT_PRESET = stringPreferencesKey("night_preset")
        val CUSTOM_ACCENT = longPreferencesKey("custom_accent")
        val HAS_CUSTOM_ACCENT = booleanPreferencesKey("has_custom_accent")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val BUBBLE_RADIUS = intPreferencesKey("bubble_radius")
        val FONT_SIZE = intPreferencesKey("font_size")
        val SHOW_CHAT_WALLPAPER = booleanPreferencesKey("show_chat_wallpaper")
        val PERFORMANCE_LITE_MODE = booleanPreferencesKey("performance_lite_mode")

        val GHOST_ENABLED = booleanPreferencesKey("ghost_enabled")
        val GHOST_DONT_SEND_READ = booleanPreferencesKey("ghost_dont_send_read")
        val GHOST_DONT_SEND_TYPING = booleanPreferencesKey("ghost_dont_send_typing")
        val GHOST_DONT_VIEW_STORIES = booleanPreferencesKey("ghost_dont_view_stories")
        val GHOST_KEEP_OFFLINE = booleanPreferencesKey("ghost_keep_offline")
        val GHOST_READ_ON_REPLY = booleanPreferencesKey("ghost_read_on_reply")
        val SAVE_DELETED = booleanPreferencesKey("save_deleted")
        val SAVE_EDIT_HISTORY = booleanPreferencesKey("save_edit_history")
        val HIDE_PHONE = booleanPreferencesKey("hide_phone")
        val BYPASS_FORWARD = booleanPreferencesKey("bypass_forward")

        val DOUBLE_TAP_REACTION = stringPreferencesKey("double_tap_reaction")
        val TRANSLATE_LANG = stringPreferencesKey("translate_lang")
        val AUTO_TRANSLATE = booleanPreferencesKey("auto_translate")
        val CONFIRM_SEND_MEDIA = booleanPreferencesKey("confirm_send_media")
        val SHOW_FOLDER_TABS = booleanPreferencesKey("show_folder_tabs")
        val SHOW_STORIES_BAR = booleanPreferencesKey("show_stories_bar")
    }

    val settings: Flow<NekoAyuSettings> = context.nekoAyuDataStore.data.map { prefs ->
        val themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.NIGHT
        val dayPreset = prefs[Keys.DAY_PRESET]?.let { runCatching { NekoThemePreset.valueOf(it) }.getOrNull() }
            ?: NekoThemePreset.NEKO_CLASSIC_DAY
        val nightPreset = prefs[Keys.NIGHT_PRESET]?.let { runCatching { NekoThemePreset.valueOf(it) }.getOrNull() }
            ?: NekoThemePreset.NEKO_NIGHT_BLUE
        val hasCustomAccent = prefs[Keys.HAS_CUSTOM_ACCENT] ?: false
        val customAccent = if (hasCustomAccent) prefs[Keys.CUSTOM_ACCENT] else null

        NekoAyuSettings(
            themeMode = themeMode,
            dayPreset = dayPreset,
            nightPreset = nightPreset,
            customAccentHex = customAccent,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            bubbleRadiusDp = prefs[Keys.BUBBLE_RADIUS] ?: 16,
            fontSizeSp = prefs[Keys.FONT_SIZE] ?: 15,
            showChatWallpaper = prefs[Keys.SHOW_CHAT_WALLPAPER] ?: true,
            performanceLiteMode = prefs[Keys.PERFORMANCE_LITE_MODE] ?: false,
            ghostModeEnabled = prefs[Keys.GHOST_ENABLED] ?: true,
            ghostDontSendRead = prefs[Keys.GHOST_DONT_SEND_READ] ?: true,
            ghostDontSendTyping = prefs[Keys.GHOST_DONT_SEND_TYPING] ?: true,
            ghostDontViewStories = prefs[Keys.GHOST_DONT_VIEW_STORIES] ?: true,
            ghostKeepOffline = prefs[Keys.GHOST_KEEP_OFFLINE] ?: true,
            ghostReadOnReply = prefs[Keys.GHOST_READ_ON_REPLY] ?: true,
            saveDeletedMessages = prefs[Keys.SAVE_DELETED] ?: true,
            saveEditHistory = prefs[Keys.SAVE_EDIT_HISTORY] ?: true,
            hidePhoneNumber = prefs[Keys.HIDE_PHONE] ?: false,
            bypassForwardRestriction = prefs[Keys.BYPASS_FORWARD] ?: true,
            doubleTapReaction = prefs[Keys.DOUBLE_TAP_REACTION] ?: "❤️",
            translateTargetLang = prefs[Keys.TRANSLATE_LANG] ?: "ru",
            autoTranslateChats = prefs[Keys.AUTO_TRANSLATE] ?: false,
            confirmSendMedia = prefs[Keys.CONFIRM_SEND_MEDIA] ?: false,
            showFolderTabs = prefs[Keys.SHOW_FOLDER_TABS] ?: true,
            showStoriesBar = prefs[Keys.SHOW_STORIES_BAR] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.nekoAyuDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDayPreset(preset: NekoThemePreset) {
        context.nekoAyuDataStore.edit { it[Keys.DAY_PRESET] = preset.name }
    }

    suspend fun setNightPreset(preset: NekoThemePreset) {
        context.nekoAyuDataStore.edit { it[Keys.NIGHT_PRESET] = preset.name }
    }

    suspend fun setCustomAccent(hex: Long?) {
        context.nekoAyuDataStore.edit {
            if (hex == null) {
                it[Keys.HAS_CUSTOM_ACCENT] = false
            } else {
                it[Keys.HAS_CUSTOM_ACCENT] = true
                it[Keys.CUSTOM_ACCENT] = hex
            }
        }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.nekoAyuDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setBubbleRadiusDp(radius: Int) {
        context.nekoAyuDataStore.edit { it[Keys.BUBBLE_RADIUS] = radius.coerceIn(4, 24) }
    }

    suspend fun setFontSizeSp(size: Int) {
        context.nekoAyuDataStore.edit { it[Keys.FONT_SIZE] = size.coerceIn(12, 22) }
    }

    suspend fun setShowChatWallpaper(show: Boolean) {
        context.nekoAyuDataStore.edit { it[Keys.SHOW_CHAT_WALLPAPER] = show }
    }

    suspend fun setPerformanceLiteMode(enabled: Boolean) {
        context.nekoAyuDataStore.edit { it[Keys.PERFORMANCE_LITE_MODE] = enabled }
    }

    suspend fun setGhostModeEnabled(enabled: Boolean) {
        context.nekoAyuDataStore.edit { it[Keys.GHOST_ENABLED] = enabled }
    }

    suspend fun updateBooleanSetting(keyName: String, value: Boolean) {
        context.nekoAyuDataStore.edit { prefs ->
            when (keyName) {
                "ghost_read" -> prefs[Keys.GHOST_DONT_SEND_READ] = value
                "ghost_typing" -> prefs[Keys.GHOST_DONT_SEND_TYPING] = value
                "ghost_stories" -> prefs[Keys.GHOST_DONT_VIEW_STORIES] = value
                "ghost_offline" -> prefs[Keys.GHOST_KEEP_OFFLINE] = value
                "ghost_read_reply" -> prefs[Keys.GHOST_READ_ON_REPLY] = value
                "save_deleted" -> prefs[Keys.SAVE_DELETED] = value
                "save_edits" -> prefs[Keys.SAVE_EDIT_HISTORY] = value
                "hide_phone" -> prefs[Keys.HIDE_PHONE] = value
                "bypass_forward" -> prefs[Keys.BYPASS_FORWARD] = value
                "auto_translate" -> prefs[Keys.AUTO_TRANSLATE] = value
                "confirm_media" -> prefs[Keys.CONFIRM_SEND_MEDIA] = value
                "show_folders" -> prefs[Keys.SHOW_FOLDER_TABS] = value
                "show_stories" -> prefs[Keys.SHOW_STORIES_BAR] = value
            }
        }
    }

    suspend fun setDoubleTapReaction(emoji: String) {
        context.nekoAyuDataStore.edit { it[Keys.DOUBLE_TAP_REACTION] = emoji }
    }

    suspend fun setTranslateTargetLang(langCode: String) {
        context.nekoAyuDataStore.edit { it[Keys.TRANSLATE_LANG] = langCode }
    }
}

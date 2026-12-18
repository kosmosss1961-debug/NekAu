package com.example.ui.views

import android.content.res.Resources
import android.graphics.Color
import android.os.Build
import com.example.data.preferences.NekoAyuSettings
import com.example.data.preferences.ThemeMode

data class NativePalette(
    val background: Int,
    val surface: Int,
    val primary: Int,
    val text: Int,
    val muted: Int,
    val incoming: Int,
    val outgoing: Int,
    val divider: Int
)

/** Small platform-only theme adapter used by the API-19 UI. */
object NativeTheme {
    fun palette(settings: NekoAyuSettings): NativePalette {
        val dark = settings.themeMode == ThemeMode.NIGHT
        val preset = if (dark) settings.nightPreset else settings.dayPreset
        val useSystemAccent = settings.useDynamicColor && Build.VERSION.SDK_INT >= 31
        val primary = when {
            useSystemAccent -> Resources.getSystem().getColor(android.R.color.system_accent1_600)
            settings.customAccentHex != null -> color(settings.customAccentHex)
            else -> color(preset.primaryHex)
        }
        return NativePalette(
            background = color(preset.backgroundHex),
            surface = color(preset.surfaceHex),
            primary = primary,
            text = if (dark) 0xFFF2F5F7.toInt() else 0xFF17212B.toInt(),
            muted = if (dark) 0xFF9AA7B2.toInt() else 0xFF687684.toInt(),
            incoming = color(preset.incomingBubbleHex),
            outgoing = color(preset.outgoingBubbleHex),
            divider = if (dark) 0xFF303B46.toInt() else 0xFFDDE3E8.toInt()
        )
    }

    fun color(hex: Long): Int {
        return Color.argb(
            ((hex ushr 24) and 0xff).toInt(),
            ((hex ushr 16) and 0xff).toInt(),
            ((hex ushr 8) and 0xff).toInt(),
            (hex and 0xff).toInt()
        )
    }
}

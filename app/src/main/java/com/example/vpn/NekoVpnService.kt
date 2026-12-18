package com.example.vpn

import android.content.Context
import android.os.Build

/**
 * Compatibility entry point for the original VPN screen.
 *
 * The current libbox/sing-box Android artifacts require a newer Android
 * runtime than API 19. Do not silently claim that a tunnel was started on
 * Android 4.4; report the limitation to the user instead.
 */
class NekoVpnService {
    companion object {
        private const val UNSUPPORTED =
            "Системный VPN требует Android 5.0 (API 21) или новее. На Android 4.4 используйте прокси Telegram."

        fun startVpn(context: Context, profile: VpnProfile) {
            VpnProfileRepository.updateStatus(
                VpnStatusSnapshot(
                    state = VpnConnectionState.ERROR,
                    activeProfileName = profile.name,
                    errorMessage = if (Build.VERSION.SDK_INT < 21) UNSUPPORTED else "VPN-движок недоступен в API-19 сборке"
                )
            )
        }

        fun stopVpn(context: Context) {
            VpnProfileRepository.updateStatus(VpnStatusSnapshot(state = VpnConnectionState.DISCONNECTED))
        }
    }
}

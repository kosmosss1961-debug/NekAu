package com.example.vpn

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class VpnProtocol(val badge: String) {
    VLESS("VLESS"),
    VMESS("VMess"),
    TROJAN("Trojan"),
    SHADOWSOCKS("SS"),
    HYSTERIA2("HY2"),
    TUIC("TUIC"),
    SOCKS5("SOCKS5"),
    HTTP("HTTP"),
    CUSTOM_JSON("JSON")
}

@Immutable
@Serializable
data class VpnProfile(
    val id: String,
    val name: String,
    val protocol: VpnProtocol,
    val server: String,
    val port: Int,
    val rawUri: String,
    val singBoxOutboundJson: String,
    val securityTag: String = ""
)

enum class VpnConnectionState(val labelRu: String) {
    DISCONNECTED("Отключён"),
    CONNECTING("Подключение..."),
    CONNECTED("VPN активен (Весь телефон)"),
    ERROR("Ошибка VPN")
}

@Immutable
data class VpnStatusSnapshot(
    val state: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val activeProfileName: String? = null,
    val errorMessage: String? = null,
    val connectedAtMillis: Long = 0L
)

package com.example.vpn

import android.net.Uri
import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.URLDecoder
import java.util.UUID

object VpnConfigParser {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    data class ParsedImportResult(
        val vpnProfiles: List<VpnProfile> = emptyList(),
        val tgProxies: List<TgProxySpec> = emptyList()
    )

    data class TgProxySpec(
        val server: String,
        val port: Int,
        val secret: String = "",
        val isSocks: Boolean = false,
        val username: String = "",
        val password: String = ""
    )

    fun parseBatch(rawInput: String): ParsedImportResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedImportResult()

        // Check if raw sing-box JSON config
        if (trimmed.startsWith("{")) {
            val jsonProfiles = parseRawSingBoxJsonList(trimmed)
            if (jsonProfiles.isNotEmpty()) {
                return ParsedImportResult(vpnProfiles = jsonProfiles)
            }
        }

        val lines = expandBase64IfNeeded(trimmed)
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val vpns = mutableListOf<VpnProfile>()
        val tgProxies = mutableListOf<TgProxySpec>()

        for (line in lines) {
            when {
                line.startsWith("vless://", ignoreCase = true) -> parseVless(line)?.let(vpns::add)
                line.startsWith("vmess://", ignoreCase = true) -> parseVmess(line)?.let(vpns::add)
                line.startsWith("trojan://", ignoreCase = true) -> parseTrojan(line)?.let(vpns::add)
                line.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(line)?.let(vpns::add)
                line.startsWith("hysteria2://", ignoreCase = true) ||
                    line.startsWith("hy2://", ignoreCase = true) -> parseHysteria2(line)?.let(vpns::add)
                line.startsWith("tuic://", ignoreCase = true) -> parseTuic(line)?.let(vpns::add)
                line.startsWith("socks://", ignoreCase = true) ||
                    line.startsWith("socks5://", ignoreCase = true) -> parseSocksOrHttp(line, VpnProtocol.SOCKS5)?.let(vpns::add)
                line.startsWith("http://", ignoreCase = true) && line.contains("@") ->
                    parseSocksOrHttp(line, VpnProtocol.HTTP)?.let(vpns::add)
                line.startsWith("tg://proxy", ignoreCase = true) ||
                    line.startsWith("https://t.me/proxy", ignoreCase = true) ||
                    line.startsWith("tg://socks", ignoreCase = true) ||
                    line.startsWith("https://t.me/socks", ignoreCase = true) ->
                    parseTelegramProxy(line)?.let(tgProxies::add)
            }
        }
        return ParsedImportResult(vpnProfiles = vpns, tgProxies = tgProxies)
    }

    fun isSubscriptionUrl(input: String): Boolean {
        val t = input.trim()
        return (t.startsWith("https://", ignoreCase = true) || t.startsWith("http://", ignoreCase = true)) &&
            !t.startsWith("https://t.me/proxy", ignoreCase = true) &&
            !t.startsWith("https://t.me/socks", ignoreCase = true) &&
            !t.contains("@") &&
            !t.contains("\n")
    }

    private fun expandBase64IfNeeded(text: String): String {
        val knownPrefixes = listOf("vless://", "vmess://", "trojan://", "ss://", "hysteria2://", "hy2://", "tuic://", "socks://", "socks5://", "tg://", "https://t.me/")
        if (knownPrefixes.any { text.contains(it, ignoreCase = true) }) {
            return text
        }
        val decoded = decodeBase64Flexible(text)
        return if (decoded != null && knownPrefixes.any { decoded.contains(it, ignoreCase = true) }) {
            decoded
        } else {
            text
        }
    }

    private fun parseVless(raw: String): VpnProfile? {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val uuid = uri.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: 443
        val name = decodeFragment(uri.fragment).ifBlank { "$host:$port" }

        val security = uri.getQueryParameter("security")?.lowercase().orEmpty()
        val sni = uri.getQueryParameter("sni") ?: uri.getQueryParameter("host") ?: host
        val fp = uri.getQueryParameter("fp").orEmpty().ifBlank { "chrome" }
        val pbk = uri.getQueryParameter("pbk").orEmpty()
        val sid = uri.getQueryParameter("sid").orEmpty()
        val flow = uri.getQueryParameter("flow").orEmpty()
        val type = uri.getQueryParameter("type")?.lowercase().orEmpty().ifBlank { "tcp" }
        val path = uri.getQueryParameter("path").orEmpty().ifBlank { "/" }
        val wsHost = uri.getQueryParameter("host").orEmpty().ifBlank { sni }
        val serviceName = uri.getQueryParameter("serviceName").orEmpty()
        val insecure = uri.getQueryParameter("allowInsecure") == "1"

        val outbound = buildJsonObject {
            put("type", "vless")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            if (flow.isNotBlank()) put("flow", flow)
            if (security == "tls" || security == "reality") {
                put("tls", buildTlsJson(sni, insecure, fp, pbk, sid, isReality = security == "reality"))
            }
            buildTransportJson(type, path, wsHost, serviceName)?.let { put("transport", it) }
        }

        val tag = when (security) {
            "reality" -> "Reality"
            "tls" -> "TLS"
            else -> type.uppercase()
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = VpnProtocol.VLESS,
            server = host,
            port = port,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = tag
        )
    }

    private fun parseVmess(raw: String): VpnProfile? {
        val payload = raw.substringAfter("://").trim()
        val decoded = decodeBase64Flexible(payload) ?: return null
        val obj = runCatching { json.parseToJsonElement(decoded).jsonObject }.getOrNull() ?: return null
        val host = obj["add"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return null
        val port = obj["port"]?.jsonPrimitive?.content?.toIntOrNull() ?: return null
        val uuid = obj["id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return null
        val alterId = obj["aid"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
        val security = obj["scy"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "auto"
        val net = obj["net"]?.jsonPrimitive?.content?.lowercase().orEmpty().ifBlank { "tcp" }
        val tls = obj["tls"]?.jsonPrimitive?.content?.lowercase().orEmpty()
        val sni = obj["sni"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: obj["host"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: host
        val path = obj["path"]?.jsonPrimitive?.content.orEmpty().ifBlank { "/" }
        val wsHost = obj["host"]?.jsonPrimitive?.content.orEmpty().ifBlank { sni }
        val name = obj["ps"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "$host:$port"

        val outbound = buildJsonObject {
            put("type", "vmess")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            put("security", security)
            put("alter_id", alterId)
            if (tls == "tls") {
                put("tls", buildTlsJson(sni, insecure = false, fp = "chrome", pbk = "", sid = "", isReality = false))
            }
            buildTransportJson(net, path, wsHost, "")?.let { put("transport", it) }
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = VpnProtocol.VMESS,
            server = host,
            port = port,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = if (tls == "tls") "TLS" else net.uppercase()
        )
    }

    private fun parseTrojan(raw: String): VpnProfile? {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val password = uri.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: 443
        val name = decodeFragment(uri.fragment).ifBlank { "$host:$port" }
        val sni = uri.getQueryParameter("sni") ?: uri.getQueryParameter("host") ?: host
        val type = uri.getQueryParameter("type")?.lowercase().orEmpty().ifBlank { "tcp" }
        val path = uri.getQueryParameter("path").orEmpty().ifBlank { "/" }
        val wsHost = uri.getQueryParameter("host").orEmpty().ifBlank { sni }
        val serviceName = uri.getQueryParameter("serviceName").orEmpty()
        val insecure = uri.getQueryParameter("allowInsecure") == "1"

        val outbound = buildJsonObject {
            put("type", "trojan")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("password", password)
            put("tls", buildTlsJson(sni, insecure, fp = "chrome", pbk = "", sid = "", isReality = false))
            buildTransportJson(type, path, wsHost, serviceName)?.let { put("transport", it) }
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = VpnProtocol.TROJAN,
            server = host,
            port = port,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = "TLS"
        )
    }

    private fun parseShadowsocks(raw: String): VpnProfile? {
        val withoutScheme = raw.substringAfter("://")
        val fragment = withoutScheme.substringAfter("#", "")
        val main = withoutScheme.substringBefore("#").substringBefore("?")
        val name = decodeFragment(fragment).ifBlank { "Shadowsocks" }

        val (method, password, host, port) = if (main.contains("@")) {
            val userPart = main.substringBefore("@")
            val hostPort = main.substringAfter("@")
            val decodedUser = decodeBase64Flexible(userPart) ?: userPart
            val method = decodedUser.substringBefore(":")
            val pass = decodedUser.substringAfter(":", "")
            val host = hostPort.substringBeforeLast(":")
            val port = hostPort.substringAfterLast(":").toIntOrNull() ?: return null
            listOf(method, pass, host, port.toString())
        } else {
            val decoded = decodeBase64Flexible(main) ?: return null
            val userPart = decoded.substringBefore("@")
            val hostPort = decoded.substringAfter("@")
            val method = userPart.substringBefore(":")
            val pass = userPart.substringAfter(":", "")
            val host = hostPort.substringBeforeLast(":")
            val port = hostPort.substringAfterLast(":").toIntOrNull() ?: return null
            listOf(method, pass, host, port.toString())
        }
        val portNum = port.toIntOrNull() ?: return null
        if (host.isBlank() || method.isBlank()) return null

        val outbound = buildJsonObject {
            put("type", "shadowsocks")
            put("tag", "proxy")
            put("server", host)
            put("server_port", portNum)
            put("method", method)
            put("password", password)
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = if (name == "Shadowsocks") "$host:$portNum" else name,
            protocol = VpnProtocol.SHADOWSOCKS,
            server = host,
            port = portNum,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = method
        )
    }

    private fun parseHysteria2(raw: String): VpnProfile? {
        val normalized = if (raw.startsWith("hy2://", ignoreCase = true)) {
            "hysteria2://" + raw.substringAfter("://")
        } else raw
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return null
        val password = uri.userInfo?.takeIf { it.isNotBlank() } ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: 443
        val name = decodeFragment(uri.fragment).ifBlank { "$host:$port" }
        val sni = uri.getQueryParameter("sni") ?: host
        val insecure = uri.getQueryParameter("insecure") == "1" || uri.getQueryParameter("allowInsecure") == "1"
        val obfsType = uri.getQueryParameter("obfs").orEmpty()
        val obfsPass = uri.getQueryParameter("obfs-password").orEmpty()

        val outbound = buildJsonObject {
            put("type", "hysteria2")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("password", password)
            if (obfsType.isNotBlank() && obfsPass.isNotBlank()) {
                put("obfs", buildJsonObject {
                    put("type", obfsType)
                    put("password", obfsPass)
                })
            }
            put("tls", buildJsonObject {
                put("enabled", true)
                put("server_name", sni)
                put("insecure", insecure)
            })
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = VpnProtocol.HYSTERIA2,
            server = host,
            port = port,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = "QUIC"
        )
    }

    private fun parseTuic(raw: String): VpnProfile? {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val userInfo = uri.userInfo ?: return null
        val uuid = userInfo.substringBefore(":")
        val password = userInfo.substringAfter(":", "")
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: 443
        val name = decodeFragment(uri.fragment).ifBlank { "$host:$port" }
        val sni = uri.getQueryParameter("sni") ?: host
        val cc = uri.getQueryParameter("congestion_control").orEmpty().ifBlank { "bbr" }

        val outbound = buildJsonObject {
            put("type", "tuic")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            put("uuid", uuid)
            put("password", password)
            put("congestion_control", cc)
            put("tls", buildJsonObject {
                put("enabled", true)
                put("server_name", sni)
                put("insecure", uri.getQueryParameter("allow_insecure") == "1")
            })
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = VpnProtocol.TUIC,
            server = host,
            port = port,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = "QUIC"
        )
    }

    private fun parseSocksOrHttp(raw: String, protocol: VpnProtocol): VpnProfile? {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port.takeIf { it in 1..65535 } ?: return null
        val userInfo = uri.userInfo.orEmpty()
        val user = userInfo.substringBefore(":")
        val pass = userInfo.substringAfter(":", "")
        val name = decodeFragment(uri.fragment).ifBlank { "$host:$port" }

        val outbound = buildJsonObject {
            put("type", if (protocol == VpnProtocol.SOCKS5) "socks" else "http")
            put("tag", "proxy")
            put("server", host)
            put("server_port", port)
            if (user.isNotBlank()) put("username", user)
            if (pass.isNotBlank()) put("password", pass)
        }
        return VpnProfile(
            id = UUID.randomUUID().toString(),
            name = name,
            protocol = protocol,
            server = host,
            port = port,
            rawUri = raw,
            singBoxOutboundJson = outbound.toString(),
            securityTag = protocol.badge
        )
    }

    private fun parseTelegramProxy(raw: String): TgProxySpec? {
        val uri = runCatching { Uri.parse(raw) }.getOrNull() ?: return null
        val server = uri.getQueryParameter("server")?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.getQueryParameter("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        val isSocks = raw.contains("/socks", ignoreCase = true) || raw.startsWith("tg://socks", ignoreCase = true)
        return if (isSocks) {
            TgProxySpec(
                server = server,
                port = port,
                isSocks = true,
                username = uri.getQueryParameter("user").orEmpty(),
                password = uri.getQueryParameter("pass").orEmpty()
            )
        } else {
            TgProxySpec(
                server = server,
                port = port,
                secret = uri.getQueryParameter("secret").orEmpty(),
                isSocks = false
            )
        }
    }

    private fun parseRawSingBoxJsonList(rawJson: String): List<VpnProfile> {
        val root = runCatching { json.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return emptyList()
        val outbounds = root["outbounds"] as? JsonArray ?: return emptyList()
        val ignoredTypes = setOf("direct", "block", "dns", "selector", "urltest")
        return outbounds.mapNotNull { elem ->
            val obj = runCatching { elem.jsonObject }.getOrNull() ?: return@mapNotNull null
            val type = obj["type"]?.jsonPrimitive?.content ?: return@mapNotNull null
            if (type in ignoredTypes) return@mapNotNull null
            val server = obj["server"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val port = obj["server_port"]?.jsonPrimitive?.content?.toIntOrNull() ?: 443
            val originalTag = obj["tag"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "$server:$port"
            val updatedProxy = JsonObject(obj + ("tag" to JsonPrimitive("proxy")))
            VpnProfile(
                id = UUID.randomUUID().toString(),
                name = originalTag,
                protocol = VpnProtocol.CUSTOM_JSON,
                server = server,
                port = port,
                rawUri = updatedProxy.toString(),
                singBoxOutboundJson = updatedProxy.toString(),
                securityTag = type.uppercase()
            )
        }
    }

    fun buildFullSingBoxConfig(profile: VpnProfile): String {
        val proxyOutbound = json.parseToJsonElement(profile.singBoxOutboundJson).jsonObject

        val fullConfig = buildJsonObject {
            put("log", buildJsonObject {
                put("level", "warn")
                put("timestamp", true)
            })
            put("dns", buildJsonObject {
                put("servers", buildJsonArray {
                    add(buildJsonObject {
                        put("tag", "dns-remote")
                        put("address", "1.1.1.1")
                        put("detour", "proxy")
                    })
                    add(buildJsonObject {
                        put("tag", "dns-direct")
                        put("address", "8.8.8.8")
                        put("detour", "direct")
                    })
                })
                put("rules", buildJsonArray {
                    add(buildJsonObject {
                        put("outbound", "any")
                        put("server", "dns-direct")
                    })
                })
                put("final", "dns-remote")
            })
            put("inbounds", buildJsonArray {
                add(buildJsonObject {
                    put("type", "tun")
                    put("tag", "tun-in")
                    put("interface_name", "tun0")
                    put("inet4_address", "172.19.0.1/30")
                    put("mtu", 9000)
                    put("auto_route", true)
                    put("strict_route", false)
                    put("stack", "gvisor")
                    put("sniff", true)
                })
                add(buildJsonObject {
                    put("type", "mixed")
                    put("tag", "mixed-in")
                    put("listen", "127.0.0.1")
                    put("listen_port", 10808)
                    put("sniff", true)
                })
            })
            put("outbounds", buildJsonArray {
                add(proxyOutbound)
                add(buildJsonObject {
                    put("type", "direct")
                    put("tag", "direct")
                })
                add(buildJsonObject {
                    put("type", "block")
                    put("tag", "block")
                })
                add(buildJsonObject {
                    put("type", "dns")
                    put("tag", "dns-out")
                })
            })
            put("route", buildJsonObject {
                put("auto_detect_interface", true)
                put("rules", buildJsonArray {
                    add(buildJsonObject {
                        put("protocol", "dns")
                        put("outbound", "dns-out")
                    })
                    add(buildJsonObject {
                        put("ip_is_private", true)
                        put("outbound", "direct")
                    })
                })
                put("final", "proxy")
            })
        }
        return fullConfig.toString()
    }

    private fun buildTlsJson(
        sni: String,
        insecure: Boolean,
        fp: String,
        pbk: String,
        sid: String,
        isReality: Boolean
    ): JsonObject = buildJsonObject {
        put("enabled", true)
        if (sni.isNotBlank()) put("server_name", sni)
        put("insecure", insecure)
        put("utls", buildJsonObject {
            put("enabled", true)
            put("fingerprint", fp)
        })
        if (isReality && pbk.isNotBlank()) {
            put("reality", buildJsonObject {
                put("enabled", true)
                put("public_key", pbk)
                if (sid.isNotBlank()) put("short_id", sid)
            })
        }
    }

    private fun buildTransportJson(
        type: String,
        path: String,
        host: String,
        serviceName: String
    ): JsonObject? {
        return when (type) {
            "ws" -> buildJsonObject {
                put("type", "ws")
                put("path", path)
                if (host.isNotBlank()) {
                    put("headers", buildJsonObject { put("Host", host) })
                }
            }
            "grpc" -> buildJsonObject {
                put("type", "grpc")
                if (serviceName.isNotBlank()) put("service_name", serviceName)
            }
            "httpupgrade" -> buildJsonObject {
                put("type", "httpupgrade")
                put("path", path)
                if (host.isNotBlank()) put("host", host)
            }
            "http", "h2" -> buildJsonObject {
                put("type", "http")
                put("path", path)
                if (host.isNotBlank()) {
                    put("host", buildJsonArray { add(JsonPrimitive(host)) })
                }
            }
            else -> null
        }
    }

    private fun decodeFragment(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }

    private fun decodeBase64Flexible(input: String): String? {
        val cleaned = input.trim().replace("\n", "").replace("\r", "")
        if (cleaned.isEmpty()) return null
        val flagsList = listOf(
            Base64.DEFAULT,
            Base64.URL_SAFE or Base64.NO_WRAP,
            Base64.NO_WRAP
        )
        for (flags in flagsList) {
            val decoded = runCatching {
                String(Base64.decode(cleaned, flags), Charsets.UTF_8)
            }.getOrNull()
            if (decoded != null && decoded.any { !it.isISOControl() || it == '\n' || it == '\r' }) {
                return decoded
            }
        }
        return null
    }
}

package com.example

import com.example.vpn.VpnConfigParser
import com.example.vpn.VpnProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [19])
class VpnConfigParserTest {
    @Test
    fun `telegram proxy links are parsed instead of downloaded`() {
        val mtproto = VpnConfigParser.parseBatch(
            "https://t.me/proxy?server=example.org&port=443&secret=0123456789abcdef"
        )
        assertEquals(1, mtproto.tgProxies.size)
        assertEquals("example.org", mtproto.tgProxies.single().server)
        assertEquals(443, mtproto.tgProxies.single().port)
        assertFalse(mtproto.tgProxies.single().isSocks)

        val socks = VpnConfigParser.parseBatch(
            "tg://socks?server=example.org&port=1080&user=demo&pass=secret"
        )
        assertEquals(1, socks.tgProxies.size)
        assertTrue(socks.tgProxies.single().isSocks)
        assertEquals("demo", socks.tgProxies.single().username)
    }

    @Test
    fun `subscription detection excludes both telegram proxy schemes`() {
        assertFalse(VpnConfigParser.isSubscriptionUrl("https://t.me/proxy?server=example.org&port=443"))
        assertFalse(VpnConfigParser.isSubscriptionUrl("https://t.me/socks?server=example.org&port=1080"))
        assertTrue(VpnConfigParser.isSubscriptionUrl("https://example.org/subscription"))
    }

    @Test
    fun `sing box outbound json is imported`() {
        val result = VpnConfigParser.parseBatch(
            """{"outbounds":[{"type":"socks","tag":"demo","server":"example.org","server_port":1080,"username":"user","password":"pass"}]}"""
        )
        assertEquals(1, result.vpnProfiles.size)
        val profile = result.vpnProfiles.single()
        assertEquals(VpnProtocol.CUSTOM_JSON, profile.protocol)
        assertEquals("example.org", profile.server)
        assertTrue(profile.singBoxOutboundJson.contains("\"tag\":\"proxy\""))
    }

    @Test
    fun `empty input produces no profiles`() {
        val result = VpnConfigParser.parseBatch("  ")
        assertTrue(result.vpnProfiles.isEmpty())
        assertTrue(result.tgProxies.isEmpty())
    }
}

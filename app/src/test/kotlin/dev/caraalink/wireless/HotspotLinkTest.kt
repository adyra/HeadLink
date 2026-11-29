package dev.caraalink.wireless

import dev.caraalink.link.SocketTransport
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Inet4Address
import java.net.InetAddress

class HotspotLinkTest {
    private fun ip(s: String) = InetAddress.getByName(s) as Inet4Address

    @After fun reset() { SocketTransport.extraInterfaces = emptySet() }

    @Test fun hotspotNames() {
        listOf("ap0", "swlan0", "softap0", "wlan1", "wlan2").forEach { assertTrue(it, HotspotLink.isHotspotName(it)) }
        listOf("wlan0", "p2p-wlan0-0", "rmnet0", "lo", "ccmni1").forEach { assertFalse(it, HotspotLink.isHotspotName(it)) }
    }

    @Test fun slash24SweepSkipsOwnAddressNetworkAndBroadcast() {
        val hosts = HotspotLink.subnetHosts(ip("192.168.43.1"), 24)
        assertEquals(253, hosts.size)
        assertFalse("192.168.43.1" in hosts)
        assertFalse("192.168.43.0" in hosts)
        assertFalse("192.168.43.255" in hosts)
        assertTrue("192.168.43.2" in hosts && "192.168.43.254" in hosts)
    }

    @Test fun wideSubnetsAreCappedAtSlash22() {
        assertEquals(1021, HotspotLink.subnetHosts(ip("10.10.5.1"), 16).size)
    }

    @Test fun sameSubnet() {
        assertTrue(HotspotLink.sameSubnet(ip("192.168.43.1"), ip("192.168.43.77"), 24))
        assertFalse(HotspotLink.sameSubnet(ip("192.168.43.1"), ip("192.168.44.77"), 24))
    }

    @Test fun socketTransportAcceptsHotspotInterfaceOnlyWhileEnabled() {
        assertFalse(SocketTransport.acceptsInterface("swlan0"))
        SocketTransport.extraInterfaces = setOf("swlan0")
        assertTrue(SocketTransport.acceptsInterface("swlan0"))
        assertFalse(SocketTransport.acceptsInterface("wlan0"))
        assertTrue(SocketTransport.acceptsInterface("p2p-wlan0-0"))
    }
}

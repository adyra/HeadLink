package dev.caraalink.settings

import dev.caraalink.connection.ConnectionPhase
import dev.caraalink.connection.ConnectionSnapshot
import dev.caraalink.connection.withConnectedSince
import dev.caraalink.wireless.HotspotLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectMethodTest {

    @Test
    fun keysRoundTripAndDefaultToHotspot() {
        ConnectMethod.entries.forEach { assertEquals(it, ConnectMethod.fromKey(it.key)) }
        assertEquals(ConnectMethod.HOTSPOT, ConnectMethod.fromKey(null))
        assertEquals(ConnectMethod.HOTSPOT, ConnectMethod.fromKey("something-old"))
    }

    @Test
    fun rememberedCarAddressTellsTheMethod() {
        assertEquals(ConnectMethod.HOTSPOT, ConnectMethod.forAddress(HotspotLink.ADDRESS))
        assertEquals(ConnectMethod.SAME_WIFI, ConnectMethod.forAddress(HotspotLink.SAME_WIFI_ADDRESS))
        assertEquals(ConnectMethod.DIRECT, ConnectMethod.forAddress("aa:bb:cc:dd:ee:ff"))
        assertNull(ConnectMethod.forAddress(null))
    }

    @Test
    fun onlyHotspotAndSameWifiSearchWithoutAPick() {
        assertEquals(HotspotLink.ADDRESS, ConnectMethod.HOTSPOT.searchAddress)
        assertEquals(HotspotLink.SAME_WIFI_ADDRESS, ConnectMethod.SAME_WIFI.searchAddress)
        assertNull(ConnectMethod.DIRECT.searchAddress)
        assertNull(ConnectMethod.USB.searchAddress)
        assertTrue(HotspotLink.isLan(HotspotLink.ADDRESS) && HotspotLink.isLan(HotspotLink.SAME_WIFI_ADDRESS))
        assertFalse(HotspotLink.isLan("aa:bb:cc:dd:ee:ff"))
    }

    @Test
    fun wifiClientInterfaceIsWlanButNotTheHotspot() {
        assertTrue(HotspotLink.isWifiClientName("wlan0"))
        listOf("wlan1", "swlan0", "ap0", "p2p-wlan0-0", "rmnet0").forEach { assertFalse(it, HotspotLink.isWifiClientName(it)) }
    }

    @Test
    fun connectedSinceStartsOnStreamAndClearsOnDisconnect() {
        val streaming = withConnectedSince(ConnectionSnapshot(phase = ConnectionPhase.STREAMING), now = 1_000)
        assertEquals(1_000L, streaming.connectedSince)
        // A later update while still connected keeps the first time.
        assertEquals(1_000L, withConnectedSince(streaming, now = 5_000).connectedSince)
        assertEquals(1_000L, withConnectedSince(streaming.copy(phase = ConnectionPhase.RECONNECTING), now = 6_000).connectedSince)
        assertNull(withConnectedSince(streaming.copy(phase = ConnectionPhase.DISCONNECTED), now = 7_000).connectedSince)
    }
}

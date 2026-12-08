package app.touchfx

import app.touchfx.engine.DeviceReach
import app.touchfx.engine.DeviceStatus
import app.touchfx.engine.Subnet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceReachTest {
    private fun ip(s: String) = s.split('.').map { it.toInt().toByte() }.toByteArray()

    private val homeWifi = Subnet(ip("192.168.1.23"), 24)
    private val hotspot = Subnet(ip("10.42.0.1"), 24)

    @Test
    fun subnetContainsOnlyItsOwnAddresses() {
        assertTrue(homeWifi.contains(ip("192.168.1.50")))
        assertTrue(homeWifi.contains(ip("192.168.1.255")))
        assertFalse(homeWifi.contains(ip("192.168.2.50")))
        assertFalse(homeWifi.contains(byteArrayOf(1, 2, 3)))
        assertEquals("192.168.1.0/24", homeWifi.toString())
        assertTrue(Subnet(ip("172.16.5.9"), 12).contains(ip("172.31.200.1")))
        assertFalse(Subnet(ip("172.16.5.9"), 12).contains(ip("172.32.0.1")))
    }

    @Test
    fun framesGoOnlyToDirectlyConnectedNetworks() {
        // At home: the strip is on the Wi-Fi.
        assertTrue(DeviceReach.isLocal(ip("192.168.1.50"), listOf(homeWifi)))
        // Away on mobile data: no local network holds it, so nothing may be sent.
        assertFalse(DeviceReach.isLocal(ip("192.168.1.50"), emptyList()))
        // On the phone's own hotspot.
        assertTrue(DeviceReach.isLocal(ip("10.42.0.17"), listOf(hotspot)))
        assertFalse(DeviceReach.isLocal(ip("192.168.1.50"), listOf(hotspot)))
    }

    @Test
    fun oneMissedAnswerDoesNotCountAsOffline() {
        assertEquals(DeviceStatus.ONLINE, DeviceReach.status(local = true, misses = 0))
        assertEquals(DeviceStatus.UNKNOWN, DeviceReach.status(local = true, misses = 1))
        assertEquals(DeviceStatus.OFFLINE, DeviceReach.status(local = true, misses = 2))
        assertEquals(DeviceStatus.NOT_LOCAL, DeviceReach.status(local = false, misses = 0))
    }

    @Test
    fun lightWarnings() {
        val on = DeviceStatus.ONLINE; val off = DeviceStatus.OFFLINE; val away = DeviceStatus.NOT_LOCAL
        assertNull(DeviceReach.lightWarning(emptyList()))
        assertNull(DeviceReach.lightWarning(listOf(on, on)))
        assertNull(DeviceReach.lightWarning(listOf(DeviceStatus.UNKNOWN)))
        assertEquals("Offline", DeviceReach.lightWarning(listOf(off)))
        assertEquals("1 of 3 devices offline", DeviceReach.lightWarning(listOf(on, off, on)))
        assertEquals("All devices offline", DeviceReach.lightWarning(listOf(off, off)))
        assertEquals("Not on this network · nothing is sent", DeviceReach.lightWarning(listOf(away, away)))
        assertEquals("All devices offline", DeviceReach.lightWarning(listOf(away, off)))
    }

    @Test
    fun deviceWarnings() {
        assertNull(DeviceReach.deviceWarning(DeviceStatus.ONLINE))
        assertNull(DeviceReach.deviceWarning(null))
        assertEquals("Offline · doesn't answer", DeviceReach.deviceWarning(DeviceStatus.OFFLINE))
    }
}

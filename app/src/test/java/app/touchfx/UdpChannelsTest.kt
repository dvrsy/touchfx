package app.touchfx

import app.touchfx.net.DdpSender
import app.touchfx.net.UdpChannels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

class UdpChannelsTest {
    private val loopback = InetAddress.getLoopbackAddress()

    @Test
    fun socketsNeverMakeTheRenderLoopWait() {
        // A light that stops answering fills its socket's buffer; a blocking socket then held up
        // every light for over a second. Each device's socket must be non-blocking.
        val channels = UdpChannels()
        DatagramSocket(0, loopback).use { rx ->
            assertTrue(channels.send(loopback, rx.localPort, ByteBuffer.wrap(byteArrayOf(1, 2, 3))))
            assertEquals(false, channels.isBlocking(loopback))
        }
        channels.close()
    }

    @Test
    fun eachDeviceHasItsOwnSocketAndGoneOnesAreClosed() {
        val channels = UdpChannels()
        val other = InetAddress.getByName("127.0.0.2")
        DatagramSocket(0, loopback).use { rx ->
            channels.send(loopback, rx.localPort, ByteBuffer.wrap(byteArrayOf(1)))
            channels.send(other, rx.localPort, ByteBuffer.wrap(byteArrayOf(1)))
            assertEquals(2, channels.size)
            channels.retainOnly(listOf(loopback))
            assertEquals(1, channels.size)
            channels.retainOnly(emptyList())
            assertEquals(0, channels.size)
            // A device that comes back gets a fresh socket.
            assertTrue(channels.send(loopback, rx.localPort, ByteBuffer.wrap(byteArrayOf(1))))
        }
        channels.close()
    }

    @Test
    fun ddpFramesStillArriveWhole() {
        DatagramSocket(0, loopback).use { rx ->
            rx.soTimeout = 2000
            val sender = DdpSender(rx.localPort)
            val pixels = IntArray(600) { it * 0x010203 }
            sender.send(loopback, pixels)
            val got = ByteArray(600 * 3)
            var lastPush = false
            repeat(2) { // 600 pixels = 480 + 120
                val p = DatagramPacket(ByteArray(1500), 1500)
                rx.receive(p)
                val d = p.data
                val offset = ((d[4].toInt() and 255) shl 24) or ((d[5].toInt() and 255) shl 16) or
                    ((d[6].toInt() and 255) shl 8) or (d[7].toInt() and 255)
                val len = ((d[8].toInt() and 255) shl 8) or (d[9].toInt() and 255)
                assertEquals(10 + len, p.length)
                System.arraycopy(d, 10, got, offset, len)
                lastPush = (d[0].toInt() and 1) == 1
            }
            assertTrue(lastPush)
            for (i in pixels.indices) {
                val c = pixels[i]
                assertEquals((c shr 16) and 255, got[i * 3].toInt() and 255)
                assertEquals((c shr 8) and 255, got[i * 3 + 1].toInt() and 255)
                assertEquals(c and 255, got[i * 3 + 2].toInt() and 255)
            }
            sender.close()
        }
    }

    @Test
    fun aDroppedPacketIsReportedNotThrown() {
        // Port 0 can't be sent to: the send fails, reports false and the caller carries on.
        val channels = UdpChannels()
        assertFalse(channels.send(loopback, 0, ByteBuffer.wrap(byteArrayOf(1))))
        assertEquals(0, channels.size)
        channels.close()
    }
}

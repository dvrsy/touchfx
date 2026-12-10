package app.touchfx.net

import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel

/**
 * One non-blocking UDP socket per device address, so sending never makes the render loop wait.
 *
 * Any light may stop answering at any time and come back later. While the phone looks for a
 * missing device on the Wi-Fi, packets for it pile up in its socket's buffer; with a shared,
 * blocking socket the next send then waited for over a second and every light stuttered. Here a
 * full buffer only drops that device's packet ([send] returns false); the next frame follows
 * 16 ms later. A few dozen sockets cost next to nothing.
 *
 * Used from the render loop's thread only.
 */
class UdpChannels {
    private val channels = HashMap<InetAddress, DatagramChannel>()

    /** Number of open sockets (for tests). */
    val size: Int get() = channels.size

    /**
     * Sends [data] to [address]:[port] without waiting. False if it was dropped because the
     * socket's buffer is full or the network refused it; the socket is then opened afresh next time.
     */
    fun send(address: InetAddress, port: Int, data: ByteBuffer): Boolean = try {
        val channel = channels.getOrPut(address) { DatagramChannel.open().apply { configureBlocking(false) } }
        channel.send(data, InetSocketAddress(address, port)) > 0
    } catch (e: Exception) {
        // e.g. the network just changed; the device monitor sorts out which devices get frames.
        channels.remove(address)?.let { runCatching { it.close() } }
        false
    }

    /** Closes the sockets of addresses not in [keep] (devices removed, moved or no longer reachable). */
    fun retainOnly(keep: Collection<InetAddress>) {
        if (channels.keys.all { it in keep }) return
        val gone = channels.keys.filter { it !in keep }
        gone.forEach { channels.remove(it)?.let { c -> runCatching { c.close() } } }
    }

    fun close() {
        channels.values.forEach { runCatching { it.close() } }
        channels.clear()
    }

    /** For tests: whether the socket for [address] could ever make the caller wait. */
    internal fun isBlocking(address: InetAddress): Boolean? = channels[address]?.isBlocking
}

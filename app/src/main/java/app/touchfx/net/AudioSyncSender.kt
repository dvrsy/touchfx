package app.touchfx.net

import app.touchfx.audio.AudioFrame
import app.touchfx.engine.AudioSync
import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * Sends WLED Audio Sync packets ([AudioSync]) straight to each WLED, rather than to WLED's
 * multicast group, so they only go where DDP frames may go (see [DeviceMonitor.targets]).
 * Never waits: see [UdpChannels].
 */
class AudioSyncSender {
    private val sync = AudioSync()
    private val packet = ByteArray(AudioSync.SIZE)
    private val buffer = ByteBuffer.wrap(packet)
    private val channels = UdpChannels()

    /** Encodes [frame] once and sends it to every address in [addresses]. */
    fun send(frame: AudioFrame, addresses: Collection<InetAddress>) {
        if (addresses.isEmpty()) return
        sync.encode(frame, packet)
        for (addr in addresses) {
            buffer.clear()
            channels.send(addr, AudioSync.PORT, buffer)
        }
    }

    /** Closes the sockets of devices that no longer get frames. */
    fun retainOnly(keep: Collection<InetAddress>) = channels.retainOnly(keep)

    fun close() = channels.close()
}

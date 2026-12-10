package app.touchfx

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.touchfx.audio.AudioAnalyzer
import app.touchfx.audio.AudioFrame
import app.touchfx.engine.AudioSync
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AudioSyncTest {
    private fun frame(bands: FloatArray, volume: Float = 0.5f, beat: Boolean = false, silent: Boolean = false, pitch: Float = 0f) =
        AudioFrame(
            bands = bands, bandsRaw = bands, volume = volume, power = FloatArray(4), powerRaw = FloatArray(4),
            beat = beat, onset = false, beatPulse = 0f, beatPhase = 0f, barPhase = 0f, beatCount = 0,
            tempoBeat = false, bpm = 120f, pitchMidi = pitch, silent = silent, level = 0.7f,
        )

    private fun encode(sync: AudioSync, f: AudioFrame): ByteBuffer {
        val out = ByteArray(AudioSync.SIZE)
        sync.encode(f, out)
        return ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
    }

    @Test
    fun packetHasWledsV2Layout() {
        val bands = FloatArray(AudioAnalyzer.BAND_COUNT) { 0.1f }.also { it[10] = 0.9f }
        val b = encode(AudioSync(), frame(bands, volume = 0.5f, beat = true, pitch = 69f))
        assertEquals(44, AudioSync.SIZE)
        assertArrayEquals("00002\u0000".toByteArray(), ByteArray(6) { b.get(it) })
        assertEquals(0.7f * 255f, (b.get(6).toInt() and 0xFF) + (b.get(7).toInt() and 0xFF) / 256f, 0.01f) // pressure
        assertEquals(127.5f, b.getFloat(8), 0.01f)     // sampleRaw
        assertTrue(b.getFloat(12) in 1f..127.5f)       // sampleSmth, rising
        assertEquals(1, b.get(16).toInt())             // peak on a kick
        assertEquals(1, b.get(17).toInt())             // first frame
        assertEquals(440f, b.getFloat(40), 0.1f)       // major peak from the pitch
        assertEquals(0.9f * 2048f, b.getFloat(36), 0.1f)
    }

    @Test
    fun silenceSendsNothingToReactTo() {
        val bands = FloatArray(AudioAnalyzer.BAND_COUNT) { 0.6f }
        val b = encode(AudioSync(), frame(bands, beat = true, silent = true))
        assertEquals(0f, b.getFloat(8), 0f)
        assertEquals(0f, b.getFloat(12), 0f)
        assertEquals(0, b.get(16).toInt())
        assertEquals(0f, b.getFloat(36), 0f)
    }

    @Test
    fun frameCounterSkipsZeroWhenItWraps() {
        val sync = AudioSync()
        val f = frame(FloatArray(AudioAnalyzer.BAND_COUNT))
        val seen = (1..300).map { encode(sync, f).get(17).toInt() and 0xFF }
        assertEquals(255, seen[254])
        assertEquals(1, seen[255])
        assertTrue(seen.none { it == 0 })
    }

    @Test
    fun everyChannelFollowsItsFrequencies() {
        val sync = AudioSync()
        // A single loud band shows up only in the channel that covers its frequency.
        for (band in 0 until AudioAnalyzer.BAND_COUNT) {
            val hz = AudioAnalyzer.bandCenterHz(band)
            val ch = (0 until AudioSync.CHANNELS).firstOrNull { hz >= AudioSync.CHANNEL_EDGES[it] && hz < AudioSync.CHANNEL_EDGES[it + 1] } ?: continue
            val bands = FloatArray(AudioAnalyzer.BAND_COUNT).also { it[band] = 1f }
            assertEquals("band $band", 255, sync.channels(bands)[ch])
        }
        // Every channel gets a value, even ones narrower than a band.
        val full = sync.channels(FloatArray(AudioAnalyzer.BAND_COUNT) { 0.5f })
        assertTrue(full.all { it == 128 })
    }
}

package app.touchfx.engine

import app.touchfx.audio.AudioAnalyzer
import app.touchfx.audio.AudioFrame
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Turns [AudioFrame]s into WLED "Audio Sync" packets (version 2, 44 bytes), the format WLED's
 * sound-reactive usermod receives on UDP port [PORT] when its sync mode is "Receive". WLED then
 * plays its own sound-reactive effects to the phone's audio. Little-endian, laid out as WLED's
 * `audioSyncPacket`:
 *
 * ```
 *  0  char[6]   "00002\0"
 *  6  uint8[2]  sound pressure, 8.8 fixed point (WLED 0.15; ignored by 0.14)
 *  8  float     sampleRaw     volume 0..255
 * 12  float     sampleSmth    smoothed volume 0..255
 * 16  uint8     samplePeak    1 on a kick
 * 17  uint8     frameCounter  1..255, so WLED can drop late packets
 * 18  uint8[16] fftResult     16 frequency channels 0..255
 * 34  uint16    zeroCrossingCount
 * 36  float     FFT_Magnitude
 * 40  float     FFT_MajorPeak  dominant frequency in Hz
 * ```
 * Kept free of Android so it can be unit tested; one instance per stream (it counts frames).
 */
class AudioSync {
    companion object {
        const val PORT = 11988
        const val SIZE = 44
        const val CHANNELS = 16

        /** Edges (Hz) of WLED's 16 GEQ channels (audio_reactive.h, 22 kHz sampling). */
        val CHANNEL_EDGES = floatArrayOf(
            43f, 86f, 129f, 216f, 301f, 430f, 560f, 818f, 1120f, 1421f, 1895f, 2412f, 3170f, 4176f, 5715f, 7752f, 9862f,
        )

        /** Scale of FFT_Magnitude at a full band: WLED effects divide it by 4 to 16 for 0..255. */
        private const val MAGNITUDE_SCALE = 2048f
    }

    private var counter = 0
    private var smooth = 0f

    /** Fills [out] (at least [SIZE] bytes) with the packet for [frame]. */
    fun encode(frame: AudioFrame, out: ByteArray) {
        require(out.size >= SIZE)
        counter = if (counter >= 255) 1 else counter + 1
        val silent = frame.silent
        val raw = if (silent) 0f else frame.volume.coerceIn(0f, 1f) * 255f
        smooth += (raw - smooth) * 0.3f
        if (silent && smooth < 1f) smooth = 0f

        val channels = channels(frame.bands)
        var loudest = 0
        for (b in frame.bands.indices) if (frame.bands[b] > frame.bands[loudest]) loudest = b
        val peakBand = frame.bands.getOrElse(loudest) { 0f }
        val majorPeak = when {
            silent || peakBand <= 0f -> 1f
            frame.pitchMidi > 0f -> 440f * 2f.pow((frame.pitchMidi - 69f) / 12f)
            else -> AudioAnalyzer.bandCenterHz(loudest)
        }.coerceIn(1f, 11025f)
        val pressure = if (silent) 0f else frame.level.coerceIn(0f, 1f) * 255f

        "00002".forEachIndexed { i, c -> out[i] = c.code.toByte() }
        out[5] = 0
        val p = (pressure * 256f).roundToInt().coerceIn(0, 0xFFFF)
        out[6] = (p ushr 8).toByte() // integer part
        out[7] = p.toByte()          // fraction
        putFloat(out, 8, raw)
        putFloat(out, 12, smooth)
        out[16] = if (frame.beat && !silent) 1 else 0
        out[17] = counter.toByte()
        for (i in 0 until CHANNELS) out[18 + i] = channels[i].toByte()
        // Zero crossings in WLED's 23 ms window, estimated from the dominant frequency.
        val crossings = if (silent) 0 else (2f * majorPeak * 0.023f).roundToInt().coerceIn(0, 0xFFFF)
        out[34] = crossings.toByte()
        out[35] = (crossings ushr 8).toByte()
        putFloat(out, 36, if (silent) 0f else peakBand * MAGNITUDE_SCALE)
        putFloat(out, 40, majorPeak)
    }

    /**
     * The 16 WLED channels (0..255) from the analyser's log-spaced bands: the strongest band whose
     * centre lies in each channel, or the nearest band where a channel is narrower than a band.
     */
    fun channels(bands: FloatArray): IntArray {
        val out = IntArray(CHANNELS)
        if (bands.isEmpty()) return out
        for (c in 0 until CHANNELS) {
            val lo = CHANNEL_EDGES[c]
            val hi = CHANNEL_EDGES[c + 1]
            var v = -1f
            for (b in bands.indices) {
                val hz = AudioAnalyzer.bandCenterHz(b)
                if (hz >= lo && hz < hi && bands[b] > v) v = bands[b]
            }
            if (v < 0f) {
                val mid = kotlin.math.sqrt(lo * hi)
                val nearest = bands.indices.minBy { kotlin.math.abs(kotlin.math.ln(AudioAnalyzer.bandCenterHz(it) / mid)) }
                v = bands[nearest]
            }
            out[c] = (v.coerceIn(0f, 1f) * 255f).roundToInt()
        }
        return out
    }

    private fun putFloat(out: ByteArray, at: Int, v: Float) {
        val bits = v.toRawBits()
        out[at] = bits.toByte()
        out[at + 1] = (bits ushr 8).toByte()
        out[at + 2] = (bits ushr 16).toByte()
        out[at + 3] = (bits ushr 24).toByte()
    }
}

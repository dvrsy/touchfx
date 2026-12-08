package app.touchfx.effects

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * A recorded finger path for Touch Plasma: where the fingers were (up to [MAX_FINGERS], or none)
 * at every 1/[PER_BEAT] beat of a loop [bars] bars long. It is timed in beats (the engine's
 * steady loop beat, RenderContext.loopBeat), so it plays in step with the music and follows the
 * tempo. A slot is the loop position modulo its length: playback lines up with the recording
 * however the recording began.
 *
 * Saved as text in the effect's settings: `bars:` then each slot as the number of fingers and two
 * characters per coordinate (0..4095 in [DIGITS]), e.g. `"1:1AbC0"`. Text that doesn't fit reads
 * as no path.
 */
class PlasmaPath(val bars: Int, val slots: List<List<Touch>>) {
    val beats get() = bars * 4

    /**
     * The fingers at [beat] (counted from any bar start), between the recorded points: the
     * fingers glide from one point to the next; where the number of fingers changes, it jumps.
     */
    fun at(beat: Double): List<Touch> {
        if (slots.isEmpty()) return emptyList()
        val pos = ((beat * PER_BEAT) % slots.size + slots.size) % slots.size
        val i = floor(pos).toInt().coerceIn(0, slots.size - 1)
        val f = (pos - i).toFloat()
        val a = slots[i]
        val b = slots[(i + 1) % slots.size]
        // Recorded fingers count as finger 1, 2, 3 (ids), so effects can follow each one.
        if (a.size != b.size) return a.mapIndexed { k, t -> Touch(t.x, t.y, k.toLong()) }
        return a.indices.map { k -> Touch(a[k].x + (b[k].x - a[k].x) * f, a[k].y + (b[k].y - a[k].y) * f, k.toLong()) }
    }

    fun format(): String = buildString {
        append(bars).append(':')
        for (s in slots) {
            append(s.size)
            for (t in s) { code(t.x); code(t.y) }
        }
    }

    private fun StringBuilder.code(v: Float) {
        val q = (v.coerceIn(0f, 1f) * 4095).roundToInt()
        append(DIGITS[q / 64]).append(DIGITS[q % 64])
    }

    companion object {
        const val PER_BEAT = 8
        const val MAX_FINGERS = 3
        /** Loop lengths offered, in bars. */
        val BARS = listOf(1, 2, 4, 8, 16)
        private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"

        /** Reads a saved path; null for none (empty or damaged text). */
        fun parse(text: String): PlasmaPath? {
            val bars = text.substringBefore(':', "").toIntOrNull() ?: return null
            if (bars !in BARS) return null
            val data = text.substringAfter(':')
            val slots = ArrayList<List<Touch>>(bars * 4 * PER_BEAT)
            var i = 0
            fun coord(): Float? {
                if (i + 2 > data.length) return null
                val hi = DIGITS.indexOf(data[i]); val lo = DIGITS.indexOf(data[i + 1])
                i += 2
                return if (hi < 0 || lo < 0) null else (hi * 64 + lo) / 4095f
            }
            while (i < data.length) {
                val n = data[i++] - '0'
                if (n !in 0..MAX_FINGERS) return null
                slots += List(n) { Touch(coord() ?: return null, coord() ?: return null) }
            }
            return if (slots.size == bars * 4 * PER_BEAT) PlasmaPath(bars, slots) else null
        }
    }
}

/**
 * Records a [PlasmaPath] of [bars] bars: call [add] every frame with the loop beat position and
 * the fingers down. Each slot keeps the fingers from the first frame in it (closest to the slot's
 * own time, where playback puts them); slots the beat skipped hold them too. It is [done] once a
 * whole loop is recorded.
 *
 * With a count-in of [countInBeats], recording starts on a whole beat: the first [add] arms it,
 * the next whole beat shows [countInBeats] (3, 2, 1 …), and the beat after "1" is the first one
 * recorded.
 */
class PathRecorder(val bars: Int, val countInBeats: Int = 0) {
    private val size = bars * 4 * PlasmaPath.PER_BEAT
    private val slots = arrayOfNulls<List<Touch>>(size)
    private var first = Long.MIN_VALUE
    private var last = Long.MIN_VALUE
    /** The beat recording starts on; NaN until the first [add]. */
    private var startBeat = Double.NaN
    private var beatNow = Double.NaN

    /** True once the beat has moved since Record: the count-in is under way. */
    val armed get() = !startBeat.isNaN()

    /**
     * Beats still to count before recording starts (3, 2, 1), 0 once it records. Just after Record
     * is tapped, before the count's first beat, it is one more than [countInBeats].
     */
    val countIn: Int
        get() = if (startBeat.isNaN()) countInBeats + 1 else maxOf(0, (startBeat - floor(beatNow)).toInt())

    /** 0..1: how much of the loop is recorded. */
    val progress get() = if (first == Long.MIN_VALUE) 0f else ((last - first + 1).toFloat() / size).coerceAtMost(1f)
    val done get() = progress >= 1f

    fun add(beat: Double, fingers: List<Touch>) {
        if (done) return
        if (startBeat.isNaN()) startBeat = ceil(beat) + countInBeats
        beatNow = beat
        if (beat < startBeat) return
        val slot = floor(beat * PlasmaPath.PER_BEAT).toLong()
        val now = fingers.take(PlasmaPath.MAX_FINGERS)
        if (first == Long.MIN_VALUE) { first = slot; last = slot - 1 }
        if (slot <= last) return // same slot: keep the first frame's fingers
        // Every slot the beat passed (a jump counts as held), but never more than one loop.
        var s = maxOf(last + 1, slot - size + 1)
        while (s <= slot) { slots[Math.floorMod(s, size)] = now; s++ }
        last = slot
        if (last - first + 1 >= size) last = first + size - 1
    }

    /** The recorded loop; slots not reached (if stopped early) have no fingers. */
    fun result() = PlasmaPath(bars, slots.map { it ?: emptyList() })
}

/** A recorded [PlasmaPath], made on the touch screen. */
class PathParam(key: String, label: String) : Param(key, label) {
    override val default = ""
}

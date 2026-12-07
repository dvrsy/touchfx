package app.touchfx

import app.touchfx.audio.AudioFrame
import app.touchfx.engine.BeatClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BeatClockTest {
    private fun frame(phase: Float, count: Int = 0, bpm: Float = 120f, silent: Boolean = false) = AudioFrame(
        FloatArray(32), FloatArray(32), 0f, FloatArray(4), FloatArray(4), false, false, 0f,
        phase, 0f, count, false, bpm, 0f, silent,
    )

    /** Runs [seconds] at 60 fps of a steady 120 BPM beat; [phaseAt] gives the detected phase. */
    private fun run(clock: BeatClock, seconds: Double, start: Double = 0.0, phaseAt: (Double) -> Float = { t -> ((t * 2) % 1).toFloat() }) {
        val frames = (seconds * 60).toInt()
        for (k in 1..frames) clock.update(frame(phaseAt(start + k / 60.0)), 1 / 60f)
    }

    @Test
    fun countsBeatsAtTheTempoInPhaseWithTheBeat() {
        val clock = BeatClock()
        run(clock, 10.0)
        assertEquals(20.0, clock.position, 0.02) // 120 BPM: 2 beats a second
    }

    @Test
    fun aReAnchoredBeatDoesNotJumpTheLoop() {
        // The tracker re-anchors 0.4 beat early or late: its phase jumps (and it may count a beat).
        for ((shift, expected) in listOf(0.4 to 4.4, -0.4 to 3.6)) {
            val clock = BeatClock()
            run(clock, 4.0)
            val before = clock.position
            var last = before
            for (k in 1..120) {
                val t = 4.0 + k / 60.0
                clock.update(frame(((((t * 2) + shift) % 1 + 1) % 1).toFloat()), 1 / 60f)
                assertTrue("never backwards", clock.position >= last)
                assertTrue("no jump", clock.position - last < 0.1)
                last = clock.position
            }
            // Two seconds later it has taken on the new phase, without counting an extra beat.
            assertEquals("shift $shift", expected, clock.position - before, 0.05)
        }
    }

    @Test
    fun pausesWhileSilentOrWithoutTempo() {
        val clock = BeatClock()
        run(clock, 1.0)
        val p = clock.position
        clock.update(frame(0.3f, silent = true), 1 / 60f)
        clock.update(frame(0.3f, bpm = 0f), 1 / 60f)
        assertEquals(p, clock.position, 0.0)
    }

    @Test
    fun followsATempoChange() {
        val clock = BeatClock()
        for (k in 1..600) clock.update(frame(((k / 60.0 * 2.5) % 1).toFloat(), bpm = 150f), 1 / 60f)
        assertEquals(25.0, clock.position, 0.05) // 150 BPM for 10 s
    }
}

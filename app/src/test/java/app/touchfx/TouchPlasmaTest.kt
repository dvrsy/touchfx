package app.touchfx

import app.touchfx.effects.Effects
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.PathRecorder
import app.touchfx.effects.PlasmaPath
import app.touchfx.effects.RenderContext
import app.touchfx.effects.Touch
import app.touchfx.effects.TouchPlasma2d
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchPlasmaTest {
    private val w = 16
    private val h = 8

    /** Touch Plasma on a 16×8 light; no background flow, so only the rings show. */
    private fun plasma(settings: Map<String, Any> = emptyMap()): Pair<RenderContext, TouchPlasma2d> {
        val info = Effects.info("touch_plasma2d")
        val ctx = RenderContext().apply {
            p = ParamValues(info.params, mapOf<String, Any>("flow" to 0f, "follow" to 1f) + settings)
            palette = Palettes.get("rainbow")
            rows = h
        }
        return ctx to info.create() as TouchPlasma2d
    }

    private fun frames(ctx: RenderContext, fx: TouchPlasma2d, out: IntArray, count: Int) =
        repeat(count) { fx.render(ctx, out); ctx.time += 1.0 / 60 }

    @Test
    fun theCentreGlidesAfterTheFinger() {
        val (ctx, fx) = plasma(mapOf("follow" to 0.2f))
        val out = IntArray(w * h)
        ctx.touches = listOf(Touch(0f, 0f))
        frames(ctx, fx, out, 1)
        val c = fx.centres().single()
        assertTrue("moved part of the way: $c", c.x in 0.01f..0.49f && c.y in 0.01f..0.49f)
        frames(ctx, fx, out, 300)
        assertEquals(0f, fx.centres().single().x, 0.01f)
    }

    @Test
    fun ringsSpreadFromUnderTheFingerAsYouSeeIt() {
        for (rotate in 0..3) for (flip in listOf(false, true)) {
            val (ctx, fx) = plasma(mapOf("rotate" to rotate, "flip_horizontal" to flip))
            val out = IntArray(w * h)
            // Finger on column 4, row 3 of the light as you see it.
            ctx.touches = listOf(Touch(4f / (w - 1), 3f / (h - 1)))
            frames(ctx, fx, out, 200)
            fun at(x: Int, y: Int) = out[y * w + x]
            // Points the same distance from the finger look the same...
            assertEquals("rotate $rotate flip $flip", at(2, 3), at(6, 3))
            assertEquals("rotate $rotate flip $flip", at(4, 1), at(4, 5))
            assertEquals("rotate $rotate flip $flip", at(1, 0), at(7, 6))
            // ...and the pattern isn't the same everywhere.
            assertNotEquals(at(4, 3), at(12, 3))
        }
    }

    @Test
    fun threeFingersMakeThreeCentresAndLettingGoKeepsThem() {
        val (ctx, fx) = plasma(mapOf("let_go" to "Stay"))
        val out = IntArray(w * h)
        ctx.touches = listOf(Touch(0.1f, 0.1f), Touch(0.9f, 0.9f), Touch(0.5f, 0.2f), Touch(0.3f, 0.3f))
        frames(ctx, fx, out, 200)
        assertEquals(3, fx.centres().size)
        ctx.touches = emptyList()
        frames(ctx, fx, out, 200)
        assertEquals(0.9f, fx.centres()[1].x, 0.01f)
    }

    @Test
    fun lettingGoWithDriftMovesTheCentresOnSlowly() {
        val (ctx, fx) = plasma()
        val out = IntArray(w * h)
        ctx.touches = listOf(Touch(0.1f, 0.1f))
        frames(ctx, fx, out, 200)
        ctx.touches = emptyList()
        frames(ctx, fx, out, 1)
        val start = fx.centres().single()
        assertEquals("no jump", 0.1f, start.x, 0.02f)
        frames(ctx, fx, out, 600)
        assertNotEquals(start, fx.centres().single())
    }

    @Test
    fun itFlowsOnItsOwnWithoutMusic() {
        val (ctx, fx) = plasma()
        val out = IntArray(w * h)
        frames(ctx, fx, out, 1)
        val first = out.copyOf()
        frames(ctx, fx, out, 30)
        assertTrue(out.any { it != 0 })
        assertTrue("moves without sound", !first.contentEquals(out))
    }

    @Test
    fun aQuickTapMovesTheCentreThere() {
        for (letGo in listOf("Stay", "Drift")) {
            val (ctx, fx) = plasma(mapOf("let_go" to letGo, "follow" to 0.4f))
            val out = IntArray(w * h)
            ctx.touches = listOf(Touch(0.9f, 0.2f))
            frames(ctx, fx, out, 1) // one frame with the finger down
            ctx.touches = emptyList()
            frames(ctx, fx, out, 50) // most of the settling second
            val c = fx.centres().single()
            assertEquals(letGo, 0.9f, c.x, 0.03f)
            assertEquals(letGo, 0.2f, c.y, 0.03f)
        }
    }

    // ---------------------------------------------------------------- recorded loops

    @Test
    fun aPathRoundTripsAsText() {
        val rec = PathRecorder(1)
        for (k in 0 until 40) rec.add(k / 8.0, if (k < 10) listOf(Touch(0.25f, 0.75f)) else if (k < 20) emptyList() else listOf(Touch(1f, 0f), Touch(0f, 1f)))
        val path = rec.result()
        val back = PlasmaPath.parse(path.format())!!
        assertEquals(1, back.bars)
        assertEquals(32, back.slots.size)
        assertEquals(0.25f, back.slots[3].single().x, 0.001f)
        assertTrue(back.slots[12].isEmpty())
        assertEquals(2, back.slots[25].size)
        assertEquals(path.format(), back.format())
    }

    @Test
    fun damagedOrEmptyTextIsNoPath() {
        assertEquals(null, PlasmaPath.parse(""))
        assertEquals(null, PlasmaPath.parse("3:"))          // 3 bars isn't offered
        assertEquals(null, PlasmaPath.parse("1:1AB"))       // cut short
        assertEquals(null, PlasmaPath.parse("1:" + "0".repeat(31))) // one slot missing
        assertEquals(null, PlasmaPath.parse("1:" + "9".repeat(32)))
    }

    @Test
    fun eachSlotKeepsItsFirstFrame() {
        val rec = PathRecorder(1)
        rec.add(0.0, listOf(Touch(0.1f, 0f)))
        rec.add(0.1, listOf(Touch(0.2f, 0f))) // still slot 0
        rec.add(0.125, listOf(Touch(0.3f, 0f)))
        assertEquals(0.1f, rec.result().slots[0].single().x, 0.001f)
        assertEquals(0.3f, rec.result().slots[1].single().x, 0.001f)
    }

    @Test
    fun recordingLastsOneLoopOfBeatsAndFillsJumps() {
        val rec = PathRecorder(2) // 8 beats, 64 slots
        rec.add(5.0, listOf(Touch(0.1f, 0.1f)))       // starts in the middle of a bar
        rec.add(5.5, listOf(Touch(0.2f, 0.2f)))
        rec.add(9.0, listOf(Touch(0.3f, 0.3f)))       // a jump: the slots between hold this
        assertEquals(false, rec.done)
        rec.add(12.875, listOf(Touch(0.4f, 0.4f)))    // 8 beats after the start
        assertTrue(rec.done)
        val path = rec.result()
        // Slots follow the beat position in the loop, not the start of the recording.
        assertEquals(0.1f, path.at(5.0).single().x, 0.001f)
        assertEquals(0.3f, path.at(8.5).single().x, 0.001f)
        assertEquals(0.4f, path.at(4.875).single().x, 0.001f) // 12.875 lands on beat 4.875 of the loop
    }

    @Test
    fun theLoopPlaysInTimeWithTheBeatAndTouchingTakesOver() {
        val rec = PathRecorder(1)
        for (k in 0 until 32) rec.add(k / 8.0, listOf(Touch(if (k < 16) 0.1f else 0.9f, 0.5f)))
        val (ctx, fx) = plasma(mapOf("path" to rec.result().format(), "follow" to 1f, "let_go" to "Stay"))
        val out = IntArray(w * h)
        fun at(beat: Int, phase: Float) {
            ctx.loopBeat = beat + phase.toDouble()
            frames(ctx, fx, out, 60)
        }
        at(4, 0.5f) // bar 2, beat 1: first half of the loop
        assertEquals(0.1f, fx.centres().single().x, 0.02f)
        at(7, 0.5f) // second half
        assertEquals(0.9f, fx.centres().single().x, 0.02f)
        ctx.touches = listOf(Touch(0.5f, 0.1f))
        at(7, 0.6f)
        assertEquals(0.5f, fx.centres().single().x, 0.02f)
    }

    @Test
    fun recordingStartsOnTheBeatAfterACountInOfThree() {
        val rec = PathRecorder(1, countInBeats = 3)
        assertEquals(false, rec.armed)
        val counts = ArrayList<Int>()
        for (k in 103..142) {
            val beat = k / 10.0
            rec.add(beat, listOf(Touch(if (k < 140) 0.9f else 0.1f, 0f)))
            counts += rec.countIn
        }
        assertTrue(rec.armed)
        // Before the next whole beat nothing is counted yet (4), then 3, 2, 1, then it records.
        assertEquals(listOf(4, 3, 2, 1, 0), counts.distinct())
        assertTrue(rec.progress > 0f)
        // Beat 14 (slot 112 = slot 16 of a 1-bar loop of 32 slots) is the first recorded...
        assertEquals(0.1f, rec.result().slots[16].single().x, 0.001f)
        // ...and nothing from the count-in got in: beat 12 (slot 0) and 13.5 (slot 12) are empty.
        assertTrue(rec.result().slots[0].isEmpty())
        assertTrue(rec.result().slots[12].isEmpty())
    }
}

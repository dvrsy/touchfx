package app.touchfx

import app.touchfx.effects.Effect
import app.touchfx.effects.Effects
import app.touchfx.effects.Flick
import app.touchfx.effects.FxRandom
import app.touchfx.effects.LavaLamp2d
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.RenderContext
import app.touchfx.effects.Touch
import app.touchfx.effects.TouchPlasma
import app.touchfx.effects.TouchSpotlight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TouchEffectsTest {
    private fun effect(id: String, settings: Map<String, Any>, rows: Int = 1): Pair<RenderContext, Effect> {
        FxRandom.source = Random(3)
        val info = Effects.info(id)
        val ctx = RenderContext().apply {
            p = ParamValues(info.params, settings); palette = Palettes.get("rainbow"); this.rows = rows
        }
        return ctx to info.create()
    }

    private fun frames(ctx: RenderContext, fx: Effect, out: IntArray, count: Int, touches: List<Touch> = emptyList()) =
        repeat(count) { ctx.touches = touches; fx.render(ctx, out); ctx.time += 1.0 / 60 }

    private fun brightness(c: Int) = (c shr 16 and 0xFF) + (c shr 8 and 0xFF) + (c and 0xFF)

    // ---------------------------------------------------------------- Ink

    @Test
    fun inkFollowsTheFingersPush() {
        val (ctx, fx) = effect("touch_ink2d", mapOf("idle" to false, "current" to 0f, "fade" to 0f), rows = 8)
        val out = IntArray(32 * 8)
        frames(ctx, fx, out, 5)
        assertTrue("no ink without touch or idle drop", out.all { it == 0 })
        // Drag from the left towards the middle along the middle row, then let go.
        for (k in 0..10) frames(ctx, fx, out, 1, listOf(Touch(0.05f + k * 0.03f, 0.5f, 1)))
        frames(ctx, fx, out, 40)
        fun inkIn(x0: Int, x1: Int) = (0 until 8).sumOf { y -> (x0 until x1).sumOf { brightness(out[y * 32 + it]) } }
        assertTrue("ink poured in", inkIn(0, 32) > 0)
        assertTrue("carried on the way you pushed: ${inkIn(12, 32)} right vs ${inkIn(0, 2)} at the start", inkIn(12, 32) > inkIn(0, 2))
    }

    @Test
    fun idleInkKeepsItGoing() {
        val (ctx, fx) = effect("touch_ink2d", emptyMap(), rows = 8)
        val out = IntArray(32 * 8)
        frames(ctx, fx, out, 120)
        assertTrue(out.any { it != 0 })
    }

    // ---------------------------------------------------------------- Lava Lamp 2d

    @Test
    fun touchingHeatsTheWaxUnderTheFinger() {
        val (ctx, fx) = effect("touch_lava2d", mapOf("blobs" to 4), rows = 8)
        val out = IntArray(32 * 8)
        frames(ctx, fx, out, 1)
        val lava = fx as LavaLamp2d
        val before = lava.heats()
        // Touch everywhere at once (three fingers along the middle) for a moment.
        frames(ctx, fx, out, 30, listOf(Touch(0.2f, 0.5f, 1), Touch(0.5f, 0.5f, 2), Touch(0.8f, 0.5f, 3)))
        assertTrue("warmer: $before → ${lava.heats()}", lava.heats().sum() > before.sum())
        assertTrue(out.any { it != 0 })
    }

    @Test
    fun hotWaxRisesAndColdWaxSinks() {
        val (ctx, fx) = effect("touch_lava2d", mapOf("blobs" to 1, "speed" to 1f, "glow" to 0f), rows = 16)
        val out = IntArray(16 * 16)
        // Over a minute the blob travels up and down the lamp: wax shows near the top and the bottom.
        var top = false; var bottom = false
        repeat(3600) {
            frames(ctx, fx, out, 1)
            if ((0 until 16).any { out[it] != 0 }) top = true
            if ((240 until 256).any { out[it] != 0 }) bottom = true
        }
        assertTrue("reached the top", top); assertTrue("reached the bottom", bottom)
    }

    // ---------------------------------------------------------------- Touch Spotlight

    @Test
    fun theCircleShowsTheEffectUnderTheFingerAndFadesWhenLifted() {
        val (ctx, fx) = effect("touch_spotlight2d", mapOf("effect" to "singleColor", "background" to 0f, "softness" to 0f, "radius" to 0.2f), rows = 8)
        ctx.effectConfigs = mapOf("singleColor" to mapOf("color" to 0x00FF00))
        val out = IntArray(16 * 8)
        frames(ctx, fx, out, 1)
        assertTrue("dark without a finger", out.all { it == 0 })
        frames(ctx, fx, out, 1, listOf(Touch(0f, 0f, 1)))
        assertEquals(0x00FF00, out[0])               // under the finger (top left)
        assertEquals(0, out[7 * 16 + 15])            // far away: dark
        frames(ctx, fx, out, 360)                    // let go: fades out (about a second per step down)
        assertTrue(out.all { it == 0 })
        assertTrue((fx as TouchSpotlight).levels().isEmpty())
    }

    @Test
    fun withStayTheCircleStaysAndTheBackgroundShowsALittle() {
        val (ctx, fx) = effect("touch_spotlight2d", mapOf("effect" to "singleColor", "background" to 0.2f, "let_go" to "Stay"), rows = 8)
        ctx.effectConfigs = mapOf("singleColor" to mapOf("color" to 0x00FF00))
        val out = IntArray(16 * 8)
        frames(ctx, fx, out, 1, listOf(Touch(1f, 1f, 1)))
        frames(ctx, fx, out, 120)
        assertEquals(0x00FF00, out[16 * 8 - 1])
        assertEquals(0x003300, out[0])
    }

    // ---------------------------------------------------------------- Flick

    @Test
    fun aSwipeShootsACometTheWayYouSwiped() {
        val (ctx, fx) = effect("touch_flick", mapOf("music_comets" to false, "ends" to "Run out"))
        val out = IntArray(100)
        for (k in 0..5) frames(ctx, fx, out, 1, listOf(Touch(0.3f - k * 0.02f, 0.5f, 1))) // swipe left
        frames(ctx, fx, out, 1)
        val comet = (fx as Flick).comets().single()
        assertTrue("moves left: $comet", comet.second < 0f)
        val start = comet.first
        frames(ctx, fx, out, 10)
        assertTrue(fx.comets().single().first < start)
    }

    @Test
    fun aTapMakesAFlashAndCometsBounceAtTheEnds() {
        val (ctx, fx) = effect("touch_flick", mapOf("music_comets" to false, "slowing" to 0f, "fade" to 0f))
        val out = IntArray(100)
        frames(ctx, fx, out, 3, listOf(Touch(0.5f, 0.5f, 1)))
        frames(ctx, fx, out, 1)
        assertTrue("no comet from a tap", (fx as Flick).comets().isEmpty())
        assertTrue("a flash", out[50] != 0)
        for (k in 0..5) frames(ctx, fx, out, 1, listOf(Touch(0.8f + k * 0.03f, 0.5f, 2))) // swipe right, near the end
        frames(ctx, fx, out, 1)
        frames(ctx, fx, out, 8) // fast: past the end within a few frames
        assertTrue("bounced back: ${fx.comets()}", fx.comets().single().second < 0f)
        assertTrue(fx.comets().single().first in 0f..1f)
    }

    @Test
    fun kicksThrowInComets() {
        val (ctx, fx) = effect("touch_flick", emptyMap())
        ctx.audio = app.touchfx.audio.AudioFrame(FloatArray(32), FloatArray(32), 0f, FloatArray(4), FloatArray(4), true, false,
            0f, 0f, 0f, 0, false, 120f, 0f, false)
        fx.render(ctx, IntArray(50))
        assertEquals(1, (fx as Flick).comets().size)
    }

    // ---------------------------------------------------------------- Touch Plasma on a strip

    @Test
    fun theStripPlasmaFollowsTheFingerAlongTheStrip() {
        val (ctx, fx) = effect("touch_plasma", mapOf("follow" to 1f, "flow" to 0f))
        val out = IntArray(41)
        frames(ctx, fx, out, 120, listOf(Touch(0.25f, 0.9f, 1)))
        assertEquals(0.25f, (fx as TouchPlasma).centres().single(), 0.01f)
        assertEquals("rings spread both ways from the finger", out[5], out[15])
        assertTrue(out[10] != out[30])
    }
}

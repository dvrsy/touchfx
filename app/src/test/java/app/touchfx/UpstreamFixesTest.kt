package app.touchfx

import app.touchfx.audio.AudioFrame
import app.touchfx.effects.Effect
import app.touchfx.effects.Effects
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.RenderContext
import app.touchfx.effects.Rgb
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Fixes that LedFx made to effects after our port (its PR numbers in the test names' comments). */
class UpstreamFixesTest {
    private fun audio(lows: Float, bands: Float = lows) = FloatArray(32) { bands }.let { b ->
        val power = floatArrayOf(lows, lows, 0.1f, 0.05f)
        AudioFrame(b, b.copyOf(), 0.5f, power, power.copyOf(), false, false, 0f, 0f, 0f, 0, false, 120f, 0f, false)
    }

    private fun ctx(id: String, settings: Map<String, Any> = emptyMap(), rows: Int = 1) = RenderContext().apply {
        p = ParamValues(Effects.info(id).params, settings); this.rows = rows
        palette = Palettes.get("rainbow"); audio = audio(0f)
    }

    private fun diff(a: IntArray, b: IntArray): Double = a.indices.sumOf { i ->
        (abs(Rgb.r(a[i]) - Rgb.r(b[i])) + abs(Rgb.g(a[i]) - Rgb.g(b[i])) + abs(Rgb.b(a[i]) - Rgb.b(b[i]))).toDouble()
    } / a.size

    /** Mean change per frame while the bass flips between loud and quiet, from [startAt] seconds on. */
    private fun changePerFrame(fx: Effect, ctx: RenderContext, n: Int, startAt: Double): Double {
        val out = IntArray(n); val prev = IntArray(n)
        ctx.time = startAt
        var total = 0.0
        for (f in 0 until 120) {
            ctx.audio = audio(if (f % 2 == 0) 0.9f else 0.1f)
            fx.render(ctx, out)
            if (f > 0) total += diff(out, prev)
            out.copyInto(prev)
            ctx.time += ctx.dt
        }
        return total / 119
    }

    // #2593: the bass changed the period of time(), so the picture jumped more the longer it ran.
    @Test
    fun crawlerAndLavaLampDontJumpAfterRunningForAnHour() {
        for (id in listOf("crawler", "lava_lamp")) {
            val c = ctx(id); val fx = Effects.info(id).create()
            val atStart = changePerFrame(fx, c, 60, 0.0)
            val anHourIn = changePerFrame(fx, c, 60, 3600.0)
            assertTrue("$id: $atStart at the start, $anHourIn an hour in", anHourIn < atStart * 2 + 3)
        }
    }

    // #2597: Crawler's chop moves the bands over the hues.
    @Test
    fun crawlersChopMovesItsBrightBands() {
        val c = ctx("crawler"); val fx = Effects.info("crawler").create()
        val a = IntArray(60); val b = IntArray(60)
        fx.render(c, a)
        repeat(60) { c.time += c.dt; fx.render(c, b) }
        assertTrue("moved: ${diff(a, b)}", diff(a, b) > 5)
    }
}

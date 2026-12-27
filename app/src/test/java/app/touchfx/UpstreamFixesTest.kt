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

    private fun render(id: String, n: Int, rows: Int = 1, settings: Map<String, Any> = emptyMap(), audio: AudioFrame = audio(0f), frames: Int = 1): IntArray {
        val c = ctx(id, settings, rows).apply { this.audio = audio }
        val fx = Effects.info(id).create(); val out = IntArray(n)
        repeat(frames) { fx.render(c, out); c.time += c.dt }
        return out
    }

    // #2597: in silence Equalizer2d's bottom row stayed lit, and each bar was a row too tall.
    @Test
    fun equalizer2dIsDarkInSilenceAndBarsAreAsTallAsTheirVolume() {
        assertTrue(render("equalizer2d", 16 * 8, 8, mapOf("filtered" to false)).all { it == 0 })
        val half = render("equalizer2d", 16 * 8, 8, mapOf("filtered" to false, "bands" to 4), audio(0.5f, bands = 0.5f))
        val lit = (0 until 8).count { y -> half[y * 16] != 0 }
        assertTrue("rows lit at half volume: $lit", lit in 3..4)
    }

    // #2597: Fire's value is twice its heat, as in LedFx.
    @Test
    fun fireIsBrightAsInLedFx() {
        val fx = Effects.info("fire").create(); val c = ctx("fire").apply { audio = audio(0.5f) }
        val out = IntArray(60); var sum = 0L
        repeat(300) { fx.render(c, out); c.time += c.dt; if (it > 100) sum += out.sumOf { Rgb.r(it) + Rgb.g(it) + Rgb.b(it) } }
        assertTrue("lit: $sum", sum > 0)
    }

    // #2958: on a light with few LEDs, a band's end LED is as bright as the band covers it.
    @Test
    fun bandsShowLevelsOnAFewLeds() {
        for (id in listOf("bands", "equalizer", "bands_matrix")) {
            val out = render(id, 4, settings = mapOf("band_count" to 4, "gradient_repeat" to 4), audio = audio(0.5f, bands = 0.5f))
            assertTrue("$id: ${out.toList()}", out.any { it != 0 && Rgb.r(it) + Rgb.g(it) + Rgb.b(it) < 3 * 255 })
        }
    }

    // #2597: a gradient scale below 1 repeats Concentric's rings instead of one flat colour.
    @Test
    fun concentricRepeatsItsRingsBelowScaleOne() {
        val img = render("concentric", 16 * 16, 16, mapOf("gradient_scale" to 0.25f))
        assertTrue("colours: ${img.toSet().size}", img.toSet().size > 20)
        val corner = img[0]; val nearCorner = img[1 * 16 + 1]
        assertTrue(corner != nearCorner)
    }

    // #2515: Bar's invert draws the other beat, so two Bars started together move against each other.
    @Test
    fun anInvertedBarRunsAgainstTheOther() {
        fun beat(phase: Float, count: Int) = AudioFrame(FloatArray(32), FloatArray(32), 0f, FloatArray(4), FloatArray(4),
            false, false, 0f, phase, phase, count, false, 120f, 0f, false)
        val plain = Effects.info("bar").create(); val inverted = Effects.info("bar").create()
        val a = ctx("bar"); val b = ctx("bar", mapOf("invert" to true))
        val outA = IntArray(60); val outB = IntArray(60)
        for (f in 0 until 50) {
            val phase = (f % 25) / 25f; val count = f / 25
            a.audio = beat(phase, count); b.audio = a.audio
            plain.render(a, outA); inverted.render(b, outB)
        }
        val litA = outA.indices.filter { outA[it] != 0 }; val litB = outB.indices.filter { outB[it] != 0 }
        assertTrue("both lit: $litA / $litB", litA.isNotEmpty() && litB.isNotEmpty())
        assertTrue("against each other: $litA / $litB", litA.toSet() != litB.toSet())
    }

    // #2255 plus TouchFx's steady rate: what fires each of Strobe's flashes is a choice.
    @Test
    fun strobeFlashesAtASteadyRateWithoutMusic() {
        val fx = Effects.info("real_strobe").create()
        val c = ctx("real_strobe", mapOf("bass_strobe_trigger" to "fixed rate", "strobe_trigger" to "fixed rate",
            "strobe_rate" to 4f, "bass_strobe_decay_rate" to 0.3f, "strobe_decay_rate" to 0.3f))
        val out = IntArray(30); var flashes = 0; var wasLit = false
        repeat(120) { // two seconds
            fx.render(c, out); c.time += c.dt
            val lit = out.any { Rgb.r(it) + Rgb.g(it) + Rgb.b(it) > 200 }
            if (lit && !wasLit) flashes++
            wasLit = lit
        }
        assertTrue("flashes in 2 s: $flashes", flashes in 7..9)
    }

    @Test
    fun strobeCanFlashOnEachBeatAndTakesLedFxsDrumTriggers() {
        fun frame(tempoBeat: Boolean = false, kick: Boolean = false, onset: Boolean = false) = AudioFrame(FloatArray(32), FloatArray(32), 0f,
            FloatArray(4), FloatArray(4), kick, onset, 0f, 0f, 0f, 0, tempoBeat, 120f, 0f, false)
        val strobe = app.touchfx.effects.RealStrobe
        assertTrue(strobe.fires("tempo beat", frame(tempoBeat = true), false))
        assertTrue(!strobe.fires("tempo beat", frame(kick = true), false))
        assertTrue(strobe.fires("kick", frame(kick = true), false))
        assertTrue(strobe.fires("hi-hat", frame(onset = true), false))
        assertTrue(!strobe.fires("fixed rate", frame(kick = true, onset = true, tempoBeat = true), false))
    }
}

package app.touchfx

import app.touchfx.audio.AudioFrame
import app.touchfx.effects.Effects
import app.touchfx.effects.FxRandom
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.RenderContext
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

/** Effects ported from LedFx 2.2 and WLED after TouchFx 0.4: what each should do. */
class NewEffectsTest {
    @Before fun seed() { FxRandom.source = Random(3) }
    @After fun unseed() { FxRandom.source = Random.Default }

    private fun audio(lows: Float, bands: Float = lows) = FloatArray(32) { bands }.let { b ->
        val power = floatArrayOf(lows, lows, lows / 2, lows / 3)
        AudioFrame(b, b.copyOf(), lows, power, power.copyOf(), false, false, 0f, 0f, 0f, 0, false, 120f, 0f, false)
    }

    /** Renders [seconds] of [id] on a w×h light with [lows] all along; returns the frames. */
    fun frames(id: String, w: Int, h: Int, seconds: Double, lows: Float = 0f, settings: Map<String, Any> = emptyMap(),
               audioAt: (Int) -> AudioFrame = { audio(lows) }): List<IntArray> {
        val info = Effects.info(id)
        val ctx = RenderContext().apply { p = ParamValues(info.params, settings); rows = h; palette = Palettes.get("rainbow") }
        val fx = info.create()
        return (0 until (seconds * 60).toInt()).map { f ->
            ctx.audio = audioAt(f)
            IntArray(w * h).also { fx.render(ctx, it); ctx.time += ctx.dt }
        }
    }

    private fun lit(img: IntArray) = img.count { it != 0 }

    @Test
    fun twinklefoxLightsAShareInSilenceAndMoreWithTheBass() {
        val quiet = frames("twinklefox", 200, 1, 4.0).drop(120).map { lit(it) }.average()
        val loud = frames("twinklefox", 200, 1, 4.0, lows = 1f).drop(120).map { lit(it) }.average()
        assertTrue("about 30 % lit in silence: $quiet", quiet in 20.0..90.0)
        assertTrue("more with the bass: $quiet -> $loud", loud > quiet * 1.3)
    }

    @Test
    fun waterfallLetsTheSoundFallDown() {
        // A loud burst, then silence: after a while the burst's colour is lower down.
        val f = frames("waterfall2d", 16, 8, 1.0, settings = mapOf("drop_secs" to 1f)) { if (it < 12) audio(1f) else audio(0f) }
        val loudColour = f[11][0]
        val rowOf = { img: IntArray -> (0 until 8).firstOrNull { y -> img[y * 16] == loudColour } ?: -1 }
        assertTrue("starts at the top", rowOf(f[11]) == 0)
        assertTrue("falls: row ${rowOf(f[40])}", rowOf(f[40]) >= 3)
    }

    @Test
    fun bleepDrawsAGraphThatGrowsWithTheBass() {
        val quiet = frames("bleep", 32, 16, 1.5, lows = 0.55f).last()
        val loud = frames("bleep", 32, 16, 1.5, lows = 1f).last()
        val lowest = { img: IntArray -> (0 until 16).last { y -> (0 until 32).any { x -> img[y * 32 + x] != 0 } } }
        assertTrue("drawn: ${lit(quiet)}", lit(quiet) > 0)
        assertTrue("louder reaches further down: ${lowest(quiet)} < ${lowest(loud)}", lowest(loud) > lowest(quiet))
    }
}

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

    @Test
    fun fastNoiseGivesTheSameNoiseAsFastNoiseLite() {
        // Values from FastNoiseLite's Java version: OpenSimplex2, frequency 0.6, alone and as 4 octaves of FBm.
        val single = app.touchfx.effects.FastNoise(frequency = 0.6f)
        val fbm = app.touchfx.effects.FastNoise(frequency = 0.6f, octaves = 4)
        val points = listOf(
            floatArrayOf(0.1f, 0.2f, 0.3f) to (-0.16156824f to -0.16949165f),
            floatArrayOf(-3.7f, 2.25f, 9.1f) to (0.08757663f to 0.18585967f),
            floatArrayOf(12.5f, -0.4f, 0.77f) to (0.771027f to 0.59943575f),
            floatArrayOf(100.3f, 50.2f, -20.9f) to (0.6665712f to 0.12513554f),
        )
        for ((q, want) in points) {
            org.junit.Assert.assertEquals(want.first, single.get(q[0], q[1], q[2]), 1e-5f)
            org.junit.Assert.assertEquals(want.second, fbm.get(q[0], q[1], q[2]), 1e-5f)
        }
    }

    @Test
    fun digitalRainFallsFasterWithTheMusic() {
        // The lowest lit row of the first line: lower down sooner with sound.
        fun lowest(lows: Float) = frames("digitalrain2d", 16, 32, 0.5, lows = lows, settings = mapOf("count" to 0.07f))
            .last().let { img -> (31 downTo 0).firstOrNull { y -> (0 until 16).any { img[y * 16 + it] != 0 } } ?: -1 }
        val quiet = lowest(0f); val loud = lowest(1f)
        assertTrue("falls in silence: $quiet", quiet > 0)
        assertTrue("faster with sound: $quiet -> $loud", loud > quiet)
    }

    @Test
    fun gameOfLifeStepsAndAddsCellsOnTheBeat() {
        val f = frames("game_of_life", 16, 16, 1.0, lows = 1f, settings = mapOf("impulse_decay" to 0.01f, "health_checks" to "None"))
        assertTrue("the board changes", !f[5].contentEquals(f[30]))
        assertTrue("living cells are green or white", f.last().any { it == 0x00FF00 || it == 0x00B400 || it == 0xFFFFFF })
        // An empty board stays empty without beats, and a kick adds a shape.
        val beat = { n: Int -> FloatArray(32).let { b -> val pw = FloatArray(4)
            AudioFrame(b, b.copyOf(), 0f, pw, pw.copyOf(), n == 0, false, 0f, 0f, 0f, 0, false, 120f, 0f, false) } }
        val one = frames("game_of_life", 16, 16, 0.05, settings = mapOf("impulse_decay" to 0.1f), audioAt = beat)
        assertTrue("draws", lit(one.last()) > 0)
    }

    @Test
    fun flameRisesHigherWithTheBass() {
        fun top(lows: Float) = frames("flame2d", 32, 32, 3.0, lows = lows, settings = mapOf("mid_band" to 0, "high_band" to 0, "blur_amount" to 0))
            .drop(60).map { img -> (0 until 32).firstOrNull { y -> (0 until 32).any { img[y * 32 + it] != 0 } } ?: 32 }.average()
        val quiet = top(0f); val loud = top(1f)
        assertTrue("flames in silence: $quiet", quiet < 31)
        assertTrue("higher with the bass: $quiet -> $loud", loud < quiet)
    }

    @Test
    fun noiseAndSmokeDriftAndUseTheWholeGradient() {
        for (id in listOf("noise2d", "smoke2d")) {
            val f = frames(id, 32, 16, 2.0)
            assertTrue("$id moves", !f[10].contentEquals(f.last()))
            assertTrue("$id has many colours", f.last().toSet().size > 30)
        }
    }
}

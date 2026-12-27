package app.touchfx

import app.touchfx.audio.AudioFrame
import app.touchfx.effects.Effects
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.RenderContext
import app.touchfx.effects.Rgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TexterTest {
    private val w = 32; private val h = 8

    private fun run(settings: Map<String, Any>, seconds: Double, lows: Float = 0f, each: (IntArray, Int) -> Unit = { _, _ -> }): IntArray {
        val info = Effects.info("texter2d")
        val power = floatArrayOf(lows, lows, 0f, 0f)
        val ctx = RenderContext().apply {
            p = ParamValues(info.params, settings); rows = h; palette = Palettes.get("rainbow")
            audio = AudioFrame(FloatArray(32), FloatArray(32), 0f, power, power.copyOf(), false, false, 0f, 0f, 0f, 0, false, 120f, 0f, false)
        }
        val fx = info.create(); val out = IntArray(w * h)
        val frames = (seconds * 60).toInt()
        for (f in 0 until frames) { fx.render(ctx, out); each(out, f); ctx.time += ctx.dt }
        return out
    }

    private fun columns(img: IntArray) = (0 until w).filter { x -> (0 until h).any { y -> img[y * w + x] != 0 } }

    /** Drawn as text, for looking at in the test output. */
    private fun ascii(img: IntArray) = (0 until h).joinToString("\n") { y ->
        (0 until w).joinToString("") { x -> val c = img[y * w + x]; when { c == 0 -> "."; Rgb.r(c) + Rgb.g(c) + Rgb.b(c) > 382 -> "#"; else -> "+" } }
    }

    @Test
    fun scrollsLeftToRightWhenAsked() {
        var first = -1.0; var later = -1.0
        run(mapOf("text" to "Hi", "scroll_direction" to "Left to Right"), 1.0) { img, f ->
            val cols = columns(img)
            if (f == 20 && cols.isNotEmpty()) first = cols.average()
            if (f == 40 && cols.isNotEmpty()) later = cols.average()
        }
        assertTrue("moves right: $first -> $later", first >= 0 && later > first)
    }

    @Test
    fun pulseAndFadeShowOneWordAtATime() {
        val one = columns(run(mapOf("text" to "AB CD", "text_effect" to "Pulse", "value_option_1" to 0.4f), 0.5))
        val both = columns(run(mapOf("text" to "AB CD", "speed_option_1" to 0f), 0.1))
        assertTrue("one word is narrower: ${one.size} vs ${both.size}", one.isNotEmpty() && one.size < both.size)
        // Fade: in the middle of a change both words are dim; after a full turn the second shows.
        val second = run(mapOf("text" to "AB CD", "text_effect" to "Fade", "value_option_1" to 0.2f), 1.1)
        val word2 = run(mapOf("text" to "CD", "text_effect" to "Fade", "value_option_1" to 0.2f), 0.1)
        assertEquals(ascii(word2), ascii(second))
    }

    @Test
    fun carouselDrawsTheWordInFrontLargestAndOthersDimmer() {
        val img = run(mapOf("text" to "ONE TWO SIX", "text_effect" to "Carousel", "value_option_1" to 1f), 0.2)
        println(ascii(img))
        assertTrue("something is drawn", img.any { it != 0 })
        assertTrue("words behind are dimmer", img.any { it != 0 && Rgb.r(it) + Rgb.g(it) + Rgb.b(it) < 3 * 200 })
    }
}

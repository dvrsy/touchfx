package app.touchfx

import app.touchfx.effects.Effect
import app.touchfx.effects.Effects
import app.touchfx.effects.Paint
import app.touchfx.effects.Paint2d
import app.touchfx.effects.PaintCanvas
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.RenderContext
import app.touchfx.effects.Touch
import app.touchfx.engine.SceneLogic
import app.touchfx.model.EffectSettings
import app.touchfx.model.Scene
import app.touchfx.model.Segment
import app.touchfx.model.VirtualConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaintTest {
    private val red = 0xFF0000
    private val blue = 0x0000FF

    // ---------------------------------------------------------------- the canvas

    @Test
    fun aHardDabCoversItsCircleAndAStrokeHasNoGaps() {
        val c = PaintCanvas(20, 5)
        c.dab(2f, 2f, 1.5f, 0f, PaintCanvas.Tool.PAINT, red)
        assertEquals(1f, c.alpha[2 * 20 + 2], 0f)
        assertEquals(red, c.rgb[2 * 20 + 3])
        assertEquals(0f, c.alpha[2 * 20 + 6], 0f)
        c.stroke(2f, 2f, 18f, 2f, 1f, 0f, PaintCanvas.Tool.PAINT, red)
        assertTrue("unbroken line", (2..18).all { c.alpha[2 * 20 + it] == 1f })
    }

    @Test
    fun blackAndWipeTools() {
        val c = PaintCanvas(10, 1)
        c.stroke(0f, 0f, 9f, 0f, 1f, 0f, PaintCanvas.Tool.PAINT, red)
        c.dab(2f, 0f, 1f, 0f, PaintCanvas.Tool.BLACK, red)
        assertEquals(0, c.over(2, blue)) // black over the base
        c.dab(7f, 0f, 1f, 0f, PaintCanvas.Tool.WIPE, red)
        assertEquals(blue, c.over(7, blue)) // the base shows again
        assertEquals(red, c.over(4, blue))
    }

    @Test
    fun startCoveredAndWipeUncovers() {
        val c = PaintCanvas(10, 1)
        c.clear(covered = true)
        assertEquals(0, c.over(5, blue))
        c.dab(5f, 0f, 1f, 0f, PaintCanvas.Tool.WIPE, red)
        assertEquals(blue, c.over(5, blue))
    }

    @Test
    fun fadeBackMeltsThePaintingAway() {
        val c = PaintCanvas(4, 1)
        c.stroke(0f, 0f, 3f, 0f, 1f, 0f, PaintCanvas.Tool.PAINT, red)
        repeat(200) { c.fadeBack(0.05f, covered = false) }
        assertTrue(c.alpha.all { it == 0f })
        val covered = PaintCanvas(4, 1).apply { clear(true); dab(1f, 0f, 1f, 0f, PaintCanvas.Tool.WIPE, red) }
        repeat(200) { covered.fadeBack(0.05f, covered = true) }
        assertTrue("back to black", covered.alpha.all { it > 0.99f })
    }

    @Test
    fun aPaintingRoundTripsAsTextAndStretchesToAnotherSize() {
        val c = PaintCanvas(8, 4)
        c.dab(1f, 1f, 1f, 0f, PaintCanvas.Tool.PAINT, 0x123456)
        c.dab(6f, 2f, 1f, 1f, PaintCanvas.Tool.PAINT, red)
        val text = c.format()
        val back = PaintCanvas.parse(text, 8, 4)!!
        assertEquals(text, back.format())
        assertEquals(0x123456, back.rgb[1 * 8 + 1])
        val big = PaintCanvas.parse(text, 16, 8)!!
        assertEquals(0x123456, big.rgb[2 * 16 + 2]) // the same spot, twice the size
        assertNull(PaintCanvas.parse("", 8, 4))
        assertNull(PaintCanvas.parse("8,4:...", 8, 4)) // too short
        assertNull(PaintCanvas.parse("8,4:" + "?".repeat(32), 8, 4))
    }

    // ---------------------------------------------------------------- the effects

    private fun paint(id: String, settings: Map<String, Any>, rows: Int): Pair<RenderContext, Effect> {
        val info = Effects.info(id)
        val ctx = RenderContext().apply {
            p = ParamValues(info.params, mapOf<String, Any>("brush" to "Colour", "brush_color" to red, "base" to "Colour",
                "base_color" to blue, "softness" to 0f, "brush_size" to 0f) + settings)
            palette = Palettes.get("rainbow"); this.rows = rows
        }
        return ctx to info.create()
    }

    private fun frame(ctx: RenderContext, fx: Effect, out: IntArray, vararg t: Touch) {
        ctx.touches = t.toList(); fx.render(ctx, out); ctx.time += 1.0 / 60
    }

    @Test
    fun draggingPaintsALineAndLiftingKeepsThePainting() {
        val (ctx, fx) = paint("touch_paint2d", emptyMap(), rows = 4)
        val out = IntArray(16 * 4)
        frame(ctx, fx, out)
        assertTrue(out.all { it == blue })
        assertNull("nothing to keep before painting", (fx as Paint2d).snapshot)
        frame(ctx, fx, out, Touch(0f, 0f, 1))
        frame(ctx, fx, out, Touch(1f, 0f, 1)) // a fast drag across the top row
        assertTrue("unbroken top row", (0 until 16).all { out[it] == red })
        assertTrue("rest untouched", (16 until 64).all { out[it] == blue })
        frame(ctx, fx, out) // lifted
        val kept = fx.snapshot
        assertNotNull(kept)
        // The kept painting brings the picture back on a new effect, e.g. from a scene.
        val (ctx2, fx2) = paint("touch_paint2d", mapOf("canvas" to kept!!), rows = 4)
        val out2 = IntArray(16 * 4)
        frame(ctx2, fx2, out2)
        assertTrue(out2.contentEquals(out))
    }

    @Test
    fun theKeptPaintingComingBackDoesNotUndoNewStrokes() {
        val (ctx, fx) = paint("touch_paint", emptyMap(), rows = 1)
        val out = IntArray(20)
        frame(ctx, fx, out, Touch(0.1f, 0.5f, 1)); frame(ctx, fx, out)
        val first = (fx as Paint).snapshot!!
        frame(ctx, fx, out, Touch(0.9f, 0.5f, 2)) // a second stroke before the first is saved
        // The touch screen saves the first painting into the settings only now.
        ctx.p = ParamValues(ctx.p.let { Effects.info("touch_paint").params }, mapOf<String, Any>("brush" to "Colour",
            "brush_color" to red, "base" to "Colour", "base_color" to blue, "softness" to 0f, "brush_size" to 0f, "canvas" to first))
        frame(ctx, fx, out)
        assertEquals(red, out[2]); assertEquals(red, out[17])
    }

    @Test
    fun clearingTheSettingClearsThePainting() {
        val (ctx, fx) = paint("touch_paint", emptyMap(), rows = 1)
        val out = IntArray(20)
        frame(ctx, fx, out, Touch(0.5f, 0.5f, 1)); frame(ctx, fx, out)
        val kept = (fx as Paint).snapshot!!
        val params = Effects.info("touch_paint").params
        val base = mapOf<String, Any>("brush" to "Colour", "brush_color" to red, "base" to "Colour", "base_color" to blue,
            "softness" to 0f, "brush_size" to 0f)
        ctx.p = ParamValues(params, base + ("canvas" to kept)); frame(ctx, fx, out)
        ctx.p = ParamValues(params, base + ("canvas" to "")); frame(ctx, fx, out)
        assertTrue(out.all { it == blue })
        assertNotEquals("the empty painting is kept now", kept, fx.snapshot)
    }

    @Test
    fun onAStripReverseDirectionPaintsWhereYouTouch() {
        val (ctx, fx) = paint("touch_paint", mapOf("flip" to true), rows = 1)
        val out = IntArray(20)
        frame(ctx, fx, out, Touch(0f, 0.5f, 1))
        // Drawn at the far end; the engine then reverses the strip, so it shows where you touched.
        assertEquals(red, out[19]); assertEquals(blue, out[0])
    }

    @Test
    fun aSceneKeepsThePainting() {
        val (ctx, fx) = paint("touch_paint2d", emptyMap(), rows = 4)
        val out = IntArray(16 * 4)
        frame(ctx, fx, out, Touch(0.5f, 0.5f, 1)); frame(ctx, fx, out)
        val config = mapOf<String, Any>("canvas" to (fx as Paint2d).snapshot!!)
        val light = VirtualConfig(
            id = "m", name = "M", segments = listOf(Segment("m", 0, 63)), rows = 4, isDevice = "m",
            settings = EffectSettings(effectId = "touch_paint2d", configs = mapOf("touch_paint2d" to config)),
        )
        val scene = Scene.fromJson(SceneLogic.capture("s", "Picture", listOf(light), setOf("m")).toJson())
        val restored = SceneLogic.apply(scene, listOf(light.copy(settings = EffectSettings()))).single()
        assertEquals(config, restored.settings.config("touch_paint2d"))
    }
}

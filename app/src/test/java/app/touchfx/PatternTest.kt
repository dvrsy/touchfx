package app.touchfx

import app.touchfx.audio.AudioFrame
import app.touchfx.effects.Effect
import app.touchfx.effects.Effects
import app.touchfx.effects.Hit
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.Pattern
import app.touchfx.effects.RenderContext
import app.touchfx.effects.SegmentChase
import app.touchfx.engine.PixelMapper
import app.touchfx.engine.SceneLogic
import app.touchfx.engine.VirtualLogic
import app.touchfx.model.DeviceConfig
import app.touchfx.model.DeviceKind
import app.touchfx.model.EffectSettings
import app.touchfx.model.Mapping
import app.touchfx.model.Scene
import app.touchfx.model.Segment
import app.touchfx.model.VirtualConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternTest {
    // ---------------------------------------------------------------- the pattern text

    @Test
    fun patternTextRoundTrips() {
        val text = "X..o|.X.X|o..."
        val p = Pattern.parse(text)
        assertEquals(4, p.steps)
        assertEquals(3, p.tracks.size)
        assertEquals(Hit.LOUD, p.hit(0, 0))
        assertEquals(Hit.SOFT, p.hit(0, 3))
        assertEquals(Hit.OFF, p.hit(1, 0))
        assertEquals(text, p.format())
        assertEquals(Pattern.DEFAULT, Pattern.parse(Pattern.DEFAULT).format())
    }

    @Test
    fun damagedTextIsReadAsWellAsPossible() {
        // Uneven rows are padded, odd characters are off, too many steps are cut to 16.
        val p = Pattern.parse(" xO?| X |" + "X".repeat(40))
        assertEquals(Pattern.MAX_STEPS, p.steps)
        assertEquals(listOf(Hit.LOUD, Hit.SOFT, Hit.OFF, Hit.OFF), p.tracks[0].take(4))
        assertEquals(Hit.LOUD, p.hit(1, 0))
        assertTrue(p.tracks.all { it.size == Pattern.MAX_STEPS })
        assertEquals(0, Pattern.parse("").tracks.size)
        assertEquals(Hit.OFF, Pattern.parse("").hit(3, 5))
    }

    @Test
    fun tapsCycleLoudSoftOff() {
        assertEquals(Hit.LOUD, Hit.OFF.next())
        assertEquals(Hit.SOFT, Hit.LOUD.next())
        assertEquals(Hit.OFF, Hit.SOFT.next())
    }

    @Test
    fun settingAStepAddsMissingTracks() {
        val p = Pattern.parse("X...").with(2, 1, Hit.SOFT)
        assertEquals("X...|....|.o..", p.format())
    }

    @Test
    fun stepCountChangesKeepTheBeginning() {
        val p = Pattern.parse("X..o|.X..")
        assertEquals("X.|.X", p.withSteps(2).format())
        assertEquals("X..o....|.X......", p.withSteps(8).format())
        assertEquals(Pattern.MAX_STEPS, p.withSteps(99).steps)
        assertEquals(1, p.withSteps(0).steps)
    }

    // ---------------------------------------------------------------- playing it

    private fun beat(count: Int, phase: Float = 0.1f, kick: Boolean = false) = AudioFrame(
        FloatArray(32), FloatArray(32), 0f, FloatArray(4), FloatArray(4), kick, false, 0f,
        phase, 0f, count, false, 120f, 0f, false,
    )

    private val threeDevices = PixelMapper.segmentIndex(
        VirtualConfig(id = "g", name = "G", segments = listOf(Segment("a", 0, 9), Segment("b", 0, 9), Segment("c", 0, 9))),
    )

    private fun chase(settings: Map<String, Any>): Pair<RenderContext, Effect> {
        val info = Effects.info("segment_chase")
        val ctx = RenderContext().apply {
            p = ParamValues(info.params, mapOf("mode" to "Pattern", "trail" to 0f, "one_color" to true, "color" to 0xFF0000) + settings)
            palette = Palettes.get("rainbow")
            segmentOf = threeDevices; segmentCount = 3
        }
        return ctx to info.create()
    }

    /** Red level (0..255) of each device after holding beat [b] for a while. */
    private fun levelsOnBeat(ctx: RenderContext, fx: Effect, b: Int, phase: Float = 0.1f): List<Int> {
        val out = IntArray(30)
        ctx.audio = beat(b, phase)
        repeat(30) { fx.render(ctx, out) }
        return (0 until 3).map { out[it * 10] shr 16 and 0xFF }
    }

    @Test
    fun eachStepLightsTheTracksWithAHitLoudOrSoft() {
        val (ctx, fx) = chase(mapOf("pattern" to "X.o.|.X..|X..X"))
        val soft = (255 * Pattern.SOFT_LEVEL).toInt()
        assertEquals(listOf(255, 0, 255), levelsOnBeat(ctx, fx, 0))
        assertEquals(listOf(0, 255, 0), levelsOnBeat(ctx, fx, 1))
        assertEquals(listOf(soft, 0, 0), levelsOnBeat(ctx, fx, 2))
        assertEquals(listOf(0, 0, 255), levelsOnBeat(ctx, fx, 3))
        // and round again
        assertEquals(listOf(255, 0, 255), levelsOnBeat(ctx, fx, 4))
        levelsOnBeat(ctx, fx, 5)
        assertEquals(1, (fx as SegmentChase).patternStep)
    }

    @Test
    fun speedSetsStepsPerBeat() {
        val (ctx, fx) = chase(mapOf("pattern" to "X.|.X", "speed" to "2 per beat"))
        assertEquals(listOf(255, 0, 0), levelsOnBeat(ctx, fx, 0, phase = 0.1f))
        assertEquals(listOf(0, 255, 0), levelsOnBeat(ctx, fx, 0, phase = 0.6f))
    }

    @Test
    fun tracksBeyondTheLightAreIgnoredAndMissingOnesStayDark() {
        val (ctx, fx) = chase(mapOf("pattern" to "X|X|X|X|X"))
        assertEquals(listOf(255, 255, 255), levelsOnBeat(ctx, fx, 0))
        val (ctx2, fx2) = chase(mapOf("pattern" to "X"))
        assertEquals(listOf(255, 0, 0), levelsOnBeat(ctx2, fx2, 0))
    }

    @Test
    fun aKickRunsOnePassThroughTheSteps() {
        // 120 BPM, cycle 1 beat = 0.5 s = 30 frames over 4 steps.
        val (ctx, fx) = chase(mapOf("pattern" to "X...|.X..|..XX", "step_on" to "Kick runs a cycle", "cycle_length" to 1f))
        val steps = List(40) { k ->
            ctx.audio = beat(0, kick = k == 0)
            fx.render(ctx, IntArray(30))
            ctx.time += 1.0 / 60
            (fx as SegmentChase).patternStep
        }
        assertEquals(listOf(0, 1, 2, 3), steps.take(30).distinct())
        assertEquals(-1, steps.last())
    }

    @Test
    fun otherModesReportNoPatternStep() {
        val (ctx, fx) = chase(mapOf("mode" to "Chase"))
        levelsOnBeat(ctx, fx, 1)
        assertEquals(-1, (fx as SegmentChase).patternStep)
    }

    // ---------------------------------------------------------------- tracks and saving

    private fun device(id: String, name: String) = DeviceConfig(id = id, name = name, kind = DeviceKind.WLED, host = "192.168.1.50", ledCount = 10)

    @Test
    fun tracksAreTheGroupsDevicesOrTheStripsParts() {
        val devices = listOf(device("a", "Shelf"), device("b", "TV"))
        val group = VirtualConfig(id = "g", name = "G", segments = listOf(Segment("a", 0, 4), Segment("b", 0, 9), Segment("a", 5, 9)))
        assertEquals(listOf("Shelf", "TV", "Shelf 2"), VirtualLogic.patternTracks(group, devices, parts = 4, mirror = false))
        // Copy shows the effect on every segment alike, and Mirror draws half the light: parts.
        assertEquals(4, VirtualLogic.patternTracks(group.copy(mapping = Mapping.COPY), devices, 4, false).size)
        assertEquals(listOf("Part 1", "Part 2"), VirtualLogic.patternTracks(group, devices, 2, mirror = true))
        val strip = VirtualLogic.autoVirtual(devices[0])
        assertEquals(listOf("Part 1", "Part 2", "Part 3"), VirtualLogic.patternTracks(strip, devices, 3, false))
    }

    @Test
    fun aSceneKeepsThePattern() {
        val config = mapOf<String, Any>("mode" to "Pattern", "pattern" to "X.o.|..X.")
        val light = VirtualConfig(
            id = "g", name = "G", segments = listOf(Segment("a", 0, 9)), isDevice = "a",
            settings = EffectSettings(effectId = "segment_chase", configs = mapOf("segment_chase" to config)),
        )
        val scene = SceneLogic.capture("s", "Drums", listOf(light), setOf("g"))
        val back = Scene.fromJson(scene.toJson())
        assertEquals("X.o.|..X.", back.entries.getValue("g").config!!["pattern"])
        val other = light.copy(settings = EffectSettings())
        assertEquals(config, SceneLogic.apply(back, listOf(other)).single().settings.config("segment_chase"))
    }

    @Test
    fun aPresetKeepsThePattern() {
        val config = mapOf<String, Any>("mode" to "Pattern", "pattern" to "X.o.|..X.", "trail" to 0.5)
        val preset = app.touchfx.effects.Preset("user:1", "Drums", "segment_chase", config, null)
        val back = app.touchfx.effects.Preset.fromJson(preset.toJson())
        val applied = back.applyTo(EffectSettings())
        assertEquals("segment_chase", applied.effectId)
        assertEquals(config, applied.config("segment_chase"))
    }
}

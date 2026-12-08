package app.touchfx.effects

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * What both Touch Plasmas share: the plasma's own clock (Speed, without jumps), the volume push
 * ("Music", smoothed volume, not the beat) and the centres that follow the fingers or the
 * recorded loop ([TouchFingers], [TouchCentres]).
 */
internal class PlasmaMotion {
    val centres = TouchCentres()
    private val fingers = TouchFingers()
    private var phase = 0.0
    private var push = 0f

    /** Advances one frame; returns the time value for the waves. */
    fun update(ctx: RenderContext): Float {
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.25f)
        centres.update(fingers.get(ctx), p, dt)
        phase += dt * (0.2 + 3.0 * p.f("speed"))
        val target = min(1f, ctx.audio.volume * 2f) * p.f("music")
        push += (target - push) * (1f - exp(-dt * 6f))
        return phase.toFloat()
    }

    /** Ring spacing (radians per pixel) for a light [size] pixels across. */
    fun rings(p: ParamValues, size: Float) = (0.5f + 5f * p.f("density")) * (1f + push) * 2f * PI.toFloat() / size
}

/**
 * Touch Plasma (not in LedFx): a flowing plasma whose rings spread from centres you move live
 * with your fingers on the light's touch screen; up to three fingers make as many centres whose
 * waves run through each other. The centres glide after the fingers ("Follow"); when you let go
 * they stay or drift ([TouchCentres]). It runs on its own clock, not on the beat; "Music" lets the
 * volume push the rings closer together. A recorded loop plays while no finger is down.
 */
class TouchPlasma2d : Effect2D() {
    private val motion = PlasmaMotion()

    /** The centres this frame, for tests: (x, y) as you see the light. */
    fun centres(): List<Touch> = List(motion.centres.count) { Touch(motion.centres.cx[it], motion.centres.cy[it]) }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val t = motion.update(ctx)
        val size = max(w, h).toFloat()
        val rings = motion.rings(p, size)
        val flow = p.f("flow")
        val wave = 2f * PI.toFloat() / size
        val c = motion.centres
        val px = FloatArray(c.count); val py = FloatArray(c.count)
        for (k in 0 until c.count) {
            val (ix, iy) = imagePoint(c.cx[k], c.cy[k])
            px[k] = ix * (w - 1); py[k] = iy * (h - 1)
        }
        val norm = flow + c.count
        for (y in 0 until h) for (x in 0 until w) {
            var v = flow * sin(x * wave + t) * cos(y * wave * 0.8f - t * 0.7f)
            for (k in 0 until c.count) v += sin(hypot(x - px[k], y - py[k]) * rings - t * 2f)
            img[y * w + x] = ctx.grad(((v / norm) + 1f) * 0.5f)
        }
    }

    companion object {
        const val MAX_CENTRES = TouchCentres.MAX
        const val SETTLE_SECONDS = TouchCentres.SETTLE_SECONDS
        val LET_GO = TouchCentres.LET_GO
    }
}

/**
 * Touch Plasma on a strip: the same plasma along the strip, its rings spreading both ways from
 * where your fingers are (only how far along the strip counts).
 */
class TouchPlasma : Effect() {
    private val motion = PlasmaMotion()

    /** The centres along the strip this frame (0..1), for tests. */
    fun centres(): List<Float> = List(motion.centres.count) { motion.centres.cx[it] }

    override fun render(ctx: RenderContext, out: IntArray) {
        val n = out.size
        if (n == 0) return
        val p = ctx.p
        val t = motion.update(ctx)
        val rings = motion.rings(p, n.toFloat())
        val flow = p.f("flow")
        val wave = 2f * PI.toFloat() / n
        val c = motion.centres
        // Fingers are where you see them; Reverse direction flips the strip after the effect.
        val flip = p.b("flip")
        val px = FloatArray(c.count) { k -> (if (flip) 1f - c.cx[k] else c.cx[k]) * (n - 1) }
        val norm = flow + c.count
        for (i in 0 until n) {
            var v = flow * sin(i * wave * 1.5f + t)
            for (k in 0 until c.count) v += sin(abs(i - px[k]) * rings - t * 2f)
            out[i] = ctx.grad(((v / norm) + 1f) * 0.5f)
        }
    }
}

/** Settings of both Touch Plasmas. */
internal fun touchPlasmaParams() = listOf(
    FloatParam("speed", "Speed", 0f, 1f, 0.3f),
    FloatParam("density", "Rings (density)", 0f, 1f, 0.35f),
    FloatParam("flow", "Background flow", 0f, 2f, 0.6f),
    FloatParam("follow", "Follow (how fast the centres catch up)", 0f, 1f, 0.4f),
    ChoiceParam("let_go", "When you let go", TouchCentres.LET_GO, "Drift"),
    FloatParam("music", "Music (volume packs the rings)", 0f, 1f, 0f),
    PathParam("path", "Recorded loop"),
)

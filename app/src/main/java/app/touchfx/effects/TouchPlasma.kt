package app.touchfx.effects

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A finger on a light's touch screen: [x] left → right and [y] top → bottom, both 0..1 of what you see. */
data class Touch(val x: Float, val y: Float)

/**
 * Touch Plasma (not in LedFx): a flowing plasma whose rings spread from centres you move live
 * with your fingers on the light's touch screen; up to [MAX_CENTRES] fingers make as many centres
 * whose waves run through each other. The centres glide after the fingers ("Follow"), also after
 * you let go, so a quick tap moves a centre to where you tapped. Then they stay there, or (Drift)
 * after [SETTLE_SECONDS] start to wander slowly around the light. It runs on its own clock,
 * not on the beat; "Music" optionally lets the volume push the rings closer together.
 *
 * A recorded finger path ([PlasmaPath], setting `path`) plays as a loop in time with the music
 * whenever no finger is down; touching takes over until you let go.
 */
class TouchPlasma2d : Effect2D() {
    /** Centres in the light as you see it (0..1), like [Touch]. */
    private val cx = FloatArray(MAX_CENTRES) { 0.5f }
    private val cy = FloatArray(MAX_CENTRES) { 0.5f }
    /** Where the fingers were last: the centres glide there. */
    private val tx = FloatArray(MAX_CENTRES) { 0.5f }
    private val ty = FloatArray(MAX_CENTRES) { 0.5f }
    private var count = 1
    /** Seconds since the last finger was lifted; drifting starts after [SETTLE_SECONDS]. */
    private var released = SETTLE_SECONDS.toDouble()
    private var phase = 0.0
    private var driftTime = 0.0
    private var push = 0f
    private var pathText: String? = null
    private var path: PlasmaPath? = null

    /** The centres this frame, for tests: (x, y) as you see the light. */
    fun centres(): List<Touch> = List(count) { Touch(cx[it], cy[it]) }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.25f)
        val text = p.s("path")
        if (text != pathText) { pathText = text; path = PlasmaPath.parse(text) }
        val fingers = ctx.touches.ifEmpty { path?.at(ctx.loopBeat) ?: emptyList() }
        moveCentres(fingers, p, dt)

        // The plasma's own clock: Speed changes how fast it flows, without a jump.
        phase += dt * (0.2 + 3.0 * p.f("speed"))
        val t = phase.toFloat()
        // Music: the volume (smoothed, not the beat) packs the rings closer.
        val target = min(1f, ctx.audio.volume * 2f) * p.f("music")
        push += (target - push) * (1f - exp(-dt * 6f))

        val size = max(w, h).toFloat()
        val rings = (0.5f + 5f * p.f("density")) * (1f + push) * 2f * PI.toFloat() / size
        val flow = p.f("flow")
        val wave = 2f * PI.toFloat() / size
        val px = FloatArray(count); val py = FloatArray(count)
        for (k in 0 until count) {
            val (ix, iy) = imagePoint(cx[k], cy[k])
            px[k] = ix * (w - 1); py[k] = iy * (h - 1)
        }
        val norm = flow + count
        for (y in 0 until h) for (x in 0 until w) {
            var v = flow * sin(x * wave + t) * cos(y * wave * 0.8f - t * 0.7f)
            for (k in 0 until count) v += sin(hypot(x - px[k], y - py[k]) * rings - t * 2f)
            img[y * w + x] = ctx.grad(((v / norm) + 1f) * 0.5f)
        }
    }

    private fun moveCentres(fingers: List<Touch>, p: ParamValues, dt: Float) {
        if (fingers.isNotEmpty()) {
            count = min(fingers.size, MAX_CENTRES)
            for (i in 0 until count) { tx[i] = fingers[i].x.coerceIn(0f, 1f); ty[i] = fingers[i].y.coerceIn(0f, 1f) }
            released = 0.0
            driftTime = 0.0
        } else {
            released += dt
        }
        if (fingers.isNotEmpty() || released < SETTLE_SECONDS || p.s("let_go") != "Drift") {
            // Glide after the fingers, or to where they were last.
            val k = 1f - exp(-dt * (1f + 24f * p.f("follow")))
            for (i in 0 until count) { cx[i] += (tx[i] - cx[i]) * k; cy[i] += (ty[i] - cy[i]) * k }
            return
        }
        // Drift: each centre slowly follows its own looping path around the light.
        driftTime += dt
        val k = 1f - exp(-dt * 0.4f)
        val d = driftTime.toFloat()
        for (i in 0 until count) {
            val gx = 0.5f + 0.38f * sin(d * (0.11f + 0.04f * i) + i * 2.1f)
            val gy = 0.5f + 0.38f * cos(d * (0.083f + 0.03f * i) + i * 1.3f)
            cx[i] += (gx - cx[i]) * k
            cy[i] += (gy - cy[i]) * k
        }
    }

    companion object {
        const val MAX_CENTRES = 3
        /** After letting go, the centres settle where the fingers were for this long before drifting. */
        const val SETTLE_SECONDS = 1f
        val LET_GO = listOf("Drift", "Stay")
    }
}

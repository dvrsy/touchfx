package app.touchfx.effects

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * A finger on a light's touch screen: [x] left → right and [y] top → bottom, both 0..1 of what
 * you see; [id] stays the same while the finger is down.
 */
data class Touch(val x: Float, val y: Float, val id: Long = 0)

/**
 * The fingers a touch effect follows this frame: the ones on the touch screen, or, while none is
 * down, the recorded loop (setting `path`, see [PlasmaPath]) at the loop beat.
 */
class TouchFingers {
    private var pathText: String? = null
    private var path: PlasmaPath? = null

    fun get(ctx: RenderContext): List<Touch> {
        if (ctx.touches.isNotEmpty()) return ctx.touches
        val text = ctx.p.s("path")
        if (text != pathText) { pathText = text; path = PlasmaPath.parse(text) }
        return path?.at(ctx.loopBeat) ?: emptyList()
    }
}

/**
 * Follows each finger by its id from frame to frame: where it was, how fast it moves (smoothed,
 * in light widths / heights per second), and which fingers were lifted this frame.
 */
class FingerTracker {
    class Finger(val id: Long, var x: Float, var y: Float) {
        /** Where the finger was the frame before (the same as x, y on its first frame). */
        var px = x; var py = y
        var vx = 0f; var vy = 0f
        /** True on the frame the finger came down. */
        var isNew = true
    }

    private val byId = LinkedHashMap<Long, Finger>()
    val down: Collection<Finger> get() = byId.values
    /** Fingers lifted this frame, with their last position and speed. */
    val lifted = ArrayList<Finger>()

    fun update(fingers: List<Touch>, dt: Float) {
        lifted.clear()
        val ids = HashSet<Long>()
        for (t in fingers) {
            ids += t.id
            val f = byId[t.id]
            if (f == null) { byId[t.id] = Finger(t.id, t.x, t.y); continue }
            f.isNew = false
            f.px = f.x; f.py = f.y
            f.x = t.x; f.y = t.y
            if (dt > 0f) {
                // Smoothed over a few frames, so one uneven frame doesn't make a jump.
                f.vx = f.vx * 0.5f + (f.x - f.px) / dt * 0.5f
                f.vy = f.vy * 0.5f + (f.y - f.py) / dt * 0.5f
            }
        }
        val it = byId.values.iterator()
        while (it.hasNext()) { val f = it.next(); if (f.id !in ids) { lifted += f; it.remove() } }
    }
}

/**
 * Up to [MAX] centres (0..1 as you see the light) that glide after the fingers ("follow"), also
 * after you let go, so a quick tap moves one to where you tapped. Then they stay there, or
 * ("let_go" = Drift) after [SETTLE_SECONDS] wander slowly around the light. Used by Touch Plasma.
 */
class TouchCentres {
    val cx = FloatArray(MAX) { 0.5f }
    val cy = FloatArray(MAX) { 0.5f }
    private val tx = FloatArray(MAX) { 0.5f }
    private val ty = FloatArray(MAX) { 0.5f }
    var count = 1; private set
    private var released = SETTLE_SECONDS.toDouble()
    private var driftTime = 0.0

    fun update(fingers: List<Touch>, p: ParamValues, dt: Float) {
        if (fingers.isNotEmpty()) {
            count = min(fingers.size, MAX)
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
        const val MAX = 3
        /** After letting go, the centres settle where the fingers were for this long before drifting. */
        const val SETTLE_SECONDS = 1f
        val LET_GO = listOf("Drift", "Stay")
    }
}

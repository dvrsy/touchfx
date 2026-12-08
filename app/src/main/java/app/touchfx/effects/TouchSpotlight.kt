package app.touchfx.effects

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max

/**
 * Touch Spotlight (not in LedFx): the matrix stays dark (or dimmed, "Background") except soft
 * circles of light under your fingers on the light's touch screen, which show another effect
 * running underneath (chosen like Blend's, with the light's own settings for it). When you let go
 * a circle fades out or stays where it was.
 *
 * Works on the light's pixels as the touch screen shows them, so it needs no rotation of its own;
 * the effect underneath turns as it is set to.
 */
class TouchSpotlight : Effect() {
    private class Spot(var x: Float, var y: Float, var level: Float, val id: Long?)

    private val spots = ArrayList<Spot>()
    private val tracker = FingerTracker()
    private val fingers = TouchFingers()
    private val children = ChildEffects()

    /** The circles' brightness, for tests. */
    fun levels(): List<Float> = spots.map { it.level }

    override fun render(ctx: RenderContext, out: IntArray) {
        val n = out.size
        if (n == 0) return
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.25f)
        val ids = ChildEffects.usable(p.s("effect"), ctx.rows > 1)
        val under = if (ids.isEmpty()) null else children.render(ctx, ids, n)[ids[0]]

        // ---- circles: one per finger; a lifted one fades out (or stays)
        tracker.update(fingers.get(ctx), dt)
        for (f in tracker.lifted) spots.firstOrNull { it.id == f.id }?.let { s -> spots.remove(s); spots += Spot(s.x, s.y, s.level, null) }
        for (f in tracker.down) {
            val s = spots.firstOrNull { it.id == f.id } ?: Spot(f.x, f.y, 0f, f.id).also { spots += it }
            s.x = f.x; s.y = f.y
            s.level = 1f
        }
        val stay = p.s("let_go") == "Stay"
        val fade = exp(-dt / (0.1f + 3f * p.f("fade")))
        val it = spots.iterator()
        while (it.hasNext()) {
            val s = it.next()
            if (s.id == null && !stay) { s.level *= fade; if (s.level < 0.01f) it.remove() }
        }
        while (spots.size > MAX_SPOTS) spots.removeAt(0)

        // ---- the light: the effect underneath, as bright as the circles make it
        val rows = ctx.rows.coerceIn(1, n)
        val w = max(1, n / rows)
        val size = max(w, rows).toFloat()
        val radius = 0.5f + p.f("radius") * size * 0.4f
        val hard = (1f - p.f("softness")) * radius
        val background = p.f("background")
        val flip = p.b("flip")
        for (i in 0 until n) {
            val x = (i % w).toFloat(); val y = (i / w).toFloat()
            var light = background
            for (s in spots) {
                val sx = (if (rows == 1 && flip) 1f - s.x else s.x) * (w - 1)
                val d = hypot(x - sx, y - s.y * (rows - 1))
                val l = when {
                    d <= hard -> 1f
                    d >= radius -> 0f
                    else -> 1f - (d - hard) / (radius - hard)
                } * s.level
                if (l > light) light = l
            }
            out[i] = if (under == null || light <= 0f) 0 else Rgb.scale(under[i], light)
        }
    }

    companion object {
        const val MAX_SPOTS = 8
        val LET_GO = listOf("Fade out", "Stay")
    }
}

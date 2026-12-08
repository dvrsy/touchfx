package app.touchfx.effects

import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Ink (not in LedFx): coloured ink in a slowly swirling liquid. Dragging a finger on the light's
 * touch screen pushes the liquid and pours in colour, which curls, stretches and mixes; a
 * wandering drop ("Idle ink") keeps it going when nobody touches, and kicks can stir it ("Music").
 *
 * A small fluid simulation on the matrix grid (after Jos Stam's "Stable Fluids"): the push and
 * the ink are carried along by the flow, and the flow is kept free of sources and sinks so it
 * swirls instead of spreading out.
 */
class Ink2d : Effect2D() {
    private var w = 0; private var h = 0
    private var u = FloatArray(0); private var v = FloatArray(0)
    private var u0 = FloatArray(0); private var v0 = FloatArray(0)
    private var r = FloatArray(0); private var g = FloatArray(0); private var b = FloatArray(0)
    private var tmp = FloatArray(0)
    private var pressure = FloatArray(0); private var div = FloatArray(0)
    private val tracker = FingerTracker()
    private val fingers = TouchFingers()
    private var time = 0.0

    private fun resize(nw: Int, nh: Int) {
        w = nw; h = nh
        val n = w * h
        u = FloatArray(n); v = FloatArray(n); u0 = FloatArray(n); v0 = FloatArray(n)
        r = FloatArray(n); g = FloatArray(n); b = FloatArray(n); tmp = FloatArray(n)
        pressure = FloatArray(n); div = FloatArray(n)
    }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        if (w != this.w || h != this.h) resize(w, h)
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.1f)
        time += dt
        val size = max(w, h).toFloat()
        val radius = 0.6f + p.f("brush_size") * size * 0.12f
        val t = time.toFloat()

        // ---- a gentle current, so the ink always moves a little
        val current = p.f("current") * size * 0.25f
        if (current > 0f) for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            u[i] += dt * current * sin(y * 6.283f / h * 0.5f + t * 0.31f) * 0.6f
            v[i] += dt * current * cos(x * 6.283f / size + t * 0.23f) * 0.6f
        }

        // ---- fingers push the liquid the way they move and pour in ink
        tracker.update(fingers.get(ctx), dt)
        val push = 0.6f + 2.4f * p.f("push")
        for (f in tracker.down) {
            val (ix, iy) = imagePoint(f.x, f.y)
            // The finger's motion in image pixels per second (through rotation and flips).
            val (ax, ay) = imagePoint(f.x + f.vx * 0.05f, f.y + f.vy * 0.05f)
            val vx = (ax - ix) * (w - 1) / 0.05f
            val vy = (ay - iy) * (h - 1) / 0.05f
            splash(ix * (w - 1), iy * (h - 1), radius, vx * push, vy * push, ctx.gradWrap(f.id * 0.29f + t * 0.05f), dt * 6f)
        }

        // ---- idle ink: a drop wandering around, when nobody touches
        if (tracker.down.isEmpty() && p.b("idle")) {
            val x = (0.5f + 0.4f * sin(t * 0.37f)) * (w - 1)
            val y = (0.5f + 0.4f * sin(t * 0.53f + 1f)) * (h - 1)
            val dx = 0.4f * 0.37f * cos(t * 0.37f) * (w - 1); val dy = 0.4f * 0.53f * cos(t * 0.53f + 1f) * (h - 1)
            splash(x, y, radius, dx * 2f, dy * 2f, ctx.gradWrap(t * 0.04f), dt * 2f)
        }

        // ---- music: a kick stirs the liquid somewhere
        val music = p.f("music")
        if (music > 0f && ctx.audio.beat) {
            val x = FxRandom.source.nextFloat() * (w - 1); val y = FxRandom.source.nextFloat() * (h - 1)
            val a = FxRandom.source.nextFloat() * 6.283f
            val s = size * 4f * music
            splash(x, y, radius * 1.5f, cos(a) * s, sin(a) * s, ctx.gradWrap(FxRandom.source.nextFloat()), music)
        }

        // ---- the flow carries itself and the ink; it stays swirly (no sources or sinks)
        project()
        advect(u, u0, dt); advect(v, v0, dt)
        u0.copyInto(u); v0.copyInto(v)
        project()
        advect(r, tmp, dt); tmp.copyInto(r)
        advect(g, tmp, dt); tmp.copyInto(g)
        advect(b, tmp, dt); tmp.copyInto(b)
        val keepFlow = exp(-dt * 0.6f)
        val keepInk = exp(-dt * (0.05f + 1.5f * p.f("fade")))
        for (i in u.indices) {
            u[i] *= keepFlow; v[i] *= keepFlow
            r[i] *= keepInk; g[i] *= keepInk; b[i] *= keepInk
        }

        for (i in img.indices) img[i] = Rgb.of(min(255f, r[i]).toInt(), min(255f, g[i]).toInt(), min(255f, b[i]).toInt())
    }

    /** Pushes the liquid by ([fx], [fy]) pixels per second around ([cx], [cy]) and adds ink. */
    private fun splash(cx: Float, cy: Float, radius: Float, fx: Float, fy: Float, color: Int, amount: Float) {
        val x0 = max(0, floor(cx - radius).toInt()); val x1 = min(w - 1, (cx + radius).toInt() + 1)
        val y0 = max(0, floor(cy - radius).toInt()); val y1 = min(h - 1, (cy + radius).toInt() + 1)
        val a = amount.coerceIn(0f, 1f)
        for (y in y0..y1) for (x in x0..x1) {
            val d = hypot(x - cx, y - cy)
            if (d > radius) continue
            val k = 1f - d / radius
            val i = y * w + x
            u[i] += (fx - u[i]) * k * 0.5f; v[i] += (fy - v[i]) * k * 0.5f
            r[i] += (Rgb.r(color) - r[i]) * k * a
            g[i] += (Rgb.g(color) - g[i]) * k * a
            b[i] += (Rgb.b(color) - b[i]) * k * a
        }
    }

    /** Moves [src] along the flow by [dt] seconds into [dst] (looking back along the flow). */
    private fun advect(src: FloatArray, dst: FloatArray, dt: Float) {
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val sx = (x - u[i] * dt).coerceIn(0f, (w - 1).toFloat())
            val sy = (y - v[i] * dt).coerceIn(0f, (h - 1).toFloat())
            val x0 = sx.toInt(); val y0 = sy.toInt()
            val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1)
            val fx = sx - x0; val fy = sy - y0
            dst[i] = (src[y0 * w + x0] * (1 - fx) + src[y0 * w + x1] * fx) * (1 - fy) +
                (src[y1 * w + x0] * (1 - fx) + src[y1 * w + x1] * fx) * fy
        }
    }

    /** Removes the part of the flow that spreads out or gathers in, leaving the swirls. */
    private fun project() {
        fun at(a: FloatArray, x: Int, y: Int) = a[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
        for (y in 0 until h) for (x in 0 until w) {
            div[y * w + x] = -0.5f * (at(u, x + 1, y) - at(u, x - 1, y) + at(v, x, y + 1) - at(v, x, y - 1))
            pressure[y * w + x] = 0f
        }
        repeat(PRESSURE_STEPS) {
            for (y in 0 until h) for (x in 0 until w) {
                pressure[y * w + x] = (div[y * w + x] + at(pressure, x - 1, y) + at(pressure, x + 1, y) +
                    at(pressure, x, y - 1) + at(pressure, x, y + 1)) / 4f
            }
        }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            u[i] -= 0.5f * (at(pressure, x + 1, y) - at(pressure, x - 1, y))
            v[i] -= 0.5f * (at(pressure, x, y + 1) - at(pressure, x, y - 1))
            // Walls: nothing flows out at the edges.
            if (x == 0 || x == w - 1) u[i] = 0f
            if (y == 0 || y == h - 1) v[i] = 0f
        }
    }

    companion object {
        private const val PRESSURE_STEPS = 12
    }
}

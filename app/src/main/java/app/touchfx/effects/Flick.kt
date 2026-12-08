package app.touchfx.effects

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * Flick (not in LedFx): swipe along the strip on the light's touch screen and a comet shoots off
 * the way you swiped, as fast as your finger; a tap without moving makes a flash. Comets slow down
 * ("Slowing"), and at the ends bounce, come round the other end, or run out. Kicks can throw comets
 * in from the ends ("Comets on kicks"). While your finger is down a dot shows where it is.
 */
class Flick : Effect() {
    private class Comet(var pos: Float, var vel: Float, val color: Int, var life: Float)
    private class Flash(val pos: Float, val color: Int, var life: Float)

    private val comets = ArrayList<Comet>()
    private val flashes = ArrayList<Flash>()
    private val tracker = FingerTracker()
    private val fingers = TouchFingers()

    /** Comets as (position, speed) along the strip (0..1, strip lengths per second), for tests. */
    fun comets(): List<Pair<Float, Float>> = comets.map { it.pos to it.vel }

    override fun render(ctx: RenderContext, out: IntArray) {
        val n = out.size
        if (n == 0) return
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.1f)
        // Positions are as you see the strip; Reverse direction flips the strip after the effect.
        val flip = p.b("flip")
        fun seen(x: Float) = if (flip) 1f - x else x

        tracker.update(fingers.get(ctx), dt)
        val throwBy = 0.4f + 1.6f * p.f("speed")
        for (f in tracker.lifted) {
            val v = f.vx * (if (flip) -1f else 1f)
            if (abs(v) > MIN_FLICK) launch(seen(f.x), v * throwBy, ctx.grad(seen(f.x)))
            else flashes += Flash(seen(f.x), ctx.grad(seen(f.x)), 1f)
        }
        if (p.b("music_comets") && ctx.audio.beat) {
            val fromLeft = FxRandom.source.nextBoolean()
            val v = (0.4f + FxRandom.source.nextFloat() * 0.8f) * throwBy
            launch(if (fromLeft) 0f else 1f, if (fromLeft) v else -v, ctx.gradWrap(FxRandom.source.nextFloat()))
        }

        // ---- move
        val ends = p.s("ends")
        val slow = exp(-dt * 2.5f * p.f("slowing"))
        val fade = dt * (0.15f + 1.2f * p.f("fade"))
        val it = comets.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.pos += c.vel * dt
            c.vel *= slow
            c.life -= fade
            when (ends) {
                "Bounce" -> {
                    if (c.pos < 0f) { c.pos = -c.pos; c.vel = -c.vel }
                    if (c.pos > 1f) { c.pos = 2f - c.pos; c.vel = -c.vel }
                }
                "Come round" -> c.pos = ((c.pos % 1f) + 1f) % 1f
            }
            val gone = c.life <= 0f || abs(c.vel) < 0.01f ||
                (ends == "Run out" && (c.pos < -0.3f || c.pos > 1.3f))
            if (gone) it.remove()
        }
        val fi = flashes.iterator()
        while (fi.hasNext()) { val f = fi.next(); f.life -= dt * 2.5f; if (f.life <= 0f) fi.remove() }

        // ---- draw: each comet a bright head with a tail behind it, as long as it is fast
        out.fill(0)
        val tail = 0.02f + 0.25f * p.f("tail")
        for (c in comets) {
            val len = max(1.5f / n, tail * min(1f, abs(c.vel)))
            val dir = sign(c.vel)
            val head = c.pos * (n - 1)
            val tailPx = len * (n - 1)
            val lo = (head - tailPx - 1).toInt(); val hi = (head + tailPx + 1).toInt()
            for (k in lo..hi) {
                val behind = (head - k) * dir // > 0 behind the head
                val level = when {
                    behind < -1f -> 0f
                    behind < 0f -> 1f + behind // the head's front edge
                    behind <= tailPx -> 1f - behind / max(1f, tailPx)
                    else -> 0f
                }
                if (level <= 0f) continue
                val i = when (ends) { "Come round" -> Math.floorMod(k, n); else -> k }
                if (i in 0 until n) out[i] = Rgb.add(out[i], Rgb.scale(c.color, level * min(1f, c.life)))
            }
        }
        val width = max(1f, n * 0.03f)
        for (f in flashes) {
            val cx = f.pos * (n - 1)
            for (k in (cx - width).toInt()..(cx + width).toInt() + 1) {
                if (k !in 0 until n) continue
                val level = (1f - abs(k - cx) / width).coerceAtLeast(0f) * f.life
                out[k] = Rgb.add(out[k], Rgb.scale(f.color, level))
            }
        }
        // Where the fingers are now.
        for (f in tracker.down) {
            val k = (seen(f.x) * (n - 1)).toInt()
            if (k in 0 until n) out[k] = Rgb.add(out[k], Rgb.scale(ctx.grad(seen(f.x)), 0.7f))
        }
    }

    private fun launch(pos: Float, vel: Float, color: Int) {
        if (comets.size >= MAX_COMETS) comets.removeAt(0)
        comets += Comet(pos.coerceIn(0f, 1f), vel, color, 1f)
    }

    companion object {
        /** Slower than this (strip lengths per second) a lifted finger makes a flash, not a comet. */
        const val MIN_FLICK = 0.25f
        const val MAX_COMETS = 16
        val ENDS = listOf("Bounce", "Come round", "Run out")
    }
}

package app.touchfx.effects

import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Lava Lamp 2d (not in LedFx): soft blobs of wax that are heated at the bottom, rise, cool at the
 * top and sink again, melting into each other on the way. Touching the light's touch screen heats
 * the blobs under your finger, so they swell and rise from there; the bass can heat the whole lamp
 * ("Music"). Colours come from the palette: the glow around the wax from its start, hot wax from
 * its end.
 *
 * The blobs live in the picture as you see it (up is up), as 0..1 positions, and are drawn as
 * metaballs: their fields add up, and where the sum passes 1 there is wax.
 */
class LavaLamp2d : Effect2D() {
    private class Blob(var x: Float, var y: Float, var vx: Float, var vy: Float, var heat: Float, val seed: Float)

    private val blobs = ArrayList<Blob>()
    private val tracker = FingerTracker()
    private val fingers = TouchFingers()
    private var time = 0.0

    /** Blobs' heat (0..1), for tests. */
    fun heats(): List<Float> = blobs.map { it.heat }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.1f)
        time += dt
        val count = p.i("blobs").coerceIn(1, 16)
        while (blobs.size < count) {
            val r = FxRandom.source
            blobs += Blob(r.nextFloat(), 0.3f + 0.7f * r.nextFloat(), 0f, 0f, r.nextFloat(), r.nextFloat() * 100f)
        }
        while (blobs.size > count) blobs.removeAt(blobs.size - 1)

        // ---- fingers: where they are as you see the light, in the picture's 0..1
        tracker.update(fingers.get(ctx), dt)
        val touches = tracker.down.map { imagePoint(it.x, it.y) }

        // ---- warming, cooling, rising and sinking
        val speed = 0.15f + 0.85f * p.f("speed")
        val bass = min(1f, ctx.audio.lows) * p.f("music")
        val reach = 0.12f + 0.25f * p.f("blob_size")
        for (bl in blobs) {
            // Heat from the bottom, cooling at the top, a little from the bass.
            val warm = if (bl.y > 0.75f) 0.6f else 0f
            val cool = if (bl.y < 0.3f) 0.5f else 0.08f
            bl.heat += dt * speed * (warm - cool * bl.heat + bass * 0.8f)
            for ((tx, ty) in touches) {
                val d = hypot(bl.x - tx, bl.y - ty)
                if (d < reach * 1.5f) {
                    bl.heat += dt * 2.5f * (1f - d / (reach * 1.5f))
                    bl.vx += (tx - bl.x) * dt * 2f // drawn a little towards the finger
                }
            }
            bl.heat = bl.heat.coerceIn(0f, 1f)
            // Hot wax rises (y goes up the picture towards 0), cold wax sinks.
            bl.vy += dt * speed * (0.45f - bl.heat) * 0.9f
            bl.vx += dt * speed * sin(time.toFloat() * 0.4f + bl.seed) * 0.05f
            val keep = exp(-dt * 1.5f)
            bl.vx *= keep; bl.vy *= keep
            bl.x += bl.vx * dt; bl.y += bl.vy * dt
            if (bl.x < 0.05f) { bl.x = 0.05f; bl.vx = -bl.vx * 0.3f }
            if (bl.x > 0.95f) { bl.x = 0.95f; bl.vx = -bl.vx * 0.3f }
            if (bl.y < 0.02f) { bl.y = 0.02f; bl.vy = 0f }
            if (bl.y > 0.98f) { bl.y = 0.98f; bl.vy = 0f }
        }

        // ---- draw: the blobs' fields add up; wax where the sum passes 1
        val aspect = w.toFloat() / max(1, h)
        val glow = p.f("glow")
        val bg = Rgb.scale(ctx.grad(0f), glow * 0.5f)
        for (y in 0 until h) for (x in 0 until w) {
            val u = x.toFloat() / max(1, w - 1)
            val v = y.toFloat() / max(1, h - 1)
            var field = 0f
            var heat = 0f
            for (bl in blobs) {
                // Blobs are round on the light: distances in heights, whatever its shape.
                val dx = (u - bl.x) * aspect; val dy = v - bl.y
                val r = reach * (0.7f + 0.6f * bl.heat)
                val f = r * r / (dx * dx + dy * dy + 1e-4f)
                field += f; heat += f * bl.heat
            }
            val wax = ((field - 0.6f) / 0.8f).coerceIn(0f, 1f)
            val hot = if (field > 0f) heat / field else 0f
            val c = ctx.grad(0.25f + 0.75f * hot)
            img[y * w + x] = Rgb.lerp(bg, c, wax * wax * (3f - 2f * wax))
        }
    }
}

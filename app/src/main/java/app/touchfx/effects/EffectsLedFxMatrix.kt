package app.touchfx.effects

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// LedFx matrix effects ported after TouchFx 0.4 (LedFx 2.2): Waterfall, Bleep.

/** Mean (or with [loudest], max) of each of [parts] equal parts of [values] (LedFx volume_of_parts). */
internal fun volumeOfParts(values: FloatArray, parts: Int, loudest: Boolean): FloatArray {
    val n = values.size
    return FloatArray(parts) { b ->
        val from = b * n / parts; val to = max(from + 1, (b + 1) * n / parts).coerceAtMost(n)
        if (from >= n) 0f else if (loudest) (from until to).maxOf { values[it] }
        else (from until to).sumOf { values[it].toDouble() }.toFloat() / (to - from)
    }
}

/**
 * LedFx Waterfall: each band's colour comes from the gradient by its volume, drawn as a new row at
 * the top (or the middle) and falling to the edge in `drop_secs`; `fade_out` darkens it as it
 * falls.
 */
class Waterfall2d : Effect2D() {
    private var history = IntArray(0)
    private var hw = 0; private var hh = 0
    private var remainder = 0f
    private var mel = FloatArray(0)

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        if (hw != w || hh != h) { history = IntArray(w * h); hw = w; hh = h; remainder = 0f }
        if (mel.size != w * h) mel = FloatArray(w * h)
        ctx.audio.melbank(mel)
        for (i in mel.indices) mel[i] = mel[i].coerceIn(0f, 1f)
        val bands = min(p.i("bands"), w * h).coerceAtLeast(1)
        val volumes = volumeOfParts(mel, bands, p.b("max_vs_mean"))
        val center = p.b("center")
        val half = max(1, h / 2); val odd = h % 2 == 1

        // Scroll by whole rows as the time passes; after a pause at most a full picture.
        var tick = p.f("drop_secs") / h
        if (center) tick *= 2
        val total = ctx.dt + remainder
        val ticks = (total / tick).toInt()
        remainder = total - ticks * tick
        repeat(min(ticks, h)) {
            if (center) {
                if (!((odd && h < 3) || (!odd && h < 4))) {
                    // Bottom half moves down, top half up.
                    for (y in h - 1 downTo half + 1) System.arraycopy(history, (y - 1) * w, history, y * w, w)
                    val topEnd = if (odd) half + 1 else half
                    for (y in 0 until topEnd - 1) System.arraycopy(history, (y + 1) * w, history, y * w, w)
                }
            } else if (h >= 2) {
                System.arraycopy(history, 0, history, w, w * (h - 1))
            }
        }
        for (b in 0 until bands) {
            val start = (w / bands.toFloat() * b).toInt()
            val end = max(start, (w / bands.toFloat() * (b + 1)).toInt() - 1).coerceAtMost(w - 1)
            val c = ctx.grad(volumes[b])
            for (x in start..end) {
                if (center) {
                    history[half.coerceAtMost(h - 1) * w + x] = c
                    if (!odd) history[(half - 1) * w + x] = c
                } else history[x] = c
            }
        }
        val fade = p.f("fade_out")
        for (y in 0 until h) {
            val f = if (fade <= 0f) 1f else if (center) max(0f, 1 - abs(y - half).toFloat() / half * fade * 2)
                else max(0f, 1 - y.toFloat() / half * fade)
            for (x in 0 until w) img[y * w + x] = if (f >= 1f) history[y * w + x] else Rgb.scale(history[y * w + x], f)
        }
    }
}

/**
 * LedFx Bleep: a graph of how loud a frequency range was, newest on the left, scrolling across
 * in `scroll_time`. Drawn as points, lines or filled, from the top or (mirrored) from the middle,
 * coloured by the gradient along the time or, with `grad_power`, by loudness.
 */
class Bleep : Effect2D() {
    private var amplitudes = FloatArray(1)
    private var progress = 0f

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val points = p.i("points").coerceIn(2, 64)
        if (amplitudes.size != points) amplitudes = amplitudes.copyOf(points)
        val stepTime = p.f("scroll_time") / points
        progress += ctx.dt
        val power = ctx.audio.power(p.s("frequency_range"))
        // After a pause at most one full graph of steps.
        var steps = 0
        while (progress > stepTime && steps < points) {
            progress -= stepTime; steps++
            System.arraycopy(amplitudes, 0, amplitudes, 1, points - 1)
            amplitudes[0] = power
        }
        if (progress > stepTime) progress %= stepTime

        val mirror = p.b("mirror_effect")
        val mask = BooleanArray(w * h)
        fun px(k: Int) = (k.toFloat() / (points - 1) * (w - 1)).roundToInt()
        fun py(v: Float) = (v.coerceIn(0f, 1f) * (h - 1)).roundToInt()
        val top = IntArray(points); val bot = IntArray(points)
        for (k in 0 until points) {
            if (mirror) { top[k] = py(0.5f + amplitudes[k] / 2); bot[k] = py(0.5f - amplitudes[k] / 2) }
            else top[k] = py(-0.5f + amplitudes[k])
        }
        fun dot(x: Int, y: Int) { if (x in 0 until w && y in 0 until h) mask[y * w + x] = true }
        val size = p.i("size").coerceIn(1, 8)
        fun line(x0: Int, y0: Int, x1: Int, y1: Int) {
            // Bresenham with a square brush of the line width.
            var x = x0; var y = y0
            val dx = abs(x1 - x0); val dy = -abs(y1 - y0)
            val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
            var err = dx + dy
            val r0 = -(size - 1) / 2; val r1 = size / 2
            while (true) {
                for (oy in r0..r1) for (ox in r0..r1) dot(x + ox, y + oy)
                if (x == x1 && y == y1) break
                val e2 = 2 * err
                if (e2 >= dy) { err += dy; x += sx }
                if (e2 <= dx) { err += dx; y += sy }
            }
        }
        fun column(x: Int, ya: Int, yb: Int) { for (y in min(ya, yb)..max(ya, yb)) dot(x, y) }
        when (p.s("draw")) {
            "Points" -> for (k in 0 until points) { dot(px(k), top[k]); if (mirror) dot(px(k), bot[k]) }
            "Fill" -> for (k in 0 until points - 1) {
                // A filled quad between two points: fill each column between the edges.
                val xa = px(k); val xb = px(k + 1)
                for (x in xa..xb) {
                    val t = if (xb == xa) 0f else (x - xa).toFloat() / (xb - xa)
                    val yt = (top[k] + (top[k + 1] - top[k]) * t).roundToInt()
                    val yb = if (mirror) (bot[k] + (bot[k + 1] - bot[k]) * t).roundToInt() else 0
                    column(x, yb, yt)
                }
            }
            else -> for (k in 0 until points - 1) {
                line(px(k), top[k], px(k + 1), top[k + 1])
                if (mirror) line(px(k), bot[k], px(k + 1), bot[k + 1])
            }
        }

        val byPower = p.b("grad_power")
        for (y in 0 until h) for (x in 0 until w) {
            if (!mask[y * w + x]) continue
            val t = if (byPower) {
                if (mirror) {
                    val halfRows = if (h % 2 == 0) h / 2 else h / 2 + 1
                    val k = if (y < halfRows) y else h - 1 - y
                    if (halfRows <= 1) 1f else 1f - k.toFloat() / (halfRows - 1)
                } else posOf(y, h)
            } else posOf(x, w)
            img[y * w + x] = ctx.grad(t)
        }
    }
}

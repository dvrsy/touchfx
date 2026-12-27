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

// ---------------------------------------------------------------- Digital Rain

/**
 * LedFx Digital Rain: code lines fall down the matrix with fading tails; a line runs from top
 * to bottom in `run_seconds`, faster with the lows, mids or highs (one each, by its place), and
 * its white head pulses with the beat. Up to `count` × width lines, `add_speed` new ones a second.
 */
class DigitalRain2d : Effect2D() {
    private class Line(val nx: Float, val color: Int, val offset: Float, val speed: Float) {
        var ny = 0f
        val impulseIndex = (offset * 3).toInt().coerceIn(0, 2)
    }
    private val lines = ArrayList<Line>()
    private var lastAdded = 0f
    private val filters = Array(3) { ExpFilter(0.01f, 0.99f) }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val mult = p.f("multiplier")
        val a = ctx.audio
        val powers = floatArrayOf(a.lowsPower(false), a.midsPower(false), a.highPower(false))
        val impulse = FloatArray(3) { k -> filters[k].alphaDecay = p.f("impulse_decay"); filters[k].update(powers[k] * mult) }
        val count = max(1, (p.f("count") * w).toInt())
        val segments = max(2, p.i("tail_segments"))
        val fades = FloatArray(segments) { 1f - it / (segments - 1f) }
        val lineWidth = max(1, (w * p.i("width") / 100f).toInt())
        val tailPixels = (h * p.i("tail") / 100f).toInt() - lineWidth
        val segment = if (tailPixels > 0) tailPixels.toFloat() / segments else 0f
        val tail = p.i("tail") / 100f
        val addEvery = 1f / p.f("add_speed")

        lastAdded += ctx.dt
        while (lastAdded >= addEvery) {
            lastAdded -= addEvery
            if (lines.size < count) {
                val r = FxRandom.source.nextFloat()
                lines += Line(FxRandom.source.nextFloat(), ctx.grad(r), r, 0.1f + r * 0.9f)
            }
        }
        val run = p.f("run_seconds")
        lines.removeAll { line ->
            line.ny += ctx.dt / run * (1 + impulse[line.impulseIndex]) * line.speed
            line.ny > 1 + tail
        }
        fun vline(x: Int, ya: Int, yb: Int, c: Int) {
            val x0 = x - (lineWidth - 1) / 2
            for (xx in x0 until x0 + lineWidth) if (xx in 0 until w)
                for (y in min(ya, yb)..max(ya, yb)) if (y in 0 until h) img[y * w + xx] = c
        }
        for (line in lines) {
            val x = (line.nx * w).toInt(); val y = (line.ny * h).toInt()
            if (segment > 0f) for (i in 0 until segments) {
                val yStart = (y - (lineWidth - 1) - segment * i).toInt()
                val yEnd = (yStart - segment).toInt()
                vline(x, yStart, yEnd, Rgb.scale(line.color, fades[i]))
            }
            val roll = frac(a.beatPhase + line.offset)
            val head = (255 * (0.5f + roll * 0.5f)).toInt()
            vline(x, y, y - (lineWidth - 1), Rgb.of(head, head, head))
        }
    }
}

// ---------------------------------------------------------------- Game of Life

/**
 * LedFx Game of Life: Conway's rules on a wrapped board, stepping `base_game_speed` times a second
 * at the loudest (slower with quieter sound), a glider, blinker, toad or beacon on each kick, and
 * a new board when it dies or repeats. Young cells are green, old ones white; cells that just died
 * glow red and go dark.
 */
class GameOfLife2d : Effect2D() {
    private companion object {
        const val DEPTH = 5
        val LIVE = intArrayOf(0x00B400, 0x00FF00, 0xFFFFFF, 0xC8C8C8, 0x969696, 0x646464)
        val DEAD = intArrayOf(0xB40000, 0x780000, 0x3C0000, 0x1E0000, 0x0F0000, 0x000000)
    }
    private var bw = 0; private var bh = 0
    private var board = BooleanArray(0)
    private val history = ArrayDeque<BooleanArray>()
    private var lastStep = Double.NaN
    private var lastHealth = Double.NaN
    private val impulse = ExpFilter(0.05f, 0.99f)

    private fun randomBoard() = BooleanArray(bw * bh) { FxRandom.source.nextBoolean() }
    private fun emptyHistory() { history.clear(); repeat(DEPTH) { history.addLast(BooleanArray(bw * bh)) } }

    private fun step() {
        history.addLast(board.copyOf()); while (history.size > DEPTH) history.removeFirst()
        val next = BooleanArray(bw * bh)
        for (y in 0 until bh) for (x in 0 until bw) {
            var nb = 0
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                if (board[Math.floorMod(y + dy, bh) * bw + Math.floorMod(x + dx, bw)]) nb++
            }
            val i = y * bw + x
            next[i] = nb == 3 || (board[i] && nb == 2)
        }
        board = next
    }

    private fun place(shape: Array<IntArray>) {
        val sh = shape.size; val sw = shape[0].size
        if (bh - sh < 0 || bw - sw < 0) return
        val r0 = FxRandom.source.nextInt(max(1, bh - sh)); val c0 = FxRandom.source.nextInt(max(1, bw - sw))
        for (r in 0 until sh) for (c in 0 until sw) board[(r0 + r) * bw + c0 + c] = shape[r][c] == 1
    }

    private fun addEntity() = when (FxRandom.source.nextInt(4)) {
        0 -> place(arrayOf(intArrayOf(0, 0, 1), intArrayOf(1, 0, 1), intArrayOf(0, 1, 1)))
        1 -> place(arrayOf(intArrayOf(1, 1, 1)))
        2 -> place(arrayOf(intArrayOf(0, 1, 1, 1), intArrayOf(1, 1, 1, 0)))
        else -> place(arrayOf(intArrayOf(1, 1, 0, 0), intArrayOf(1, 1, 0, 0), intArrayOf(0, 0, 1, 1), intArrayOf(0, 0, 1, 1)))
    }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val now = ctx.time
        if (w != bw || h != bh) { bw = w; bh = h; board = randomBoard(); emptyHistory() }
        if (lastStep.isNaN()) { lastStep = now; lastHealth = now }
        if (p.b("beat_inject") && ctx.audio.beat && min(w, h) > 4) addEntity()
        val decay = p.f("impulse_decay")
        impulse.alphaDecay = decay
        val imp = if (decay <= 0.01f) 1f else impulse.update(ctx.audio.power(p.s("frequency_range")))

        val checks = p.s("health_checks")
        if (checks != "None" && now - lastHealth >= p.i("health_check_interval")) {
            val list = history.toList()
            var renew = false
            if ((checks == "All" || checks == "Dead") && list.size >= 2 && list[list.size - 2].contentEquals(list.last())) renew = true
            if (!renew && (checks == "All" || checks == "Oscillating") && list.size >= 5) {
                val last = list.last()
                if (list.subList(list.size - 5, list.size - 1).any { it.contentEquals(last) }) renew = true
            }
            if (renew) { emptyHistory(); board = randomBoard() }
            lastHealth = now
        }
        if (imp > 0f) {
            val late = now - lastStep - 1.0 / imp / p.i("base_game_speed")
            if (late >= 0) { step(); lastStep = now - min(late, ctx.dt.toDouble()) }
        }
        for (i in 0 until w * h) {
            var alive = 0
            for (b in history) if (b[i]) alive++
            val dead = history.size - alive
            img[i] = if (board[i]) LIVE[alive.coerceAtMost(5)] else if (dead < 5) DEAD[dead] else 0
        }
    }
}

// ---------------------------------------------------------------- Flame

/**
 * LedFx Flame: particles in three colours (lows, mids, highs) rise from the bottom, change hue and
 * fade over their life, and sway and rise higher the louder their band is; then a box blur. A
 * band set to black makes no flames.
 */
class Flame2d : Effect2D() {
    private class Particle(var x: Float, var y: Float, var age: Float, val life: Float, val vy: Float, val size: Int, val phase: Float)
    private val groups = Array(3) { ArrayList<Particle>() }
    private val spawnAcc = FloatArray(3)
    private var r = FloatArray(0); private var g = FloatArray(0); private var b = FloatArray(0)

    private fun hsv(c: Int): FloatArray {
        val rr = Rgb.r(c).toFloat(); val gg = Rgb.g(c).toFloat(); val bb = Rgb.b(c).toFloat()
        val mx = max(rr, max(gg, bb)); val mn = min(rr, min(gg, bb)); val d = mx - mn
        val hue = when {
            d == 0f -> 0f
            mx == rr -> ((gg - bb) / d).let { if (it < 0) it + 6 else it } / 6
            mx == gg -> ((bb - rr) / d + 2) / 6
            else -> ((rr - gg) / d + 4) / 6
        }
        return floatArrayOf(hue, if (mx == 0f) 0f else d / mx, mx)
    }

    private fun hsvToRgb(hh: Float, s: Float, v: Float): FloatArray {
        val h6 = frac(hh) * 6; val i = h6.toInt() % 6; val f = h6 - h6.toInt()
        val p = v * (1 - s); val q = v * (1 - s * f); val t = v * (1 - s * (1 - f))
        return when (i) { 0 -> floatArrayOf(v, t, p); 1 -> floatArrayOf(q, v, p); 2 -> floatArrayOf(p, v, t)
            3 -> floatArrayOf(p, q, v); 4 -> floatArrayOf(t, p, v); else -> floatArrayOf(v, p, q) }
    }

    private fun boxBlur(a: FloatArray, w: Int, h: Int, rad: Int) {
        // As LedFx: a window of 2r along each axis, ends repeated.
        val tmp = FloatArray(max(w, h) + 2 * rad + 1)
        for (y in 0 until h) {
            var acc = 0f; tmp[0] = 0f
            for (k in 0 until w + 2 * rad) { acc += a[y * w + (k - rad).coerceIn(0, w - 1)]; tmp[k + 1] = acc }
            for (x in 0 until w) a[y * w + x] = (tmp[x + 2 * rad + 1] - tmp[x + 1]) / (2 * rad)
        }
        for (x in 0 until w) {
            var acc = 0f; tmp[0] = 0f
            for (k in 0 until h + 2 * rad) { acc += a[(k - rad).coerceIn(0, h - 1) * w + x]; tmp[k + 1] = acc }
            for (y in 0 until h) a[y * w + x] = (tmp[y + 2 * rad + 1] - tmp[y + 1]) / (2 * rad)
        }
    }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        if (r.size != w * h) { r = FloatArray(w * h); g = FloatArray(w * h); b = FloatArray(w * h) } else { r.fill(0f); g.fill(0f); b.fill(0f) }
        val dt = ctx.dt
        val a = ctx.audio
        val powers = floatArrayOf(a.lowsPower(), a.midsPower(), a.highPower())
        val colors = intArrayOf(p.color("low_band"), p.color("mid_band"), p.color("high_band"))
        val heightScale = kotlin.math.sqrt(h / 64f)
        val wobbleAmp = max(1f, 0.05f * w)
        val rnd = FxRandom.source
        for (k in 0..2) {
            val (hb, sb, vb) = hsv(colors[k]).let { Triple(it[0], it[1], it[2]) }
            if (vb == 0f) continue
            val list = groups[k]
            list.removeAll { pt ->
                pt.age += dt; pt.y -= h / pt.vy * dt
                val cutoff = pt.phase / (2 * kotlin.math.PI.toFloat()) * (h * 0.4f)
                !(pt.age < pt.life && pt.y >= cutoff)
            }
            spawnAcc[k] += w * p.f("spawn_rate") * dt * 4f * heightScale
            val spawn = spawnAcc[k].toInt(); spawnAcc[k] -= spawn
            repeat(min(spawn, 4096 - list.size)) {
                list += Particle(rnd.nextInt(w).toFloat(), h - 1f, 0f, 2f + rnd.nextFloat() * 2f,
                    1f / (p.f("velocity") * (0.5f + rnd.nextFloat() * 0.7f)), 1 + rnd.nextInt(3), rnd.nextFloat() * 2 * kotlin.math.PI.toFloat())
            }
            val scaled = (powers[k] - 0.3f) * p.f("intensity") * 2f
            val wobble = wobbleAmp * (1 + scaled * 2)
            val scale = 1 + scaled
            for (pt in list) {
                val t = pt.age / pt.life
                val rgb = hsvToRgb(hb * (1 - t), sb * (1 - 0.5f * t), vb * (1 - t * t))
                val xi = kotlin.math.round(pt.x + wobble * kotlin.math.sin(t * 10 + pt.phase)).toInt()
                val yi = kotlin.math.round(h - (h - pt.y) * scale).toInt()
                if (xi !in 0 until w || yi !in 0 until h) continue
                for (o in -3..3) {
                    if (kotlin.math.abs(o) > pt.size) continue
                    val x = xi + o
                    if (x !in 0 until w) continue
                    val i = yi * w + x
                    r[i] += rgb[0]; g[i] += rgb[1]; b[i] += rgb[2]
                }
            }
        }
        val rad = p.i("blur_amount")
        if (rad > 0) { boxBlur(r, w, h, rad); boxBlur(g, w, h, rad); boxBlur(b, w, h, rad) }
        for (i in 0 until w * h) img[i] = Rgb.of(r[i].toInt().coerceIn(0, 255), g[i].toInt().coerceIn(0, 255), b[i].toInt().coerceIn(0, 255))
    }
}

// ---------------------------------------------------------------- Noise and Smoke

/**
 * LedFx Noise and Smoke: a flat slice of 3D OpenSimplex2 noise ([FastNoise]) drifts through the
 * noise and zooms out with the bass, mapped to the gradient. The slice keeps its shape on any
 * matrix (its longer side covers `zoom`). Noise blends each frame with the last by `intensity`;
 * Smoke uses four octaves of FBm and no blending.
 */
class Noise2d(private val smoke: Boolean) : Effect2D() {
    private val noise = if (smoke) FastNoise(frequency = 0.6f, octaves = 4) else FastNoise(frequency = 0.6f)
    private var nx = Float.NaN; private var ny = 0f; private var nz = 0f
    private val lows = ExpFilter(0.06f, 0.99f)
    private var last = FloatArray(0)

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        if (nx.isNaN()) { nx = FxRandom.source.nextFloat(); ny = FxRandom.source.nextFloat(); nz = FxRandom.source.nextFloat() }
        lows.alphaDecay = p.f("impulse_decay")
        val impulse = lows.update(ctx.audio.lowsPower(false) * p.f("multiplier"))
        val mov = 0.5f * p.f("speed") * ctx.dt
        nx += mov; nz += mov
        if (h > 1) ny += mov
        val span = p.f("zoom") * (1 + impulse)
        val step = span / max(w, h)
        val stretch = p.f("stretch")
        if (last.size != w * h) last = FloatArray(0)
        val kept = if (smoke || last.isEmpty()) 0f else Math.pow(min(250, p.i("intensity")) / 255.0, ctx.dt * 60.0).toFloat()
        val field = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val v = noise.get(nx + step * (x - (w - 1) / 2f), ny + step * (y - (h - 1) / 2f), nz)
            val i = y * w + x
            field[i] = if (kept > 0f) kept * last[i] + (1 - kept) * v else v
            img[i] = ctx.grad(((field[i] * stretch + 1) / 2).coerceIn(0f, 1f))
        }
        last = field
    }
}

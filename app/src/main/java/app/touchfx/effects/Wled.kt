/*
 * Effects ported from WLED (https://github.com/wled/WLED, wled00/FX.cpp and helpers).
 * WLED: Copyright (c) 2016-present Christian Schwinne and individual WLED contributors,
 * licensed under the EUPL v. 1.2 or later; included here under the GPL-3.0 via the EUPL's
 * compatibility clause. The beat and ease functions derive from FastLED (MIT licence).
 * Each effect below names its original authors as WLED credits them.
 */
package app.touchfx.effects

import app.touchfx.audio.AudioAnalyzer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ====================================================================== WLED / FastLED maths

/** WLED's integer maths with its 8/16-bit wraparound (wled_math.cpp, util.cpp, FastLED). */
internal object WledMath {
    /** 16-bit sine: theta 0..65535 -> -32767..32767 (Bhaskara approximation, as WLED). */
    fun sin16(theta: Int): Int {
        var th = theta and 0xFFFF
        var sign = 1
        if (th > 0x7FFF) { th = 0xFFFF - th; sign = -1 }
        val precal = th.toLong() * (0x7FFF - th)
        val num = precal * (4 * 0x7FFF)
        val den = 1342095361L - precal
        return (num / den).toInt() * sign
    }

    fun sin8(theta: Int): Int = minOf(sin16((theta and 0xFF) * 257) + 0x7FFF + 128, 0xFFFF) shr 8
    fun cos8(theta: Int): Int = sin8(theta + 64)

    fun scale8(i: Int, scale: Int): Int = ((i and 0xFF) * (1 + (scale and 0xFF))) shr 8
    fun scale16(i: Int, scale: Int): Int = (((i and 0xFFFF).toLong() * ((scale and 0xFFFF) + 1)) shr 16).toInt()

    fun beat88(bpm88: Int, nowMs: Long, timebase: Long = 0): Int = ((((nowMs - timebase) * bpm88 * 280) shr 16) and 0xFFFF).toInt()
    fun beat16(bpm: Int, nowMs: Long, timebase: Long = 0): Int = beat88(if (bpm < 256) bpm shl 8 else bpm, nowMs, timebase)
    fun beat8(bpm: Int, nowMs: Long, timebase: Long = 0): Int = beat16(bpm, nowMs, timebase) shr 8

    fun beatsin8(bpm: Int, nowMs: Long, lowest: Int = 0, highest: Int = 255, timebase: Long = 0, phase: Int = 0): Int {
        val s = sin8(beat8(bpm, nowMs, timebase) + phase)
        return (lowest + scale8(s, (highest - lowest) and 0xFF)) and 0xFF
    }

    fun beatsin16(bpm: Int, nowMs: Long, lowest: Int = 0, highest: Int = 65535, timebase: Long = 0, phase: Int = 0): Int {
        val s = (sin16(beat16(bpm, nowMs, timebase) + phase) + 32768) and 0xFFFF
        return (lowest + scale16(s, (highest - lowest) and 0xFFFF)) and 0xFFFF
    }

    fun ease8InOutCubic(i: Int): Int {
        val v = i and 0xFF
        return (v * v * ((3 shl 8) - (v shl 1))) shr 16
    }

    /** WLED's fast atan2 approximation (radians). */
    fun atan2(y: Float, x: Float): Float {
        val ay = abs(y); val ax = abs(x)
        var r = (ax - ay) / (ay + ax + 1e-10f)
        var angle: Float
        if (x < 0) { r = -r; angle = (PI / 2 + PI / 4).toFloat() } else angle = (PI / 2 - PI / 4).toFloat()
        angle += (0.1963f * r * r - 0.9817f) * r
        return if (y < 0f) -angle else angle
    }

    /** FastLED random8(lo, hi): lo until hi (hi exclusive). */
    fun random8(lo: Int, hi: Int): Int = if (hi <= lo) lo else lo + FxRandom.source.nextInt(hi - lo)

    // ---- WLED's Perlin noise (util.cpp), 3D, 16-bit result. Coordinates are uint32 bit patterns.
    private fun grad(h: Int) = (h and 0x03) - 2

    private fun gradient3D(x0: Int, dx: Int, y0: Int, dy: Int, z0: Int, dz: Int): Int {
        var h = (x0 * 0x27D4EB2D) xor (y0 * 0xB5297A4D.toInt()) xor (z0 * 0x1B56C4E9)
        h = h xor (h ushr 15)
        h *= 0x92C3412B.toInt()
        h = h xor (h ushr 13)
        return ((grad(h) * dx + grad(h ushr 2) * dy + grad(h ushr 3) * dz) * 85) shr 9
    }

    private fun smoothstep(t: Int): Int {
        val tsq = (t.toLong() * t) shr 16
        val factor = (3L shl 16) - (t.toLong() shl 1)
        return ((tsq * factor) shr 18).toInt()
    }

    private fun lerp(a: Int, b: Int, t: Int): Int = a + (((b - a).toLong() * t) shr 14).toInt()

    private fun gradient2D(x0: Int, dx: Int, y0: Int, dy: Int): Int {
        var h = (x0 * 0x27D4EB2D) xor (y0 * 0xB5297A4D.toInt())
        h = h xor (h ushr 15)
        h *= 0x92C3412B.toInt()
        h = h xor (h ushr 13)
        return (grad(h) * dx + grad(h ushr 1) * dy) shr 2
    }

    private fun perlin2DRaw(x: Int, y: Int, is16bit: Boolean): Int {
        val x0 = x ushr 16; val y0 = y ushr 16
        var x1 = x0 + 1; var y1 = y0 + 1
        if (is16bit) { x1 = x1 and 0xFF; y1 = y1 and 0xFF }
        val dx0 = x and 0xFFFF; val dy0 = y and 0xFFFF
        val dx1 = dx0 - 0x10000; val dy1 = dy0 - 0x10000
        val g00 = gradient2D(x0, dx0, y0, dy0)
        val g10 = gradient2D(x1, dx1, y0, dy0)
        val g01 = gradient2D(x0, dx0, y1, dy1)
        val g11 = gradient2D(x1, dx1, y1, dy1)
        val tx = smoothstep(dx0); val ty = smoothstep(dy0)
        return lerp(lerp(g00, g10, tx), lerp(g01, g11, tx), ty)
    }

    private fun perlin3DRaw(x: Int, y: Int, z: Int, is16bit: Boolean = false): Int {
        val x0 = x ushr 16; val y0 = y ushr 16; val z0 = z ushr 16
        var x1 = x0 + 1; var y1 = y0 + 1; var z1 = z0 + 1
        if (is16bit) { x1 = x1 and 0xFF; y1 = y1 and 0xFF; z1 = z1 and 0xFF }
        val dx0 = x and 0xFFFF; val dy0 = y and 0xFFFF; val dz0 = z and 0xFFFF
        val dx1 = dx0 - 0x10000; val dy1 = dy0 - 0x10000; val dz1 = dz0 - 0x10000
        val g000 = gradient3D(x0, dx0, y0, dy0, z0, dz0)
        val g001 = gradient3D(x0, dx0, y0, dy0, z1, dz1)
        val g010 = gradient3D(x0, dx0, y1, dy1, z0, dz0)
        val g011 = gradient3D(x0, dx0, y1, dy1, z1, dz1)
        val g100 = gradient3D(x1, dx1, y0, dy0, z0, dz0)
        val g101 = gradient3D(x1, dx1, y0, dy0, z1, dz1)
        val g110 = gradient3D(x1, dx1, y1, dy1, z0, dz0)
        val g111 = gradient3D(x1, dx1, y1, dy1, z1, dz1)
        val tx = smoothstep(dx0); val ty = smoothstep(dy0); val tz = smoothstep(dz0)
        val nx0 = lerp(g000, g100, tx); val nx1 = lerp(g010, g110, tx)
        val nx2 = lerp(g001, g101, tx); val nx3 = lerp(g011, g111, tx)
        return lerp(lerp(nx0, nx1, ty), lerp(nx2, nx3, ty), tz)
    }

    fun perlin16(x: Int, y: Int, z: Int): Int = ((((perlin3DRaw(x, y, z) * 1731) shr 10) + 33147)).coerceIn(0, 0xFFFF)

    /** WLED perlin8 (inoise8) in 2D: coordinates are uint16, result 0..255. */
    fun perlin8(x: Int, y: Int): Int =
        ((((perlin2DRaw((x and 0xFFFF) shl 8, (y and 0xFFFF) shl 8, true) * 1620) shr 10) + 32771) shr 8).coerceIn(0, 255)

    /** WLED perlin8 (inoise8) in 3D. */
    fun perlin8(x: Int, y: Int, z: Int): Int =
        ((((perlin3DRaw((x and 0xFFFF) shl 8, (y and 0xFFFF) shl 8, (z and 0xFFFF) shl 8, true) * 2015) shr 10) + 33168) shr 8).coerceIn(0, 255)

    /** Arduino map() in whole numbers. */
    fun map(x: Int, inMin: Int, inMax: Int, outMin: Int, outMax: Int): Int =
        if (inMax == inMin) outMin else (x - inMin) * (outMax - outMin) / (inMax - inMin) + outMin

    fun lerp16by8(a: Int, b: Int, frac: Int): Int = a + (((b - a) * (frac + 1)) shr 8)

    fun qsub8(a: Int, b: Int): Int = maxOf(0, a - b)

    /** FastLED HeatColor: black, red, yellow, white. */
    fun heatColor(temperature: Int): Int {
        val t = temperature.coerceIn(0, 255)
        val t192 = ((t * 191) shr 8) + (if (t > 0) 1 else 0)
        val ramp = (t192 and 0x3F) shl 2
        return when {
            t192 and 0x80 != 0 -> Rgb.of(255, 255, ramp)
            t192 and 0x40 != 0 -> Rgb.of(255, ramp, 0)
            else -> Rgb.of(ramp, 0, 0)
        }
    }

    /** FastLED ColorFromPalette on a 16-colour palette with LINEARBLEND. */
    fun palette16(entries: IntArray, index: Int, bri: Int = 255): Int {
        val i = index and 0xFF
        val hi = i shr 4; val lo = i and 0x0F
        val a = entries[hi]; val b = entries[(hi + 1) and 15]
        val c = Rgb.lerp(a, b, lo / 16f)
        return if (bri >= 255) c else WledEffect.scale(c, bri)
    }

    /** CHSV with 8-bit hue, saturation and value. */
    fun hsv8(h: Int, s: Int, v: Int): Int = Rgb.hsv((h and 0xFF) / 256f, s / 255f, v / 255f)

    /** The 8-bit hue of a colour (rgb2hsv). */
    fun hue8(r: Int, g: Int, b: Int): Int {
        val mx = maxOf(r, g, b); val mn = minOf(r, g, b); val d = mx - mn
        if (d == 0) return 0
        val h = when (mx) {
            r -> ((g - b).toFloat() / d).let { if (it < 0) it + 6 else it }
            g -> (b - r).toFloat() / d + 2
            else -> (r - g).toFloat() / d + 4
        }
        return (h / 6f * 256f).toInt() and 0xFF
    }
}

// ====================================================================== segment emulation

/**
 * What a WLED effect sees as its segment: a persistent pixel buffer (WLED effects draw on the
 * previous frame), the sliders, time, the palette and audio. Effects run at WLED's default
 * 42 frames per second, so per-frame fades and movements keep WLED's pace.
 */
internal abstract class WledEffect {
    var w = 0; var h = 0
    var px = IntArray(0)
    /** Milliseconds, like WLED's strip.now. */
    var now = 0L
    /** Frames since the effect started or the size changed (SEGENV.call). */
    var call = 0L
    lateinit var ctx: RenderContext
    private var acc = TICK
    private var kickLatch = false

    // Audio, as WLED's audio-reactive usermod provides it.
    /** Smoothed volume 0..255 (volumeSmth). */
    var volumeSmth = 0f
    /** A peak (kick) since the last WLED frame (samplePeak). */
    var samplePeak = false
    /** Loudest frequency in Hz (FFT_MajorPeak). */
    var majorPeakHz = 1f

    val len get() = w * h
    val speed get() = ctx.p.i("speed")
    val intensity get() = ctx.p.i("intensity")
    val custom1 get() = ctx.p.i("custom1")
    val custom2 get() = ctx.p.i("custom2")
    val custom3 get() = ctx.p.i("custom3")
    val check1 get() = ctx.p.b("check1")
    val check2 get() = ctx.p.b("check2")
    val check3 get() = ctx.p.b("check3")
    /** A check box as 0 or 1, as WLED effects use them in sums. */
    fun Boolean.n() = if (this) 1 else 0

    /** One WLED frame. */
    abstract fun frame()
    /** Called when the size changes (and at the start). */
    open fun reset() {}

    fun run(c: RenderContext, width: Int, height: Int, out: IntArray) {
        ctx = c
        if (width != w || height != h) {
            w = width; h = height
            px = IntArray(w * h); call = 0; acc = TICK
            reset()
        }
        if (c.audio.beat) kickLatch = true
        acc += c.dt
        var n = 0
        while (acc >= TICK && n < 3) {
            acc -= TICK; n++
            now = (c.time * 1000).toLong()
            volumeSmth = c.audio.volume * 255f
            samplePeak = kickLatch; kickLatch = false
            majorPeakHz = majorPeak(c.audio.bands)
            frame()
            call++
        }
        if (acc > TICK) acc = TICK // don't pile up after a stall
        px.copyInto(out, 0, 0, minOf(px.size, out.size))
    }

    private fun majorPeak(bands: FloatArray): Float {
        var best = 0
        for (b in bands.indices) if (bands[b] > bands[best]) best = b
        return if (bands[best] < 0.05f) 1f else AudioAnalyzer.bandCenterHz(best)
    }

    // ---- drawing (WLED Segment API)
    fun set(i: Int, c: Int) { if (i in px.indices) px[i] = c }
    fun setXY(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) px[y * w + x] = c }
    fun addXY(x: Int, y: Int, c: Int) { if (x in 0 until w && y in 0 until h) px[y * w + x] = add(px[y * w + x], c) }
    fun fill(c: Int) = px.fill(c)
    fun getXY(x: Int, y: Int): Int = if (x in 0 until w && y in 0 until h) px[y * w + x] else 0
    fun fadeXY(x: Int, y: Int, f: Int) { if (x in 0 until w && y in 0 until h) px[y * w + x] = scale(px[y * w + x], f) }

    /** Anti-aliased pixel at 8.8 fixed-point x, y (wu_pixel by u/sutaburosu), added to what is there. */
    fun wuPixel(x: Int, y: Int, c: Int) {
        val xx = x and 0xFF; val yy = y and 0xFF; val ix = 255 - xx; val iy = 255 - yy
        val wu = intArrayOf(wuWeight(ix, iy), wuWeight(xx, iy), wuWeight(ix, yy), wuWeight(xx, yy))
        for (i in 0..3) {
            val f = wu[i]
            addXY((x shr 8) + (i and 1), (y shr 8) + ((i shr 1) and 1),
                Rgb.of((Rgb.r(c) * f) shr 8, (Rgb.g(c) * f) shr 8, (Rgb.b(c) * f) shr 8))
        }
    }
    private fun wuWeight(a: Int, b: Int) = ((a * b + a + b) shr 8) and 0xFF

    /** Shift the picture by [delta] pixels along x; the uncovered edge keeps what it had. */
    fun moveX(delta: Int) {
        val ad = abs(delta)
        if (ad == 0 || ad >= w) return
        val start = if (delta < 0) ad else 0
        val stop = w - ad
        val nd = if (delta > 0) delta else 0
        val row = IntArray(w)
        for (y in 0 until h) {
            for (x in 0 until stop) row[x] = px[y * w + x + nd]
            for (x in 0 until stop) px[y * w + x + start] = row[x]
        }
    }

    fun moveY(delta: Int) {
        val ad = abs(delta)
        if (ad == 0 || ad >= h) return
        val start = if (delta < 0) ad else 0
        val stop = h - ad
        val nd = if (delta > 0) delta else 0
        val col = IntArray(h)
        for (x in 0 until w) {
            for (y in 0 until stop) col[y] = px[(y + nd) * w + x]
            for (y in 0 until stop) px[(y + start) * w + x] = col[y]
        }
    }

    /** WLED move(): 0 left, 1 left-up, 2 up, 3 right-up, 4 right, 5 right-down, 6 down, 7 left-down. */
    fun move(dir: Int, d: Int) = when (dir) {
        0 -> moveX(d); 1 -> { moveX(d); moveY(d) }; 2 -> moveY(d); 3 -> { moveX(-d); moveY(d) }
        4 -> moveX(-d); 5 -> { moveX(-d); moveY(-d) }; 6 -> moveY(-d); else -> { moveX(d); moveY(-d) }
    }

    fun fadeToBlackBy(f: Int) {
        if (f <= 0) return
        for (i in px.indices) px[i] = scale(px[i], 255 - f)
    }

    /** WLED fade_out towards black: rate 0..255, higher = slower fade. */
    fun fadeOut(rateIn: Int) {
        val rate = (256 - rateIn) shr 1
        val mapped = 256 / (rate + 1)
        for (i in px.indices) {
            val c = px[i]
            if (c == 0) continue
            var out = 0
            for (shift in intArrayOf(0, 8, 16)) {
                val c1 = (c shr shift) and 0xFF
                var delta = (0 - c1) * mapped / 256
                if (delta == 0 && c1 != 0) delta = -1
                out = out or (((c1 + delta) and 0xFF) shl shift)
            }
            px[i] = out
        }
    }

    /** WLED blur: 1D along the strip, or 2D (rows then columns) on a matrix. */
    fun blur(amount: Int, smear: Boolean = false) {
        if (amount <= 0) return
        if (h > 1) { blurLines(amount, smear, rows = true); blurLines(amount, smear, rows = false) }
        else blurLines(amount, smear, rows = true)
    }

    private fun blurLines(amount: Int, smear: Boolean, rows: Boolean) {
        val keep = if (smear) 255 else 255 - amount
        val seep = amount shr 1
        val lines = if (rows) h else w
        val length = if (rows) w else h
        for (l in 0 until lines) {
            fun idx(k: Int) = if (rows) l * w + k else k * w + l
            var cur = px[idx(0)]
            var carry = scale(cur, seep)
            px[idx(0)] = scale(cur, keep)
            for (k in 1 until length) {
                cur = px[idx(k)]
                val part = scale(cur, seep)
                cur = add(scale(cur, keep), carry)
                px[idx(k - 1)] = add(px[idx(k - 1)], part)
                px[idx(k)] = cur
                carry = part
            }
        }
    }

    fun fillCircle(cx: Int, cy: Int, radius: Int, c: Int) {
        if (radius <= 0) return
        val r2 = radius * radius + radius
        for (y in -radius..radius) for (x in -radius..radius) {
            if (x * x + y * y < r2) setXY(cx + x, cy + y, c)
        }
    }

    // ---- colour
    /** ColorFromPalette: index 0..255 (wraps), brightness 0..255; [wrap] false = no wrap at the end. */
    fun pal(index: Int, bri: Int = 255, wrap: Boolean = true): Int {
        val i = index and 0xFF
        val c = if (wrap) ctx.palette.at(i / 256f + ctx.gradientOffset) else ctx.grad(i / 255f)
        return if (bri >= 255) c else scale(c, bri.coerceIn(0, 255))
    }

    /** color_from_palette with mapping: position along the segment picks the colour. */
    fun palMapped(i: Int, bri: Int = 255) = pal(minOf(i * 255 / maxOf(1, len), 255), bri)

    companion object {
        /** WLED's default frame time: 42 fps. */
        const val TICK = 1.0 / 42.0
        const val GRAY = 0x808080
        const val WHITE = 0xFFFFFF
        const val DARKSLATEGRAY = 0x2F4F4F

        fun scale(c: Int, s: Int): Int {
            val f = s + 1
            return ((((c shr 16) and 0xFF) * f shr 8) shl 16) or ((((c shr 8) and 0xFF) * f shr 8) shl 8) or (((c and 0xFF) * f) shr 8)
        }

        fun add(a: Int, b: Int): Int = Rgb.add(a, b)
    }
}

/** Runs a WLED effect on a strip (1D). */
internal class WledStrip(private val fx: WledEffect) : Effect() {
    override fun render(ctx: RenderContext, out: IntArray) = fx.run(ctx, out.size, 1, out)
}

/** Runs a WLED 2D effect on a matrix, with the app's rotation and flips. */
internal class WledMatrix(private val fx: WledEffect) : Effect2D() {
    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) = fx.run(ctx, w, h, img)
}

/**
 * WLED's sliders as settings, with WLED's labels and defaults: speed, intensity, custom1-3
 * (0-255; custom3 0-31). A null label leaves the slider out (WLED doesn't use it there).
 */
internal fun wledParams(
    speed: String? = "Speed", intensity: String? = null,
    custom1: String? = null, custom2: String? = null, custom3: String? = null,
    sx: Int = 128, ix: Int = 128, c1: Int = 128, c2: Int = 128, c3: Int = 16,
    check1: String? = null, check2: String? = null, check3: String? = null,
    o1: Boolean = false, o2: Boolean = false, o3: Boolean = false,
): List<Param> = listOfNotNull(
    speed?.let { IntParam("speed", it, 0, 255, sx) },
    intensity?.let { IntParam("intensity", it, 0, 255, ix) },
    custom1?.let { IntParam("custom1", it, 0, 255, c1) },
    custom2?.let { IntParam("custom2", it, 0, 255, c2) },
    custom3?.let { IntParam("custom3", it, 0, 31, c3) },
    check1?.let { BoolParam("check1", it, o1) },
    check2?.let { BoolParam("check2", it, o2) },
    check3?.let { BoolParam("check3", it, o3) },
)

// ====================================================================== 1D effects

/** WLED Blink: alternates the palette and black; intensity sets the duty cycle. */
internal class WledBlink(private val rainbow: Boolean) : WledEffect() {
    private var step = -1L
    override fun frame() {
        val frameMs = (TICK * 1000).toLong()
        var cycle = (255 - speed) * 20L
        val onTime = frameMs + ((cycle * intensity) shr 8)
        cycle += frameMs * 2
        val it = now / cycle
        val rem = now % cycle
        val on = it != step || rem <= onTime // new cycle: on for at least one frame
        step = it
        if (!on) { fill(0); return }
        // Blink Rainbow: one colour, moving round the palette (WLED's color_wheel with a palette).
        if (rainbow) fill(pal((call and 0xFF).toInt())) else for (i in 0 until len) set(i, palMapped(i))
    }
}

/** WLED Bpm: palette stripes pulsing at the speed in beats per minute. */
internal class WledBpm : WledEffect() {
    override fun frame() {
        val stp = ((now / 20) and 0xFF).toInt()
        val beat = WledMath.beatsin8(speed, now, 64, 255)
        for (i in 0 until len) set(i, pal(stp + i * 2, (beat - stp + i * 10) and 0xFF))
    }
}

/** WLED Lightning: a dim leader, then a few bright flashes, then a pause. */
internal class WledLightning : WledEffect() {
    private var flashes = 0
    private var delayMs = 0L
    private var stepMs = 0L
    override fun frame() {
        if (len <= 1) { fill(0); return }
        val start = FxRandom.source.nextInt(len)
        val length = 1 + FxRandom.source.nextInt(len - start)
        var bri = 255 / WledMath.random8(1, 3)
        if (flashes == 0) { // leader
            flashes = WledMath.random8(4, 4 + intensity / 20) * 2
            bri = 52
            delayMs = 200
        }
        fill(0)
        if (flashes > 3 && flashes % 2 == 0) {
            for (i in start until start + length) set(i, palMapped(i, bri))
            flashes--
            stepMs = now
        } else if (now - stepMs > delayMs) {
            flashes--
            if (flashes < 2) flashes = 0
            delayMs = 50L + FxRandom.source.nextInt(100)
            if (flashes == 2) delayMs = WledMath.random8(0, 255 - speed).toLong() * 100 // between strikes
            stepMs = now
        }
    }
}

/** WLED Gravfreq (by Andrew Tuline): a volume bar from the centre, coloured by the loudest frequency. */
internal class WledGravfreq : WledEffect() {
    private var topLed = 0
    private var counter = 0
    override fun reset() { topLed = 0; counter = 0 }
    override fun frame() {
        if (len <= 1) return
        fadeOut(250)
        val avg = volumeSmth * intensity / 255f * 0.125f
        val mapped = avg * 2f / 32f * (len / 2f)
        val samples = mapped.toInt().coerceIn(0, len / 2)
        val gravity = 8 - speed / 32
        if (samples >= topLed + 1) topLed = samples - 1
        else if (counter % gravity == 0) topLed--
        val index = ((log10(maxOf(1f, majorPeakHz)) - (MAX_FREQ_LOG10 - 1.78f)) * 255).toInt()
        for (i in 0 until samples) {
            val c = pal(index, wrap = true)
            set(i + len / 2, c); set(len / 2 - i - 1, c)
        }
        if (topLed >= 0) { set(topLed + len / 2, GRAY); set(len / 2 - 1 - topLed, GRAY) }
        counter = (counter + 1) % gravity
    }

    private companion object {
        /** WLED's audio sampling tops out at 11025 Hz. */
        val MAX_FREQ_LOG10 = log10(11025f)
    }
}

/** WLED Puddlepeak (by Andrew Tuline): a splash of colour at a random spot on each peak. */
internal class WledPuddlepeak : WledEffect() {
    override fun frame() {
        if (len <= 1) return
        fadeOut(224 + speed * 30 / 255)
        val pos = FxRandom.source.nextInt(len)
        // WLED's peak detector has a minimum volume; here a kick above that volume.
        if (!samplePeak || volumeSmth < custom2 / 2f) return
        var size = (volumeSmth * intensity / 256f / 4f).toInt() + 1
        if (pos + size >= len) size = len - pos
        val c = pal((now and 0xFF).toInt())
        for (i in 0 until size) set(pos + i, c)
    }
}

// ====================================================================== 2D effects

/** WLED Blobs (Floating Blobs by stepko, adapted by Blaz Kristan): soft bouncing blobs. */
internal class WledBlobs : WledEffect() {
    private val x = FloatArray(MAX); private val y = FloatArray(MAX)
    private val sx = FloatArray(MAX); private val sy = FloatArray(MAX)
    private val r = FloatArray(MAX); private val grow = BooleanArray(MAX); private val color = IntArray(MAX)
    private var colorStep = 0L

    override fun reset() {
        for (i in 0 until MAX) {
            r[i] = WledMath.random8(1, if (w > 8) w / 4 else 2).toFloat()
            sx[i] = WledMath.random8(3, w) / (256f - speed)
            sy[i] = WledMath.random8(3, h) / (256f - speed)
            x[i] = WledMath.random8(0, w - 1).toFloat()
            y[i] = WledMath.random8(0, h - 1).toFloat()
            color[i] = FxRandom.source.nextInt(256)
            grow[i] = r[i] < 1f
            if (sx[i] == 0f) sx[i] = 1f
            if (sy[i] == 0f) sy[i] = 1f
        }
    }

    override fun frame() {
        val amount = (intensity shr 5) + 1
        fadeToBlackBy((custom2 shr 3) + 1)
        for (i in 0 until amount) {
            if (colorStep < now) color[i] = (color[i] + 4) and 0xFF
            val step = maxOf(abs(sx[i]), abs(sy[i])) * 0.05f
            if (grow[i]) { r[i] += step; if (r[i] >= minOf(w / 4f, 2f)) grow[i] = false }
            else { r[i] -= step; if (r[i] < 1f) grow[i] = true }
            val c = pal(color[i], wrap = false)
            if (r[i] > 1f) fillCircle(x[i].roundToInt(), y[i].roundToInt(), r[i].roundToInt(), c)
            else setXY(x[i].roundToInt(), y[i].roundToInt(), c)
            x[i] += when {
                x[i] + r[i] >= w - 1 -> sx[i] * ((w - 1 - x[i]) / r[i] + 0.005f)
                x[i] - r[i] <= 0 -> sx[i] * (x[i] / r[i] + 0.005f)
                else -> sx[i]
            }
            y[i] += when {
                y[i] + r[i] >= h - 1 -> sy[i] * ((h - 1 - y[i]) / r[i] + 0.005f)
                y[i] - r[i] <= 0 -> sy[i] * (y[i] / r[i] + 0.005f)
                else -> sy[i]
            }
            if (x[i] < 0.01f) { sx[i] = WledMath.random8(3, w) / (256f - speed); x[i] = 0.01f }
            else if (x[i] > w - 1.01f) { sx[i] = -WledMath.random8(3, w) / (256f - speed); x[i] = w - 1.01f }
            if (y[i] < 0.01f) { sy[i] = WledMath.random8(3, h) / (256f - speed); y[i] = 0.01f }
            else if (y[i] > h - 1.01f) { sy[i] = -WledMath.random8(3, h) / (256f - speed); y[i] = h - 1.01f }
        }
        blur(custom1 shr 2)
        if (colorStep < now) colorStep = now + 2000 // colours drift every 2 s
    }

    private companion object { const val MAX = 8 }
}

/** WLED Octopus (Stepko and Sutaburosu, adapted by @blazoncek): swirling tentacles from a centre. */
internal class WledOctopus : WledEffect() {
    private var angle = IntArray(0)
    private var radius = IntArray(0)
    private var offX = -1; private var offY = -1
    private var t = 0L

    override fun frame() {
        if (angle.size != len || custom1 != offX || custom2 != offY) {
            offX = custom1; offY = custom2; t = 0
            angle = IntArray(len); radius = IntArray(len)
            val mapp = 180 / maxOf(w, h)
            val cX = w / 2 + ((custom1 - 128) * w) / 255
            val cY = h / 2 + ((custom2 - 128) * h) / 255
            for (x in 0 until w) for (y in 0 until h) {
                val dx = x - cX; val dy = y - cY
                angle[y * w + x] = (40.7436f * WledMath.atan2(dy.toFloat(), dx.toFloat())).toInt() and 0xFF
                radius[y * w + x] = (sqrt((dx * dx + dy * dy).toFloat()) * mapp).toInt() and 0xFF
            }
        }
        t += speed / 32 + 1
        val legs = custom3 / 4 + 1
        for (x in 0 until w) for (y in 0 until h) {
            val a = angle[y * w + x]; val r = radius[y * w + x]
            val v = WledMath.sin8(WledMath.sin8((a * 4 - r) / 4 + (t / 2).toInt()) + r - t.toInt() + a * legs)
            setXY(x, y, pal((t / 2).toInt() - r, v))
        }
    }
}

/** WLED Soap (by Stepko, idea by Stefan Petrick, adapted by @blazoncek, optimised by @dedehai). */
internal class WledSoap : WledEffect() {
    private var noise = IntArray(0)
    private var pixels = IntArray(0)
    private val coord = IntArray(3)

    override fun reset() {
        noise = IntArray(len); pixels = IntArray(len)
        for (i in 0 until 3) coord[i] = FxRandom.source.nextInt()
    }

    override fun frame() {
        val scaleX = 160000 / w
        val scaleY = 160000 / h
        val mov = minOf(w, h) * (speed + 2) / 2
        val smooth = minOf(250, intensity)
        if (call > 0) for (i in 0 until 3) coord[i] += mov
        for (i in 0 until w) {
            val io = scaleX * (i - w / 2)
            for (j in 0 until h) {
                val jo = scaleY * (j - h / 2)
                val data = WledMath.perlin16(coord[0] + io, coord[1] + jo, coord[2]) shr 8
                val k = j * w + i
                noise[k] = WledMath.scale8(noise[k], smooth) + WledMath.scale8(data, 255 - smooth)
            }
        }
        if (call == 0L) for (k in 0 until len) { pixels[k] = pal(noise[k].inv() * 3); px[k] = pixels[k] }
        soapPixels(isRow = true)
        soapPixels(isRow = false)
    }

    private fun soapPixels(isRow: Boolean) {
        val tRC = if (isRow) h else w
        val tCR = if (isRow) w else h
        val amplitude = maxOf(1, (tCR - 8) shr 3) * (1 + (custom1 shr 5))
        val buf = IntArray(tCR)
        for (i in 0 until tRC) {
            val amount = (noise[if (isRow) i * w else i] - 128) * amplitude
            val delta = abs(amount) shr 8
            val fraction = abs(amount) and 255
            for (j in 0 until tCR) {
                val zD: Int; val zF: Int
                if (amount < 0) { zD = j - delta; zF = zD - 1 } else { zD = j + delta; zF = zD + 1 }
                var yA = abs(zD) % tCR; var yB = abs(zF) % tCR
                var xA = i; var xB = i
                if (isRow) { val t1 = xA; xA = yA; yA = t1; val t2 = xB; xB = yB; yB = t2 }
                val a = yA * w + xA; val b = yB * w + xB
                val pa = if (zD in 0 until tCR) pixels[a] else pal(noise[a].inv() * 3)
                val pb = if (zF in 0 until tCR) pixels[b] else pal(noise[b].inv() * 3)
                buf[j] = add(scale(pa, WledMath.ease8InOutCubic(255 - fraction)), scale(pb, WledMath.ease8InOutCubic(fraction)))
            }
            for (j in 0 until tCR) {
                val k = if (isRow) i * w + j else j * w + i
                pixels[k] = buf[j]; px[k] = buf[j]
            }
        }
    }
}

/** WLED Tartan (by Elliott Kember, modified by Andrew Tuline): woven, drifting plaid. */
internal class WledTartan : WledEffect() {
    override fun frame() {
        val offX = WledMath.beatsin16(3, now, -360, 360)
        val offY = WledMath.beatsin16(2, now, -360, 360)
        val sharpness = custom3 / 8
        val xScale = WledMath.beatsin16(10, now, 1, 10)
        for (x in 0 until w) for (y in 0 until h) {
            var hue = (x * xScale + offY) and 0xFF
            setXY(x, y, pal(hue, sharpen(WledMath.sin8(x * speed / 2 + offX), sharpness)))
            hue = (y * 3 + offX) and 0xFF
            addXY(x, y, pal(hue, sharpen(WledMath.sin8(y * intensity / 2 + offY), sharpness)))
        }
    }

    private fun sharpen(bri: Int, sharpness: Int): Int {
        var v = bri.toLong()
        repeat(sharpness) { v *= bri }
        return ((v shr (8 * sharpness)) and 0xFF).toInt()
    }
}

// ---------------------------------------------------------------------- more 2D effects
// Ported from WLED's FX.cpp; most first appeared on the Soulmate Lights editor
// (editor.soulmatelights.com) and were adapted for WLED by Andrew Tuline and others.

private fun rad(deg: Double) = deg * PI / 180.0

/** WLED Black Hole (by Stepko, modified by Andrew Tuline): dots circling a white centre. */
internal class WledBlackHole : WledEffect() {
    override fun frame() {
        fadeToBlackBy(16 + (speed shr 3))
        val t = now / 128
        for (i in 0 until 8) {
            val x = WledMath.beatsin8(custom1 shr 3, now, 0, w - 1, 0, ((if (i % 2 == 1) 128 else 0) + t * i).toInt())
            val y = WledMath.beatsin8(intensity shr 3, now, 0, h - 1, 0, ((if (i % 2 == 1) 192 else 64) + t * i).toInt())
            addXY(x, y, pal(i * 32, wrap = false))
        }
        for (i in 0 until 4) {
            val x = WledMath.beatsin8(custom2 shr 3, now, w / 4, w - 1 - w / 4, 0, ((if (i % 2 == 1) 128 else 0) + t * i).toInt())
            val y = WledMath.beatsin8(custom3, now, h / 4, h - 1 - h / 4, 0, ((if (i % 2 == 1) 192 else 64) + t * i).toInt())
            addXY(x, y, pal(255 - i * 64, wrap = false))
        }
        setXY(w / 2, h / 2, WHITE)
        if (check3) blur(16, len < 100)
    }
}

/** WLED Colored Bursts (by ldirko, modified by Andrew Tuline): lines sweeping across. */
internal class WledColoredBursts : WledEffect() {
    private var hue = 0
    override fun reset() { hue = 0 }
    override fun frame() {
        val cols = minOf(w, 256); val rows = minOf(h, 256)
        val lines = intensity / 16 + 1
        hue++
        fadeToBlackBy(40 - check2.n() * 8)
        for (i in 0 until lines) {
            val x1 = WledMath.beatsin8(2 + speed / 16, now, 0, cols - 1)
            val x2 = WledMath.beatsin8(1 + speed / 16, now, 0, rows - 1)
            val y1 = WledMath.beatsin8(5 + speed / 16, now, 0, cols - 1, 0, i * 24)
            val y2 = WledMath.beatsin8(3 + speed / 16, now, 0, rows - 1, 0, i * 48 + 64)
            val c = pal(i * 255 / lines + (hue and 0xFF))
            val steps = maxOf(abs(x1 - y1) + 1, abs(x2 - y2) + 1)
            for (j in 1..steps) {
                val rate = j * 255 / steps
                val dx = WledMath.lerp16by8(x1, y1, rate); val dy = WledMath.lerp16by8(x2, y2, rate)
                addXY(dx, dy, c)
                if (check1) fadeXY(dx, dy, rate)
            }
            if (check3) { setXY(x1, x2, WHITE); setXY(y1, y2, DARKSLATEGRAY) }
        }
        blur(custom3 shr 1, check2)
    }
}

/** WLED DNA (by ldirko and Preyy, WLED conversion by Andrew Tuline): a turning double helix. */
internal class WledDna : WledEffect() {
    override fun frame() {
        fadeToBlackBy(64)
        val shift = (now / 17).toInt()
        for (i in 0 until w) {
            setXY(i, WledMath.beatsin8(speed / 8, now, 0, h - 1, 0, i * 4),
                pal(i * 5 + shift, WledMath.beatsin8(5, now, 55, 255, 0, i * 10)))
            setXY(i, WledMath.beatsin8(speed / 8, now, 0, h - 1, 0, i * 4 + 128),
                pal(i * 5 + 128 + shift, WledMath.beatsin8(5, now, 55, 255, 0, i * 10 + 128)))
        }
        blur(intensity / (8 - check1.n() * 2), check1)
    }
}

/** WLED DNA Spiral (by ldirko, modified by Andrew Tuline). */
internal class WledDnaSpiral : WledEffect() {
    override fun frame() {
        if (call == 0L) fill(0)
        val speeds = speed / 2 + 7
        val freq = intensity / 8
        val ms = now / 20
        fadeToBlackBy(135)
        for (i in 0 until h) {
            var x = WledMath.beatsin8(speeds, now, 0, w - 1, 0, i * freq) + WledMath.beatsin8(speeds - 7, now, 0, w - 1, 0, i * freq + 128)
            var x1 = WledMath.beatsin8(speeds, now, 0, w - 1, 0, 128 + i * freq) + WledMath.beatsin8(speeds - 7, now, 0, w - 1, 0, 128 + 64 + i * freq)
            val hue = (i * 128 / h + ms).toInt()
            if (((i + ms / 8) and 3) != 0L) {
                x /= 2; x1 /= 2
                val steps = abs(x - x1) + 1
                val positive = x1 >= x
                for (k in 1..steps) {
                    val rate = k * 255 / steps
                    val dx = if (positive) x + k - 1 else x - k + 1
                    addXY(dx, i, pal(hue))
                    fadeXY(dx, i, rate)
                }
                setXY(x, i, DARKSLATEGRAY)
                setXY(x1, i, WHITE)
            }
        }
        blur(custom1 * 3 / (6 + check1.n()), check1)
    }
}

/** WLED Drift (by Stepko, modified by Andrew Tuline): a spinning spiral of colour. */
internal class WledDrift : WledEffect() {
    override fun frame() {
        val cx = (w shr 1) + w % 2; val cy = (h shr 1) + h % 2
        fadeToBlackBy(128)
        val maxDim = (maxOf(w, h) / 2).toFloat()
        val t = now / (32 - (speed shr 3))
        val t20 = t / 20
        var i = 1f
        while (i < maxDim) {
            val angle = rad(t * (maxDim - i).toDouble())
            val s = (kotlin.math.sin(angle) * i).toInt(); val c = (kotlin.math.cos(angle) * i).toInt()
            val col = pal(((i * 20).toLong() + t20).toInt())
            setXY(cx + s, cy + c, col)
            if (check1) setXY(cx + c, cy + s, col)
            i += 0.25f
        }
        blur(intensity shr (3 - check2.n()), check2)
    }
}

/** WLED Firenoise (by Andrew Tuline): fire from noise, in fire colours or the palette. */
internal class WledFirenoise : WledEffect() {
    override fun frame() {
        if (call == 0L) fill(0)
        val xscale = intensity * 4; val yscale = speed * 8
        val t = (now / 4).toInt()
        for (j in 0 until w) for (i in 0 until h) {
            val index = WledMath.perlin8(j * yscale * h / 255, i * xscale + t)
            val k = minOf(i * index / 11, 225); val bri = i * 255 / h
            setXY(j, i, if (check1) pal(k, bri) else WledMath.palette16(FIRE, k, bri))
        }
    }
    private companion object {
        const val R = 0xFF0000; const val DO = 0xFF8C00; const val O = 0xFFA500; const val Y = 0xFFFF00
        val FIRE = intArrayOf(0, 0, 0, 0, R, R, R, DO, DO, DO, O, O, Y, O, Y, Y)
    }
}

/** WLED Frizzles (by Stepko, modified by Andrew Tuline): dots weaving trails. */
internal class WledFrizzles : WledEffect() {
    override fun frame() {
        fadeToBlackBy(16 + check1.n() * 10)
        for (i in 8 downTo 1) {
            addXY(WledMath.beatsin8((speed / 8 + i) and 0xFFFF, now, 0, w - 1),
                WledMath.beatsin8((intensity / 8 - i) and 0xFFFF, now, 0, h - 1),
                pal(WledMath.beatsin8(12, now, 0, 255)))
        }
        blur(custom1 shr (3 + check1.n()), check1)
    }
}

/** WLED Hiphotic (by ldirko, modified by Andrew Tuline): interfering waves of colour. */
internal class WledHiphotic : WledEffect() {
    override fun frame() {
        val a = (now / ((custom3 shr 1) + 1)).toInt()
        for (x in 0 until w) for (y in 0 until h) {
            setXY(x, y, pal(WledMath.sin8(WledMath.cos8(x * speed / 16 + a / 3) + WledMath.sin8(y * intensity / 16 + a / 4) + a), wrap = false))
        }
    }
}

/** WLED Julia (by Andrew Tuline): an animated Julia set fractal. */
internal class WledJulia : WledEffect() {
    private var xcen = 0f; private var ycen = 0f; private var mag = 1f
    override fun reset() { xcen = 0f; ycen = 0f; mag = 1f }
    override fun frame() {
        xcen += (custom1 - 128) / 100000f
        ycen += (custom2 - 128) / 100000f
        mag = (mag + ((custom3 - 16) shl 3) / 100000f).coerceIn(0.01f, 1f)
        val xmin = (xcen - mag).coerceIn(-1.2f, 1.2f); val xmax = (xcen + mag).coerceIn(-1.2f, 1.2f)
        val ymin = (ycen - mag).coerceIn(-0.8f, 1f); val ymax = (ycen + mag).coerceIn(-0.8f, 1f)
        val maxIter = intensity / 2
        val re = -0.94299f + WledMath.sin16(((now * 34) and 0xFFFF).toInt()) / 655340f
        val im = 0.3162f + WledMath.sin16(((now * 26) and 0xFFFF).toInt()) / 655340f
        val dx = (xmax - xmin) / w; val dy = (ymax - ymin) / h
        var y = ymin
        for (j in 0 until h) {
            var x = xmin
            for (i in 0 until w) {
                var a = x; var b = y; var iter = 0
                while (iter < maxIter) {
                    val aa = a * a; val bb = b * b
                    if (aa + bb > 16f) break
                    b = 2 * a * b + im; a = aa - bb + re
                    iter++
                }
                setXY(i, j, if (iter == maxIter) 0 else pal(iter * 255 / maxIter, wrap = false))
                x += dx
            }
            y += dy
        }
        if (check1) blur(100, true)
    }
}

/** WLED Lissajous (by Andrew Tuline): a turning Lissajous figure. */
internal class WledLissajous : WledEffect() {
    override fun frame() {
        fadeToBlackBy(intensity)
        val phase = now * (1 + custom3) / 32
        for (i in 0 until 256) {
            var xl = WledMath.sin8((phase / 2 + i * speed / 32).toInt())
            var yl = WledMath.cos8((phase / 2 + i * 2).toInt())
            xl = if (w < 2) 1 else (WledMath.map(2 * xl, 0, 511, 0, 2 * (w - 1)) + 1) / 2
            yl = if (h < 2) 1 else (WledMath.map(2 * yl, 0, 511, 0, 2 * (h - 1)) + 1) / 2
            setXY(xl, yl, pal((now / 100 + i).toInt(), wrap = false))
        }
        blur(custom1 shr (1 + check1.n() * 3), check1)
    }
}

/** WLED Metaballs (by Stefan Petrick, adapted by Andrew Tuline): three blobs that merge. */
internal class WledMetaballs : WledEffect() {
    override fun frame() {
        val spd = 0.25f * (1 + (speed shr 6))
        val tn = (now * spd).toLong().toInt()
        val x2 = WledMath.map(WledMath.perlin8(tn, 25355, 685), 0, 255, 0, w - 1)
        val y2 = WledMath.map(WledMath.perlin8(tn, 355, 11685), 0, 255, 0, h - 1)
        val x3 = WledMath.map(WledMath.perlin8(tn, 55355, 6685), 0, 255, 0, w - 1)
        val y3 = WledMath.map(WledMath.perlin8(tn, 25355, 22685), 0, 255, 0, h - 1)
        val x1 = WledMath.beatsin8((23 * spd).toInt(), now, 0, w - 1)
        val y1 = WledMath.beatsin8((28 * spd).toInt(), now, 0, h - 1)
        val big = maxOf(w, h)
        val base = if (big <= 32) 1000 else if (big <= 48) 1800 else 4800
        fun d(x: Int, y: Int, cx: Int, cy: Int) = sqrt(((x - cx) * (x - cx) + (y - cy) * (y - cy)).toFloat()).toInt()
        for (y in 0 until h) for (x in 0 until w) {
            val dist = 2 * d(x, y, x1, y1) + d(x, y, x2, y2) + d(x, y, x3, y3)
            val c = if (dist != 0) base / dist else 255
            setXY(x, y, pal(if (c in 1..59) WledMath.map(c * 9, 9, 531, 0, 255) else 0, wrap = false))
        }
        setXY(x1, y1, WHITE); setXY(x2, y2, WHITE); setXY(x3, y3, WHITE)
    }
}

/** WLED Plasma Ball (by Stepko, modified by Andrew Tuline, optimised by softhack007). */
internal class WledPlasmaBall : WledEffect() {
    override fun frame() {
        val rows = minOf(h, 256)
        val minDim = minOf(w, rows)
        val interval = if (minDim > 28) ((30 * 28 + 15) / minDim).coerceIn(5, 32) else 30
        fadeToBlackBy(custom1 shr 2)
        val t = (now * 8 / (256 - speed)).toInt()
        val rowNoise = IntArray(rows) { WledMath.perlin8(t, it * interval, t) }
        val colour = WledMath.beat8(5, now)
        for (i in 0 until w) {
            val colNoise = WledMath.perlin8(i * interval, t, t)
            val yShift = WledMath.map(colNoise, 0, 255, 0, rows - 1)
            for (j in 0 until rows) {
                val xShift = WledMath.map(rowNoise[j], 0, 255, 0, w - 1)
                val dx = i + xShift - w; val dy = j + yShift - rows
                val lit = abs(dx - dy) < 2 || abs(dx + dy + 1) < 2 || dx == 0 || dx == -1 || dy == 0 || dy == -1
                if (lit) addXY(i, j, pal(colour, colNoise))
            }
        }
        blur(custom2 shr 5)
    }
}

/** WLED Polar Lights (by Kostyantyn Matviyevskyy, modified by Andrew Tuline and @dedehai). */
internal class WledPolarLights : WledEffect() {
    private var step = 0L
    override fun reset() { step = 0 }
    override fun frame() {
        if (call == 0L) fill(0)
        val rows2 = (h + 1) / 2
        val adjustHeight = if (h > 32) 12f * 32f / h else (maxOf(h, 8) - 8) * (12f - 28f) / (32 - 8) + 28f
        val adjustHeight256 = (adjustHeight * 256f).toInt()
        val adjScale = (if (w > 64) 112 * 64 / w else WledMath.map(maxOf(w, 8), 8, 64, 310, 63)).coerceIn(31, 310)
        val rowScale = WledMath.map(intensity, 0, 255, if (h <= 48) 30 else 18, adjScale)
        val speedScale = WledMath.map(speed, 0, 255, if (w <= 48) 128 else 196, 16)
        var count = step
        for (x in 0 until w) for (y in 0 until h) {
            count++
            val n = WledMath.perlin8(((count % 2) + x * rowScale).toInt(), (y * 16 + count % 16).toInt(), (count / speedScale).toInt())
            var index = WledMath.qsub8(n, ((abs(rows2 - y) * adjustHeight256) shr 8) and 0xFF)
            val bri = index
            if (check1) index = 255 - index
            setXY(x, y, pal(index, bri, wrap = false))
        }
        step += minOf(768, w * h)
    }
}

/** WLED Pulser (by ldirko, modified by Andrew Tuline): a dot drawing a pulse line. */
internal class WledPulser : WledEffect() {
    override fun frame() {
        fadeToBlackBy(8 - (intensity shr 5))
        val a = now / (18 - speed / 16)
        val x = ((a / 14) % w).toInt()
        val y = WledMath.map(WledMath.sin8((a * 5).toInt()) + WledMath.sin8((a * 4).toInt()) + WledMath.sin8((a * 2).toInt()), 0, 765, h - 1, 0)
        setXY(x, y, pal(WledMath.map(y, 0, h - 1, 0, 255)))
        blur(intensity shr 4)
    }
}

/** WLED Sindots (by ldirko, modified by Andrew Tuline): dots on sine paths. */
internal class WledSindots : WledEffect() {
    override fun frame() {
        if (call == 0L) fill(0)
        fadeToBlackBy((custom1 shr 3) + check1.n() * 24)
        val t1 = (now / (257 - speed)).toInt() and 0xFF
        val t2 = WledMath.sin8(t1) / 4 * 2
        for (i in 0 until 13) {
            val x = WledMath.sin8(t1 + i * intensity / 8) * (w - 1) / 255
            val y = WledMath.sin8(t2 + i * intensity / 8) * (h - 1) / 255
            setXY(x, y, pal(i * 255 / 13))
        }
        blur(custom2 shr (3 + check1.n()), check1)
    }
}

/** WLED Squared Swirl (by Mark Kriegsman, modified by Andrew Tuline): three dots swirling with soft trails. */
internal class WledSquaredSwirl : WledEffect() {
    override fun frame() {
        val b = 2
        fadeToBlackBy(1 + intensity / 5)
        blur(custom3 shr 1)
        val i = WledMath.beatsin8(19, now, b, w - b); val j = WledMath.beatsin8(22, now, b, w - b)
        val k = WledMath.beatsin8(17, now, b, w - b); val m = WledMath.beatsin8(18, now, b, h - b)
        val n = WledMath.beatsin8(15, now, b, h - b); val p = WledMath.beatsin8(20, now, b, h - b)
        addXY(i, m, pal((now / 29).toInt()))
        addXY(j, n, pal((now / 41).toInt()))
        addXY(k, p, pal((now / 73).toInt()))
    }
}

/** WLED Sun Radiation (by ldirko, modified by Andrew Tuline): a glowing, bumpy sun. */
internal class WledSunRadiation : WledEffect() {
    override fun frame() {
        if (call == 0L) fill(0)
        val minSize = minOf(w, h)
        val magnify = if (minSize <= 32) 8 else if (minSize < 64) 46 else 56
        val downscale = if (minSize > 42) (if (minSize > 63) 2 else 3) else 4
        val t = (now / 4).toInt()
        val some = speed / 4
        val bw = w + 2
        val bump = IntArray(bw * (h + 2))
        var index = 0
        for (j in 0 until h + 2) for (i in 0 until bw) bump[index++] = (WledMath.perlin8(i * some, j * some, t) - 127) / downscale
        var yi = w + 3
        var vly = -(h / 2 + 1)
        for (y in 0 until h) {
            vly++
            var vlx = -(w / 2 + 1)
            for (x in 0 until w) {
                vlx++
                val nx = bump[x + yi + 1] - bump[x + yi - 1]
                val ny = bump[x + yi + bw] - bump[x + yi - bw]
                val difx = minOf(abs(vlx * 7 - nx), 255); val dify = minOf(abs(vly * 7 - ny), 255)
                val col = maxOf(0, 255 - (difx * difx + dify * dify) / magnify)
                setXY(x, y, WledMath.heatColor((col / (3f - intensity / 128f)).toInt()))
            }
            yi += bw
        }
    }
}

/** WLED Spaceships (by Stepko, adapted by Blaz Kristan): dots flying in one direction, leaving trails. */
internal class WledSpaceships : WledEffect() {
    private var dir = 0; private var step = 0
    override fun reset() { dir = 0; step = 0 }
    override fun frame() {
        val tb = (now shr 12).toInt()
        if (((step - tb) and 0xFFFFF) > 3) {
            val d = dir + 1 + FxRandom.source.nextInt(3) - 1
            dir = if (d > 7) 0 else if (d < 0) 7 else d
            step = (tb + FxRandom.source.nextInt(4)) and 0xFFFFF
        }
        fadeToBlackBy(WledMath.map(speed, 0, 255, 248, 16))
        move(dir, 1)
        for (i in 0 until 8) {
            val x = WledMath.beatsin8(12 + i, now, 2, w - 3); val y = WledMath.beatsin8(15 + i, now, 2, h - 3)
            val c = pal(WledMath.beatsin8(12 + i, now, 0, 255))
            addXY(x, y, c)
            if (w > 24 || h > 24) { addXY(x + 1, y, c); addXY(x - 1, y, c); addXY(x, y + 1, c); addXY(x, y - 1, c) }
        }
        blur(intensity shr 3, check1)
    }
}

/** WLED Crazy Bees (by stepko, adapted by Blaz Kristan, improved by @dedehai): bees flying from flower to flower. */
internal class WledCrazyBees : WledEffect() {
    private class Bee { var x = 0; var y = 0; var aimX = 0; var aimY = 0; var dx = 0; var dy = 0; var sx = 0; var sy = 0; var err = 0; var hue = 0 }
    private val bees = Array(8) { Bee() }
    private var step = 0L

    private fun Bee.aim() {
        aimX = FxRandom.source.nextInt(w); aimY = FxRandom.source.nextInt(h); hue = FxRandom.source.nextInt(256)
        dx = abs(aimX - x); dy = abs(aimY - y)
        sx = if (x < aimX) 1 else -1; sy = if (y < aimY) 1 else -1
        err = dx - dy
    }

    override fun frame() {
        val n = minOf(8, w * h / 256 + 1)
        if (call == 0L) {
            step = now - 1024
            for (b in bees) { b.x = FxRandom.source.nextInt(w); b.y = FxRandom.source.nextInt(h); b.aim() }
        }
        val wait = 24 * 16 / ((speed shr 4) + 1)
        if (now - step < wait) return
        step = now
        fadeToBlackBy(32 + check1.n() * intensity / 25)
        blur(intensity / (2 + check1.n() * 9), check1)
        for (i in 0 until n) {
            val b = bees[i]
            val flower = pal(b.hue)
            addXY(b.aimX + 1, b.aimY, flower); addXY(b.aimX, b.aimY + 1, flower)
            addXY(b.aimX - 1, b.aimY, flower); addXY(b.aimX, b.aimY - 1, flower)
            if (b.x != b.aimX || b.y != b.aimY) {
                setXY(b.x, b.y, WledMath.hsv8(b.hue, 60, 255))
                val e2 = b.err * 2
                if (e2 > -b.dy) { b.err -= b.dy; b.x += b.sx }
                if (e2 < b.dx) { b.err += b.dx; b.y += b.sy }
            } else b.aim()
        }
    }
}

/** WLED Ghost Rider (by stepko, adapted by Blaz Kristan): a white rider trailing coloured sparks. */
internal class WledGhostRider : WledEffect() {
    private val lx = IntArray(MAX); private val ly = IntArray(MAX); private val angle = IntArray(MAX)
    private val time = IntArray(MAX); private val reg = BooleanArray(MAX)
    private var gx = 0; private var gy = 0; private var gAngle = 0; private var angleSpeed = 0
    private var step = 0L

    override fun frame() {
        val count = minOf(w + h, MAX)
        if (call == 0L) {
            step = now - 1024
            angleSpeed = FxRandom.source.nextInt(20) - 10
            gAngle = FxRandom.source.nextInt(65536)
            gx = (w / 2) * 10; gy = (h / 2) * 10
            for (i in 0 until count) { lx[i] = gx; ly[i] = gy + i; time[i] = i * 2; reg[i] = false }
        }
        val wait = maxOf(2, 1024 / (w + h))
        if (now - step < wait) return
        step = now
        fadeToBlackBy((speed shr 2) + 64)
        wuPixel(gx * 256 / 10, gy * 256 / 10, WHITE)
        gx = (gx + V * kotlin.math.sin(rad(gAngle.toDouble()))).toInt().toShort().toInt()
        gy = (gy + V * kotlin.math.cos(rad(gAngle.toDouble()))).toInt().toShort().toInt()
        gAngle = (gAngle + angleSpeed) and 0xFFFF
        if (gx < 0) gx = (w - 1) * 10
        if (gx > (w - 1) * 10) gx = 0
        if (gy < 0) gy = (h - 1) * 10
        if (gy > (h - 1) * 10) gy = 0
        for (i in 0 until count) {
            time[i] = (time[i] + WledMath.random8(5, 20)) and 0xFFFF
            if (time[i] >= 255 || lx[i] <= 0 || lx[i] >= (w - 1) * 10 || ly[i] <= 0 || ly[i] >= (h - 1) * 10) reg[i] = true
            if (reg[i]) {
                ly[i] = gy and 0xFFFF; lx[i] = gx and 0xFFFF
                angle[i] = (gAngle + FxRandom.source.nextInt(20) - 10) and 0xFFFF
                time[i] = 0; reg[i] = false
            } else {
                lx[i] = (lx[i] - 7 * kotlin.math.sin(rad(angle[i].toDouble()))).toInt() and 0xFFFF
                ly[i] = (ly[i] - 7 * kotlin.math.cos(rad(angle[i].toDouble()))).toInt() and 0xFFFF
            }
            wuPixel(lx[i] * 256 / 10, ly[i] * 256 / 10, pal(256 - time[i]))
        }
        blur(intensity shr 3)
    }

    private companion object { const val MAX = 64; const val V = 5 }
}

/** WLED Drift Rose (by stepko, adapted by Blaz Kristan, improved by @dedehai): a pulsing rose of dots. */
internal class WledDriftRose : WledEffect() {
    override fun frame() {
        val cx = (w - w % 2) / 2f - 0.5f; val cy = (h - h % 2) / 2f - 0.5f
        val l = minOf(w, h) / 2f
        fadeToBlackBy(32 + (speed shr 3))
        for (i in 1 until 37) {
            val a = rad(i * 10.0)
            val r = WledMath.beatsin8(i, now, 0, (l * 2).toInt()) - l
            val x = ((cx + kotlin.math.sin(a) * r) * 255f).toInt()
            val y = ((cy + kotlin.math.cos(a) * r) * 255f).toInt()
            wuPixel(x, y, pal(i * 10))
        }
        blur(intensity shr 4, check1)
    }
}

/** WLED Rotozoomer (by ldirko, adapted by Blaz Kristan): a turning, zooming plasma. */
internal class WledRotozoomer : WledEffect() {
    private var a = 0f
    private var plasma = IntArray(0)
    override fun reset() { a = 0f; plasma = IntArray(len) }
    override fun frame() {
        val ms = (now / 15).toInt()
        for (j in 0 until h) for (i in 0 until w) {
            plasma[j * w + i] = if (check1) ((i * 4 xor j * 4) + ms / 6) and 0xFF else WledMath.perlin8(i * 40, j * 40, ms)
        }
        val f = (kotlin.math.sin(a / 2) + (128 - intensity) / 128f + 1.1f) / 1.5f
        val kos = kotlin.math.cos(a) * f; val sinus = kotlin.math.sin(a) * f
        for (i in 0 until w) {
            val u1 = i * kos; val v1 = i * sinus
            for (j in 0 until h) {
                val u = abs((u1 - j * sinus).toInt()) % w
                val v = abs((v1 + j * kos).toInt()) % h
                setXY(i, j, pal(plasma[v * w + u], wrap = false))
            }
        }
        a -= 0.03f + (speed - 128) * 0.0002f
        if (a < -6283.1853f) a += 6283.1853f
    }
}

/** WLED Swirl (audio; by Mark Kriegsman, modified by Andrew Tuline): mirrored dots, bright with the volume. */
internal class WledSwirl : WledEffect() {
    override fun frame() {
        if (call == 0L) fill(0)
        blur(custom1)
        val i = WledMath.beatsin8(27 * speed / 255, now, 2, w - 2)
        val j = WledMath.beatsin8(41 * speed / 255, now, 2, h - 2)
        val ni = w - 1 - i; val nj = w - 1 - j
        val bri = (volumeSmth * intensity / 64).toInt().coerceIn(0, 255)
        fun c(div: Int) = pal((now / div + (volumeSmth * 4).toLong()).toInt(), bri)
        addXY(i, j, c(11)); addXY(j, i, c(13)); addXY(ni, nj, c(17))
        addXY(nj, ni, c(29)); addXY(i, nj, c(37)); addXY(ni, j, c(41))
    }
}

/** WLED Waverly (audio; by Stepko, modified by Andrew Tuline): noise bars from top and bottom that grow with the volume. */
internal class WledWaverly : WledEffect() {
    override fun frame() {
        fadeToBlackBy(speed)
        val t = (now / 2).toInt()
        for (i in 0 until w) {
            var v = (1 + intensity / 64) * WledMath.perlin8(i * 45, t, t) / 2
            v /= 32
            v = (v * volumeSmth).toInt()
            val max = WledMath.map(v, 0, 512, 0, h)
            for (j in 0 until max) {
                val c = pal(WledMath.map(j, 0, max, 250, 0))
                addXY(i, j, c)
                addXY(w - 1 - i, h - 1 - j, c)
            }
        }
        if (check3) blur(16, len < 100)
    }
}

/** WLED Funky Plank (audio; adapted by Will Tatam): the frequency bands scroll down the matrix. */
internal class WledFunkyPlank : WledEffect() {
    private var lastHand = -1
    private val fft = FloatArray(16)
    override fun reset() { lastHand = -1 }
    override fun frame() {
        val bands = WledMath.map(custom1, 0, 255, 1, 16)
        var barWidth = w / bands
        var inc = 1
        if (barWidth == 0) { barWidth = 1; inc = maxOf(1, bands / w) }
        if (call == 0L) fill(0)
        val hand = ((now * 1000 / (256 - speed) / 500 + 1) and 0xFF).toInt()
        if (hand == lastHand) return
        lastHand = hand
        ctx.audio.melbank(fft)
        var b = 0
        var band = 0
        while (band < bands) {
            val v8 = (fft[band % 16] * 255).toInt().coerceIn(0, 255)
            val c = WledMath.hsv8(v8, 255, WledMath.map(v8, 0, 255, 10, 255))
            for (x in 0 until barWidth) setXY(barWidth * b + x, 0, c)
            band += inc; b++
        }
        for (i in h - 1 downTo 1) for (j in w - 1 downTo 0) setXY(j, i, getXY(j, i - 1))
    }
}

/** WLED Distortion Waves (by ldirko): rippling colour from three moving centres. */
internal class WledDistortionWaves : WledEffect() {
    override fun frame() {
        val spd = speed / 32
        var scale = intensity / 32
        if (check2) scale += 192 / (w + h)
        val a = (now / 32).toInt(); val a2 = a / 2; val a3 = a / 3
        val cw = w * scale; val ch = h * scale
        val cx = WledMath.beatsin16(10 - spd, now, 0, cw); val cy = WledMath.beatsin16(12 - spd, now, 0, ch)
        val cx1 = WledMath.beatsin16(13 - spd, now, 0, cw); val cy1 = WledMath.beatsin16(15 - spd, now, 0, ch)
        val cx2 = WledMath.beatsin16(17 - spd, now, 0, cw); val cy2 = WledMath.beatsin16(14 - spd, now, 0, ch)
        val own = ctx.p.b("own_colours")
        var xo = 0
        for (x in 0 until w) {
            xo += scale
            var yo = 0
            for (y in 0 until h) {
                yo += scale
                val c8 = WledMath::cos8
                val rd: Int; val gd: Int; val bd: Int
                if (check3) {
                    rd = c8(((x + y) * 8 + a2) and 255) shr 1
                    gd = c8(((x + y) * 8 + a3 + 32) and 255) shr 1
                    bd = c8(((x + y) * 8 + a + 64) and 255) shr 1
                } else {
                    rd = c8((c8(((x shl 3) + a) and 255) + c8(((y shl 3) - a2) and 255) + a3) and 255) shr 1
                    gd = c8((c8(((x shl 3) - a2) and 255) + c8(((y shl 3) + a3) and 255) + a + 32) and 255) shr 1
                    bd = c8((c8(((x shl 3) + a3) and 255) + c8(((y shl 3) - a) and 255) + a2 + 64) and 255) shr 1
                }
                fun dist(px: Int, py: Int) = ((xo - px) * (xo - px) + (yo - py) * (yo - py)) shr 7
                val r = c8((rd + ((a - dist(cx, cy)) shl 1)) and 0xFF)
                val g = c8((gd + ((a2 - dist(cx1, cy1)) shl 1)) and 0xFF)
                val b = c8((bd + ((a3 - dist(cx2, cy2)) shl 1)) and 0xFF)
                setXY(x, y, when {
                    own -> Rgb.of(r, g, b)
                    check1 -> pal((r + g + b) / 3, wrap = false)
                    else -> pal(WledMath.hue8(r shr 2, g shr 2, b shr 2), (r + g + b) / 3)
                })
            }
        }
        if (!check1 && !own) blur(200, true)
    }
}

/** WLED Waving Cell (by Stepko, adapted by @blazoncek, improved by @dedehai): waving bands of the palette. */
internal class WledWavingCell : WledEffect() {
    override fun frame() {
        val t = (now * (speed + 1)) shr 3
        val ax = custom1 / 16 + 9; val ay = custom2 / 16 + 1; val az = custom3 + 1
        for (x in 0 until w) for (y in 0 until h) {
            val wave = WledMath.sin8(x * ax + WledMath.sin8(((((y.toLong() shl 8) + t) * ay) shr 8).toInt())) + WledMath.cos8(y * az)
            val index = (wave + (t shr (8 - check2.n() * 3)).toInt()) and 0xFF
            setXY(x, y, pal(index))
        }
        blur(intensity)
    }
}

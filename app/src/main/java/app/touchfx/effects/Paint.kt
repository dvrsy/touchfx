package app.touchfx.effects

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A painting over a base: per pixel a colour and how much it covers the base (0 = base shows,
 * 1 = only the paint). Pure Kotlin so it can be tested; used by Paint and Paint (strip).
 */
class PaintCanvas(val w: Int, val h: Int) {
    val rgb = IntArray(w * h)
    val alpha = FloatArray(w * h)

    /** Empty (the base shows), or [covered] in black (painting with Wipe uncovers the base). */
    fun clear(covered: Boolean) {
        rgb.fill(0)
        alpha.fill(if (covered) 1f else 0f)
    }

    /**
     * One round brush mark at ([cx], [cy]) in pixels with [radius] pixels; [softness] 0 = hard
     * edge, 1 = soft all the way. [tool]: PAINT lays [color], BLACK lays black, WIPE removes paint.
     */
    fun dab(cx: Float, cy: Float, radius: Float, softness: Float, tool: Tool, color: Int) {
        val r = max(0.5f, radius)
        val x0 = max(0, floor(cx - r).toInt()); val x1 = min(w - 1, ceil(cx + r).toInt())
        val y0 = max(0, floor(cy - r).toInt()); val y1 = min(h - 1, ceil(cy + r).toInt())
        val hard = (1f - softness.coerceIn(0f, 1f)) * r
        for (y in y0..y1) for (x in x0..x1) {
            val d = hypot(x - cx, y - cy)
            if (d > r) continue
            val cover = if (d <= hard || r - hard < 1e-3f) 1f else 1f - (d - hard) / (r - hard)
            val i = y * w + x
            when (tool) {
                Tool.WIPE -> alpha[i] *= 1f - cover
                else -> {
                    val c = if (tool == Tool.BLACK) 0 else color
                    rgb[i] = if (alpha[i] <= 0f) c else Rgb.lerp(rgb[i], c, cover)
                    alpha[i] = alpha[i] + (1f - alpha[i]) * cover
                }
            }
        }
    }

    /** Marks from ([x0], [y0]) to ([x1], [y1]) close enough together to make one unbroken line. */
    fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, softness: Float, tool: Tool, color: Int) {
        val steps = max(1, ceil(hypot(x1 - x0, y1 - y0) / max(0.35f, radius * 0.4f)).toInt())
        for (s in 1..steps) {
            val f = s.toFloat() / steps
            dab(x0 + (x1 - x0) * f, y0 + (y1 - y0) * f, radius, softness, tool, color)
        }
    }

    /** Lets the painting melt back towards empty (or black when [covered]) by the fraction [amount]. */
    fun fadeBack(amount: Float, covered: Boolean) {
        if (amount <= 0f) return
        for (i in alpha.indices) {
            if (covered) {
                rgb[i] = Rgb.scale(rgb[i], 1f - amount)
                alpha[i] += (1f - alpha[i]) * amount
            } else {
                alpha[i] *= 1f - amount
                if (alpha[i] < 0.004f) alpha[i] = 0f
            }
        }
    }

    /** The pixel over [base]: the paint where it covers, the base where it doesn't. */
    fun over(i: Int, base: Int): Int = when {
        alpha[i] <= 0f -> base
        alpha[i] >= 1f -> rgb[i]
        else -> Rgb.lerp(base, rgb[i], alpha[i])
    }

    /**
     * Saves the painting as text: `w,h:` then per pixel `.` where nothing is painted, otherwise
     * its cover (one character) and colour (four), from [DIGITS].
     */
    fun format(): String = buildString(8 + w * h * 2) {
        append(w).append(',').append(h).append(':')
        for (i in 0 until w * h) {
            val a = (alpha[i] * 63).roundToInt()
            if (a == 0) { append('.'); continue }
            append(DIGITS[a])
            val c = rgb[i]
            append(DIGITS[c shr 18 and 63]).append(DIGITS[c shr 12 and 63]).append(DIGITS[c shr 6 and 63]).append(DIGITS[c and 63])
        }
    }

    enum class Tool { PAINT, BLACK, WIPE }

    companion object {
        private const val DIGITS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_"

        /**
         * Reads a saved painting into a [w]×[h] canvas, stretched if it was painted at another
         * size; null for empty or damaged text.
         */
        fun parse(text: String, w: Int, h: Int): PaintCanvas? {
            val head = text.substringBefore(':', "")
            val sw = head.substringBefore(',').toIntOrNull() ?: return null
            val sh = head.substringAfter(',', "").toIntOrNull() ?: return null
            if (sw <= 0 || sh <= 0 || sw * sh > 1 shl 16) return null
            val data = text.substringAfter(':')
            val a = FloatArray(sw * sh); val c = IntArray(sw * sh)
            var k = 0
            for (i in 0 until sw * sh) {
                if (k >= data.length) return null
                if (data[k] == '.') { k++; continue }
                if (k + 5 > data.length) return null
                val v = IntArray(5) { DIGITS.indexOf(data[k + it]) }
                if (v.any { it < 0 }) return null
                a[i] = v[0] / 63f
                c[i] = (v[1] shl 18) or (v[2] shl 12) or (v[3] shl 6) or v[4]
                k += 5
            }
            if (k != data.length) return null
            val out = PaintCanvas(w, h)
            for (y in 0 until h) for (x in 0 until w) {
                val src = (y * sh / h) * sw + (x * sw / w)
                out.alpha[y * w + x] = a[src]; out.rgb[y * w + x] = c[src]
            }
            return out
        }
    }
}

/** An effect whose picture can be saved (Paint): the engine hands [snapshot] to the touch screen. */
interface CanvasHolder {
    /** The painting as text ([PaintCanvas.format]) after the last stroke, or null before any. */
    val snapshot: String?
}

/** A painting kept with the effect's settings (so presets and scenes keep it). */
class CanvasParam(key: String, label: String) : Param(key, label) {
    override val default = ""
}

/**
 * What Paint and Paint (strip) share: the canvas, the strokes of each finger, loading a saved
 * painting and publishing it after each stroke, fading back and the base under the paint.
 */
internal class Painter {
    var canvas = PaintCanvas(0, 0); private set
    private val tracker = FingerTracker()
    private val fingers = TouchFingers()
    private var loaded: String? = null
    /** Paintings this effect published itself: when the settings bring one back, it isn't reloaded. */
    private val own = ArrayDeque<String>()
    @Volatile var snapshot: String? = null; private set
    private var time = 0.0

    /**
     * One frame on a [w]×[h] canvas. [toPixel] turns a finger (0..1 as you see the light) into
     * canvas pixels; [radius] is the brush in pixels.
     */
    fun update(ctx: RenderContext, w: Int, h: Int, radius: Float, toPixel: (Touch) -> Pair<Float, Float>) {
        val p = ctx.p
        val dt = ctx.dt.coerceIn(0f, 0.25f)
        time += dt
        val covered = p.b("start_covered")
        val text = p.s("canvas")
        // Its own painting coming back through the settings is already on the canvas.
        if (text != loaded && text in own && canvas.w == w && canvas.h == h) loaded = text
        if (canvas.w != w || canvas.h != h || text != loaded) {
            val before = loaded
            loaded = text
            canvas = PaintCanvas.parse(text, w, h) ?: PaintCanvas(w, h).also { it.clear(covered) }
            // Cleared (a painting was there): the empty canvas is the painting now.
            if (text.isEmpty() && !before.isNullOrEmpty()) publish()
        }

        tracker.update(fingers.get(ctx), dt)
        val tool = when (p.s("tool")) { "Erase to black" -> PaintCanvas.Tool.BLACK; "Wipe back to the base" -> PaintCanvas.Tool.WIPE; else -> PaintCanvas.Tool.PAINT }
        val soft = p.f("softness")
        for (f in tracker.down) {
            val (x1, y1) = toPixel(Touch(f.x, f.y))
            val color = brushColor(ctx, f.x)
            if (f.isNew) canvas.dab(x1, y1, radius, soft, tool, color)
            else {
                val (x0, y0) = toPixel(Touch(f.px, f.py))
                canvas.stroke(x0, y0, x1, y1, radius, soft, tool, color)
            }
        }
        val fade = p.f("fade_back")
        if (fade > 0f) canvas.fadeBack(1f - exp(-dt * fade * fade * 3f), covered)
        if (tracker.lifted.isNotEmpty() && tracker.down.isEmpty()) publish()
    }

    private fun publish() {
        val text = canvas.format()
        own.addLast(text)
        while (own.size > 8) own.removeFirst()
        snapshot = text
    }

    private fun brushColor(ctx: RenderContext, x: Float): Int = when (ctx.p.s("brush")) {
        "Colour" -> ctx.p.color("brush_color")
        "Palette, changing" -> ctx.gradWrap((time * 0.08).toFloat())
        else -> ctx.grad(x)
    }

    /** The base at [u], [v] (0..1 across and down the canvas). */
    fun base(ctx: RenderContext, u: Float, v: Float): Int = when (ctx.p.s("base")) {
        "Colour" -> ctx.p.color("base_color")
        "Black" -> 0
        "Moving palette" -> {
            val t = ctx.time.toFloat() * 0.3f
            ctx.grad(0.5f + 0.25f * sin(u * 2f * PI.toFloat() + t) + 0.25f * cos(v * 3f + t * 0.7f))
        }
        else -> ctx.grad(u)
    }

    /** Brightness of the painted parts: with Music, they pulse with the bass. */
    fun paintLevel(ctx: RenderContext): Float {
        val m = ctx.p.f("music")
        return if (m <= 0f) 1f else 1f - m + m * min(1f, ctx.audio.lows * 1.5f)
    }
}

/** Settings of both Paints. */
internal fun paintParams() = listOf(
    ChoiceParam("tool", "Brush", listOf("Paint", "Erase to black", "Wipe back to the base"), "Paint"),
    ChoiceParam("brush", "Brush colour", listOf("Palette, where you paint", "Palette, changing", "Colour"), "Palette, where you paint"),
    ColorParam("brush_color", "Colour (when Brush colour is Colour)", 0xFFFFFF),
    FloatParam("brush_size", "Brush size", 0f, 1f, 0.3f),
    FloatParam("softness", "Soft edge", 0f, 1f, 0.5f),
    ChoiceParam("base", "Base", listOf("Palette", "Colour", "Black", "Moving palette"), "Palette"),
    ColorParam("base_color", "Base colour (when Base is Colour)", 0x0030FF),
    BoolParam("start_covered", "Start covered in black (wipe to uncover the base)", false),
    FloatParam("fade_back", "Fade back (0 = keep the painting)", 0f, 1f, 0f),
    FloatParam("music", "Music (painting pulses with the bass)", 0f, 1f, 0f),
    CanvasParam("canvas", "Painting"),
    PathParam("path", "Recorded loop"),
)

/**
 * Paint (not in LedFx): paint on the matrix with your fingers on the light's touch screen, over a
 * base of a colour, the palette, black or a slowly moving palette. Brushes: paint, erase to black,
 * or wipe back to the base (with "Start covered" the light starts black and wiping uncovers it).
 * The painting can fade back, pulse with the bass, and is kept with the settings after each stroke
 * ([CanvasHolder]), so presets and scenes keep it.
 */
class Paint2d : Effect2D(), CanvasHolder {
    private val painter = Painter()
    override val snapshot get() = painter.snapshot

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val radius = 0.5f + ctx.p.f("brush_size") * max(w, h) * 0.15f
        painter.update(ctx, w, h, radius) { t ->
            val (u, v) = imagePoint(t.x, t.y)
            u * (w - 1) to v * (h - 1)
        }
        val c = painter.canvas
        val level = painter.paintLevel(ctx)
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val base = painter.base(ctx, x.toFloat() / max(1, w - 1), y.toFloat() / max(1, h - 1))
            img[i] = if (level == 1f) c.over(i, base) else Rgb.lerp(base, Rgb.scale(c.rgb[i], level), c.alpha[i])
        }
    }
}

/** Paint on a strip: drag along it to paint (only how far along the strip counts). */
class Paint : Effect(), CanvasHolder {
    private val painter = Painter()
    override val snapshot get() = painter.snapshot

    override fun render(ctx: RenderContext, out: IntArray) {
        val n = out.size
        if (n == 0) return
        val flip = ctx.p.b("flip")
        val radius = 0.5f + ctx.p.f("brush_size") * n * 0.08f
        painter.update(ctx, n, 1, radius) { t -> (if (flip) 1f - t.x else t.x) * (n - 1) to 0f }
        val c = painter.canvas
        val level = painter.paintLevel(ctx)
        for (i in 0 until n) {
            val base = painter.base(ctx, i.toFloat() / max(1, n - 1), 0.5f)
            out[i] = if (level == 1f) c.over(i, base) else Rgb.lerp(base, Rgb.scale(c.rgb[i], level), c.alpha[i])
        }
    }
}

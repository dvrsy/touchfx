package app.touchfx.effects

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * LedFx Texter, drawn with [PixelFont] (crisp on LEDs). Animations (`text_effect`):
 * - **Side Scroll:** the text scrolls through at `speed × half the width` per second, right to
 *   left or left to right; speed 0 shows it still in the middle.
 * - **Carousel:** the words stand on a turning ring; the one in front is the largest and
 *   brightest, the others smaller, darker and higher up behind it (LedFx #3097).
 * - **Pulse:** one word at a time, growing with the bass at once and shrinking slowly.
 * - **Fade:** one word at a time, each fading slowly into the next.
 * In the last three a word has its turn for `value_option_1` × 5 seconds. LedFx's Spokes and Wave
 * turn words around, which a pixel font can't do nicely; they show Side Scroll.
 */
class Texter2d : Effect2D() {
    companion object {
        val EFFECTS = listOf("Side Scroll", "Carousel", "Pulse", "Fade")
        private const val LONGEST_TURN_S = 5f
        private const val SHORTEST_TURN_S = 0.5f
        private const val SHORTEST_CAROUSEL_TURN_S = 1f
        /** The last part of a turn in which a word gives way to the next. */
        private const val CHANGING = 0.4f
        private const val SHRINKS_IN_S = 0.6f
    }

    /** A word: its font columns (bit masks of lit rows). */
    private class Word(val cols: IntArray)

    private var text = ""
    /** One entry per font column of the whole text: its lit rows, and its word (-1 = space). */
    private var colMask = IntArray(0)
    private var colWord = IntArray(0)
    private var words = listOf<Word>()
    private var x = Float.NaN
    private var scrollsRight = false
    private val lowsF = ExpFilter(0.1f, 0.99f)
    private val midsF = ExpFilter(0.1f, 0.99f)
    private val highF = ExpFilter(0.1f, 0.99f)
    private var effect = ""
    // Taking turns: the word that has its turn, and how far its turn has gone (0..1).
    private var focusedOn = 0
    private var focus = 0f
    private var loudest = 0f
    private var sinceLoudest = 0f

    private fun layout(t: String) {
        text = t
        val masks = ArrayList<Int>()
        val owner = ArrayList<Int>()
        val list = ArrayList<Word>()
        var current = ArrayList<Int>()
        var word = -1
        var inWord = false
        fun close() { if (current.isNotEmpty()) list += Word(current.toIntArray()); current = ArrayList() }
        t.forEachIndexed { i, c ->
            val g = PixelFont.glyph(c)
            if (i > 0) repeat(PixelFont.GAP) { masks += 0; owner += -1 }
            if (g == null) {
                if (inWord) close()
                inWord = false
                repeat(PixelFont.SPACE_WIDTH) { masks += 0; owner += -1 }
            } else {
                if (!inWord) { word++; inWord = true } else repeat(PixelFont.GAP) { current += 0 }
                g.columns.forEach { masks += it; owner += word; current += it }
            }
        }
        close()
        colMask = masks.toIntArray()
        colWord = owner.toIntArray()
        words = list
        focusedOn = 0; focus = 0f
    }

    override fun draw(ctx: RenderContext, img: IntArray, w: Int, h: Int) {
        val p = ctx.p
        val t = p.s("text")
        if (t != text) layout(t)
        val fx = p.s("text_effect").takeIf { it in EFFECTS } ?: "Side Scroll"
        val right = p.s("scroll_direction") == "Left to Right"
        if (fx != effect || right != scrollsRight) { effect = fx; scrollsRight = right; x = Float.NaN; focusedOn = 0; focus = 0f }

        val decay = p.f("impulse_decay")
        lowsF.alphaDecay = decay; midsF.alphaDecay = decay; highF.alphaDecay = decay
        val a = ctx.audio
        val lows = lowsF.update(a.lowsPower(filtered = false))
        val impulses3 = floatArrayOf(lows, midsF.update(a.midsPower(false)), highF.update(a.highPower(false)))
        val mult = p.f("multiplier")
        val base = max(1, h * p.i("height_percent") / 100 / PixelFont.HEIGHT).toFloat()

        if (fx == "Side Scroll" || words.isEmpty()) { sideScroll(ctx, img, w, h, base, lows, mult); return }

        // Taking turns (Carousel, Pulse, Fade).
        val shortest = if (fx == "Carousel") SHORTEST_CAROUSEL_TURN_S else SHORTEST_TURN_S
        var turn = p.f("value_option_1") * LONGEST_TURN_S
        if (p.b("option_1")) turn /= 1 + lows * mult
        focus += ctx.dt / max(shortest, turn)
        if (focus >= 1f) { focus %= 1f; focusedOn = (focusedOn + 1) % words.size }
        val changed = max(0f, (focus - (1 - CHANGING)) / CHANGING)
        val alphaOn = p.b("alpha")
        fun brightness(loud: Float) = if (alphaOn) min(1f, 0.1f + loud) else 1f
        // Screen units as in LedFx: the matrix is 2 wide; size 1 is the text size, or less to fit.
        val unit = w / 2f
        fun widthOf(word: Word) = word.cols.size * base / unit
        fun fitting(word: Word) = if (widthOf(word) <= 2f) 1f else 2f / widthOf(word)
        fun impulse(i: Int) = if (words.size == 1) impulses3[0] else impulses3[(i * 2f / (words.size - 1) + 0.5f).toInt().coerceIn(0, 2)]

        when (fx) {
            "Carousel" -> {
                val space = PixelFont.SPACE_WIDTH * base / unit
                val room = words.map { widthOf(it) * fitting(it) + space }
                val around = max(0.01f, room.sum())
                val radius = max(0.5f, around / (2 * PI.toFloat()))
                var acc = 0f
                val middles = room.map { r -> (acc + r / 2).also { acc += r } }
                val places = middles.map { (it - middles[0]) / around * 2 * PI.toFloat() } + (2 * PI.toFloat())
                val softly = changed * changed * (3 - 2 * changed)
                val turned = places[focusedOn] + (places[focusedOn + 1] - places[focusedOn]) * softly
                val poses = words.indices.map { i ->
                    val angle = places[i] - turned
                    val near = (1 + cos(angle)) / 2
                    val alpha = 0.2f * brightness(impulse(i) * mult) * (1 - near) + near
                    Triple(i, near, floatArrayOf(sin(angle) * radius, (near - 1) / 2, fitting(words[i]) * (0.3f + 0.7f * near), alpha))
                }.sortedBy { it.second }
                for ((i, _, pose) in poses) drawWord(ctx, img, w, h, words[i], i, w / 2f + pose[0] * unit, h / 2f + pose[1] * h / 2f, base * pose[2], pose[3])
            }
            "Pulse" -> {
                val loud = min(1f, lows * mult)
                sinceLoudest += ctx.dt
                val gone = min(1f, sinceLoudest / SHRINKS_IN_S).let { it * it }
                val left = loudest * (1 - gone)
                val swell = if (loud < left) left else { loudest = loud; sinceLoudest = 0f; loud }
                val word = words[focusedOn]
                drawWord(ctx, img, w, h, word, focusedOn, w / 2f, h / 2f, base * fitting(word) * (0.5f + 0.5f * swell), brightness(swell))
            }
            "Fade" -> {
                val b = brightness(lows * mult)
                if (words.size == 1) drawWord(ctx, img, w, h, words[0], 0, w / 2f, h / 2f, base * fitting(words[0]), kotlin.math.abs(1 - 2 * changed) * b)
                else {
                    val next = (focusedOn + 1) % words.size
                    drawWord(ctx, img, w, h, words[focusedOn], focusedOn, w / 2f, h / 2f, base * fitting(words[focusedOn]), (1 - changed) * b)
                    drawWord(ctx, img, w, h, words[next], next, w / 2f, h / 2f, base * fitting(words[next]), changed * b, add = true)
                }
            }
        }
    }

    private fun wordColor(ctx: RenderContext, index: Int): Int =
        if (ctx.p.b("use_gradient")) ctx.grad(if (words.size > 1) index.toFloat() / (words.size - 1) else 0f) else ctx.p.color("text_color")

    /**
     * Draws [word] centred on ([cx], [cy]) with [scale] LEDs per font pixel (nearest neighbour,
     * so it stays sharp), at brightness [alpha]; [add] adds to what is there (for cross-fades).
     */
    private fun drawWord(ctx: RenderContext, img: IntArray, w: Int, h: Int, word: Word, index: Int,
                         cx: Float, cy: Float, scale: Float, alpha: Float, add: Boolean = false) {
        if (alpha <= 0f || scale <= 0f) return
        val color = Rgb.scale(wordColor(ctx, index), alpha.coerceIn(0f, 1f))
        val left = cx - word.cols.size * scale / 2
        val top = cy - PixelFont.CAP_HEIGHT * scale / 2
        val x0 = max(0, floor(left).toInt()); val x1 = min(w - 1, floor(left + word.cols.size * scale).toInt())
        val y0 = max(0, floor(top).toInt()); val y1 = min(h - 1, floor(top + PixelFont.HEIGHT * scale).toInt())
        for (py in y0..y1) {
            val row = floor((py + 0.5f - top) / scale).toInt()
            if (row !in 0 until PixelFont.HEIGHT) continue
            for (px in x0..x1) {
                val col = floor((px + 0.5f - left) / scale).toInt()
                if (col !in word.cols.indices || word.cols[col] and (1 shl row) == 0) continue
                val i = py * w + px
                img[i] = if (add) Rgb.add(img[i], color) else color
            }
        }
    }

    private fun sideScroll(ctx: RenderContext, img: IntArray, w: Int, h: Int, base: Float, lows: Float, mult: Float) {
        val p = ctx.p
        val scale = base.toInt()
        val textW = colMask.size * scale
        val speed = p.f("speed_option_1")
        if (speed <= 0f) {
            x = (w - textW) / 2f
        } else {
            val boost = if (p.b("option_1")) 1f + lows * mult else 1f
            val step = speed * boost * (w / 2f) * ctx.dt
            if (scrollsRight) {
                if (x.isNaN() || x + textW < 0f) x = -textW.toFloat()
                x += step
                if (x > w) x = -textW.toFloat()
            } else {
                if (x.isNaN() || x > w) x = w.toFloat()
                x -= step
                if (x + textW < 0f) x = w.toFloat()
            }
        }

        val alpha = if (p.b("alpha")) minOf(1f, 0.1f + lows * mult) else 1f
        val y0 = (h - PixelFont.CAP_HEIGHT * scale) / 2
        val left = floor(x).toInt()
        for (c in colMask.indices) {
            val mask = colMask[c]
            if (mask == 0) continue
            val sx = left + c * scale
            if (sx >= w || sx + scale <= 0) continue
            val color = Rgb.scale(wordColor(ctx, colWord[c]), alpha)
            for (r in 0 until PixelFont.HEIGHT) {
                if (mask and (1 shl r) == 0) continue
                for (dy in 0 until scale) {
                    val py = y0 + r * scale + dy
                    if (py !in 0 until h) continue
                    for (dx in 0 until scale) {
                        val px = sx + dx
                        if (px in 0 until w) img[py * w + px] = color
                    }
                }
            }
        }
    }
}

package app.touchfx

import app.touchfx.audio.AudioAnalyzer
import app.touchfx.audio.AudioFrame
import app.touchfx.effects.EffectInfo
import app.touchfx.effects.Effects
import app.touchfx.effects.FxRandom
import app.touchfx.effects.Palettes
import app.touchfx.effects.ParamValues
import app.touchfx.effects.RenderContext
import app.touchfx.effects.Rgb
import app.touchfx.effects.Touch
import app.touchfx.effects.blurChannel
import app.touchfx.engine.BeatClock
import app.touchfx.engine.EffectClock
import app.touchfx.engine.XyPad
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.Deflater
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Writes the frames for the effect preview page (docs/effects, served by GitHub Pages): every
 * effect rendered with its default settings and the Rainbow palette while a made-up 120 BPM track
 * plays, touch effects with a scripted finger. Skipped unless TOUCHFX_PREVIEW is set; see
 * docs/DEVELOPMENT.md.
 */
class EffectPreviewExport {
    private val rate = AudioAnalyzer.SAMPLE_RATE
    private val hop = rate / 60
    private val strip = 60
    private val cols = 32
    private val rows = 16
    private val warmUpFrames = 4 * 60   // lets the tempo tracker lock on and effects settle
    private val recordFrames = 8 * 60   // 4 bars at 120 BPM
    private val keepEvery = 3           // 20 frames a second in the page
    /** Settings the preview uses instead of an effect's defaults. */
    private val previewSettings = mapOf(
        // White paint on black reads more clearly than rainbow paint over a rainbow base.
        "touch_paint2d" to mapOf("base" to "Black", "brush" to "Colour", "brush_color" to 0xFFFFFF),
    )

    @Test
    fun export() {
        assumeTrue("set TOUCHFX_PREVIEW=1 to write the effect preview", !System.getenv("TOUCHFX_PREVIEW").isNullOrBlank())
        val dir = File("../docs/effects")  // tests run in the app folder

        val audio = music()
        val touches = List(audio.size) { fingerAt(it) }
        // Each effect's frames go into a file of their own, which the page loads only when needed.
        val fxDir = File(dir, "fx")
        fxDir.mkdirs()
        fxDir.listFiles()?.filter { it.name.endsWith(".js") }?.forEach { it.delete() }
        val effects = JSONArray()
        var total = 0L
        for (info in Effects.all) {
            val (meta, packed) = renderEffect(info, audio, touches)
            effects.put(meta)
            val file = File(fxDir, "${meta.getString("file")}.js")
            file.writeText("TOUCHFX_FX(${JSONObject.quote(info.id)}, \"$packed\");\n")
            total += file.length()
        }

        val kept = (warmUpFrames until audio.size step keepEvery)
        val levels = ByteArray(kept.count() * 4)
        kept.forEachIndexed { i, k ->
            val f = audio[k]
            levels[i * 4] = level(f.power[1]); levels[i * 4 + 1] = level(f.power[2])
            levels[i * 4 + 2] = level(f.power[3]); levels[i * 4 + 3] = if (f.beatPulse > 0.5f) 1 else 0
        }
        val fingers = JSONArray()
        for (k in kept) fingers.put(touches[k].firstOrNull()?.let { JSONArray().put(round3(it.x)).put(round3(it.y)) } ?: JSONObject.NULL)

        val data = JSONObject()
            .put("fps", 60 / keepEvery).put("frames", kept.count())
            .put("strip", strip).put("cols", cols).put("rows", rows)
            .put("palette", "Rainbow")
            .put("music", if (System.getenv("TOUCHFX_PREVIEW_AUDIO").isNullOrBlank()) "a made-up 120 BPM track"
                else "a real track (${audio.last().bpm.roundToInt()} BPM)")
            .put("categories", JSONArray(app.touchfx.effects.EffectCategory.entries.map {
                JSONObject().put("id", it.name.lowercase()).put("title", it.title)
            }))
            .put("levels", pack(levels))
            .put("fingers", fingers)
            .put("effects", effects)
        File(dir, "effects.js").writeText("window.TOUCHFX_EFFECTS = $data;\n")
        println("Effect preview written to ${dir.canonicalPath} (${Effects.all.size} effects, ${total / 1000} KB of frames)")
    }

    private fun renderEffect(info: EffectInfo, audio: List<AudioFrame>, touches: List<List<Touch>>): Pair<JSONObject, String> {
        FxRandom.source = Random(7)
        val n = if (info.is2d) cols * rows else strip
        val p = ParamValues(info.params, previewSettings[info.id] ?: emptyMap())
        val mirror = !info.is2d && p.b("mirror")
        val flip = !info.is2d && p.b("flip")
        val renderN = if (mirror) (n + 1) / 2 else n
        val ctx = RenderContext().apply {
            this.p = p; palette = Palettes.get("rainbow"); this.rows = if (info.is2d) this@EffectPreviewExport.rows else 1
            dt = 1f / 60; segmentOf = IntArray(renderN)
        }
        val effect = info.create()
        val clock = EffectClock()
        val timing = XyPad.timing(info.id)
        val beats = BeatClock()
        val work = IntArray(renderN)
        val r = FloatArray(renderN); val g = FloatArray(renderN); val b = FloatArray(renderN); val tmp = FloatArray(renderN)
        val colours = IntArray((recordFrames / keepEvery) * n)
        var w = 0
        var offset = 0f
        for (k in audio.indices) {
            ctx.audio = audio[k]; ctx.time = k / 60.0
            ctx.loopBeat = beats.update(ctx.audio, ctx.dt)
            ctx.touches = if (info.touch) touches[k] else emptyList()
            val roll = p.f("gradient_roll")
            offset = if (roll > 0f) (offset + roll / renderN).let { it - it.toInt() } else 0f
            ctx.gradientOffset = offset
            clock.render(effect, timing, 1f, ctx, work)
            val blur = p.f("blur")
            if (blur >= 0.3f && !info.is2d) {
                for (i in 0 until renderN) { val c = work[i]; r[i] = Rgb.r(c).toFloat(); g[i] = Rgb.g(c).toFloat(); b[i] = Rgb.b(c).toFloat() }
                blurChannel(r, tmp, blur); blurChannel(g, tmp, blur); blurChannel(b, tmp, blur)
                for (i in 0 until renderN) work[i] = Rgb.of(r[i].toInt(), g[i].toInt(), b[i].toInt())
            }
            if (k < warmUpFrames || (k - warmUpFrames) % keepEvery != 0) continue
            for (i in 0 until n) {
                // As in LightEngine: mirror spreads the first pixel from the middle, flip reverses.
                val j = if (flip) n - 1 - i else i
                val c = work[if (mirror) (abs(2 * j - (n - 1)) / 2).coerceAtMost(renderN - 1) else j]
                colours[w++] = c and 0xFFFFFF
            }
        }
        val meta = JSONObject()
            .put("id", info.id).put("name", info.name).put("category", info.category.name.lowercase())
            .put("description", info.description).put("is2d", info.is2d).put("touch", info.touch)
            .put("audio", info.audioReactive).put("composite", info.composite)
            .put("touchHint", info.touchHint ?: JSONObject.NULL)
            .put("file", info.id.replace(Regex("[^A-Za-z0-9_-]"), "_"))
        return meta to pack(indexed(colours))
    }

    /**
     * The frames as one palette of at most 256 colours plus one byte per pixel: the number of
     * colours less one, the colours (3 bytes each), then the pixels. Exact when the effect uses
     * 256 colours or fewer, else the palette comes from median cut refined by two k-means passes.
     */
    private fun indexed(px: IntArray): ByteArray {
        val counts = HashMap<Int, Int>()
        for (c in px) counts.merge(c, 1, Int::plus)
        val unique = counts.keys.toIntArray()
        val palette = if (unique.size <= 256) unique else quantise(unique, IntArray(unique.size) { counts[unique[it]]!! })
        val index = HashMap<Int, Int>(unique.size * 2)
        for (c in unique) index[c] = nearest(palette, c)
        val out = ByteArray(1 + palette.size * 3 + px.size)
        out[0] = (palette.size - 1).toByte()
        palette.forEachIndexed { i, c ->
            out[1 + i * 3] = Rgb.r(c).toByte(); out[2 + i * 3] = Rgb.g(c).toByte(); out[3 + i * 3] = Rgb.b(c).toByte()
        }
        val base = 1 + palette.size * 3
        for (i in px.indices) out[base + i] = index[px[i]]!!.toByte()
        return out
    }

    private fun quantise(colours: IntArray, weights: IntArray): IntArray {
        // Median cut: split the box with the widest weighted spread at its weighted median.
        val boxes = mutableListOf(colours.indices.toList())
        fun ch(c: Int, k: Int) = (c shr (16 - 8 * k)) and 0xFF
        fun spread(box: List<Int>): Pair<Int, Long> {
            var best = 0; var bestRange = -1
            for (k in 0..2) {
                var lo = 255; var hi = 0
                for (i in box) { val v = ch(colours[i], k); if (v < lo) lo = v; if (v > hi) hi = v }
                if (hi - lo > bestRange) { bestRange = hi - lo; best = k }
            }
            return best to bestRange.toLong() * box.sumOf { weights[it].toLong() }.let { Math.sqrt(it.toDouble()).toLong() + 1 }
        }
        while (boxes.size < 256) {
            val scored = boxes.map { if (it.size < 2) -1 to -1L else spread(it) }
            val pick = scored.indices.maxBy { scored[it].second }
            if (scored[pick].second <= 0) break
            val k = scored[pick].first
            val sorted = boxes[pick].sortedBy { ch(colours[it], k) }
            val half = sorted.sumOf { weights[it].toLong() } / 2
            var acc = 0L; var cut = 1
            for ((j, i) in sorted.withIndex()) { acc += weights[i]; if (acc >= half) { cut = (j + 1).coerceIn(1, sorted.size - 1); break } }
            boxes[pick] = sorted.subList(0, cut)
            boxes.add(sorted.subList(cut, sorted.size))
        }
        var palette = IntArray(boxes.size) { b -> mean(boxes[b], colours, weights) }
        // Two k-means passes: every colour to its nearest palette entry, then the entries to their means.
        repeat(2) {
            val groups = Array(palette.size) { mutableListOf<Int>() }
            for (i in colours.indices) groups[nearest(palette, colours[i])].add(i)
            palette = IntArray(palette.size) { b -> if (groups[b].isEmpty()) palette[b] else mean(groups[b], colours, weights) }
        }
        return palette.distinct().toIntArray()
    }

    private fun mean(members: List<Int>, colours: IntArray, weights: IntArray): Int {
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (i in members) { val w = weights[i].toLong(); r += Rgb.r(colours[i]) * w; g += Rgb.g(colours[i]) * w; b += Rgb.b(colours[i]) * w; n += w }
        return Rgb.of(((r + n / 2) / n).toInt(), ((g + n / 2) / n).toInt(), ((b + n / 2) / n).toInt())
    }

    private fun nearest(palette: IntArray, c: Int): Int {
        val r = Rgb.r(c); val g = Rgb.g(c); val b = Rgb.b(c)
        var best = 0; var bestD = Int.MAX_VALUE
        for (i in palette.indices) {
            val p = palette[i]
            val dr = Rgb.r(p) - r; val dg = Rgb.g(p) - g; val db = Rgb.b(p) - b
            val d = 3 * dr * dr + 4 * dg * dg + 2 * db * db
            if (d < bestD) { bestD = d; best = i; if (d == 0) break }
        }
        return best
    }

    /** A made-up track: kick on every beat, bass line, snare on 2 and 4, hi-hats, a simple tune. */
    /**
     * The music the effects play to: a real track when TOUCHFX_PREVIEW_AUDIO names an audio file
     * (decoded with ffmpeg, from TOUCHFX_PREVIEW_START seconds in, 60 by default), otherwise a
     * made-up 120 BPM beat. Only what the analyser hears goes into the page, never the sound.
     */
    private fun music(): List<AudioFrame> {
        val file = System.getenv("TOUCHFX_PREVIEW_AUDIO")
        return if (file.isNullOrBlank()) madeUpMusic() else realMusic(File(file), System.getenv("TOUCHFX_PREVIEW_START")?.toDoubleOrNull() ?: 60.0)
    }

    private fun realMusic(file: File, start: Double): List<AudioFrame> {
        require(file.isFile) { "no audio file at $file" }
        val frames = warmUpFrames + recordFrames
        val proc = ProcessBuilder("ffmpeg", "-v", "error", "-ss", start.toString(), "-i", file.path,
            "-t", (frames / 60.0 + 1).toString(), "-ac", "1", "-ar", rate.toString(), "-f", "f32le", "-")
            .redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val bytes = proc.inputStream.readBytes()
        check(proc.waitFor() == 0) { "ffmpeg could not read $file" }
        val samples = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        check(samples.remaining() >= frames * hop) { "$file is too short after ${start}s" }
        val analyzer = AudioAnalyzer()
        val buf = FloatArray(hop)
        return List(frames) { k ->
            samples.get(buf)
            analyzer.push(buf, hop)
            analyzer.analyze((k + 1) * 1_000_000_000L / 60)
        }
    }

    private fun madeUpMusic(): List<AudioFrame> {
        val analyzer = AudioAnalyzer()
        val noise = Random(1)
        val beat = rate / 2
        val bass = doubleArrayOf(55.0, 55.0, 65.4, 49.0)            // A1 A1 C2 G1, a bar each
        val tune = doubleArrayOf(440.0, 523.3, 659.3, 587.3, 523.3, 440.0, 392.0, 493.9)
        var last = 0f
        val buf = FloatArray(hop)
        return List(warmUpFrames + recordFrames) { k ->
            for (i in 0 until hop) {
                val t = k * hop + i
                val inBeat = t % beat
                val beatNo = t / beat
                val s = inBeat.toDouble() / rate
                val kick = sin(2 * PI * (50 + 60 * exp(-s * 30)) * s) * exp(-s * 12) * 0.7
                val bassF = bass[(beatNo / 4) % 4]
                val off = ((t + beat / 2) % beat).toDouble() / rate
                val bassNote = sin(2 * PI * bassF * 2 * t / rate) * exp(-off * 5) * 0.25
                val n = noise.nextFloat() * 2 - 1
                val hiss = n - last; last = n
                val snare = if (beatNo % 2 == 1) n * exp(-s * 18) * 0.35 else 0.0
                val hat = hiss * exp(-((t % (beat / 4)).toDouble() / rate) * 60) * 0.12
                val note = tune[beatNo % tune.size]
                val lead = sin(2 * PI * note * t / rate) * 0.12 * (0.6 + 0.4 * exp(-s * 4))
                buf[i] = (kick + bassNote + snare + hat + lead).toFloat()
            }
            analyzer.push(buf, hop)
            analyzer.analyze((k + 1) * 1_000_000_000L / 60)
        }
    }

    /** One finger: a stroke of 0.75 s, then 0.5 s off, each stroke in a different place. */
    private fun fingerAt(k: Int): List<Touch> {
        val cycle = 75; val down = 45
        val stroke = k / cycle; val f = k % cycle
        if (f >= down) return emptyList()
        val q = f / (down - 1f)
        val paths = listOf(
            floatArrayOf(0.1f, 0.3f, 0.6f, 0.7f), floatArrayOf(0.9f, 0.5f, 0.35f, 0.2f),
            floatArrayOf(0.45f, 0.85f, 0.55f, 0.15f), floatArrayOf(0.2f, 0.8f, 0.95f, 0.4f),
        )
        val (x0, y0, x1, y1) = paths[stroke % paths.size].toList()
        val e = q * q * (3 - 2 * q)
        return listOf(Touch(x0 + (x1 - x0) * e, y0 + (y1 - y0) * e + 0.08f * sin(q * PI).toFloat(), stroke + 1L))
    }

    private fun level(v: Float) = (v.coerceIn(0f, 1f) * 255).toInt().toByte()
    private fun round3(v: Float) = Math.round(v * 1000) / 1000.0

    /** Deflate, then base64: the page inflates it with DecompressionStream. */
    private fun pack(raw: ByteArray): String {
        val d = Deflater(9)
        d.setInput(raw); d.finish()
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(65536)
        while (!d.finished()) out.write(chunk, 0, d.deflate(chunk))
        d.end()
        return Base64.getEncoder().encodeToString(out.toByteArray())
    }
}

package app.touchfx.effects

/** One step of a pattern track, like a pad on a drum machine. */
enum class Hit(val char: Char, val level: Float) {
    OFF('.', 0f),
    SOFT('o', Pattern.SOFT_LEVEL),
    LOUD('X', 1f);

    /** What a tap on the step makes of it: off → loud → soft → off. */
    fun next(): Hit = when (this) {
        OFF -> LOUD
        LOUD -> SOFT
        SOFT -> OFF
    }

    companion object {
        fun of(c: Char): Hit = when (c) {
            'X', 'x' -> LOUD
            'o', 'O' -> SOFT
            else -> OFF
        }
    }
}

/**
 * A drum-machine pattern for Segment Chase: [tracks] rows (one per device of a group, or per
 * part of a strip) of [steps] steps, each off, soft or loud. It is saved as text in the effect's
 * settings, one row per track separated by `|`: `X` loud, `o` soft, `.` off, e.g.
 * `"X...X...|..o...o."`. Text that doesn't fit is read as well as possible, never refused.
 * Rows beyond the light's tracks are kept, so a pattern survives moving to a smaller group.
 */
class Pattern(val steps: Int, val tracks: List<List<Hit>>) {
    /** The hit on [track] at [step]; tracks the pattern has no row for are silent. */
    fun hit(track: Int, step: Int): Hit = tracks.getOrNull(track)?.getOrNull(step) ?: Hit.OFF

    /** The pattern with [track]'s [step] set to [hit], adding empty rows as needed. */
    fun with(track: Int, step: Int, hit: Hit): Pattern {
        require(step in 0 until steps && track >= 0)
        val rows = tracks.toMutableList()
        while (rows.size <= track) rows += List(steps) { Hit.OFF }
        rows[track] = rows[track].toMutableList().also { it[step] = hit }
        return Pattern(steps, rows)
    }

    /** The pattern with [count] steps (1..[MAX_STEPS]): longer adds silent steps, shorter cuts off the end. */
    fun withSteps(count: Int): Pattern {
        val n = count.coerceIn(1, MAX_STEPS)
        return Pattern(n, tracks.map { row -> List(n) { row.getOrElse(it) { Hit.OFF } } })
    }

    /** The pattern with every step of [track] off. */
    fun clearTrack(track: Int): Pattern =
        if (track !in tracks.indices) this else Pattern(steps, tracks.mapIndexed { k, row -> if (k == track) List(steps) { Hit.OFF } else row })

    fun format(): String = tracks.joinToString("|") { row -> row.joinToString("") { it.char.toString() } }
        .ifEmpty { ".".repeat(steps) }

    override fun equals(other: Any?) = other is Pattern && other.steps == steps && other.tracks == tracks
    override fun hashCode() = steps * 31 + tracks.hashCode()
    override fun toString() = format()

    companion object {
        const val MAX_STEPS = 16
        const val MAX_TRACKS = 16
        /** Brightness of a soft step (a loud one is full). */
        const val SOFT_LEVEL = 0.3f

        /** Kick, snare and hi-hat on the first three tracks, a fill on the fourth. */
        const val DEFAULT = "X...X...X...X...|....X.......X...|..o...o...o...o.|X.....X...X..oo."

        fun empty(steps: Int, tracks: Int) = Pattern(steps.coerceIn(1, MAX_STEPS), List(tracks.coerceIn(0, MAX_TRACKS)) { List(steps.coerceIn(1, MAX_STEPS)) { Hit.OFF } })

        /** Reads a saved pattern; the longest row sets the step count (at most [MAX_STEPS]). */
        fun parse(text: String): Pattern {
            val rows = text.split('|').map { it.trim() }.take(MAX_TRACKS)
            val steps = rows.maxOf { it.length }.coerceIn(1, MAX_STEPS)
            val tracks = rows.map { row -> List(steps) { Hit.of(row.getOrElse(it) { '.' }) } }
            // A lone empty row is "no tracks yet", not one silent track.
            return Pattern(steps, if (rows.size == 1 && rows[0].isEmpty()) emptyList() else tracks)
        }
    }
}

/** An effect that plays a [Pattern]; the editor shows the step it is on. */
interface PatternPlayer {
    /** Pattern step playing (0-based), or -1 when no pattern plays. */
    val patternStep: Int
}

/** Keeps the parsed pattern while its text stays the same, so it isn't read every frame. */
class PatternCache {
    private var text: String? = null
    private var parsed = Pattern.parse("")

    fun get(value: String): Pattern {
        if (value != text) { text = value; parsed = Pattern.parse(value) }
        return parsed
    }
}

/** A drum-machine pattern (see [Pattern]), edited on its own grid screen. */
class PatternParam(key: String, label: String, override val default: String = Pattern.DEFAULT) : Param(key, label)

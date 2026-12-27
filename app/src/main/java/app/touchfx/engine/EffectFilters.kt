package app.touchfx.engine

import app.touchfx.effects.EffectInfo

/** A chip in the effect picker: each one narrows the list to effects with that property. */
enum class EffectTag(val label: String) {
    FAVOURITE("Favourites"),
    TOUCH("Touch"),
    ONE_D("1d"),
    TWO_D("2d"),
    BEAT("On the beat"),
    MUSIC("Music"),
    NO_MUSIC("No music"),
}

/**
 * Rules of the effect picker's filters; free of Android so they can be unit tested. Chips that
 * are on must all match ("show only"); 1d / 2d and Music / No music each exclude each other.
 */
object EffectFilters {
    private val opposite = mapOf(
        EffectTag.ONE_D to EffectTag.TWO_D, EffectTag.TWO_D to EffectTag.ONE_D,
        EffectTag.MUSIC to EffectTag.NO_MUSIC, EffectTag.NO_MUSIC to EffectTag.MUSIC,
    )

    /** The chips a light offers: 1d / 2d only on a matrix, since a strip only gets 1d effects. */
    fun offeredTags(matrix: Boolean): List<EffectTag> =
        EffectTag.entries.filter { matrix || (it != EffectTag.ONE_D && it != EffectTag.TWO_D) }

    fun matches(info: EffectInfo, tag: EffectTag, favourites: Set<String>): Boolean = when (tag) {
        EffectTag.FAVOURITE -> info.id in favourites
        EffectTag.TOUCH -> info.touch
        EffectTag.ONE_D -> !info.is2d
        EffectTag.TWO_D -> info.is2d
        EffectTag.BEAT -> XyPad.timing(info.id) == Timing.BEAT
        EffectTag.MUSIC -> info.audioReactive
        EffectTag.NO_MUSIC -> !info.audioReactive
    }

    /** Search by name or description, ignoring case; a blank query matches everything. */
    fun matchesQuery(info: EffectInfo, query: String): Boolean {
        val q = query.trim()
        return q.isEmpty() || info.name.contains(q, ignoreCase = true) || info.description.contains(q, ignoreCase = true)
    }

    /** The effects in [all] that match every tag in [tags] and the search [query], in their order. */
    fun filter(all: List<EffectInfo>, tags: Set<EffectTag>, favourites: Set<String>, query: String = ""): List<EffectInfo> =
        all.filter { e -> matchesQuery(e, query) && tags.all { matches(e, it, favourites) } }

    /** Switches [tag] on or off; switching it on switches its opposite off. */
    fun toggle(selected: Set<EffectTag>, tag: EffectTag): Set<EffectTag> =
        if (tag in selected) selected - tag else selected - setOfNotNull(opposite[tag]) + tag

    /** How many effects each chip would leave if it were (or stays) on, given the other chips. */
    fun counts(all: List<EffectInfo>, selected: Set<EffectTag>, favourites: Set<String>, query: String = ""): Map<EffectTag, Int> =
        EffectTag.entries.associateWith { tag ->
            val withTag = if (tag in selected) selected else toggle(selected, tag)
            filter(all, withTag, favourites, query).size
        }

    /** The picker's order: group by group (as EffectCategory lists them), catalogue order inside a group. */
    fun pickerOrder(all: List<EffectInfo>): List<EffectInfo> = all.sortedBy { it.category.ordinal }

    /**
     * The effect [delta] (+1 next, -1 previous) steps from [current] among [shown], which is in
     * [order]'s order; it wraps around at the ends. If [current] isn't among [shown] (the filters
     * hide it), the step goes to the nearest shown effect after or before it in [order]. Null when
     * nothing is shown.
     */
    fun step(order: List<EffectInfo>, shown: List<EffectInfo>, current: String, delta: Int): EffectInfo? {
        if (shown.isEmpty()) return null
        val at = shown.indexOfFirst { it.id == current }
        if (at >= 0) return shown[Math.floorMod(at + delta, shown.size)]
        val pos = order.indexOfFirst { it.id == current }
        val rank = shown.associateWith { e -> order.indexOf(e) }
        return if (delta > 0) shown.firstOrNull { rank.getValue(it) > pos } ?: shown.first()
        else shown.lastOrNull { rank.getValue(it) < pos } ?: shown.last()
    }

    /** Adds [id] to [favourites], or takes it out if it is there. */
    fun toggleFavourite(favourites: Set<String>, id: String): Set<String> =
        if (id in favourites) favourites - id else favourites + id
}

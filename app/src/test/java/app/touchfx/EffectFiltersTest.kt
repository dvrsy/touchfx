package app.touchfx

import app.touchfx.effects.Effects
import app.touchfx.engine.EffectFilters
import app.touchfx.engine.EffectTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectFiltersTest {
    private val all = Effects.all
    private fun ids(tags: Set<EffectTag>, fav: Set<String> = emptySet(), q: String = "") =
        EffectFilters.filter(all, tags, fav, q).map { it.id }

    @Test
    fun noChipsShowEverythingInOrder() {
        assertEquals(all.map { it.id }, ids(emptySet()))
    }

    @Test
    fun touchChipShowsExactlyTheTouchEffects() {
        assertEquals(
            setOf("touch_plasma", "touch_paint", "touch_flick", "touch_plasma2d", "touch_paint2d",
                "touch_ink2d", "touch_lava2d", "touch_spotlight2d"),
            ids(setOf(EffectTag.TOUCH)).toSet(),
        )
    }

    @Test
    fun chipsNarrowTogether() {
        assertEquals(setOf("touch_plasma", "touch_paint", "touch_flick"), ids(setOf(EffectTag.TOUCH, EffectTag.ONE_D)).toSet())
        assertTrue(ids(setOf(EffectTag.TWO_D)).all { Effects.info(it).is2d })
        assertTrue(ids(setOf(EffectTag.ONE_D)).none { Effects.info(it).is2d })
    }

    @Test
    fun onTheBeatShowsTheTempoEffects() {
        assertEquals(setOf("bar", "multiBar", "strobe", "segment_chase", "effect_chase"), ids(setOf(EffectTag.BEAT)).toSet())
    }

    @Test
    fun musicAndNoMusicSplitTheList() {
        val music = ids(setOf(EffectTag.MUSIC)); val quiet = ids(setOf(EffectTag.NO_MUSIC))
        assertEquals(all.size, music.size + quiet.size)
        assertTrue("rainbow" in quiet && "energy" in music)
    }

    @Test
    fun oppositeChipsSwitchEachOtherOff() {
        assertEquals(setOf(EffectTag.TWO_D), EffectFilters.toggle(setOf(EffectTag.ONE_D), EffectTag.TWO_D))
        assertEquals(setOf(EffectTag.TOUCH, EffectTag.NO_MUSIC), EffectFilters.toggle(setOf(EffectTag.TOUCH, EffectTag.MUSIC), EffectTag.NO_MUSIC))
        assertEquals(emptySet<EffectTag>(), EffectFilters.toggle(setOf(EffectTag.TOUCH), EffectTag.TOUCH))
    }

    @Test
    fun favouritesAndSearch() {
        val fav = EffectFilters.toggleFavourite(EffectFilters.toggleFavourite(emptySet(), "fire"), "rainbow")
        assertEquals(listOf("fire", "rainbow").sorted(), ids(setOf(EffectTag.FAVOURITE), fav).sorted())
        assertEquals(setOf("rainbow"), EffectFilters.toggleFavourite(fav, "fire"))
        assertTrue(ids(emptySet(), q = " PLASMA ").containsAll(listOf("touch_plasma", "touch_plasma2d", "plasma2d", "plasmawled")))
        assertTrue("texter2d" in ids(emptySet(), q = "text"))  // found by its description
    }

    @Test
    fun countsSayWhatEachChipWouldLeave() {
        val c = EffectFilters.counts(all, setOf(EffectTag.TOUCH), emptySet())
        assertEquals(8, c[EffectTag.TOUCH])
        assertEquals(3, c[EffectTag.ONE_D])
        assertEquals(5, c[EffectTag.TWO_D])
        assertEquals(0, c[EffectTag.FAVOURITE])
        // an opposite chip counts as if it replaced its partner
        assertEquals(EffectFilters.filter(all, setOf(EffectTag.NO_MUSIC), emptySet()).size,
            EffectFilters.counts(all, setOf(EffectTag.MUSIC), emptySet())[EffectTag.NO_MUSIC])
    }

    @Test
    fun stripsAreNotOfferedTheDimensionChips() {
        assertFalse(EffectTag.TWO_D in EffectFilters.offeredTags(matrix = false))
        assertFalse(EffectTag.ONE_D in EffectFilters.offeredTags(matrix = false))
        assertEquals(EffectTag.entries, EffectFilters.offeredTags(matrix = true))
    }

    // ---------------------------------------------------------------- stepping through effects

    private val order = EffectFilters.pickerOrder(all)
    private fun step(current: String, delta: Int, shown: List<String> = order.map { it.id }) =
        EffectFilters.step(order, shown.map { Effects.info(it) }, current, delta)?.id

    @Test
    fun pickerOrderGoesGroupByGroupAndKeepsTheCatalogueOrderInside() {
        assertEquals(all.size, order.size)
        assertEquals(order.map { it.category.ordinal }.sorted(), order.map { it.category.ordinal })
        val touch = all.filter { it.category.name == "TOUCH" }.map { it.id }
        assertEquals(touch, order.take(touch.size).map { it.id })
    }

    @Test
    fun nextAndPreviousFollowThePickerAndWrapAround() {
        val ids = order.map { it.id }
        assertEquals(ids[1], step(ids[0], +1))
        assertEquals(ids[0], step(ids[1], -1))
        assertEquals(ids.first(), step(ids.last(), +1))
        assertEquals(ids.last(), step(ids.first(), -1))
    }

    @Test
    fun stepsStayInsideTheFilteredEffects() {
        val fav = listOf("fire", "rainbow", "plasma2d").map { Effects.info(it) }
        val shown = order.filter { it in fav }.map { it.id }
        assertEquals(shown[1], step(shown[0], +1, shown))
        assertEquals(shown[0], step(shown.last(), +1, shown))
        // The current effect is hidden by the filters: go to the nearest shown one on that side.
        val hidden = order.first { it.id !in shown && order.indexOf(it) > order.indexOfFirst { e -> e.id == shown[0] } &&
            order.indexOf(it) < order.indexOfFirst { e -> e.id == shown[1] } }.id
        assertEquals(shown[1], step(hidden, +1, shown))
        assertEquals(shown[0], step(hidden, -1, shown))
        assertEquals(null, step("fire", +1, emptyList()))
    }
}

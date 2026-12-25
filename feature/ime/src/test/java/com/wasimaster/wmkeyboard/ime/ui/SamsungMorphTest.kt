package com.wasimaster.wmkeyboard.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Samsung's candidate morph: which letters survive a change, and its timing. */
class SamsungMorphTest {

    @Test
    fun `growth at the end is not single segment`() {
        // Samsung's gate: an append cascades multi-section; only a prepend
        // or a suffix delete takes the single-segment regime.
        val plan = SamsungMorph.plan("the", "they")
        assertFalse(plan.fallback)
        assertFalse(plan.singleSegment)
        assertEquals(listOf(0 to 0, 1 to 1, 2 to 2), plan.indelibles.map { it.prev to it.next })
        assertEquals(1, plan.sections.size)
        assertEquals(0, plan.sections[0].prevLen)
        assertEquals(1, plan.sections[0].nextLen)
    }

    @Test
    fun `shrink at the end is a single segment too`() {
        val plan = SamsungMorph.plan("they", "the")
        assertTrue(plan.singleSegment)
        assertEquals(1, plan.sections[0].prevLen)
        assertEquals(0, plan.sections[0].nextLen)
        assertTrue(SamsungMorph.plan("abc", "xabc").singleSegment)
        assertFalse(SamsungMorph.plan("hell", "hello").singleSegment)
    }

    @Test
    fun `no shared letters is one whole-word section`() {
        val plan = SamsungMorph.plan("cat", "dog")
        assertFalse(plan.fallback)
        assertFalse(plan.singleSegment)
        assertTrue(plan.indelibles.isEmpty())
        assertEquals(1, plan.sections.size)
        assertEquals(3, plan.sections[0].prevLen)
        assertEquals(3, plan.sections[0].nextLen)
    }

    @Test
    fun `repeated letters match greedily like Samsung`() {
        // Equal forward/reverse passes: Samsung keeps the reverse one, so
        // aa -> aaa anchors on the last two a's.
        val plan = SamsungMorph.plan("aa", "aaa")
        assertEquals(listOf(0 to 1, 1 to 2), plan.indelibles.map { it.prev to it.next })
    }

    @Test
    fun `spaces are never indelible`() {
        val plan = SamsungMorph.plan("ab cd", "ab ce")
        assertEquals(listOf(0, 1, 3), plan.indelibles.map { it.prev })
    }

    @Test
    fun `a middle change splits into sections around the survivors`() {
        val plan = SamsungMorph.plan("hello", "hallo")
        assertFalse(plan.singleSegment)
        // h survives, e->a changes, llo survives.
        assertEquals(listOf(0, 2, 3, 4), plan.indelibles.map { it.prev })
        assertEquals(1, plan.sections.size)
        assertEquals(1, plan.sections[0].prevStart)
        assertEquals(1, plan.sections[0].nextStart)
    }

    @Test
    fun `the leading section is right-aligned and the rest are not`() {
        val plan = SamsungMorph.plan("xcat", "ycatx")
        assertTrue(plan.sections.first().rightAligned)
        assertTrue(plan.sections.drop(1).none { it.rightAligned })
    }

    @Test
    fun `complex empty and far-apart words fall back`() {
        assertTrue(SamsungMorph.plan("", "word").fallback)
        assertTrue(SamsungMorph.plan("word", "").fallback)
        assertTrue(SamsungMorph.plan("win", "🏆").fallback)
        assertTrue(SamsungMorph.plan("a", "abcdefghijklmnopq").fallback)
        assertFalse(SamsungMorph.plan("hello", "hallo").fallback)
    }

    @Test
    fun `a section cascade still ends inside the total`() {
        // charMs = total / (len * 0.3 + 1); last char starts at (len-1)*0.3*charMs.
        val total = 300f
        for (len in 1..12) {
            val charMs = SamsungMorph.charMs(total, len, len)
            val lastEnd = (len - 1) * charMs * 0.3f + charMs
            assertTrue("len $len ends at $lastEnd", lastEnd <= total + 0.01f)
        }
        // Samsung truncates jMin: 300 / 1.9 = 157.89 -> 157.
        assertEquals(157f, SamsungMorph.charMs(300f, 3, 3), DELTA)
        assertEquals(230f, SamsungMorph.charMs(300f, 1, 1), DELTA)
    }

    @Test
    fun `rapid alpha completes at two thirds`() {
        assertEquals(0f, SamsungMorph.rapidAlpha(0f), DELTA)
        assertEquals(1f, SamsungMorph.rapidAlpha(2f / 3f), DELTA)
        assertEquals(1f, SamsungMorph.rapidAlpha(1f), DELTA)
    }

    @Test
    fun `interruption halves the run and speed never stretches it`() {
        assertEquals(300, SamsungMorph.totalMs(300, interruptedEarly = false))
        assertEquals(150, SamsungMorph.totalMs(300, interruptedEarly = true))
        assertEquals(300, SamsungMorph.baseMs(1f))
        assertEquals(300, SamsungMorph.baseMs(0.5f))
        assertEquals(150, SamsungMorph.baseMs(2f))
        // A medium or low class phone starts at 150 and stays there
        // at every speed: the floor and the class total are one.
        assertEquals(150, SamsungMorph.baseMs(1f, deviceTotalMs = 150))
        assertEquals(150, SamsungMorph.baseMs(0.5f, deviceTotalMs = 150))
        assertEquals(150, SamsungMorph.baseMs(2f, deviceTotalMs = 150))
    }

    @Test
    fun `sub-progress clamps to its window`() {
        assertEquals(0f, SamsungMorph.sub(25f, delayMs = 50f, durMs = 250f), DELTA)
        assertEquals(0.5f, SamsungMorph.sub(175f, delayMs = 50f, durMs = 250f), DELTA)
        assertEquals(1f, SamsungMorph.sub(400f, delayMs = 50f, durMs = 250f), DELTA)
    }

    @Test
    fun `unrelated words still morph as one section`() {
        // Samsung has no similarity gate: no shared letters is one
        // whole-word section cascading per character.
        val plan = SamsungMorph.plan("hello", "thanks")
        assertFalse(plan.fallback)
        assertEquals(1, plan.sections.size)
    }

    @Test
    fun `fallback sides are whole-word only when complex empty or far apart`() {
        val emoji = SamsungMorph.plan("win", "🏆")
        assertTrue(emoji.fallback)
        assertFalse(emoji.prevWhole)
        assertTrue(emoji.nextWhole)
        val fromEmpty = SamsungMorph.plan("", "word")
        assertTrue(fromEmpty.prevWhole)
        assertFalse(fromEmpty.nextWhole)
        val farApart = SamsungMorph.plan("a", "abcdefghijklmnopq")
        assertTrue(farApart.prevWhole)
        assertTrue(farApart.nextWhole)
    }

    @Test
    fun `a fallback cascade runs past the total by its stagger`() {
        // Each char runs the full total, 25 ms apart: total + 25 * (n - 1).
        assertEquals(75, SamsungMorph.fallbackExtensionMs("", "word"))
        assertEquals(50, SamsungMorph.fallbackExtensionMs("win", "🏆"))
        assertEquals(0, SamsungMorph.fallbackExtensionMs("", "a"))
        // The ordinary morph and whole-word fallbacks end inside the total.
        assertEquals(0, SamsungMorph.fallbackExtensionMs("hello", "hallo"))
        assertEquals(0, SamsungMorph.fallbackExtensionMs("a", "abcdefghijklmnopq"))
    }

    @Test
    fun `a growing right-aligned section runs past the total`() {
        // One leaving char, twelve entering, right-aligned: Samsung
        // delays the entering side by 11 intervals of 19 and cascades
        // 12 chars of 65, so the last ends at 483, not 300, and its
        // animator set total says so.
        assertEquals(183, SamsungMorph.timelineExtensionMs("xabc", "yyyyyyyyyyyyabc", 300))
        // Ordinary sections and the single segment end inside it.
        assertEquals(0, SamsungMorph.timelineExtensionMs("hello", "hallo", 300))
        assertEquals(0, SamsungMorph.timelineExtensionMs("abc", "xabc", 300))
        // A fallback cascade extends by its stagger, as before.
        assertEquals(75, SamsungMorph.timelineExtensionMs("", "word", 300))
    }

    @Test
    fun `section anchor is a start x, clamped, not a right edge`() {
        // Character start x positions in slot coordinates, 10px cells.
        fun lefts(n: Int): (Int) -> Float = { it * 10f }
        fun widths(@Suppress("UNUSED_PARAMETER") i: Int): Float = 10f
        // Right-aligned leading section x -> yy before "cat": Samsung
        // anchors at the last section character's start, so the drift
        // is next start 10 minus prev start 0, not the right edges
        // (20 minus 10 would also be 10 here, so use uneven widths
        // below to tell them apart).
        val leading = SamsungMorph.Section(0, 0, 0, 1, rightAligned = true)
        assertEquals(
            10f,
            SamsungMorph.sectionAnchorDx(leading, 4, 5, lefts(4), ::widths, lefts(5)),
            DELTA,
        )
        // Empty entering side of a leading section clamps to the
        // first character of the new word: 0 minus prev start 0.
        val prependGone = SamsungMorph.Section(0, 0, 0, -1, rightAligned = true)
        assertEquals(
            0f,
            SamsungMorph.sectionAnchorDx(prependGone, 4, 3, lefts(4), ::widths, lefts(3)),
            DELTA,
        )
        // Left-aligned section anchors at its first character.
        val trailing = SamsungMorph.Section(3, 3, 3, 4, rightAligned = false)
        assertEquals(
            0f,
            SamsungMorph.sectionAnchorDx(trailing, 4, 5, lefts(4), ::widths, lefts(5)),
            DELTA,
        )
        // Left-aligned with an empty leaving side adds the clamped
        // leaving character's width, anchoring at the old word's
        // end: next start 45 (centred 5px right) minus (30 + 10).
        val append = SamsungMorph.Section(4, 3, 4, 4, rightAligned = false)
        assertEquals(
            5f,
            SamsungMorph.sectionAnchorDx(
                append, 4, 5, lefts(4), ::widths, { it * 10f + 5f },
            ),
            DELTA,
        )
    }

    @Test
    fun `the three interpolators keep their exact control points`() {
        // Sampled at the quarter points of each curve's own window.
        // Fade/scale (0.33, 0, 0.3, 1) over a 300 ms step.
        assertEquals(0f, SamsungMorph.fadeScaleFraction(0f, 0f, 300f), CURVE_DELTA)
        assertEquals(0.2585f, SamsungMorph.fadeScaleFraction(75f, 0f, 300f), CURVE_DELTA)
        assertEquals(0.7368f, SamsungMorph.fadeScaleFraction(150f, 0f, 300f), CURVE_DELTA)
        assertEquals(0.9486f, SamsungMorph.fadeScaleFraction(225f, 0f, 300f), CURVE_DELTA)
        assertEquals(1f, SamsungMorph.fadeScaleFraction(300f, 0f, 300f), CURVE_DELTA)
        // Slide (0.4, 0.2, 0, 1), delayed 50 and running total-50 in
        // the multi-section regime: still at the start through the
        // delay, at its midpoint value 175 ms in, done at the total.
        assertEquals(0f, SamsungMorph.slideFraction(50f, 300f, singleSegment = false), CURVE_DELTA)
        assertEquals(
            0.4903f,
            SamsungMorph.slideFraction(112.5f, 300f, singleSegment = false),
            CURVE_DELTA,
        )
        assertEquals(
            0.8867f,
            SamsungMorph.slideFraction(175f, 300f, singleSegment = false),
            CURVE_DELTA,
        )
        assertEquals(
            0.9794f,
            SamsungMorph.slideFraction(237.5f, 300f, singleSegment = false),
            CURVE_DELTA,
        )
        assertEquals(1f, SamsungMorph.slideFraction(300f, 300f, singleSegment = false), CURVE_DELTA)
        // The single segment slides on the main curve, no delay.
        assertEquals(
            0.7368f,
            SamsungMorph.slideFraction(150f, 300f, singleSegment = true),
            CURVE_DELTA,
        )
        // Whole-word entering (0.22, 0.25, 0, 1) over the full total.
        assertEquals(0.6756f, SamsungMorph.wholeNextFraction(75f, 300f), CURVE_DELTA)
        assertEquals(0.9047f, SamsungMorph.wholeNextFraction(150f, 300f), CURVE_DELTA)
        assertEquals(0.9813f, SamsungMorph.wholeNextFraction(225f, 300f), CURVE_DELTA)
        assertEquals(1f, SamsungMorph.wholeNextFraction(300f, 300f), CURVE_DELTA)
    }

    @Test
    fun `scale endpoints are 0_7 per character and 0_9 whole-word`() {
        assertEquals(0.7f, SamsungMorph.charScale(entering = true, 0f), DELTA)
        assertEquals(0.85f, SamsungMorph.charScale(entering = true, 0.5f), DELTA)
        assertEquals(1f, SamsungMorph.charScale(entering = true, 1f), DELTA)
        assertEquals(1f, SamsungMorph.charScale(entering = false, 0f), DELTA)
        assertEquals(0.85f, SamsungMorph.charScale(entering = false, 0.5f), DELTA)
        assertEquals(0.7f, SamsungMorph.charScale(entering = false, 1f), DELTA)
        // The single segment never scales, at any fraction.
        assertEquals(1f, SamsungMorph.charScale(entering = true, 0f, singleSegment = true), DELTA)
        assertEquals(1f, SamsungMorph.charScale(entering = false, 1f, singleSegment = true), DELTA)
        assertEquals(0.9f, SamsungMorph.wholeScale(entering = true, 0f), DELTA)
        assertEquals(0.95f, SamsungMorph.wholeScale(entering = true, 0.5f), DELTA)
        assertEquals(1f, SamsungMorph.wholeScale(entering = true, 1f), DELTA)
        assertEquals(1f, SamsungMorph.wholeScale(entering = false, 0f), DELTA)
        assertEquals(0.9f, SamsungMorph.wholeScale(entering = false, 1f), DELTA)
    }

    @Test
    fun `the indelible size factor lerps between the autosized sizes`() {
        // 12dp floor to 17dp full: the slice is cut from the new
        // layout, so the factor is the lerped size over 17.
        assertEquals(12f / 17f, SamsungMorph.indelibleSizeFactor(12f, 17f, 0f), DELTA)
        assertEquals(14.5f / 17f, SamsungMorph.indelibleSizeFactor(12f, 17f, 0.5f), DELTA)
        assertEquals(1f, SamsungMorph.indelibleSizeFactor(12f, 17f, 1f), DELTA)
        // Shrinking the other way starts above 1 and lands at 1.
        assertEquals(17f / 12f, SamsungMorph.indelibleSizeFactor(17f, 12f, 0f), DELTA)
        assertEquals(1f, SamsungMorph.indelibleSizeFactor(17f, 12f, 1f), DELTA)
        // Equal sizes never scale; an unusable size never guesses.
        assertEquals(1f, SamsungMorph.indelibleSizeFactor(17f, 17f, 0.5f), DELTA)
        assertEquals(1f, SamsungMorph.indelibleSizeFactor(Float.NaN, 17f, 0.5f), DELTA)
        assertEquals(1f, SamsungMorph.indelibleSizeFactor(12f, 0f, 0.5f), DELTA)
    }

    @Test
    fun `only one section with a big length change pivots on the left`() {
        // One section, length change past 2: left edge and baseline.
        assertTrue(SamsungMorph.sectionPivotLeft(SamsungMorph.plan("a", "abcd")))
        // A suffix delete is the single segment: it never scales, so
        // the pivot never applies however big the change.
        assertFalse(SamsungMorph.sectionPivotLeft(SamsungMorph.plan("abcd", "a")))
        // A change of 2 or less scales about the character centre.
        assertFalse(SamsungMorph.sectionPivotLeft(SamsungMorph.plan("a", "abc")))
        assertFalse(SamsungMorph.sectionPivotLeft(SamsungMorph.plan("cat", "dog")))
        // Two sections never pivot left, however big the change.
        assertFalse(SamsungMorph.sectionPivotLeft(SamsungMorph.plan("xcatx", "ycatyzzzz")))
    }

    @Test
    fun `a plan only draws the displayed forms it was built for`() {
        val plan = SamsungMorph.plan("internat…ly", "internat…lly")
        assertTrue(SamsungMorph.planMatches(plan, "internat…ly", "internat…lly"))
        // The slot narrowed mid-morph and re-ellipsized shorter: the
        // stale plan's indices no longer describe the new layout.
        assertFalse(SamsungMorph.planMatches(plan, "internat…ly", "inter…lly"))
        assertFalse(SamsungMorph.planMatches(plan, "inter…ly", "internat…lly"))
    }

    @Test
    fun `alpha truncates to integer paint steps`() {
        // Samsung lerps integer alpha endpoints and truncates:
        // entering at half is 127, never 128; leaving matches.
        assertEquals(127f / 255f, SamsungMorph.quantizeAlpha(0.5f), DELTA)
        assertEquals(0f, SamsungMorph.quantizeAlpha(0f), DELTA)
        assertEquals(1f, SamsungMorph.quantizeAlpha(1f), DELTA)
        assertEquals(254f / 255f, SamsungMorph.quantizeAlpha(0.999f), DELTA)
    }

    private companion object {
        const val DELTA = 0.001f

        /** CubicBezierEasing approximates the curve; samples allow for that. */
        const val CURVE_DELTA = 0.002f
    }
}

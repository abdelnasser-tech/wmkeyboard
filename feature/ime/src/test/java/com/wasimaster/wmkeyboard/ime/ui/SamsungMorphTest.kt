package com.wasimaster.wmkeyboard.ime.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Samsung's candidate morph: which letters survive a change, and its timing. */
class SamsungMorphTest {

    @Test
    fun `growth at the end is a single segment`() {
        val plan = SamsungMorph.plan("the", "they")
        assertFalse(plan.fallback)
        assertTrue(plan.singleSegment)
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
        val plan = SamsungMorph.plan("aa", "aaa")
        assertEquals(listOf(0 to 0, 1 to 1), plan.indelibles.map { it.prev to it.next })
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
        assertEquals(300f / 1.9f, SamsungMorph.charMs(300f, 3, 3), DELTA)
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
    }

    @Test
    fun `sub-progress clamps to its window`() {
        assertEquals(0f, SamsungMorph.sub(25f, delayMs = 50f, durMs = 250f), DELTA)
        assertEquals(0.5f, SamsungMorph.sub(175f, delayMs = 50f, durMs = 250f), DELTA)
        assertEquals(1f, SamsungMorph.sub(400f, delayMs = 50f, durMs = 250f), DELTA)
    }

    @Test
    fun `unrelated words do not morph`() {
        with(SamsungMorph) {
            assertTrue(plan("the", "they").worthMorphing())
            assertTrue(plan("sorry", "sore").worthMorphing())
            assertFalse(plan("salam", "she").worthMorphing())
            assertFalse(plan("hello", "thanks").worthMorphing())
        }
    }

    private companion object {
        const val DELTA = 0.001f
    }
}

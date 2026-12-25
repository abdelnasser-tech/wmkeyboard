package com.wasimaster.wmkeyboard.ime.ui

import com.wasimaster.wmkeyboard.core.settings.SuggestionMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The suggestion strip's fades: how far in they are, and what a key going down does to them. */
class StripFadeTest {

    @Test
    fun `a fade runs straight from one end to the other`() {
        assertEquals(0f, stripFadeAt(0f, 1f, elapsedMs = 0, durationMs = 80, touched = false), DELTA)
        assertEquals(0.5f, stripFadeAt(0f, 1f, elapsedMs = 40, durationMs = 80, touched = false), DELTA)
        assertEquals(1f, stripFadeAt(0f, 1f, elapsedMs = 80, durationMs = 80, touched = false), DELTA)
        assertEquals(0.25f, stripFadeAt(1f, 0f, elapsedMs = 60, durationMs = 80, touched = false), DELTA)
    }

    @Test
    fun `a frame stamped before the fade began does not run it backwards`() {
        assertEquals(1f, stripFadeAt(1f, 0f, elapsedMs = -5, durationMs = 80, touched = false), DELTA)
    }

    @Test
    fun `a key going down ends a fade where it was headed`() {
        assertEquals(1f, stripFadeAt(0f, 1f, elapsedMs = 8, durationMs = 80, touched = true), DELTA)
        assertEquals(0f, stripFadeAt(1f, 0f, elapsedMs = 8, durationMs = 80, touched = true), DELTA)
    }

    /** YWM: Yandex dissolves over 100 ms inside its 200 ms settle; Samsung's fade-in is its full 300 ms run. */
    @Test
    fun `the Yandex and Samsung fades run at their own pace`() {
        assertEquals(100, StripWordFade.YANDEX_WORD_FADE_MS)
        assertEquals(300, StripWordFade.SAMSUNG_WORD_FADE_MS)
        assertEquals(wordMs(SuggestionMotion.SAMSUNG), StripWordFade.SAMSUNG_WORD_FADE_MS)
        assertTrue(StripWordFade.YANDEX_WORD_FADE_MS < wordMs(SuggestionMotion.YANDEX))
    }

    @Test
    fun `each style fades at its own pace, and the picked ones at the short one`() {
        assertEquals(100, stripWordFadeMs(SuggestionMotion.YANDEX))
        assertEquals(300, stripWordFadeMs(SuggestionMotion.SAMSUNG))
        assertEquals(StripWordFade.WORD_FADE_MS, stripWordFadeMs(SuggestionMotion.OFF))
        assertEquals(StripWordFade.WORD_FADE_MS, stripWordFadeMs(SuggestionMotion.BOUNCE))
    }

    @Test
    fun `a Yandex fade is half in at 50 ms and a Samsung one at 150`() {
        val yandex = StripWordFade.YANDEX_WORD_FADE_MS
        assertEquals(0.5f, stripFadeAt(0f, 1f, elapsedMs = 50, durationMs = yandex, touched = false), DELTA)
        assertEquals(1f, stripFadeAt(0f, 1f, elapsedMs = 100, durationMs = yandex, touched = false), DELTA)
        val samsung = StripWordFade.SAMSUNG_WORD_FADE_MS
        assertEquals(0.5f, stripFadeAt(0f, 1f, elapsedMs = 150, durationMs = samsung, touched = false), DELTA)
        assertEquals(1f, stripFadeAt(0f, 1f, elapsedMs = 300, durationMs = samsung, touched = false), DELTA)
    }

    @Test
    fun `the first words are simply there`() {
        val fade = StripWordFade()
        val run = fade.show(listOf("the"), animate = true)
        assertEquals(1f, fade.progress(run), DELTA)
    }

    @Test
    fun `changed words start from nothing and unchanged ones stay put`() {
        val fade = StripWordFade()
        val first = fade.show(listOf("the", "then"), animate = true)
        val second = fade.show(listOf("the", "they"), animate = true)
        assertNotEquals(first, second)
        assertEquals("a word that changed", 0f, fade.progress(second), DELTA)
        assertEquals("a word that did not", 1f, fade.progress(first), DELTA)
    }

    @Test
    fun `the same words again start nothing`() {
        val fade = StripWordFade()
        val run = fade.show(listOf("the"), animate = true)
        assertEquals(run, fade.show(listOf("the"), animate = true))
        assertEquals(1f, fade.progress(run), DELTA)
    }

    @Test
    fun `with the fade off changed words are there at once`() {
        val fade = StripWordFade()
        fade.show(listOf("the"), animate = true)
        val run = fade.show(listOf("they"), animate = false)
        assertEquals(1f, fade.progress(run), DELTA)
    }

    @Test
    fun `rapid Samsung runs animate and halve when interrupted early`() {
        // Samsung never snaps a run for arriving quickly: a change in the
        // first half of the previous run halves the new one to 150 ms.
        val fade = StripWordFade()
        fade.show(listOf("the"), animate = true, baseDurationMs = 300)
        val run = fade.show(listOf("they"), animate = true, baseDurationMs = 300)
        assertEquals(0f, fade.progress(run), DELTA)
        assertEquals(300, fade.runDurationMs)
        val interrupted = fade.show(listOf("them"), animate = true, baseDurationMs = 300)
        assertEquals(0f, fade.progress(interrupted), DELTA)
        assertEquals(150, fade.runDurationMs)
    }

    @Test
    fun `a Samsung fallback cascade extends the clock past the total`() {
        val fade = StripWordFade()
        fade.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true)
        // A new second slot cascades in per character: 300 + 25 * 4.
        fade.show(listOf("the", "wordy"), animate = true, baseDurationMs = 300, morphClock = true)
        assertEquals(300, fade.morphDurationMs)
        assertEquals(400, fade.runDurationMs)
    }

    @Test
    fun `the system animator scale squeezes the Samsung clock`() {
        val fade = StripWordFade()
        fade.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f)
        fade.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f)
        // Timeline parts still time against 300; the wall clock halves.
        assertEquals(300, fade.morphDurationMs)
        assertEquals(150, fade.runDurationMs)
        // Interrupted early, the halved 150 timeline plays in 75.
        fade.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f)
        assertEquals(150, fade.morphDurationMs)
        assertEquals(75, fade.runDurationMs)
    }

    @Test
    fun `the system animator scale stretches the Samsung clock and floors at zero`() {
        val fade = StripWordFade()
        fade.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 2f)
        fade.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 2f)
        // Timeline parts still time against 300; the wall clock doubles.
        assertEquals(300, fade.morphDurationMs)
        assertEquals(600, fade.runDurationMs)
        // Interrupted early, the halved 150 timeline plays in 300.
        fade.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 2f)
        assertEquals(150, fade.morphDurationMs)
        assertEquals(300, fade.runDurationMs)
        // Scale 0 ends the run at once, never a zero-length clock.
        val off = StripWordFade()
        off.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0f)
        off.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0f)
        assertEquals(300, off.morphDurationMs)
        assertEquals(1, off.runDurationMs)
    }

    @Test
    fun `a section cascade past the total extends the Samsung clock`() {
        val fade = StripWordFade()
        fade.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true)
        fade.show(
            listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300, morphClock = true,
        )
        assertEquals(300, fade.morphDurationMs)
        assertEquals(483, fade.runDurationMs)
    }

    @Test
    fun `Samsung's long interval uses its own average`() {
        // Gaps divided by the count, minus 1: two updates 400 ms
        // apart average 199 and are not long; 502 apart is 250.
        assertTrue(samsungTypingIntervalLong(listOf(0L)))
        assertTrue(!samsungTypingIntervalLong(listOf(0L, 400L)))
        assertTrue(samsungTypingIntervalLong(listOf(0L, 502L)))
        assertTrue(!samsungTypingIntervalLong(listOf(0L, 300L, 600L)))
        assertTrue(samsungTypingIntervalLong(listOf(0L, 377L, 754L)))
    }

    @Test
    fun `a change past the third slot does not restart the Samsung clock`() {
        val fade = StripWordFade()
        fade.show(listOf("the", "then", "them", "extra"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val run = fade.show(listOf("they", "then", "them", "extra"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val phantom = fade.show(listOf("they", "then", "them", "other"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 200L)
        assertEquals(run, phantom)
        assertEquals(300, fade.runDurationMs)
        // Past half of the real run: the phantom at 200 must not
        // become the run this change is judged interrupted against.
        fade.show(listOf("them", "then", "them", "other"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 250L)
        assertEquals(300, fade.runDurationMs)
    }

    @Test
    fun `candidate updates past the third slot still count toward the typing interval`() {
        val fade = StripWordFade()
        fade.show(listOf("the", "they", "them", "then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(listOf("the", "they", "them", "these"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 100L)
        fade.show(listOf("the", "they", "them", "those"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 200L)
        assertTrue(!fade.typingIntervalLong())
    }

    @Test
    fun `a surviving slot keeps its own pace when the next set lands`() {
        val fade = StripWordFade()
        fade.show(listOf("the", "then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val firstRun = fade.show(listOf("they", "then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val secondRun = fade.show(listOf("them", "then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 100L)
        assertEquals(150, fade.runDurationMs)
        // The clock snapped to 0 for the second run; the surviving
        // first run reads gated time at its start, 100 of its 300.
        assertEquals(100f / 300f, fade.progress(firstRun), DELTA)
        assertEquals(0f, fade.progress(secondRun), DELTA)
    }

    private companion object {
        const val DELTA = 0.001f
    }
}

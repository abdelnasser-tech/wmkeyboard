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
        fade.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val run = fade.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        assertEquals(0f, fade.progress(run), DELTA)
        assertEquals(300, fade.runDurationMs)
        val interrupted = fade.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 50L)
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
    fun `the animator scale truncates the wall clock as setDuration does`() {
        // ValueAnimator.setDuration keeps (long)(duration * scale):
        // the 483 ms cascade timeline at 0.5 is 241 ms of wall,
        // truncated, never rounded up to 242.
        val fade = StripWordFade()
        fade.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f)
        fade.show(
            listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300,
            morphClock = true, animatorScale = 0.5f,
        )
        assertEquals(300, fade.morphDurationMs)
        assertEquals(241, fade.runDurationMs)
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

    @Test
    fun `each slot is halved by its own animator, not its neighbour's`() {
        // Slot 0 cascades past the total to 483, slot 1 ends at 300.
        // A change at 200 is inside slot 0's first half and past
        // slot 1's, so Samsung halves slot 0 alone.
        val fade = StripWordFade()
        fade.show(listOf("xabc", "hello"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(
            listOf("yyyyyyyyyyyyabc", "hallo"), animate = true, baseDurationMs = 300,
            morphClock = true, nowMs = 0L,
        )
        assertEquals(483, fade.runDurationMs)
        val run = fade.show(
            listOf("yyyyyyyyyyyyabd", "hallo2"), animate = true, baseDurationMs = 300,
            morphClock = true, nowMs = 200L,
        )
        assertEquals(150, fade.morphDurationMsFor(run, slot = 0))
        assertEquals(300, fade.morphDurationMsFor(run, slot = 1))
    }

    @Test
    fun `a slot that sat the last run out is not halved by it`() {
        // Slot 1 never animated, so its change 100 ms into slot 0's
        // run takes the full total, as Samsung's untouched slot does.
        val fade = StripWordFade()
        fade.show(listOf("the", "then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(listOf("they", "then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val run = fade.show(
            listOf("they", "them"), animate = true, baseDurationMs = 300,
            morphClock = true, nowMs = 100L,
        )
        assertEquals(300, fade.morphDurationMsFor(run, slot = 1))
        assertEquals(300, fade.runDurationMs)
    }

    @Test
    fun `a slot on the shorter total lands before the strip clock`() {
        // Slot 0 interrupted into 150 beside slot 1's full 300: at
        // the clock's start both read 0, and slot 0's own total is
        // the one its draw times against.
        val fade = StripWordFade()
        fade.show(listOf("xabc", "hello"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(
            listOf("yyyyyyyyyyyyabc", "hallo"), animate = true, baseDurationMs = 300,
            morphClock = true, nowMs = 0L,
        )
        val run = fade.show(
            listOf("yyyyyyyyyyyyabd", "hallo2"), animate = true, baseDurationMs = 300,
            morphClock = true, nowMs = 200L,
        )
        assertEquals(0f, fade.progress(run, slot = 0), DELTA)
        assertEquals(0f, fade.elapsedMs(run, slot = 0), DELTA)
        assertEquals(300, fade.morphDurationMs)
    }

    @Test
    fun `the every-other-frame gate holds odd frames and always lands`() {
        // Gate on: even frames draw, odd frames hold the last step.
        assertTrue(stripFadeFrameDraws(0, elapsedMs = 0, durationMs = 300, touched = false, everyOtherFrame = true))
        assertTrue(!stripFadeFrameDraws(1, elapsedMs = 8, durationMs = 300, touched = false, everyOtherFrame = true))
        assertTrue(stripFadeFrameDraws(2, elapsedMs = 17, durationMs = 300, touched = false, everyOtherFrame = true))
        assertTrue(!stripFadeFrameDraws(3, elapsedMs = 25, durationMs = 300, touched = false, everyOtherFrame = true))
        // Gate off: every frame draws.
        assertTrue(stripFadeFrameDraws(1, elapsedMs = 8, durationMs = 300, touched = false, everyOtherFrame = false))
        // The final step lands even on a held frame, and so does a touch.
        assertTrue(stripFadeFrameDraws(1, elapsedMs = 300, durationMs = 300, touched = false, everyOtherFrame = true))
        assertTrue(stripFadeFrameDraws(1, elapsedMs = 8, durationMs = 300, touched = true, everyOtherFrame = true))
        // No time-based catch-up: a late odd frame still holds
        // while the gate is on, however long since the last frame.
        // Samsung's gate flips per delivered vsync, not per
        // millisecond, so a dropped frame does not draw early.
        assertTrue(!stripFadeFrameDraws(1, elapsedMs = 17, durationMs = 300, touched = false, everyOtherFrame = true))
        assertTrue(!stripFadeFrameDraws(3, elapsedMs = 50, durationMs = 300, touched = false, everyOtherFrame = true))
    }

    @Test
    fun `the high-refresh gate starts at 120 Hz, not above 60`() {
        // Samsung's flag is refresh rate at least 120: 90 and
        // 60 Hz panels draw every frame, 120 and up hold every
        // other one while the typing interval is long.
        assertTrue(!samsungHighRefreshRate(0f))
        assertTrue(!samsungHighRefreshRate(60f))
        assertTrue(!samsungHighRefreshRate(90f))
        assertTrue(!samsungHighRefreshRate(119.9f))
        assertTrue(samsungHighRefreshRate(120f))
        assertTrue(samsungHighRefreshRate(144f))
        assertTrue(!samsungHighRefreshRate(Float.NaN))
    }

    @Test
    fun `drawn steps per morph at 60, 90 and 120 Hz`() {
        // Frames landing inside a 300 ms morph at a long typing
        // interval: only 120 Hz gates, drawing every other frame
        // for 60 steps a second. 90 and 60 Hz are below Samsung's
        // threshold and draw every frame they are given.
        fun drawnSteps(refreshRate: Float): Int {
            var draws = 0
            var frame = 0
            while (true) {
                val now = Math.round(frame * 1000.0 / refreshRate)
                if (now >= 300) break
                val gate = samsungHighRefreshRate(refreshRate)
                if (stripFadeFrameDraws(frame, now, 300, touched = false, everyOtherFrame = gate)) draws++
                frame++
            }
            return draws
        }
        assertEquals(18, drawnSteps(120f))
        assertEquals(27, drawnSteps(90f))
        assertEquals(18, drawnSteps(60f))
    }

    @Test
    fun `a resting slot changing alone is not interrupted by its neighbour`() {
        // Samsung decides interruption per slot. Slot 0 morphs from
        // 0; at 100 ms, inside that morph's first half, only the
        // resting slot 1 changes, so it takes the full total.
        val fade = StripWordFade()
        fade.show(listOf("the", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(listOf("they", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(listOf("they", "those", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 100L)
        assertEquals(300, fade.morphDurationMs)
        assertEquals(300, fade.runDurationMs)
        // Control: the morphing slot itself changing at 100 halves.
        val control = StripWordFade()
        control.show(listOf("the", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        control.show(listOf("they", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        control.show(listOf("them", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 100L)
        assertEquals(150, control.morphDurationMs)
    }

    @Test
    fun `a slot is judged against its own timeline, not a neighbour's extension`() {
        // Slot 0's cascade extends its timeline to 483; slot 1's own
        // timeline is the plain 300. Slot 1 changing alone at 200 is
        // past half of its own 300, so no halving, even though 200
        // is inside half of the strip clock's 483.
        val fade = StripWordFade()
        fade.show(listOf("xabc", "hello", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        fade.show(listOf("yyyyyyyyyyyyabc", "hallo", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        assertEquals(483, fade.runDurationMs)
        fade.show(listOf("yyyyyyyyyyyyabc", "hello", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 200L)
        assertEquals(300, fade.morphDurationMs)
        assertEquals(300, fade.runDurationMs)
    }

    @Test
    fun `interruption is strict under half and never chains below 150`() {
        // Just under half of 300 halves; exactly half does not.
        val under = StripWordFade()
        under.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        under.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        under.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 149L)
        assertEquals(150, under.morphDurationMs)
        val atHalf = StripWordFade()
        atHalf.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        atHalf.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        atHalf.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 150L)
        assertEquals(300, atHalf.morphDurationMs)
        // Interrupting a halved run early sets 150 again, never 75.
        val chain = StripWordFade()
        chain.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        chain.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        chain.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 50L)
        assertEquals(150, chain.morphDurationMs)
        chain.show(listOf("then"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 100L)
        assertEquals(150, chain.morphDurationMs)
        assertEquals(150, chain.runDurationMs)
    }

    @Test
    fun `a surviving slot is not evicted by a burst of later sets`() {
        // Slot 0 morphs from 0 over 300. Eight later sets toggle
        // slot 1 inside that morph; the ninth run must not evict
        // slot 0's still-running morph into a snap to progress 1.
        val fade = StripWordFade()
        fade.show(listOf("the", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        val surviving = fade.show(listOf("they", "then", "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        for (i in 1..8) {
            val slot1 = if (i % 2 == 1) "those" else "then"
            fade.show(listOf("they", slot1, "them"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = i * 10L)
        }
        assertEquals(80f / 300f, fade.progress(surviving), DELTA)
    }

    @Test
    fun `animator scale truncates the cascade clock and its interruption boundary`() {
        // The 483 cascade at scale 0.5 runs 241 wall ms, the latest
        // truncated child end, not the rounded 242.
        val fade = StripWordFade()
        fade.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 0L)
        fade.show(listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 0L)
        assertEquals(241, fade.runDurationMs)
        // Play time is wall elapsed over the scale, truncated,
        // against half the unscaled 483 as a float, 241.5: 120
        // wall ms is play time 240 and halves; 121 is 242 and
        // does not.
        val under = StripWordFade()
        under.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 0L)
        under.show(listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 0L)
        under.show(listOf("yyyyyyyyyyyyabd"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 120L)
        assertEquals(150, under.morphDurationMs)
        val over = StripWordFade()
        over.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 0L)
        over.show(listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 0L)
        over.show(listOf("yyyyyyyyyyyyabd"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0.5f, nowMs = 121L)
        assertEquals(300, over.morphDurationMs)
        // At scale 1 the same odd timeline still halves at 241:
        // Samsung's half is the float 241.5, so 241 is under it
        // and only 242 is not. Integer-dividing the half to 241
        // wrongly took the full total at 241.
        val atScaleOne = StripWordFade()
        atScaleOne.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        atScaleOne.show(listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        atScaleOne.show(listOf("yyyyyyyyyyyyabd"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 241L)
        assertEquals(150, atScaleOne.morphDurationMs)
        val pastHalf = StripWordFade()
        pastHalf.show(listOf("xabc"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        pastHalf.show(listOf("yyyyyyyyyyyyabc"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 0L)
        pastHalf.show(listOf("yyyyyyyyyyyyabd"), animate = true, baseDurationMs = 300, morphClock = true, nowMs = 242L)
        assertEquals(300, pastHalf.morphDurationMs)
    }

    @Test
    fun `a run at animator scale zero interrupts nothing and NaN reads as one`() {
        // Scale 0 forces the set to its end at once, so the next set
        // at the same instant takes the full total, not the halved
        // one, and still lands on the 1 ms clock floor.
        val off = StripWordFade()
        off.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0f, nowMs = 0L)
        off.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0f, nowMs = 0L)
        off.show(listOf("them"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = 0f, nowMs = 0L)
        assertEquals(300, off.morphDurationMs)
        assertEquals(1, off.runDurationMs)
        val nan = StripWordFade()
        nan.show(listOf("the"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = Float.NaN, nowMs = 0L)
        nan.show(listOf("they"), animate = true, baseDurationMs = 300, morphClock = true, animatorScale = Float.NaN, nowMs = 0L)
        assertEquals(300, nan.runDurationMs)
    }

    @Test
    fun `a Samsung morph clock starts step-zero at its first frame`() {
        // Samsung stamps its animator at its first frame callback,
        // not when the set landed in composition a fraction of a
        // vsync earlier: the gated steps are then even (0, held,
        // 16.7, 33.3 at 120 Hz) instead of a near-duplicate first
        // step. The short fades keep their head start.
        assertEquals(1_000L, stripFadeStartMs(1_000L, firstFrameStepZero = true, firstStepMs = 0L))
        assertEquals(992L, stripFadeStartMs(1_000L, firstFrameStepZero = false, firstStepMs = 8L))
    }

    @Test
    fun `the interval verdict from a gap sum matches the list reading`() {
        // noteUpdate reads the verdict straight off its deque now;
        // the arithmetic is Samsung's either way.
        assertTrue(samsungIntervalLong(1, 0L))
        assertTrue(!samsungIntervalLong(2, 400L))
        assertTrue(samsungIntervalLong(2, 502L))
        assertTrue(!samsungIntervalLong(3, 600L))
        assertTrue(samsungIntervalLong(3, 754L))
    }

    private companion object {
        const val DELTA = 0.001f
    }
}

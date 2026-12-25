package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.wasimaster.wmkeyboard.core.settings.DeviceClass
import com.wasimaster.wmkeyboard.core.settings.MotionBudget
import com.wasimaster.wmkeyboard.core.settings.SuggestionMotion
import com.wasimaster.wmkeyboard.core.settings.SystemMotion

/*
 * The suggestion strip's own fades: the words taking the row from the tools,
 * and one set of words giving way to the next.
 *
 * Both follow two rules. They are short, and the next key ends them. A fade
 * asks for a frame on every vsync, and enough of those in a row fill the
 * window's buffer queue: each later frame then waits for a buffer, the key
 * bubble's included. Traced on a CPH2481, the strip's old third of a second
 * of fading put the second letter's bubble on screen 66 ms after the touch,
 * where a key pressed on a still strip shows its own in 38.
 */

/** Counts keys going down, for the strip's fades to end on. Plain, as nothing composes from it. */
internal object KeyTouches {
    @Volatile
    var count = 0
        private set

    fun note() {
        count++
    }
}

/**
 * Whether the strip changes without fading: a phone with no frames to spare,
 * either by its class or by what it is doing right now.
 */
internal fun stripFadesCut(): Boolean = ThemeFramePacing.budget != MotionBudget.NORMAL

/** A number that fades, read where it is drawn, so a step of it recomposes nothing. */
@Stable
internal class StripFade(initial: Float) {
    var value by mutableFloatStateOf(initial)
        private set

    fun snapTo(target: Float) {
        value = target
    }

    /**
     * Fades to [target] over [durationMs], or straight there once a key goes
     * down. Written inside the frame callback, so each step is drawn by the
     * frame that made it.
     *
     * Samsung's morph invalidates only every other frame on a display
     * whose refresh rate is 120 Hz or more while candidate updates
     * arrive at a long interval (see
     * [StripWordFade.typingIntervalLong]); [everyOtherFrame] asks for that
     * cadence. The animator value still advances on skipped frames, the
     * draw just holds the last shown step, and the final step always lands.
     *
     * With [firstFrameStepZero] the first frame callback is elapsed 0,
     * where a property animator starts: Samsung stamps its animator's
     * start at its first frame, not when the candidate set landed in
     * composition some fraction of a vsync earlier. Stamping at
     * composition made the first drawn step a near-duplicate of the
     * elapsed-0 frame the composition itself drew (0, then 1 to 8 ms,
     * then a held frame, then 16.7 ms steps at 120 Hz gated), an
     * uneven first step on every morph and every interruption, with up
     * to a millisecond of phase jitter from the two clocks' truncation.
     * Step-zero gives the even cadence Samsung draws: 0, held, 16.7,
     * 33.3, and a surviving slot beside the new run steps on the same
     * even grid instead of a small jump and a hold. The short fades
     * keep their [firstStepMs] head start instead.
     */
    suspend fun fadeTo(
        target: Float,
        durationMs: Int,
        easing: Easing = LinearEasing,
        endOnTouch: Boolean = true,
        everyOtherFrame: () -> Boolean = { false },
        firstStepMs: Long = FIRST_STEP_MS,
        firstFrameStepZero: Boolean = false,
    ) {
        val from = value
        if (from == target) return
        val touches = KeyTouches.count
        var startedAt = -1L
        var frame = 0
        while (value != target) {
            withFrameMillis { now ->
                // The short fades move on their first frame; a morph
                // sits at elapsed 0 there, as Samsung's animator does,
                // and writing the value it already holds invalidates
                // nothing.
                if (startedAt < 0L) startedAt = stripFadeStartMs(now, firstFrameStepZero, firstStepMs)
                val elapsed = now - startedAt
                val touched = endOnTouch && KeyTouches.count != touches
                // The gate is read on every frame, drawn or held:
                // Samsung reads its high-refresh flag on every animator
                // update, not only on the frames it might hold.
                if (stripFadeFrameDraws(
                        frame, elapsed, durationMs, touched, everyOtherFrame(),
                    )
                ) {
                    value = stripFadeAt(from, target, elapsed, durationMs, touched, easing)
                }
                frame++
            }
        }
    }

    private companion object {
        const val FIRST_STEP_MS = 8L
    }
}

/** Whether frame [frame] of a fade draws, or holds the last drawn step. */
internal fun stripFadeFrameDraws(
    frame: Int,
    elapsedMs: Long,
    durationMs: Int,
    touched: Boolean,
    everyOtherFrame: Boolean,
): Boolean =
    // Even frames always draw, odd frames hold while the gate is on,
    // and a touched or finished fade always lands its final step,
    // even on a frame the gate would have held. There is no
    // time-based catch-up: Samsung's gate is a boolean flipped by a
    // Choreographer callback posted on each animator update, so it
    // alternates per delivered vsync however late that vsync is. A
    // dropped frame at 120 Hz therefore holds the next delivered
    // frame exactly as a punctual one would, and the elapsed-time
    // value jumps to where the wall clock says it is when the
    // following frame draws. An adaptive panel leaving its 120 Hz
    // mode is caught by the gate turning off (see
    // [samsungHighRefreshRate]), not by frame deltas.
    touched || elapsedMs >= durationMs || frame % 2 == 0 || !everyOtherFrame

/** Where a fade's clock starts at its first frame callback [nowMs]; see [StripFade.fadeTo]. */
internal fun stripFadeStartMs(nowMs: Long, firstFrameStepZero: Boolean, firstStepMs: Long): Long =
    if (firstFrameStepZero) nowMs else nowMs - firstStepMs

/**
 * Samsung's high-refresh display mode flag: the display refresh
 * rate is 120 Hz or more. Below that, 90 and 60 Hz included, the
 * morph invalidates on every animator frame; at 120 Hz and above
 * it holds every other one while the typing interval is long, so
 * a 120 Hz panel draws 60 steps a second. Samsung recomputes the
 * flag when the display changes; reading the rate on every frame
 * here catches an adaptive panel switching modes mid-morph the
 * same way. A missing or unreadable rate is not high refresh.
 */
internal fun samsungHighRefreshRate(refreshRate: Float): Boolean =
    refreshRate >= 120f

/** Where a fade [from] one value to [target] is [elapsedMs] in; at its end once [touched]. */
internal fun stripFadeAt(
    from: Float,
    target: Float,
    elapsedMs: Long,
    durationMs: Int,
    touched: Boolean,
    easing: Easing = LinearEasing,
): Float =
    if (touched || elapsedMs >= durationMs) {
        target
    } else {
        from + (target - from) * easing.transform(elapsedMs.coerceAtLeast(0L).toFloat() / durationMs)
    }

/**
 * The cross-fade between one set of suggestions and the next, one clock for
 * the whole strip. Each word that changes notes the [run] it changed in, and
 * draws the old word out and the new one in by [progress]; a word that stayed
 * in its slot noted an earlier run and holds still.
 */
@Stable
internal class StripWordFade {
    private var shown: List<String>? = null
    private val fade = StripFade(1f)

    /** The latest change of words. */
    var run = 0
        private set

    /** How long the latest run takes on the wall clock. */
    var runDurationMs = WORD_FADE_MS
        private set

    /**
     * The latest run's morph total in Samsung timeline milliseconds: its
     * base, or the halved total when interrupted early. The draw times
     * its parts (50 ms slide delay, 25 ms fallback stagger) against
     * this, not [runDurationMs]: a fallback cascade extends the timeline
     * past it, and the system animator scale stretches or squeezes the
     * wall clock under it, neither of which moves the parts.
     */
    var morphDurationMs = WORD_FADE_MS
        private set

    /** The whole timeline: [morphDurationMs] plus any fallback stagger past it. */
    private var timelineDurationMs = WORD_FADE_MS

    /**
     * When the last candidate sets arrived, newest last, for Samsung's
     * frame cadence: it keeps the last three update times, calls the
     * interval long at 250 ms and over on its own average (the sum of
     * the gaps divided by the count, minus 1, not divided by the
     * number of gaps), and forgets them after a second without an
     * update. One or no updates is long.
     */
    private val updateTimesMs = ArrayDeque<Long>()
    private var intervalLong = true

    /** Whether candidate updates are arriving at Samsung's long interval. */
    fun typingIntervalLong(): Boolean = intervalLong

    private fun noteUpdate(nowMs: Long) {
        if (updateTimesMs.lastOrNull()?.let { nowMs - it >= UPDATE_MEMORY_MS } == true) {
            updateTimesMs.clear()
        }
        updateTimesMs.addLast(nowMs)
        while (updateTimesMs.size > 3) updateTimesMs.removeFirst()
        // Straight off the deque: copying it to a list on every
        // candidate update allocated in the composition that starts
        // the morph, the frame that can least spare it.
        var diffs = 0L
        var previousMs: Long? = null
        for (timeMs in updateTimesMs) {
            previousMs?.let { diffs += timeMs - it }
            previousMs = timeMs
        }
        intervalLong = samsungIntervalLong(updateTimesMs.size, diffs)
    }

    /**
     * One run's timing, kept after the next run starts: Samsung runs
     * one animator per slot, and a slot whose word survives into the
     * next set is left alone to finish its morph at its own pace
     * while the changed slots restart. This strip has one clock, so
     * an older run's progress is read off the current clock's gated
     * value, and the clock runs until the last kept run ends.
     *
     * The per-slot arrays hold the first three slots' own morph total,
     * whole timeline and wall length for the slots that changed in
     * this run, 0 for a slot that sat it out: Samsung decides each
     * slot's total from that slot's own previous animator (its play
     * time against half its total), so a slot beside a long fallback
     * cascade, or one that sat the last run out, is not halved by
     * its neighbours' clock. [wallMs] and [timelineMs] are the
     * longest changed slot's, the pace the one clock itself runs at.
     * A slot's wall length is its latest scaled child end with each
     * delay and duration truncated under the animator scale (see
     * [SamsungMorph.wallTimelineMs]), not its timeline times the
     * scale rounded: the 483 ms cascade at scale 0.5 runs 241 wall
     * ms, not 242.
     */
    private class RunTiming(
        val startMs: Long,
        val wallMs: Int,
        val timelineMs: Int,
        val morphMs: Int,
        // IntArrays, not lists: three boxed lists and their copies
        // were allocated on every candidate update, in composition.
        val slotMorphMs: IntArray = IntArray(0),
        val slotTimelineMs: IntArray = IntArray(0),
        val animatorScale: Float = 1f,
        val slotWallMs: IntArray = IntArray(0),
    )

    private val runTimings = LinkedHashMap<Int, RunTiming>()

    // The current run's timing, and the last older run a draw asked
    // for, held directly: progress and its neighbours are read per
    // slot per drawn frame, and each map lookup boxed the run id.
    // Steady state is the current run plus at most one surviving
    // older run, so both reads are allocation-free; a cache miss
    // still falls back to the map.
    private var currentTiming: RunTiming? = null
    private var cachedTimingRun = -1
    private var cachedTiming: RunTiming? = null

    private fun timingFor(changedIn: Int): RunTiming? {
        if (changedIn == run) return currentTiming
        if (changedIn == cachedTimingRun) return cachedTiming
        val timing = runTimings[changedIn]
        cachedTimingRun = changedIn
        cachedTiming = timing
        return timing
    }

    /**
     * Each of the first three slots' latest morph animator, for the
     * interrupted-under-half decision when that slot next changes.
     * A slot that sat a run out keeps its older timing here, as
     * Samsung's per-slot renderer keeps its animator; a finished
     * one simply fails the under-half test, as Samsung's nulled
     * animator does.
     */
    private class SlotTiming(
        val startMs: Long,
        val wallMs: Int,
        /** The slot animator set's unscaled total, extension included. */
        val timelineMs: Int,
        /** The animator scale the run started under; 0 ended it at once. */
        val animatorScale: Float,
    )

    private val slotTimings = arrayOfNulls<SlotTiming>(3)

    /**
     * Notes the [words] being composed. A change of them starts a new run in
     * this very composition, so its first frame draws the old words and not
     * the new ones at full strength. The first set, and any set while
     * [animate] is off, is simply there.
     *
     * [baseDurationMs] is the run's length at rest. A change to a slot
     * landing in the first half of that slot's own previous morph
     * halves a Samsung-length run to 150 ms, Samsung's own
     * interruption rule, decided per slot; Samsung never snaps a run
     * for arriving quickly, and neither does this.
     *
     * [morphClock] marks a Samsung morph run: its cascades can run
     * past the total, uncapped (see
     * [SamsungMorph.timelineExtensionMs]), so the clock is extended by
     * the longest run among the first three slots, the only ones
     * that morph. [animatorScale] is the system animator duration
     * scale, which Samsung's animator-driven morph obeys and this
     * hand-timed clock must fold in itself, per child and truncated
     * as the platform does: at 0.5 the 300 total plays in 150 wall
     * ms, its 50 slide delay in 25, and a 483 cascade in 241.
     */
    fun show(
        words: List<String>,
        animate: Boolean,
        baseDurationMs: Int = WORD_FADE_MS,
        morphClock: Boolean = false,
        animatorScale: Float = 1f,
        nowMs: Long = System.nanoTime() / 1_000_000L,
    ): Int {
        if (words == shown) return run
        val previous = shown
        noteUpdate(nowMs)
        // Samsung animates only the first three slots; a change past
        // them (the deep end of a scrolling strip) swaps instantly
        // there and must not restart this clock, snap a surviving
        // slot's gated value, or become the run the next real change
        // is judged interrupted against. The update still counts
        // toward the typing interval above: Samsung's cadence
        // classifier sees candidate updates, not morph starts.
        if (animate && morphClock && previous != null &&
            firstThreeEqual(words, previous)
        ) {
            shown = words
            return run
        }
        val first = previous == null
        shown = words
        run++
        // A scale the settings cannot hold still must not break the
        // clock: NaN reads as the default 1, a negative as off. The
        // platform scale itself is only ever 0, 0.5, 1, 1.5, 2, 5
        // or 10 from developer options.
        val scale = when {
            animatorScale.isNaN() -> 1f
            animatorScale < 0f -> 0f
            else -> animatorScale
        }
        // Samsung compares each slot's old animator play time with
        // half its total duration and sets that slot's new total
        // from the answer alone: 150 under half, the class base
        // otherwise, a finished or never-started animator taking
        // the base. The gated fade value lags play time by up to a
        // skipped frame, so the wall clock decides here, not the
        // last drawn step. Each changed slot also extends by its
        // own cascade past its own total, never a neighbour's.
        val slotMorphMs = IntArray(3)
        val slotTimelineMs = IntArray(3)
        val slotWallMs = IntArray(3)
        if (animate && !first && morphClock && previous != null) {
            for (slot in 0 until minOf(3, maxOf(previous.size, words.size))) {
                val before = previous.getOrElse(slot) { "" }
                val after = words.getOrElse(slot) { "" }
                if (before == after) continue
                val old = slotTimings[slot]
                // Samsung compares the slot animator's play time
                // with half its total duration as a float: play
                // time under total divided by 2.0, not under the
                // integer-divided half. Both are unscaled timeline
                // milliseconds: the platform divides wall elapsed
                // by the current scale, truncated, for the play
                // time, and the set total is the unscaled latest
                // child end, extension included. On an odd 483
                // timeline the boundary is 241.5, so play time 241
                // still halves and 242 does not; integer-dividing
                // the half to 241 cut that last millisecond off.
                // At scale 0.5 that is 120 wall ms in (play time
                // 240) halving and 121 (play time 242) not. A run
                // that started at scale 0 was forced to its end at
                // once and interrupts nothing.
                val playMs = if (old == null) {
                    Long.MAX_VALUE
                } else {
                    ((nowMs - old.startMs).coerceAtLeast(0L) /
                        if (scale == 0f) 1f else scale).toLong()
                }
                // Twice the play time against the total is the
                // float compare above without the float: exact
                // for whole-millisecond play times, odd totals
                // included.
                val interruptedEarly = old != null && old.animatorScale > 0f &&
                    playMs * 2 < old.timelineMs
                val morphMs = SamsungMorph.totalMs(baseDurationMs, interruptedEarly)
                slotMorphMs[slot] = morphMs
                // One plan for both lengths: working the extension
                // and the wall length out separately planned the
                // morph twice per changed slot (regex, matching,
                // sections), on top of the draw's own plan, all in
                // the composition that starts the morph.
                val packed = SamsungMorph.timelineAndWallMs(before, after, morphMs, scale)
                slotTimelineMs[slot] = morphMs + (packed shr 32).toInt()
                slotWallMs[slot] = packed.toInt().coerceAtLeast(1)
            }
        }
        morphDurationMs = slotMorphMs.max().takeIf { it > 0 } ?: baseDurationMs
        timelineDurationMs = slotTimelineMs.max().takeIf { it > 0 } ?: morphDurationMs
        runDurationMs = if (morphClock) {
            slotWallMs.max().takeIf { it > 0 }
                ?: SamsungMorph.scaledMs(timelineDurationMs.toFloat(), scale).toInt()
                    .coerceAtLeast(1)
        } else {
            timelineDurationMs
        }
        if (animate && !first && morphClock) {
            val timing = RunTiming(
                nowMs, runDurationMs, timelineDurationMs, morphDurationMs,
                slotMorphMs, slotTimelineMs,
                scale, slotWallMs,
            )
            runTimings[run] = timing
            currentTiming = timing
            // Keep the last eight runs, but never evict one still
            // morphing: a surviving slot whose run was evicted reads
            // progress 1 and snaps to its word mid-morph. Finished
            // runs go first; a burst of sets inside one morph keeps
            // every live run, which the wall clock bounds anyway
            // once their timelines end.
            while (runTimings.size > 8) {
                val finished = runTimings.entries.firstOrNull { entry ->
                    entry.key != run && nowMs >= entry.value.startMs + entry.value.wallMs
                }?.key ?: break
                runTimings.remove(finished)
                if (finished == cachedTimingRun) {
                    cachedTimingRun = -1
                    cachedTiming = null
                }
            }
            for (slot in 0 until 3) {
                if (slotTimelineMs[slot] > 0) {
                    slotTimings[slot] = SlotTiming(
                        nowMs, slotWallMs[slot], slotTimelineMs[slot], scale,
                    )
                }
            }
        } else {
            // Nothing animates, so no older run is left to finish
            // and no slot keeps an animator to be judged against.
            runTimings.clear()
            currentTiming = null
            cachedTimingRun = -1
            cachedTiming = null
            slotTimings.fill(null)
        }
        fade.snapTo(if (first || !animate) 1f else 0f)
        return run
    }

    /**
     * How far in the words that changed in [changedIn] are, 0 to 1. A
     * word that survived into a later set keeps its own run's pace
     * (see [RunTiming]); its fraction is derived from the current
     * clock's gated value, so it holds on the same skipped frames.
     */
    fun progress(changedIn: Int, slot: Int = -1): Float {
        val timing = timingFor(changedIn)
        if (changedIn == run && timing == null) return fade.value.coerceAtMost(1f)
        if (timing == null) return 1f
        val current = currentTiming ?: return 1f
        val slotWallMs = slotWallMs(timing, slot)
        // A run that had already landed before the current one
        // started is done whatever the clock does: answer without
        // reading the fade, so a resting slot's draw does not
        // subscribe to the clock and redraw plain text on every
        // frame of its neighbour's morph.
        if (changedIn != run && current.startMs >= timing.startMs + slotWallMs) return 1f
        // The gated wall time now, read off the current clock: its
        // value is elapsed wall over its own wall length, held on
        // skipped frames, so a surviving slot holds with it and a
        // slot on a shorter total of its own lands before the clock.
        val gatedNowMs = current.startMs + fade.value * current.wallMs
        return ((gatedNowMs - timing.startMs) / slotWallMs.toFloat()).coerceIn(0f, 1f)
    }

    /** One slot's wall length in [timing], or the run's longest where it has none. */
    private fun slotWallMs(timing: RunTiming, slot: Int): Int =
        timing.slotWallMs.getOrNull(slot)?.takeIf { it > 0 } ?: timing.wallMs

    /**
     * Wall milliseconds into the run [changedIn] for one slot, gated
     * with the strip clock: what the morph draw times its parts
     * against, each part truncating under the run's animator scale.
     */
    fun wallElapsedMs(changedIn: Int, slot: Int = -1): Float =
        wallElapsedMs(changedIn, slot, progress(changedIn, slot))

    /** [wallElapsedMs] from a [progress] the draw already read, so it is not worked out twice a frame. */
    fun wallElapsedMs(changedIn: Int, slot: Int, progress: Float): Float {
        val timing = timingFor(changedIn) ?: return 0f
        return progress * slotWallMs(timing, slot)
    }

    /** The animator scale the run [changedIn] started under. */
    fun animatorScaleFor(changedIn: Int): Float =
        timingFor(changedIn)?.animatorScale ?: 1f

    /** Timeline milliseconds into the run [changedIn], for a draw that times its own parts. */
    fun elapsedMs(changedIn: Int, slot: Int = -1): Float {
        val timing = timingFor(changedIn)
        return progress(changedIn, slot) *
            (timing?.slotTimelineMs?.getOrNull(slot)?.takeIf { it > 0 }
                ?: timing?.timelineMs ?: timelineDurationMs)
    }

    /** The morph total of the run [changedIn], which an older surviving word still runs on. */
    fun morphDurationMsFor(changedIn: Int, slot: Int = -1): Int {
        val timing = timingFor(changedIn)
        return timing?.slotMorphMs?.getOrNull(slot)?.takeIf { it > 0 }
            ?: timing?.morphMs ?: morphDurationMs
    }

    suspend fun play(
        which: Int,
        easing: Easing = LinearEasing,
        endOnTouch: Boolean = true,
        everyOtherFrame: () -> Boolean = { false },
        firstStepMs: Long = 8L,
    ) {
        if (which != run) return
        // The clock outlives this run while an older surviving word
        // is still morphing, so its last frames are drawn too. The
        // value runs past 1 by the same ratio; progress caps it.
        val current = currentTiming
        // A surviving slot ends on its own animator, which can be
        // shorter than its run's longest slot; the clock need not
        // outlive the last slot actually still morphing.
        var endMs = current?.let { it.startMs + it.wallMs } ?: Long.MIN_VALUE
        for (slotTiming in slotTimings) {
            if (slotTiming != null) {
                endMs = maxOf(endMs, slotTiming.startMs + slotTiming.wallMs)
            }
        }
        // A morph run (one with a timing) starts step-zero at its
        // first frame, as Samsung's animator does; the short fades
        // keep their head start. See [StripFade.fadeTo].
        if (current != null && endMs > current.startMs + current.wallMs) {
            val durationMs = (endMs - current.startMs).toInt()
            fade.fadeTo(
                durationMs.toFloat() / current.wallMs,
                durationMs,
                easing,
                endOnTouch,
                everyOtherFrame,
                firstStepMs,
                firstFrameStepZero = true,
            )
        } else {
            fade.fadeTo(
                1f, runDurationMs, easing, endOnTouch, everyOtherFrame, firstStepMs,
                firstFrameStepZero = current != null,
            )
        }
    }

    companion object {
        /** Four frames at 60 Hz: long enough to soften the swap, over before the next key. */
        const val WORD_FADE_MS = 70

        /** The Yandex suggestion panel's fade: old words out, new words in, over 100 ms. */
        const val YANDEX_WORD_FADE_MS = 100

        /** Samsung's candidate run: the full 300 ms; only its slide is 50 ms shorter, delayed 50. */
        const val SAMSUNG_WORD_FADE_MS = 300

        /** How long Samsung remembers candidate-update times. */
        private const val UPDATE_MEMORY_MS = 1000L
    }
}

/**
 * The strip's word fade for the [words] it shows, running. [enabled] is the
 * caller's say (reduce motion, a glide redrawing the word as it goes); a
 * suggestion motion the user picked replaces the fade rather than joining it.
 *
 * [rowAlpha] is how much of the row can be seen. The strip keeps its last words
 * behind an alpha of 0 while the tools have the row, and the next word's first
 * guesses must not fade out of those: it put the old ones on screen for a
 * moment, on their way out, though they had been gone since the tools came up.
 */
@Composable
internal fun rememberStripWordFade(words: List<String>, enabled: Boolean, rowAlpha: () -> Float): StripWordFade {
    val fade = remember { StripWordFade() }
    val style = LocalKbTheme.current.motion.animations.suggestions
    val samsung = style == SuggestionMotion.SAMSUNG
    // A picked motion replaces the fade — except Yandex, whose whole effect
    // is this cross-fade (old set dissolving into the new) plus the bounds
    // settle in its word pose, so the fade stays and runs at Yandex's 100 ms.
    // A tight frame budget cuts the short fades, but Samsung's morph is
    // not cut by load: its total follows the device class alone.
    val animate = enabled && (samsung || !stripFadesCut()) &&
        (style == SuggestionMotion.OFF || style == SuggestionMotion.YANDEX || samsung) &&
        // Unobserved: the row's own fade moves it every frame, and none of
        // those is a reason to compose the strip again.
        Snapshot.withoutReadObservation { rowAlpha() } > 0f
    // Samsung's clock is the morph clock: linear, so progress is elapsed
    // time and the morph derives its own curves from it. Its base is the
    // device class total, 300 or 150 on a medium or low class phone,
    // following the speed setting inside that total and never past it:
    // slower never stretches the morph past what Samsung itself runs,
    // and load never shortens it. Slots past the first three draw no
    // morph and swap instantly on this same clock, as Samsung's do.
    val baseDurationMs = if (samsung) {
        SamsungMorph.baseMs(
            LocalKbTheme.current.motion.animations.suggestionsSpeed,
            if (ThemeFramePacing.deviceClass == DeviceClass.HIGH) {
                SamsungMorph.TOTAL_MS
            } else {
                SamsungMorph.TOTAL_FAST_MS
            },
        )
    } else {
        stripWordFadeMs(style)
    }
    // Samsung runs the morph on property animators, so the system
    // animator duration scale governs its pace (0.5 on the reference
    // device halves it); this clock is timed by hand and folds the
    // scale in. Read on every composition of the strip, never
    // remembered: the setting changes in developer options while
    // this process stays alive, and a remembered value would keep
    // the morph at the old pace until the process restarted. The
    // settings read is served from the system's in-process cache.
    val context = LocalContext.current
    val animatorScale = if (samsung) SystemMotion.durationScale(context) else 1f
    val run = fade.show(words, animate, baseDurationMs, morphClock = samsung, animatorScale = animatorScale)
    // Samsung's every-other-frame gate is its high-refresh-rate
    // display mode flag, set from the default display's refresh
    // rate at 120 Hz or more and recomputed when the display
    // changes, then read on every animator update. A 90 or 60 Hz
    // panel never gates and draws every frame; a 120 Hz panel
    // holds every other frame while updates arrive slowly.
    val view = LocalView.current
    // Read inside the gate, not captured here: Samsung reads its
    // flag on every animator update, and an adaptive panel can
    // leave its 120 Hz mode mid-morph; a value captured at
    // composition would keep holding frames at 60 Hz.
    fun highRefresh(): Boolean =
        samsung && samsungHighRefreshRate(view.display?.refreshRate ?: 0f)
    // Samsung's candidate animation is not ended by the next key; it runs
    // until the next set replaces it, halved if that lands in its first
    // half. The short fades still end on a touch. Its draw also holds
    // every other frame while updates arrive slowly on a high-refresh
    // display, and its first frame sits at elapsed 0 like a property
    // animator's.
    LaunchedEffect(fade, run) {
        fade.play(
            run,
            endOnTouch = !samsung,
            everyOtherFrame = { highRefresh() && fade.typingIntervalLong() },
            firstStepMs = if (samsung) 0L else 8L,
        )
    }
    return fade
}

/** How long the strip's cross-fade runs under [style]: Yandex and Samsung keep theirs, the rest share the short one. */
internal fun stripWordFadeMs(style: SuggestionMotion): Int = when (style) {
    SuggestionMotion.YANDEX -> StripWordFade.YANDEX_WORD_FADE_MS
    SuggestionMotion.SAMSUNG -> StripWordFade.SAMSUNG_WORD_FADE_MS
    else -> StripWordFade.WORD_FADE_MS
}

/** Whether the first three slots agree, without copying either list. */
private fun firstThreeEqual(words: List<String>, previous: List<String>): Boolean {
    if (minOf(words.size, 3) != minOf(previous.size, 3)) return false
    for (slot in 0 until minOf(words.size, 3)) {
        if (words.getOrElse(slot) { "" } != previous.getOrElse(slot) { "" }) return false
    }
    return true
}

/**
 * Samsung's long candidate-update interval, on its own average: the
 * sum of the gaps between the last three update times, divided by
 * the count and minus 1, long at 250 and over. Two updates 400 ms
 * apart average 199 on that arithmetic and are not long, however
 * odd that reads; it is the number Samsung's frame gate uses.
 */
internal fun samsungTypingIntervalLong(timesMs: List<Long>): Boolean {
    var diffs = 0L
    for (i in 1 until timesMs.size) diffs += timesMs[i] - timesMs[i - 1]
    return samsungIntervalLong(timesMs.size, diffs)
}

/** Samsung's interval verdict from [count] update times whose gaps sum to [diffsMs]. */
internal fun samsungIntervalLong(count: Int, diffsMs: Long): Boolean =
    count <= 1 || diffsMs / count - 1 >= 250L

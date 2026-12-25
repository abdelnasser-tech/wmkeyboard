package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import kotlin.math.abs
import kotlin.math.min

/*
 * Samsung Keyboard's candidate morph, ported from its renderer (HoneyBoard
 * 5.9.45.6, the jm package) as observed behaviour, in original code.
 *
 * Samsung does not cross-fade suggestion words as blocks. Letters the old
 * and new word share ("indelible" chars) stay at full alpha and slide to
 * their new places; the changed stretches between them ("sections") fade
 * and scale per character in a cascade while drifting by the section's
 * anchor shift. The whole run is 300 ms (150 when a new set interrupts the
 * first half of the last, or on a medium/low device class). In the
 * multi-section regime the slides run total-50 delayed 50; the
 * single-segment regime runs everything over the full total, no delay.
 * Only the first three strip slots animate at all, scrollable or not;
 * the rest swap instantly, as Samsung's adapter binds them.
 *
 * Only the indelible chars lerp text size and baseline between the
 * two words. Every other piece keeps its own side's autosized size
 * and baseline for the whole run, scaled only by its section or
 * fallback factor: Samsung gives each piece its own paint at its
 * side's size and only the indelible piece rewrites that size per
 * frame, so a changed section beside a growing indelible really
 * does sit at a different size mid-morph.
 *
 * Everything here is derived analytically from the strip's one clock
 * ([StripWordFade]): the plan is built once per word change, and each frame
 * is a pure function of elapsed milliseconds. Per-character drawing clips
 * slices out of the two shaped layouts the strip already has, so kerning
 * matches the resting word exactly when the morph lands. Samsung instead
 * sums isolated per-character advances, which drops kern pairs: modelled
 * on DejaVu and Liberation Sans at 17dp that is 0 to 0.3dp of cumulative
 * drift for common lowercase words and 0.6 to 2.9dp for capital-initial
 * kern pairs (To, Yo, WA), half of it visible per side once centred.
 * Keeping shaped slices is deliberate: copying the isolated advances
 * would buy that mid-morph drift at the price of a landing snap of the
 * same size and broken ligatures. Device video can overturn this.
 */
internal object SamsungMorph {
    /** The full run. */
    const val TOTAL_MS = 300

    /** The run when interrupted early (see [StripWordFade]). */
    const val TOTAL_FAST_MS = 150

    /** Fallback per-character cascade stagger; see [fallbackExtensionMs]. */
    const val FALLBACK_STAGGER_MS = 25

    /** Samsung's fade/scale curve for changed characters. */
    private val EaseMain = CubicBezierEasing(0.33f, 0f, 0.3f, 1f)

    /** Samsung's slide curve: multi-section indelible chars and section drift. */
    private val EaseSlide = CubicBezierEasing(0.4f, 0.2f, 0f, 1f)

    /** Samsung's whole-word fallback curve for the entering side only. */
    private val EaseWholeNext = CubicBezierEasing(0.22f, 0.25f, 0f, 1f)

    /** The far-end scale of a changed character, section or fallback. */
    internal const val CHAR_SCALE = 0.7f

    /** The far-end scale of a whole-word fallback side. */
    internal const val WHOLE_SCALE = 0.9f

    /** The slide delay in the multi-section regime; the slide runs total minus this. */
    internal const val SLIDE_DELAY_MS = 50f

    /**
     * One part's delay or duration under the system animator scale,
     * as the platform animator computes it: the unscaled value times
     * the scale, truncated to whole milliseconds, per child. Samsung
     * builds each part as its own animator with an integer delay and
     * duration, so at scale 0.5 a 157 ms cascade step runs 78 ms
     * after a 47 ms delay truncated to 23, ending at 101 wall ms,
     * not the 102 a proportionally squeezed timeline gives. Scale 0
     * truncates every part to 0 and the morph lands on its first
     * frame, as a forced-to-end animator set does.
     */
    internal fun scaledMs(ms: Float, animatorScale: Float): Float =
        (ms * animatorScale.coerceAtLeast(0f)).toInt().toFloat()

    /**
     * How far into a part [elapsedMs] wall milliseconds along, the
     * part's unscaled [delayMs] and [durMs] each truncated under
     * [animatorScale] as in [scaledMs]. At scale 1 wall and timeline
     * milliseconds are the same and this is [sub] unchanged.
     */
    internal fun subScaled(
        elapsedMs: Float,
        delayMs: Float,
        durMs: Float,
        animatorScale: Float,
    ): Float = sub(
        elapsedMs,
        scaledMs(delayMs, animatorScale),
        scaledMs(durMs, animatorScale),
    )

    /**
     * The eased slide fraction at [elapsedMs] wall milliseconds of a
     * [totalMs] timeline: the main curve over the full total with no
     * delay in the single-segment regime, the slide curve delayed
     * [SLIDE_DELAY_MS] and running total minus the delay in the
     * multi-section regime, both truncated under [animatorScale].
     * Indelible position, section drift, and the indelible text-size
     * and baseline lerp all ride this one fraction, so they cannot
     * drift onto different curves.
     */
    internal fun slideFraction(
        elapsedMs: Float,
        totalMs: Float,
        singleSegment: Boolean,
        animatorScale: Float = 1f,
    ): Float =
        if (singleSegment) {
            easedScaled(EaseMain, elapsedMs, 0f, totalMs, animatorScale)
        } else {
            easedScaled(EaseSlide, elapsedMs, SLIDE_DELAY_MS, (totalMs - SLIDE_DELAY_MS).coerceAtLeast(1f), animatorScale)
        }

    /** The eased fade/scale fraction of one changed character's cascade step. */
    internal fun fadeScaleFraction(
        elapsedMs: Float,
        delayMs: Float,
        durMs: Float,
        animatorScale: Float = 1f,
    ): Float =
        easedScaled(EaseMain, elapsedMs, delayMs, durMs, animatorScale)

    /** The eased fraction of the entering whole-word fallback side. */
    internal fun wholeNextFraction(
        elapsedMs: Float,
        totalMs: Float,
        animatorScale: Float = 1f,
    ): Float =
        easedScaled(EaseWholeNext, elapsedMs, 0f, totalMs, animatorScale)

    private fun easedScaled(easing: CubicBezierEasing, elapsedMs: Float, delayMs: Float, durMs: Float, animatorScale: Float): Float {
        val d = scaledMs(delayMs, animatorScale); val u = scaledMs(durMs, animatorScale)
        return when { u <= 0f -> 1f; elapsedMs <= d -> 0f; elapsedMs >= d + u -> 1f; else -> easing.transform(sub(elapsedMs, d, u)) }
    }

    /** One changed character's scale at eased fraction [p]; none in the single segment. */
    internal fun charScale(entering: Boolean, p: Float, singleSegment: Boolean = false): Float =
        when {
            singleSegment -> 1f
            entering -> lerp(CHAR_SCALE, 1f, p)
            else -> lerp(1f, CHAR_SCALE, p)
        }

    /** One whole-word fallback side's scale at eased fraction [p]. */
    internal fun wholeScale(entering: Boolean, p: Float): Float =
        if (entering) lerp(WHOLE_SCALE, 1f, p) else lerp(1f, WHOLE_SCALE, p)

    internal fun containerPivotX(slotWidthPx: Float, scopeWidthPx: Float, wordWidthPx: Float, wordLeftPx: Float): Float =
        if (slotWidthPx.isFinite() && slotWidthPx >= scopeWidthPx && wordWidthPx > 0f) {
            wordWidthPx / 2f - (slotWidthPx - scopeWidthPx) / 2f
        } else wordLeftPx + wordWidthPx / 2f

    /**
     * The indelible glyphs' draw scale at slide fraction [slideP]:
     * the text size lerped between the two words' autosized sizes,
     * over the new layout's size, because the slice is cut from the
     * new layout. At slideP 0 the glyph is exactly the old size, at
     * 1 exactly the new. An unusable size on either side draws at
     * the new size unscaled rather than guessing a ratio.
     */
    internal fun indelibleSizeFactor(oldSize: Float, newSize: Float, slideP: Float): Float =
        if (oldSize.isFinite() && newSize.isFinite() && oldSize > 0f && newSize > 0f) {
            lerp(oldSize, newSize, slideP) / newSize
        } else {
            1f
        }

    /**
     * Whether one section with a big length change scales its
     * characters about each character's left edge on its side's
     * baseline instead of the character's centre. The single
     * segment never scales, so its pivot never applies.
     */
    internal fun sectionPivotLeft(plan: Plan): Boolean =
        !plan.singleSegment && plan.sections.size == 1 &&
            abs(plan.next.length - plan.prev.length) > 2

    /**
     * Whether [plan] still describes the two layouts being drawn.
     * The plan is built once per word change, but a slot whose word
     * stays while its width changes re-ellipsizes to a different
     * displayed form under the still-running morph; drawing the
     * stale plan would slice the new layout at the old displayed
     * form's indices. The draw falls back to the new word plain
     * when this is false, which is the resting frame the morph was
     * heading for anyway.
     */
    internal fun planMatches(plan: Plan, prev: String, next: String): Boolean =
        plan.prev == prev && plan.next == next

    /** One matched character: [prev] index in the old word, [next] in the new. */
    internal class Indelible(val prev: Int, val next: Int)

    /**
     * A changed stretch between indelible segments. Indices are inclusive;
     * a side whose start is past its end is empty. The leading section is
     * right-aligned (its anchor is its end), the rest left-aligned.
     */
    internal class Section(
        val prevStart: Int,
        val prevEnd: Int,
        val nextStart: Int,
        val nextEnd: Int,
        val rightAligned: Boolean,
    ) {
        val prevLen: Int get() = (prevEnd - prevStart + 1).coerceAtLeast(0)
        val nextLen: Int get() = (nextEnd - nextStart + 1).coerceAtLeast(0)
    }

    internal class Plan(
        val prev: String,
        val next: String,
        val indelibles: List<Indelible>,
        val sections: List<Section>,
        /** One indelible segment in a growth/shrink pattern: no scale, no stagger. */
        val singleSegment: Boolean,
        /** Complex/empty/too-different text: Samsung's fallback regime. */
        val fallback: Boolean,
        /** Fallback sides that fade as one word (scale 0.9) instead of per char (0.7). */
        val prevWhole: Boolean = false,
        val nextWhole: Boolean = false,
    ) {
        // Draw caches, filled on the first drawn frame and reused
        // for the rest of the morph: a plan is built once per word
        // change and drawn only on the main thread, so caching here
        // keeps the per-frame draw free of the timing, anchor and
        // character-box allocations it used to make every frame.
        // The anchor cache is refilled each frame (the slot width
        // can move under a morph) but shared by the hide and show
        // passes of that frame; character boxes are keyed by layout
        // identity, so a relayout simply refills them.
        var cachedTimingTotal = Float.NaN
        var cachedTimings: List<CascadeTiming> = emptyList()
        var cachedFallbackExtensionMs = -1
        var cachedAnchorDx = FloatArray(0)
        private var oldBoxLayout: TextLayoutResult? = null
        private var oldBoxes: Array<Rect?> = emptyArray()
        private var newBoxLayout: TextLayoutResult? = null
        private var newBoxes: Array<Rect?> = emptyArray()

        fun oldBox(layout: TextLayoutResult, index: Int): Rect {
            if (oldBoxLayout !== layout) {
                oldBoxLayout = layout
                oldBoxes = arrayOfNulls(layout.layoutInput.text.length)
            }
            return oldBoxes[index]
                ?: layout.getBoundingBox(index).also { oldBoxes[index] = it }
        }

        fun newBox(layout: TextLayoutResult, index: Int): Rect {
            if (newBoxLayout !== layout) {
                newBoxLayout = layout
                newBoxes = arrayOfNulls(layout.layoutInput.text.length)
            }
            return newBoxes[index]
                ?: layout.getBoundingBox(index).also { newBoxes[index] = it }
        }
    }

    /**
     * Samsung's own eligibility gate: Latin and Korean syllables/jamo and
     * plain ASCII morph; anything else (emoji, complex scripts, combining
     * marks outside Latin) takes the fallback regime.
     */
    private val PlainText = Regex("^[\\p{Latin}ㄱ-ㅎㅏ-ㅣ가-힣ㆍᆢ…\\x00-\\x7F]+$")

    /** Whether [prev] -> [next] may morph at all, before layout gates. */
    internal fun eligible(prev: String, next: String): Boolean =
        prev.isNotEmpty() && next.isNotEmpty() && prev != next &&
            PlainText.matches(prev) && PlainText.matches(next) &&
            abs(prev.length - next.length) <= 15

    internal fun plan(prev: String, next: String): Plan {
        // Each side matched once: the fallback verdict used to match
        // both sides again after [eligible] already had, four regex
        // matchers per fallback plan, and plans are built in the
        // composition that starts the morph.
        val prevPlain = prev.isNotEmpty() && PlainText.matches(prev)
        val nextPlain = next.isNotEmpty() && PlainText.matches(next)
        if (!(prevPlain && nextPlain && prev != next &&
                abs(prev.length - next.length) <= 15)
        ) {
            // Each fallback side is whole-word when it is itself complex or
            // empty, or the lengths differ by more than 15; otherwise it
            // cascades per character.
            val farApart = abs(prev.length - next.length) > 15
            return Plan(
                prev, next, emptyList(), emptyList(), singleSegment = false, fallback = true,
                prevWhole = !prevPlain || farApart,
                nextWhole = !nextPlain || farApart,
            )
        }
        val fwd = greedyMatch(prev, next, forward = true)
        val rev = greedyMatch(prev, next, forward = false)
        // Samsung keeps the reverse pass on a tie, not the forward one:
        // aa -> aaa anchors on the last two a's, so the new one enters at
        // the front of the segment rather than the back.
        val indelibles = if (fwd.size > rev.size) fwd else rev
        // Group matched chars into contiguous segments; the gaps are sections.
        val runs = mutableListOf<Pair<IntRange, IntRange>>()
        for (m in indelibles) {
            val last = runs.lastOrNull()
            if (last != null && m.prev == last.first.last + 1 && m.next == last.second.last + 1) {
                runs[runs.lastIndex] = (last.first.first..m.prev) to (last.second.first..m.next)
            } else {
                runs += (m.prev..m.prev) to (m.next..m.next)
            }
        }
        val sections = mutableListOf<Section>()
        var p = 0
        var n = 0
        var firstRun = true
        for ((pr, nr) in runs) {
            if (pr.first > p || nr.first > n) {
                sections += Section(p, pr.first - 1, n, nr.first - 1, rightAligned = firstRun)
            }
            firstRun = false
            p = pr.last + 1
            n = nr.last + 1
        }
        if (p < prev.length || n < next.length) {
            sections += Section(p, prev.lastIndex, n, next.lastIndex, rightAligned = false)
        }
        if (runs.isEmpty()) {
            sections.clear()
            sections += Section(0, prev.lastIndex, 0, next.lastIndex, rightAligned = false)
        }
        // The single-segment regime, Samsung's exact gate: one surviving
        // segment anchored so the change is a prepend or a suffix delete
        // (abc -> xabc, hello -> hell). An append (hell -> hello) is not
        // single-segment; it cascades in the multi-section regime.
        val first = indelibles.firstOrNull()
        val last = indelibles.lastOrNull()
        val single = runs.size == 1 && first != null && last != null && (
            (first.prev > 0 && last.prev == prev.lastIndex && first.next == 0) ||
                (first.prev == 0 && prev.length > 1 && last.next == next.lastIndex)
            )
        return Plan(prev, next, indelibles, sections, singleSegment = single, fallback = false)
    }

    /**
     * Samsung's indelible matching: greedy and monotonic, run forwards and
     * backwards, keeping the larger result (the reverse pass on a tie).
     * Not LCS — repeated letters match the way Samsung's do (aa -> aaa
     * keeps the last two), which is the look being copied. Spaces are
     * never indelible: a multi-word candidate's gap belongs to a changed
     * section, so it fades/scales with its neighbours instead of sliding
     * as an anchor.
     */
    private fun greedyMatch(prev: String, next: String, forward: Boolean): List<Indelible> {
        val out = mutableListOf<Indelible>()
        val usedNext = BooleanArray(next.length)
        val prevIdx = if (forward) prev.indices else prev.indices.reversed()
        var floor = if (forward) 0 else next.length - 1
        for (i in prevIdx) {
            if (prev[i] == ' ') continue
            val range = if (forward) floor until next.length else floor downTo 0
            for (j in range) {
                if (!usedNext[j] && prev[i] == next[j]) {
                    out += Indelible(i, j)
                    usedNext[j] = true
                    floor = if (forward) j + 1 else j - 1
                    break
                }
            }
        }
        // The forward pass already collects in prev order; the
        // reverse pass collects backwards, so reversing in place is
        // the sort, without the copied list and comparator.
        if (!forward) out.reverse()
        return out
    }

    // ---- timing, all derived from the one elapsed clock -------------------

    /** How far into a part starting [delayMs] in and lasting [durMs], [elapsedMs] along. */
    internal fun sub(elapsedMs: Float, delayMs: Float, durMs: Float): Float =
        if (durMs <= 0f) 1f else ((elapsedMs - delayMs) / durMs).coerceIn(0f, 1f)

    /**
     * One character's share of a section cascade, Samsung's truncated
     * jMin: min over both sides of total/(len*0.3+1), so the section
     * still ends inside the total.
     */
    internal fun charMs(totalMs: Float, prevLen: Int, nextLen: Int): Float =
        (totalMs / (maxOf(prevLen, nextLen) * 0.3f + 1f)).toInt().toFloat()

    /** Samsung's rapid fade: alpha runs 1.5x, done at two thirds of the part. */
    internal fun rapidAlpha(p: Float): Float = min(1f, p * 1.5f)

    /**
     * The morph's total for a run: [baseMs] (300, or less at a faster speed
     * setting, never more), halved to [TOTAL_FAST_MS] when a changing
     * slot's own previous morph was interrupted in its first half
     * (see [StripWordFade.show]). Typing through the morph is the
     * ordinary case: a key touch does not end a Samsung run, the
     * next candidate set replaces it.
     */
    internal fun totalMs(baseMs: Int, interruptedEarly: Boolean): Int =
        if (interruptedEarly) min(baseMs, TOTAL_FAST_MS) else baseMs

    /**
     * The base total at the user's speed setting, from the device
     * class total Samsung starts from: 300, or 150 on a medium or low
     * class phone. Faster shortens to Samsung's own fast total and no
     * further, slower never passes the class total, so a medium or
     * low phone runs 150 at every speed. Samsung has no speed setting
     * and no total under 150; the fixed 50 ms slide delay would eat a
     * shorter run.
     */
    internal fun baseMs(speed: Float, deviceTotalMs: Int = TOTAL_MS): Int =
        (deviceTotalMs / speed.coerceAtLeast(0.1f)).toInt()
            .coerceIn(TOTAL_FAST_MS, deviceTotalMs)

    /** One section's cascade timing, Samsung's truncated values. */
    internal class CascadeTiming(
        val charMs: Float,
        val interval: Float,
        val hideCharMs: Float,
        val hideInterval: Float,
        val extraDelay: Float,
    )

    internal fun cascadeTiming(plan: Plan, s: Section, total: Float): CascadeTiming {
        // The single-segment regime fades as one piece: no cascade, no scale.
        val charMs = if (plan.singleSegment) total else charMs(total, s.prevLen, s.nextLen)
        val interval = if (plan.singleSegment) 0f else (charMs * 0.3f).toInt().toFloat()
        // A section changing length by more than 10 hurries its leaving
        // side: half the per-char time, integer-divided as Samsung's long
        // division does, interval taken from the half.
        val hideCharMs = if (!plan.singleSegment && abs(s.nextLen - s.prevLen) > 10) {
            (charMs.toInt() / 2).toFloat()
        } else {
            charMs
        }
        val hideInterval = if (plan.singleSegment) 0f else (hideCharMs * 0.3f).toInt().toFloat()
        // Samsung delays the entering side by the length difference in
        // intervals when the cascade runs in reverse, and for a
        // right-aligned section that shrinks.
        val extraDelay = if (!plan.singleSegment &&
            (reverseOrder(s) || (s.rightAligned && s.nextLen < s.prevLen))
        ) {
            abs(s.nextLen - s.prevLen) * interval
        } else {
            0f
        }
        return CascadeTiming(charMs, interval, hideCharMs, hideInterval, extraDelay)
    }

    /**
     * How far past [totalMs] the whole run goes: Samsung's animator
     * set total duration, which is the latest child end, not always
     * the morph total. A fallback cascade ends at total plus its
     * stagger. A section cascade can too: a right-aligned section
     * growing by 11 delays its entering side by 11 intervals and
     * then cascades 12 chars, ending well past the total, and
     * Samsung lets those chars finish. The strip clock and the
     * interrupted-under-half rule both run against this longer
     * timeline, as Samsung's play time runs against its set total.
     */
    internal fun timelineExtensionMs(prev: String, next: String, totalMs: Int): Int =
        (timelineAndWallMs(prev, next, totalMs, 1f) shr 32).toInt()

    /**
     * How far past [totalMs] a fallback cascade for [prev] -> [next] runs.
     * Each per-character side starts its chars [FALLBACK_STAGGER_MS] apart
     * and every char runs the full total, so the set ends at
     * total + 25 * (n - 1) for the longer per-character side, Samsung
     * does not cap it at the total. Whole-word sides and the ordinary
     * morph end inside the total and extend nothing. Sides at or past
     * the renderer's 20-char limit never draw a morph, so they extend
     * nothing either.
     */
    internal fun fallbackExtensionMs(prev: String, next: String): Int {
        if (prev == next || prev.length >= 20 || next.length >= 20) return 0
        return fallbackExtensionMs(plan(prev, next))
    }

    /** [fallbackExtensionMs] from a plan already built, so no frame replans to read it. */
    internal fun fallbackExtensionMs(plan: Plan): Int {
        if (!plan.fallback || plan.prev == plan.next ||
            plan.prev.length >= 20 || plan.next.length >= 20
        ) {
            return 0
        }
        val n = maxOf(
            if (plan.prevWhole) 0 else plan.prev.length,
            if (plan.nextWhole) 0 else plan.next.length,
        )
        return if (n > 1) FALLBACK_STAGGER_MS * (n - 1) else 0
    }

    /**
     * How long [prev] -> [next] actually runs on the wall clock at
     * [animatorScale]: the latest scaled child end, each child's
     * delay and duration truncated separately as in [scaledMs],
     * never the rounded product of the whole timeline. The 483 ms
     * cascade at scale 0.5 ends at 241 wall ms (its last child is
     * delayed 418, truncated to 209, and runs 65, truncated to 32),
     * where rounding 483 by 0.5 gives 242 and every part drawn
     * against that clock lands a millisecond late. A word at or past
     * the 20-char gate draws no morph but still holds its slot's
     * clock for the scaled total, as the unscaled timeline does.
     * Scale 0 ends at once and returns 0; the strip floors its clock
     * at 1 ms so a run still has a frame to land on.
     */
    internal fun wallTimelineMs(
        prev: String,
        next: String,
        totalMs: Int,
        animatorScale: Float,
    ): Int = timelineAndWallMs(prev, next, totalMs, animatorScale).toInt()

    /**
     * [timelineExtensionMs] and [wallTimelineMs] from one plan,
     * packed as extension in the high half and wall length in the
     * low half. The strip needs both for every changed slot on
     * every candidate update, in composition; working them out
     * separately planned the morph twice per slot (regex matching,
     * greedy matching, section lists) before the draw planned it a
     * third time, all on the frame the morph starts. The extension
     * is the unscaled timeline's and is returned even at animator
     * scale 0, where the wall length is 0: the interrupted-under-
     * half rule still judges against the full timeline.
     */
    internal fun timelineAndWallMs(
        prev: String,
        next: String,
        totalMs: Int,
        animatorScale: Float,
    ): Long {
        val total = totalMs.toFloat()
        fun end(delayMs: Float, durMs: Float): Int =
            (scaledMs(delayMs, animatorScale) + scaledMs(durMs, animatorScale)).toInt()
        fun pack(extensionMs: Int, wallMs: Int): Long =
            (extensionMs.toLong() shl 32) or (wallMs.toLong() and 0xFFFF_FFFFL)
        if (prev == next || prev.length >= 20 || next.length >= 20) {
            return pack(0, if (animatorScale <= 0f) 0 else end(0f, total))
        }
        val plan = plan(prev, next)
        if (plan.fallback) {
            val extension = fallbackExtensionMs(plan)
            if (animatorScale <= 0f) return pack(extension, 0)
            var latest = end(0f, total)
            if (!plan.prevWhole && prev.length > 1) {
                latest = maxOf(latest, end(FALLBACK_STAGGER_MS * (prev.length - 1).toFloat(), total))
            }
            if (!plan.nextWhole && next.length > 1) {
                latest = maxOf(latest, end(FALLBACK_STAGGER_MS * (next.length - 1).toFloat(), total))
            }
            if (!plan.nextWhole && prev.isNotEmpty()) {
                // The entering container runs over the extended
                // timeline as one animator of that duration, even
                // when the entering word is one character and the
                // extension is the leaving side's stagger.
                val longer = maxOf(if (plan.prevWhole) 0 else prev.length, next.length)
                val containerExtension = if (longer > 1) FALLBACK_STAGGER_MS * (longer - 1) else 0
                latest = maxOf(latest, end(0f, total + containerExtension))
            }
            return pack(extension, latest)
        }
        if (plan.singleSegment) {
            return pack(0, if (animatorScale <= 0f) 0 else end(0f, total))
        }
        var latestEnd = total
        var latestWall = if (animatorScale <= 0f) {
            0
        } else {
            end(SLIDE_DELAY_MS, (total - SLIDE_DELAY_MS).coerceAtLeast(1f))
        }
        for (section in plan.sections) {
            val timing = cascadeTiming(plan, section, total)
            if (section.prevLen > 0) {
                latestEnd = maxOf(
                    latestEnd,
                    (section.prevLen - 1) * timing.hideInterval + timing.hideCharMs,
                )
                if (animatorScale > 0f) {
                    latestWall = maxOf(
                        latestWall,
                        end((section.prevLen - 1) * timing.hideInterval, timing.hideCharMs),
                    )
                }
            }
            if (section.nextLen > 0) {
                latestEnd = maxOf(
                    latestEnd,
                    timing.extraDelay + (section.nextLen - 1) * timing.interval + timing.charMs,
                )
                if (animatorScale > 0f) {
                    latestWall = maxOf(
                        latestWall,
                        end(
                            timing.extraDelay + (section.nextLen - 1) * timing.interval,
                            timing.charMs,
                        ),
                    )
                }
            }
        }
        return pack((latestEnd - total).toInt().coerceAtLeast(0), latestWall)
    }

    // ---- drawing ------------------------------------------------------------

    /**
     * Draws the morph [elapsedMs] wall milliseconds into a run whose
     * unscaled timeline total is [totalMs], in a slot the draw scope's
     * size: the new word's layout is the scope (the strip sizes the
     * line to it), the old word centred about the same middle. Each
     * part's delay and duration truncate under [animatorScale] as
     * Samsung's per-child animators do (see [scaledMs]).
     */
    internal fun DrawScope.drawMorph(
        plan: Plan,
        old: TextLayoutResult,
        new: TextLayoutResult,
        color: Color,
        elapsedMs: Float,
        totalMs: Int,
        animatorScale: Float = 1f,
        slotWidthPx: Float = 0f,
    ) {
        val total = totalMs.toFloat()
        val oldX0 = (size.width - old.size.width) / 2f
        val newX0 = (size.width - new.size.width) / 2f
        val oldY = (size.height - old.size.height) / 2f
        val newY = (size.height - new.size.height) / 2f
        if (!planMatches(plan, old.layoutInput.text.text, new.layoutInput.text.text)) {
            drawText(new, color = color, topLeft = Offset(newX0, newY))
            return
        }
        if (plan.fallback) {
            drawFallback(plan, old, new, color, elapsedMs, total, oldX0, newX0, oldY, newY, animatorScale, slotWidthPx)
            return
        }
        val slideP = slideFraction(elapsedMs, total, plan.singleSegment, animatorScale)
        // Text size and baseline lerp between the two words on the
        // slide fraction, for the indelible chars only. Samsung
        // autosizes each candidate (17dp down to 12dp) and its
        // indelible piece lerps paint size and baseline; section
        // pieces keep their own side's size and baseline, so they
        // are drawn at oldY/newY with no size factor.
        val newSizeFactor = indelibleSizeFactor(
            old.layoutInput.style.fontSize.value,
            new.layoutInput.style.fontSize.value,
            slideP,
        )
        val lerpedBaseline = lerp(oldY + old.firstBaseline, newY + new.firstBaseline, slideP)
        val newDrawY = lerpedBaseline - new.firstBaseline
        // Cascade timings depend only on the plan and the total, so
        // they are worked out once and cached on the plan, not
        // allocated again on every drawn frame.
        if (plan.cachedTimingTotal != total) {
            plan.cachedTimingTotal = total
            plan.cachedTimings = plan.sections.map { cascadeTiming(plan, it, total) }
        }
        if (plan.cachedAnchorDx.size != plan.sections.size) {
            plan.cachedAnchorDx = FloatArray(plan.sections.size)
        }
        // Samsung draws the hide side, then the show side, with the
        // indelible chars at full alpha between them. Each section's
        // anchor drift is worked out once for both passes.
        var sectionIndex = 0
        while (sectionIndex < plan.sections.size) {
            val s = plan.sections[sectionIndex]
            val anchorDx = if (plan.singleSegment) {
                // Samsung's single-segment drift: how far the surviving
                // segment's first letter moves, applied to the changed chars.
                val m = plan.indelibles.first()
                (newX0 + plan.newBox(new, m.next).left) -
                    (oldX0 + plan.oldBox(old, m.prev).left)
            } else {
                sectionAnchorDx(plan, s, old, new, oldX0, newX0)
            }
            plan.cachedAnchorDx[sectionIndex] = anchorDx
            drawSection(
                plan, s, plan.cachedTimings[sectionIndex], anchorDx,
                old, new, color, elapsedMs, slideP, oldX0, newX0,
                oldY, newY, entering = false, animatorScale = animatorScale,
            )
            sectionIndex++
        }
        // Indelibles in both passes, Samsung hide then show: entering
        // chars pass under survivors, never over.
        drawIndelibles(plan, old, new, color, slideP, oldX0, newX0, newDrawY, newSizeFactor)
        sectionIndex = 0
        var hasEntering = false
        while (sectionIndex < plan.sections.size) {
            if (plan.sections[sectionIndex].nextLen > 0) hasEntering = true
            drawSection(
                plan, plan.sections[sectionIndex], plan.cachedTimings[sectionIndex],
                plan.cachedAnchorDx[sectionIndex],
                old, new, color, elapsedMs, slideP, oldX0, newX0,
                oldY, newY, entering = true, animatorScale = animatorScale,
            )
            sectionIndex++
        }
        if (hasEntering && plan.indelibles.isNotEmpty()) {
            drawIndelibles(plan, old, new, color, slideP, oldX0, newX0, newDrawY, newSizeFactor)
        }
    }

    private fun DrawScope.drawIndelibles(plan: Plan, old: TextLayoutResult, new: TextLayoutResult, color: Color, slideP: Float, oldX0: Float, newX0: Float, newDrawY: Float, newSizeFactor: Float) {
        var i = 0
        while (i < plan.indelibles.size) {
            val m = plan.indelibles[i]
            val nb = plan.newBox(new, m.next)
            val x = lerp(oldX0 + plan.oldBox(old, m.prev).left, newX0 + nb.left, slideP)
            drawCharSlice(new, nb, x, newDrawY, color, alpha = 1f, scale = newSizeFactor, pivotLeft = true)
            i++
        }
    }

    private fun DrawScope.drawSection(
        plan: Plan,
        s: Section,
        timing: CascadeTiming,
        anchorDx: Float,
        old: TextLayoutResult,
        new: TextLayoutResult,
        color: Color,
        elapsedMs: Float,
        slideP: Float,
        oldX0: Float,
        newX0: Float,
        oldY: Float,
        newY: Float,
        entering: Boolean,
        animatorScale: Float,
    ) {
        val prevLen = s.prevLen
        val nextLen = s.nextLen
        val charMs = timing.charMs
        val interval = timing.interval
        val hideCharMs = timing.hideCharMs
        val hideInterval = timing.hideInterval
        // One section with a big length change scales about each
        // char's left edge on its side's baseline; the fade itself is
        // never rapid here. The single-segment regime has no scale
        // at all, so its pivot never applies.
        val pivotLeft = sectionPivotLeft(plan)
        val reverse = reverseOrder(s)
        // Leaving chars: fade and scale to 0.7 over their cascade
        // step, drifting with the anchor on the slide fraction. The
        // cascade step is not total-50; only the slide runs that.
        if (!entering) {
        for (k in 0 until prevLen) {
            val i = s.prevStart + k
            val order = if (reverse) prevLen - 1 - k else k
            val p = fadeScaleFraction(elapsedMs, order * hideInterval, hideCharMs, animatorScale)
            val alpha = 1f - p
            if (alpha <= 0f) continue
            val b = plan.oldBox(old, i)
            val x = oldX0 + b.left + anchorDx * slideP
            val scale = charScale(entering = false, p, plan.singleSegment)
            drawCharSlice(old, b, x, oldY, color, alpha, scale, pivotLeft)
        }
        }
        // Entering chars: fade in, scale from 0.7, drift in from the
        // anchor's old place, delayed as [cascadeTiming] worked out.
        val extraDelay = timing.extraDelay
        if (entering) {
        for (k in 0 until nextLen) {
            val i = s.nextStart + k
            val order = if (reverse) nextLen - 1 - k else k
            val p = fadeScaleFraction(elapsedMs, extraDelay + order * interval, charMs, animatorScale)
            val alpha = p
            if (alpha <= 0f) continue
            val b = plan.newBox(new, i)
            val x = newX0 + b.left - anchorDx * (1f - slideP)
            val scale = charScale(entering = true, p, plan.singleSegment)
            drawCharSlice(new, b, x, newY, color, alpha, scale, pivotLeft)
        }
        }
    }

    /**
     * Samsung's fallback regime. A whole-word side fades as one piece over
     * the full total, scale 0.9 at the far end, the entering side on its
     * own curve. A per-character side cascades: each char runs the full
     * total, 25 ms apart, rapid alpha, scale 0.7 — and the entering side
     * also scales as a container from 0.7 when there was a previous word,
     * so its chars scale twice. The set runs past the total by the
     * stagger, uncapped: the strip clock is extended by
     * [fallbackExtensionMs] so the last chars finish their scale, and
     * the container scale runs over that whole extended timeline,
     * Samsung's full-text animator taking the set's total duration
     * at the moment it is built, the longer side included.
     */
    private fun DrawScope.drawFallback(
        plan: Plan,
        old: TextLayoutResult,
        new: TextLayoutResult,
        color: Color,
        elapsedMs: Float,
        total: Float,
        oldX0: Float,
        newX0: Float,
        oldY: Float,
        newY: Float,
        animatorScale: Float,
        slotWidthPx: Float = 0f,
    ) {
        // No size or baseline lerp in the fallback: there are no
        // indelibles, and every piece keeps its own side's autosized
        // size and baseline under its 0.9 or 0.7 scale.
        val pMain = fadeScaleFraction(elapsedMs, 0f, total, animatorScale)
        if (plan.prevWhole) {
            val p = pMain
            if (p < 1f) {
                drawWholeWord(
                    old, oldX0, oldY, color, alpha = 1f - p,
                    scale = wholeScale(entering = false, p),
                )
            }
        } else {
            drawCharCascade(
                plan, old, oldX0, oldY, color, elapsedMs, total, entering = false,
                // Leaving chars run right-to-left only into an empty next.
                reverse = plan.next.isEmpty(), pivotLeft = plan.next.isEmpty(),
                animatorScale = animatorScale,
            )
        }
        if (plan.nextWhole) {
            val p = wholeNextFraction(elapsedMs, total, animatorScale)
            if (p > 0f) {
                drawWholeWord(
                    new, newX0, newY, color, alpha = p,
                    scale = wholeScale(entering = true, p),
                )
            }
        } else if (plan.prev.isEmpty()) {
            drawCharCascade(
                plan, new, newX0, newY, color, elapsedMs, total, entering = true,
                reverse = false, pivotLeft = true, animatorScale = animatorScale,
            )
        } else {
            // Cached on the plan, and read off the plan itself:
            // working it out from the words replanned the whole
            // morph, regex and matching included, on the first
            // drawn frame.
            if (plan.cachedFallbackExtensionMs < 0) {
                plan.cachedFallbackExtensionMs = fallbackExtensionMs(plan)
            }
            val containerMs = total + plan.cachedFallbackExtensionMs
            val container = charScale(
                entering = true,
                fadeScaleFraction(elapsedMs, 0f, containerMs, animatorScale),
            )
            withTransform({
                scale(container, container, Offset(containerPivotX(slotWidthPx, size.width, new.size.width.toFloat(), newX0), size.height / 2f))
            }) {
                drawCharCascade(
                    plan, new, newX0, newY, color, elapsedMs, total, entering = true,
                    reverse = false, pivotLeft = false, animatorScale = animatorScale,
                )
            }
        }
    }

    /** One word fading and scaling about its centre, Samsung's whole-word fallback. */
    private fun DrawScope.drawWholeWord(
        layout: TextLayoutResult,
        x0: Float,
        y: Float,
        color: Color,
        alpha: Float,
        scale: Float,
    ) {
        withTransform({
            scale(scale, scale, Offset(x0 + layout.size.width / 2f, size.height / 2f))
        }) {
            drawText(layout, color = color, topLeft = Offset(x0, y), alpha = quantizeAlpha(alpha))
        }
    }

    private fun DrawScope.drawCharCascade(
        plan: Plan,
        layout: TextLayoutResult,
        x0: Float,
        y: Float,
        color: Color,
        elapsedMs: Float,
        total: Float,
        entering: Boolean,
        reverse: Boolean,
        pivotLeft: Boolean,
        animatorScale: Float,
    ) {
        val length = layout.layoutInput.text.length
        var i = 0
        while (i < length) {
            val order = if (reverse) length - 1 - i else i
            val p = fadeScaleFraction(elapsedMs, order * FALLBACK_STAGGER_MS.toFloat(), total, animatorScale)
            val alpha = if (entering) rapidAlpha(p) else 1f - rapidAlpha(p)
            if (alpha > 0f) {
                val b = if (entering) plan.newBox(layout, i) else plan.oldBox(layout, i)
                drawCharSlice(layout, b, x0 + b.left, y, color, alpha, charScale(entering, p), pivotLeft)
            }
            i++
        }
    }

    /**
     * One character of [layout], clipped to its own box and drawn with its
     * box's left edge at [x]: a slice of the shaped word, so it lands
     * exactly where the resting word has it. Scaling is about the
     * character's centre at the strip's mid-height, as Samsung's is, or
     * about its left edge on the baseline where Samsung pivots there.
     */
    private fun DrawScope.drawCharSlice(
        layout: TextLayoutResult,
        box: Rect,
        x: Float,
        y: Float,
        color: Color,
        alpha: Float,
        scale: Float,
        pivotLeft: Boolean = false,
    ) {
        if (box.width <= 0f) return
        if (scale == 1f) {
            drawCharSliceClipped(layout, box, x, y, color, alpha)
        } else {
            val pivot = if (pivotLeft) {
                Offset(x, y + layout.firstBaseline)
            } else {
                Offset(x + box.width / 2f, size.height / 2f)
            }
            withTransform({ scale(scale, scale, pivot) }) {
                drawCharSliceClipped(layout, box, x, y, color, alpha)
            }
        }
    }

    /**
     * The slice itself, inlined at both call sites so drawing a
     * character allocates no capturing lambda per frame. The clip
     * sits inside the scale transform, so the canvas scales the
     * clip rect with the glyph: clipping to the unscaled box here
     * lands the clip exactly on the scaled box, at any scale and
     * either pivot. Widening the clip by the scale would scale it
     * twice, letting the neighbouring glyph bleed in past 1 and
     * cutting this glyph below 1.
     */
    private inline fun DrawScope.drawCharSliceClipped(
        layout: TextLayoutResult,
        box: Rect,
        x: Float,
        y: Float,
        color: Color,
        alpha: Float,
    ) {
        clipRect(x, 0f, x + box.width, size.height) {
            drawText(
                layout, color = color, topLeft = Offset(x - box.left, y),
                alpha = quantizeAlpha(alpha),
            )
        }
    }

    /**
     * How far the section's anchor moves, Samsung's arithmetic: a
     * left-aligned section anchors at its first character's start x
     * on each side, the right-aligned leading section at its last
     * character's start x, not its right edge. Indices clamp into
     * the word, so an empty side anchors at the clamped character;
     * the one exception is a left-aligned section with an empty
     * leaving side, whose leaving anchor adds that character's
     * width. [prevLeft]/[nextLeft] give a character's start x in
     * slot coordinates and [prevWidth] its width.
     */
    internal fun sectionAnchorDx(
        s: Section,
        prevLength: Int,
        nextLength: Int,
        prevLeft: (Int) -> Float,
        prevWidth: (Int) -> Float,
        nextLeft: (Int) -> Float,
    ): Float {
        fun clamp(index: Int, length: Int) = index.coerceIn(0, (length - 1).coerceAtLeast(0))
        return if (s.rightAligned) {
            nextLeft(clamp(s.nextEnd, nextLength)) - prevLeft(clamp(s.prevEnd, prevLength))
        } else if (s.prevEnd < s.prevStart) {
            val at = clamp(s.prevStart, prevLength)
            nextLeft(clamp(s.nextStart, nextLength)) - (prevLeft(at) + prevWidth(at))
        } else {
            nextLeft(clamp(s.nextStart, nextLength)) - prevLeft(clamp(s.prevStart, prevLength))
        }
    }

    // The draw-side anchor, worked out directly on the cached
    // boxes: routing it through the lambda-taking overload above
    // allocated three capturing lambdas per section on every drawn
    // frame. The arithmetic is that overload's, unchanged.
    private fun sectionAnchorDx(
        plan: Plan,
        s: Section,
        old: TextLayoutResult,
        new: TextLayoutResult,
        oldX0: Float,
        newX0: Float,
    ): Float {
        val prevLength = old.layoutInput.text.length
        val nextLength = new.layoutInput.text.length
        fun prevClamp(index: Int) = index.coerceIn(0, (prevLength - 1).coerceAtLeast(0))
        fun nextClamp(index: Int) = index.coerceIn(0, (nextLength - 1).coerceAtLeast(0))
        return if (s.rightAligned) {
            (newX0 + plan.newBox(new, nextClamp(s.nextEnd)).left) -
                (oldX0 + plan.oldBox(old, prevClamp(s.prevEnd)).left)
        } else if (s.prevEnd < s.prevStart) {
            val at = prevClamp(s.prevStart)
            val box = plan.oldBox(old, at)
            (newX0 + plan.newBox(new, nextClamp(s.nextStart)).left) -
                (oldX0 + box.left + box.width)
        } else {
            (newX0 + plan.newBox(new, nextClamp(s.nextStart)).left) -
                (oldX0 + plan.oldBox(old, prevClamp(s.prevStart)).left)
        }
    }

    /**
     * Cascade direction, Samsung's rule: a left-aligned section that
     * shrinks, or a right-aligned one that grows or holds, runs its
     * characters in reverse.
     */
    private fun reverseOrder(s: Section): Boolean =
        if (s.rightAligned) s.nextLen >= s.prevLen else s.nextLen < s.prevLen

    private fun lerp(from: Float, to: Float, p: Float): Float = from + (to - from) * p

    /**
     * Samsung's paint alpha is an integer 0 to 255, truncated from the
     * animated fraction, not a float: quantize the same way so a fading
     * character sits at most one step below the float value, never above.
     */
    internal fun quantizeAlpha(alpha: Float): Float =
        (alpha.coerceIn(0f, 1f) * 255f).toInt() / 255f
}

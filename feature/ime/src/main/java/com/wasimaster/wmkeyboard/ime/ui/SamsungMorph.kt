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
    )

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
        if (!eligible(prev, next)) {
            // Each fallback side is whole-word when it is itself complex or
            // empty, or the lengths differ by more than 15; otherwise it
            // cascades per character.
            fun whole(side: String) = side.isEmpty() || !PlainText.matches(side) ||
                abs(prev.length - next.length) > 15
            return Plan(
                prev, next, emptyList(), emptyList(), singleSegment = false, fallback = true,
                prevWhole = whole(prev), nextWhole = whole(next),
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
        return out.sortedBy { it.prev }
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
     * setting, never more), halved to [TOTAL_FAST_MS] when the previous run
     * was interrupted in its first half. A key touch ends the strip clock
     * outright, so an interrupted-but-untouched run is the async-refresh
     * case Samsung's rule is for.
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
    internal fun timelineExtensionMs(prev: String, next: String, totalMs: Int): Int {
        if (prev == next || prev.length >= 20 || next.length >= 20) return 0
        val plan = plan(prev, next)
        if (plan.fallback) return fallbackExtensionMs(prev, next)
        if (plan.singleSegment) return 0
        val total = totalMs.toFloat()
        var latestEnd = total
        for (s in plan.sections) {
            val timing = cascadeTiming(plan, s, total)
            if (s.prevLen > 0) {
                latestEnd = maxOf(
                    latestEnd,
                    (s.prevLen - 1) * timing.hideInterval + timing.hideCharMs,
                )
            }
            if (s.nextLen > 0) {
                latestEnd = maxOf(
                    latestEnd,
                    timing.extraDelay + (s.nextLen - 1) * timing.interval + timing.charMs,
                )
            }
        }
        return (latestEnd - total).toInt().coerceAtLeast(0)
    }

    /**
     * How far past [totalMs] a fallback cascade for [prev] -> [next] runs.
     * Each per-character side starts its chars [FALLBACK_STAGGER_MS] apart
     * and every char runs the full total, so the set ends at
     * total + 25 * (n - 1) for the longer per-character side — Samsung
     * does not cap it at the total. Whole-word sides and the ordinary
     * morph end inside the total and extend nothing. Sides at or past
     * the renderer's 20-char limit never draw a morph, so they extend
     * nothing either.
     */
    internal fun fallbackExtensionMs(prev: String, next: String): Int {
        if (prev == next || prev.length >= 20 || next.length >= 20) return 0
        val plan = plan(prev, next)
        if (!plan.fallback) return 0
        val n = maxOf(
            if (plan.prevWhole) 0 else prev.length,
            if (plan.nextWhole) 0 else next.length,
        )
        return if (n > 1) FALLBACK_STAGGER_MS * (n - 1) else 0
    }

    // ---- drawing ------------------------------------------------------------

    /**
     * Draws the morph [elapsedMs] into a run of [totalMs], in a slot the
     * draw scope's size: the new word's layout is the scope (the strip sizes
     * the line to it), the old word centred about the same middle.
     */
    internal fun DrawScope.drawMorph(
        plan: Plan,
        old: TextLayoutResult,
        new: TextLayoutResult,
        color: Color,
        elapsedMs: Float,
        totalMs: Int,
    ) {
        val total = totalMs.toFloat()
        val slideMs = (total - 50f).coerceAtLeast(1f)
        val oldX0 = (size.width - old.size.width) / 2f
        val newX0 = (size.width - new.size.width) / 2f
        val oldY = (size.height - old.size.height) / 2f
        val newY = (size.height - new.size.height) / 2f
        if (plan.fallback) {
            drawFallback(plan, old, new, color, elapsedMs, total, oldX0, newX0, oldY, newY)
            return
        }
        // Single-segment slides run the full total on the main curve with
        // no delay; multi-section slides wait 50 ms and run total-50.
        val slideP = if (plan.singleSegment) {
            EaseMain.transform(sub(elapsedMs, 0f, total))
        } else {
            EaseSlide.transform(sub(elapsedMs, 50f, slideMs))
        }
        // Text size and baseline lerp between the two words on the slide
        // fraction, for every character, not only the indelibles: Samsung
        // autosizes each candidate (17dp down to 12dp), so a changed
        // section drawn at its own side's size would sit up to 5dp of
        // size away from the indelibles beside it mid-morph. Each side's
        // factor is the lerped size over that side's layout size, applied
        // on top of the section's own 0.7 scale.
        val oldSize = old.layoutInput.style.fontSize.value
        val newSize = new.layoutInput.style.fontSize.value
        val lerpedSize = if (oldSize.isFinite() && newSize.isFinite() &&
            oldSize > 0f && newSize > 0f
        ) {
            lerp(oldSize, newSize, slideP)
        } else {
            newSize
        }
        val oldSizeFactor = if (oldSize > 0f) lerpedSize / oldSize else 1f
        val newSizeFactor = if (newSize > 0f) lerpedSize / newSize else 1f
        val lerpedBaseline = lerp(oldY + old.firstBaseline, newY + new.firstBaseline, slideP)
        val oldDrawY = lerpedBaseline - old.firstBaseline
        val newDrawY = lerpedBaseline - new.firstBaseline
        // Samsung draws the hide side, then the show side, with the
        // indelible chars at full alpha between them.
        for (s in plan.sections) {
            drawSection(
                plan, s, old, new, color, elapsedMs, total, slideP, oldX0, newX0,
                oldDrawY, newDrawY, oldSizeFactor, newSizeFactor, entering = false,
            )
        }
        // Indelible chars: full alpha, sliding from their old x to their new,
        // expanding from the left edge on the baseline, not from the
        // character's centre.
        for (m in plan.indelibles) {
            val ob = old.getBoundingBox(m.prev)
            val nb = new.getBoundingBox(m.next)
            val x = lerp(oldX0 + ob.left, newX0 + nb.left, slideP)
            drawCharSlice(new, nb, x, newDrawY, color, alpha = 1f, scale = newSizeFactor, pivotLeft = true)
        }
        for (s in plan.sections) {
            drawSection(
                plan, s, old, new, color, elapsedMs, total, slideP, oldX0, newX0,
                oldDrawY, newDrawY, oldSizeFactor, newSizeFactor, entering = true,
            )
        }
    }

    private fun DrawScope.drawSection(
        plan: Plan,
        s: Section,
        old: TextLayoutResult,
        new: TextLayoutResult,
        color: Color,
        elapsedMs: Float,
        total: Float,
        slideP: Float,
        oldX0: Float,
        newX0: Float,
        oldY: Float,
        newY: Float,
        oldSizeFactor: Float,
        newSizeFactor: Float,
        entering: Boolean,
    ) {
        val prevLen = s.prevLen
        val nextLen = s.nextLen
        val timing = cascadeTiming(plan, s, total)
        val charMs = timing.charMs
        val interval = timing.interval
        val hideCharMs = timing.hideCharMs
        val hideInterval = timing.hideInterval
        // One section with a big length change scales about each char's
        // left edge on the baseline; the fade itself is never rapid here.
        // The single-segment regime has no 0.7 scale, only the size lerp,
        // so it too pivots on the left edge and baseline: a centre pivot
        // would pull the lerped baseline toward the strip's mid-height.
        val pivotLeft = plan.singleSegment || (plan.sections.size == 1 &&
            abs(plan.next.length - plan.prev.length) > 2)
        val anchorDx = if (plan.singleSegment) {
            // Samsung's single-segment drift: how far the surviving
            // segment's first letter moves, applied to the changed chars.
            val m = plan.indelibles.first()
            (newX0 + new.getBoundingBox(m.next).left) - (oldX0 + old.getBoundingBox(m.prev).left)
        } else {
            sectionAnchorDx(s, old, new, oldX0, newX0)
        }
        val reverse = reverseOrder(s)
        // Leaving chars: fade out over total-50, scale to 0.7, drift with the anchor.
        if (!entering) {
        for (k in 0 until prevLen) {
            val i = s.prevStart + k
            val order = if (reverse) prevLen - 1 - k else k
            val p = EaseMain.transform(sub(elapsedMs, order * hideInterval, hideCharMs))
            val alpha = 1f - p
            if (alpha <= 0f) continue
            val b = old.getBoundingBox(i)
            val x = oldX0 + b.left + anchorDx * slideP
            val scale = (if (plan.singleSegment) 1f else lerp(1f, 0.7f, p)) * oldSizeFactor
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
            val p = EaseMain.transform(sub(elapsedMs, extraDelay + order * interval, charMs))
            val alpha = p
            if (alpha <= 0f) continue
            val b = new.getBoundingBox(i)
            val x = newX0 + b.left - anchorDx * (1f - slideP)
            val scale = (if (plan.singleSegment) 1f else lerp(0.7f, 1f, p)) * newSizeFactor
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
    ) {
        // The size and baseline lerp runs here too, on the main curve over
        // the full total, unless a side is empty: an empty side has no
        // candidate size to lerp from, so the other side keeps its own.
        val pMain = EaseMain.transform(sub(elapsedMs, 0f, total))
        val oldSize = old.layoutInput.style.fontSize.value
        val newSize = new.layoutInput.style.fontSize.value
        val sized = plan.prev.isNotEmpty() && plan.next.isNotEmpty() &&
            oldSize.isFinite() && newSize.isFinite() && oldSize > 0f && newSize > 0f
        val lerpedSize = if (sized) lerp(oldSize, newSize, pMain) else newSize
        val oldSizeFactor = if (sized) lerpedSize / oldSize else 1f
        val newSizeFactor = if (sized) lerpedSize / newSize else 1f
        val lerpedBaseline = if (sized) {
            lerp(oldY + old.firstBaseline, newY + new.firstBaseline, pMain)
        } else {
            newY + new.firstBaseline
        }
        val oldDrawY = if (sized) lerpedBaseline - old.firstBaseline else oldY
        val newDrawY = if (sized) lerpedBaseline - new.firstBaseline else newY
        if (plan.prevWhole) {
            val p = pMain
            if (p < 1f) {
                drawWholeWord(
                    old, oldX0, oldDrawY, color, alpha = 1f - p,
                    scale = lerp(1f, 0.9f, p) * oldSizeFactor,
                )
            }
        } else {
            drawCharCascade(
                old, oldX0, oldDrawY, color, elapsedMs, total, entering = false,
                // Leaving chars run right-to-left only into an empty next.
                reverse = plan.next.isEmpty(), pivotLeft = plan.next.isEmpty(),
                sizeFactor = oldSizeFactor,
            )
        }
        if (plan.nextWhole) {
            val p = EaseWholeNext.transform(sub(elapsedMs, 0f, total))
            if (p > 0f) {
                drawWholeWord(
                    new, newX0, newDrawY, color, alpha = p,
                    scale = lerp(0.9f, 1f, p) * newSizeFactor,
                )
            }
        } else if (plan.prev.isEmpty()) {
            drawCharCascade(
                new, newX0, newDrawY, color, elapsedMs, total, entering = true,
                reverse = false, pivotLeft = true, sizeFactor = newSizeFactor,
            )
        } else {
            val containerMs = total + fallbackExtensionMs(plan.prev, plan.next)
            val container = lerp(0.7f, 1f, EaseMain.transform(sub(elapsedMs, 0f, containerMs)))
            withTransform({
                scale(container, container, Offset(newX0 + new.size.width / 2f, size.height / 2f))
            }) {
                drawCharCascade(
                    new, newX0, newDrawY, color, elapsedMs, total, entering = true,
                    reverse = false, pivotLeft = false, sizeFactor = newSizeFactor,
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
        layout: TextLayoutResult,
        x0: Float,
        y: Float,
        color: Color,
        elapsedMs: Float,
        total: Float,
        entering: Boolean,
        reverse: Boolean,
        pivotLeft: Boolean,
        sizeFactor: Float,
    ) {
        val text = layout.layoutInput.text.text
        for (i in text.indices) {
            val order = if (reverse) text.length - 1 - i else i
            val p = EaseMain.transform(sub(elapsedMs, order * FALLBACK_STAGGER_MS.toFloat(), total))
            val alpha = if (entering) rapidAlpha(p) else 1f - rapidAlpha(p)
            if (alpha <= 0f) continue
            val b = layout.getBoundingBox(i)
            val scale = (if (entering) lerp(0.7f, 1f, p) else lerp(1f, 0.7f, p)) * sizeFactor
            drawCharSlice(layout, b, x0 + b.left, y, color, alpha, scale, pivotLeft)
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
        val draw = {
            // The clip sits inside the scale transform below, so the
            // canvas scales the clip rect with the glyph: clipping to the
            // unscaled box here lands the clip exactly on the scaled
            // box, at any scale and either pivot. Widening the clip by
            // the scale would scale it twice, letting the neighbouring
            // glyph bleed in past 1 and cutting this glyph below 1.
            clipRect(x, 0f, x + box.width, size.height) {
                drawText(
                    layout, color = color, topLeft = Offset(x - box.left, y),
                    alpha = quantizeAlpha(alpha),
                )
            }
        }
        if (scale == 1f) {
            draw()
        } else {
            val pivot = if (pivotLeft) {
                Offset(x, y + layout.firstBaseline)
            } else {
                Offset(x + box.width / 2f, size.height / 2f)
            }
            withTransform({ scale(scale, scale, pivot) }) { draw() }
        }
    }

    /**
     * How far the section's anchor moves: its start for a left-aligned
     * section, its end for the right-aligned leading one. An empty side
     * anchors where the other side begins or ends.
     */
    private fun sectionAnchorDx(
        s: Section,
        old: TextLayoutResult,
        new: TextLayoutResult,
        oldX0: Float,
        newX0: Float,
    ): Float {
        fun anchor(layout: TextLayoutResult, start: Int, end: Int, x0: Float): Float = when {
            end < start -> x0 + if (s.rightAligned) {
                // Nothing on this side: anchor at the following segment's start,
                // which is where the section's end would be.
                if (start < layout.layoutInput.text.length) layout.getBoundingBox(start).left
                else layout.size.width.toFloat()
            } else {
                if (start > 0) layout.getBoundingBox(start - 1).right else 0f
            }
            s.rightAligned -> x0 + layout.getBoundingBox(end).right
            else -> x0 + layout.getBoundingBox(start).left
        }
        return anchor(new, s.nextStart, s.nextEnd, newX0) -
            anchor(old, s.prevStart, s.prevEnd, oldX0)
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
    private fun quantizeAlpha(alpha: Float): Float =
        (alpha.coerceIn(0f, 1f) * 255f).toInt() / 255f
}

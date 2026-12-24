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
import com.wasimaster.wmkeyboard.core.settings.MotionBudget
import com.wasimaster.wmkeyboard.core.settings.SuggestionMotion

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
     */
    suspend fun fadeTo(target: Float, durationMs: Int, easing: Easing = LinearEasing) {
        val from = value
        if (from == target) return
        val touches = KeyTouches.count
        var startedAt = -1L
        while (value != target) {
            withFrameMillis { now ->
                // The first frame already moves: one that repeats the value it
                // started from is a frame spent on nothing.
                if (startedAt < 0L) startedAt = now - FIRST_STEP_MS
                value = stripFadeAt(from, target, now - startedAt, durationMs, KeyTouches.count != touches, easing)
            }
        }
    }

    private companion object {
        const val FIRST_STEP_MS = 8L
    }
}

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
    private var lastChangeAtMs = 0L

    /** The latest change of words. */
    var run = 0
        private set

    /** How long the latest run takes: its base, or Samsung's halved total when interrupted early. */
    var runDurationMs = WORD_FADE_MS
        private set

    /**
     * Notes the [words] being composed. A change of them starts a new run in
     * this very composition, so its first frame draws the old words and not
     * the new ones at full strength. The first set, and any set while
     * [animate] is off, is simply there.
     *
     * [baseDurationMs] is the run's length at rest. A change landing in the
     * first half of the run before it — an async refresh, since a key touch
     * ends a run outright and leaves it at 1 — halves a Samsung-length run
     * to 150 ms, Samsung's own interruption rule.
     */
    fun show(words: List<String>, animate: Boolean, baseDurationMs: Int = WORD_FADE_MS): Int {
        if (words == shown) return run
        val first = shown == null
        val now = System.currentTimeMillis()
        // Fast typing: a long (Samsung-length) run that is replaced before
        // it could be read only ghosts — the next key snaps it to a word
        // never really seen, then morphs out of that. Snap clean instead;
        // the morph returns once changes slow down.
        val rapid = !first && baseDurationMs > RAPID_SNAP_MS &&
            lastChangeAtMs != 0L && now - lastChangeAtMs < RAPID_SNAP_MS
        lastChangeAtMs = now
        val interruptedEarly = !first && animate && fade.value < 0.5f
        shown = words
        run++
        runDurationMs = SamsungMorph.totalMs(baseDurationMs, interruptedEarly)
        fade.snapTo(if (first || !animate || rapid) 1f else 0f)
        return run
    }

    /** How far in the words that changed in [changedIn] are, 0 to 1. */
    fun progress(changedIn: Int): Float = if (changedIn == run) fade.value else 1f

    /** Milliseconds into the run [changedIn], for a draw that times its own parts. */
    fun elapsedMs(changedIn: Int): Float = progress(changedIn) * runDurationMs

    suspend fun play(which: Int, easing: Easing = LinearEasing) {
        if (which == run) fade.fadeTo(1f, runDurationMs, easing)
    }

    companion object {
        /** Four frames at 60 Hz: long enough to soften the swap, over before the next key. */
        const val WORD_FADE_MS = 70

        /** The Yandex suggestion panel's fade: old words out, new words in, over 100 ms. */
        const val YANDEX_WORD_FADE_MS = 100

        /** Samsung's candidate fade-in: the full 300 ms run (fade-out is 50 ms shorter). */
        const val SAMSUNG_WORD_FADE_MS = 300

        /** Changes closer together than this snap instead of morphing. */
        const val RAPID_SNAP_MS = 200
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
internal fun rememberStripWordFade(words: List<String>, enabled: Boolean, rowAlpha: () -> Float, morphing: Boolean = true): StripWordFade {
    val fade = remember { StripWordFade() }
    val style = LocalKbTheme.current.motion.animations.suggestions
    // A picked motion replaces the fade — except Yandex, whose whole effect
    // is this cross-fade (old set dissolving into the new) plus the bounds
    // settle in its word pose, so the fade stays and runs at Yandex's 100 ms.
    val animate = enabled && !stripFadesCut() &&
        (style == SuggestionMotion.OFF || style == SuggestionMotion.YANDEX || style == SuggestionMotion.SAMSUNG) &&
        // Unobserved: the row's own fade moves it every frame, and none of
        // those is a reason to compose the strip again.
        Snapshot.withoutReadObservation { rowAlpha() } > 0f
    // Samsung's clock is the morph clock: linear, so progress is elapsed
    // time and the morph derives its own curves from it. Its base follows
    // the speed setting, capped at Samsung's 300 — slower never stretches
    // the morph past what Samsung itself runs.
    // The 300 ms clock is the morph's; where no morph runs (a scrolling
    // strip) it would only overlap old and new words, so use the short fade.
    val baseDurationMs = if (style == SuggestionMotion.SAMSUNG && morphing) {
        SamsungMorph.baseMs(LocalKbTheme.current.motion.animations.suggestionsSpeed)
    } else if (style == SuggestionMotion.SAMSUNG) {
        StripWordFade.WORD_FADE_MS
    } else {
        stripWordFadeMs(style)
    }
    val run = fade.show(words, animate, baseDurationMs)
    LaunchedEffect(fade, run) { fade.play(run) }
    return fade
}

/** How long the strip's cross-fade runs under [style]: Yandex and Samsung keep theirs, the rest share the short one. */
internal fun stripWordFadeMs(style: SuggestionMotion): Int = when (style) {
    SuggestionMotion.YANDEX -> StripWordFade.YANDEX_WORD_FADE_MS
    SuggestionMotion.SAMSUNG -> StripWordFade.SAMSUNG_WORD_FADE_MS
    else -> StripWordFade.WORD_FADE_MS
}


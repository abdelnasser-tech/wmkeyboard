package com.wasimaster.wmkeyboard.core.prediction

import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A clear correction is the word a space writes, so it is the word the
 * strip marks blue (YWM Keyboard, 2026-12-24): `wjat` showed
 * `water watch wjat what what's` with nothing marked and a space kept
 * the typo, and `forgog` did the same beside `forgot`.
 *
 * Two vetoes stacked. The strip keeps a slot for the word exactly as
 * typed, and that echo was read as the strip offering the typed word in
 * its own right, which stood every fix down. Behind it, the learned
 * gate, fitted on scattered taps, scores a typo struck cleanly on the
 * neighbouring key as a word typed on purpose. The engine is judged
 * here the way the phone judges it: learned gate on, default
 * confidence, and the strip's exact echo reported.
 */
class AutocorrectMarkingTest {

    private fun engine(vararg words: Pair<String, Int>): SuggestionEngine =
        SuggestionEngine(PackedTrie.of(words.toList()), BengaliPhoneticIndex(emptyList()), UserLexicon(null))
            .apply {
                autocorrectConfidence = SuggestionEngine.DEFAULT_AUTOCORRECT_CONFIDENCE
                learnedGate = true
            }

    private fun english(): SuggestionEngine = engine(
        "what" to 8_609, "water" to 5_126, "watch" to 5_199,
        "forgot" to 4_054, "forget" to 5_104, "forgotten" to 3_350,
        "notification" to 2_000, "notifications" to 800, "modification" to 1_500,
        "shortcut" to 943, "short" to 5_000, "the" to 10_000,
    )

    @Test fun wjatCorrectsToWhat() {
        val e = english()
        assertEquals("what", e.decideCorrection("wjat").apply)
        // The typed-word slot on the strip is an echo, not an offer.
        assertEquals("what", e.decideCorrection("wjat", exactOffered = true).apply)
    }

    @Test fun forgogCorrectsToForgot() {
        val e = english()
        assertEquals("forgot", e.decideCorrection("forgog").apply)
        assertEquals("forgot", e.decideCorrection("forgog", exactOffered = true).apply)
    }

    @Test fun noficationCorrectsToNotification() {
        val e = english()
        assertEquals("notification", e.decideCorrection("nofication").apply)
        assertEquals("notification", e.decideCorrection("nofication", exactOffered = true).apply)
    }

    @Test fun shorycutsCorrectsToShortcuts() {
        val e = english()
        assertEquals("shortcuts", e.decideCorrection("shorycuts").apply)
        assertEquals("shortcuts", e.decideCorrection("shorycuts", exactOffered = true).apply)
    }

    @Test fun validWordsStandAsTyped() {
        val e = engine(
            "transformation" to 900, "transform" to 2_000, "shortcut" to 943,
            "what" to 8_609, "the" to 10_000,
        )
        assertNull(e.decideCorrection("Transformations", exactOffered = true).apply)
        assertNull(e.decideCorrection("Transformations", exactOffered = true).offer)
        assertNull(e.decideCorrection("shortcuts", exactOffered = true).apply)
        assertNull(e.decideCorrection("what", exactOffered = true).apply)
    }

    @Test fun aFarSubstitutionIsNotAClearSlip() {
        // `q` is no neighbour of `h`: a letter reached for, not a slip,
        // however common the word it nearly spells.
        val e = english()
        assertNull(e.decideCorrection("wqat").apply)
    }

    @Test fun aCloseRivalKeepsTheGate() {
        // `what` and `wait` are both one neighbouring key from `wjat`
        // and nearly as common: ambiguous, so nothing is forced.
        val e = engine("what" to 1_000, "wait" to 900, "the" to 10_000)
        assertNull(e.decideCorrection("wjat").apply)
    }

    @Test fun aRareWordOnlyTheAospListHoldsStands() {
        val e = english()
        e.phraseList = PackedTrie.of(listOf("nofication" to 10))
        assertNull(e.decideCorrection("nofication", exactOffered = true).apply)
    }
}

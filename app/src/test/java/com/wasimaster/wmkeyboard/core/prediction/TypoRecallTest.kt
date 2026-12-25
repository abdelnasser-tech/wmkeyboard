package com.wasimaster.wmkeyboard.core.prediction

import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Edit-distance recall for deletion and transposition typos of common
 * words (YWM Keyboard, 2026-12-24): `nofication` showed only itself on
 * the strip, with no `notification` offered, and `shorycuts` never
 * offered `shortcuts`.
 *
 * Two different gaps. `notification` is two missed letters away, and two
 * far insertions price past the fuzzy walk's edit cap, so the walk prunes
 * it. `shortcuts` is a plural the ranked list left out while keeping
 * `shortcut`, so the word meant was never a candidate at all. The recall
 * in [SuggestionEngine] reads both shapes directly, only for a word no
 * list vouches for, and leaves a valid word and a genuine rare word
 * alone. Prediction tolerance is untouched.
 */
class TypoRecallTest {

    private fun engine(vararg words: Pair<String, Int>): SuggestionEngine =
        SuggestionEngine(PackedTrie.of(words.toList()), BengaliPhoneticIndex(emptyList()), UserLexicon(null))
            .apply { autocorrectConfidence = 1.5 }

    @Test fun noficationSuggestsNotificationFirst() {
        val e = engine(
            "notification" to 2_000, "notifications" to 800, "modification" to 1_500,
            "notify" to 900, "the" to 10_000,
        )
        assertEquals("notification", e.suggest("nofication", null).firstOrNull())
    }

    @Test fun aWordMissingOneLetterIsRecalledToo() {
        val e = engine("shortcuts" to 1_200, "shortcut" to 1_500, "the" to 10_000)
        assertEquals("shortcuts", e.suggest("shorcuts", null).firstOrNull())
    }

    @Test fun shorycutsSuggestsShortcutsFirst() {
        // Only the singular is listed: the plural meant is synthesized.
        val e = engine("shortcut" to 1_500, "short" to 3_000, "the" to 10_000)
        assertEquals("shortcuts", e.suggest("shorycuts", null).firstOrNull())
    }

    @Test fun aTransposedPluralSuggestsShortcutsFirst() {
        val e = engine("shortcut" to 1_500, "short" to 3_000, "the" to 10_000)
        assertEquals("shortcuts", e.suggest("shrotcuts", null).firstOrNull())
    }

    @Test fun transformationsStaysValidAndIsNotRecalled() {
        val e = engine("transformation" to 900, "transform" to 2_000, "the" to 10_000)
        assertTrue(e.isValidAsTyped("Transformations"))
        assertNull(e.shouldAutocorrect("Transformations"))
        assertNull(e.decideCorrection("Transformations").apply)
        assertNull(e.decideCorrection("Transformations").offer)
    }

    @Test fun aGenuineRareWordIsNotForceCorrected() {
        // A rare word only the AOSP list holds stands as typed, even though
        // a commoner word is a deletion away; the recall never runs for it.
        val e = engine("notification" to 2_000, "the" to 10_000)
        e.phraseList = PackedTrie.of(listOf("nofication" to 10))
        assertTrue(e.isValidAsTyped("nofication"))
        assertNull(e.shouldAutocorrect("nofication"))
        assertFalse(e.suggest("nofication", null).firstOrNull() == "notification")
    }

    @Test fun aRareCandidateIsNotRecalled() {
        // The same shape with a merely listed, uncommon word at the end of
        // it: not evidence the user meant that word.
        val e = engine("notification" to 5, "the" to 10_000)
        assertFalse("notification" in e.suggest("nofication", null))
    }

    @Test fun aClearRecallIsAppliedAndMarked() {
        // Offered on the strip and, when it leads every rival clearly,
        // applied by the correction decision: the slot shown is the
        // word a space writes, marked as such, not a suggestion beside
        // a typo a space then keeps.
        val e = engine("notification" to 2_000, "shortcut" to 1_500, "the" to 10_000)
        assertEquals("notification", e.suggest("nofication", null).firstOrNull())
        assertEquals("notification", e.shouldAutocorrect("nofication"))
        assertEquals("shortcuts", e.shouldAutocorrect("shorycuts"))
    }
}

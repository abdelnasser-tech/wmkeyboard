package com.wasimaster.wmkeyboard.core.prediction

import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A valid word is never autocorrected away. The ranked English list holds
 * `transformation` but not `transformations`, and the verb-form rule cannot
 * vouch for a noun plural (it asks the stem for a past or participle), so a
 * space "fixed" the plural to the singular and the strip showed the exact
 * word in white beside a blue singular. A regular plural of a listed
 * singular, and any word the bundled AOSP list holds, stands as typed.
 * Genuine typos still correct.
 */
class ValidWordProtectionTest {

    private fun engine(vararg words: Pair<String, Int>): SuggestionEngine =
        SuggestionEngine(PackedTrie.of(words.toList()), BengaliPhoneticIndex(emptyList()), UserLexicon(null))
            .apply { autocorrectConfidence = 1.5 }

    @Test fun aRegularPluralTheListLeftOutIsLeftAlone() {
        val e = engine("transformation" to 900, "transform" to 2_000, "the" to 10_000)
        assertNull(e.shouldAutocorrect("transformations"))
        assertNull(e.shouldAutocorrect("Transformations"))
        val decision = e.decideCorrection("Transformations")
        assertNull(decision.apply)
        assertNull(decision.offer)
        assertTrue(e.isValidAsTyped("Transformations"))
    }

    @Test fun esIesAndPlainPluralsAreLeftAlone() {
        val e = engine(
            "city" to 900, "box" to 900, "watch" to 900, "house" to 900, "hero" to 500,
        )
        assertNull(e.shouldAutocorrect("cities"))
        assertNull(e.shouldAutocorrect("boxes"))
        assertNull(e.shouldAutocorrect("watches"))
        assertNull(e.shouldAutocorrect("houses"))
        assertNull(e.shouldAutocorrect("heroes"))
    }

    @Test fun aWordOnlyTheAospListHoldsIsLeftAlone() {
        val e = engine("serendipitous" to 900, "the" to 10_000)
        e.phraseList = PackedTrie.of(listOf("serendipity" to 100))
        assertNull(e.shouldAutocorrect("serendipity"))
        assertTrue(e.isValidAsTyped("serendipity"))
    }

    @Test fun genuineTyposStillCorrect() {
        val e = engine("transformation" to 900, "the" to 10_000, "then" to 50)
        assertFalse(e.isValidAsTyped("transformatoins"))
        assertEquals("transformation", e.shouldAutocorrect("transformtion"))
        assertEquals("the", e.shouldAutocorrect("teh"))
        assertEquals("the", e.shouldAutocorrect("thes"))
    }

    @Test fun wrongPluralShapesAreNotShielded() {
        val e = engine("fix" to 900, "try" to 900, "child" to 900, "the" to 10_000)
        assertFalse(e.isValidAsTyped("fixs"))
        assertFalse(e.isValidAsTyped("trys"))
        assertFalse(e.isValidAsTyped("childs"))
        assertFalse(e.isValidAsTyped("thes"))
    }

    @Test fun offWhenEnglishIsNotInTheMix() {
        val e = engine("transformation" to 900)
        e.englishSources = false
        e.customDictionary = PackedTrie.of(listOf("transformation" to 900))
        assertFalse(e.isValidAsTyped("transformations"))
        assertEquals("transformation", e.shouldAutocorrect("transformations"))
    }
}

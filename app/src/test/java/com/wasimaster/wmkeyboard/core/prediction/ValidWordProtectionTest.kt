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
        // Valid as typed, not merely uncorrected by accident: `boxes`
        // off a three-letter stem used to fail the plural rule and pass
        // this test only because no candidate shape fired either.
        assertTrue(e.isValidAsTyped("boxes"))
        assertTrue(e.isValidAsTyped("cities"))
        assertTrue(e.isValidAsTyped("watches"))
    }

    @Test fun shortcutsAreLeftAlone() {
        val e = engine("shortcut" to 943, "short" to 5_000, "the" to 10_000)
        assertNull(e.shouldAutocorrect("shortcuts"))
        assertNull(e.shouldAutocorrect("Shortcuts"))
        assertTrue(e.isValidAsTyped("Shortcuts"))
        val decision = e.decideCorrection("Shortcuts")
        assertNull(decision.apply)
        assertNull(decision.offer)
    }

    @Test fun plainSOnAnIeSingularAndVesPluralsAreLeftAlone() {
        // `cookies` and `movies` end in -ies but are plain -s on an -ie
        // singular; the -ies reading alone used to return unprotected.
        // `wolves` and `lives` are the named -ves stems.
        val e = engine(
            "cookie" to 900, "movie" to 900, "wolf" to 900, "life" to 900,
            "knife" to 900, "chief" to 900,
        )
        assertTrue(e.isValidAsTyped("cookies"))
        assertTrue(e.isValidAsTyped("movies"))
        assertTrue(e.isValidAsTyped("wolves"))
        assertTrue(e.isValidAsTyped("lives"))
        assertTrue(e.isValidAsTyped("knives"))
        assertNull(e.shouldAutocorrect("cookies"))
        assertNull(e.shouldAutocorrect("wolves"))
        // The -ves shape alone vouches for nothing.
        assertFalse(e.isValidAsTyped("chieves"))
    }

    @Test fun aTypoOfAPluralFixesToThePluralNotTheSingular() {
        val e = engine(
            "transformation" to 900, "shortcut" to 900, "watch" to 900,
            "dictionary" to 900, "box" to 900, "the" to 10_000,
        )
        assertEquals("transformations", e.shouldAutocorrect("transformatoins"))
        assertEquals("transformations", e.shouldAutocorrect("transformatons"))
        assertEquals("shortcuts", e.shouldAutocorrect("shorcuts"))
        assertEquals("Shortcuts", e.shouldAutocorrect("Shorcuts"))
        // -es and -ies plurals, whose singular is three edits away.
        assertEquals("watches", e.shouldAutocorrect("wathches"))
        assertEquals("dictionaries", e.shouldAutocorrect("dictinoaries"))
        assertEquals("boxes", e.shouldAutocorrect("boses"))
    }

    @Test fun anExactSuggestionIsNeverReplaced() {
        val e = engine("transformation" to 900, "the" to 10_000, "then" to 50)
        // Without the strip's word this is an ordinary typo fix.
        assertEquals("the", e.shouldAutocorrect("teh"))
        val decision = e.decideCorrection("teh", exactOffered = true)
        assertNull(decision.apply)
        assertNull(decision.offer)
        val plural = e.decideCorrection("Transformations", exactOffered = true)
        assertNull(plural.apply)
        assertNull(plural.offer)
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

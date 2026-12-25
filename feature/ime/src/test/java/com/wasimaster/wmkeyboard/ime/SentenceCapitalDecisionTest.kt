package com.wasimaster.wmkeyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * First-letter capitalization at a sentence boundary: the decision that
 * overrules the field's caps mode, which reads the last mark alone. True
 * arms the one-shot shift, false withholds it, null leaves the field to
 * decide. Nothing here rewrites typed text, so Send stays verbatim.
 */
class SentenceCapitalDecisionTest {

    @Test
    fun `a full stop question mark or exclamation mark ends the sentence`() {
        assertTrue(sentenceCapitalDecision("Hello. ") == true)
        assertTrue(sentenceCapitalDecision("Really? ") == true)
        assertTrue(sentenceCapitalDecision("Stop! ") == true)
        assertTrue(sentenceCapitalDecision("What?! ") == true)
        assertTrue(sentenceCapitalDecision("Hello.") == true)
        assertTrue(sentenceCapitalDecision("Hello.   ") == true)
    }

    @Test
    fun `a new line starts a sentence even indented`() {
        assertTrue(sentenceCapitalDecision("Hello\n") == true)
        assertTrue(sentenceCapitalDecision("Hello\n  ") == true)
        assertTrue(sentenceCapitalDecision("Hello\n\t") == true)
        assertTrue(sentenceCapitalDecision("one\n\n") == true)
    }

    @Test
    fun `an opening quote after a boundary takes the capital`() {
        assertTrue(sentenceCapitalDecision("Hello. \"") == true)
        assertTrue(sentenceCapitalDecision("Hello. '") == true)
        assertTrue(sentenceCapitalDecision("Hello. “") == true)
        assertTrue(sentenceCapitalDecision("Hello! «") == true)
        assertTrue(sentenceCapitalDecision("\"") == true)
        assertTrue(sentenceCapitalDecision("first\n\"") == true)
        assertTrue(sentenceCapitalDecision("first\n  “") == true)
    }

    @Test
    fun `an opening bracket after a boundary takes the capital`() {
        assertTrue(sentenceCapitalDecision("Hello. (") == true)
        assertTrue(sentenceCapitalDecision("Hello. [") == true)
        assertTrue(sentenceCapitalDecision("Hello? {") == true)
        assertTrue(sentenceCapitalDecision("(") == true)
        assertTrue(sentenceCapitalDecision("Hello. (\"") == true)
        assertTrue(sentenceCapitalDecision("Hello. \"(") == true)
    }

    @Test
    fun `quoted speech after a comma or colon takes the capital`() {
        assertTrue(sentenceCapitalDecision("he said, \"") == true)
        assertTrue(sentenceCapitalDecision("he said: “") == true)
        assertEquals(false, sentenceCapitalDecision("items: ("))
    }

    @Test
    fun `an opener mid sentence takes no capital`() {
        assertEquals(false, sentenceCapitalDecision("the word \""))
        assertEquals(false, sentenceCapitalDecision("the word ("))
        assertEquals(false, sentenceCapitalDecision("a ["))
    }

    @Test
    fun `a quotation that is the whole sentence still ends it`() {
        assertTrue(sentenceCapitalDecision("\"Stop!\" ") == true)
        assertTrue(sentenceCapitalDecision("He left. \"Stop!\" ") == true)
        assertTrue(sentenceCapitalDecision("(Really?) ") == true)
        assertTrue(sentenceCapitalDecision("\"Stop!\" \"") == true)
    }

    @Test
    fun `a mark inside a mid sentence quotation ends only the quotation`() {
        assertEquals(false, sentenceCapitalDecision("An \"exclamation!\" "))
        assertEquals(false, sentenceCapitalDecision("He said, “Stop!” "))
        assertEquals(false, sentenceCapitalDecision("It worked (mostly.) "))
        assertEquals(false, sentenceCapitalDecision("An \"exclamation!\" \""))
    }

    @Test
    fun `an ellipsis trails off and arms nothing`() {
        assertEquals(false, sentenceCapitalDecision("wait... "))
        assertEquals(false, sentenceCapitalDecision("wait… "))
        assertEquals(false, sentenceCapitalDecision("wait.... "))
        assertEquals(false, sentenceCapitalDecision("wait...\" "))
        assertEquals(false, sentenceCapitalDecision("wait…” "))
        assertEquals(false, sentenceCapitalDecision("wait... \""))
    }

    @Test
    fun `abbreviations do not end the sentence`() {
        assertEquals(false, sentenceCapitalDecision("Dr. "))
        assertEquals(false, sentenceCapitalDecision("Mr. "))
        assertEquals(false, sentenceCapitalDecision("Mrs. "))
        assertEquals(false, sentenceCapitalDecision("Prof. "))
        assertEquals(false, sentenceCapitalDecision("St. "))
        assertEquals(false, sentenceCapitalDecision("etc. "))
        assertEquals(false, sentenceCapitalDecision("vs. "))
        assertEquals(false, sentenceCapitalDecision("Fig. "))
        assertEquals(false, sentenceCapitalDecision("Dec. "))
        assertEquals(false, sentenceCapitalDecision("see Dr. \""))
    }

    @Test
    fun `dotted abbreviations and initials do not end the sentence`() {
        assertEquals(false, sentenceCapitalDecision("e.g. "))
        assertEquals(false, sentenceCapitalDecision("i.e. "))
        assertEquals(false, sentenceCapitalDecision("U.S. "))
        assertEquals(false, sentenceCapitalDecision("U.S.A. "))
        assertEquals(false, sentenceCapitalDecision("Ph.D. "))
        assertEquals(false, sentenceCapitalDecision("a.m. "))
        assertEquals(false, sentenceCapitalDecision("J. "))
        assertEquals(false, sentenceCapitalDecision("J. R. R. "))
    }

    @Test
    fun `decimals and versions do not end the sentence`() {
        assertNull(sentenceCapitalDecision("3.14 "))
        assertNull(sentenceCapitalDecision("version 0.6.9.19 "))
        assertEquals(false, sentenceCapitalDecision("count 3. "))
        assertEquals(false, sentenceCapitalDecision("count 12. "))
        assertEquals(false, sentenceCapitalDecision("3.14. "))
        assertEquals(false, sentenceCapitalDecision("v1.2. "))
    }

    @Test
    fun `a year or a long number can end the sentence`() {
        assertTrue(sentenceCapitalDecision("In 2024. ") == true)
        assertTrue(sentenceCapitalDecision("page 123. ") == true)
    }

    @Test
    fun `a list marker at the head of its line opens an item`() {
        assertTrue(sentenceCapitalDecision("- ") == true)
        assertTrue(sentenceCapitalDecision("one\n- ") == true)
        assertTrue(sentenceCapitalDecision("one\n  * ") == true)
        assertTrue(sentenceCapitalDecision("1. ") == true)
        assertTrue(sentenceCapitalDecision("one\n2. ") == true)
        assertTrue(sentenceCapitalDecision("one\n3) ") == true)
    }

    @Test
    fun `a dash or number mid sentence says nothing or withholds`() {
        assertNull(sentenceCapitalDecision("well - "))
        assertNull(sentenceCapitalDecision("well-"))
        assertEquals(false, sentenceCapitalDecision("count 3. "))
    }

    @Test
    fun `mid word and clause marks are left to the field`() {
        assertNull(sentenceCapitalDecision(""))
        assertNull(sentenceCapitalDecision("   "))
        assertNull(sentenceCapitalDecision("hello "))
        assertNull(sentenceCapitalDecision("hello, "))
        assertNull(sentenceCapitalDecision("hello: "))
        assertNull(sentenceCapitalDecision("don't"))
        assertNull(sentenceCapitalDecision("the dogs' "))
        assertNull(sentenceCapitalDecision("\"quoted\" "))
    }

    @Test
    fun `a dotted word with a long part ends its sentence`() {
        assertTrue(sentenceCapitalDecision("example.com. ") == true)
        assertTrue(sentenceCapitalDecision("Hello world. ") == true)
    }
}

package com.wasimaster.wmkeyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartDashTest {

    private fun dash(before: String) = smartDashEdit(before, "-")

    @Test
    fun `a second hyphen after a word becomes the long dash`() {
        assertEquals(SmartDashEdit(delete = 1, text = "\u2014", restore = "--"), dash("well-"))
        assertEquals("\u2014", dash("hello world-")?.text)
        assertEquals("\u2014", dash("word)-")?.text)
        assertEquals("\u2014", dash("don't-")?.text)
    }

    @Test
    fun `only a hyphen key completes the pair`() {
        assertNull(smartDashEdit("well-", "a"))
        assertNull(smartDashEdit("well-", ""))
        assertNull(smartDashEdit("well", "-"))
        assertNull(smartDashEdit("", "-"))
        assertNull(smartDashEdit("-", "-"))
    }

    @Test
    fun `a spaced hyphen and a list marker stay as typed`() {
        assertNull(dash("word -"))
        assertNull(dash(" -"))
        assertNull(dash("\n-"))
    }

    @Test
    fun `a third hyphen and an existing dash stay as typed`() {
        assertNull(dash("well--"))
        assertNull(dash("well\u2014-"))
        assertNull(dash("well\u2013-"))
    }

    @Test
    fun `numbers keep their minus and their range`() {
        assertNull(dash("10-"))
        assertNull(dash("pages 10-12-"))
        assertNull(dash("5 -"))
        assertNull(dash("version2-"))
    }

    @Test
    fun `addresses paths and code keep their hyphens`() {
        assertNull(dash("https://example-"))
        assertNull(dash("www.example-"))
        assertNull(dash("mail@example-"))
        assertNull(dash("my_file-"))
        assertNull(dash("a/b-"))
        assertNull(dash("x=-"))
        assertNull(dash("key:value-"))
    }
}

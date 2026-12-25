package com.wasimaster.wmkeyboard.core.prediction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regular plurals generated for the strip, off a listed singular. */
class PluralReadingTest {

    @Test
    fun `the plural is spelled as English spells it`() {
        assertEquals("shortcuts", Inflections.pluralOf("shortcut"))
        assertEquals("transformations", Inflections.pluralOf("transformation"))
        assertEquals("cities", Inflections.pluralOf("city"))
        assertEquals("days", Inflections.pluralOf("day"))
        assertEquals("boxes", Inflections.pluralOf("box"))
        assertEquals("watches", Inflections.pluralOf("watch"))
        assertEquals("classes", Inflections.pluralOf("class"))
        assertEquals("heroes", Inflections.pluralOf("hero"))
        assertEquals("houses", Inflections.pluralOf("house"))
        assertEquals("dogs", Inflections.pluralOf("dog"))
    }

    @Test
    fun `no plural is generated for a stem that has none`() {
        for (stem in listOf("the", "and", "this", "very", "child", "person", "series", "news", "physics")) {
            assertNull(stem, Inflections.pluralOf(stem))
        }
        // Round trip: a generated plural reads back as a regular plural.
        for (stem in listOf("shortcut", "city", "hero", "house", "watch", "class")) {
            val plural = Inflections.pluralOf(stem)!!
            assertTrue(plural, Inflections.isRegularPlural(plural) { it == stem })
        }
    }

    @Test
    fun `a typo of a plural reads as the plural, ahead of the singular`() {
        val reading = Inflections.pluralReading("shorycuts", "shortcut")!!
        assertEquals("shortcuts", reading.plural)
        assertEquals(1, reading.edits)
        // The singular reading spends two edits and the surcharge on them;
        // the plural hands both back, so it leads by well over a nat.
        assertTrue(reading.boost > 1.0)
    }

    @Test
    fun `a plural typed in full and a plain ending spelled wrong both read`() {
        assertEquals("shortcuts", Inflections.pluralReading("shortcuts", "shortcut")!!.plural)
        assertEquals("cities", Inflections.pluralReading("citys", "city")!!.plural)
        assertEquals("boxes", Inflections.pluralReading("boxs", "box")!!.plural)
        assertEquals("watches", Inflections.pluralReading("watchs", "watch")!!.plural)
        assertEquals("houses", Inflections.pluralReading("houss", "house")!!.plural)
        assertEquals("shortcuts", Inflections.pluralReading("shortcutz", "shortcut")!!.plural)
    }

    @Test
    fun `no plural without the typed letters pointing at it`() {
        // The singular in full, and on its way there: completions, not plurals.
        assertNull(Inflections.pluralReading("shortcut", "shortcut"))
        assertNull(Inflections.pluralReading("shortcu", "shortcut"))
        // An s that is the word's own.
        assertNull(Inflections.pluralReading("thiss", "this"))
        assertNull(Inflections.pluralReading("adress", "address"))
        // Irregular and short stems generate nothing.
        assertNull(Inflections.pluralReading("childs", "child"))
        assertNull(Inflections.pluralReading("thes", "the"))
    }

    @Test
    fun `an s-final word invents no second plural without a witness`() {
        // `runss` is one edit from `runs` and from an invented
        // `runses` alike; the word itself is the safe fix. A plural a
        // list witnesses (`classes`) still reads.
        assertNull(Inflections.pluralReading("runss", "runs"))
        assertNull(Inflections.pluralReading("alwayss", "always"))
        assertNull(Inflections.pluralReading("classs", "class"))
        assertEquals(
            "classes",
            Inflections.pluralReading("classs", "class") { it == "classes" }!!.plural,
        )
    }
}

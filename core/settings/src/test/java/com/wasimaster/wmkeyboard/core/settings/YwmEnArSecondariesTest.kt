package com.wasimaster.wmkeyboard.core.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * English typing must not offer Arabic words and Arabic typing must not
 * offer English ones (YWM Keyboard, 2026-12-24): the one-time migration
 * clears only that cross pair from the stored "Also suggest from" picks.
 */
class YwmEnArSecondariesTest {

    @Test
    fun `arabic comes out of english and english out of arabic`() {
        assertEquals(
            emptyMap<String, List<String>>(),
            ywmSecondariesKept(mapOf("en" to listOf("ar"), "ar" to listOf("en"))),
        )
    }

    @Test
    fun `other picks are left exactly as stored`() {
        assertEquals(
            mapOf("en" to listOf("bn"), "ar" to listOf("fa"), "bn" to listOf("en")),
            ywmSecondariesKept(
                mapOf(
                    "en" to listOf("ar", "bn"),
                    "ar" to listOf("en", "fa"),
                    "bn" to listOf("en"),
                ),
            ),
        )
    }

    @Test
    fun `region variants of the cross pair are cleared both ways`() {
        assertEquals(
            emptyMap<String, List<String>>(),
            ywmSecondariesKept(
                mapOf(
                    "en_gb" to listOf("ar_eg"),
                    "en" to listOf("ar-eg"),
                    "ar" to listOf("en_gb"),
                    "ar_eg" to listOf("en"),
                ),
            ),
        )
    }

    @Test
    fun `romanized arabic loses only its english link`() {
        // Arabizi is Arabic in Latin letters, so its English pair is
        // the same cross link: auto-pairing wired it before 0.6.9.18
        // stopped creating it, and the stored copy kept Arabic words
        // on the English strip. Its other links, and English keeping
        // Banglish, are untouched.
        assertEquals(
            mapOf("ar_rom" to listOf("bn"), "en" to listOf("bn_rom")),
            ywmSecondariesKept(
                mapOf(
                    "ar_rom" to listOf("en", "bn"),
                    "en" to listOf("ar_rom", "bn_rom"),
                ),
            ),
        )
        assertEquals(
            emptyMap<String, List<String>>(),
            ywmSecondariesKept(mapOf("ar_rom" to listOf("en_gb"), "en" to listOf("ar_rom"))),
        )
    }

    @Test
    fun `a map without the cross pair is unchanged`() {
        val stored = mapOf("bn" to listOf("en"))
        assertEquals(stored, ywmSecondariesKept(stored))
        assertEquals(
            emptyMap<String, List<String>>(),
            ywmSecondariesKept(emptyMap()),
        )
    }
}

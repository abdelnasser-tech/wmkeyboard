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
    fun `romanized arabic keeps its links`() {
        // Arabizi is typed in Latin letters; it is not the Arabic script
        // reading English typing, and its English link is a real pairing.
        val stored = mapOf("ar_rom" to listOf("en"), "en" to listOf("ar_rom"))
        assertEquals(stored, ywmSecondariesKept(stored))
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

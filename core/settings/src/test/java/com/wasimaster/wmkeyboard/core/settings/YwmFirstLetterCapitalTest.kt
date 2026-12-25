package com.wasimaster.wmkeyboard.core.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one-time first-letter migration: a Yandex-setup install gets
 * sentence capitals in fields that ask for none, every other install
 * keeps its switches, and the migration never runs twice, so turning
 * the switches off afterwards sticks.
 */
class YwmFirstLetterCapitalTest {

    @Test
    fun `a yandex install turns first letter capitals on`() {
        assertTrue(ywmFirstLetterCapitalTurnsOn(false, listOf("builtin_yandex")))
        assertTrue(ywmFirstLetterCapitalTurnsOn(false, listOf(null, "builtin_yandex_light")))
    }

    @Test
    fun `another theme keeps its switches`() {
        assertFalse(ywmFirstLetterCapitalTurnsOn(false, listOf("builtin_dark", null)))
        assertFalse(ywmFirstLetterCapitalTurnsOn(false, emptyList()))
    }

    @Test
    fun `the migration never runs twice`() {
        assertFalse(ywmFirstLetterCapitalTurnsOn(true, listOf("builtin_yandex")))
    }
}

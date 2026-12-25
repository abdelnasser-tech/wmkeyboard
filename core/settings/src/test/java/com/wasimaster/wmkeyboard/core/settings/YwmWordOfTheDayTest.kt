package com.wasimaster.wmkeyboard.core.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * No word of the day on the Yandex setup (YWM Keyboard, 2026-12-25):
 * the preset turns the card and the chip off when a Yandex theme is
 * applied, and the one-time migration does the same for an install
 * that was already on the Yandex setup, since a preset only runs on
 * a theme change and the card defaults on.
 */
class YwmWordOfTheDayTest {

    @Test
    fun `an existing yandex install turns both off`() {
        assertTrue(
            ywmWordOfTheDayTurnsOff(
                alreadyMigrated = false,
                storedThemeIds = listOf("builtin_yandex", null, null, null, null),
            ),
        )
        assertTrue(
            ywmWordOfTheDayTurnsOff(
                alreadyMigrated = false,
                storedThemeIds = listOf("builtin_yandex_light", null, null, null, null),
            ),
        )
    }

    @Test
    fun `yandex in an auto slot is still the yandex setup`() {
        // Applying the Yandex theme writes whichever slot is due, so it
        // may sit in the auto light/dark pair or a shuffle pick while
        // the manual selection holds something else.
        for (slot in 1..4) {
            val stored = MutableList<String?>(5) { "builtin_pitch" }
            stored[slot] = "builtin_yandex"
            assertTrue(ywmWordOfTheDayTurnsOff(alreadyMigrated = false, storedThemeIds = stored))
        }
    }

    @Test
    fun `an install on another theme keeps its word of the day`() {
        assertFalse(
            ywmWordOfTheDayTurnsOff(
                alreadyMigrated = false,
                storedThemeIds = listOf("builtin_pitch", null, null, null, null),
            ),
        )
        assertFalse(
            ywmWordOfTheDayTurnsOff(
                alreadyMigrated = false,
                storedThemeIds = listOf(null, null, null, null, null),
            ),
        )
        assertFalse(
            ywmWordOfTheDayTurnsOff(alreadyMigrated = false, storedThemeIds = emptyList()),
        )
    }

    @Test
    fun `it runs once, so turning it back on sticks`() {
        assertFalse(
            ywmWordOfTheDayTurnsOff(
                alreadyMigrated = true,
                storedThemeIds = listOf("builtin_yandex", null, null, null, null),
            ),
        )
    }
}

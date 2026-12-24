package com.wasimaster.wmkeyboard.core.settings

import com.wasimaster.wmkeyboard.core.theme.KeyPressMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The picked animations themselves: what YWM starts with, and what power saving takes away. */
class AnimationSettingsTest {

    /** YWM Keyboard: the Samsung suggestion motion is the one default pick. */
    @Test
    fun `the Samsung motion is the default, and nothing else is picked`() {
        val animations = AnimationSettings()
        assertEquals(SuggestionMotion.SAMSUNG, animations.suggestions)
        assertEquals(BoardMotion.OFF, animations.opening)
        assertEquals(BoardMotion.OFF, animations.layers)
        assertEquals(KeyPopupMotion.OFF, animations.keyPopup)
        assertNull(animations.keyPress)
    }

    /** Power saving stills the Yandex and Samsung motions like every other pick. */
    @Test
    fun `stilling turns the Yandex and Samsung motions off`() {
        for (style in listOf(SuggestionMotion.YANDEX, SuggestionMotion.SAMSUNG)) {
            assertEquals("$style", SuggestionMotion.OFF, AnimationSettings(suggestions = style).stilled().suggestions)
        }
    }

    /** Stilling takes the picks and nothing else: panels and speeds are as they were. */
    @Test
    fun `stilling leaves the panels and the speeds alone`() {
        val picked = AnimationSettings(
            suggestions = SuggestionMotion.SAMSUNG,
            opening = BoardMotion.SPRING,
            keyPress = KeyPressMotion.POP,
            keyPopup = KeyPopupMotion.ZOOM,
            layers = BoardMotion.WAVE,
            panels = PanelMotionStyle.FLIP,
            suggestionsSpeed = 1.5f,
        )
        assertEquals(
            picked.copy(
                suggestions = SuggestionMotion.OFF,
                opening = BoardMotion.OFF,
                keyPress = null,
                keyPopup = KeyPopupMotion.OFF,
                layers = BoardMotion.OFF,
            ),
            picked.stilled(),
        )
    }
}

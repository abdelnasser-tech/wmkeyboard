package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.settings.AutoTextSettings
import com.wasimaster.wmkeyboard.core.settings.HapticSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The first letter of a message in a field that asks for no capitals.
 * The harness field is plain TYPE_CLASS_TEXT with no caps flag, the way
 * the settings app's try field and many chat boxes report themselves.
 * With capitals in every field on, an empty field arms the one-shot
 * shift and the first letter lands capital; with it off, the field's
 * silence is respected and the letter lands as typed.
 */
@RunWith(RobolectricTestRunner::class)
class FirstLetterCapitalTest {

    private fun keyboard(anyField: Boolean): Pair<GlideKeyboard, RecordingEditor> {
        val (service, editor, _) = glideKeyboard(
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    haptics = HapticSettings(enabled = false),
                    autoText = AutoTextSettings(
                        capitalize = true,
                        capitalizeAnyField = anyField,
                    ),
                ),
                shiftState = ShiftState.OFF,
            ),
        )
        return service to editor
    }

    @Test
    fun `an empty field with no caps flag still starts capital`() {
        val (service, editor) = keyboard(anyField = true)

        service.onUpdateSelection(0, 0, 0, 0, -1, -1)
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)

        service.onKey(Key(label = "h"))
        assertEquals("H", editor.text.toString())
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
    }

    @Test
    fun `with the any field switch off the field silence stands`() {
        val (service, editor) = keyboard(anyField = false)

        service.onUpdateSelection(0, 0, 0, 0, -1, -1)
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)

        service.onKey(Key(label = "h"))
        assertEquals("h", editor.text.toString())
    }
}

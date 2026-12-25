package com.wasimaster.wmkeyboard.ime

import android.text.InputType
import android.text.TextUtils
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.settings.HapticSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.settings.TextEditingSettings
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowSystemClock

/**
 * Shift the user owns: a manual shift and caps lock are respected, an
 * unshift at a sentence start is not re-armed mid-word, and backspacing
 * back to the sentence start re-arms the capital. The field answers caps
 * mode from its own text, as a real editor does, and every key that
 * changes the text is followed by the caret echo a real editor sends.
 */
@RunWith(RobolectricTestRunner::class)
class ShiftOverrideTest {

    private val shift = Key("⇧", action = KeyAction.Shift)
    private val capsLock = Key("⇪", action = KeyAction.CapsLock)
    private val delete = Key("⌫", action = KeyAction.Delete)

    private val sentenceField = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    }

    private val allCapsField = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
    }

    /** A field that answers caps mode from its own text, as a real editor does. */
    private class CapsEditor : RecordingEditor() {
        override fun getCursorCapsMode(reqModes: Int): Int =
            TextUtils.getCapsMode(text, text.length, reqModes)
    }

    private class ShiftKeyboard(
        private val editor: InputConnection,
        private val info: EditorInfo,
    ) : WMKeyboardService() {
        init { attachBaseContext(RuntimeEnvironment.getApplication()) }
        override fun getCurrentInputConnection(): InputConnection = editor
        override fun getCurrentInputEditorInfo(): EditorInfo = info
    }

    private fun keyboardOn(
        editor: RecordingEditor,
        info: EditorInfo = sentenceField,
    ): ShiftKeyboard {
        val service = ShiftKeyboard(editor, info)
        plantPersonalStores(service)
        val engine = SuggestionEngine(
            Trie().apply { insert("hello", 100) },
            BengaliPhoneticIndex(emptyList()),
            UserLexicon(null),
        )
        val field = WMKeyboardService::class.java.getDeclaredField("suggestionEngine")
        field.isAccessible = true
        field.set(service, engine)
        seedState(
            service,
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    haptics = HapticSettings(enabled = false),
                    // Isolate the shift toggle from selection re-case, which
                    // has its own tests.
                    textEditing = TextEditingSettings(
                        recapitalizeSelectionWithShift = false,
                    ),
                ),
                fieldNoSuggestions = false,
            ),
        )
        return service
    }

    /** The caret report a real editor sends when the field opens. */
    private fun fieldOpens(service: ShiftKeyboard) =
        service.onUpdateSelection(0, 0, 0, 0, -1, -1)

    /** One text-changing key, then the caret echo it earns. */
    private fun press(service: ShiftKeyboard, editor: RecordingEditor, key: Key) {
        val before = editor.text.length
        service.onKey(key)
        ShadowSystemClock.advanceBy(Duration.ofMillis(400))
        val at = editor.text.length
        service.onUpdateSelection(before, before, at, at, -1, -1)
    }

    private fun type(service: ShiftKeyboard, editor: RecordingEditor, text: String) {
        for (ch in text) {
            press(
                service,
                editor,
                if (ch == ' ') Key(label = " ", action = KeyAction.Space)
                else Key(label = ch.toString(), action = KeyAction.Text),
            )
        }
    }

    @Test
    fun `empty field arms auto shift and unshift is not re-armed by echo or mid-word`() {
        val editor = CapsEditor()
        val service = keyboardOn(editor)
        fieldOpens(service)
        // The screenshot state: shift lit in an empty field because the
        // sentence capital is armed, and it is the field's, not the user's.
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        assertFalse(service.uiState.value.shiftPressedByUser)

        service.onKey(shift)
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
        // A caret echo at the same sentence start must not undo the press.
        fieldOpens(service)
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)

        type(service, editor, "hello")
        assertEquals("hello", editor.text.toString())
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)

        // The override was for that sentence only. The next one capitalizes.
        type(service, editor, ". hello")
        assertEquals("hello. Hello", editor.text.toString())
    }

    @Test
    fun `backspace to the sentence start re-arms after an unshift override`() {
        val editor = CapsEditor()
        val service = keyboardOn(editor)
        fieldOpens(service)
        service.onKey(shift)
        type(service, editor, "hi")
        assertEquals("hi", editor.text.toString())

        // Part-way back is still mid-word: no capital is armed there.
        press(service, editor, delete)
        assertEquals("h", editor.text.toString())
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)

        // All the way back to the sentence start, the capital re-arms.
        press(service, editor, delete)
        assertEquals("", editor.text.toString())
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        assertFalse(service.uiState.value.shiftPressedByUser)

        type(service, editor, "hi")
        assertEquals("Hi", editor.text.toString())
    }

    @Test
    fun `manual shift survives a backspace and its caret echo`() {
        val editor = CapsEditor()
        val service = keyboardOn(editor)
        fieldOpens(service)
        type(service, editor, "hi")
        assertEquals("Hi", editor.text.toString())

        service.onKey(shift)
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        assertTrue(service.uiState.value.shiftPressedByUser)

        press(service, editor, delete)
        assertEquals("H", editor.text.toString())
        assertEquals(
            "the backspace echo took the user's shift down",
            ShiftState.ON,
            service.uiState.value.shiftState,
        )

        type(service, editor, "i")
        assertEquals("HI", editor.text.toString())
    }

    @Test
    fun `caps lock survives typing punctuation and backspace`() {
        val editor = CapsEditor()
        val service = keyboardOn(editor)
        fieldOpens(service)
        // From the auto-armed state the first tap unshifts and the second,
        // inside the double-tap window, locks.
        service.onKey(shift)
        service.onKey(shift)
        assertEquals(ShiftState.CAPS_LOCK, service.uiState.value.shiftState)
        assertTrue(service.uiState.value.shiftPressedByUser)

        type(service, editor, "hi. hi")
        assertEquals("HI. HI", editor.text.toString())
        assertEquals(ShiftState.CAPS_LOCK, service.uiState.value.shiftState)

        press(service, editor, delete)
        press(service, editor, delete)
        assertEquals("HI. ", editor.text.toString())
        assertEquals(ShiftState.CAPS_LOCK, service.uiState.value.shiftState)

        type(service, editor, "hi")
        assertEquals("HI. HI", editor.text.toString())
    }

    @Test
    fun `dedicated caps lock key unlocks at the start without auto shift returning`() {
        val editor = CapsEditor()
        val service = keyboardOn(editor)
        fieldOpens(service)
        service.onKey(capsLock)
        assertEquals(ShiftState.CAPS_LOCK, service.uiState.value.shiftState)

        type(service, editor, "hi")
        assertEquals("HI", editor.text.toString())
        press(service, editor, delete)
        press(service, editor, delete)
        // Back at the start the lock is still the lock, not a one-shot.
        assertEquals("", editor.text.toString())
        assertEquals(ShiftState.CAPS_LOCK, service.uiState.value.shiftState)

        service.onKey(capsLock)
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
        fieldOpens(service)
        assertEquals(
            "unlocking at the start was overridden by auto-capitalize",
            ShiftState.OFF,
            service.uiState.value.shiftState,
        )

        type(service, editor, "hi")
        assertEquals("hi", editor.text.toString())
    }

    @Test
    fun `unshift in an all caps field is not re-locked by the next echo`() {
        val editor = CapsEditor()
        val service = keyboardOn(editor, allCapsField)
        fieldOpens(service)
        assertEquals(ShiftState.CAPS_LOCK, service.uiState.value.shiftState)
        assertFalse(service.uiState.value.shiftPressedByUser)

        service.onKey(shift)
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
        fieldOpens(service)
        assertEquals(
            "the field re-locked itself over the user's press",
            ShiftState.OFF,
            service.uiState.value.shiftState,
        )

        type(service, editor, "hi")
        assertEquals("hi", editor.text.toString())
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)

        // Scoped to that word: the field's all-caps rule returns after it.
        type(service, editor, " hi")
        assertEquals("hi HI", editor.text.toString())
    }
}

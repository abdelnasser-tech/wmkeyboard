package com.wasimaster.wmkeyboard.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.prediction.CorrectionMemory
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
import com.wasimaster.wmkeyboard.core.settings.AutoTextSettings
import com.wasimaster.wmkeyboard.core.settings.AutocorrectSettings
import com.wasimaster.wmkeyboard.core.settings.HapticSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.snippets.Snippet
import com.wasimaster.wmkeyboard.core.snippets.SnippetStore
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * The first letter of a new message takes a capital after a send.
 *
 * The field here declares no sentence capitals at all, which is the shape
 * that lost the capital: arming used to wait for the app to empty its box
 * and report the caret at 0, and then asked the field's caps flags, which
 * answered lower case. A send is a sentence start by itself, whoever
 * pressed it, so the capital is armed in the send press and held through
 * the empty-box echo until the first letter spends it.
 *
 * Everything around it keeps its rule: the sent word still goes out
 * exactly as typed, a valid word still stands on space, a typo still
 * corrects on space and keeps the capital the sentence gave it, and a
 * clipboard shortcut still previews and expands.
 */
@RunWith(RobolectricTestRunner::class)
class NextMessageCapitalTest {

    /** A chat box whose field asks for no capitals: Enter is Send. */
    private class ChatKeyboard(private val editor: InputConnection) : WMKeyboardService() {
        init { attachBaseContext(RuntimeEnvironment.getApplication()) }
        private val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        override fun getCurrentInputConnection(): InputConnection = editor
        override fun getCurrentInputEditorInfo(): EditorInfo = info
    }

    private fun field(name: String) =
        WMKeyboardService::class.java.getDeclaredField(name).also { it.isAccessible = true }

    private fun keyboardOn(editor: RecordingEditor, capitalize: Boolean = true): WMKeyboardService {
        val service = ChatKeyboard(editor)
        plantPersonalStores(service)
        val engine = SuggestionEngine(
            Trie().apply {
                for (word in listOf("what", "transformation", "the")) insert(word, 5000)
            },
            BengaliPhoneticIndex(emptyList()),
            UserLexicon(null),
        )
        field("suggestionEngine").set(service, engine)
        engine.correctionMemory.setPair("wjat", "what", CorrectionMemory.APPLY_AT)
        seedState(
            service,
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    haptics = HapticSettings(enabled = false),
                    autoText = AutoTextSettings(capitalize = capitalize),
                    correction = AutocorrectSettings(enabled = true, onEnter = true),
                ),
                fieldNoSuggestions = false,
            ),
        )
        return service
    }

    /** Types [keys], then tells the service the word stands alone in the field. */
    private fun type(service: WMKeyboardService, keys: String) {
        for (key in keys) service.onKey(Key(label = key.toString()))
        val word = field("composing").get(service)
        field("addressFreeWord").set(service, word)
        field("cleanStartWord").set(service, word)
    }

    private fun space(service: WMKeyboardService) =
        service.onKey(Key(label = "space", action = KeyAction.Space))

    private fun enter(service: WMKeyboardService) =
        service.onKey(Key(label = "\n", action = KeyAction.Enter))

    /** The app answering a send: its box is empty and the caret is at 0. */
    private fun appEmptiesBox(service: WMKeyboardService, editor: RecordingEditor, from: Int) {
        editor.text.setLength(0)
        service.onUpdateSelection(from, from, 0, 0, -1, -1)
        // Apps report the same empty caret again; the capital must hold.
        service.onUpdateSelection(0, 0, 0, 0, -1, -1)
    }

    @Test
    fun `send arms the next message capital and the first letter spends it`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor)

        type(service, "hello")
        enter(service)

        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), editor.editorActions)
        assertEquals("hello", editor.text.toString())
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        assertFalse(service.uiState.value.shiftPressedByUser)

        appEmptiesBox(service, editor, from = 5)
        assertEquals(ShiftState.ON, service.uiState.value.shiftState)

        type(service, "hi")
        assertEquals("Hi", editor.text.toString())
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
    }

    @Test
    fun `the app emptying its box after its own send button arms the capital`() {
        val editor = RecordingEditor(initial = "hello")
        val service = keyboardOn(editor)

        service.onUpdateSelection(4, 4, 5, 5, -1, -1)
        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
        appEmptiesBox(service, editor, from = 5)

        assertEquals(ShiftState.ON, service.uiState.value.shiftState)
        type(service, "hi")
        assertEquals("Hi", editor.text.toString())
    }

    @Test
    fun `automatic capitals off keeps the next message in lower case`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, capitalize = false)

        type(service, "hello")
        enter(service)
        appEmptiesBox(service, editor, from = 5)

        assertEquals(ShiftState.OFF, service.uiState.value.shiftState)
        type(service, "hi")
        assertEquals("hi", editor.text.toString())
    }

    @Test
    fun `send stays verbatim and the next sentence typo keeps its capital`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor)

        // The taught fix is ready, and Send still sends the word as typed.
        type(service, "wjat")
        enter(service)
        assertEquals("wjat", editor.text.toString())
        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), editor.editorActions)

        appEmptiesBox(service, editor, from = 4)
        type(service, "wjat")
        space(service)

        // Capitalized by the armed shift, corrected by the space, and the
        // correction keeps the sentence capital: What, not what.
        assertEquals("What ", editor.text.toString())
    }

    @Test
    fun `Transformations stands at a new message and wjat still corrects`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor)

        type(service, "hello")
        enter(service)
        appEmptiesBox(service, editor, from = 5)

        type(service, "transformations")
        space(service)
        assertEquals("Transformations ", editor.text.toString())

        type(service, "wjat")
        space(service)
        assertEquals("Transformations what ", editor.text.toString())
    }

    @Test
    fun `Uyi pill and space expansion are unaffected after a send`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor)
        val store = field("snippetStore").get(service) as SnippetStore
        store.extraSnippets = {
            listOf(Snippet(id = -1, label = "Uyi", text = "Update your info", trigger = "Uyi"))
        }
        store.invalidateTriggers()

        type(service, "hello")
        enter(service)
        appEmptiesBox(service, editor, from = 5)

        // The armed capital makes the trigger Uyi, as saved, and the pill
        // previews the clip while it composes.
        type(service, "uyi")
        assertEquals("Uyi", editor.text.toString())
        assertEquals(
            listOf("Update your info"),
            store.clipboardShortcutOffers("Uyi").map { it.text },
        )
        settle {
            service.uiState.value.snippetOffers?.chips?.any { it.text == "Update your info" } == true
        }
        assertTrue(
            "the Uyi pill did not preview: ${service.uiState.value.snippetOffers}",
            service.uiState.value.snippetOffers?.chips?.any { it.text == "Update your info" } == true,
        )

        space(service)
        assertEquals("Update your info ", editor.text.toString())
    }
}

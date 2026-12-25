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
import com.wasimaster.wmkeyboard.core.settings.AutocorrectSettings
import com.wasimaster.wmkeyboard.core.settings.KeyboardSettings
import com.wasimaster.wmkeyboard.core.transliteration.BengaliPhoneticIndex
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Enter and the editor actions commit the composing word verbatim: that
 * press sends before a correction can be read. Space still corrects, and
 * the strip the ended word owned does not survive into the next message.
 * The correction here is a taught pair, so every test starts from a fix
 * that is certainly ready and, where it matters, already shown.
 */
@RunWith(RobolectricTestRunner::class)
class SendCommitTest {

    /** The readout is the process's, as the keyboard is. */
    @After
    fun clearReadout() {
        SpacebarCorrectionReadout.shown.value = null
    }

    /** A chat box: Enter is Send. */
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

    private fun keyboardOn(editor: RecordingEditor, send: Boolean): WMKeyboardService {
        val service: WMKeyboardService = if (send) ChatKeyboard(editor) else GlideKeyboard(editor)
        plantPersonalStores(service)
        val engine = SuggestionEngine(
            Trie().apply { for (word in listOf("the", "tech", "test")) insert(word, 5000) },
            BengaliPhoneticIndex(emptyList()),
            UserLexicon(null),
        )
        engine.correctionMemory.setPair("teh", "the", CorrectionMemory.APPLY_AT)
        field("suggestionEngine").set(service, engine)
        seedState(
            service,
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    // Correction on, and on for Enter in the old setting too:
                    // verbatim is the send path's rule, not a setting's.
                    correction = AutocorrectSettings(enabled = true, onEnter = true),
                ),
                fieldNoSuggestions = false,
            ),
        )
        return service
    }

    /** Types [keys], tells the service the word stands alone, waits for its fix to show. */
    private fun typeUntilFixShown(service: WMKeyboardService, keys: String) {
        for (key in keys) service.onKey(Key(label = key.toString()))
        val word = field("composing").get(service)
        field("addressFreeWord").set(service, word)
        field("cleanStartWord").set(service, word)
        fun drawn(): String? =
            SpacebarCorrectionReadout.shown.value?.takeIf { it.context.matches(service.uiState.value) }?.text
        settle { drawn() == "the" }
        assertEquals("fixture: the fix was ready and shown", "the", drawn())
    }

    /** A strip full of the ended word's candidates, as a send finds it. */
    private fun plantStrip(service: WMKeyboardService) {
        seedState(
            service,
            service.uiState.value.copy(
                suggestions = listOf("the", "tech"),
                emojiSuggestions = listOf("😀"),
                autocorrectWord = "the",
                stripTyped = "teh",
                candidateCursor = 0,
                composingPreview = "teh",
            ),
        )
    }

    private fun assertStripClear(service: WMKeyboardService) {
        val state = service.uiState.value
        assertTrue("suggestions left: ${state.suggestions}", state.suggestions.isEmpty())
        assertTrue("emoji left: ${state.emojiSuggestions}", state.emojiSuggestions.isEmpty())
        assertTrue("octopus left: ${state.octopus}", state.octopus.isEmpty())
        assertEquals("", state.composingPreview)
        assertNull(state.autocorrectWord)
        assertNull(state.stripTyped)
        assertEquals(-1, state.candidateCursor)
        assertNull(SpacebarCorrectionReadout.shown.value)
    }

    @Test
    fun `send commits the composing word verbatim and clears the strip`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, send = true)
        typeUntilFixShown(service, "teh")
        plantStrip(service)

        service.onKey(Key(label = "\n", action = KeyAction.Enter))

        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), editor.editorActions)
        assertEquals("teh", editor.text.toString())
        assertEquals(listOf("teh"), editor.commits)
        assertStripClear(service)
    }

    @Test
    fun `the editor action key commits verbatim too`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, send = true)
        typeUntilFixShown(service, "teh")
        plantStrip(service)

        service.onKey(Key(label = "\n", action = KeyAction.EditorAction))

        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), editor.editorActions)
        assertEquals("teh", editor.text.toString())
        assertStripClear(service)
    }

    @Test
    fun `a newline commits verbatim and clears the strip`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, send = false)
        typeUntilFixShown(service, "teh")
        plantStrip(service)

        service.onKey(Key(label = "\n", action = KeyAction.Newline))

        assertEquals("teh\n", editor.text.toString())
        assertTrue(editor.editorActions.isEmpty())
        assertStripClear(service)
    }

    @Test
    fun `enter with nothing composing still clears a stale strip`() {
        val editor = RecordingEditor(initial = "done")
        val service = keyboardOn(editor, send = true)
        plantStrip(service)

        service.onKey(Key(label = "\n", action = KeyAction.Enter))

        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), editor.editorActions)
        assertEquals("done", editor.text.toString())
        assertStripClear(service)
    }

    @Test
    fun `space still corrects the same word`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, send = true)
        typeUntilFixShown(service, "teh")

        service.onKey(Key(label = "space", action = KeyAction.Space))

        assertEquals("the ", editor.text.toString())
        assertTrue(editor.editorActions.isEmpty())
    }
}

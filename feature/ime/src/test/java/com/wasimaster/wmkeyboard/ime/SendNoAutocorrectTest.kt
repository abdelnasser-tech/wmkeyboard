package com.wasimaster.wmkeyboard.ime

import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.wasimaster.wmkeyboard.core.layout.Key
import com.wasimaster.wmkeyboard.core.layout.KeyAction
import com.wasimaster.wmkeyboard.core.prediction.CorrectionMemory
import com.wasimaster.wmkeyboard.core.prediction.SuggestionEngine
import com.wasimaster.wmkeyboard.core.prediction.Trie
import com.wasimaster.wmkeyboard.core.prediction.UserLexicon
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
 * Enter that fires an editor action sends the word exactly as typed.
 *
 * A correction made by Space can be read, and taken back, before anything
 * leaves the field. A correction made by Send, Search, Done or Go cannot:
 * the app acts on the text in the same press, so the first sight of the
 * changed word is the sent message or the run query. Those actions
 * therefore commit the composing word as typed even with autocorrect on
 * and "correct on Enter" on.
 *
 * Enter that types a line break is the opposite case and keeps the old
 * behaviour: the word stays in the field, in front of the user, so it is
 * corrected the way Space corrects it, subject to the on-Enter setting.
 * Space itself is untouched, a valid word is untouched everywhere, and a
 * clipboard/snippet trigger the user typed on purpose still expands.
 *
 * Every fix here is one the engine has been taught (`wjat` to `what`,
 * `forgog` to `forgot`), the same pairs the marking tests use, so no test
 * hangs on how sure the correction gate is of a real dictionary word.
 */
@RunWith(RobolectricTestRunner::class)
class SendNoAutocorrectTest {

    /** A field declaring [imeOptions], as the app behind it reports it. */
    private class ActionKeyboard(
        private val editor: InputConnection,
        private val info: EditorInfo,
    ) : WMKeyboardService() {
        init { attachBaseContext(RuntimeEnvironment.getApplication()) }
        override fun getCurrentInputConnection(): InputConnection = editor
        override fun getCurrentInputEditorInfo(): EditorInfo = info
    }

    private fun field(name: String) =
        WMKeyboardService::class.java.getDeclaredField(name).also { it.isAccessible = true }

    private fun keyboardOn(
        editor: RecordingEditor,
        imeOptions: Int,
        inputType: Int = InputType.TYPE_CLASS_TEXT,
        onEnter: Boolean = true,
    ): WMKeyboardService {
        val info = EditorInfo().also {
            it.inputType = inputType
            it.imeOptions = imeOptions
        }
        val service = ActionKeyboard(editor, info)
        plantPersonalStores(service)
        val engine = SuggestionEngine(
            Trie().apply { for (word in listOf("what", "forgot", "the")) insert(word, 5000) },
            BengaliPhoneticIndex(emptyList()),
            UserLexicon(null),
        )
        field("suggestionEngine").set(service, engine)
        engine.correctionMemory.setPair("wjat", "what", CorrectionMemory.APPLY_AT)
        engine.correctionMemory.setPair("forgog", "forgot", CorrectionMemory.APPLY_AT)
        seedState(
            service,
            glideReadyState(
                settings = KeyboardSettings(
                    learnFromTyping = false,
                    haptics = HapticSettings(enabled = false),
                    correction = AutocorrectSettings(enabled = true, onEnter = onEnter),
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

    /** Shift held over Enter: the chord the grid builds for it. */
    private fun shiftEnter(service: WMKeyboardService) = service.onKey(
        Key(
            label = "\n",
            action = KeyAction.SendKey(
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON,
            ),
        ),
    )

    @Test
    fun `send search done and go commit the word as typed`() {
        for (action in listOf(
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_DONE,
            EditorInfo.IME_ACTION_GO,
        )) {
            val editor = RecordingEditor()
            val service = keyboardOn(editor, action)

            type(service, "wjat")
            enter(service)

            assertEquals("action $action corrected the word it sent", "wjat", editor.text.toString())
            assertEquals(listOf(action), editor.editorActions)
            assertFalse("action $action also typed a break", "\n" in editor.commits)
            assertFalse(KeyEvent.KEYCODE_ENTER in editor.keys)
        }
    }

    @Test
    fun `a second taught typo also goes out as typed on search`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, EditorInfo.IME_ACTION_SEARCH)

        type(service, "forgog")
        enter(service)

        assertEquals("forgog", editor.text.toString())
        assertEquals(listOf(EditorInfo.IME_ACTION_SEARCH), editor.editorActions)
    }

    @Test
    fun `enter as a line break still corrects the word`() {
        val editor = RecordingEditor()
        val service = keyboardOn(
            editor,
            EditorInfo.IME_ACTION_NONE,
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
        )

        type(service, "wjat")
        enter(service)

        // The break itself rides the key event in a plain multi-line field,
        // so the field holds the corrected word and the key log the Enter.
        assertEquals("what", editor.text.toString())
        assertTrue(KeyEvent.KEYCODE_ENTER in editor.keys)
        assertEquals(emptyList<Int>(), editor.editorActions)
    }

    @Test
    fun `shift enter in a send field breaks the line and corrects`() {
        val editor = RecordingEditor()
        val service = keyboardOn(editor, EditorInfo.IME_ACTION_SEND)

        type(service, "wjat")
        shiftEnter(service)

        assertEquals("what\n", editor.text.toString())
        assertEquals(emptyList<Int>(), editor.editorActions)
    }

    @Test
    fun `the on-enter setting still governs a line break`() {
        val editor = RecordingEditor()
        val service = keyboardOn(
            editor,
            EditorInfo.IME_ACTION_NONE,
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            onEnter = false,
        )

        type(service, "wjat")
        enter(service)

        assertEquals("wjat", editor.text.toString())
        assertTrue(KeyEvent.KEYCODE_ENTER in editor.keys)
        assertEquals(emptyList<Int>(), editor.editorActions)
    }

    @Test
    fun `space still corrects wjat and forgog`() {
        for ((typed, fixed) in listOf("wjat" to "what", "forgog" to "forgot")) {
            val editor = RecordingEditor()
            val service = keyboardOn(editor, EditorInfo.IME_ACTION_SEND)

            type(service, typed)
            space(service)

            assertEquals("$fixed ", editor.text.toString())
            assertEquals(emptyList<Int>(), editor.editorActions)
        }
    }

    @Test
    fun `a valid word is left alone by space and by send`() {
        val spaced = RecordingEditor()
        val spacedService = keyboardOn(spaced, EditorInfo.IME_ACTION_SEND)
        type(spacedService, "what")
        space(spacedService)
        assertEquals("what ", spaced.text.toString())

        val sent = RecordingEditor()
        val sentService = keyboardOn(sent, EditorInfo.IME_ACTION_SEND)
        type(sentService, "what")
        enter(sentService)
        assertEquals("what", sent.text.toString())
        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), sent.editorActions)
    }

    /**
     * The saved-clip trigger is typed on purpose, so it is not an
     * autocorrection and the send rule does not stand it down: Space
     * expands it as before, and Send expands it and then sends.
     */
    @Test
    fun `a clipboard trigger still expands on space and on send`() {
        fun withTrigger(editor: RecordingEditor): WMKeyboardService {
            val service = keyboardOn(editor, EditorInfo.IME_ACTION_SEND)
            val engine = field("suggestionEngine").get(service) as SuggestionEngine
            engine.correctionMemory.setPair("uyi", "the", CorrectionMemory.APPLY_AT)
            (field("snippetStore").get(service) as SnippetStore).add(
                Snippet(id = 0, label = "Clip", text = "clip text", trigger = "uyi"),
            )
            return service
        }

        val spaced = RecordingEditor()
        val spacedService = withTrigger(spaced)
        type(spacedService, "uyi")
        space(spacedService)
        assertEquals("clip text ", spaced.text.toString())

        val sent = RecordingEditor()
        val sentService = withTrigger(sent)
        type(sentService, "uyi")
        enter(sentService)
        assertEquals("clip text", sent.text.toString())
        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), sent.editorActions)
    }
}

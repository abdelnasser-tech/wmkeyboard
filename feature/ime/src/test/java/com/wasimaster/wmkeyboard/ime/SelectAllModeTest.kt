package com.wasimaster.wmkeyboard.ime

import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import com.wasimaster.wmkeyboard.core.layout.ClipboardKeyAction
import com.wasimaster.wmkeyboard.core.settings.SettingsRepository
import com.wasimaster.wmkeyboard.core.settings.TextEditAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.time.Duration

/**
 * #40: Select all, from Ctrl+A, a held A or Cmd+A as from the panel's key,
 * selects and leaves select mode alone, and the panel's own mode does not
 * follow the user into another field.
 */
@RunWith(RobolectricTestRunner::class)
class SelectAllModeTest {

    /** Keeps the editor's menu actions, which is how Select all reaches a plain field. */
    private class MenuEditor : RecordingEditor(initial = "hello there") {
        val menu = mutableListOf<Int>()
        override fun performContextMenuAction(id: Int): Boolean {
            menu += id
            return true
        }
    }

    private fun keyboard(state: KeyboardUiState = glideReadyState()): Pair<GlideKeyboard, MenuEditor> {
        val editor = MenuEditor()
        return glideKeyboard(state = state, editor = editor).first to editor
    }

    /**
     * An editor that hands over its whole text, so Select all takes the
     * direct setSelection path. [honours] false answers true and selects
     * nothing, the editor the confirm check exists for.
     */
    private class DirectEditor(private val honours: Boolean) :
        RecordingEditor(initial = "hello there") {
        val selections = mutableListOf<Pair<Int, Int>>()
        val menu = mutableListOf<Int>()

        override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText =
            ExtractedText().also {
                it.text = "hello there"
                it.startOffset = 0
                it.partialStartOffset = -1
                it.partialEndOffset = -1
                it.selectionStart = 11
                it.selectionEnd = 11
            }

        override fun setSelection(start: Int, end: Int): Boolean {
            selections += start to end
            return true
        }

        override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence =
            if (honours) "" else "e"

        override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = ""

        override fun performContextMenuAction(id: Int): Boolean {
            menu += id
            return true
        }
    }

    /** A keyboard that can be shown for a field, as [onStartInputView] needs. */
    private fun shownKeyboard(state: KeyboardUiState): GlideKeyboard {
        val service = keyboard(state).first
        plantWindowStores(service)
        WMKeyboardService::class.java.getDeclaredField("settingsRepository")
            .apply { isAccessible = true }
            .set(service, SettingsRepository(RuntimeEnvironment.getApplication()))
        return service
    }

    /** A password field: the one kind whose start asks for nothing [GlideKeyboard] is without. */
    private fun field() = EditorInfo().also {
        it.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    }

    @Test
    fun `the shortcut selects all and turns no mode on`() {
        val (service, editor) = keyboard()
        service.onClipboardKey(ClipboardKeyAction.SELECT_ALL)
        assertEquals(listOf(android.R.id.selectAll), editor.menu)
        assertFalse(service.uiState.value.selectingText)
    }

    @Test
    fun `the shortcut leaves a mode the user switched on as it is`() {
        val (panel, _) = keyboard()
        panel.onTextEdit(TextEditAction.SELECT, haptic = false)
        panel.onClipboardKey(ClipboardKeyAction.SELECT_ALL)
        assertTrue(panel.uiState.value.textEditSelecting)

        val (tool, _) = keyboard(glideReadyState().copy(selectionMode = true))
        tool.onClipboardKey(ClipboardKeyAction.SELECT_ALL)
        assertTrue(tool.uiState.value.selectionMode)
        assertFalse(tool.uiState.value.textEditSelecting)
    }

    @Test
    fun `a new field ends the panel's mode and the tool's`() {
        val service = shownKeyboard(glideReadyState().copy(textEditSelecting = true, selectionMode = true))
        service.onStartInputView(field(), false)
        assertFalse(service.uiState.value.textEditSelecting)
        assertFalse(service.uiState.value.selectingText)
    }

    @Test
    fun `the same field starting again keeps both`() {
        val service = shownKeyboard(glideReadyState().copy(textEditSelecting = true, selectionMode = true))
        service.onStartInputView(field(), true)
        assertTrue(service.uiState.value.textEditSelecting)
        assertTrue(service.uiState.value.selectionMode)
    }

    @Test
    fun `select all sets the whole field directly when the editor hands it over`() {
        val editor = DirectEditor(honours = true)
        val service = glideKeyboard(editor = editor).first
        service.onTextEdit(TextEditAction.SELECT_ALL, haptic = false)
        assertEquals(listOf(0 to 11), editor.selections)
        assertTrue(editor.menu.isEmpty())
        // The confirm check passes: nothing left outside the selection, so
        // no Ctrl+A follows.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        assertFalse(editor.keys.contains(KeyEvent.KEYCODE_A))
    }

    @Test
    fun `an editor that ignores setSelection still gets Ctrl+A`() {
        val editor = DirectEditor(honours = false)
        val service = glideKeyboard(editor = editor).first
        service.onTextEdit(TextEditAction.SELECT_ALL, haptic = false)
        assertEquals(listOf(0 to 11), editor.selections)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
        assertTrue(editor.keys.contains(KeyEvent.KEYCODE_A))
    }

    @Test
    fun `the editor row is Yandex's panel button for button`() {
        assertEquals(
            listOf(
                "CURSOR_HOME", "SELECT_ALL", "CURSOR_UP", "CURSOR_LEFT",
                "SELECT_MODE", "CURSOR_RIGHT", "CURSOR_DOWN", "COPY",
                "PASTE", "CURSOR_END",
            ),
            com.wasimaster.wmkeyboard.core.settings.DefaultSecondRowTools.map { it.name },
        )
    }

    @Test
    fun `select all wears the select-all glyph, not selection mode`() {
        // Yandex's editor row puts Select all second and Selection mode
        // fifth; each wears its own dotted-box glyph.
        assertEquals(
            "Outlined.SelectAll",
            com.wasimaster.wmkeyboard.ime.ui.IconDefaults.forTool(
                com.wasimaster.wmkeyboard.core.settings.ToolbarTool.SELECT_ALL).name,
        )
        assertEquals(
            "Outlined.FormatShapes",
            com.wasimaster.wmkeyboard.ime.ui.IconDefaults.forTool(
                com.wasimaster.wmkeyboard.core.settings.ToolbarTool.SELECT_MODE).name,
        )
    }
}

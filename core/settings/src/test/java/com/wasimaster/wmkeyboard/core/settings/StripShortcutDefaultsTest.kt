package com.wasimaster.wmkeyboard.core.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** The button beside the suggestions that nobody picked (#1671). */
class StripShortcutDefaultsTest {

    private val shipped = ToolbarBehavior().stripShortcuts

    @Test
    fun `emoji is there to begin with`() {
        assertEquals(listOf(ToolbarTool.EMOJI), unpickedStripShortcuts(shipped, emptyList()))
        assertEquals(listOf(ToolbarTool.EMOJI), unpickedStripShortcuts(shipped, listOf(ToolbarTool.CLIPBOARD)))
    }

    @Test
    fun `the removed yandex preset trio comes off the strip`() {
        assertEquals(
            listOf(ToolbarTool.EMOJI),
            ywmStripShortcutsKept(
                listOf(
                    ToolbarTool.CLIPBOARD,
                    ToolbarTool.AI_REPLY,
                    ToolbarTool.TRANSLATE,
                    ToolbarTool.EMOJI,
                ),
            ),
        )
    }

    @Test
    fun `other strip buttons are left alone`() {
        val kept = listOf(ToolbarTool.VOICE, ToolbarTool.EMOJI)
        assertEquals(kept, ywmStripShortcutsKept(kept))
        assertEquals(emptyList<ToolbarTool>(), ywmStripShortcutsKept(emptyList()))
    }

    @Test
    fun `it is not there with the emoji tool turned off`() {
        assertEquals(emptyList<ToolbarTool>(), unpickedStripShortcuts(shipped, listOf(ToolbarTool.EMOJI)))
    }
}

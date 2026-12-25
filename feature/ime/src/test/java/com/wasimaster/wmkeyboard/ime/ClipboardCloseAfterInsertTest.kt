package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.settings.ClipboardSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Close the clipboard panel after inserting a clip, as Yandex does. */
class ClipboardCloseAfterInsertTest {

    @Test fun `on by default`() {
        assertTrue(ClipboardSettings().closeAfterInsert)
    }

    @Test fun `the clipboard panel closes after an insert while the switch is on`() {
        assertTrue(clipboardPanelClosesAfterInsert(closeAfterInsert = true, panel = PanelMode.CLIPBOARD))
    }

    @Test fun `off keeps the panel up for pasting several clips`() {
        assertFalse(clipboardPanelClosesAfterInsert(closeAfterInsert = false, panel = PanelMode.CLIPBOARD))
    }

    @Test fun `no other panel, and no panel, closes`() {
        for (panel in PanelMode.entries) {
            if (panel == PanelMode.CLIPBOARD) continue
            assertFalse(
                "panel $panel must stay",
                clipboardPanelClosesAfterInsert(closeAfterInsert = true, panel = panel),
            )
        }
    }
}

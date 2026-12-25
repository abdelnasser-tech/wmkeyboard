package com.wasimaster.wmkeyboard.core.snippets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The saved-clip preview pill: which composing words raise it, and that
 * raising it never takes the space expansion away.
 */
class ClipboardShortcutOfferTest {

    private fun clip(id: Long, trigger: String, text: String = "Update your info") =
        Snippet(id = -id, label = trigger, text = text, trigger = trigger)

    private fun storeWith(vararg clips: Snippet): SnippetStore {
        val store = SnippetStore(null)
        store.extraSnippets = { clips.toList() }
        store.invalidateTriggers()
        return store
    }

    @Test
    fun `exact trigger previews in any case`() {
        val store = storeWith(clip(1, "Uyi"))
        for (typed in listOf("Uyi", "uyi", "UYI", "uYi")) {
            assertEquals(listOf("Update your info"), store.clipboardShortcutOffers(typed).map { it.text })
        }
    }

    @Test
    fun `prefix previews from two letters, not one`() {
        val store = storeWith(clip(1, "Uyi"))
        assertTrue(store.clipboardShortcutOffers("U").isEmpty())
        assertEquals(1, store.clipboardShortcutOffers("Uy").size)
        assertEquals(1, store.clipboardShortcutOffers("uy").size)
    }

    @Test
    fun `one letter exact trigger still previews`() {
        val store = storeWith(clip(1, "u"))
        assertEquals(1, store.clipboardShortcutOffers("U").size)
    }

    @Test
    fun `past the trigger or beside it previews nothing`() {
        val store = storeWith(clip(1, "Uyi"))
        assertTrue(store.clipboardShortcutOffers("Uyix").isEmpty())
        assertTrue(store.clipboardShortcutOffers("Yin").isEmpty())
        assertTrue(store.clipboardShortcutOffers("").isEmpty())
    }

    @Test
    fun `preview keeps space expansion, it is not ask-first`() {
        val store = storeWith(clip(1, "Uyi"))
        val offered = store.clipboardShortcutOffers("uyi").single()
        assertFalse(offered.confirm)
        assertFalse(store.offers(offered))
        // The commit path's own lookup still finds it for the space.
        assertEquals("Update your info", store.matchTrigger("UYI")?.text)
    }

    @Test
    fun `a real snippet with the trigger shadows the clip preview`() {
        val store = SnippetStore(null)
        store.add("Real", "real text", trigger = "uyi")
        store.extraSnippets = { listOf(clip(1, "Uyi")) }
        store.invalidateTriggers()
        assertTrue(store.clipboardShortcutOffers("uyi").isEmpty())
        assertTrue(store.clipboardShortcutOffers("uy").isEmpty())
        assertFalse(store.hasClipboardShortcuts())
    }

    @Test
    fun `exact leads, then shortest, capped at three`() {
        val store = storeWith(
            clip(1, "uyixyz", "long"),
            clip(2, "uyi", "exact"),
            clip(3, "uyia", "shorter"),
            clip(4, "uyib", "also short"),
            clip(5, "uyic", "cut off"),
        )
        assertEquals(
            listOf("exact", "shorter", "also short"),
            store.clipboardShortcutOffers("uyi").map { it.text },
        )
    }

    @Test
    fun `one shortcut saved twice previews once, first clip wins`() {
        val store = storeWith(clip(1, "uyi", "first"), clip(2, "UYI", "second"))
        assertEquals(listOf("first"), store.clipboardShortcutOffers("uy").map { it.text })
    }

    @Test
    fun `hyphen and underscore shortcuts preview by prefix`() {
        val store = storeWith(clip(1, "my-clip", "hyphen"), clip(2, "my_clip", "underscore"))
        assertEquals(
            listOf("hyphen", "underscore"),
            store.clipboardShortcutOffers("my").map { it.text },
        )
        assertEquals(listOf("underscore"), store.clipboardShortcutOffers("my_").map { it.text })
    }

    @Test
    fun `underscore and digit shortcuts ask for a field run, plain and hyphen do not`() {
        val split = storeWith(clip(1, "my_clip"), clip(2, "1uy", "digit"), clip(3, "uy1", "digit tail"))
        // The composing tail after the character that committed to the field.
        assertTrue(split.clipboardShortcutNeedsFieldRun("clip"))
        assertTrue(split.clipboardShortcutNeedsFieldRun("CL"))
        assertTrue(split.clipboardShortcutNeedsFieldRun("uy"))
        // Nothing composing at the separator keystroke itself (`my_`, `uy1`).
        assertTrue(split.clipboardShortcutNeedsFieldRun(""))
        // A prefix the buffer holds whole previews without a read.
        assertFalse(split.clipboardShortcutNeedsFieldRun("my"))
        assertFalse(split.clipboardShortcutNeedsFieldRun("hello"))
        val whole = storeWith(clip(1, "my-clip", "hyphen"), clip(2, "uyi", "plain"))
        assertFalse(whole.clipboardShortcutNeedsFieldRun("clip"))
        assertFalse(whole.clipboardShortcutNeedsFieldRun("uy"))
        assertFalse(whole.clipboardShortcutNeedsFieldRun(""))
        split.triggersPaused = true
        assertFalse(split.clipboardShortcutNeedsFieldRun("clip"))
        assertFalse(split.clipboardShortcutNeedsFieldRun(""))
    }

    @Test
    fun `the field run previews and outranks a tail that is its own shortcut`() {
        // Asked about the tail alone, the wrong clip answers; asked about
        // the run the IME recovers from the field, the right one does, by
        // prefix and exact, digit-led and digit-ended included. The
        // separator runs (`my_`, `a1`) are what the field holds while
        // nothing composes.
        val store = storeWith(clip(1, "clip", "tail clip"), clip(2, "my_clip", "whole clip"))
        assertEquals(listOf("tail clip"), store.clipboardShortcutOffers("clip").map { it.text })
        assertEquals(listOf("whole clip"), store.clipboardShortcutOffers("my_").map { it.text })
        assertEquals(listOf("whole clip"), store.clipboardShortcutOffers("my_cl").map { it.text })
        assertEquals(listOf("whole clip"), store.clipboardShortcutOffers("my_clip").map { it.text })
        val digit = storeWith(clip(1, "1uy", "digit clip"), clip(2, "a1b", "inside clip"))
        assertEquals(listOf("digit clip"), digit.clipboardShortcutOffers("1u").map { it.text })
        assertEquals(listOf("digit clip"), digit.clipboardShortcutOffers("1uy").map { it.text })
        assertEquals(listOf("inside clip"), digit.clipboardShortcutOffers("a1").map { it.text })
        assertEquals(listOf("inside clip"), digit.clipboardShortcutOffers("a1b").map { it.text })
        val ended = storeWith(clip(1, "uy1", "ended clip"))
        assertEquals(listOf("ended clip"), ended.clipboardShortcutOffers("uy1").map { it.text })
    }

    @Test
    fun `space expansion lookup is exact only, any case, first clip wins`() {
        val store = storeWith(
            clip(1, "1uy", "first"),
            clip(2, "1UY", "second"),
            clip(3, "my_clip", "underscore"),
        )
        assertEquals("first", store.clipboardShortcutExact("1uy")?.text)
        assertEquals("first", store.clipboardShortcutExact("1UY")?.text)
        assertEquals("underscore", store.clipboardShortcutExact("My_Clip")?.text)
        // A prefix previews as a pill but must not expand on the space.
        assertEquals(null, store.clipboardShortcutExact("1u"))
        assertEquals(null, store.clipboardShortcutExact("my_cl"))
        assertEquals(null, store.clipboardShortcutExact("uy"))
        assertEquals(null, store.clipboardShortcutExact(""))
        store.triggersPaused = true
        assertEquals(null, store.clipboardShortcutExact("1uy"))
    }

    @Test
    fun `paused triggers preview nothing`() {
        val store = storeWith(clip(1, "uyi"))
        store.triggersPaused = true
        assertTrue(store.clipboardShortcutOffers("uyi").isEmpty())
        assertFalse(store.hasClipboardShortcuts())
    }

    @Test
    fun `clip changed behind invalidateTriggers is re-read`() {
        var clips = listOf(clip(1, "uyi", "before"))
        val store = SnippetStore(null)
        store.extraSnippets = { clips }
        assertEquals(listOf("before"), store.clipboardShortcutOffers("uyi").map { it.text })
        clips = listOf(clip(1, "uyi", "after"))
        store.invalidateTriggers()
        assertEquals(listOf("after"), store.clipboardShortcutOffers("uyi").map { it.text })
    }
}

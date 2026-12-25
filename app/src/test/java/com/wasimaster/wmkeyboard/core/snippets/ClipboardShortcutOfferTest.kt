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

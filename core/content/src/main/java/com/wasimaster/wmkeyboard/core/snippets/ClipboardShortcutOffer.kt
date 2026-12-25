package com.wasimaster.wmkeyboard.core.snippets

/**
 * Which saved-clip shortcuts the suggestion strip previews while their
 * trigger is being typed, the way Yandex shows the clip itself as a pill
 * over the word candidates.
 *
 * A saved clip feeds the trigger index as an extra snippet with
 * `confirm = false` (see `SnippetStore.extraSnippets`), so space expands
 * it and the ask-first chip path in the IME never sees it: that path only
 * offers snippets for which `SnippetStore.offers` is true. This matcher is
 * the missing half. It decides, purely from the composing word, which clip
 * shortcuts earn a preview pill; the IME publishes them through the same
 * snippet-offer row a confirm chip uses, so a tap inserts the clip and
 * space still expands it. Nothing here changes what a space does.
 */
object ClipboardShortcutOffer {

    /**
     * Shortest composing word that previews a longer trigger. One letter
     * is every clip whose shortcut starts with it, which would put a pill
     * over the strip for ordinary first letters; two letters is a word
     * somebody is steering somewhere. An exact trigger always previews,
     * even a one-letter one, because space is about to expand it and the
     * pill is the only sign of that.
     */
    const val MIN_PREFIX_LENGTH = 2

    /** Most pills one composing word may raise; the row scrolls past this. */
    const val MAX_OFFERS = 3

    /**
     * The [candidates] whose trigger [typed] has reached: [typed] equal to
     * the trigger, or a prefix of it once it is [MIN_PREFIX_LENGTH] long.
     * Case-insensitive both ways, so `Uyi`, `uyi` and `UYI` all reach a
     * shortcut saved as any of them, matching the trigger index's own
     * lower-cased lookup.
     *
     * Exact matches lead, then the shortest trigger (the one the typed
     * letters are closest to finishing), then the order [candidates] came
     * in, which for saved clips is newest first. A trigger spelled twice
     * (two clips saved under one shortcut) previews once, with the first
     * clip, which is also the one the index would expand.
     */
    fun matching(candidates: List<Snippet>, typed: String): List<Snippet> {
        if (typed.isEmpty()) return emptyList()
        val seen = HashSet<String>()
        return candidates
            .mapNotNull { snippet ->
                val trigger = snippet.trigger?.trim()?.takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                val exact = trigger.equals(typed, ignoreCase = true)
                val prefix = !exact &&
                    typed.length >= MIN_PREFIX_LENGTH &&
                    trigger.length > typed.length &&
                    trigger.startsWith(typed, ignoreCase = true)
                if (!exact && !prefix) return@mapNotNull null
                if (!seen.add(trigger.lowercase())) return@mapNotNull null
                Triple(snippet, exact, trigger.length)
            }
            .sortedWith(
                compareByDescending<Triple<Snippet, Boolean, Int>> { it.second }
                    .thenBy { it.third },
            )
            .take(MAX_OFFERS)
            .map { it.first }
    }
}

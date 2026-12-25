package com.wasimaster.wmkeyboard.ime

/**
 * The smart dash rule (`AutoTextSettings.smartDash`): a second hyphen typed
 * straight after a word turns the pair into the long dash U+2014, the way
 * Yandex Keyboard's smart dash does. Apart from the keyboard so it can be
 * checked on text alone; the service reads the field and makes the edit,
 * this says when one belongs.
 *
 * Deliberately narrow, because two hyphens are also code, addresses and
 * sums. The hyphen already in the field must sit straight on a letter (or on
 * a closer after one), so a spaced hyphen, a list marker at a line start and
 * a third hyphen are left as typed. A digit in front of it is a range or a
 * minus, never a dash. The run back to the last space must read as a word:
 * a slash, an at sign, an underscore, a dot or a digit in it makes it an
 * address, a file name or an identifier, and those keep their hyphens.
 * Structured fields never reach here at all; the service gates on the field
 * kind before it asks.
 */

/** What the smart dash does to the field: take [delete] units out, type [text], and [restore] is what one backspace puts back. */
internal data class SmartDashEdit(val delete: Int, val text: String, val restore: String)

/** Characters the smart dash reads behind the caret; longer than any honest word. */
internal const val SMART_DASH_LOOKBACK = 64

/**
 * The edit typing [typed] with [before] behind the caret makes, or null when
 * the key types as it is. Only a hyphen key can complete the pair.
 */
internal fun smartDashEdit(before: CharSequence, typed: String): SmartDashEdit? {
    if (typed != "-") return null
    if (before.length < 2 || before[before.length - 1] != '-') return null
    val prev = before[before.length - 2]
    if (!prev.isLetter() && prev !in SMART_DASH_CLOSERS) return null
    var start = before.length - 1
    while (start > 0 && !before[start - 1].isWhitespace()) start--
    val token = before.subSequence(start, before.length - 1)
    if (token.none { it.isLetter() }) return null
    if (token.any { it.isDigit() || it in SMART_DASH_CODE_MARKS }) return null
    return SmartDashEdit(delete = 1, text = "\u2014", restore = "--")
}

/** What may stand in front of the first hyphen besides a letter: things that close a word. */
private const val SMART_DASH_CLOSERS = ")]}\"'”’»"

/** Marks that make the run before the hyphen an address, a path or code, not a word. */
private const val SMART_DASH_CODE_MARKS = "/\\@#_.=<>;|~`$%^*+:"

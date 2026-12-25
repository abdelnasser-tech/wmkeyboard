package com.wasimaster.wmkeyboard.ime

import com.wasimaster.wmkeyboard.core.prediction.WordContext

/**
 * The one exception the keyboard makes to the field's own sentence caps: a full
 * stop, question mark or exclamation mark that sits inside a quotation or a
 * bracket which opened in the middle of a sentence (#662).
 *
 * Android's caps mode (`TextUtils.getCapsMode`) looks back past closing quotes
 * and brackets to the mark in front of them, so `An "exclamation!" is` armed
 * shift for "is" as though a new sentence had begun. The mark ended the quoted
 * words, not the sentence around them. When the quotation is the whole
 * sentence, the next word does start a new one, and the caps stay:
 * `"Stop!" Then she left.`
 */

/** Closing quotes and brackets, each with the character that opens it. */
private val PAIR_OPENER_OF: Map<Char, Char> = mapOf(
    ')' to '(', ']' to '[', '}' to '{', '”' to '“', '»' to '«', '"' to '"',
)

/** The opening halves, which may stand in front of an opener ("(“…”)"). */
private val PAIR_OPENERS: Set<Char> = PAIR_OPENER_OF.values.toSet()

/**
 * The marks that end a sentence for the caps rule. Kept to the ones a cased
 * script uses, since only those reach this.
 */
private const val SENTENCE_END_MARKS = ".!?…‽"

/**
 * Whether the caret at the end of [before] follows a sentence-ending mark that
 * closed a quotation or a bracket opened mid-sentence, so the sentence goes on
 * and the next word takes no capital.
 *
 * False whenever the shape is not exactly that: no closer after the mark, an
 * opener that cannot be found on the line, or an opener at the start of the
 * text, the start of a line or straight after another sentence's end, where
 * the quotation is the sentence and the caps are right. The apostrophe is not
 * a closer here, since it is far more often a letter inside "it’s".
 */
internal fun sentenceEndInsidePair(before: CharSequence): Boolean {
    var i = before.length
    while (i > 0 && before[i - 1] != '\n' && WordContext.isSpaceLike(before[i - 1])) i--
    val closersEnd = i
    while (i > 0 && before[i - 1] in PAIR_OPENER_OF) i--
    if (i == closersEnd || i == 0) return false
    val markAt = i - 1
    if (before[markAt] !in SENTENCE_END_MARKS) return false
    // The innermost closer, the one straight after the mark.
    val opener = PAIR_OPENER_OF[before[i]] ?: return false
    var j = markAt - 1
    while (j >= 0 && before[j] != opener && before[j] != '\n') j--
    if (j < 0 || before[j] != opener) return false
    // What stands in front of the quotation, past spaces and other openers.
    var k = j
    while (k > 0 && before[k - 1] != '\n' &&
        (WordContext.isSpaceLike(before[k - 1]) || before[k - 1] in PAIR_OPENERS)
    ) {
        k--
    }
    if (k == 0) return false
    val previous = before[k - 1]
    if (previous == '\n' || previous in SENTENCE_END_MARKS) return false
    // A closer in front can still be the end of the sentence before
    // (`He left.) "Stop!" Then`), when a mark stands right before it.
    if (previous in PAIR_OPENER_OF) {
        var m = k - 1
        while (m > 0 && before[m - 1] in PAIR_OPENER_OF) m--
        if (m == 0 || before[m - 1] in SENTENCE_END_MARKS) return false
    }
    return true
}

/**
 * Every mark that already ends a sentence for the double-space full stop:
 * the Latin ones plus the script terminators the period key can type
 * (danda, Armenian, Khmer, Myanmar, Ethiopic, Tibetan, Ol Chiki, Meetei
 * Mayek, the CJK full-width ones and the Arabic-script question mark and
 * full stop).
 */
private const val DOUBLE_SPACE_STOP_MARKS = ".!?…‽।॥։។။።།᱾꯫。！？؟۔"

/**
 * The closers the double-space full stop looks past to the mark in front of
 * them: the pairs above, the single quotes (`'Go!'`, `‘Go!’`), the single
 * guillemet and the CJK and full-width brackets (#1704). An apostrophe ending
 * a word (`dogs'`) is looked past too, to a letter, so it still gets its stop.
 */
private const val DOUBLE_SPACE_CLOSERS = ")]}”»\"’'›」』）］｝〉》】"

/**
 * The clause marks that already end what was typed for the double-space full
 * stop: a stop after one makes `test,.` (#1704). Latin, Arabic-script and the
 * CJK full-width ones.
 */
private const val DOUBLE_SPACE_CLAUSE_MARKS = ",;:،؛、，；："

/**
 * Whether [before], the text in front of the first of two spaces, already
 * ends on a sentence mark, past any closing quotes or brackets after it
 * (`test.`, `“Go!”`, `(see above.)`, `'Go!'`). A double space there must not
 * add a second stop (#1559).
 */
internal fun endsWithSentenceMark(before: CharSequence): Boolean = markBeforeClosers(before) in DOUBLE_SPACE_STOP_MARKS

/**
 * Whether a double space after [before] must not add a full stop: it already
 * ends on a sentence mark ([endsWithSentenceMark]) or on a comma, semicolon or
 * colon, which a stop after would only double up (#1704). The second space is
 * spent instead, and the one space stays.
 */
internal fun doubleSpaceFindsMark(before: CharSequence): Boolean {
    val mark = markBeforeClosers(before)
    return mark in DOUBLE_SPACE_STOP_MARKS || mark in DOUBLE_SPACE_CLAUSE_MARKS
}

/** The character in front of the closers [before] ends on, or a space when there is none. */
private fun markBeforeClosers(before: CharSequence): Char {
    var i = before.length
    while (i > 0 && before[i - 1] in DOUBLE_SPACE_CLOSERS) i--
    return if (i > 0) before[i - 1] else ' '
}

/** Opening quotes: the next letter is quoted speech, so it takes a capital. */
private const val QUOTE_OPENERS = "\"'‘“«‹‚„"

/** Opening brackets: the next letter is a parenthetical, capital only at a boundary. */
private const val BRACKET_OPENERS = "([{"

/** Closers looked past to the mark in front of them, single quotes included. */
private const val CAPITAL_CLOSERS = ")]}”»\"’'›"

/**
 * Abbreviations whose full stop is not a sentence end, lower case and without
 * the stop. Titles and the like stand in front of a name, so the word after
 * them is mid-sentence however the field's caps mode reads the stop. Dotted
 * forms (`e.g.`, `U.S.`, `Ph.D.`) need no entry: [abbreviationBeforeStop]
 * reads their shape. An abbreviation that really ends a sentence (`etc.`
 * closing one) is the known trade: no capital is armed after it, and a
 * hand-pressed shift still types one.
 */
private val ABBREVIATIONS: Set<String> = setOf(
    "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st", "hon", "rev", "fr",
    "sen", "rep", "gov", "gen", "col", "maj", "capt", "lt", "sgt", "cpl",
    "vs", "etc", "viz", "cf", "ca", "approx", "dept", "est", "fig", "figs",
    "vol", "vols", "pp", "ed", "eds", "al", "inc", "ltd", "corp", "co",
    "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct",
    "nov", "dec", "mon", "tue", "tues", "wed", "thu", "thur", "thurs",
    "fri", "sat", "sun",
)

/**
 * Whether the caret at the end of [before] stands where the first letter of
 * the next word takes a sentence capital: true to arm the shift, false to
 * leave it down, null when the shape says nothing and the field's own caps
 * mode decides.
 *
 * Android's caps mode reads only the last mark, so it arms after `Dr. `,
 * `e.g. `, `count 3. ` and `wait... `, where the sentence plainly goes on, and it
 * stays down after `Hello. "`, `(`, a list marker and an indented new line,
 * where a sentence plainly starts. This reads the boundary itself. It only
 * ever arms or withholds the one-shot shift; it never touches typed text,
 * so a word already typed, and a Send press above all, stays verbatim.
 */
internal fun sentenceCapitalDecision(before: CharSequence): Boolean? {
    var i = before.length
    while (i > 0 && before[i - 1] != '\n' && before[i - 1] != '\r' &&
        WordContext.isSpaceLike(before[i - 1])
    ) {
        i--
    }
    if (i == 0) return null
    val last = before[i - 1]
    if (last == '\n' || last == '\r') return true
    if (isOpenerAt(before, i - 1)) return openerDecision(before, i)
    if (last in CAPITAL_CLOSERS) return closerDecision(before, i)
    if (last == '?' || last == '!' || last == '‽') return true
    if (last == '…') return false
    if (last == '.') return stopDecision(before, i)
    if ((last == '-' || last == '*' || last == '•' || last == '—' || last == '–') &&
        i < before.length
    ) {
        // A bullet or dialogue dash at the head of its line opens an item or
        // a speech, and its first letter takes a capital. Mid-line, the same
        // marks are punctuation inside a sentence and say nothing.
        return if (atLineHead(before, i - 1)) true else null
    }
    return null
}

/**
 * Whether the character at [at] in [before] opens a quotation or a bracket. The curly and
 * bracket openers always do. A straight quote does only where a quotation
 * can start, after a space, a boundary or a clause mark; glued to a word it
 * closes one (`he said "hello"`), and an apostrophe inside a word is a
 * letter (`don't`).
 */
private fun isOpenerAt(before: CharSequence, at: Int): Boolean {
    val c = before[at]
    if (c in BRACKET_OPENERS || c in "‘“«‹‚„") return true
    if (c != '"' && c != '\'') return false
    if (at == 0) return true
    val previous = before[at - 1]
    // A straight double quote with an unmatched opener on its line closes
    // that quotation (`An "exclamation!"`), however the mark in front of it
    // reads. An even count opens the next one (`"Stop!" "next`).
    if (c == '"') {
        var quotes = 0
        var j = at - 1
        while (j >= 0 && before[j] != '\n') {
            if (before[j] == '"') quotes++
            j--
        }
        if (quotes % 2 == 1) return false
    }
    // A single quote straight after a sentence mark closes the quotation
    // the mark ended (`'Stop!'`); apostrophes make counting it unreliable.
    if (c == '\'' && previous in SENTENCE_END_MARKS) return false
    return previous == '\n' || previous == '\r' || previous in ",;:([{‘“«‹" ||
        previous in SENTENCE_END_MARKS || WordContext.isSpaceLike(previous)
}

/**
 * The decision with the caret just after an opener, [end] being the index
 * past it: what stands in front of the whole run of openers decides. A
 * boundary, a line head or the start of the text arms the capital the field
 * misses (`Hello. "`, a quoted first word). Quoted speech after a comma or
 * colon takes one too (`he said, "`); a parenthetical there does not
 * (`items: (`). Mid-sentence, neither does (`the word "`, `word (`).
 */
private fun openerDecision(before: CharSequence, end: Int): Boolean? {
    var i = end
    var innermostQuote = false
    var first = true
    while (i > 0) {
        while (i > 0 && before[i - 1] != '\n' && before[i - 1] != '\r' &&
            WordContext.isSpaceLike(before[i - 1])
        ) {
            i--
        }
        if (i == 0 || !isOpenerAt(before, i - 1)) break
        if (first) innermostQuote = before[i - 1] in QUOTE_OPENERS
        first = false
        i--
    }
    if (i == 0) return true
    val previous = before[i - 1]
    if (previous == '\n' || previous == '\r') return true
    if (previous == ',' || previous == ':' || previous == ';') {
        return if (innermostQuote) true else false
    }
    // Past the openers the boundary is whatever it was without them: a stop
    // keeps its abbreviation and ellipsis checks, a closer its quotation
    // check, and a word in front means the sentence goes on.
    return sentenceCapitalDecision(before.subSequence(0, i)) ?: false
}

/**
 * The decision with the caret just after a closer, [end] being the index
 * past it. A mark in front of the closers ends the sentence unless it ended
 * only a quotation opened mid-sentence ([sentenceEndInsidePair]) or trails
 * off as an ellipsis. A numbered item (`1) `) at the head of its line opens
 * like a bullet. Anything else is mid-sentence and says nothing.
 */
private fun closerDecision(before: CharSequence, end: Int): Boolean? {
    var i = end
    while (i > 0 && before[i - 1] in CAPITAL_CLOSERS) i--
    if (i == 0) return null
    val mark = before[i - 1]
    if (mark == '?' || mark == '!' || mark == '‽') {
        return !sentenceEndInsidePair(before.subSequence(0, end))
    }
    if (mark == '…') return false
    if (mark == '.') {
        if (i >= 2 && before[i - 2] == '.') return false
        if (abbreviationBeforeStop(before, i - 1)) return false
        return !sentenceEndInsidePair(before.subSequence(0, end))
    }
    if (mark.isDigit() && end < before.length && atLineHead(before, digitRunStart(before, i))) {
        return true
    }
    return null
}

/**
 * The decision with the caret just after a full stop, [end] being the index
 * past it. An ellipsis trails off mid-thought and arms nothing, however many
 * stops spell it. An abbreviation's stop and a short number's stop (a
 * decimal's neighbour, a version, `3. ` mid-sentence) are not sentence ends.
 * A short number at the head of its line is a list item and opens one. Every
 * other stop ends its sentence.
 */
private fun stopDecision(before: CharSequence, end: Int): Boolean {
    val stopAt = end - 1
    if (stopAt > 0 && before[stopAt - 1] == '.') return false
    if (abbreviationBeforeStop(before, stopAt)) return false
    val tokenStart = tokenStartBefore(before, stopAt)
    val token = before.subSequence(tokenStart, stopAt).toString()
    if (token.isNotEmpty() && token.all { it.isDigit() }) {
        if (atLineHead(before, tokenStart)) return true
        // `In 2024. Next` ends a sentence; `3. ` and `12. ` mid-sentence are
        // a count or a decimal still being written, and arm nothing.
        return token.length >= 3
    }
    if (token.any { it.isDigit() } && '.' in token) return false
    return true
}

/**
 * Whether the stop at [stopAt] belongs to an abbreviation: a listed one
 * (`Dr.`), a single-letter initial (`J. Tolkien`, and `plan b.` with it), or
 * a dotted form whose parts are all short (`e.g.`, `U.S.A.`, `Ph.D.`). A
 * dotted word with a long part (`example.com.`) ends its sentence.
 */
private fun abbreviationBeforeStop(before: CharSequence, stopAt: Int): Boolean {
    val tokenStart = tokenStartBefore(before, stopAt)
    if (tokenStart == stopAt) return false
    val token = before.subSequence(tokenStart, stopAt).toString().lowercase()
    if (token in ABBREVIATIONS) return true
    if (token.length == 1 && token[0].isLetter()) return true
    if ('.' in token && token.split('.').all { it.length in 1..2 && it.all { c -> c.isLetter() } }) {
        return true
    }
    return false
}

/** The start of the letters, digits and inner stops glued to the stop at [stopAt]. */
private fun tokenStartBefore(before: CharSequence, stopAt: Int): Int {
    var i = stopAt
    while (i > 0 && (before[i - 1].isLetterOrDigit() || before[i - 1] == '.')) i--
    while (i < stopAt && before[i] == '.') i++
    return i
}

/** The start of the digit run ending at [end]. */
private fun digitRunStart(before: CharSequence, end: Int): Int {
    var i = end
    while (i > 0 && before[i - 1].isDigit()) i--
    return i
}

/** Whether only spaces stand between [at] and the head of its line. */
private fun atLineHead(before: CharSequence, at: Int): Boolean {
    var i = at
    while (i > 0 && before[i - 1] != '\n' && before[i - 1] != '\r' &&
        WordContext.isSpaceLike(before[i - 1])
    ) {
        i--
    }
    return i == 0 || before[i - 1] == '\n' || before[i - 1] == '\r'
}

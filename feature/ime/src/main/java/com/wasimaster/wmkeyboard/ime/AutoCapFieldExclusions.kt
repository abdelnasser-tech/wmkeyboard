package com.wasimaster.wmkeyboard.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo

/**
 * Field types auto-capitalization never arms in, whatever caps flags the
 * app also set.
 *
 * Yandex leaves the first letter alone in address bars, mail and password
 * boxes, search boxes, username and code boxes: the text there is an
 * identifier, not a sentence, and a capital the user did not type spoils
 * it or sends them hunting for why the login failed. Apps do not always
 * agree with themselves about this. A username box commonly arrives as
 * plain text with CAP_SENTENCES copied from the form's other fields, a
 * search box as FILTER with CAP_SENTENCES, a code box as NO_SUGGESTIONS
 * with CAP_WORDS, and the caps flags alone would arm shift in all of
 * them. So the field type wins over the caps flags, and over the
 * keyboard's own "capitalize in every field" and per-app capitals
 * choices, which are about prose fields an app forgot to mark.
 *
 * The signals, in EditorInfo terms:
 * - variations URI, EMAIL_ADDRESS, WEB_EMAIL_ADDRESS, PASSWORD,
 *   VISIBLE_PASSWORD, WEB_PASSWORD and FILTER (the search and filter
 *   variation);
 * - TYPE_TEXT_FLAG_NO_SUGGESTIONS, which is how code boxes, usernames
 *   and other identifiers ask to be left alone;
 * - IME_ACTION_SEARCH, a search box that kept a prose variation;
 * - IME_FLAG_FORCE_ASCII, the server-side username and coupon code
 *   signal;
 * - autofill hints naming a username, a new username, an email address
 *   or a password, for the login form that reports plain text.
 *
 * One deliberate exception: CAP_CHARACTERS in a box whose only signal
 * is NO_SUGGESTIONS. A coupon or licence field that asks for the whole
 * field in capitals and no suggestions is stating its format, not
 * asking for sentence capitals, so that flag stands. In every stronger
 * exclusion above it is stripped with the rest: a password box asking
 * for whole-field capitals is an app mistake, not a format.
 *
 * Pure functions of the EditorInfo values, so the table can be tested
 * without a running IME. The caller reads autofillHints behind its API
 * guard; the hint strings are the View.AUTOFILL_HINT_* values.
 */

/** Autofill hints that name an identifier, not prose. */
private val IDENTIFIER_AUTOFILL_HINTS = setOf(
    "username",
    "newUsername",
    "emailAddress",
    "password",
    "newPassword",
)

/**
 * Whether the field is one auto-capitalization stays out of: no
 * sentence capitals and no word capitals, whatever the app asked for
 * and whatever the keyboard's own capitals settings say.
 */
internal fun autoCapitalizationExcluded(
    inputType: Int,
    imeOptions: Int,
    autofillHints: Array<out String>?,
): Boolean =
    strongAutoCapExclusion(inputType, imeOptions, autofillHints) ||
        inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0

/**
 * The exclusions that also take whole-field capitals with them. A
 * NO_SUGGESTIONS-only code box is not one of these, for the reason
 * given at the top of this file.
 */
private fun strongAutoCapExclusion(
    inputType: Int,
    imeOptions: Int,
    autofillHints: Array<out String>?,
): Boolean {
    if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return true
    when (inputType and InputType.TYPE_MASK_VARIATION) {
        InputType.TYPE_TEXT_VARIATION_URI,
        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        InputType.TYPE_TEXT_VARIATION_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        InputType.TYPE_TEXT_VARIATION_FILTER,
        -> return true
    }
    if (imeOptions and EditorInfo.IME_MASK_ACTION == EditorInfo.IME_ACTION_SEARCH) return true
    if (imeOptions and EditorInfo.IME_FLAG_FORCE_ASCII != 0) return true
    return autofillHints?.any { it in IDENTIFIER_AUTOFILL_HINTS } == true
}

/**
 * [inputType] with the caps flags this field type excludes removed.
 * Sentence and word capitals go in every excluded field and in a
 * NO_SUGGESTIONS field; whole-field capitals go everywhere except the
 * NO_SUGGESTIONS-only code box described above.
 */
internal fun inputTypeWithoutExcludedCaps(
    inputType: Int,
    imeOptions: Int,
    autofillHints: Array<out String>?,
): Int {
    val sentenceAndWord = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
        InputType.TYPE_TEXT_FLAG_CAP_WORDS
    if (strongAutoCapExclusion(inputType, imeOptions, autofillHints)) {
        return inputType and (sentenceAndWord or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS).inv()
    }
    if (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) {
        return inputType and sentenceAndWord.inv()
    }
    return inputType
}

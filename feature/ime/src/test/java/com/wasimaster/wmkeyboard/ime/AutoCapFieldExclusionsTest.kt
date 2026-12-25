package com.wasimaster.wmkeyboard.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auto-capitalization stays out of identifier fields, Yandex style:
 * URLs, emails, passwords, search boxes, usernames and code boxes keep
 * the first letter exactly as typed, even when the app also set caps
 * flags on the field. Prose fields keep whatever they asked for.
 */
class AutoCapFieldExclusionsTest {

    private val sentence = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    private val words = InputType.TYPE_TEXT_FLAG_CAP_WORDS
    private val characters = InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
    private val allCaps = sentence or words or characters

    private fun stripped(
        inputType: Int,
        imeOptions: Int = EditorInfo.IME_ACTION_NONE,
        hints: Array<String>? = null,
    ): Int = inputTypeWithoutExcludedCaps(inputType, imeOptions, hints)

    private fun capsOf(inputType: Int): Int = inputType and allCaps

    @Test
    fun `a URL field never auto-capitalizes, caps flags or not`() {
        val type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or sentence
        assertTrue(autoCapitalizationExcluded(type, 0, null))
        assertEquals(0, capsOf(stripped(type)))
    }

    @Test
    fun `email fields never auto-capitalize, web email included`() {
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
        )) {
            val type = InputType.TYPE_CLASS_TEXT or variation or sentence or words
            assertTrue(autoCapitalizationExcluded(type, 0, null))
            assertEquals(0, capsOf(stripped(type)))
        }
    }

    @Test
    fun `password fields never auto-capitalize, visible and web included`() {
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        )) {
            val type = InputType.TYPE_CLASS_TEXT or variation or sentence or characters
            assertTrue(autoCapitalizationExcluded(type, 0, null))
            assertEquals(0, capsOf(stripped(type)))
        }
    }

    @Test
    fun `a filter search box never auto-capitalizes`() {
        val type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_FILTER or sentence
        assertTrue(autoCapitalizationExcluded(type, 0, null))
        assertEquals(0, capsOf(stripped(type)))
    }

    @Test
    fun `a search action on a prose variation never auto-capitalizes`() {
        val type = InputType.TYPE_CLASS_TEXT or sentence
        assertTrue(autoCapitalizationExcluded(type, EditorInfo.IME_ACTION_SEARCH, null))
        assertEquals(0, capsOf(stripped(type, EditorInfo.IME_ACTION_SEARCH)))
        // The same field with a send action is prose and keeps its capital.
        assertFalse(autoCapitalizationExcluded(type, EditorInfo.IME_ACTION_SEND, null))
        assertEquals(sentence, capsOf(stripped(type, EditorInfo.IME_ACTION_SEND)))
    }

    @Test
    fun `a no-suggestions code box takes no sentence or word capitals`() {
        val type = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or sentence or words
        assertTrue(autoCapitalizationExcluded(type, 0, null))
        assertEquals(0, capsOf(stripped(type)))
    }

    @Test
    fun `whole-field capitals stand in a no-suggestions code box`() {
        // A coupon field stating its format: CAP_CHARACTERS is the app
        // saying the whole field is upper case, not sentence capitals.
        val type = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or characters
        assertEquals(characters, capsOf(stripped(type)))
        // Sentence capitals beside it still go.
        assertEquals(characters, capsOf(stripped(type or sentence)))
    }

    @Test
    fun `a username by autofill hint never auto-capitalizes`() {
        val type = InputType.TYPE_CLASS_TEXT or sentence
        for (hint in listOf("username", "newUsername", "emailAddress", "password", "newPassword")) {
            assertTrue(autoCapitalizationExcluded(type, 0, arrayOf(hint)))
            assertEquals(0, capsOf(stripped(type, hints = arrayOf(hint))))
        }
        // A name hint is prose: a person's name takes its capital.
        assertFalse(autoCapitalizationExcluded(type, 0, arrayOf("name")))
        assertEquals(sentence, capsOf(stripped(type, hints = arrayOf("name"))))
    }

    @Test
    fun `a force-ascii username or coupon box never auto-capitalizes`() {
        val type = InputType.TYPE_CLASS_TEXT or sentence
        val options = EditorInfo.IME_FLAG_FORCE_ASCII or EditorInfo.IME_ACTION_NEXT
        assertTrue(autoCapitalizationExcluded(type, options, null))
        assertEquals(0, capsOf(stripped(type, options)))
    }

    @Test
    fun `prose fields keep the capitals they asked for`() {
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_NORMAL,
            InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE,
            InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE,
            InputType.TYPE_TEXT_VARIATION_PERSON_NAME,
            InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT,
        )) {
            val type = InputType.TYPE_CLASS_TEXT or variation or sentence
            assertFalse(autoCapitalizationExcluded(type, EditorInfo.IME_ACTION_SEND, null))
            assertEquals(type, stripped(type, EditorInfo.IME_ACTION_SEND))
        }
        val multiline = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE or sentence
        assertEquals(multiline, stripped(multiline))
    }

    @Test
    fun `non-text classes take no capitals`() {
        for (type in listOf(
            InputType.TYPE_CLASS_NUMBER or sentence,
            InputType.TYPE_CLASS_PHONE or sentence,
            InputType.TYPE_CLASS_DATETIME or sentence,
            InputType.TYPE_NULL or sentence,
        )) {
            assertTrue(autoCapitalizationExcluded(type, 0, null))
            assertEquals(0, capsOf(stripped(type)))
        }
    }

    @Test
    fun `stripping caps leaves the rest of the input type alone`() {
        val type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or allCaps
        assertEquals(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            stripped(type),
        )
    }
}

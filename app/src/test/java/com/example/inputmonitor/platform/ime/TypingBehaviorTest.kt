package com.example.inputmonitor.platform.ime

import android.text.InputType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingBehaviorTest {
    private val plainText = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_NORMAL
    private val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    private val email = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
    private val url = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI

    @Test
    fun autoCapitalize_triggersAtStartAndAfterSentencePunctuation() {
        assertTrue(TypingBehavior.shouldAutoCapitalize("", plainText, true))
        assertTrue(TypingBehavior.shouldAutoCapitalize("Hello. ", plainText, true))
        assertTrue(TypingBehavior.shouldAutoCapitalize("What? ", plainText, true))
        assertTrue(TypingBehavior.shouldAutoCapitalize("Wow! ", plainText, true))
        assertTrue(TypingBehavior.shouldAutoCapitalize("line\n", plainText, true))
        assertFalse(TypingBehavior.shouldAutoCapitalize("Hello", plainText, true))
        assertFalse(TypingBehavior.shouldAutoCapitalize("Hello ", plainText, true))
    }

    @Test
    fun autoCapitalize_disabledForSensitiveOrStructuredFields() {
        assertFalse(TypingBehavior.shouldAutoCapitalize("", password, true))
        assertFalse(TypingBehavior.shouldAutoCapitalize("", email, true))
        assertFalse(TypingBehavior.shouldAutoCapitalize("", url, true))
        assertFalse(TypingBehavior.shouldAutoCapitalize("", plainText, false))
    }

    @Test
    fun doubleSpacePeriod_convertsAfterWordSpaceAndSkipsUnsuitableFields() {
        assertTrue(TypingBehavior.shouldConvertDoubleSpaceToPeriod("hello ", plainText, true))
        assertFalse(TypingBehavior.shouldConvertDoubleSpaceToPeriod("hello", plainText, true))
        assertFalse(TypingBehavior.shouldConvertDoubleSpaceToPeriod("hello. ", plainText, true))
        assertFalse(TypingBehavior.shouldConvertDoubleSpaceToPeriod("hello ", password, true))
        assertFalse(TypingBehavior.shouldConvertDoubleSpaceToPeriod("hello ", url, true))
        assertFalse(TypingBehavior.shouldConvertDoubleSpaceToPeriod("hello ", plainText, false))
    }
}

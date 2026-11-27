package com.example.inputmonitor.platform.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo

/**
 * Pure typing-behavior helpers for auto-capitalization and double-space period.
 */
internal object TypingBehavior {

    fun isContextSuitableForSmartTyping(inputType: Int, imeOptions: Int = 0): Boolean {
        if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val disallowedVariations = setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI
        )
        if (variation in disallowedVariations) return false
        if (imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) {
            // Still allow auto-cap/double-space period, just never learn.
        }
        return true
    }

    fun shouldAutoCapitalize(
        textBeforeCursor: String?,
        inputType: Int,
        autoCapEnabled: Boolean
    ): Boolean {
        if (!autoCapEnabled) return false
        if (!isContextSuitableForSmartTyping(inputType)) return false
        val before = textBeforeCursor ?: return true
        if (before.isEmpty()) return true
        if (before.endsWith("\n")) return true
        val trimmedEnd = before.trimEnd(' ')
        if (trimmedEnd.length == before.length) {
            // Cursor is immediately after non-space character; do not capitalize mid-word.
            return false
        }
        val lastNonSpace = trimmedEnd.lastOrNull() ?: return true
        return lastNonSpace == '.' || lastNonSpace == '!' || lastNonSpace == '?'
    }

    /**
     * Returns true if inserting a space right now should convert the preceding single space
     * after a word character into ". ".
     */
    fun shouldConvertDoubleSpaceToPeriod(
        textBeforeCursor: String?,
        inputType: Int,
        doubleSpacePeriodEnabled: Boolean
    ): Boolean {
        if (!doubleSpacePeriodEnabled) return false
        if (!isContextSuitableForSmartTyping(inputType)) return false
        val before = textBeforeCursor ?: return false
        if (before.length < 2) return false
        if (before.last() != ' ') return false
        val prev = before[before.length - 2]
        return prev.isLetterOrDigit() || prev == ')' || prev == '"' || prev == '\''
    }
}

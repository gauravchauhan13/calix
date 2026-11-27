package com.example.inputmonitor.platform.ime

import android.content.Context
import android.content.SharedPreferences

internal enum class KeyboardHeightOption(
    val toolbarHeightPortraitDp: Int,
    val toolbarHeightLandscapeDp: Int,
    val keyHeightPortraitDp: Int,
    val keyHeightLandscapeDp: Int,
    val rowMarginPortraitDp: Int,
    val keyGapDp: Int,
    val primaryTextSp: Float,
    val panelHeightPortraitDp: Int,
    val panelHeightLandscapeDp: Int
) {
    SHORT(
        toolbarHeightPortraitDp = 38,
        toolbarHeightLandscapeDp = 32,
        keyHeightPortraitDp = 44,
        keyHeightLandscapeDp = 34,
        rowMarginPortraitDp = 3,
        keyGapDp = 2,
        primaryTextSp = 21f,
        panelHeightPortraitDp = 230,
        panelHeightLandscapeDp = 160
    ),
    NORMAL(
        toolbarHeightPortraitDp = 48,
        toolbarHeightLandscapeDp = 36,
        keyHeightPortraitDp = 54,
        keyHeightLandscapeDp = 40,
        rowMarginPortraitDp = 4,
        keyGapDp = 3,
        primaryTextSp = 23f,
        panelHeightPortraitDp = 285,
        panelHeightLandscapeDp = 185
    ),
    TALL(
        toolbarHeightPortraitDp = 54,
        toolbarHeightLandscapeDp = 40,
        keyHeightPortraitDp = 62,
        keyHeightLandscapeDp = 45,
        rowMarginPortraitDp = 5,
        keyGapDp = 3,
        primaryTextSp = 25f,
        panelHeightPortraitDp = 330,
        panelHeightLandscapeDp = 205
    )
}

internal enum class OneHandedMode {
    OFF,
    LEFT,
    RIGHT
}

/**
 * Fast, memory-cached preferences for the IME typing-critical path.
 * Uses SharedPreferences so reads never hit disk per keystroke and writes are async (.apply()).
 */
internal object KeyboardPreferences {
    private const val PREFS_NAME = "calix_keyboard_prefs"

    private const val KEY_NUMBER_ROW = "number_row_enabled"
    private const val KEY_SYMBOL_HINTS = "symbol_hints_enabled"
    private const val KEY_KEY_POPUP = "key_popup_enabled"
    private const val KEY_AUTO_CAP = "auto_cap_enabled"
    private const val KEY_DOUBLE_SPACE_PERIOD = "double_space_period_enabled"
    private const val KEY_AUTO_CORRECT = "auto_correct_enabled"
    private const val KEY_SUGGESTIONS = "suggestions_enabled"
    private const val KEY_SPELL_CHECK = "spell_check_enabled"
    private const val KEY_PERSONALIZED_LEARNING = "personalized_learning_enabled"
    private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback_enabled"
    private const val KEY_SOUND_ON_KEYPRESS = "sound_on_keypress_enabled"
    private const val KEY_HEIGHT = "keyboard_height"
    private const val KEY_ONE_HANDED = "one_handed_mode"
    private const val KEY_SPACEBAR_CURSOR = "spacebar_cursor_enabled"
    private const val KEY_GESTURE_DELETE = "gesture_delete_enabled"
    private const val KEY_SHOW_KEY_BORDERS = "show_key_borders"
    private const val KEY_ENABLED_LANGUAGES = "enabled_languages"

    private fun prefs(context: Context): SharedPreferences? =
        runCatching { (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }.getOrNull()

    fun isNumberRowEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_NUMBER_ROW, false) ?: false
    fun setNumberRowEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_NUMBER_ROW, value)?.apply() }

    fun isSymbolHintsEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_SYMBOL_HINTS, true) ?: true
    fun setSymbolHintsEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_SYMBOL_HINTS, value)?.apply() }

    fun isKeyPopupEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_KEY_POPUP, true) ?: true
    fun setKeyPopupEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_KEY_POPUP, value)?.apply() }

    fun isAutoCapEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_AUTO_CAP, true) ?: true
    fun setAutoCapEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_AUTO_CAP, value)?.apply() }

    fun isDoubleSpacePeriodEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_DOUBLE_SPACE_PERIOD, true) ?: true
    fun setDoubleSpacePeriodEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_DOUBLE_SPACE_PERIOD, value)?.apply() }

    fun isAutoCorrectEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_AUTO_CORRECT, true) ?: true
    fun setAutoCorrectEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_AUTO_CORRECT, value)?.apply() }

    fun isSuggestionsEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_SUGGESTIONS, true) ?: true
    fun setSuggestionsEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_SUGGESTIONS, value)?.apply() }

    fun isSpellCheckEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_SPELL_CHECK, true) ?: true
    fun setSpellCheckEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_SPELL_CHECK, value)?.apply() }

    fun isPersonalizedLearningEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_PERSONALIZED_LEARNING, true) ?: true
    fun setPersonalizedLearningEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_PERSONALIZED_LEARNING, value)?.apply() }

    fun isHapticFeedbackEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_HAPTIC_FEEDBACK, true) ?: true
    fun setHapticFeedbackEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_HAPTIC_FEEDBACK, value)?.apply() }

    fun isSoundOnKeypressEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_SOUND_ON_KEYPRESS, true) ?: true
    fun setSoundOnKeypressEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_SOUND_ON_KEYPRESS, value)?.apply() }

    fun getKeyboardHeight(context: Context): KeyboardHeightOption {
        val raw = prefs(context)?.getString(KEY_HEIGHT, KeyboardHeightOption.NORMAL.name)
        return KeyboardHeightOption.entries.firstOrNull { it.name == raw } ?: KeyboardHeightOption.NORMAL
    }
    fun setKeyboardHeight(context: Context, value: KeyboardHeightOption) { prefs(context)?.edit()?.putString(KEY_HEIGHT, value.name)?.apply() }

    fun getOneHandedMode(context: Context): OneHandedMode {
        val raw = prefs(context)?.getString(KEY_ONE_HANDED, OneHandedMode.OFF.name)
        return OneHandedMode.entries.firstOrNull { it.name == raw } ?: OneHandedMode.OFF
    }
    fun setOneHandedMode(context: Context, value: OneHandedMode) { prefs(context)?.edit()?.putString(KEY_ONE_HANDED, value.name)?.apply() }

    fun isSpacebarCursorEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_SPACEBAR_CURSOR, true) ?: true
    fun setSpacebarCursorEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_SPACEBAR_CURSOR, value)?.apply() }

    fun isGestureDeleteEnabled(context: Context): Boolean = prefs(context)?.getBoolean(KEY_GESTURE_DELETE, true) ?: true
    fun setGestureDeleteEnabled(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_GESTURE_DELETE, value)?.apply() }

    fun isShowKeyBorders(context: Context): Boolean = prefs(context)?.getBoolean(KEY_SHOW_KEY_BORDERS, true) ?: true
    fun setShowKeyBorders(context: Context, value: Boolean) { prefs(context)?.edit()?.putBoolean(KEY_SHOW_KEY_BORDERS, value)?.apply() }

    fun getEnabledLanguages(context: Context): Set<String> =
        prefs(context)?.getStringSet(KEY_ENABLED_LANGUAGES, setOf("en", "hi", "mr", "ne", "sa"))
            ?: setOf("en", "hi", "mr", "ne", "sa")

    fun setEnabledLanguages(context: Context, ids: Set<String>) {
        val sanitized = ids.ifEmpty { setOf("en") }
        prefs(context)?.edit()?.putStringSet(KEY_ENABLED_LANGUAGES, sanitized)?.apply()
    }
}

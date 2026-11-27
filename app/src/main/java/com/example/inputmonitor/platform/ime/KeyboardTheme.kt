package com.example.inputmonitor.platform.ime

import android.content.Context
import android.graphics.Color

/**
 * Semantic color palette for Calix Keyboard supporting System Dark & Light themes.
 */
internal data class KeyboardPalette(
    val isDark: Boolean,
    val background: Int,
    val toolbarBackground: Int,
    val panelBackground: Int,
    val keyNormal: Int,
    val keySpecial: Int,
    val keyPressed: Int,
    val keyBorder: Int,
    val keyEnterBackground: Int,
    val keyEnterForeground: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val accentHighlight: Int,
    val popupBackground: Int,
    val divider: Int
)

internal object KeyboardTheme {
    val Dark = KeyboardPalette(
        isDark = true,
        background = Color.parseColor("#1B1B1B"),
        toolbarBackground = Color.parseColor("#222222"),
        panelBackground = Color.parseColor("#202020"),
        keyNormal = Color.parseColor("#3B3B3B"),
        keySpecial = Color.parseColor("#4A4A4A"),
        keyPressed = Color.parseColor("#5C5C5C"),
        keyBorder = Color.parseColor("#2C2C2C"),
        keyEnterBackground = Color.parseColor("#E8E8E8"),
        keyEnterForeground = Color.parseColor("#1A1A1A"),
        textPrimary = Color.parseColor("#F1F3F4"),
        textSecondary = Color.parseColor("#A8ADB3"),
        accentHighlight = Color.parseColor("#505050"),
        popupBackground = Color.parseColor("#343434"),
        divider = Color.parseColor("#2E2E2E")
    )

    val Light = KeyboardPalette(
        isDark = false,
        background = Color.parseColor("#ECEFF3"),
        toolbarBackground = Color.parseColor("#E4E8ED"),
        panelBackground = Color.parseColor("#F4F6F9"),
        keyNormal = Color.parseColor("#FFFFFF"),
        keySpecial = Color.parseColor("#D6DBE2"),
        keyPressed = Color.parseColor("#C4CBD4"),
        keyBorder = Color.parseColor("#CDD3DB"),
        keyEnterBackground = Color.parseColor("#1F1F1F"),
        keyEnterForeground = Color.parseColor("#FFFFFF"),
        textPrimary = Color.parseColor("#1F1F1F"),
        textSecondary = Color.parseColor("#5F6368"),
        accentHighlight = Color.parseColor("#CBD2DB"),
        popupBackground = Color.parseColor("#FFFFFF"),
        divider = Color.parseColor("#D5DAE0")
    )

    fun of(context: Context): KeyboardPalette =
        if (KeyboardAppearance.isDark(context)) Dark else Light
}

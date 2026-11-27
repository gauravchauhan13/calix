package com.example.inputmonitor.ui.lock

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
internal data class LockPalette(
    val bg: Color,
    val buttonNormal: Color,
    val buttonOperator: Color,
    val buttonSci: Color,
    val buttonSciActive: Color,
    val buttonEqual: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textEqual: Color,
    val exprColor: Color,
    val errorColor: Color,
    val enterDisabled: Color,
    val textDisabled: Color,
    val indicatorBorder: Color,
    val statusColor: Color
)

internal val DarkLockPalette = LockPalette(
    bg = Color(0xFF121212),
    buttonNormal = Color(0xFF292929),
    buttonOperator = Color(0xFF333333),
    buttonSci = Color(0xFF202020),
    buttonSciActive = Color(0xFF3D3D3D),
    buttonEqual = Color(0xFFE8E8E8),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9E9E9E),
    textEqual = Color(0xFF1A1A1A),
    exprColor = Color(0xFF888888),
    errorColor = Color(0xFFFF6B6B),
    enterDisabled = Color(0xFF202020),
    textDisabled = Color(0xFF6E6E6E),
    indicatorBorder = Color(0xFF6E6E6E),
    statusColor = Color(0xFFBDBDBD)
)

internal val LightLockPalette = LockPalette(
    bg = Color(0xFFF6F6F6),
    buttonNormal = Color(0xFFFFFFFF),
    buttonOperator = Color(0xFFE3E3E3),
    buttonSci = Color(0xFFEBEBEB),
    buttonSciActive = Color(0xFFD2D2D2),
    buttonEqual = Color(0xFF1F1F1F),
    textPrimary = Color(0xFF1A1A1A),
    textSecondary = Color(0xFF5F5F5F),
    textEqual = Color(0xFFFFFFFF),
    exprColor = Color(0xFF6B6B6B),
    errorColor = Color(0xFFD32F2F),
    enterDisabled = Color(0xFFE2E2E2),
    textDisabled = Color(0xFF9E9E9E),
    indicatorBorder = Color(0xFFA8A8A8),
    statusColor = Color(0xFF424242)
)

@Composable
internal fun rememberLockPalette(darkTheme: Boolean = isSystemInDarkTheme()): LockPalette =
    if (darkTheme) DarkLockPalette else LightLockPalette

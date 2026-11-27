package com.example.inputmonitor.platform.ime

/**
 * Pure, testable calculation for the adaptive bottom navigation / dismiss zone.
 * Keeps keyboard-owned dismiss space compact (especially in landscape) and prevents
 * duplicate system navigation-bar inset application.
 */
internal data class BottomZoneMetrics(
    val dismissBarHeightPx: Int,
    val systemNavInsetBottomPx: Int,
    val totalBottomZonePx: Int
)

internal object BottomZoneCalculator {
    const val PORTRAIT_DISMISS_BAR_DP = 36
    const val LANDSCAPE_DISMISS_BAR_DP = 26

    fun compute(
        isLandscape: Boolean,
        density: Float,
        reportedNavBarBottomPx: Int
    ): BottomZoneMetrics {
        val barDp = if (isLandscape) LANDSCAPE_DISMISS_BAR_DP else PORTRAIT_DISMISS_BAR_DP
        val barPx = (barDp * density).toInt().coerceAtLeast(1)
        val safeNavInset = reportedNavBarBottomPx.coerceAtLeast(0)
        return BottomZoneMetrics(
            dismissBarHeightPx = barPx,
            systemNavInsetBottomPx = safeNavInset,
            totalBottomZonePx = barPx + safeNavInset
        )
    }
}

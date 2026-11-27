package com.example.inputmonitor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Original Calix geometric symbol (open C arc + structured input keycap node),
 * matching branding/calix-logo.svg and the Android adaptive launcher icon.
 */
@Composable
fun CalixLogoMark(
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val corner = size * (24f / 108f)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(Color(0xFF14171C)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val scale = this.size.width / 108f
            val strokePx = 11f * scale
            val arcRadius = 28f * scale
            val center = Offset(54f * scale, 54f * scale)
            drawArc(
                color = Color(0xFFF4F6F9),
                startAngle = 45f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = Color(0xFF9BA6B5),
                topLeft = Offset(48f * scale, 45f * scale),
                size = Size(18f * scale, 18f * scale),
                cornerRadius = CornerRadius(4.5f * scale, 4.5f * scale)
            )
        }
    }
}

package com.example.inputmonitor.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palette is provided by LockTheme (DarkLockPalette / LightLockPalette) via isSystemInDarkTheme().

private val calculatorSaver = listSaver<CalculatorState, String>(
    save = {
        listOf(
            it.expression,
            it.answer.orEmpty(),
            it.error.orEmpty(),
            it.angleMode.name,
            it.inverseMode.toString()
        )
    },
    restore = {
        CalculatorState(
            expression = it[0],
            answer = it[1].ifEmpty { null },
            error = it[2].ifEmpty { null },
            angleMode = if (it.getOrNull(3) == AngleMode.RAD.name) AngleMode.RAD else AngleMode.DEG,
            inverseMode = it.getOrNull(4)?.toBooleanStrictOrNull() ?: false
        )
    }
)

private val standardRows = listOf(
    listOf("AC", "%", "⌫", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("00", "0", ".", "=")
)

private val scientificRows = listOf(
    listOf("sin", "cos", "tan", "rad", "deg"),
    listOf("log", "ln", "(", ")", "inv"),
    listOf("!", "AC", "%", "⌫", "÷"),
    listOf("^", "7", "8", "9", "×"),
    listOf("√", "4", "5", "6", "−"),
    listOf("π", "1", "2", "3", "+"),
    listOf("e", "00", "0", ".", "=")
)

@Composable
internal fun CalculatorScreen(onUnlock: () -> Unit) {
    val palette = rememberLockPalette()
    var calculator by rememberSaveable(stateSaver = calculatorSaver) { mutableStateOf(CalculatorState()) }
    var showPin by rememberSaveable { mutableStateOf(false) }
    var sciMode by rememberSaveable { mutableStateOf(false) }

    if (showPin) {
        BackHandler { showPin = false }
        PinScreen(onUnlock = onUnlock, onBack = { showPin = false })
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .systemBarsPadding()
    ) {
        TopToolbar(
            sciMode = sciMode,
            palette = palette,
            onToggleMode = { sciMode = !sciMode },
            onOpenMonitor = { showPin = true }
        )

        DisplayArea(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.32f),
            calculator = calculator,
            palette = palette
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.68f)
                .padding(
                    horizontal = if (sciMode) 10.dp else 14.dp,
                    vertical = 8.dp
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            val rows = if (sciMode) scientificRows else standardRows
            val cols = if (sciMode) 5 else 4
            val rowCount = rows.size
            val gap = if (sciMode) 8.dp else 12.dp
            val maxBtnW = (maxWidth - gap * (cols - 1)) / cols
            val maxBtnH = (maxHeight - gap * (rowCount - 1)) / rowCount
            val btnSize = minOf(maxBtnW, maxBtnH).coerceAtLeast(32.dp)

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(gap, Alignment.Bottom)
            ) {
                for (row in rows) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (rawKey in row) {
                            val displayKey = resolveDisplayKey(rawKey, calculator.inverseMode)
                            val isActive = when (rawKey) {
                                "rad" -> calculator.angleMode == AngleMode.RAD
                                "deg" -> calculator.angleMode == AngleMode.DEG
                                "inv" -> calculator.inverseMode
                                else -> false
                            }
                            CalcButton(
                                key = displayKey,
                                size = btnSize,
                                sciMode = sciMode,
                                isActive = isActive,
                                palette = palette,
                                onPress = { calculator = calculator.press(rawKey) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveDisplayKey(rawKey: String, inverseMode: Boolean): String {
    if (!inverseMode) return rawKey
    return when (rawKey) {
        "sin" -> "sin⁻¹"
        "cos" -> "cos⁻¹"
        "tan" -> "tan⁻¹"
        else -> rawKey
    }
}

@Composable
private fun TopToolbar(
    sciMode: Boolean,
    palette: LockPalette,
    onToggleMode: () -> Unit,
    onOpenMonitor: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleMode,
            modifier = Modifier
                .size(44.dp)
                .semantics {
                    contentDescription = if (sciMode) {
                        "Switch to standard calculator"
                    } else {
                        "Switch to scientific calculator"
                    }
                }
        ) {
            CalculatorModeIcon(
                sciMode = sciMode,
                tint = if (sciMode) palette.textPrimary else palette.textSecondary
            )
        }

        Spacer(Modifier.size(4.dp))

        IconButton(
            onClick = onOpenMonitor,
            modifier = Modifier
                .size(44.dp)
                .semantics {
                    contentDescription = "Open Calix"
                }
        ) {
            FourSquareGridIcon(tint = palette.textSecondary)
        }
    }
}

@Composable
private fun CalculatorModeIcon(sciMode: Boolean, tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 1.6.dp.toPx()
        val pad = 1.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        drawRoundRect(
            color = tint,
            topLeft = Offset(pad, pad),
            size = Size(w, h),
            cornerRadius = CornerRadius(3.dp.toPx()),
            style = Stroke(width = stroke)
        )
        // Divider line separating display area from keypad dots
        val midY = pad + h * 0.36f
        drawLine(
            color = tint,
            start = Offset(pad, midY),
            end = Offset(pad + w, midY),
            strokeWidth = stroke * 0.8f
        )
        // Subtle keypad dots inside icon
        val dotR = 1.2.dp.toPx()
        val cols = if (sciMode) 3 else 2
        val startX = pad + w * 0.28f
        val endX = pad + w * 0.72f
        val y1 = pad + h * 0.58f
        val y2 = pad + h * 0.78f
        for (c in 0 until cols) {
            val x = if (cols == 1) pad + w / 2 else startX + (endX - startX) * c / (cols - 1)
            drawCircle(color = tint, radius = dotR, center = Offset(x, y1))
            drawCircle(color = tint, radius = dotR, center = Offset(x, y2))
        }
    }
}

@Composable
private fun FourSquareGridIcon(tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val gap = 3.dp.toPx()
        val cell = (size.width - gap) / 2f
        val corner = CornerRadius(1.5.dp.toPx())
        for (row in 0..1) {
            for (col in 0..1) {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = corner
                )
            }
        }
    }
}

@Composable
private fun DisplayArea(
    modifier: Modifier = Modifier,
    calculator: CalculatorState,
    palette: LockPalette
) {
    val exprScrollState = rememberScrollState()
    val resultScrollState = rememberScrollState()

    Column(
        modifier = modifier
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.End
    ) {
        if (calculator.answer != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(exprScrollState),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = formatExpressionForDisplay(calculator.expression),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = palette.exprColor,
                        fontWeight = FontWeight.Light
                    ),
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        val rawDisplay = if (calculator.answer == null && calculator.error == null) {
            formatExpressionForDisplay(calculator.expression.ifEmpty { "0" })
        } else {
            calculator.display
        }
        val isError = calculator.error != null

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(resultScrollState),
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = rawDisplay,
                fontSize = when {
                    isError -> 28.sp
                    rawDisplay.length > 14 -> 36.sp
                    rawDisplay.length > 10 -> 50.sp
                    else -> 64.sp
                },
                fontWeight = FontWeight.Light,
                color = if (isError) palette.errorColor else palette.textPrimary,
                maxLines = 1,
                modifier = Modifier.semantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = "Calculator display, $rawDisplay"
                }
            )
        }
    }
}

private fun formatExpressionForDisplay(expr: String): String =
    expr.replace("asin(", "sin⁻¹(")
        .replace("acos(", "cos⁻¹(")
        .replace("atan(", "tan⁻¹(")
        .replace("sqrt(", "√(")
        .replace('*', '×')
        .replace('/', '÷')
        .replace('-', '−')

@Composable
private fun CalcButton(
    key: String,
    size: Dp,
    sciMode: Boolean,
    isActive: Boolean,
    palette: LockPalette,
    onPress: () -> Unit
) {
    val isEquals = key == "="
    val isOperator = key in setOf("+", "−", "×", "÷")
    val isClear = key == "AC"
    val isSciKey = key in setOf(
        "sin", "cos", "tan", "sin⁻¹", "cos⁻¹", "tan⁻¹",
        "rad", "deg", "log", "ln", "(", ")", "inv", "!", "^", "√", "π", "e"
    )

    val bgColor = when {
        isEquals -> palette.buttonEqual
        isActive -> palette.buttonSciActive
        isOperator || isClear -> palette.buttonOperator
        isSciKey -> palette.buttonSci
        else -> palette.buttonNormal
    }

    val fgColor = when {
        isEquals -> palette.textEqual
        isActive -> palette.textPrimary
        isSciKey -> palette.textSecondary
        else -> palette.textPrimary
    }

    val description = when (key) {
        "⌫" -> "Delete last character"
        "±" -> "Change sign"
        "AC" -> "Clear calculation"
        "×" -> "Multiply"
        "÷" -> "Divide"
        "−" -> "Subtract"
        "+" -> "Add"
        "%" -> "Percent"
        "=" -> "Equals"
        "." -> "Decimal point"
        "00" -> "Double zero"
        "sin" -> "Sine"
        "cos" -> "Cosine"
        "tan" -> "Tangent"
        "sin⁻¹" -> "Inverse sine"
        "cos⁻¹" -> "Inverse cosine"
        "tan⁻¹" -> "Inverse tangent"
        "rad" -> "Radians mode"
        "deg" -> "Degrees mode"
        "log" -> "Logarithm base 10"
        "ln" -> "Natural logarithm"
        "√" -> "Square root"
        "^" -> "Power"
        "!" -> "Factorial"
        "π" -> "Pi"
        "e" -> "Euler's number"
        "inv" -> "Toggle inverse trigonometry"
        "(" -> "Open parenthesis"
        ")" -> "Close parenthesis"
        else -> key
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = onPress,
            modifier = Modifier
                .size(size)
                .semantics { contentDescription = description },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = fgColor
            ),
            contentPadding = PaddingValues(0.dp),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp)
        ) {
            val fontSize = when {
                isSciKey -> if (key.length >= 4) 12.sp else 14.sp
                key.length >= 2 -> if (sciMode) 16.sp else 20.sp
                else -> if (sciMode) 20.sp else 26.sp
            }
            Text(
                text = key,
                fontSize = fontSize,
                fontWeight = if (isSciKey) FontWeight.Normal else FontWeight.Medium,
                color = fgColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Visible
            )
        }
    }
}

package com.example.inputmonitor.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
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
import com.example.inputmonitor.MonitoringApplication
import com.example.inputmonitor.data.security.ChangePinResult
import com.example.inputmonitor.data.security.Pbkdf2PinRepository
import com.example.inputmonitor.data.security.PinRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PIN_LENGTH = 6
private val keypadRows = listOf("789", "456", "123")

// Palette is provided by LockTheme (DarkLockPalette / LightLockPalette) via isSystemInDarkTheme().

private enum class PinStage {
    ENTER_PIN,
    VERIFY_CURRENT_PIN,
    ENTER_NEW_PIN,
    CONFIRM_NEW_PIN
}

@Composable
internal fun PinScreen(onUnlock: () -> Unit, onBack: (() -> Unit)? = null) {
    val palette = rememberLockPalette()
    val context = LocalContext.current
    val pinRepository: PinRepository = remember(context) {
        val app = context.applicationContext as? MonitoringApplication
        app?.container?.pinRepository ?: Pbkdf2PinRepository(context.applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(PinStage.ENTER_PIN) }
    var enteredPin by remember { mutableStateOf("") }
    var verifiedCurrentPin by remember { mutableStateOf("") }
    var pendingNewPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    fun cancelChangePin() {
        enteredPin = ""
        verifiedCurrentPin = ""
        pendingNewPin = ""
        errorMessage = null
        statusMessage = null
        stage = PinStage.ENTER_PIN
    }

    if (stage != PinStage.ENTER_PIN) {
        BackHandler(enabled = !isProcessing) {
            cancelChangePin()
        }
    }

    fun appendDigit(digit: Char) {
        if (isProcessing) return
        if (enteredPin.length < PIN_LENGTH) {
            enteredPin += digit
            errorMessage = null
            statusMessage = null
        }
    }

    fun submitCurrentEntry() {
        if (isProcessing || enteredPin.length != PIN_LENGTH) return
        val candidate = enteredPin
        when (stage) {
            PinStage.ENTER_PIN -> {
                isProcessing = true
                coroutineScope.launch {
                    val valid = withContext(Dispatchers.Default) {
                        pinRepository.verifyPin(candidate)
                    }
                    isProcessing = false
                    enteredPin = ""
                    if (valid) {
                        errorMessage = null
                        statusMessage = null
                        onUnlock()
                    } else {
                        errorMessage = "Incorrect PIN"
                    }
                }
            }

            PinStage.VERIFY_CURRENT_PIN -> {
                isProcessing = true
                coroutineScope.launch {
                    val valid = withContext(Dispatchers.Default) {
                        pinRepository.verifyPin(candidate)
                    }
                    isProcessing = false
                    enteredPin = ""
                    if (valid) {
                        verifiedCurrentPin = candidate
                        errorMessage = null
                        stage = PinStage.ENTER_NEW_PIN
                    } else {
                        errorMessage = "Incorrect PIN"
                    }
                }
            }

            PinStage.ENTER_NEW_PIN -> {
                pendingNewPin = candidate
                enteredPin = ""
                errorMessage = null
                stage = PinStage.CONFIRM_NEW_PIN
            }

            PinStage.CONFIRM_NEW_PIN -> {
                if (candidate != pendingNewPin) {
                    enteredPin = ""
                    errorMessage = "PINs don't match"
                    return
                }
                isProcessing = true
                val current = verifiedCurrentPin
                val updated = pendingNewPin
                coroutineScope.launch {
                    val result = withContext(Dispatchers.Default) {
                        pinRepository.changePin(current, updated, candidate)
                    }
                    isProcessing = false
                    enteredPin = ""
                    when (result) {
                        ChangePinResult.Success -> {
                            verifiedCurrentPin = ""
                            pendingNewPin = ""
                            errorMessage = null
                            statusMessage = "PIN changed"
                            stage = PinStage.ENTER_PIN
                        }
                        ChangePinResult.PinMismatch -> {
                            errorMessage = "PINs don't match"
                        }
                        ChangePinResult.IncorrectCurrentPin -> {
                            verifiedCurrentPin = ""
                            pendingNewPin = ""
                            errorMessage = "Incorrect PIN"
                            stage = PinStage.VERIFY_CURRENT_PIN
                        }
                        ChangePinResult.InvalidPinFormat,
                        ChangePinResult.StorageError -> {
                            verifiedCurrentPin = ""
                            pendingNewPin = ""
                            errorMessage = "Unable to change PIN"
                            stage = PinStage.ENTER_PIN
                        }
                    }
                }
            }
        }
    }

    val title = when (stage) {
        PinStage.ENTER_PIN -> "Enter PIN"
        PinStage.VERIFY_CURRENT_PIN -> "Current PIN"
        PinStage.ENTER_NEW_PIN -> "New PIN"
        PinStage.CONFIRM_NEW_PIN -> "Confirm PIN"
    }
    val subtitle = when (stage) {
        PinStage.ENTER_PIN -> "Enter your 6-digit PIN"
        PinStage.VERIFY_CURRENT_PIN -> "Enter your current 6-digit PIN"
        PinStage.ENTER_NEW_PIN -> "Enter a new 6-digit PIN"
        PinStage.CONFIRM_NEW_PIN -> "Enter your new PIN again"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top-left minimal back arrow
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (stage != PinStage.ENTER_PIN) {
                IconButton(
                    onClick = { if (!isProcessing) cancelChangePin() },
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = "Cancel PIN change" }
                ) {
                    BackArrowIcon(tint = palette.textSecondary)
                }
            } else if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(44.dp)
                        .semantics { contentDescription = "Back to calculator" }
                ) {
                    BackArrowIcon(tint = palette.textSecondary)
                }
            } else {
                Spacer(Modifier.size(44.dp))
            }
        }

        // Upper flexible header + PIN indicators
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.34f)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
        ) {
            Text(
                text = title,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(22.dp))

            // 6 circular PIN indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics {
                    contentDescription = "${enteredPin.length} of $PIN_LENGTH digits entered"
                }
            ) {
                repeat(PIN_LENGTH) { index ->
                    val filled = index < enteredPin.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .then(
                                if (filled) {
                                    Modifier.background(palette.buttonEqual)
                                } else {
                                    Modifier.border(1.5.dp, palette.indicatorBorder, CircleShape)
                                }
                            )
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier.height(20.dp),
                contentAlignment = Alignment.Center
            ) {
                val feedback = errorMessage ?: statusMessage
                if (feedback != null) {
                    Text(
                        text = feedback,
                        fontSize = 13.sp,
                        color = if (errorMessage != null) palette.errorColor else palette.statusColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }

        // Bottom keypad + Enter + subtle Change PIN / Cancel
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .weight(0.66f)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.BottomCenter
            ) {
                val cols = 3
                val rows = 4
                val gap = 12.dp
                val maxBtnW = (maxWidth - gap * (cols - 1)) / cols
                val maxBtnH = (maxHeight - gap * (rows - 1)) / rows
                val btnSize = minOf(maxBtnW, maxBtnH).coerceAtLeast(44.dp)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    for (row in keypadRows) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (digit in row) {
                                PinKeyButton(
                                    label = digit.toString(),
                                    description = digit.toString(),
                                    size = btnSize,
                                    isAction = false,
                                    palette = palette,
                                    onClick = { appendDigit(digit) }
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PinKeyButton(
                            label = "Clear",
                            description = "Clear PIN",
                            size = btnSize,
                            isAction = true,
                            palette = palette,
                            onClick = {
                                if (!isProcessing) {
                                    enteredPin = ""
                                    errorMessage = null
                                    statusMessage = null
                                }
                            }
                        )
                        PinKeyButton(
                            label = "0",
                            description = "0",
                            size = btnSize,
                            isAction = false,
                            palette = palette,
                            onClick = { appendDigit('0') }
                        )
                        PinKeyButton(
                            label = "Delete",
                            description = "Delete digit",
                            size = btnSize,
                            isAction = true,
                            palette = palette,
                            onClick = {
                                if (!isProcessing) {
                                    enteredPin = enteredPin.dropLast(1)
                                    errorMessage = null
                                }
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            val canEnter = enteredPin.length == PIN_LENGTH && !isProcessing
            Button(
                onClick = { submitCurrentEntry() },
                enabled = canEnter,
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.buttonEqual,
                    contentColor = palette.textEqual,
                    disabledContainerColor = palette.enterDisabled,
                    disabledContentColor = palette.textDisabled
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = "Enter",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(4.dp))

            if (stage == PinStage.ENTER_PIN) {
                TextButton(
                    onClick = {
                        if (!isProcessing) {
                            enteredPin = ""
                            verifiedCurrentPin = ""
                            pendingNewPin = ""
                            errorMessage = null
                            statusMessage = null
                            stage = PinStage.VERIFY_CURRENT_PIN
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.semantics { contentDescription = "Change PIN" }
                ) {
                    Text(
                        text = "Change PIN",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            } else {
                TextButton(
                    onClick = { if (!isProcessing) cancelChangePin() },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.semantics { contentDescription = "Cancel PIN change" }
                ) {
                    Text(
                        text = "Cancel",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PinKeyButton(
    label: String,
    description: String,
    size: Dp,
    isAction: Boolean,
    palette: LockPalette,
    onClick: () -> Unit
) {
    val bgColor = if (isAction) palette.buttonOperator else palette.buttonNormal
    val fgColor = if (isAction) palette.textSecondary else palette.textPrimary

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = onClick,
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
            Text(
                text = label,
                fontSize = if (isAction) 14.sp else 26.sp,
                fontWeight = if (isAction) FontWeight.Normal else FontWeight.Medium,
                color = fgColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Visible
            )
        }
    }
}

@Composable
private fun BackArrowIcon(tint: Color) {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val cy = size.height / 2f
        val leftX = size.width * 0.2f
        val rightX = size.width * 0.82f
        val head = size.width * 0.28f

        drawLine(
            color = tint,
            start = Offset(leftX, cy),
            end = Offset(rightX, cy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(leftX, cy),
            end = Offset(leftX + head, cy - head),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(leftX, cy),
            end = Offset(leftX + head, cy + head),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

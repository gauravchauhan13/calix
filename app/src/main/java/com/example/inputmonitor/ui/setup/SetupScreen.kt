package com.example.inputmonitor.ui.setup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.inputmonitor.domain.model.SetupState
import com.example.inputmonitor.ui.components.CalixLogoMark

/**
 * First-run and service configuration screen for Calix.
 */
@Composable
fun SetupScreen(
    setupState: SetupState,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onShowKeyboardPicker: () -> Unit,
    onCompleteSetup: () -> Unit,
    modifier: Modifier = Modifier,
    requiredPermissions: List<String> = emptyList(),
    isPermissionDenied: Boolean = false,
    onPermissionsResult: (Map<String, Boolean>) -> Unit = {},
    onDismissPermissionDeniedAlert: () -> Unit = {}
) {
    val scrollState = rememberScrollState()
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        onPermissionsResult(permissions)
    }

    Scaffold(modifier = modifier.fillMaxSize()) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            CalixLogoMark(size = 56.dp)

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Calix",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Complete setup",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "A few Android settings are required for Calix features to work correctly.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (isPermissionDenied) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Optional permissions were skipped. You can enable them anytime in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissPermissionDeniedAlert) {
                            Text("Dismiss")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (requiredPermissions.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SetupSection(
                    title = "Notifications",
                    description = "Allow notifications for Calix status updates and alerts.",
                    isConfigured = setupState.runtimePermissionsReady,
                    statusText = if (setupState.runtimePermissionsReady) "Enabled" else "Not enabled",
                    actionLabel = "Set up",
                    onAction = { permissionLauncher.launch(requiredPermissions.toTypedArray()) }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SetupSection(
                title = "Interaction Monitoring",
                description = "Calix can observe supported device interactions to provide the activity information shown in Input Monitor. Android requires this service to be enabled manually.",
                isConfigured = setupState.accessibilityEnabled,
                statusText = if (setupState.accessibilityEnabled) "Enabled" else "Not enabled",
                actionLabel = "Set up",
                onAction = { showAccessibilityDisclosure = true }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val keyboardReady = setupState.imeEnabled && setupState.imeSelected
            val keyboardStatus = when {
                keyboardReady -> "Selected"
                setupState.imeEnabled -> "Not selected"
                else -> "Not enabled"
            }
            SetupSection(
                title = "Calix Keyboard",
                description = "Enable and select the Calix keyboard to use its custom typing, emoji, clipboard, language, and input features. Android requires keyboards to be enabled manually before selection.",
                isConfigured = keyboardReady,
                statusText = keyboardStatus,
                actionLabel = if (setupState.imeEnabled) "Select" else "Set up",
                onAction = {
                    if (setupState.imeEnabled) {
                        onShowKeyboardPicker()
                    } else {
                        onOpenKeyboardSettings()
                    }
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Spacer(modifier = Modifier.weight(1f, fill = true))
            Spacer(modifier = Modifier.height(24.dp))

            if (setupState.isComplete) {
                Button(
                    onClick = onCompleteSetup,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onCompleteSetup,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Continue",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "You can finish remaining settings anytime from Setup or Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showAccessibilityDisclosure) {
        AlertDialog(
            onDismissRequest = { showAccessibilityDisclosure = false },
            title = {
                Text(
                    text = "Interaction Monitoring",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            },
            text = {
                Text(
                    text = "To provide Input Monitor, Calix uses Android's Accessibility service to observe supported device interactions such as clicks, focus changes, scrolling, and window transitions.\n\nThe service is disabled by default and must be enabled manually in Android settings.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityDisclosure = false }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityDisclosure = false
                        onOpenAccessibilitySettings()
                    }
                ) {
                    Text("Continue")
                }
            }
        )
    }
}

@Composable
private fun SetupSection(
    title: String,
    description: String,
    isConfigured: Boolean,
    statusText: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(isConfigured = isConfigured, text = statusText)

            if (!isConfigured) {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = actionLabel,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(
    isConfigured: Boolean,
    text: String
) {
    val dark = isSystemInDarkTheme()
    val backgroundColor = when {
        isConfigured && dark -> Color(0xFF1E3524)
        isConfigured -> Color(0xFFE8F5E9)
        dark -> Color(0xFF2B2D31)
        else -> Color(0xFFF1F3F5)
    }
    val contentColor = when {
        isConfigured && dark -> Color(0xFF81C784)
        isConfigured -> Color(0xFF2E7D32)
        dark -> Color(0xFFBDC1C6)
        else -> Color(0xFF5F6368)
    }

    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isConfigured) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

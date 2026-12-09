package com.example.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixSectionHeader
import com.example.ui.components.MatrixTextField
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenBackupRestore: () -> Unit,
    onLoggedOut: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showChangePassDialog by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        MatrixRainBackground(
            enabled = prefs.matrixAnimationEnabled,
            speedMultiplier = prefs.animationSpeed,
            brightness = prefs.animationBrightness
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("SYSTEM SETTINGS", style = MaterialTheme.typography.headlineMedium, color = NeonGreen)
                Text(
                    text = "Account, Matrix Visual Engine & Cloud Sync",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!uiState.message.isNullOrBlank()) {
                item {
                    Surface(
                        color = NeonGreen.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, NeonGreen, RoundedCornerShape(10.dp))
                    ) {
                        Text(uiState.message!!, color = NeonGreen, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }

            if (!uiState.error.isNullOrBlank()) {
                item {
                    Surface(
                        color = MatrixErrorRed.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MatrixErrorRed, RoundedCornerShape(10.dp))
                    ) {
                        Text(uiState.error!!, color = MatrixErrorRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                    }
                }
            }

            item {
                MatrixSectionHeader(title = "ACCOUNT INFORMATION")
                Spacer(modifier = Modifier.height(8.dp))
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Username: ${session.username.ifBlank { "N/A" }}", style = MaterialTheme.typography.titleMedium, color = NeonGreen)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Email: ${session.email.ifBlank { "N/A" }}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MatrixOutlinedButton(
                            text = "Change Password",
                            icon = Icons.Default.Lock,
                            onClick = { showChangePassDialog = true },
                            modifier = Modifier.weight(1f),
                            testTag = "change_password_button"
                        )
                        MatrixOutlinedButton(
                            text = "Logout",
                            icon = Icons.AutoMirrored.Filled.Logout,
                            borderColor = MatrixErrorRed,
                            contentColor = MatrixErrorRed,
                            onClick = { viewModel.logout(onLoggedOut) },
                            modifier = Modifier.weight(1f),
                            testTag = "logout_button"
                        )
                    }
                }
            }

            item {
                MatrixSectionHeader(title = "MATRIX VISUAL ENGINE")
                Spacer(modifier = Modifier.height(8.dp))
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Theme", style = MaterialTheme.typography.titleMedium)
                            Text("Pure Black & Neon Green Hacker UI", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.darkTheme,
                            onCheckedChange = viewModel::toggleDarkTheme,
                            colors = SwitchDefaults.colors(checkedThumbColor = MatrixBlack, checkedTrackColor = NeonGreen)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Matrix Animation", style = MaterialTheme.typography.titleMedium)
                            Text("Enable/disable Code Rain background", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.matrixAnimationEnabled,
                            onCheckedChange = viewModel::toggleMatrixAnimation,
                            colors = SwitchDefaults.colors(checkedThumbColor = MatrixBlack, checkedTrackColor = NeonGreen),
                            modifier = Modifier.testTag("matrix_animation_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Animation Speed: ${String.format(Locale.US, "%.1fx", prefs.animationSpeed)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = prefs.animationSpeed,
                        onValueChange = viewModel::setAnimationSpeed,
                        valueRange = 0.3f..2.5f,
                        colors = SliderDefaults.colors(thumbColor = NeonGreen, activeTrackColor = NeonGreen)
                    )

                    Text(
                        text = "Animation Brightness: ${(prefs.animationBrightness * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = prefs.animationBrightness,
                        onValueChange = viewModel::setAnimationBrightness,
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = NeonGreen, activeTrackColor = NeonGreen)
                    )
                }
            }

            item {
                MatrixSectionHeader(title = "CLOUD BACKUP & SYNC")
                Spacer(modifier = Modifier.height(8.dp))
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cloud Sync", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (prefs.lastSyncEpochMs > 0L) "Last Sync: ${formatTimestamp(prefs.lastSyncEpochMs)}" else "Auto-sync metadata when online",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = prefs.autoSyncEnabled,
                            onCheckedChange = viewModel::toggleAutoSync,
                            colors = SwitchDefaults.colors(checkedThumbColor = MatrixBlack, checkedTrackColor = NeonGreen)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Backup Schedule: ${prefs.autoBackupFrequency.label}", style = MaterialTheme.typography.bodySmall)
                    Text("Endpoint: ${prefs.serverBaseUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MatrixNeonButton(
                            text = "Sync Now",
                            icon = Icons.Default.Sync,
                            isLoading = uiState.isBusy,
                            onClick = viewModel::syncNow,
                            modifier = Modifier.weight(1f)
                        )
                        MatrixOutlinedButton(
                            text = "Restore",
                            icon = Icons.Default.Restore,
                            onClick = onOpenBackupRestore,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MatrixOutlinedButton(
                        text = "Configure Railway Server URL",
                        icon = Icons.Default.CloudQueue,
                        onClick = { showServerDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                MatrixSectionHeader(title = "ABOUT APP")
                Spacer(modifier = Modifier.height(8.dp))
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("My File Manager v1.0.0", style = MaterialTheme.typography.titleMedium, color = NeonGreen)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Personal File & Multi-Format Archive Manager (ZIP, RAR, 7Z, TAR, GZIP, BZIP2, XZ, ISO) with AndroidKeyStore AES-GCM token protection, Room offline sync, Railway PostgreSQL metadata isolation, and S3 encrypted cloud backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showChangePassDialog) {
        ChangePasswordDialog(
            onConfirm = { cur, newP, confP ->
                showChangePassDialog = false
                viewModel.changePassword(cur, newP, confP)
            },
            onDismiss = { showChangePassDialog = false }
        )
    }

    if (showServerDialog) {
        var urlInput by remember(prefs.serverBaseUrl) { mutableStateOf(prefs.serverBaseUrl) }
        AlertDialog(
            onDismissRequest = { showServerDialog = false },
            containerColor = MatrixSurface,
            title = { Text("Railway Server Endpoint", color = NeonGreen) },
            text = {
                MatrixTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = "Backend Base URL"
                )
            },
            confirmButton = {
                MatrixNeonButton(
                    text = "Save & Test",
                    onClick = {
                        showServerDialog = false
                        viewModel.saveServerUrl(urlInput)
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showServerDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    onConfirm: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatrixSurface,
        title = { Text("Change Password", color = NeonGreen) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MatrixTextField(
                    value = currentPass,
                    onValueChange = { currentPass = it },
                    label = "Current Password",
                    visualTransformation = PasswordVisualTransformation()
                )
                MatrixTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = "New Password",
                    visualTransformation = PasswordVisualTransformation()
                )
                MatrixTextField(
                    value = confirmPass,
                    onValueChange = { confirmPass = it },
                    label = "Confirm New Password",
                    visualTransformation = PasswordVisualTransformation()
                )
            }
        },
        confirmButton = {
            MatrixNeonButton(
                text = "Update",
                onClick = { onConfirm(currentPass, newPass, confirmPass) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

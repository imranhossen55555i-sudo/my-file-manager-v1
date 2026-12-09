package com.example.ui.backup

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AutoBackupFrequency
import com.example.ui.components.MatrixEmptyState
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixSectionHeader
import com.example.ui.components.MatrixStatusChip
import com.example.ui.components.MatrixTextField
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.MatrixAmber
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.NeonGreen

@Composable
fun BackupScreen(
    viewModel: BackupViewModel,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.refreshFromCloud()
    }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("CLOUD BACKUP & SYNC", style = MaterialTheme.typography.headlineMedium, color = NeonGreen)
                        Text(
                            text = "PostgreSQL Metadata + Encrypted S3 Vault",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = viewModel::refreshFromCloud) {
                        Icon(Icons.Default.Sync, contentDescription = "Sync Now", tint = NeonGreen)
                    }
                }
            }

            if (state.isWorking) {
                item {
                    LinearProgressIndicator(color = NeonGreen, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MatrixErrorRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, MatrixErrorRed, RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = state.errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MatrixErrorRed,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            if (!state.statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = NeonGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, NeonGreen, RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = state.statusMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonGreen,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            item {
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("MANUAL & SCHEDULED BACKUP", style = MaterialTheme.typography.labelLarge, color = NeonGreen)
                        MatrixStatusChip(
                            label = if (state.pendingSyncCount == 0) "SYNCED" else "${state.pendingSyncCount} PENDING",
                            color = if (state.pendingSyncCount == 0) NeonGreen else MatrixAmber
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MatrixTextField(
                        value = state.backupName,
                        onValueChange = viewModel::updateBackupName,
                        label = "Backup Snapshot Name",
                        testTag = "backup_name_input"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (state.stagedPaths.isEmpty()) "Scope: Entire Vault (All Folders)" else "Scope: ${state.stagedPaths.size} selected item(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { viewModel.updateEncryptBackup(!state.encryptBackup) }
                    ) {
                        Checkbox(
                            checked = state.encryptBackup,
                            onCheckedChange = viewModel::updateEncryptBackup,
                            colors = CheckboxDefaults.colors(checkedColor = NeonGreen, checkmarkColor = MatrixBlack)
                        )
                        Text("Server-Side Encrypted S3 Storage", style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    MatrixNeonButton(
                        text = "BACKUP NOW",
                        icon = Icons.Default.CloudUpload,
                        isLoading = state.isWorking,
                        onClick = viewModel::startManualBackup,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_backup_button"
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Text("Automatic Backup Schedule", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AutoBackupFrequency.entries) { freq ->
                            FilterChip(
                                selected = prefs.autoBackupFrequency == freq,
                                onClick = { viewModel.setBackupSchedule(freq) },
                                label = { Text(freq.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonGreen,
                                    selectedLabelColor = MatrixBlack
                                )
                            )
                        }
                    }
                }
            }

            item {
                MatrixSectionHeader(
                    title = "BACKUP HISTORY",
                    subtitle = "Restore snapshots or remove old cloud archives"
                )
            }

            if (state.backups.isEmpty()) {
                item {
                    MatrixEmptyState(
                        icon = Icons.Default.CloudDone,
                        title = "No Backups Recorded",
                        subtitle = "Tap BACKUP NOW to snapshot your Vault and upload it to encrypted S3 storage."
                    )
                }
            } else {
                items(state.backups, key = { it.id }) { rec ->
                    MatrixGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (rec.status == "COMPLETED") NeonGreen.copy(alpha = 0.55f) else MatrixAmber.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.backupName, style = MaterialTheme.typography.titleMedium, color = NeonGreen)
                                Text(
                                    text = "${rec.backupType} • ${formatBytes(rec.sizeBytes)} • ${rec.fileCount} files",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = formatTimestamp(rec.createdAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            MatrixStatusChip(
                                label = rec.status,
                                color = if (rec.status == "COMPLETED") NeonGreen else MatrixAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MatrixOutlinedButton(
                                text = "Restore",
                                icon = Icons.Default.Restore,
                                onClick = { viewModel.restoreBackup(rec) },
                                modifier = Modifier.weight(1f)
                            )
                            MatrixOutlinedButton(
                                text = "Delete",
                                icon = Icons.Default.Delete,
                                borderColor = MatrixErrorRed,
                                contentColor = MatrixErrorRed,
                                onClick = { viewModel.deleteBackup(rec) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

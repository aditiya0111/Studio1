package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUpdateUiState
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.MintVerified

@Composable
fun AppUpdateBanner(
    updateState: AppUpdateUiState,
    onStartUpdate: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (updateState) {
        is AppUpdateUiState.DownloadedReadyToInstall -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("update_ready_banner"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                border = BorderStroke(1.dp, MintVerified.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = HookLensIcons.DownloadDone,
                        contentDescription = null,
                        tint = MintVerified,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pembaruan Siap Dipasang",
                            style = MaterialTheme.typography.titleSmall,
                            color = MintVerified
                        )
                        Text(
                            text = "Mulai ulang untuk menerapkan versi terbaru.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = onInstallDownloaded,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintVerified,
                            contentColor = Color(0xFF061611)
                        ),
                        modifier = Modifier.testTag("install_update_button")
                    ) {
                        Text("Pasang", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        is AppUpdateUiState.Downloading -> {
            Surface(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = CyanPulse
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Mengunduh pembaruan aplikasi otomatis...",
                        style = MaterialTheme.typography.bodySmall,
                        color = CyanPulse
                    )
                }
            }
        }

        is AppUpdateUiState.Available -> {
            if (!updateState.isMandatory) {
                Surface(
                    modifier = modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("update_available_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, ElectricLime.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ElectricLime.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = HookLensIcons.SystemUpdate,
                                contentDescription = null,
                                tint = ElectricLime,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Update Tersedia v${updateState.versionName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricLime,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = updateState.releaseNotes.ifBlank { "Perbaikan performa dan fitur terbaru." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2
                            )
                        }
                        TextButton(
                            onClick = onStartUpdate,
                            modifier = Modifier.testTag("update_now_button")
                        ) {
                            Text("Update", color = ElectricLime, style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tutup notifikasi pembaruan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        else -> Unit
    }
}

@Composable
fun MandatoryUpdateDialog(
    versionName: String,
    releaseNotes: String,
    onUpdateClicked: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Mandatory update cannot be dismissed */ },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = HookLensIcons.SystemUpdate,
                contentDescription = null,
                tint = ElectricLime,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Pembaruan Wajib Tersedia",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Versi terbaru v$versionName telah dirilis agar analisa AI, kuota Google, dan ekspor MP3 tetap berjalan optimal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateClicked,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricLime,
                    contentColor = Color(0xFF0B0D12)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("mandatory_update_button")
            ) {
                Text("Perbarui Sekarang", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

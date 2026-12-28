package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.UserApiKeyUiState
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CoralSignal
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.MintVerified

@Composable
fun ApiKeyStatusBanner(
    apiKeyState: UserApiKeyUiState,
    onOpenKeyDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (apiKeyState.hasKey) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenKeyDialog)
                .testTag("api_key_active_banner"),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MintVerified.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MintVerified,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kuota AI Pribadi Aktif",
                        style = MaterialTheme.typography.labelLarge,
                        color = MintVerified
                    )
                    Text(
                        text = "Gemini Key: ${apiKeyState.maskedKey} • Tersimpan terenkripsi di perangkat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Ubah",
                    style = MaterialTheme.typography.labelMedium,
                    color = MintVerified
                )
            }
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenKeyDialog)
                .testTag("api_key_missing_banner"),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF2E2208),
            border = BorderStroke(1.dp, AmberCaution.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmberCaution.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = HookLensIcons.Key,
                        contentDescription = null,
                        tint = AmberCaution,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pasang Gemini API Key Pribadi",
                        style = MaterialTheme.typography.titleSmall,
                        color = AmberCaution
                    )
                    Text(
                        text = "Analisa foto menggunakan kuota AI akun Google Anda sendiri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Atur",
                    style = MaterialTheme.typography.labelLarge,
                    color = ElectricLime
                )
            }
        }
    }
}

@Composable
fun PersonalApiKeyDialog(
    apiKeyState: UserApiKeyUiState,
    onDismiss: () -> Unit,
    onSaveAndVerify: (String) -> Unit,
    onClearKey: () -> Unit
) {
    val context = LocalContext.current
    var keyInput by remember { mutableStateOf("") }
    var showText by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!apiKeyState.isVerifying) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = HookLensIcons.Key,
                contentDescription = null,
                tint = ElectricLime,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Gemini API Key Pribadi",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan Gemini API key pribadi agar seluruh analisa foto memakai kuota AI akun Anda sendiri.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (apiKeyState.hasKey) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tersimpan: ${apiKeyState.maskedKey}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MintVerified
                            )
                            IconButton(
                                onClick = onClearKey,
                                enabled = !apiKeyState.isVerifying,
                                modifier = Modifier.testTag("clear_api_key_button")
                            ) {
                                Icon(
                                    imageVector = HookLensIcons.DeleteOutline,
                                    contentDescription = "Hapus API key tersimpan",
                                    tint = CoralSignal,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(if (apiKeyState.hasKey) "Ganti API Key Baru" else "Paste API Key Gemini") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showText) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showText = !showText }) {
                            Icon(
                                imageVector = if (showText) HookLensIcons.VisibilityOff else HookLensIcons.Visibility,
                                contentDescription = if (showText) "Sembunyikan key" else "Tampilkan key"
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricLime,
                        focusedLabelColor = ElectricLime
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )

                if (apiKeyState.errorMessage != null) {
                    Text(
                        text = apiKeyState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralSignal
                    )
                }

                TextButton(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://aistudio.google.com/apikey")
                        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.testTag("get_api_key_link")
                ) {
                    Text("Ambil API Key di Google AI Studio", color = CyanPulse)
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = HookLensIcons.OpenInNew,
                        contentDescription = null,
                        tint = CyanPulse,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MintVerified,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Key dienkripsi di perangkat ini dan tidak pernah disimpan di server.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !apiKeyState.isVerifying
            ) {
                Text("Batal")
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveAndVerify(keyInput.trim()) },
                enabled = keyInput.trim().isNotEmpty() && !apiKeyState.isVerifying,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricLime,
                    contentColor = Color(0xFF0B0D12)
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_api_key_button")
            ) {
                if (apiKeyState.isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF0B0D12)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Verifikasi...")
                } else {
                    Text("Simpan & Cek")
                }
            }
        }
    )
}

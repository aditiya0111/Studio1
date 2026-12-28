package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.data.model.AppUpdateUiState
import com.example.data.model.DEFAULT_DAILY_QUOTA
import com.example.data.model.Mp3ExportState
import com.example.data.model.UserApiKeyUiState
import com.example.data.model.UserQuotaProfile
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CoralSignal
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.MintVerified
import kotlin.math.sin

@Composable
fun HookLensTopBar(
    profile: UserQuotaProfile?,
    userPhotoUrl: String?,
    onOpenAccountSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remaining = profile?.remainingToday() ?: DEFAULT_DAILY_QUOTA
    val limit = profile?.limitInt() ?: DEFAULT_DAILY_QUOTA
    val pillColor = when {
        remaining <= 0 -> CoralSignal
        remaining <= 1 -> AmberCaution
        else -> ElectricLime
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = HookLensIcons.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "HookLens",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "AFFILIATE STUDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            // Quota Pill with safe 48.dp touch target
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenAccountSheet)
                    .background(pillColor.copy(alpha = 0.14f))
                    .border(1.dp, pillColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("quota_pill_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = HookLensIcons.Bolt,
                        contentDescription = null,
                        tint = pillColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$remaining/$limit Kuota",
                        style = MaterialTheme.typography.labelMedium,
                        color = pillColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            IconButton(
                onClick = onOpenAccountSheet,
                modifier = Modifier.testTag("account_avatar_button")
            ) {
                if (!userPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userPhotoUrl,
                        contentDescription = "Profil akun Google",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "Profil akun Google",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuotaAccountBottomSheet(
    displayName: String,
    email: String,
    photoUrl: String?,
    profile: UserQuotaProfile?,
    apiKeyState: UserApiKeyUiState,
    updateState: AppUpdateUiState,
    onManageApiKey: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onTriggerUpdate: () -> Unit,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit
) {
    val used = profile?.effectiveUsedToday() ?: 0
    val limit = profile?.limitInt() ?: DEFAULT_DAILY_QUOTA
    val remaining = (limit - used).coerceAtLeast(0)
    val total = profile?.totalAnalyses?.toInt() ?: 0
    val progress = (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!photoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = photoUrl,
                        contentDescription = "Foto profil Google",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ElectricLime.copy(alpha = 0.7f), CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = ElectricLime,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Kreator Affiliate" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = HookLensIcons.VerifiedUser,
                            contentDescription = null,
                            tint = MintVerified,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Kuota terikat ke akun Google ini",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintVerified
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kuota Analisa Hari Ini",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Sisa $remaining dari $limit",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (remaining > 0) ElectricLime else CoralSignal
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (remaining > 0) ElectricLime else CoralSignal,
                        trackColor = MaterialTheme.colorScheme.background,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Terpakai hari ini: $used analisa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Total: $total analisa",
                            style = MaterialTheme.typography.bodySmall,
                            color = CyanPulse
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Personal Gemini API Key (BYOK) Management Row
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    1.dp,
                    if (apiKeyState.hasKey) MintVerified.copy(alpha = 0.45f)
                    else AmberCaution.copy(alpha = 0.55f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = HookLensIcons.Key,
                        contentDescription = null,
                        tint = if (apiKeyState.hasKey) MintVerified else AmberCaution,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gemini API Key Pribadi",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (apiKeyState.hasKey) {
                                "Aktif • ${apiKeyState.maskedKey}"
                            } else {
                                "Belum dipasang • Wajib untuk analisa AI"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onManageApiKey,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (apiKeyState.hasKey) MintVerified.copy(alpha = 0.5f) else ElectricLime.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier.testTag("sheet_manage_api_key_button")
                    ) {
                        Text(
                            text = if (apiKeyState.hasKey) "Ubah" else "Atur",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (apiKeyState.hasKey) MintVerified else ElectricLime
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // App Version & Auto-Update Status
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = HookLensIcons.SystemUpdate,
                        contentDescription = null,
                        tint = when (updateState) {
                            is AppUpdateUiState.Available,
                            is AppUpdateUiState.DownloadedReadyToInstall -> ElectricLime
                            is AppUpdateUiState.Downloading -> CyanPulse
                            else -> MintVerified
                        },
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Versi ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val statusText = when (updateState) {
                            is AppUpdateUiState.Checking -> "Memeriksa pembaruan..."
                            is AppUpdateUiState.Downloading -> "Mengunduh update di latar belakang..."
                            is AppUpdateUiState.DownloadedReadyToInstall -> "Siap dipasang — tekan Pasang"
                            is AppUpdateUiState.Available -> "Tersedia versi ${updateState.versionName}"
                            is AppUpdateUiState.Error -> updateState.message
                            AppUpdateUiState.UpToDate -> "Auto-update aktif • Versi terbaru"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    when (updateState) {
                        is AppUpdateUiState.Available,
                        is AppUpdateUiState.DownloadedReadyToInstall -> {
                            Button(
                                onClick = onTriggerUpdate,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricLime,
                                    contentColor = Color(0xFF0B0D12)
                                ),
                                modifier = Modifier.testTag("sheet_update_now_button")
                            ) {
                                Text(
                                    text = if (updateState is AppUpdateUiState.DownloadedReadyToInstall) "Pasang" else "Update",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        else -> {
                            OutlinedButton(
                                onClick = onCheckForUpdate,
                                enabled = updateState !is AppUpdateUiState.Checking &&
                                    updateState !is AppUpdateUiState.Downloading,
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.testTag("check_update_button")
                            ) {
                                Text("Cek", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(16.dp))

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                border = BorderStroke(1.dp, CoralSignal.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralSignal)
            ) {
                Icon(
                    imageVector = HookLensIcons.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Keluar / Ganti Akun Google")
            }
        }
    }
}

@Composable
fun ScoreGauge(
    score: Int,
    label: String,
    accentColor: Color,
    size: Dp = 68.dp,
    modifier: Modifier = Modifier
) {
    val clamped = score.coerceIn(0, 100)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val strokeWidth = 6.dp.toPx()
                val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = Color(0xFF232A3E),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (clamped / 100f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun WaveformVisualizer(
    isAnimating: Boolean,
    accentColor: Color = ElectricLime,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "waveform")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Canvas(modifier = modifier.height(28.dp)) {
        val bars = 26
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2f)
        for (i in 0 until bars) {
            val base = 0.25f + 0.35f * kotlin.math.abs(sin(i * 0.7f))
            val dynamic = if (isAnimating) {
                0.2f + 0.75f * kotlin.math.abs(sin(phase + i * 0.45f))
            } else {
                base
            }
            val barH = (size.height * dynamic).coerceAtLeast(4f)
            val top = (size.height - barH) / 2f
            drawRoundRect(
                color = if (isAnimating) accentColor else accentColor.copy(alpha = 0.4f),
                topLeft = Offset(i * (barWidth + gap), top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun Mp3OnlyExportCard(
    mp3State: Mp3ExportState,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onDownloadMp3: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MintVerified.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = HookLensIcons.AudioFile,
                        contentDescription = null,
                        tint = MintVerified,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Audio Voiceover (MP3)",
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MintVerified,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Hanya MP3",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintVerified
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Unduhan hanya tersedia dalam format audio MP3.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPlayToggle,
                    enabled = mp3State !is Mp3ExportState.Generating,
                    modifier = Modifier.testTag("mp3_play_button")
                ) {
                    if (mp3State is Mp3ExportState.Generating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = ElectricLime
                        )
                    } else {
                        Icon(
                            imageVector = if (isPlaying) HookLensIcons.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Jeda audio MP3" else "Putar pratinjau MP3",
                            tint = ElectricLime
                        )
                    }
                }

                WaveformVisualizer(
                    isAnimating = isPlaying,
                    accentColor = MintVerified,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(8.dp))

                val metaText = when (mp3State) {
                    is Mp3ExportState.Ready -> "${mp3State.durationSeconds}d • ${mp3State.sizeKb}KB"
                    is Mp3ExportState.Generating -> "Proses..."
                    else -> "MP3"
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            if (mp3State is Mp3ExportState.Ready && mp3State.isSavedToDownloads) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MintVerified,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Tersimpan: ${mp3State.savedLocationLabel ?: mp3State.filename}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MintVerified,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (mp3State is Mp3ExportState.Error) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = mp3State.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = CoralSignal
                )
            }

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onDownloadMp3,
                enabled = mp3State !is Mp3ExportState.Generating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("download_mp3_button"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintVerified,
                    contentColor = Color(0xFF061611)
                )
            ) {
                if (mp3State is Mp3ExportState.Generating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF061611)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Mengonversi ke MP3...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = HookLensIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (mp3State is Mp3ExportState.Ready && mp3State.isSavedToDownloads) {
                            "Unduh Ulang File MP3"
                        } else {
                            "Unduh Audio MP3 Saja"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

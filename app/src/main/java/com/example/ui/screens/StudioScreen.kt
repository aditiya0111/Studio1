package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AnalysisRunState
import com.example.data.model.DEFAULT_DAILY_QUOTA
import com.example.data.model.Mp3ExportState
import com.example.data.model.ProductAnalysis
import com.example.data.model.UserApiKeyUiState
import com.example.data.model.UserQuotaProfile
import com.example.ui.components.ApiKeyStatusBanner
import com.example.ui.components.HookLensIcons
import com.example.ui.components.Mp3OnlyExportCard
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CoralSignal
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.MintVerified

@Composable
fun StudioScreen(
    profile: UserQuotaProfile?,
    apiKeyState: UserApiKeyUiState,
    selectedPhotoUri: Uri?,
    useSamplePhoto: Boolean,
    productHint: String,
    analysisRunState: AnalysisRunState,
    activeAnalysis: ProductAnalysis?,
    mp3State: Mp3ExportState,
    isPlayingMp3: Boolean,
    onOpenApiKeyDialog: () -> Unit,
    onPhotoSelected: (Uri) -> Unit,
    onUseSamplePhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onProductHintChanged: (String) -> Unit,
    onAnalyzeClicked: () -> Unit,
    onStartNewAnalysis: () -> Unit,
    onOpenDemoClicked: () -> Unit,
    onPlayMp3Toggle: () -> Unit,
    onDownloadMp3: () -> Unit,
    onCopiedNotice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPhotoSelected(uri)
    }

    val remaining = profile?.remainingToday() ?: DEFAULT_DAILY_QUOTA
    val limit = profile?.limitInt() ?: DEFAULT_DAILY_QUOTA
    val isAnalyzing = analysisRunState is AnalysisRunState.Analyzing

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeAnalysis == null) {
                ApiKeyStatusBanner(
                    apiKeyState = apiKeyState,
                    onOpenKeyDialog = onOpenApiKeyDialog
                )

                if (remaining <= 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, CoralSignal.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = HookLensIcons.WarningAmber,
                                contentDescription = null,
                                tint = CoralSignal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Kuota hari ini habis ($limit/$limit). Reset besok.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralSignal
                            )
                        }
                    }
                }

                // Step 1: Upload Photo
                val hasPhoto = selectedPhotoUri != null || useSamplePhoto
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (hasPhoto) 1.5.dp else 1.dp,
                        color = if (hasPhoto) ElectricLime.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (hasPhoto) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                        ) {
                            AsyncImage(
                                model = if (useSamplePhoto) R.drawable.img_sample_product else selectedPhotoUri,
                                contentDescription = "Foto produk yang akan dianalisa",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0x990B0D12))
                                        )
                                    )
                            )
                            IconButton(
                                onClick = onClearPhoto,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .testTag("clear_photo_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xCC0B0D12)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Hapus foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = HookLensIcons.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = ElectricLime,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Ganti Foto", color = ElectricLime)
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 24.dp, vertical = 32.dp)
                                .testTag("pick_photo_card"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .border(1.dp, ElectricLime.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = HookLensIcons.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = ElectricLime,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Pilih Foto Produk",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Ketuk untuk unggah foto dari galeri.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = onUseSamplePhoto,
                                border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CyanPulse),
                                modifier = Modifier.testTag("use_sample_photo_button")
                            ) {
                                Icon(
                                    imageVector = HookLensIcons.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Coba Foto Contoh")
                            }
                        }
                    }
                }

                // Step 2: Optional short hint
                OutlinedTextField(
                    value = productHint,
                    onValueChange = onProductHintChanged,
                    label = { Text("Nama / Harga Produk (Opsional)") },
                    placeholder = { Text("Contoh: Serum wajah Rp 69rb") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricLime,
                        focusedLabelColor = ElectricLime,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_hint_input")
                )

                AnimatedVisibility(visible = isAnalyzing) {
                    val analyzing = analysisRunState as? AnalysisRunState.Analyzing
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, ElectricLime.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ElectricLime
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = analyzing?.label ?: "Menganalisa...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricLime
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { ((analyzing?.stepIndex ?: 0) + 1) / 3f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = ElectricLime,
                                trackColor = MaterialTheme.colorScheme.background
                            )
                        }
                    }
                }

                if (analysisRunState is AnalysisRunState.Error) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, CoralSignal.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = HookLensIcons.ErrorOutline,
                                contentDescription = null,
                                tint = CoralSignal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = analysisRunState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralSignal
                            )
                        }
                    }
                }

                // Step 3: Primary CTA
                Button(
                    onClick = {
                        if (!apiKeyState.hasKey) onOpenApiKeyDialog() else onAnalyzeClicked()
                    },
                    enabled = !isAnalyzing && (!apiKeyState.hasKey || (hasPhoto && remaining > 0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("analyze_photo_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = Color(0xFF0B0D12),
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Icon(
                        imageVector = HookLensIcons.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isAnalyzing -> "Menganalisa..."
                            !apiKeyState.hasKey -> "Pasang API Key & Analisa"
                            else -> "Analisa Foto Produk"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                SimpleAnalysisResult(
                    analysis = activeAnalysis,
                    selectedPhotoUri = selectedPhotoUri,
                    useSamplePhoto = useSamplePhoto,
                    mp3State = mp3State,
                    isPlayingMp3 = isPlayingMp3,
                    onOpenDemoClicked = onOpenDemoClicked,
                    onStartNewAnalysis = onStartNewAnalysis,
                    onPlayMp3Toggle = onPlayMp3Toggle,
                    onDownloadMp3 = onDownloadMp3,
                    onCopy = { label, text ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
                        onCopiedNotice("$label disalin!")
                    }
                )
            }
        }
    }
}

@Composable
private fun SimpleAnalysisResult(
    analysis: ProductAnalysis,
    selectedPhotoUri: Uri?,
    useSamplePhoto: Boolean,
    mp3State: Mp3ExportState,
    isPlayingMp3: Boolean,
    onOpenDemoClicked: () -> Unit,
    onStartNewAnalysis: () -> Unit,
    onPlayMp3Toggle: () -> Unit,
    onDownloadMp3: () -> Unit,
    onCopy: (label: String, text: String) -> Unit
) {
    var resultTab by remember(analysis.id) { mutableIntStateOf(0) }
    val tabTitles = listOf("Hook & CTR", "Masalah", "MP3")

    // Compact summary card
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedPhotoUri != null || useSamplePhoto) {
                    AsyncImage(
                        model = if (useSamplePhoto) R.drawable.img_sample_product else selectedPhotoUri,
                        contentDescription = analysis.productName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = analysis.productName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = analysis.category,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onStartNewAnalysis,
                    modifier = Modifier.testTag("new_analysis_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Analisa foto baru",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Lightweight score badges (no heavy multi-canvas overhead)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactScoreBadge("Visual", analysis.visualScore.toInt(), ElectricLime, Modifier.weight(1f))
                CompactScoreBadge("Cahaya", analysis.lightingScore.toInt(), CyanPulse, Modifier.weight(1f))
                CompactScoreBadge("Komposisi", analysis.compositionScore.toInt(), MintVerified, Modifier.weight(1f))
                CompactScoreBadge("Trust", analysis.trustScore.toInt(), AmberCaution, Modifier.weight(1f))
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onOpenDemoClicked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_demo_preview_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricLime,
                    contentColor = Color(0xFF0B0D12)
                )
            ) {
                Icon(
                    imageVector = HookLensIcons.PlayCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Putar Video Demo", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    // Simple 3-pill section switcher
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabTitles.forEachIndexed { idx, label ->
            val selected = resultTab == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    )
                    .clickable { resultTab = idx }
                    .testTag("result_tab_$idx"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) ElectricLime else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }

    when (resultTab) {
        0 -> {
            // CTR Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = HookLensIcons.TrendingUp,
                                contentDescription = null,
                                tint = CyanPulse,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Potensi CTR: ${analysis.ctrPotential}", style = MaterialTheme.typography.titleSmall, color = CyanPulse)
                        }
                        IconButton(onClick = { onCopy("CTR & CTA", "${analysis.ctrHeadline} — ${analysis.ctaButtonText}") }) {
                            Icon(
                                imageVector = HookLensIcons.ContentCopy,
                                contentDescription = "Salin CTR & CTA",
                                tint = CyanPulse,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = analysis.ctrHeadline,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(8.dp), color = ElectricLime) {
                        Text(
                            text = "CTA: ${analysis.ctaButtonText}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF0B0D12),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Hooks Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("3 Hook Utama", style = MaterialTheme.typography.titleSmall, color = ElectricLime)
                    Spacer(Modifier.height(8.dp))
                    analysis.hooks.forEachIndexed { index, hook ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${index + 1}.", style = MaterialTheme.typography.labelLarge, color = ElectricLime)
                            Spacer(Modifier.width(8.dp))
                            Text(hook, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onCopy("Hook #${index + 1}", hook) }) {
                                Icon(
                                    imageVector = HookLensIcons.ContentCopy,
                                    contentDescription = "Salin hook ${index + 1}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        1 -> {
            // Problem & Solution stacked cleanly for easy reading
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, CoralSignal.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HookLensIcons.WarningAmber, contentDescription = null, tint = CoralSignal, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Masalah Pembeli", style = MaterialTheme.typography.titleSmall, color = CoralSignal)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(analysis.problemStatement, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MintVerified.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HookLensIcons.Lightbulb, contentDescription = null, tint = MintVerified, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Solusi Produk", style = MaterialTheme.typography.titleSmall, color = MintVerified)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(analysis.solutionStatement, style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (analysis.visualHighlights.isNotEmpty() || analysis.visualSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Catatan Visual", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = analysis.visualSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (analysis.visualHighlights.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            analysis.visualHighlights.forEach { tip ->
                                Row(
                                    modifier = Modifier.padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MintVerified,
                                        modifier = Modifier.padding(top = 2.dp).size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(tip, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        else -> {
            // Voiceover script + MP3-only export
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Naskah Voiceover", style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { onCopy("Naskah Voiceover", analysis.voiceoverScript) }) {
                            Icon(
                                imageVector = HookLensIcons.ContentCopy,
                                contentDescription = "Salin naskah voiceover",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = analysis.voiceoverScript,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Mp3OnlyExportCard(
                mp3State = mp3State,
                isPlaying = isPlayingMp3,
                onPlayToggle = onPlayMp3Toggle,
                onDownloadMp3 = onDownloadMp3
            )
        }
    }
}

@Composable
private fun CompactScoreBadge(
    label: String,
    score: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${score.coerceIn(0, 100)}",
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

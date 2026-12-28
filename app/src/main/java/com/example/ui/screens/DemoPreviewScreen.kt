package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Mp3ExportState
import com.example.data.model.ProductAnalysis
import com.example.data.model.buildDemoScenes
import com.example.ui.components.HookLensIcons
import com.example.ui.components.Mp3OnlyExportCard
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.CoralSignal
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.MintVerified
import kotlinx.coroutines.delay
import kotlin.math.sin

private const val TOTAL_DEMO_MS = 18_000L

@Composable
fun DemoPreviewScreen(
    activeAnalysis: ProductAnalysis?,
    selectedPhotoUri: Uri?,
    useSamplePhoto: Boolean,
    mp3State: Mp3ExportState,
    isPlayingMp3: Boolean,
    onGoToStudio: () -> Unit,
    onPlayMp3Toggle: () -> Unit,
    onDownloadMp3: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeAnalysis == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = ElectricLime,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Belum Ada Video Demonstrasi",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Analisa foto produk terlebih dahulu atau pilih hasil dari tab Riwayat untuk melihat efektivitas visual secara real-time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onGoToStudio,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricLime,
                            contentColor = Color(0xFF0B0D12)
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("demo_go_studio_button")
                    ) {
                        Icon(HookLensIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mulai Analisa Foto", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        return
    }

    val scenes = remember(activeAnalysis) { activeAnalysis.buildDemoScenes() }
    var elapsedMs by remember(activeAnalysis.id) { mutableLongStateOf(0L) }
    var isPlayingDemo by remember(activeAnalysis.id) { mutableStateOf(true) }
    var enhanceVisual by remember { mutableStateOf(true) }

    LaunchedEffect(isPlayingDemo, activeAnalysis.id) {
        while (isPlayingDemo) {
            delay(50L)
            elapsedMs = (elapsedMs + 50L).let { next ->
                if (next >= TOTAL_DEMO_MS) 0L else next
            }
        }
    }

    val progress = (elapsedMs.toFloat() / TOTAL_DEMO_MS.toFloat()).coerceIn(0f, 1f)
    val sceneIndex = scenes.indexOfFirst { elapsedMs in it.startMs until it.endMs }.takeIf { it >= 0 } ?: 0
    val currentScene = scenes[sceneIndex]

    val sceneAccent = when (sceneIndex) {
        0 -> ElectricLime
        1 -> CoralSignal
        2 -> MintVerified
        3 -> CyanPulse
        else -> ElectricLime
    }

    val kenBurnsScale by animateFloatAsState(
        targetValue = 1.03f + 0.14f * progress,
        animationSpec = tween(durationMillis = 120),
        label = "kenBurnsScale"
    )
    val kenBurnsPanX = sin(progress * Math.PI * 2.0).toFloat() * 14f

    val colorMatrix = remember(enhanceVisual, sceneIndex) {
        val m = ColorMatrix()
        if (!enhanceVisual) {
            m.setToSaturation(1.0f)
        } else {
            val sat = if (sceneIndex == 1) 0.75f else 1.22f
            m.setToSaturation(sat)
            val b = if (sceneIndex == 1) -8f else 18f
            val c = if (sceneIndex == 1) 1.02f else 1.12f
            val t = (-0.5f * c + 0.5f) * 255f + b
            m.timesAssign(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        m
    }

    val imageModel: Any = when {
        useSamplePhoto -> R.drawable.img_sample_product
        selectedPhotoUri != null -> selectedPhotoUri
        else -> R.drawable.img_sample_product
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header note: Real-time preview only, export MP3 only
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Video Demonstrasi Real-Time",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = activeAnalysis.productName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MintVerified,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Unduh MP3 Saja",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintVerified
                        )
                    }
                }
            }

            // 9:16 Live Kinetic Demo Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .align(Alignment.CenterHorizontally)
                    .aspectRatio(9f / 14.5f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF07090D))
                    .border(1.5.dp, sceneAccent.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                    .clickable { isPlayingDemo = !isPlayingDemo }
                    .testTag("demo_video_canvas")
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = "Pratinjau video demonstrasi produk ${activeAnalysis.productName}",
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                            translationX = kenBurnsPanX
                        }
                )

                // Dark vignette overlay for crisp kinetic copy legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0xAA0B0D12),
                                0.35f to Color.Transparent,
                                0.62f to Color(0x660B0D12),
                                1.0f to Color(0xEE0B0D12)
                            )
                        )
                )

                // Top segmented story progress bars
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        scenes.forEachIndexed { idx, scene ->
                            val segProgress = when {
                                idx < sceneIndex -> 1f
                                idx > sceneIndex -> 0f
                                else -> ((elapsedMs - scene.startMs).toFloat() /
                                    (scene.endMs - scene.startMs).toFloat()).coerceIn(0f, 1f)
                            }
                            LinearProgressIndicator(
                                progress = { segProgress },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = sceneAccent,
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xCC0B0D12),
                            border = BorderStroke(1.dp, sceneAccent.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isPlayingDemo) sceneAccent else Color.Gray)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = currentScene.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sceneAccent
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xCC0B0D12)
                        ) {
                            Text(
                                text = "CTR ${activeAnalysis.ctrPotential}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPulse,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Live Telemetry Bars on Proof Scene (#3)
                if (sceneIndex == 3) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xCC131722),
                        border = BorderStroke(1.dp, CyanPulse.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "EFEKTIVITAS VISUAL REAL-TIME",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPulse
                            )
                            MiniTelemetryBar("Visual", activeAnalysis.visualScore.toInt(), ElectricLime)
                            MiniTelemetryBar("Cahaya", activeAnalysis.lightingScore.toInt(), CyanPulse)
                            MiniTelemetryBar("Komposisi", activeAnalysis.compositionScore.toInt(), MintVerified)
                            MiniTelemetryBar("Kepercayaan", activeAnalysis.trustScore.toInt(), ElectricLime)
                        }
                    }
                }

                // Bottom kinetic caption + animated waveform
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    AnimatedContent(
                        targetState = currentScene,
                        transitionSpec = {
                            (fadeIn(tween(240)) + slideInVertically { it / 3 }) togetherWith
                                (fadeOut(tween(180)) + slideOutVertically { -it / 4 })
                        },
                        label = "demoCaption"
                    ) { scene ->
                        Column {
                            Text(
                                text = scene.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = sceneAccent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = scene.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                maxLines = 3
                            )
                        }
                    }

                    if (sceneIndex == 4) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElectricLime,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeAnalysis.ctaButtonText,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF0B0D12),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WaveformVisualizer(
                            isAnimating = isPlayingDemo || isPlayingMp3,
                            accentColor = sceneAccent,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${elapsedMs / 1000}s / ${TOTAL_DEMO_MS / 1000}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            // Playback controls + Scene Scrubber
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { isPlayingDemo = !isPlayingDemo },
                            modifier = Modifier.testTag("demo_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlayingDemo) HookLensIcons.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlayingDemo) "Jeda demo" else "Putar demo",
                                tint = ElectricLime
                            )
                        }
                        Slider(
                            value = elapsedMs.toFloat(),
                            onValueChange = { elapsedMs = it.toLong().coerceIn(0L, TOTAL_DEMO_MS) },
                            valueRange = 0f..TOTAL_DEMO_MS.toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricLime,
                                activeTrackColor = ElectricLime
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                elapsedMs = 0L
                                isPlayingDemo = true
                            },
                            modifier = Modifier.testTag("demo_replay_button")
                        ) {
                            Icon(
                                imageVector = HookLensIcons.Replay,
                                contentDescription = "Ulangi demonstrasi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !enhanceVisual,
                            onClick = { enhanceVisual = false },
                            label = { Text("Foto Asli") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = ElectricLime
                            )
                        )
                        FilterChip(
                            selected = enhanceVisual,
                            onClick = { enhanceVisual = true },
                            label = { Text("Cerahkan Produk") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = ElectricLime
                            )
                        )
                    }
                }
            }

            // ONLY MP3 download card (zero video export!)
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
private fun MiniTelemetryBar(
    label: String,
    score: Int,
    color: Color
) {
    val pct = (score.coerceIn(0, 100) / 100f)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
            Text("$score%", style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

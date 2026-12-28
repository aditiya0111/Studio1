package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val DEFAULT_DAILY_QUOTA = 5

fun currentUtcDateKey(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    return sdf.format(Date())
}

@Keep
@IgnoreExtraProperties
data class UserQuotaProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val dailyLimit: Long = DEFAULT_DAILY_QUOTA.toLong(),
    val usedToday: Long = 0L,
    val totalAnalyses: Long = 0L,
    val lastQuotaDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun effectiveUsedToday(today: String = currentUtcDateKey()): Int {
        return if (lastQuotaDate == today) usedToday.toInt().coerceAtLeast(0) else 0
    }

    fun remainingToday(today: String = currentUtcDateKey()): Int {
        return (dailyLimit.toInt() - effectiveUsedToday(today)).coerceAtLeast(0)
    }

    fun limitInt(): Int = dailyLimit.toInt().coerceAtLeast(1)
}

@Keep
@IgnoreExtraProperties
data class ProductAnalysis(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productName: String = "",
    val category: String = "",
    val visualScore: Long = 0L,
    val lightingScore: Long = 0L,
    val compositionScore: Long = 0L,
    val trustScore: Long = 0L,
    val ctrPotential: String = "",
    val visualSummary: String = "",
    val visualHighlights: List<String> = emptyList(),
    val targetAudience: String = "",
    val hooks: List<String> = emptyList(),
    val problemStatement: String = "",
    val solutionStatement: String = "",
    val ctrHeadline: String = "",
    val ctaButtonText: String = "",
    val voiceoverScript: String = "",
    val demoCaptions: List<String> = emptyList(),
    val mp3Filename: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class StudioTab(val label: String) {
    STUDIO("Analisa"),
    DEMO("Demo"),
    HISTORY("Riwayat")
}

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Success<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

sealed interface AnalysisRunState {
    data object Idle : AnalysisRunState
    data class Analyzing(val stepIndex: Int, val label: String) : AnalysisRunState
    data class Error(val message: String) : AnalysisRunState
}

sealed interface Mp3ExportState {
    data object Idle : Mp3ExportState
    data object Generating : Mp3ExportState
    data class Ready(
        val cachePath: String,
        val filename: String,
        val durationSeconds: Int,
        val sizeKb: Long,
        val isSavedToDownloads: Boolean = false,
        val savedLocationLabel: String? = null
    ) : Mp3ExportState
    data class Error(val message: String) : Mp3ExportState
}

@Keep
@IgnoreExtraProperties
data class AppVersionConfig(
    @DocumentId val id: String = "",
    val latestVersionCode: Long = 1L,
    val minSupportedVersionCode: Long = 1L,
    val latestVersionName: String = "",
    val releaseNotes: String = "",
    val playStoreUrl: String? = null,
)

sealed interface AppUpdateUiState {
    data object UpToDate : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class Available(
        val versionName: String,
        val releaseNotes: String,
        val isMandatory: Boolean,
        val isPlayInAppUpdateReady: Boolean,
        val playStoreUrl: String?
    ) : AppUpdateUiState
    data object Downloading : AppUpdateUiState
    data object DownloadedReadyToInstall : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

data class UserApiKeyUiState(
    val hasKey: Boolean = false,
    val maskedKey: String = "",
    val isVerifying: Boolean = false,
    val isVerified: Boolean = false,
    val errorMessage: String? = null
)

data class DemoScene(
    val tag: String,
    val title: String,
    val body: String,
    val startMs: Long,
    val endMs: Long,
)

fun ProductAnalysis.buildDemoScenes(): List<DemoScene> {
    val cap = demoCaptions
    val hookLine = hooks.firstOrNull() ?: cap.getOrNull(0) ?: productName
    val problemLine = cap.getOrNull(1) ?: problemStatement
    val solutionLine = cap.getOrNull(2) ?: solutionStatement
    val proofLine = cap.getOrNull(3) ?: "Skor visual $visualScore/100 • Potensi CTR $ctrPotential"
    val ctaLine = cap.getOrNull(4) ?: ctrHeadline

    return listOf(
        DemoScene("HOOK 3 DETIK", "Stop Scroll!", hookLine, 0L, 3500L),
        DemoScene("MASALAH", "Sering Mengalami Ini?", problemLine, 3500L, 7500L),
        DemoScene("SOLUSI", "Kenalkan $productName", solutionLine, 7500L, 11500L),
        DemoScene("BUKTI VISUAL", "Efektivitas $visualScore/100", proofLine, 11500L, 14500L),
        DemoScene("CTR & CTA", ctaButtonText, ctaLine, 14500L, 18000L),
    )
}

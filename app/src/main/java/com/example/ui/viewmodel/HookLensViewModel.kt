package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ai.AffiliateAiService
import com.example.data.model.AnalysisRunState
import com.example.data.model.AppVersionConfig
import com.example.data.model.Mp3ExportState
import com.example.data.model.ProductAnalysis
import com.example.data.model.StreamState
import com.example.data.model.StudioTab
import com.example.data.model.UserApiKeyUiState
import com.example.data.model.UserQuotaProfile
import com.example.data.repository.FirestoreRepository
import com.example.data.security.UserApiKeyStore
import com.example.media.Mp3VoiceoverExporter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "HookLensVM"

class HookLensViewModel(
    private val repository: FirestoreRepository,
    private val aiService: AffiliateAiService,
    private val apiKeyStore: UserApiKeyStore,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val userPhotoUrl: String?
) : ViewModel() {

    val profileState: StateFlow<StreamState<UserQuotaProfile?>> = repository.observeProfile(currentUserId)
        .map<UserQuotaProfile?, StreamState<UserQuotaProfile?>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing quota profile", root)
            emit(StreamState.Error(root.message ?: "Gagal memuat kuota pengguna."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = StreamState.Loading
        )

    val analysesState: StateFlow<StreamState<List<ProductAnalysis>>> = repository.observeAnalyses(currentUserId)
        .map<List<ProductAnalysis>, StreamState<List<ProductAnalysis>>> { StreamState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing analyses", root)
            emit(StreamState.Error(root.message ?: "Gagal memuat riwayat analisa."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = StreamState.Loading
        )

    val appVersionConfig: StateFlow<AppVersionConfig?> = repository.observeAppVersionConfig()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    private val _dismissedUpdateVersion = MutableStateFlow<String?>(null)
    val dismissedUpdateVersion: StateFlow<String?> = _dismissedUpdateVersion.asStateFlow()

    fun dismissUpdateBanner(versionKey: String) {
        _dismissedUpdateVersion.value = versionKey
    }

    private val _apiKeyState = MutableStateFlow(loadInitialApiKeyState())
    val apiKeyState: StateFlow<UserApiKeyUiState> = _apiKeyState.asStateFlow()

    private fun loadInitialApiKeyState(): UserApiKeyUiState {
        val stored = apiKeyStore.getKey(currentUserId)
        return if (!stored.isNullOrBlank()) {
            UserApiKeyUiState(
                hasKey = true,
                maskedKey = apiKeyStore.maskKey(stored),
                isVerified = true
            )
        } else {
            UserApiKeyUiState()
        }
    }

    fun saveAndVerifyApiKey(rawKey: String, onSuccess: () -> Unit = {}) {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            _apiKeyState.value = _apiKeyState.value.copy(
                errorMessage = "Masukkan API key terlebih dahulu."
            )
            return
        }
        viewModelScope.launch {
            _apiKeyState.value = _apiKeyState.value.copy(
                isVerifying = true,
                errorMessage = null
            )
            try {
                aiService.verifyApiKey(clean).fold(
                    onSuccess = {
                        val saved = apiKeyStore.saveKey(currentUserId, clean)
                        if (saved) {
                            _apiKeyState.value = UserApiKeyUiState(
                                hasKey = true,
                                maskedKey = apiKeyStore.maskKey(clean),
                                isVerifying = false,
                                isVerified = true,
                                errorMessage = null
                            )
                            _toastMessage.tryEmit("Gemini API key pribadi aktif!")
                            onSuccess()
                        } else {
                            _apiKeyState.value = _apiKeyState.value.copy(
                                isVerifying = false,
                                errorMessage = "Gagal mengenkripsi API key di perangkat."
                            )
                        }
                    },
                    onFailure = { err ->
                        _apiKeyState.value = _apiKeyState.value.copy(
                            isVerifying = false,
                            errorMessage = err.localizedMessage ?: "API key tidak valid."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun clearApiKey() {
        apiKeyStore.clearKey(currentUserId)
        _apiKeyState.value = UserApiKeyUiState()
        _toastMessage.tryEmit("API key pribadi dihapus.")
    }

    private val _selectedTab = MutableStateFlow(StudioTab.STUDIO)
    val selectedTab: StateFlow<StudioTab> = _selectedTab.asStateFlow()

    private val _selectedPhotoUri = MutableStateFlow<Uri?>(null)
    val selectedPhotoUri: StateFlow<Uri?> = _selectedPhotoUri.asStateFlow()

    private val _useSamplePhoto = MutableStateFlow(false)
    val useSamplePhoto: StateFlow<Boolean> = _useSamplePhoto.asStateFlow()

    private val _selectedBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedBitmap: StateFlow<Bitmap?> = _selectedBitmap.asStateFlow()

    private val _productHint = MutableStateFlow("")
    val productHint: StateFlow<String> = _productHint.asStateFlow()

    private val _analysisRunState = MutableStateFlow<AnalysisRunState>(AnalysisRunState.Idle)
    val analysisRunState: StateFlow<AnalysisRunState> = _analysisRunState.asStateFlow()

    private val _activeAnalysis = MutableStateFlow<ProductAnalysis?>(null)
    val activeAnalysis: StateFlow<ProductAnalysis?> = _activeAnalysis.asStateFlow()

    private val _mp3State = MutableStateFlow<Mp3ExportState>(Mp3ExportState.Idle)
    val mp3State: StateFlow<Mp3ExportState> = _mp3State.asStateFlow()

    private val _isPlayingMp3 = MutableStateFlow(false)
    val isPlayingMp3: StateFlow<Boolean> = _isPlayingMp3.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private var mediaPlayer: MediaPlayer? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = userPhotoUrl
            ).onFailure { e ->
                Log.w(TAG, "Failed ensuring user quota profile", e)
                _toastMessage.tryEmit("Gagal menyiapkan profil kuota: ${e.localizedMessage ?: "cek koneksi"}")
            }
        }
    }

    fun selectTab(tab: StudioTab) {
        _selectedTab.value = tab
    }

    fun updateProductHint(value: String) {
        _productHint.value = value.take(120)
    }

    fun onPhotoSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bitmap = decodeUriToBitmap(context.applicationContext, uri)
            if (bitmap != null) {
                _selectedPhotoUri.value = uri
                _useSamplePhoto.value = false
                _selectedBitmap.value = bitmap
                _analysisRunState.value = AnalysisRunState.Idle
            } else {
                _toastMessage.tryEmit("Foto gagal dibuka. Pilih gambar lain.")
            }
        }
    }

    fun loadSampleProductPhoto(context: Context) {
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeResource(context.applicationContext.resources, R.drawable.img_sample_product)
            }
            if (bitmap != null) {
                _selectedPhotoUri.value = null
                _useSamplePhoto.value = true
                _selectedBitmap.value = bitmap
                if (_productHint.value.isBlank()) {
                    _productHint.value = "Earbuds Wireless Ceramic Matte"
                }
                _analysisRunState.value = AnalysisRunState.Idle
            }
        }
    }

    fun clearSelectedPhoto() {
        _selectedPhotoUri.value = null
        _useSamplePhoto.value = false
        _selectedBitmap.value = null
        _analysisRunState.value = AnalysisRunState.Idle
    }

    fun openAnalysisFromHistory(analysis: ProductAnalysis) {
        stopMp3Playback()
        _activeAnalysis.value = analysis
        _mp3State.value = Mp3ExportState.Idle
        _selectedTab.value = StudioTab.STUDIO
    }

    fun openDemoForActive() {
        _selectedTab.value = StudioTab.DEMO
    }

    fun startNewAnalysis() {
        stopMp3Playback()
        _activeAnalysis.value = null
        _mp3State.value = Mp3ExportState.Idle
        _analysisRunState.value = AnalysisRunState.Idle
        _selectedTab.value = StudioTab.STUDIO
    }

    fun analyzeCurrentPhoto(onRequireApiKey: () -> Unit = {}) {
        val bitmap = _selectedBitmap.value
        if (bitmap == null) {
            _toastMessage.tryEmit("Pilih foto produk terlebih dahulu.")
            return
        }

        val userKey = apiKeyStore.getKey(currentUserId)
        if (userKey.isNullOrBlank()) {
            _toastMessage.tryEmit("Masukkan Gemini API key pribadi terlebih dahulu.")
            onRequireApiKey()
            return
        }

        val currentProfile = (profileState.value as? StreamState.Success)?.data
        if (currentProfile != null && currentProfile.remainingToday() <= 0) {
            _analysisRunState.value = AnalysisRunState.Error(
                "Kuota analisa harian Anda sudah habis (${currentProfile.limitInt()}/${currentProfile.limitInt()}). Kuota akan direset otomatis besok."
            )
            return
        }

        viewModelScope.launch {
            stopMp3Playback()
            _mp3State.value = Mp3ExportState.Idle
            _analysisRunState.value = AnalysisRunState.Analyzing(0, "Memindai kualitas visual produk...")
            try {
                val aiResult = aiService.analyzeProductPhoto(
                    apiKey = userKey,
                    bitmap = bitmap,
                    productHint = _productHint.value,
                    onProgress = { step, label ->
                        _analysisRunState.value = AnalysisRunState.Analyzing(step, label)
                    }
                )

                val savedResult = repository.consumeQuotaAndSaveAnalysis(aiResult)
                savedResult.fold(
                    onSuccess = { persisted ->
                        _activeAnalysis.value = persisted
                        _analysisRunState.value = AnalysisRunState.Idle
                        _toastMessage.tryEmit("Analisa selesai! Kuota harian berkurang 1.")
                    },
                    onFailure = { err ->
                        _analysisRunState.value = AnalysisRunState.Error(
                            err.localizedMessage ?: "Analisa berhasil, tetapi gagal menyimpan kuota."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Product photo analysis failed", e)
                _analysisRunState.value = AnalysisRunState.Error(
                    e.localizedMessage ?: "Gagal menganalisa foto produk. Periksa koneksi internet dan coba lagi."
                )
            }
        }
    }

    fun generateAndSaveMp3(
        context: Context,
        onNeedSafSave: (suggestedName: String, cachedFile: File) -> Unit
    ) {
        val analysis = _activeAnalysis.value ?: return
        val existingReady = _mp3State.value as? Mp3ExportState.Ready
        if (existingReady != null && File(existingReady.cachePath).exists()) {
            saveExistingMp3ToDownloads(context, existingReady, analysis.id, onNeedSafSave)
            return
        }

        viewModelScope.launch {
            stopMp3Playback()
            _mp3State.value = Mp3ExportState.Generating
            try {
                val generated = Mp3VoiceoverExporter.generateVoiceoverMp3(
                    context = context,
                    script = analysis.voiceoverScript,
                    productName = analysis.productName
                )
                val ready = Mp3ExportState.Ready(
                    cachePath = generated.file.absolutePath,
                    filename = generated.filename,
                    durationSeconds = generated.durationSeconds,
                    sizeKb = generated.sizeKb
                )
                _mp3State.value = ready
                saveExistingMp3ToDownloads(context, ready, analysis.id, onNeedSafSave)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MP3 voiceover export failed", e)
                _mp3State.value = Mp3ExportState.Error(
                    e.localizedMessage ?: "Gagal membuat file audio MP3."
                )
            }
        }
    }

    private fun saveExistingMp3ToDownloads(
        context: Context,
        ready: Mp3ExportState.Ready,
        analysisId: String,
        onNeedSafSave: (suggestedName: String, cachedFile: File) -> Unit
    ) {
        viewModelScope.launch {
            val file = File(ready.cachePath)
            val result = Mp3VoiceoverExporter.saveMp3ToDownloads(context, file, ready.filename)
            result.fold(
                onSuccess = { location ->
                    _mp3State.value = ready.copy(
                        isSavedToDownloads = true,
                        savedLocationLabel = location
                    )
                    if (analysisId.isNotBlank()) {
                        repository.updateMp3Filename(analysisId, ready.filename)
                    }
                    _toastMessage.tryEmit("Audio MP3 tersimpan di $location")
                },
                onFailure = { err ->
                    if (err.message == "SAF_REQUIRED") {
                        onNeedSafSave(ready.filename, file)
                    } else {
                        _toastMessage.tryEmit("MP3 siap diputar, gagal simpan otomatis: ${err.localizedMessage}")
                    }
                }
            )
        }
    }

    fun finishSafMp3Save(context: Context, sourceFile: File, targetUri: Uri) {
        val ready = _mp3State.value as? Mp3ExportState.Ready ?: return
        val analysisId = _activeAnalysis.value?.id.orEmpty()
        viewModelScope.launch {
            Mp3VoiceoverExporter.copyMp3ToUri(context, sourceFile, targetUri).fold(
                onSuccess = { label ->
                    _mp3State.value = ready.copy(
                        isSavedToDownloads = true,
                        savedLocationLabel = label
                    )
                    if (analysisId.isNotBlank()) {
                        repository.updateMp3Filename(analysisId, ready.filename)
                    }
                    _toastMessage.tryEmit("File MP3 berhasil disimpan!")
                },
                onFailure = { err ->
                    _toastMessage.tryEmit("Gagal menyimpan MP3: ${err.localizedMessage}")
                }
            )
        }
    }

    fun togglePreviewMp3Playback(context: Context) {
        if (_isPlayingMp3.value) {
            stopMp3Playback()
            return
        }
        val ready = _mp3State.value as? Mp3ExportState.Ready
        if (ready != null && File(ready.cachePath).exists()) {
            playMp3File(File(ready.cachePath))
            return
        }
        // Generate preview MP3 without auto-saving if user tapped play first
        val analysis = _activeAnalysis.value ?: return
        viewModelScope.launch {
            _mp3State.value = Mp3ExportState.Generating
            try {
                val generated = Mp3VoiceoverExporter.generateVoiceoverMp3(
                    context = context,
                    script = analysis.voiceoverScript,
                    productName = analysis.productName
                )
                _mp3State.value = Mp3ExportState.Ready(
                    cachePath = generated.file.absolutePath,
                    filename = generated.filename,
                    durationSeconds = generated.durationSeconds,
                    sizeKb = generated.sizeKb
                )
                playMp3File(generated.file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MP3 preview failed", e)
                _mp3State.value = Mp3ExportState.Error(e.localizedMessage ?: "Gagal memutar pratinjau MP3.")
            }
        }
    }

    private fun playMp3File(file: File) {
        try {
            stopMp3Playback()
            mediaPlayer = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    _isPlayingMp3.value = false
                }
                setOnErrorListener { _, _, _ ->
                    _isPlayingMp3.value = false
                    true
                }
                prepare()
                start()
            }
            _isPlayingMp3.value = true
        } catch (e: Exception) {
            Log.e(TAG, "MediaPlayer failed playing MP3", e)
            _isPlayingMp3.value = false
            _toastMessage.tryEmit("Tidak dapat memutar file MP3.")
        }
    }

    fun stopMp3Playback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _isPlayingMp3.value = false
    }

    fun deleteHistoryItem(analysisId: String) {
        viewModelScope.launch {
            repository.deleteAnalysis(analysisId).fold(
                onSuccess = {
                    if (_activeAnalysis.value?.id == analysisId) {
                        _activeAnalysis.value = null
                    }
                    _toastMessage.tryEmit("Riwayat analisa dihapus.")
                },
                onFailure = { err ->
                    _toastMessage.tryEmit("Gagal menghapus: ${err.localizedMessage}")
                }
            )
        }
    }

    override fun onCleared() {
        stopMp3Playback()
        super.onCleared()
    }

    private suspend fun decodeUriToBitmap(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxSide = maxOf(info.size.width, info.size.height)
                    if (maxSide > 1440) {
                        val factor = maxSide / 1440f
                        decoder.setTargetSize(
                            (info.size.width / factor).toInt().coerceAtLeast(1),
                            (info.size.height / factor).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding bitmap from URI", e)
            null
        }
    }
}

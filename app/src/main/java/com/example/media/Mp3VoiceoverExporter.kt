package com.example.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "Mp3VoiceoverExporter"

data class GeneratedMp3(
    val file: File,
    val filename: String,
    val durationSeconds: Int,
    val sizeKb: Long
)

object Mp3VoiceoverExporter {

    fun buildSafeMp3Filename(productName: String): String {
        val slug = productName
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "affiliate" }
        val stamp = System.currentTimeMillis() % 100000
        return "hooklens_${slug}_$stamp.mp3"
    }

    suspend fun generateVoiceoverMp3(
        context: Context,
        script: String,
        productName: String
    ): GeneratedMp3 = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val cleanScript = script
            .replace(Regex("[*_#`~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Stop scroll! Produk $productName ini wajib banget kamu cek sekarang juga." }

        val mp3Dir = File(appContext.cacheDir, "mp3_exports").apply { mkdirs() }
        val wavFile = File(mp3Dir, "temp_voiceover_${System.currentTimeMillis()}.wav")
        val mp3Filename = buildSafeMp3Filename(productName)
        val mp3File = File(mp3Dir, mp3Filename)

        try {
            // 1. Synthesize real spoken Indonesian voiceover to WAV via Android TTS
            synthesizeSpeechToWav(appContext, cleanScript, wavFile)

            if (!wavFile.exists() || wavFile.length() < 128L) {
                throw IllegalStateException("File audio WAV gagal disintesis oleh Text-to-Speech perangkat.")
            }

            // 2. Encode WAV -> genuine CBR 128kbps MP3 using pure-Java LAME (jump3r)
            encodeWavToMp3(wavFile, mp3File)

            if (!mp3File.exists() || mp3File.length() < 128L) {
                throw IllegalStateException("Konversi audio ke format MP3 gagal.")
            }

            val durationSec = readDurationSeconds(mp3File).coerceAtLeast(1)
            val sizeKb = (mp3File.length() / 1024L).coerceAtLeast(1L)

            GeneratedMp3(
                file = mp3File,
                filename = mp3Filename,
                durationSeconds = durationSec,
                sizeKb = sizeKb
            )
        } finally {
            if (wavFile.exists()) {
                wavFile.delete()
            }
        }
    }

    private suspend fun synthesizeSpeechToWav(
        context: Context,
        text: String,
        targetWav: File
    ) = withTimeout(30_000L) {
        var ttsInstance: TextToSpeech? = null
        try {
            val readyTts = suspendCancellableCoroutine<TextToSpeech> { cont ->
                var created: TextToSpeech? = null
                created = TextToSpeech(context) { status ->
                    val tts = created
                    if (status == TextToSpeech.SUCCESS && tts != null) {
                        if (cont.isActive) cont.resume(tts)
                    } else {
                        if (cont.isActive) {
                            cont.resumeWithException(
                                IllegalStateException("Layanan suara Text-to-Speech tidak tersedia di perangkat ini.")
                            )
                        }
                    }
                }
                ttsInstance = created
                cont.invokeOnCancellation {
                    try {
                        created?.stop()
                        created?.shutdown()
                    } catch (_: Exception) {
                    }
                }
            }

            val indonesianLocale = Locale.forLanguageTag("id-ID")
            val langResult = readyTts.setLanguage(indonesianLocale)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                Log.w(TAG, "Indonesian TTS pack unavailable ($langResult); falling back to device default.")
                readyTts.language = Locale.getDefault()
            }
            readyTts.setSpeechRate(1.04f)
            readyTts.setPitch(1.0f)

            val utteranceId = "hooklens_${System.currentTimeMillis()}"
            suspendCancellableCoroutine<Unit> { cont ->
                readyTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(Unit)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resumeWithException(IllegalStateException("Gagal membuat suara voiceover."))
                        }
                    }

                    override fun onError(id: String?, errorCode: Int) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resumeWithException(
                                IllegalStateException("Gagal membuat suara voiceover (kode $errorCode).")
                            )
                        }
                    }
                })

                val result = readyTts.synthesizeToFile(text, null, targetWav, utteranceId)
                if (result != TextToSpeech.SUCCESS && cont.isActive) {
                    cont.resumeWithException(IllegalStateException("Perintah sintesis audio ditolak oleh sistem."))
                }
            }
        } finally {
            try {
                ttsInstance?.stop()
                ttsInstance?.shutdown()
            } catch (_: Exception) {
            }
        }
    }

    private fun encodeWavToMp3(wavFile: File, mp3File: File) {
        val args = arrayOf(
            "-q", "5",
            "-b", "128",
            "--silent",
            wavFile.absolutePath,
            mp3File.absolutePath
        )
        try {
            de.sciss.jump3r.Main().run(args)
        } catch (e: Exception) {
            // jump3r can throw minor stream-close notices after writing a complete MP3
            if (!mp3File.exists() || mp3File.length() < 128L) {
                throw IllegalStateException("Encoder MP3 gagal memproses audio: ${e.message}", e)
            } else {
                Log.w(TAG, "jump3r finished with non-fatal notice: ${e.message}")
            }
        }
    }

    private fun readDurationSeconds(mp3File: File): Int {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(mp3File.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            ((ms + 500L) / 1000L).toInt().coerceAtLeast(1)
        } catch (_: Exception) {
            1
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun saveMp3ToDownloads(
        context: Context,
        sourceFile: File,
        filename: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists()) {
                return@withContext Result.failure(IllegalStateException("File MP3 sumber tidak ditemukan."))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.applicationContext.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/mpeg")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/HookLens")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("Gagal membuat entri file di folder Download."))

                resolver.openOutputStream(uri)?.use { out ->
                    copyFileToStream(sourceFile, out)
                } ?: return@withContext Result.failure(IllegalStateException("Tidak bisa menulis file MP3."))

                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                Result.success("Download/HookLens/$filename")
            } else {
                Result.failure(IllegalStateException("SAF_REQUIRED"))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving MP3 to Downloads", e)
            Result.failure(e)
        }
    }

    suspend fun copyMp3ToUri(
        context: Context,
        sourceFile: File,
        destinationUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            context.applicationContext.contentResolver.openOutputStream(destinationUri)?.use { out ->
                copyFileToStream(sourceFile, out)
            } ?: return@withContext Result.failure(IllegalStateException("Tidak dapat membuka tujuan penyimpanan."))
            Result.success(destinationUri.lastPathSegment ?: "audio.mp3")
        } catch (e: Exception) {
            Log.e(TAG, "Failed copying MP3 to SAF URI", e)
            Result.failure(e)
        }
    }

    private fun copyFileToStream(source: File, output: OutputStream) {
        FileInputStream(source).use { input ->
            input.copyTo(output, bufferSize = 8192)
            output.flush()
        }
    }
}

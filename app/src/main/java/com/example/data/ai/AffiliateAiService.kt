package com.example.data.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.model.ProductAnalysis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "AffiliateAiService"
private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private class GeminiHttpException(val statusCode: Int, message: String) : Exception(message)

class AffiliateAiService {

    suspend fun verifyApiKey(apiKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.length < 15) {
            return@withContext Result.failure(
                IllegalArgumentException("Format API key terlalu pendek. Salin key lengkap dari Google AI Studio.")
            )
        }
        try {
            withTimeout(12_000L) {
                val url = URL("$GEMINI_BASE_URL/models?pageSize=1")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("x-goog-api-key", cleanKey)
                }
                try {
                    val code = conn.responseCode
                    if (code in 200..299) {
                        Result.success(Unit)
                    } else {
                        val body = readErrorBody(conn)
                        Result.failure(Exception(friendlyHttpError(code, body)))
                    }
                } finally {
                    conn.disconnect()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "API key verification failed: ${e.message}")
            Result.failure(
                Exception("Gagal memverifikasi API key: ${e.localizedMessage ?: "periksa koneksi internet"}")
            )
        }
    }

    suspend fun analyzeProductPhoto(
        apiKey: String,
        bitmap: Bitmap,
        productHint: String,
        onProgress: (stepIndex: Int, label: String) -> Unit
    ): ProductAnalysis = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException("Masukkan Gemini API key pribadi Anda terlebih dahulu.")
        }

        onProgress(0, "Memindai kualitas visual produk...")

        val scaledBitmap = scaleBitmapForAi(bitmap, maxDim = 1024)
        val jpegBytes = compressToJpeg(scaledBitmap)
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)

        val hintClause = productHint.trim().takeIf { it.isNotEmpty() }
            ?.let { "Catatan konteks dari kreator: \"$it\"." }
            ?: "Deteksi jenis produk langsung dari foto."

        val userPrompt =
            "Analisa foto produk ini untuk kebutuhan konten video affiliate. $hintClause " +
                "Berikan skor visual realistis, kelemahan/keunggulan pencahayaan dan komposisi, " +
                "3 hook kuat 3 detik pertama, masalah audiens yang relevan, solusi produk, " +
                "estimasi potensi CTR + headline overlay + CTA yang cocok, " +
                "5 demoCaptions berurutan untuk preview video real-time, " +
                "dan 1 voiceoverScript 15-18 detik tanpa emoji untuk ekspor audio MP3."

        onProgress(1, "Meracik Hook, Masalah & Solusi...")

        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                callGeminiRest(
                    apiKey = cleanKey,
                    model = PRIMARY_MODEL,
                    thinkingLevel = "LOW",
                    base64Image = base64Image,
                    promptText = userPrompt
                )
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; trying fallback model")
            onProgress(2, "Mengalihkan ke model cepat...")
            withTimeout(FALLBACK_TIMEOUT_MS) {
                callGeminiRest(
                    apiKey = cleanKey,
                    model = FALLBACK_MODEL,
                    thinkingLevel = "MINIMAL",
                    base64Image = base64Image,
                    promptText = userPrompt
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GeminiHttpException) {
            if (isRetryableOnFallback(e.statusCode)) {
                Log.w(TAG, "Primary model HTTP ${e.statusCode}; trying fallback model")
                onProgress(2, "Mengalihkan ke model cadangan...")
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    callGeminiRest(
                        apiKey = cleanKey,
                        model = FALLBACK_MODEL,
                        thinkingLevel = "MINIMAL",
                        base64Image = base64Image,
                        promptText = userPrompt
                    )
                }
            } else {
                throw Exception(e.message ?: "Permintaan ke Gemini API ditolak.")
            }
        }

        onProgress(2, "Mengoptimalkan CTR & naskah MP3...")

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI mengembalikan respons kosong. Silakan coba lagi.")
        }

        parseAnalysisJson(rawJson)
    }

    private fun isRetryableOnFallback(statusCode: Int): Boolean {
        return statusCode == 404 || statusCode == 503 || statusCode == 504 || statusCode == 429
    }

    private fun callGeminiRest(
        apiKey: String,
        model: String,
        thinkingLevel: String,
        base64Image: String,
        promptText: String
    ): String {
        val url = URL("$GEMINI_BASE_URL/models/$model:generateContent")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            // Send user's key in header so it never appears in URL logs
            setRequestProperty("x-goog-api-key", apiKey)
        }

        val requestJson = buildRequestPayload(base64Image, promptText, thinkingLevel)

        try {
            conn.outputStream.use { out ->
                out.write(requestJson.toString().toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readErrorBody(conn)
                throw GeminiHttpException(code, friendlyHttpError(code, errBody))
            }

            val responseBody = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            return extractModelText(responseBody)
        } finally {
            conn.disconnect()
        }
    }

    private fun buildRequestPayload(
        base64Image: String,
        promptText: String,
        thinkingLevel: String
    ): JSONObject {
        val systemText =
            "Kamu adalah pakar strategi konten affiliate TikTok Shop, Shopee Video, dan Instagram Reels Indonesia. " +
                "Analisa foto produk secara jujur, tajam, dan spesifik sesuai visual nyata di gambar. " +
                "Selalu jawab dalam Bahasa Indonesia yang natural, persuasif, dan bebas klaim berlebihan. " +
                "Naskah voiceoverScript tidak boleh memakai emoji, tanda bintang, atau simbol aneh agar terdengar mulus saat diubah menjadi audio MP3."

        val schemaProps = JSONObject().apply {
            put("productName", JSONObject().put("type", "STRING"))
            put("category", JSONObject().put("type", "STRING"))
            put("visualScore", JSONObject().put("type", "INTEGER"))
            put("lightingScore", JSONObject().put("type", "INTEGER"))
            put("compositionScore", JSONObject().put("type", "INTEGER"))
            put("trustScore", JSONObject().put("type", "INTEGER"))
            put("ctrPotential", JSONObject().put("type", "STRING"))
            put("visualSummary", JSONObject().put("type", "STRING"))
            put(
                "visualHighlights",
                JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
            )
            put("targetAudience", JSONObject().put("type", "STRING"))
            put(
                "hooks",
                JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
            )
            put("problemStatement", JSONObject().put("type", "STRING"))
            put("solutionStatement", JSONObject().put("type", "STRING"))
            put("ctrHeadline", JSONObject().put("type", "STRING"))
            put("ctaButtonText", JSONObject().put("type", "STRING"))
            put("voiceoverScript", JSONObject().put("type", "STRING"))
            put(
                "demoCaptions",
                JSONObject().put("type", "ARRAY").put("items", JSONObject().put("type", "STRING"))
            )
        }

        val requiredFields = JSONArray(
            listOf(
                "productName", "category", "visualScore", "lightingScore",
                "compositionScore", "trustScore", "ctrPotential", "visualSummary",
                "visualHighlights", "targetAudience", "hooks", "problemStatement",
                "solutionStatement", "ctrHeadline", "ctaButtonText",
                "voiceoverScript", "demoCaptions"
            )
        )

        val generationConfig = JSONObject().apply {
            put("responseMimeType", "application/json")
            put(
                "responseSchema",
                JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", schemaProps)
                    .put("required", requiredFields)
            )
            put("maxOutputTokens", 4096)
            put("thinkingConfig", JSONObject().put("thinkingLevel", thinkingLevel))
        }

        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", base64Image)
                )
            )
            .put(JSONObject().put("text", promptText))

        return JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText)))
            )
            put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            put("generationConfig", generationConfig)
        }
    }

    private fun extractModelText(responseBody: String): String {
        val root = JSONObject(responseBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("Respons AI tidak memiliki hasil.")
        if (candidates.length() == 0) {
            throw IllegalStateException("Respons AI kosong.")
        }
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IllegalStateException("Konten respons AI kosong.")

        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        return sb.toString().trim()
    }

    private fun readErrorBody(conn: HttpURLConnection): String {
        val stream = conn.errorStream ?: return ""
        return try {
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } catch (_: Exception) {
            ""
        }
    }

    private fun friendlyHttpError(code: Int, body: String): String {
        val detail = try {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when (code) {
            400 -> if ("key" in detail.lowercase()) {
                "Gemini API key pribadi tidak valid. Periksa kembali key Anda."
            } else {
                "Permintaan analisa tidak valid: ${detail.ifBlank { "HTTP 400" }}"
            }
            401, 403 -> "API key pribadi ditolak atau belum mengaktifkan akses Gemini API."
            429 -> "Kuota Gemini API pribadi Anda sedang penuh (HTTP 429). Coba lagi beberapa saat lagi."
            503, 504 -> "Server Gemini sedang sibuk. Silakan coba lagi sebentar."
            else -> "Kesalahan Gemini API ($code): ${detail.ifBlank { "gagal memproses" }}"
        }
    }

    private fun parseAnalysisJson(rawJson: String): ProductAnalysis {
        val json = JSONObject(rawJson)

        fun readStringList(key: String, maxItems: Int): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            val out = mutableListOf<String>()
            for (i in 0 until arr.length().coerceAtMost(maxItems)) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) out.add(item)
            }
            return out
        }

        return ProductAnalysis(
            productName = json.optString("productName", "Produk Affiliate").trim().ifBlank { "Produk Affiliate" },
            category = json.optString("category", "Produk").trim().ifBlank { "Produk" },
            visualScore = json.optInt("visualScore", 80).toLong().coerceIn(0L, 100L),
            lightingScore = json.optInt("lightingScore", 78).toLong().coerceIn(0L, 100L),
            compositionScore = json.optInt("compositionScore", 82).toLong().coerceIn(0L, 100L),
            trustScore = json.optInt("trustScore", 80).toLong().coerceIn(0L, 100L),
            ctrPotential = json.optString("ctrPotential", "3.8% - 5.2%").trim(),
            visualSummary = json.optString("visualSummary", "").trim(),
            visualHighlights = readStringList("visualHighlights", 6),
            targetAudience = json.optString("targetAudience", "Pembeli marketplace aktif").trim(),
            hooks = readStringList("hooks", 5),
            problemStatement = json.optString("problemStatement", "").trim(),
            solutionStatement = json.optString("solutionStatement", "").trim(),
            ctrHeadline = json.optString("ctrHeadline", "Wajib Cek Produk Ini!").trim(),
            ctaButtonText = json.optString("ctaButtonText", "Cek Keranjang Kuning").trim(),
            voiceoverScript = json.optString("voiceoverScript", "").trim(),
            demoCaptions = readStringList("demoCaptions", 6)
        )
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDim: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDim && height <= maxDim) return source
        val scale = maxDim.toFloat() / maxOf(width, height).toFloat()
        val newW = (width * scale).toInt().coerceAtLeast(1)
        val newH = (height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun compressToJpeg(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return out.toByteArray()
    }
}

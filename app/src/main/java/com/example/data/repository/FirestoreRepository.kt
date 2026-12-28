package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AppVersionConfig
import com.example.data.model.DEFAULT_DAILY_QUOTA
import com.example.data.model.ProductAnalysis
import com.example.data.model.UserQuotaProfile
import com.example.data.model.currentUtcDateKey
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna wajib login dengan Google terlebih dahulu.")
    }

    fun observeProfile(userId: String): Flow<UserQuotaProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserQuotaProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAnalyses(userId: String): Flow<List<ProductAnalysis>> = flow {
        val path = "users/$userId/analyses"
        emitAll(
            db.collection("users").document(userId).collection("analyses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductAnalysis::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAppVersionConfig(): Flow<AppVersionConfig?> = flow {
        val path = "app_config/version"
        emitAll(
            db.collection("app_config").document("version")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(AppVersionConfig::class.java)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    // Remote version doc is optional; treat absent/offline gently without blocking users
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val safeName = displayName.trim().ifBlank { "Kreator Affiliate" }.take(100)
            val safeEmail = email.trim().ifBlank { "user@hooklens.app" }.take(150)
            val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(600)

            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "dailyLimit" to DEFAULT_DAILY_QUOTA.toLong(),
                    "usedToday" to 0L,
                    "totalAnalyses" to 0L,
                    "lastQuotaDate" to currentUtcDateKey(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun consumeQuotaAndSaveAnalysis(analysis: ProductAnalysis): Result<ProductAnalysis> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val analysisRef = userRef.collection("analyses").document()
            docPath = analysisRef.path
            val today = currentUtcDateKey()

            // Run atomic batch: verify quota locally + increment server-safe counter + save analysis
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                return Result.failure(IllegalStateException("Profil kuota pengguna belum siap."))
            }
            val dailyLimit = (userSnap.getLong("dailyLimit") ?: DEFAULT_DAILY_QUOTA.toLong()).toInt()
            val lastDate = userSnap.getString("lastQuotaDate").orEmpty()
            val usedTodayRaw = (userSnap.getLong("usedToday") ?: 0L).toInt()
            val totalRaw = (userSnap.getLong("totalAnalyses") ?: 0L)

            val newUsedToday = if (today > lastDate) 1 else usedTodayRaw + 1
            if (newUsedToday > dailyLimit) {
                return Result.failure(
                    IllegalStateException("Kuota analisa harian Anda sudah habis ($dailyLimit/$dailyLimit). Reset otomatis besok.")
                )
            }
            val newLastDate = if (today > lastDate) today else lastDate

            val cleanHighlights = analysis.visualHighlights
                .map { it.trim().take(480) }
                .filter { it.isNotEmpty() }
                .take(6)

            val cleanHooks = analysis.hooks
                .map { it.trim().take(480) }
                .filter { it.isNotEmpty() }
                .take(5)
                .ifEmpty { listOf("Stop scroll! Cek produk ini sekarang.") }

            val cleanCaptions = analysis.demoCaptions
                .map { it.trim().take(480) }
                .filter { it.isNotEmpty() }
                .take(6)
                .ifEmpty { listOf(cleanHooks.first()) }

            val analysisPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "productName" to analysis.productName.trim().ifBlank { "Produk Affiliate" }.take(120),
                "category" to analysis.category.trim().ifBlank { "Produk" }.take(60),
                "visualScore" to analysis.visualScore.coerceIn(0L, 100L),
                "lightingScore" to analysis.lightingScore.coerceIn(0L, 100L),
                "compositionScore" to analysis.compositionScore.coerceIn(0L, 100L),
                "trustScore" to analysis.trustScore.coerceIn(0L, 100L),
                "ctrPotential" to analysis.ctrPotential.trim().ifBlank { "3.8% - 5.0%" }.take(40),
                "visualSummary" to analysis.visualSummary.trim().ifBlank { "Visual produk terlihat cukup jelas." }.take(1000),
                "visualHighlights" to cleanHighlights,
                "targetAudience" to analysis.targetAudience.trim().ifBlank { "Pembeli marketplace aktif" }.take(300),
                "hooks" to cleanHooks,
                "problemStatement" to analysis.problemStatement.trim().ifBlank { "Sulit memilih produk yang tepat dan berkualitas." }.take(600),
                "solutionStatement" to analysis.solutionStatement.trim().ifBlank { "Produk ini memberikan solusi praktis dan bernilai tinggi." }.take(600),
                "ctrHeadline" to analysis.ctrHeadline.trim().ifBlank { "Wajib Cek Sebelum Kehabisan!" }.take(180),
                "ctaButtonText" to analysis.ctaButtonText.trim().ifBlank { "Cek Keranjang Kuning" }.take(80),
                "voiceoverScript" to analysis.voiceoverScript.trim().ifBlank { cleanHooks.first() }.take(2000),
                "demoCaptions" to cleanCaptions,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val quotaUpdate = mapOf(
                "usedToday" to newUsedToday.toLong(),
                "totalAnalyses" to (totalRaw + 1L),
                "lastQuotaDate" to newLastDate,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.update(userRef, quotaUpdate)
                batch.set(analysisRef, analysisPayload)
            }.await()

            Result.success(
                analysis.copy(
                    id = analysisRef.id,
                    userId = uid,
                    visualHighlights = cleanHighlights,
                    hooks = cleanHooks,
                    demoCaptions = cleanCaptions
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMp3Filename(analysisId: String, filename: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analyses/$analysisId"
        return try {
            val uid = requireUserId()
            require(analysisId.isNotBlank()) { "ID analisa tidak boleh kosong." }
            val safeName = filename.trim().take(160)
            require(safeName.isNotEmpty()) { "Nama file MP3 tidak valid." }
            val ref = db.collection("users").document(uid).collection("analyses").document(analysisId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "mp3Filename" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAnalysis(analysisId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/analyses/$analysisId"
        return try {
            val uid = requireUserId()
            require(analysisId.isNotBlank()) { "ID analisa tidak boleh kosong." }
            val ref = db.collection("users").document(uid).collection("analyses").document(analysisId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "UserApiKeyStore"
private const val PREFS_NAME = "hooklens_secure_keys"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "hooklens_gemini_user_key_master"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

class UserApiKeyStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun prefKeyForUser(userId: String): String {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return "gemini_api_key_enc_$safeUid"
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    fun saveKey(userId: String, rawKey: String): Boolean {
        val clean = rawKey.trim()
        if (userId.isBlank() || clean.isEmpty()) return false
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))

            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val dataB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
            prefs.edit()
                .putString(prefKeyForUser(userId), "$ivB64:$dataB64")
                .commit()
        } catch (e: Exception) {
            Log.e(TAG, "Failed encrypting user API key", e)
            false
        }
    }

    fun getKey(userId: String): String? {
        if (userId.isBlank()) return null
        val stored = prefs.getString(prefKeyForUser(userId), null) ?: return null
        return try {
            val parts = stored.split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), spec)
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Log.e(TAG, "Failed decrypting user API key", e)
            null
        }
    }

    fun clearKey(userId: String) {
        if (userId.isBlank()) return
        prefs.edit().remove(prefKeyForUser(userId)).apply()
    }

    fun maskKey(rawKey: String?): String {
        val clean = rawKey?.trim().orEmpty()
        if (clean.length <= 8) return if (clean.isEmpty()) "" else "••••••••"
        return "${clean.take(4)}••••${clean.takeLast(4)}"
    }
}

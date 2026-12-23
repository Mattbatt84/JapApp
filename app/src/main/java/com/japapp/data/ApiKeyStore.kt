package com.japapp.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the Mistral API key encrypted with an AndroidKeyStore AES-256-GCM key in private
 * SharedPreferences. The plaintext key is never logged or written outside the keystore-backed
 * ciphertext.
 */
class ApiKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    @Volatile
    private var cachedKey: String? = loadDecrypted()

    fun hasKey(): Boolean = !cachedKey.isNullOrBlank()

    fun getKey(): String? = cachedKey

    fun maskedKey(): String? {
        val key = cachedKey ?: return null
        if (key.length <= 10) return "••••••"
        return key.take(6) + "••••" + key.takeLast(4)
    }

    fun saveKey(key: String): Boolean {
        val trimmed = key.trim()
        if (trimmed.isBlank()) return false
        synchronized(lock) {
            return try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
                val iv = cipher.iv
                val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
                val payload = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                    Base64.encodeToString(encrypted, Base64.NO_WRAP)
                prefs.edit().putString(KEY_CIPHER, payload).apply()
                cachedKey = trimmed
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            runCatching { prefs.edit().remove(KEY_CIPHER).apply() }
            cachedKey = null
        }
    }

    private fun loadDecrypted(): String? {
        val payload = prefs.getString(KEY_CIPHER, null) ?: return null
        return try {
            val parts = payload.split(":")
            if (parts.size != 2) {
                runCatching { prefs.edit().remove(KEY_CIPHER).apply() }
                return null
            }
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            runCatching { prefs.edit().remove(KEY_CIPHER).apply() }
            null
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "japapp_secure"
        private const val KEY_CIPHER = "api_key_cipher"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "japapp_mistral_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

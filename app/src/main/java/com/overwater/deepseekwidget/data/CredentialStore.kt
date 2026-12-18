package com.overwater.deepseekwidget.data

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
 * AES/GCM ciphertext backed by an Android Keystore key. The store keeps
 * Base64(iv):Base64(cipher) in its own SharedPreferences file. If the key is
 * missing or invalidated the entry is treated as absent.
 */
class SecretCipher {
    @Synchronized
    fun encrypt(plain: String): String? {
        repeat(2) { attempt ->
            val key = getOrCreateKey() ?: return null
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
                return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                    Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            } catch (_: Exception) {
                // A key can be invalidated (e.g. lock-screen change). Delete once and retry.
                if (attempt == 0) deleteKey() else return null
            }
        }
        return null
    }

    @Synchronized
    fun decrypt(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return null
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val key = loadExistingKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun loadExistingKey(): SecretKey? = try {
        val entry = keyStore().getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        entry?.secretKey
    } catch (_: Exception) {
        null
    }

    private fun getOrCreateKey(): SecretKey? {
        loadExistingKey()?.let { return it }
        return try {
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
            generator.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun deleteKey() {
        try {
            keyStore().deleteEntry(KEY_ALIAS)
        } catch (_: Exception) {
            // Nothing else we can do; saving will report failure.
        }
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "deepseek_widget_credentials_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

/** Platform userToken and optional API Key, encrypted at rest. */
class CredentialStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("deepseek_widget_credentials", Context.MODE_PRIVATE)
    private val cipher = SecretCipher()

    @Synchronized
    fun getPlatformToken(): String? = read(KEY_PLATFORM_TOKEN)

    @Synchronized
    fun getApiKey(): String? = read(KEY_API_KEY)

    @Synchronized
    fun savePlatformToken(token: String) {
        write(KEY_PLATFORM_TOKEN, token) ?: throw IllegalStateException("无法安全保存平台登录，请重试")
    }

    @Synchronized
    fun saveApiKey(apiKey: String) {
        write(KEY_API_KEY, apiKey) ?: throw IllegalStateException("无法安全保存 API Key，请重试")
    }

    @Synchronized
    fun removePlatformToken() {
        prefs.edit().remove(KEY_PLATFORM_TOKEN).apply()
    }

    @Synchronized
    fun removeApiKey() {
        prefs.edit().remove(KEY_API_KEY).apply()
    }

    @Synchronized
    fun hasPlatformCredential(): Boolean = getPlatformToken() != null

    @Synchronized
    fun hasApiKey(): Boolean = getApiKey() != null

    @Synchronized
    fun hasAny(): Boolean = getPlatformToken() != null || getApiKey() != null

    @Synchronized
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun read(key: String): String? {
        val encoded = prefs.getString(key, null) ?: return null
        val plain = cipher.decrypt(encoded)
        if (plain.isNullOrBlank()) {
            // Unreadable ciphertext (key invalidated / corrupted): forget it.
            prefs.edit().remove(key).apply()
            return null
        }
        return plain
    }

    private fun write(key: String, plain: String): Boolean? {
        val encoded = cipher.encrypt(plain) ?: return null
        prefs.edit().putString(key, encoded).apply()
        return true
    }

    private companion object {
        const val KEY_PLATFORM_TOKEN = "platform_token"
        const val KEY_API_KEY = "api_key"
    }
}

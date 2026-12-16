package com.umar.scannertracker.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.time.Instant

/** Stores the API access token encrypted with an Android Keystore key. */
class AccessTokenStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun save(token: String, username: String, expiresAt: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        }
        val encryptedToken = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        val storedValue = cipher.iv + encryptedToken

        preferences.edit()
            .putString(KEY_ENCRYPTED_TOKEN, Base64.encodeToString(storedValue, Base64.NO_WRAP))
            .putString(KEY_USERNAME, username)
            .putString(KEY_EXPIRES_AT, expiresAt)
            .apply()
    }

    fun getValidSession(): StoredSession? {
        val token = get() ?: return null
        val username = preferences.getString(KEY_USERNAME, null)
        val expiresAt = preferences.getString(KEY_EXPIRES_AT, null)
        val isNotExpired = expiresAt?.let { value ->
            runCatching { Instant.parse(value).isAfter(Instant.now()) }.getOrDefault(false)
        } == true

        if (username.isNullOrBlank() || !isNotExpired) {
            clear()
            return null
        }

        return StoredSession(
            accessToken = token,
            username = username,
            expiresAt = expiresAt.orEmpty()
        )
    }

    fun get(): String? {
        val encodedValue = preferences.getString(KEY_ENCRYPTED_TOKEN, null) ?: return null

        return runCatching {
            val storedValue = Base64.decode(encodedValue, Base64.NO_WRAP)
            require(storedValue.size > GCM_IV_LENGTH_BYTES)
            val iv = storedValue.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val encryptedToken = storedValue.copyOfRange(GCM_IV_LENGTH_BYTES, storedValue.size)
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            }
            cipher.doFinal(encryptedToken).toString(Charsets.UTF_8)
        }.getOrElse {
            clear()
            null
        }
    }

    fun clear() {
        preferences.edit()
            .remove(KEY_ENCRYPTED_TOKEN)
            .remove(KEY_USERNAME)
            .remove(KEY_EXPIRES_AT)
            .apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generateKey()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "auth_session"
        const val KEY_ENCRYPTED_TOKEN = "encrypted_access_token"
        const val KEY_USERNAME = "username"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_ALIAS = "scanner_tracker_access_token"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}

data class StoredSession(
    val accessToken: String,
    val username: String,
    val expiresAt: String
)

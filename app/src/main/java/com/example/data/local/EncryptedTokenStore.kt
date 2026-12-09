package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore(name = "matrix_secure_auth")

data class AuthSession(
    val userId: String = "",
    val username: String = "",
    val email: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val rememberMe: Boolean = true,
    val expiresAtMs: Long = 0L
) {
    val isAuthenticated: Boolean
        get() = userId.isNotBlank() && accessToken.isNotBlank()
}

/**
 * Encrypts sensitive session credentials (JWT access & refresh tokens) using an AES-256-GCM
 * key held in AndroidKeyStore before persisting to Preferences DataStore.
 */
class EncryptedTokenStore(private val context: Context) {

    private companion object {
        const val KEY_ALIAS = "matrix_file_manager_session_aes_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128

        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_USERNAME = stringPreferencesKey("username")
        val KEY_EMAIL = stringPreferencesKey("email")
        val KEY_ACCESS_TOKEN_ENC = stringPreferencesKey("access_token_enc")
        val KEY_REFRESH_TOKEN_ENC = stringPreferencesKey("refresh_token_enc")
        val KEY_REMEMBER_ME = booleanPreferencesKey("remember_me")
        val KEY_EXPIRES_AT = longPreferencesKey("expires_at")
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrDefault("")
    }

    private fun decrypt(encoded: String): String {
        if (encoded.isEmpty()) return ""
        return runCatching {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val cipherBytes = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrDefault("")
    }

    val sessionFlow: Flow<AuthSession> = context.authDataStore.data.map { prefs ->
        AuthSession(
            userId = prefs[KEY_USER_ID].orEmpty(),
            username = prefs[KEY_USERNAME].orEmpty(),
            email = prefs[KEY_EMAIL].orEmpty(),
            accessToken = decrypt(prefs[KEY_ACCESS_TOKEN_ENC].orEmpty()),
            refreshToken = decrypt(prefs[KEY_REFRESH_TOKEN_ENC].orEmpty()),
            rememberMe = prefs[KEY_REMEMBER_ME] ?: true,
            expiresAtMs = prefs[KEY_EXPIRES_AT] ?: 0L
        )
    }

    suspend fun currentSession(): AuthSession = sessionFlow.first()

    suspend fun saveSession(session: AuthSession) {
        context.authDataStore.edit { prefs ->
            prefs[KEY_USER_ID] = session.userId
            prefs[KEY_USERNAME] = session.username
            prefs[KEY_EMAIL] = session.email
            prefs[KEY_ACCESS_TOKEN_ENC] = encrypt(session.accessToken)
            prefs[KEY_REFRESH_TOKEN_ENC] = encrypt(session.refreshToken)
            prefs[KEY_REMEMBER_ME] = session.rememberMe
            prefs[KEY_EXPIRES_AT] = session.expiresAtMs
        }
    }

    suspend fun clearSession() {
        context.authDataStore.edit { it.clear() }
    }
}

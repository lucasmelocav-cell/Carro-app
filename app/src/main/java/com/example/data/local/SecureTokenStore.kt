package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class GeelyRegion(
    val displayName: String,
    val countryCode: String,
    val authBaseUrl: String,
    val telematicsBaseUrl: String
) {
    AMERICAS(
        displayName = "Brasil / Américas",
        countryCode = "BR",
        authBaseUrl = "https://api.ecloudus.com",
        telematicsBaseUrl = "https://apis.ecloudus.com"
    ),
    EUROPE(
        displayName = "Europa",
        countryCode = "EU",
        authBaseUrl = "https://api.ecloudeu.com",
        telematicsBaseUrl = "https://apis.ecloudeu.com"
    ),
    APAC(
        displayName = "Ásia / Coreia",
        countryCode = "KR",
        authBaseUrl = "https://api.ecloudkr.com",
        telematicsBaseUrl = "https://apis.ecloudkr.com"
    );

    companion object {
        fun fromName(name: String?): GeelyRegion =
            entries.firstOrNull { it.name == name } ?: AMERICAS
    }
}

enum class ConnectionMode(val label: String) {
    DIRECT_GEELY("Direta Geely"),
    HOME_ASSISTANT("Home Assistant");

    companion object {
        fun fromName(name: String?): ConnectionMode =
            entries.firstOrNull { it.name == name } ?: DIRECT_GEELY
    }
}

data class GeelySession(
    val region: GeelyRegion = GeelyRegion.AMERICAS,
    val email: String = "",
    val vin: String = "",
    val userId: String = "",
    val accessToken: String = "",
    val refreshToken: String = "",
    val hasClientCert: Boolean = false,
    val clientCertPassword: String = ""
) {
    val hasActiveToken: Boolean
        get() = accessToken.isNotBlank() && vin.isNotBlank()
}

/**
 * Encrypts sensitive session credentials (Geely access/refresh tokens, mTLS cert password,
 * and Home Assistant Bearer token) with an Android Keystore AES-256-GCM key before storing
 * them in app-private SharedPreferences (excluded from cloud backup).
 */
class SecureTokenStore(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val certFile: File
        get() = File(context.noBackupFilesDir, MTLS_CERT_FILENAME)

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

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

    private fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String?): String {
        if (encoded.isNullOrEmpty()) return ""
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return ""
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val cipherText = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherText), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun readGeelySession(): GeelySession = GeelySession(
        region = GeelyRegion.fromName(prefs.getString(KEY_REGION, null)),
        email = decrypt(prefs.getString(KEY_EMAIL, null)),
        vin = decrypt(prefs.getString(KEY_VIN, null)),
        userId = decrypt(prefs.getString(KEY_USER_ID, null)),
        accessToken = decrypt(prefs.getString(KEY_ACCESS_TOKEN, null)),
        refreshToken = decrypt(prefs.getString(KEY_REFRESH_TOKEN, null)),
        hasClientCert = certFile.exists() && certFile.length() > 0L,
        clientCertPassword = decrypt(prefs.getString(KEY_CERT_PASS, null))
    )

    fun saveGeelySession(session: GeelySession) {
        prefs.edit()
            .putString(KEY_REGION, session.region.name)
            .putString(KEY_EMAIL, encrypt(session.email.trim()))
            .putString(KEY_VIN, encrypt(session.vin.trim().uppercase()))
            .putString(KEY_USER_ID, encrypt(session.userId.trim()))
            .putString(KEY_ACCESS_TOKEN, encrypt(session.accessToken.trim()))
            .putString(KEY_REFRESH_TOKEN, encrypt(session.refreshToken.trim()))
            .putString(KEY_CERT_PASS, encrypt(session.clientCertPassword))
            .apply()
    }

    fun clearGeelySession() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_CERT_PASS)
            .apply()
        if (certFile.exists()) {
            certFile.delete()
        }
    }

    fun saveClientCertificate(bytes: ByteArray, password: String) {
        certFile.writeBytes(bytes)
        prefs.edit().putString(KEY_CERT_PASS, encrypt(password)).apply()
    }

    fun getClientCertificateFile(): File? =
        certFile.takeIf { it.exists() && it.length() > 0L }

    fun saveBridgeToken(token: String) {
        prefs.edit().putString(KEY_BRIDGE_TOKEN, encrypt(token.trim())).apply()
    }

    fun readBridgeToken(): String = decrypt(prefs.getString(KEY_BRIDGE_TOKEN, null))

    companion object {
        private const val PREFS_NAME = "ex5_secure_store"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ex5_geely_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val MTLS_CERT_FILENAME = "geely_mtls.p12"

        private const val KEY_REGION = "region"
        private const val KEY_EMAIL = "email_enc"
        private const val KEY_VIN = "vin_enc"
        private const val KEY_USER_ID = "user_id_enc"
        private const val KEY_ACCESS_TOKEN = "access_token_enc"
        private const val KEY_REFRESH_TOKEN = "refresh_token_enc"
        private const val KEY_CERT_PASS = "cert_pass_enc"
        private const val KEY_BRIDGE_TOKEN = "bridge_token_enc"
    }
}

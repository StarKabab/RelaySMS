package com.example.data.preferences

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.SmtpConfig
import com.example.data.model.SmtpSecurity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores SMTP configuration on-device in private SharedPreferences.
 * The SMTP password is encrypted at rest using an Android Keystore AES-256-GCM key.
 */
class SmtpCredentialStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _configFlow = MutableStateFlow(readConfig())
    val configFlow: StateFlow<SmtpConfig> = _configFlow.asStateFlow()

    val currentConfig: SmtpConfig
        get() = _configFlow.value

    fun saveConfig(config: SmtpConfig) {
        val encryptedPassword = if (config.password.isEmpty()) {
            ""
        } else {
            encrypt(config.password)
        }

        prefs.edit()
            .putString(KEY_HOST, config.host.trim())
            .putInt(KEY_PORT, config.port.coerceIn(1, 65535))
            .putString(KEY_SECURITY, config.security.name)
            .putString(KEY_USERNAME, config.username.trim())
            .putString(KEY_PASSWORD_ENC, encryptedPassword)
            .putString(KEY_FROM_EMAIL, config.fromEmail.trim())
            .putString(KEY_FROM_NAME, config.fromName.trim().ifEmpty { "RelaySMS" })
            .putBoolean(KEY_FORWARDING_ENABLED, config.forwardingEnabled)
            .putBoolean(KEY_KEEP_ALIVE_ENABLED, config.keepAliveEnabled)
            .putBoolean(KEY_AUTO_START_ON_BOOT, config.autoStartOnBoot)
            .putLong(KEY_LAST_RECOVERY_TIMESTAMP, config.lastRecoveryTimestamp)
            .putString(KEY_UPDATE_REPO, config.updateRepo.trim())
            .putLong(KEY_LAST_UPDATE_CHECK, config.lastUpdateCheckTimestamp)
            .apply()

        _configFlow.value = config.copy(
            host = config.host.trim(),
            port = config.port.coerceIn(1, 65535),
            username = config.username.trim(),
            fromEmail = config.fromEmail.trim(),
            fromName = config.fromName.trim().ifEmpty { "RelaySMS" },
            updateRepo = config.updateRepo.trim(),
        )
    }

    fun setForwardingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FORWARDING_ENABLED, enabled).apply()
        _configFlow.value = _configFlow.value.copy(forwardingEnabled = enabled)
    }

    fun setKeepAliveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled).apply()
        _configFlow.value = _configFlow.value.copy(keepAliveEnabled = enabled)
    }

    fun setAutoStartOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_START_ON_BOOT, enabled).apply()
        _configFlow.value = _configFlow.value.copy(autoStartOnBoot = enabled)
    }

    fun recordRecoveryTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_RECOVERY_TIMESTAMP, timestampMillis).apply()
        _configFlow.value = _configFlow.value.copy(lastRecoveryTimestamp = timestampMillis)
    }

    fun setUpdateRepo(repo: String) {
        val cleaned = repo.trim()
        prefs.edit().putString(KEY_UPDATE_REPO, cleaned).apply()
        _configFlow.value = _configFlow.value.copy(updateRepo = cleaned)
    }

    fun recordUpdateCheckTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, timestampMillis).apply()
        _configFlow.value = _configFlow.value.copy(lastUpdateCheckTimestamp = timestampMillis)
    }

    private fun readConfig(): SmtpConfig {
        val securityName = prefs.getString(KEY_SECURITY, SmtpSecurity.STARTTLS.name)
        val security = runCatching {
            SmtpSecurity.valueOf(securityName ?: SmtpSecurity.STARTTLS.name)
        }.getOrDefault(SmtpSecurity.STARTTLS)

        val encrypted = prefs.getString(KEY_PASSWORD_ENC, "").orEmpty()
        val password = if (encrypted.isEmpty()) "" else decrypt(encrypted)

        return SmtpConfig(
            host = prefs.getString(KEY_HOST, "").orEmpty(),
            port = prefs.getInt(KEY_PORT, 587),
            security = security,
            username = prefs.getString(KEY_USERNAME, "").orEmpty(),
            password = password,
            fromEmail = prefs.getString(KEY_FROM_EMAIL, "").orEmpty(),
            fromName = prefs.getString(KEY_FROM_NAME, "RelaySMS").orEmpty().ifEmpty { "RelaySMS" },
            forwardingEnabled = prefs.getBoolean(KEY_FORWARDING_ENABLED, false),
            keepAliveEnabled = prefs.getBoolean(KEY_KEEP_ALIVE_ENABLED, true),
            autoStartOnBoot = prefs.getBoolean(KEY_AUTO_START_ON_BOOT, true),
            lastRecoveryTimestamp = prefs.getLong(KEY_LAST_RECOVERY_TIMESTAMP, 0L),
            updateRepo = prefs.getString(KEY_UPDATE_REPO, "").orEmpty(),
            lastUpdateCheckTimestamp = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L),
        )
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(plainText: String): String = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        Base64.encodeToString(combined, Base64.NO_WRAP)
    }.getOrDefault("")

    private fun decrypt(encoded: String): String = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LENGTH) return ""
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val cipherBytes = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), spec)
        String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }.getOrDefault("")

    companion object {
        private const val PREFS_NAME = "smtp_secure_prefs"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "relaysms_smtp_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128

        private const val KEY_HOST = "host"
        private const val KEY_PORT = "port"
        private const val KEY_SECURITY = "security"
        private const val KEY_USERNAME = "username"
        private const val KEY_PASSWORD_ENC = "password_enc"
        private const val KEY_FROM_EMAIL = "from_email"
        private const val KEY_FROM_NAME = "from_name"
        private const val KEY_FORWARDING_ENABLED = "forwarding_enabled"
        private const val KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled"
        private const val KEY_AUTO_START_ON_BOOT = "auto_start_on_boot"
        private const val KEY_LAST_RECOVERY_TIMESTAMP = "last_recovery_timestamp"
        private const val KEY_UPDATE_REPO = "update_repo"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
    }
}

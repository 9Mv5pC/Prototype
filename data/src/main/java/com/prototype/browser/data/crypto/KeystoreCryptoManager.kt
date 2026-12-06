package com.prototype.browser.data.crypto

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hardware-backed Android Keystore AES-256-GCM key wrapper.
 * Wraps the SQLCipher database passphrase and vault credential secrets without using
 * deprecated Jetpack Security crypto APIs.
 */
@Singleton
class KeystoreCryptoManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    private fun getOrCreateKey(alias: String): SecretKey {
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val hasStrongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasStrongBox) {
            builder.setIsStrongBoxBacked(true)
        }

        return try {
            generator.init(builder.build())
            generator.generateKey()
        } catch (_: Exception) {
            // Retry without StrongBox if device reports feature but fails StrongBox generation
            val fallback = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            generator.init(fallback)
            generator.generateKey()
        }
    }

    /** Returns the persistent 32-byte passphrase used to open the SQLCipher Room database. */
    @Synchronized
    fun getOrCreateDatabasePassphrase(): ByteArray {
        val file = File(context.noBackupFilesDir, DB_KEY_FILE)
        if (file.exists()) {
            val stored = file.readText().trim()
            if (stored.isNotEmpty()) {
                return decryptBytes(DB_KEY_ALIAS, stored)
            }
        }
        val rawPassphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val encoded = encryptBytes(DB_KEY_ALIAS, rawPassphrase)
        file.writeText(encoded)
        return rawPassphrase
    }

    fun encryptString(plaintext: String, alias: String = VAULT_KEY_ALIAS): String {
        return encryptBytes(alias, plaintext.toByteArray(Charsets.UTF_8))
    }

    fun decryptString(payload: String, alias: String = VAULT_KEY_ALIAS): String {
        return decryptBytes(alias, payload).toString(Charsets.UTF_8)
    }

    private fun encryptBytes(alias: String, plainBytes: ByteArray): String {
        val key = getOrCreateKey(alias)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainBytes)
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    }

    private fun decryptBytes(alias: String, payload: String): ByteArray {
        val parts = payload.split(':')
        require(parts.size == 2) { "Malformed encrypted payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
        val key = getOrCreateKey(alias)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val DB_KEY_ALIAS = "prototype_db_master_key_v1"
        private const val VAULT_KEY_ALIAS = "prototype_vault_key_v1"
        private const val DB_KEY_FILE = "prototype_db_key.enc"
    }
}

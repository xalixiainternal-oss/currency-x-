package com.currencyx.app.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single place that touches key material.
 *
 * - Master key: AES-256-GCM, lives in the Android Keystore (alias [MASTER_KEY_ALIAS]).
 * - Files: Jetpack Security [EncryptedFile] = Tink streaming AEAD, AES-256-GCM (HKDF, 4 KB segments).
 * - Config: [EncryptedSharedPreferences] (AES-256-SIV keys, AES-256-GCM values).
 *
 * Deleting the Keystore entry ([destroyKeys]) makes every encrypted blob unrecoverable.
 */
@Singleton
class EncryptionHelper @Inject constructor(@ApplicationContext private val context: Context) {

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context, MASTER_KEY_ALIAS)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    /** All sensitive configuration (trigger amount, pattern/PIN hashes, lockout state, DB key). */
    val securePrefs: SharedPreferences by lazy {
        EncryptedSharedPreferences.create(
            context, SECURE_PREFS_NAME, masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun encryptedFile(file: File): EncryptedFile =
        EncryptedFile.Builder(context, file, masterKey, EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB).build()

    /** Streams [input] into a new encrypted file. [target] must not exist. Returns plaintext size. */
    fun encrypt(input: InputStream, target: File): Long {
        target.parentFile?.mkdirs()
        return encryptedFile(target).openFileOutput().use { out -> input.copyTo(out, 64 * 1024) }
    }

    fun encryptBytes(bytes: ByteArray, target: File) {
        target.parentFile?.mkdirs()
        encryptedFile(target).openFileOutput().use { it.write(bytes) }
    }

    fun decryptToBytes(source: File): ByteArray = encryptedFile(source).openFileInput().use { it.readBytes() }

    fun decryptTo(source: File, out: OutputStream) {
        encryptedFile(source).openFileInput().use { it.copyTo(out, 64 * 1024) }
    }

    /** 256-bit random passphrase for the SQLCipher database, created on first use. */
    fun databasePassphrase(): ByteArray {
        var encoded = securePrefs.getString(KEY_DB_PASSPHRASE, null)
        if (encoded == null) {
            val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            securePrefs.edit().putString(KEY_DB_PASSPHRASE, encoded).commit()
        }
        return Base64.decode(encoded, Base64.NO_WRAP)
    }

    /** Irreversibly removes the master key and every preference file wrapped by it. */
    fun destroyKeys() {
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(MASTER_KEY_ALIAS) }
        } catch (e: Exception) { /* nothing more we can do */ }
        File(context.applicationInfo.dataDir, "shared_prefs").listFiles()?.forEach { f ->
            if (f.name.startsWith(SECURE_PREFS_NAME) || f.name.startsWith("__androidx_security")) f.delete()
        }
    }

    companion object {
        const val MASTER_KEY_ALIAS = "currencyx_master_key"
        const val SECURE_PREFS_NAME = "cx_secure"
        private const val KEY_DB_PASSPHRASE = "db_passphrase"
    }
}

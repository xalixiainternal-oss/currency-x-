package com.currencyx.app.security

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import androidx.biometric.BiometricManager
import com.currencyx.app.domain.model.Profile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

sealed interface PinResult {
    data class Success(val profile: Profile) : PinResult
    data class Wrong(val attemptsLeft: Int) : PinResult
    data object LockedOut : PinResult
}

/**
 * Owns every authentication layer:
 *  1. secret trigger amount   ([isTrigger])
 *  2. 3x3 pattern             ([verifyPattern], [registerPatternFailure])
 *  3. 6-digit PIN / biometric ([checkPin], [unlockWithBiometric])
 * plus first-time setup, the in-memory session and the 2-minute inactivity timeout.
 *
 * Pattern / PIN are never stored in clear: salted PBKDF2 hashes inside EncryptedSharedPreferences.
 */
@Singleton
class AuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val crypto: EncryptionHelper
) {
    private val prefs get() = crypto.securePrefs

    // ---------------------------------------------------------------- setup / trigger

    val isSetupComplete: Boolean get() = prefs.getBoolean(KEY_SETUP_DONE, false)

    /** Before setup the default amount opens the setup wizard; afterwards the custom one is used. */
    fun triggerAmount(): BigDecimal = prefs.getString(KEY_TRIGGER, null)?.toBigDecimalOrNull() ?: DEFAULT_TRIGGER

    fun isTrigger(amount: BigDecimal, currency: String): Boolean =
        currency == TRIGGER_CURRENCY && amount.compareTo(triggerAmount()) == 0

    /** Persists the whole wizard result at once and opens the real vault. */
    fun completeSetup(trigger: BigDecimal, patternCode: String, pin: String, decoyPin: String?) {
        val editor = prefs.edit()
            .putString(KEY_TRIGGER, trigger.stripTrailingZeros().toPlainString())
            .putString(KEY_PATTERN, hash(patternCode))
            .putString(KEY_PIN, hash(pin))
            .putInt(KEY_PATTERN_FAILS, 0)
            .putInt(KEY_PIN_FAILS, 0)
            .putLong(KEY_LOCK_UNTIL, 0L)
            .putBoolean(KEY_SETUP_DONE, true)
        if (decoyPin != null) editor.putString(KEY_DECOY_PIN, hash(decoyPin)) else editor.remove(KEY_DECOY_PIN)
        editor.commit()
        unlock(Profile.REAL)
    }

    // ---------------------------------------------------------------- layer 2: pattern

    fun verifyPattern(code: String): Boolean = matches(code, prefs.getString(KEY_PATTERN, null))

    /** Returns true after [MAX_ATTEMPTS] misses: the caller must silently drop back to the converter. */
    fun registerPatternFailure(): Boolean {
        val n = prefs.getInt(KEY_PATTERN_FAILS, 0) + 1
        return if (n >= MAX_ATTEMPTS) {
            prefs.edit().putInt(KEY_PATTERN_FAILS, 0).apply()
            true
        } else {
            prefs.edit().putInt(KEY_PATTERN_FAILS, n).apply()
            false
        }
    }

    fun clearPatternFailures() = prefs.edit().putInt(KEY_PATTERN_FAILS, 0).apply()

    // ---------------------------------------------------------------- layer 3: PIN + biometric

    // NOTE: uses the wall clock so the lock survives process death; changing the device time can shorten it.
    fun isLockedOut(): Boolean = System.currentTimeMillis() < prefs.getLong(KEY_LOCK_UNTIL, 0L)

    fun lockoutRemainingMs(): Long = (prefs.getLong(KEY_LOCK_UNTIL, 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    fun checkPin(pin: String): PinResult {
        if (isLockedOut()) return PinResult.LockedOut

        // Both hashes are always computed so the real and decoy PIN take the same time.
        val realOk = matches(pin, prefs.getString(KEY_PIN, null))
        val decoyOk = matches(pin, prefs.getString(KEY_DECOY_PIN, null))
        val profile = when {
            realOk -> Profile.REAL
            decoyOk -> Profile.DECOY
            else -> null
        }
        if (profile != null) {
            prefs.edit().putInt(KEY_PIN_FAILS, 0).apply()
            unlock(profile)
            return PinResult.Success(profile)
        }
        val fails = prefs.getInt(KEY_PIN_FAILS, 0) + 1
        return if (fails >= MAX_ATTEMPTS) {
            prefs.edit().putInt(KEY_PIN_FAILS, 0).putLong(KEY_LOCK_UNTIL, System.currentTimeMillis() + LOCKOUT_MS).commit()
            PinResult.LockedOut
        } else {
            prefs.edit().putInt(KEY_PIN_FAILS, fails).apply()
            PinResult.Wrong(MAX_ATTEMPTS - fails)
        }
    }

    fun biometricAvailable(): Boolean =
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    /** Fingerprint only ever opens the REAL vault (the decoy is reached by its PIN alone). */
    fun unlockWithBiometric(): Boolean {
        if (isLockedOut()) return false
        prefs.edit().putInt(KEY_PIN_FAILS, 0).apply()
        unlock(Profile.REAL)
        return true
    }

    // ---------------------------------------------------------------- session

    @Volatile private var profile: Profile? = null
    @Volatile private var lastTouch = 0L

    private fun unlock(p: Profile) {
        profile = p
        lastTouch = SystemClock.elapsedRealtime()
    }

    /** Call on every user interaction to postpone the inactivity lock. */
    fun touch() { if (profile != null) lastTouch = SystemClock.elapsedRealtime() }

    fun lock() { profile = null }

    fun isSessionValid(): Boolean =
        profile != null && SystemClock.elapsedRealtime() - lastTouch < INACTIVITY_TIMEOUT_MS

    fun currentProfile(): Profile? = if (isSessionValid()) profile else null

    // ---------------------------------------------------------------- destroy

    /** Wipes keys + config. Callers must also delete stored data and then kill the process. */
    fun destroyAll() {
        lock()
        crypto.destroyKeys()
    }

    // ---------------------------------------------------------------- hashing

    private fun pbkdf2(secret: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, 256))
            .encoded

    private fun hash(secret: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + Base64.encodeToString(pbkdf2(secret, salt), Base64.NO_WRAP)
    }

    private fun matches(secret: String, stored: String?): Boolean {
        if (stored == null) {
            pbkdf2(secret, ByteArray(16)) // burn the same time as a real check
            return false
        }
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = Base64.decode(parts[0], Base64.NO_WRAP)
        val expected = Base64.decode(parts[1], Base64.NO_WRAP)
        return MessageDigest.isEqual(pbkdf2(secret, salt), expected)
    }

    companion object {
        val DEFAULT_TRIGGER: BigDecimal = BigDecimal("4206.9")
        const val TRIGGER_CURRENCY = "USD"
        const val PIN_LENGTH = 6
        const val MIN_PATTERN_DOTS = 4
        const val MAX_ATTEMPTS = 3
        const val LOCKOUT_MS = 10 * 60 * 1000L
        const val INACTIVITY_TIMEOUT_MS = 2 * 60 * 1000L
        private const val ITERATIONS = 60_000

        private const val KEY_SETUP_DONE = "setup_done"
        private const val KEY_TRIGGER = "trigger_amount"
        private const val KEY_PATTERN = "pattern_hash"
        private const val KEY_PIN = "pin_hash"
        private const val KEY_DECOY_PIN = "decoy_pin_hash"
        private const val KEY_PATTERN_FAILS = "pattern_fails"
        private const val KEY_PIN_FAILS = "pin_fails"
        private const val KEY_LOCK_UNTIL = "lock_until"
    }
}

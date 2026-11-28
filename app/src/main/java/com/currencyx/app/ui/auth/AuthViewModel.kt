package com.currencyx.app.ui.auth

import androidx.lifecycle.ViewModel
import com.currencyx.app.security.AuthManager
import com.currencyx.app.security.PinResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import javax.inject.Inject

/** Shared by all auth fragments: holds wizard state and wraps the (CPU heavy) hash checks. */
@HiltViewModel
class AuthViewModel @Inject constructor(private val auth: AuthManager) : ViewModel() {

    // Wizard state; only persisted by finishSetup().
    var pendingTrigger: BigDecimal? = null
    var pendingPattern: String? = null
    var pendingPin: String? = null

    /** True while the system fingerprint dialog is up, so AuthActivity doesn't close itself. */
    @Volatile var externalPromptShowing = false

    val isSetupComplete: Boolean get() = auth.isSetupComplete

    suspend fun verifyPattern(code: String): Boolean = withContext(Dispatchers.Default) { auth.verifyPattern(code) }
    fun registerPatternFailure(): Boolean = auth.registerPatternFailure()
    fun clearPatternFailures() = auth.clearPatternFailures()

    suspend fun checkPin(pin: String): PinResult = withContext(Dispatchers.Default) { auth.checkPin(pin) }
    fun isLockedOut(): Boolean = auth.isLockedOut()
    fun lockoutRemainingMs(): Long = auth.lockoutRemainingMs()

    fun biometricAvailable(): Boolean = auth.biometricAvailable()
    fun unlockWithBiometric(): Boolean = auth.unlockWithBiometric()

    suspend fun finishSetup(decoyPin: String?) = withContext(Dispatchers.Default) {
        auth.completeSetup(pendingTrigger!!, pendingPattern!!, pendingPin!!, decoyPin)
    }
}

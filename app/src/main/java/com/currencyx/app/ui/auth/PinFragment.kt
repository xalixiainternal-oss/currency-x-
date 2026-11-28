package com.currencyx.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentPinBinding
import com.currencyx.app.security.AuthManager
import com.currencyx.app.security.PinResult
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Layer 3: 6-digit PIN or fingerprint. Three wrong PINs lock the screen for 10 minutes and show
 * only a generic "Session expired" text. The decoy PIN is checked by the same code path.
 */
@AndroidEntryPoint
class PinFragment : Fragment(R.layout.fragment_pin) {

    private val viewModel: AuthViewModel by activityViewModels()
    private var _binding: FragmentPinBinding? = null
    private val b get() = _binding!!
    private var lockJob: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentPinBinding.bind(view)
        b.title.text = "Enter PIN"
        b.subtitle.isVisible = false

        b.pinInput.doAfterTextChanged { text ->
            val pin = text?.toString().orEmpty()
            if (pin.length == AuthManager.PIN_LENGTH) submit(pin)
        }
        b.biometricButton.setOnClickListener { promptBiometric() }

        applyLockState()
        if (savedInstanceState == null && b.biometricButton.isVisible) promptBiometric()
    }

    override fun onDestroyView() {
        lockJob?.cancel()
        _binding = null
        super.onDestroyView()
    }

    /** Enables or disables input depending on the persisted lockout, and re-enables it when it ends. */
    private fun applyLockState() {
        lockJob?.cancel()
        if (viewModel.isLockedOut()) {
            b.pinInput.isEnabled = false
            b.biometricButton.isVisible = false
            b.message.text = getString(R.string.session_expired)
            lockJob = viewLifecycleOwner.lifecycleScope.launch {
                delay(viewModel.lockoutRemainingMs() + 250)
                applyLockState()
            }
        } else {
            b.pinInput.isEnabled = true
            b.message.text = ""
            b.biometricButton.isVisible = viewModel.biometricAvailable()
            b.pinInput.requestFocus()
        }
    }

    private fun submit(pin: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (viewModel.checkPin(pin)) {
                is PinResult.Success -> openVaultAndFinish()
                is PinResult.Wrong -> {
                    b.message.text = "Incorrect PIN"
                    b.pinInput.setText("")
                }
                PinResult.LockedOut -> {
                    b.pinInput.setText("")
                    applyLockState()
                }
            }
        }
    }

    private fun promptBiometric() {
        viewModel.externalPromptShowing = true
        val prompt = BiometricPrompt(
            this, ContextCompat.getMainExecutor(requireContext()),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.externalPromptShowing = false
                    if (viewModel.unlockWithBiometric()) openVaultAndFinish() else applyLockState()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    viewModel.externalPromptShowing = false
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verify your identity")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()
        prompt.authenticate(info)
    }
}

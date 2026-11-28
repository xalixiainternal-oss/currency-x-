package com.currencyx.app.ui.auth

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentPinBinding
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Wizard step 4 (optional): a second PIN that opens a separate, empty "decoy" vault. */
@AndroidEntryPoint
class SetupDecoyFragment : Fragment(R.layout.fragment_pin) {

    private val viewModel: AuthViewModel by activityViewModels()
    private var finishing = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPinBinding.bind(view)
        b.title.text = "Step 4 of 4: decoy PIN"
        b.subtitle.text = "Optional. This PIN opens a separate, empty vault. Must differ from your PIN."
        b.skipButton.isVisible = true
        b.skipButton.setOnClickListener { complete(null) }

        b.pinInput.doAfterTextChanged { text ->
            val pin = text?.toString().orEmpty()
            if (pin.length != AuthManager.PIN_LENGTH) return@doAfterTextChanged
            if (pin == viewModel.pendingPin) {
                b.message.text = "The decoy PIN must be different."
                b.pinInput.setText("")
            } else {
                complete(pin)
            }
        }
    }

    private fun complete(decoyPin: String?) {
        if (finishing) return
        finishing = true
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.finishSetup(decoyPin)
            Toast.makeText(requireContext(), "Vault ready", Toast.LENGTH_SHORT).show()
            openVaultAndFinish()
        }
    }
}

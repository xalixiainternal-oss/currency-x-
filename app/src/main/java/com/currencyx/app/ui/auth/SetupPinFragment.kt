package com.currencyx.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentPinBinding
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.AndroidEntryPoint

/** Wizard step 3: choose the 6-digit PIN (entered twice). */
@AndroidEntryPoint
class SetupPinFragment : Fragment(R.layout.fragment_pin) {

    private val viewModel: AuthViewModel by activityViewModels()
    private var first: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPinBinding.bind(view)
        b.title.text = "Step 3 of 4: PIN"
        b.subtitle.text = "Choose a ${AuthManager.PIN_LENGTH}-digit PIN."

        b.pinInput.doAfterTextChanged { text ->
            val pin = text?.toString().orEmpty()
            if (pin.length != AuthManager.PIN_LENGTH) return@doAfterTextChanged
            val firstPin = first
            when {
                firstPin == null -> {
                    first = pin
                    b.title.text = "Confirm PIN"
                    b.message.text = ""
                    b.pinInput.setText("")
                }
                firstPin == pin -> {
                    viewModel.pendingPin = pin
                    findNavController().navigate(R.id.action_setupPin_to_setupDecoy)
                }
                else -> {
                    first = null
                    b.title.text = "Step 3 of 4: PIN"
                    b.message.text = "PINs didn't match. Start again."
                    b.pinInput.setText("")
                }
            }
        }
    }
}

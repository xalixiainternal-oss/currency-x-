package com.currencyx.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentSetupAmountBinding
import dagger.hilt.android.AndroidEntryPoint

/** Wizard step 1: choose the secret USD amount. */
@AndroidEntryPoint
class SetupAmountFragment : Fragment(R.layout.fragment_setup_amount) {

    private val viewModel: AuthViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentSetupAmountBinding.bind(view)
        b.nextButton.setOnClickListener {
            val amount = b.amountInput.text.toString().trim().replace(',', '.').toBigDecimalOrNull()
            if (amount == null || amount.signum() <= 0) {
                b.message.text = "Enter an amount greater than zero"
            } else {
                viewModel.pendingTrigger = amount
                findNavController().navigate(R.id.action_setupAmount_to_setupPattern)
            }
        }
    }
}

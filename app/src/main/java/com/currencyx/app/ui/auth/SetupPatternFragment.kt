package com.currencyx.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentPatternBinding
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.AndroidEntryPoint

/** Wizard step 2: draw the pattern, then draw it again to confirm. */
@AndroidEntryPoint
class SetupPatternFragment : Fragment(R.layout.fragment_pattern) {

    private val viewModel: AuthViewModel by activityViewModels()
    private var first: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPatternBinding.bind(view)
        b.patternView.minDots = AuthManager.MIN_PATTERN_DOTS
        showFirstStep(b)

        b.patternView.onPatternComplete = { dots ->
            val code = dots.joinToString("")
            val firstCode = first
            when {
                firstCode == null -> {
                    first = code
                    b.title.text = "Confirm pattern"
                    b.subtitle.text = "Draw the same pattern again."
                    b.message.text = ""
                    b.patternView.reset()
                }
                firstCode == code -> {
                    viewModel.pendingPattern = code
                    findNavController().navigate(R.id.action_setupPattern_to_setupPin)
                }
                else -> {
                    first = null
                    showFirstStep(b)
                    b.message.text = "Patterns didn't match. Start again."
                    b.patternView.showErrorAndReset()
                }
            }
        }
    }

    private fun showFirstStep(b: FragmentPatternBinding) {
        b.title.text = "Step 2 of 4: pattern"
        b.subtitle.text = "Connect at least ${AuthManager.MIN_PATTERN_DOTS} dots."
    }
}

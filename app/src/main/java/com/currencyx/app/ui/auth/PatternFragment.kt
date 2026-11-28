package com.currencyx.app.ui.auth

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentPatternBinding
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Layer 2. Three wrong patterns silently drop the user back on the converter. */
@AndroidEntryPoint
class PatternFragment : Fragment(R.layout.fragment_pattern) {

    private val viewModel: AuthViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentPatternBinding.bind(view)
        b.title.text = "Draw your pattern"
        b.subtitle.isVisible = false
        b.patternView.minDots = AuthManager.MIN_PATTERN_DOTS

        b.patternView.onPatternComplete = { dots ->
            viewLifecycleOwner.lifecycleScope.launch {
                if (viewModel.verifyPattern(dots.joinToString(""))) {
                    viewModel.clearPatternFailures()
                    findNavController().navigate(R.id.action_pattern_to_pin)
                } else {
                    b.patternView.showErrorAndReset()
                    // No message, no hint: just leave quietly after the third miss.
                    if (viewModel.registerPatternFailure()) requireActivity().finish()
                }
            }
        }
    }
}

package com.currencyx.app.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.NavHostFragment
import com.currencyx.app.R
import com.currencyx.app.databinding.ActivityAuthBinding
import com.currencyx.app.ui.util.SecureActivity
import com.currencyx.app.ui.vault.VaultActivity
import dagger.hilt.android.AndroidEntryPoint

/** Hosts the setup wizard (first run) or pattern -> PIN/biometric (every later run). */
@AndroidEntryPoint
class AuthActivity : SecureActivity() {

    override val requiresSession = false
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)
        installCover()

        val navController = (supportFragmentManager.findFragmentById(R.id.navHost) as NavHostFragment).navController
        val graph = navController.navInflater.inflate(R.navigation.nav_auth)
        graph.setStartDestination(if (viewModel.isSetupComplete) R.id.patternFragment else R.id.setupAmountFragment)
        navController.graph = graph
    }

    /** Leaving the app mid-flow cancels the attempt, so a half-finished unlock can't be resumed later. */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isFinishing && !viewModel.externalPromptShowing) finish()
    }
}

/** Opens the vault for the profile AuthManager just unlocked and removes the auth screen. */
fun Fragment.openVaultAndFinish() {
    startActivity(Intent(requireContext(), VaultActivity::class.java))
    requireActivity().finish()
}

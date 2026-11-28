package com.currencyx.app.ui.vault

import android.os.Bundle
import android.os.Process
import android.view.Menu
import android.view.MenuItem
import android.widget.Toast
import androidx.activity.viewModels
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import coil.imageLoader
import com.currencyx.app.R
import com.currencyx.app.databinding.ActivityVaultBinding
import com.currencyx.app.databinding.DialogConfirmBinding
import com.currencyx.app.ui.util.SecureActivity
import com.currencyx.app.ui.util.collectWhenStarted
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint

/** Vault home: Photos & Videos / Files / Notes tabs, lock + destroy in the overflow menu. */
@AndroidEntryPoint
class VaultActivity : SecureActivity() {

    private lateinit var binding: ActivityVaultBinding
    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityVaultBinding.inflate(layoutInflater)
        setContentView(binding.root)
        installCover()
        setSupportActionBar(binding.toolbar)

        val navController = (supportFragmentManager.findFragmentById(R.id.navHost) as NavHostFragment).navController
        binding.bottomNav.setupWithNavController(navController)
        // Replace the default (instant) tab switch with a short cross-fade.
        binding.bottomNav.setOnItemSelectedListener { item ->
            val options = NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setRestoreState(true)
                .setPopUpTo(navController.graph.startDestinationId, false, true)
                .setEnterAnim(R.anim.fade_in).setExitAnim(R.anim.fade_out)
                .setPopEnterAnim(R.anim.fade_in).setPopExitAnim(R.anim.fade_out)
                .build()
            try { navController.navigate(item.itemId, null, options); true } catch (e: IllegalArgumentException) { false }
        }

        collectWhenStarted(viewModel.messages) { Snackbar.make(binding.root, it, Snackbar.LENGTH_SHORT).show() }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_vault, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.actionLock -> { leave(); true }
        R.id.actionDestroy -> { confirmDestroy(); true }
        else -> super.onOptionsItemSelected(item)
    }

    private fun confirmDestroy() {
        val dialog = DialogConfirmBinding.inflate(layoutInflater)
        MaterialAlertDialogBuilder(this)
            .setTitle("Destroy vault?")
            .setMessage("This deletes the encryption keys and everything stored here. It cannot be undone.")
            .setView(dialog.root)
            .setPositiveButton("Destroy") { _, _ ->
                if (dialog.confirmInput.text.toString().trim() == "DESTROY") runDestroy()
                else Toast.makeText(this, "Cancelled", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun runDestroy() {
        viewModel.destroy { fullWipe ->
            if (fullWipe) {
                // Keys are gone; kill the process so no stale handle to the old keys/DB survives.
                finishAffinity()
                Process.killProcess(Process.myPid())
            } else {
                leave()
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            auth.lock()
            applicationContext.imageLoader.memoryCache?.clear() // no decoded thumbnails left in RAM
        }
        super.onDestroy()
    }
}

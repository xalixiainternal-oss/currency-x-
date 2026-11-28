package com.currencyx.app.ui.vault

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.currencyx.app.data.local.VaultItem
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Export / delete dialog shared by the three tabs. Must be created while the fragment is being
 * constructed (it registers an activity-result launcher).
 */
class ItemActions(
    private val fragment: Fragment,
    private val onExport: (VaultItem, Uri) -> Unit,
    private val onDelete: (VaultItem) -> Unit
) {
    private var pending: VaultItem? = null

    private val exportLauncher = fragment.registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val item = pending
        pending = null
        if (uri != null && item != null) onExport(item, uri)
    }

    fun show(item: VaultItem) {
        MaterialAlertDialogBuilder(fragment.requireContext())
            .setTitle(item.displayName)
            .setItems(arrayOf("Export decrypted copy", "Delete")) { _, which ->
                if (which == 0) {
                    pending = item
                    exportLauncher.launch(item.displayName)
                } else {
                    confirmDelete(item)
                }
            }
            .show()
    }

    private fun confirmDelete(item: VaultItem) {
        MaterialAlertDialogBuilder(fragment.requireContext())
            .setMessage("Delete \"${item.displayName}\" permanently?")
            .setPositiveButton("Delete") { _, _ -> onDelete(item) }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

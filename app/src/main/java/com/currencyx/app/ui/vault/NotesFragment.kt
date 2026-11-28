package com.currencyx.app.ui.vault

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.currencyx.app.R
import com.currencyx.app.data.local.VaultItem
import com.currencyx.app.databinding.DialogNoteBinding
import com.currencyx.app.databinding.FragmentNotesBinding
import com.currencyx.app.ui.util.collectWhenStarted
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Notes tab: text is encrypted exactly like files; titles live in the encrypted database. */
@AndroidEntryPoint
class NotesFragment : Fragment(R.layout.fragment_notes) {

    private val viewModel: VaultViewModel by activityViewModels()
    private val actions = ItemActions(this, { item, uri -> viewModel.export(item, uri) }, { viewModel.delete(it) })

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentNotesBinding.bind(view)
        val adapter = RowAdapter(R.drawable.ic_note, showSize = false, onClick = { showEditor(it) }, onLongClick = { actions.show(it) })
        b.recycler.layoutManager = LinearLayoutManager(requireContext())
        b.recycler.adapter = adapter
        b.fab.setOnClickListener { showEditor(null) }
        collectWhenStarted(viewModel.notes) {
            adapter.submitList(it)
            b.empty.isVisible = it.isEmpty()
        }
    }

    private fun showEditor(existing: VaultItem?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val dialog = DialogNoteBinding.inflate(layoutInflater)
            if (existing != null) {
                dialog.titleInput.setText(existing.displayName)
                dialog.bodyInput.setText(viewModel.readNote(existing))
            }
            val builder = MaterialAlertDialogBuilder(requireContext())
                .setView(dialog.root)
                .setPositiveButton("Save") { _, _ ->
                    viewModel.saveNote(existing, dialog.titleInput.text.toString(), dialog.bodyInput.text.toString())
                }
                .setNegativeButton("Cancel", null)
            if (existing != null) builder.setNeutralButton("Delete") { _, _ -> viewModel.delete(existing) }
            builder.show()
        }
    }
}

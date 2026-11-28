package com.currencyx.app.ui.vault

import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.currencyx.app.R
import com.currencyx.app.databinding.FragmentFilesBinding
import com.currencyx.app.ui.util.collectWhenStarted
import dagger.hilt.android.AndroidEntryPoint

/** Files tab: any file type, picked with the system document picker. */
@AndroidEntryPoint
class FilesFragment : Fragment(R.layout.fragment_files) {

    private val viewModel: VaultViewModel by activityViewModels()
    private val actions = ItemActions(this, { item, uri -> viewModel.export(item, uri) }, { viewModel.delete(it) })
    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.importFiles(uris)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentFilesBinding.bind(view)
        val adapter = RowAdapter(R.drawable.ic_file, showSize = true, onClick = { actions.show(it) }, onLongClick = { actions.show(it) })
        b.recycler.layoutManager = LinearLayoutManager(requireContext())
        b.recycler.adapter = adapter
        b.fab.setOnClickListener { picker.launch(arrayOf("*/*")) }
        collectWhenStarted(viewModel.files) {
            adapter.submitList(it)
            b.empty.isVisible = it.isEmpty()
        }
    }
}

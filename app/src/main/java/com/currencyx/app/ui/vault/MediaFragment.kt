package com.currencyx.app.ui.vault

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.currencyx.app.R
import com.currencyx.app.data.local.VaultItem
import com.currencyx.app.databinding.FragmentMediaBinding
import com.currencyx.app.ui.util.collectWhenStarted
import dagger.hilt.android.AndroidEntryPoint

/** Photos & Videos tab. Imports through the system photo picker (no storage permission needed). */
@AndroidEntryPoint
class MediaFragment : Fragment(R.layout.fragment_media) {

    private val viewModel: VaultViewModel by activityViewModels()
    private val actions = ItemActions(this, { item, uri -> viewModel.export(item, uri) }, { viewModel.delete(it) })
    private val picker = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) viewModel.importMedia(uris)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val b = FragmentMediaBinding.bind(view)
        val adapter = MediaAdapter(
            scope = viewLifecycleOwner.lifecycleScope,
            loadThumb = { viewModel.thumbnail(it) },
            onClick = { open(it) },
            onLongClick = { actions.show(it) }
        )
        b.recycler.layoutManager = GridLayoutManager(requireContext(), 3)
        b.recycler.adapter = adapter
        b.recycler.setHasFixedSize(true)
        b.recycler.setItemViewCacheSize(24)
        b.fab.setOnClickListener {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        }
        collectWhenStarted(viewModel.media) {
            adapter.submitList(it)
            b.empty.isVisible = it.isEmpty()
        }
    }

    private fun open(item: VaultItem) {
        startActivity(Intent(requireContext(), ViewerActivity::class.java).putExtra(ViewerActivity.EXTRA_ID, item.id))
    }
}

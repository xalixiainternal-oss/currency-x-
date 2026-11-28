package com.currencyx.app.ui.vault

import android.os.Bundle
import android.widget.MediaController
import androidx.activity.viewModels
import androidx.core.view.isVisible
import coil.load
import com.currencyx.app.databinding.ActivityViewerBinding
import com.currencyx.app.ui.util.SecureActivity
import com.currencyx.app.ui.util.collectWhenStarted
import dagger.hilt.android.AndroidEntryPoint
import java.nio.ByteBuffer

/** Full-screen viewer for photos (decrypted in memory) and videos (short-lived decrypted cache copy). */
@AndroidEntryPoint
class ViewerActivity : SecureActivity() {

    private lateinit var binding: ActivityViewerBinding
    private val viewModel: ViewerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        installCover()

        viewModel.load(intent.getLongExtra(EXTRA_ID, -1L))
        collectWhenStarted(viewModel.state) { render(it) }
    }

    private fun render(state: ViewerState) {
        binding.progress.isVisible = state is ViewerState.Loading
        when (state) {
            is ViewerState.Image -> {
                binding.image.isVisible = true
                binding.image.load(ByteBuffer.wrap(state.bytes))
            }
            is ViewerState.Video -> {
                binding.video.isVisible = true
                binding.video.setVideoPath(state.file.path)
                binding.video.setMediaController(MediaController(this).also { it.setAnchorView(binding.video) })
                binding.video.start()
            }
            is ViewerState.Error -> {
                binding.errorText.isVisible = true
                binding.errorText.text = state.message
            }
            ViewerState.Loading -> Unit
        }
    }

    override fun onDestroy() {
        if (isFinishing) viewModel.cleanup()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ID = "item_id"
    }
}

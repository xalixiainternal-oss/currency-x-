package com.currencyx.app.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.currencyx.app.data.repository.VaultRepository
import com.currencyx.app.domain.model.ItemType
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface ViewerState {
    data object Loading : ViewerState
    class Image(val bytes: ByteArray) : ViewerState
    class Video(val file: File) : ViewerState
    class Error(val message: String) : ViewerState
}

@HiltViewModel
class ViewerViewModel @Inject constructor(
    private val repo: VaultRepository,
    private val auth: AuthManager
) : ViewModel() {

    private val _state = MutableStateFlow<ViewerState>(ViewerState.Loading)
    val state: StateFlow<ViewerState> = _state.asStateFlow()
    private var started = false

    fun load(id: Long) {
        if (started) return
        started = true
        viewModelScope.launch {
            val profile = auth.currentProfile()
            if (profile == null) { _state.value = ViewerState.Error("Session expired"); return@launch }
            val item = repo.get(profile, id)
            if (item == null) { _state.value = ViewerState.Error("Not found"); return@launch }
            _state.value = try {
                when (item.type) {
                    ItemType.PHOTO -> ViewerState.Image(repo.readBytes(item))
                    ItemType.VIDEO -> ViewerState.Video(repo.decryptToCache(item))
                    else -> ViewerState.Error("Unsupported item")
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                ViewerState.Error("Couldn't open file")
            }
        }
    }

    /** Deletes the temporary decrypted video copy. */
    fun cleanup() = repo.clearPlaybackCache()
}

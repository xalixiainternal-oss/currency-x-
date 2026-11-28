package com.currencyx.app.ui.vault

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.currencyx.app.data.local.VaultItem
import com.currencyx.app.data.repository.VaultRepository
import com.currencyx.app.domain.model.ItemType
import com.currencyx.app.domain.model.Profile
import com.currencyx.app.security.AuthManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One ViewModel for the three vault tabs. Everything is scoped to the profile that unlocked. */
@HiltViewModel
class VaultViewModel @Inject constructor(
    private val repo: VaultRepository,
    private val auth: AuthManager
) : ViewModel() {

    // If the session vanished we fall back to the (empty) decoy vault rather than ever showing real data.
    val profile: Profile = auth.currentProfile() ?: Profile.DECOY

    val media: StateFlow<List<VaultItem>> = repo.observe(profile, ItemType.PHOTO, ItemType.VIDEO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val files: StateFlow<List<VaultItem>> = repo.observe(profile, ItemType.FILE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val notes: StateFlow<List<VaultItem>> = repo.observe(profile, ItemType.NOTE)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun importMedia(uris: List<Uri>) = import(uris, asFile = false)
    fun importFiles(uris: List<Uri>) = import(uris, asFile = true)

    private fun import(uris: List<Uri>, asFile: Boolean) {
        viewModelScope.launch {
            var ok = 0
            for (uri in uris) {
                try {
                    repo.importUri(profile, uri, asFile)
                    ok++
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                }
            }
            val failed = uris.size - ok
            _messages.emit(if (failed == 0) "Imported $ok item(s)" else "Imported $ok, $failed failed")
        }
    }

    override fun onCleared() {
        repo.clearThumbCache()
        super.onCleared()
    }

    suspend fun thumbnail(item: VaultItem): ByteArray? = repo.thumbnailBytes(item)
    suspend fun readNote(item: VaultItem): String = repo.readNote(item)

    fun saveNote(existing: VaultItem?, title: String, body: String) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch { repo.saveNote(profile, existing, title, body) }
    }

    fun delete(item: VaultItem) {
        viewModelScope.launch { repo.delete(item) }
    }

    fun export(item: VaultItem, target: Uri) {
        viewModelScope.launch {
            try {
                repo.exportTo(item, target)
                _messages.emit("Exported")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _messages.emit("Export failed")
            }
        }
    }

    /**
     * "Destroy vault". In the real vault this deletes every file, the database and the encryption
     * keys (callback gets true: the app must then exit). In the decoy vault only decoy data is
     * cleared, so the real vault is never endangered by a coerced tap (callback gets false).
     */
    fun destroy(onDone: (fullWipe: Boolean) -> Unit) {
        viewModelScope.launch {
            if (profile == Profile.REAL) {
                repo.wipeEverything()
                auth.destroyAll()
                onDone(true)
            } else {
                repo.wipeProfile(profile)
                onDone(false)
            }
        }
    }
}

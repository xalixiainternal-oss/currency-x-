package com.currencyx.app

import android.app.Application
import com.currencyx.app.data.repository.VaultRepository
import com.currencyx.app.security.EncryptionHelper
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class CurrencyXApp : Application() {

    @Inject lateinit var crypto: EncryptionHelper

    override fun onCreate() {
        super.onCreate()
        // Decrypted video playback copies never survive a process restart.
        File(cacheDir, VaultRepository.PLAYBACK_DIR).deleteRecursively()
        // Warm up the Keystore-backed prefs off the main thread so the first
        // "Convert" tap isn't slowed down by it.
        Thread {
            try { crypto.securePrefs.contains("warmup") } catch (e: Exception) { /* ignore */ }
        }.start()
    }
}

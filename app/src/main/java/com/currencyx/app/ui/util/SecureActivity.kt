package com.currencyx.app.ui.util

import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.currencyx.app.R
import com.currencyx.app.security.AuthManager
import javax.inject.Inject

/**
 * Base class for every screen behind the converter (auth, vault, viewer).
 *
 * - FLAG_SECURE: no screenshots / screen recording, and the recents thumbnail is blanked.
 * - A converter look-alike cover is drawn over the screen whenever the activity is paused.
 *   Android decides when the recents snapshot is taken, so FLAG_SECURE is the guarantee and
 *   the cover is a best-effort extra.
 * - Session guard: if the session is gone or idle for 2 minutes the screen closes itself.
 */
abstract class SecureActivity : AppCompatActivity() {

    @Inject lateinit var auth: AuthManager

    /** The auth screens run before a session exists. */
    protected open val requiresSession: Boolean = true

    private var cover: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private val idleCheck = object : Runnable {
        override fun run() {
            if (requiresSession && !auth.isSessionValid()) leave() else handler.postDelayed(this, IDLE_POLL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
        requestHighRefreshRate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
    }

    /** Call right after setContentView. */
    protected fun installCover() {
        val v = layoutInflater.inflate(R.layout.view_converter_cover, null)
        v.visibility = View.GONE
        v.isClickable = true
        v.translationZ = 1000f
        addContentView(v, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        cover = v
    }

    override fun onStart() {
        super.onStart()
        if (requiresSession && !auth.isSessionValid()) leave()
    }

    override fun onResume() {
        super.onResume()
        cover?.visibility = View.GONE
        handler.postDelayed(idleCheck, IDLE_POLL_MS)
    }

    override fun onPause() {
        cover?.visibility = View.VISIBLE
        handler.removeCallbacks(idleCheck)
        super.onPause()
    }

    /** Any touch / key counts as activity and postpones the 2-minute auto-lock. */
    override fun onUserInteraction() {
        super.onUserInteraction()
        auth.touch()
    }

    protected fun leave() {
        auth.lock()
        finish()
    }

    private companion object {
        const val IDLE_POLL_MS = 5_000L
    }
}

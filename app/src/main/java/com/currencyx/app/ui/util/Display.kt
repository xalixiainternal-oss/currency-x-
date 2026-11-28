package com.currencyx.app.ui.util

import android.app.Activity
import android.os.Build

/**
 * Asks the system for the display mode with the highest refresh rate (e.g. 120 Hz).
 * It's only a request: the OS and the user's display settings still have the final say.
 */
fun Activity.requestHighRefreshRate() {
    try {
        @Suppress("DEPRECATION")
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay
        val best = display?.supportedModes?.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    } catch (e: Exception) {
        // Not supported on this device: keep the default.
    }
}

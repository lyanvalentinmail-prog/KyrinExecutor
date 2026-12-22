package com.nexus.executor.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Restarts the floating ball after a reboot when the user left it enabled. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            OverlayController.sync(context)
        }
    }
}

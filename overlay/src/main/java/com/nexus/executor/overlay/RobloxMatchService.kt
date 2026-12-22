package com.nexus.executor.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * Listens to window-state changes of the whole device and feeds
 * [RobloxMatchState] with package + class name only (no content is read:
 * `canRetrieveWindowContent` is false in the service config).
 */
class RobloxMatchService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        RobloxMatchState.onServiceConnected()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        RobloxMatchState.onWindow(
            packageName = event.packageName?.toString(),
            className = event.className?.toString(),
            ownPackage = packageName,
        )
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        RobloxMatchState.onServiceDisconnected()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        RobloxMatchState.onServiceDisconnected()
        super.onDestroy()
    }
}

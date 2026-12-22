package com.nexus.executor.overlay

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.provider.Settings as PlatformSettings
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Facade used by the app (Settings screen, MainActivity, BootReceiver) to control
 * the floating overlay without touching service internals.
 */
object OverlayController {

    @Volatile
    private var prefs: OverlayPreferences? = null

    private val _showInMenu = MutableStateFlow(false)

    /** Mirrors [OverlayPreferences.showInMenu] so services can combine() it. */
    val showInMenu: StateFlow<Boolean> = _showInMenu.asStateFlow()

    fun init(context: Context): OverlayPreferences {
        prefs?.let { return it }
        synchronized(this) {
            prefs?.let { return it }
            val created = OverlayPreferences(context.applicationContext)
            prefs = created
            _showInMenu.value = created.showInMenu
            return created
        }
    }

    fun isEnabled(context: Context): Boolean = init(context).enabled

    /**
     * Turns the overlay on/off. When enabled and the overlay permission is
     * granted the foreground service starts; the permission itself is requested
     * from Settings (system screen) by the caller.
     */
    fun setEnabled(context: Context, enabled: Boolean) {
        val preferences = init(context)
        preferences.enabled = enabled
        if (enabled) {
            if (hasOverlayPermission(context)) {
                OverlayService.start(context)
            }
        } else {
            OverlayService.stop(context)
        }
    }

    fun setShowInMenu(context: Context, value: Boolean) {
        init(context).showInMenu = value
        _showInMenu.value = value
    }

    fun hasOverlayPermission(context: Context): Boolean =
        PlatformSettings.canDrawOverlays(context)

    /** True when our accessibility service is enabled in system settings. */
    fun isMatchDetectionEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        if (!manager.isEnabled) return false
        return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val service = info.resolveInfo?.serviceInfo ?: return@any false
                service.packageName == context.packageName &&
                    service.name == RobloxMatchService::class.java.name
            }
    }

    fun lastRobloxWindow(context: Context): String? = init(context).lastRobloxWindow

    /**
     * Reconciles service state with preferences: called from MainActivity,
     * BootReceiver and after permission changes. Idempotent.
     */
    fun sync(context: Context) {
        val enabled = isEnabled(context)
        if (enabled && hasOverlayPermission(context)) {
            OverlayService.start(context)
        } else if (!enabled) {
            OverlayService.stop(context)
        }
    }

    /** Intent that opens the "draw over other apps" system screen for this app. */
    fun overlayPermissionIntent(context: Context): Intent =
        Intent(
            PlatformSettings.ACTION_MANAGE_OVERLAY_PERMISSION_REQUEST,
            android.net.Uri.parse("package:${context.packageName}"),
        )

    /** Intent that opens the accessibility settings screen. */
    fun accessibilitySettingsIntent(): Intent =
        Intent(PlatformSettings.ACTION_ACCESSIBILITY_SETTINGS)
}

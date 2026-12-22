package com.nexus.executor.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Point
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.nexus.executor.ui.theme.NexusTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Foreground service that owns the two overlay windows:
 *
 * 1. **Ball** – small draggable violet ball (tap = open/close the executor).
 * 2. **Executor window** – Compose UI with editor / scripts / console and an X
 *    to close (the ball stays).
 *
 * Visibility is driven by [RobloxMatchState]: the ball appears while a Roblox
 * match is in the foreground (or in any Roblox window when "show in menu" is on).
 * The service only floats above other apps — scripts run in Nexus' own Luau
 * engine; nothing is injected into Roblox.
 */
class OverlayService : LifecycleService() {

    companion object {
        private const val NOTIFICATION_ID = 47
        private const val CHANNEL_ID = "nexus_overlay"
        private const val TAG = "OVERLAY"

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, OverlayService::class.java),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: OverlayPreferences

    private var ballView: ImageView? = null
    private var ballParams: WindowManager.LayoutParams? = null
    private var executorView: ComposeView? = null
    private var executorOwners: ServiceOwners? = null

    private var visibilityJob: Job? = null
    private var lastWindowJob: Job? = null
    private var receiverRegistered = false

    // Drag bookkeeping for the ball.
    private var downRawX = 0f
    private var downRawY = 0f
    private var origX = 0
    private var origY = 0
    private var dragging = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) hideBallAndWindow()
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = OverlayController.init(this)

        // startForeground() must run first (startForegroundService contract);
        // then bail out if the overlay was disabled or the permission vanished.
        startForegroundNotification()
        if (!prefs.enabled || !OverlayController.hasOverlayPermission(this)) {
            stopSelf()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(
                screenOffReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF),
                Context.RECEIVER_NOT_EXPORTED,
            )
        } else {
            registerReceiver(screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
        }
        receiverRegistered = true

        visibilityJob = lifecycleScope.launch {
            combine(RobloxMatchState.state, OverlayController.showInMenu) { state, inMenu ->
                state == RobloxWindowState.MATCH ||
                    (state == RobloxWindowState.MENU && inMenu)
            }.distinctUntilChanged().collect { show ->
                if (show) showBall() else hideBallAndWindow()
            }
        }
        lastWindowJob = lifecycleScope.launch {
            RobloxMatchState.lastWindow.collect { window ->
                if (window != null) prefs.lastRobloxWindow = window
            }
        }
    }

    override fun onDestroy() {
        visibilityJob?.cancel()
        lastWindowJob?.cancel()
        hideBallAndWindow()
        if (receiverRegistered) {
            try {
                unregisterReceiver(screenOffReceiver)
            } catch (_: Exception) {
                // Already unregistered.
            }
            receiverRegistered = false
        }
        super.onDestroy()
    }

    // ------------------------------------------------------------------ ball

    private fun showBall() {
        if (ballView != null) return
        val view = ImageView(this).apply {
            setImageResource(R.drawable.ic_nexus_ball)
            val pad = (8 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
            setOnTouchListener { v, event -> onBallTouch(v, event) }
        }
        val screen = screenSize()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (prefs.ballX >= 0) prefs.ballX else (screen.x - dp(56))
            y = if (prefs.ballY >= 0) prefs.ballY else (screen.y / 2)
        }
        try {
            wm.addView(view, params)
            ballView = view
            ballParams = params
        } catch (e: SecurityException) {
            if (OverlayDeps.isInitialized) {
                OverlayDeps.console.error(TAG, "Sin permiso de superponer apps: ${e.message}")
            }
            stopSelf()
        }
    }

    private fun hideBall() {
        val view = ballView ?: return
        try {
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
            // Window was already detached.
        }
        ballView = null
        ballParams = null
    }

    private fun onBallTouch(view: View, event: MotionEvent): Boolean {
        val params = ballParams ?: return false
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                origX = params.x
                origY = params.y
                dragging = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging) {
                    val slop = ViewConfiguration.get(this).scaledTouchSlop
                    if (dx * dx + dy * dy > slop * slop) dragging = true
                }
                if (dragging) {
                    val screen = screenSize()
                    params.x = (origX + dx.toInt())
                        .coerceIn(0, (screen.x - view.width).coerceAtLeast(0))
                    params.y = (origY + dy.toInt())
                        .coerceIn(0, (screen.y - view.height).coerceAtLeast(0))
                    try {
                        wm.updateViewLayout(view, params)
                    } catch (_: Exception) {
                        // Window went away mid-drag.
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    prefs.ballX = params.x
                    prefs.ballY = params.y
                } else {
                    toggleExecutor()
                }
                return true
            }
        }
        return false
    }

    // ---------------------------------------------------------- executor window

    private fun toggleExecutor() {
        if (executorView != null) hideExecutor() else showExecutor()
    }

    private fun showExecutor() {
        if (executorView != null) return
        val owners = ServiceOwners(this).also { it.attach() }
        val view = ComposeView(ContextThemeWrapper(this, R.style.Theme_NexusOverlay))
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(owners)
        view.setViewTreeSavedStateRegistryOwner(owners)
        view.setContent {
            NexusTheme {
                OverlayExecutorScreen(onClose = { hideExecutor() })
            }
        }
        val screen = screenSize()
        val params = WindowManager.LayoutParams(
            (screen.x * 0.94f).toInt(),
            (screen.y * 0.70f).toInt(),
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        try {
            wm.addView(view, params)
            executorView = view
            executorOwners = owners
        } catch (e: SecurityException) {
            if (OverlayDeps.isInitialized) {
                OverlayDeps.console.error(TAG, "No se pudo abrir la ventana: ${e.message}")
            }
        }
    }

    private fun hideExecutor() {
        val view = executorView ?: return
        try {
            wm.removeViewImmediate(view)
        } catch (_: Exception) {
            // Window was already detached.
        }
        executorView = null
        executorOwners = null
    }

    private fun hideBallAndWindow() {
        hideExecutor()
        hideBall()
    }

    // ---------------------------------------------------------------- helpers

    private fun startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.overlay_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pending = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nexus_ball)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .apply { if (pending != null) setContentIntent(pending) }
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun windowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_SYSTEM_ALERT
        }

    private fun screenSize(): Point =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            Point(bounds.width(), bounds.height())
        } else {
            @Suppress("DEPRECATION")
            Point().also { wm.defaultDisplay.getSize(it) }
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

/**
 * View-tree owners required to host Compose content in a window that belongs to
 * a service (there is no Activity around).
 */
private class ServiceOwners(private val owner: LifecycleOwner) :
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    override val viewModelStore = ViewModelStore()
    private val controller = SavedStateRegistryController.create(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = controller.savedStateRegistry

    override val lifecycle: Lifecycle
        get() = owner.lifecycle

    fun attach() {
        controller.performAttach()
        controller.performRestore(null)
    }
}

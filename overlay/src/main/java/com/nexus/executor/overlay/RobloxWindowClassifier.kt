package com.nexus.executor.overlay

import com.nexus.executor.config.NexusConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Result of classifying the active window for the floating ball.
 *
 * - [OUTSIDE]: another app (or nothing) is in front → hide the ball.
 * - [MENU]: Roblox is in front but not in a match (splash, login, menus).
 * - [MATCH]: a Roblox match is running → show the ball.
 * - [KEEP]: our own window changed state → keep the previous decision.
 */
enum class RobloxWindowState { OUTSIDE, MENU, MATCH, KEEP }

/**
 * Pure classifier for accessibility window events. Unit-tested on the JVM:
 * Roblox puts real matches in `com.roblox.client.startup.MainGameActivity`
 * (confirmed on current Roblox Android manifests); everything else Roblox shows
 * (ActivitySplash, login, protocol launch, web views…) counts as "not a match".
 */
object RobloxWindowClassifier {

    fun classify(packageName: String?, className: String?, ownPackage: String): RobloxWindowState {
        if (packageName == null) return RobloxWindowState.OUTSIDE
        if (packageName == ownPackage) return RobloxWindowState.KEEP
        if (packageName != NexusConfig.ROBLOX_PACKAGE) return RobloxWindowState.OUTSIDE
        if (className == null) return RobloxWindowState.MENU

        val simpleName = className.substringAfterLast('.').lowercase()
        return if (NexusConfig.ROBLOX_GAME_WINDOW_HINTS.any { simpleName.contains(it) }) {
            RobloxWindowState.MATCH
        } else {
            RobloxWindowState.MENU
        }
    }
}

/**
 * Process-wide bus between [RobloxMatchService] and [OverlayService].
 * Holds the latest window decision plus the last Roblox window seen (shown in
 * Settings for transparency/tuning).
 */
object RobloxMatchState {

    private val _state = MutableStateFlow(RobloxWindowState.OUTSIDE)
    val state: StateFlow<RobloxWindowState> = _state.asStateFlow()

    private val _lastWindow = MutableStateFlow<String?>(null)
    val lastWindow: StateFlow<String?> = _lastWindow.asStateFlow()

    fun onWindow(packageName: String?, className: String?, ownPackage: String) {
        if (packageName == NexusConfig.ROBLOX_PACKAGE && className != null) {
            _lastWindow.value = className
        }
        val result = RobloxWindowClassifier.classify(packageName, className, ownPackage)
        if (result != RobloxWindowState.KEEP) {
            _state.value = result
        }
    }

    /** The accessibility service connected: no fresh window info yet → hide. */
    fun onServiceConnected() {
        _state.value = RobloxWindowState.OUTSIDE
    }

    /** The accessibility service went away: detection unavailable → hide. */
    fun onServiceDisconnected() {
        _state.value = RobloxWindowState.OUTSIDE
    }
}

package com.nexus.executor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.console.ConsoleStore
import com.nexus.executor.engine.LuauEngine
import com.nexus.executor.storage.SettingsStore

/** User-tunable execution limits + console/engine maintenance actions. */
class SettingsViewModel(
    private val store: SettingsStore = NexusGraph.settings,
    private val console: ConsoleStore = NexusGraph.console,
    private val engine: LuauEngine = NexusGraph.engine,
) : ViewModel() {

    var timeoutMs by mutableStateOf(store.timeoutMs)
        private set

    var memoryBytes by mutableStateOf(store.memoryBytes)
        private set

    fun setTimeout(value: Int) {
        timeoutMs = value.coerceIn(NexusConfig.MIN_TIMEOUT_MS, NexusConfig.MAX_TIMEOUT_MS)
        store.timeoutMs = timeoutMs
    }

    fun setMemory(value: Long) {
        memoryBytes = value.coerceIn(NexusConfig.MIN_MEMORY_BYTES, NexusConfig.MAX_MEMORY_BYTES)
        store.memoryBytes = memoryBytes
    }

    fun resetLimits() {
        store.resetToDefaults()
        timeoutMs = store.timeoutMs
        memoryBytes = store.memoryBytes
        console.info(TAG, "Límites restaurados a los valores por defecto")
    }

    fun clearConsole() {
        console.clear()
    }

    fun resetEngine() {
        engine.reset()
        console.info(TAG, "Motor de Luau reiniciado")
    }

    val engineMemoryUsed: Long get() = engine.memoryUsed()

    val versionName: String get() = NexusConfig.VERSION_NAME
    val luauVersion: String get() = NexusConfig.LUAU_VERSION

    private companion object {
        const val TAG = "SETTINGS"
    }
}

package com.nexus.executor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.console.ConsoleStore
import com.nexus.executor.engine.LuauEngine
import com.nexus.executor.scripts.ScriptRepository
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.storage.SettingsStore

/** State for the home screen: recents, engine status and quick actions. */
class HomeViewModel(
    private val repository: ScriptRepository = NexusGraph.scripts,
    private val engine: LuauEngine = NexusGraph.engine,
    val console: ConsoleStore = NexusGraph.console,
    private val settings: SettingsStore = NexusGraph.settings,
) : ViewModel() {

    var recents by mutableStateOf<List<ScriptMeta>>(emptyList())
        private set

    var memoryUsedBytes by mutableStateOf(0L)
        private set

    val engineRunning = engine.isRunning

    val luauVersion: String get() = NexusConfig.LUAU_VERSION

    val limits: Pair<Int, Long> get() = settings.timeoutMs to settings.memoryBytes

    init {
        refresh()
    }

    fun refresh() {
        recents = repository.recentScripts(5)
        memoryUsedBytes = engine.memoryUsed()
    }

    fun resetEngine() {
        engine.reset()
        memoryUsedBytes = engine.memoryUsed()
        console.info("ENGINE", "Motor reiniciado por el usuario")
    }
}

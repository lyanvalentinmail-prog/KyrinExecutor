package com.nexus.executor.overlay

import com.nexus.executor.console.ConsoleStore
import com.nexus.executor.engine.LuauEngine
import com.nexus.executor.scripts.ScriptRepository
import com.nexus.executor.storage.SettingsStore

/**
 * Dependencies of the overlay, injected once by the app process
 * (see `NexusApplication`). The overlay module never depends on `:app`,
 * so the composition root lives on the app side.
 */
object OverlayDeps {

    lateinit var console: ConsoleStore
        private set
    lateinit var scripts: ScriptRepository
        private set
    lateinit var engine: LuauEngine
        private set
    lateinit var settings: SettingsStore
        private set

    @Volatile
    var isInitialized: Boolean = false
        private set

    fun init(
        console: ConsoleStore,
        scripts: ScriptRepository,
        engine: LuauEngine,
        settings: SettingsStore,
    ) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return
            this.console = console
            this.scripts = scripts
            this.engine = engine
            this.settings = settings
            isInitialized = true
        }
    }
}

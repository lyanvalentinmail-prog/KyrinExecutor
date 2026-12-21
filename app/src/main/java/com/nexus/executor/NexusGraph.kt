package com.nexus.executor

import android.content.Context
import com.nexus.executor.console.ConsoleStore
import com.nexus.executor.engine.LuauEngine
import com.nexus.executor.scripts.ScriptRepository
import com.nexus.executor.storage.ScriptStorage
import com.nexus.executor.storage.SettingsStore
import java.io.File

/**
 * Composition root: builds the object graph exactly once, when the process starts.
 * ViewModels read their dependencies from here through default constructor parameters.
 */
object NexusGraph {

    @Volatile
    private var initialized = false

    lateinit var settings: SettingsStore
        private set
    lateinit var console: ConsoleStore
        private set
    lateinit var scripts: ScriptRepository
        private set
    lateinit var engine: LuauEngine
        private set

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            val storageDir = File(appContext.filesDir, com.nexus.executor.config.NexusConfig.STORAGE_DIR)

            settings = SettingsStore(appContext)
            console = ConsoleStore()
            scripts = ScriptRepository(ScriptStorage(storageDir))
            engine = LuauEngine.create(console)

            // Make sure a project exists so scripts can be saved from the first launch.
            scripts.ensureDefaultProject()

            console.info("ENGINE", "Nexus Executor listo · Luau ${com.nexus.executor.config.NexusConfig.LUAU_VERSION}")
            initialized = true
        }
    }
}

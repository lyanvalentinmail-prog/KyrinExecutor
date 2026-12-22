package com.nexus.executor

import android.app.Application
import com.nexus.executor.overlay.OverlayDeps

class NexusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NexusGraph.init(this)
        OverlayDeps.init(
            console = NexusGraph.console,
            scripts = NexusGraph.scripts,
            engine = NexusGraph.engine,
            settings = NexusGraph.settings,
        )
    }
}

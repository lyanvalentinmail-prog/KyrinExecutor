package com.nexus.executor

import android.app.Application

class NexusApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NexusGraph.init(this)
    }
}

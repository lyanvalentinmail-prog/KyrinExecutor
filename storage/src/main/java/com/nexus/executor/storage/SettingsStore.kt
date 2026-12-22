package com.nexus.executor.storage

import android.content.Context
import android.content.SharedPreferences
import com.nexus.executor.config.NexusConfig

/**
 * Persists user-tunable execution limits using SharedPreferences.
 * Values are clamped to the ranges declared in [NexusConfig].
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(NexusConfig.SETTINGS_FILE, Context.MODE_PRIVATE)

    var timeoutMs: Int
        get() = prefs.getInt(KEY_TIMEOUT, NexusConfig.DEFAULT_TIMEOUT_MS)
            .coerceIn(NexusConfig.MIN_TIMEOUT_MS, NexusConfig.MAX_TIMEOUT_MS)
        set(value) {
            prefs.edit().putInt(
                KEY_TIMEOUT,
                value.coerceIn(NexusConfig.MIN_TIMEOUT_MS, NexusConfig.MAX_TIMEOUT_MS),
            ).apply()
        }

    var memoryBytes: Long
        get() = prefs.getLong(KEY_MEMORY, NexusConfig.DEFAULT_MEMORY_BYTES)
            .coerceIn(NexusConfig.MIN_MEMORY_BYTES, NexusConfig.MAX_MEMORY_BYTES)
        set(value) {
            prefs.edit().putLong(
                KEY_MEMORY,
                value.coerceIn(NexusConfig.MIN_MEMORY_BYTES, NexusConfig.MAX_MEMORY_BYTES),
            ).apply()
        }

    fun resetToDefaults() {
        prefs.edit()
            .putInt(KEY_TIMEOUT, NexusConfig.DEFAULT_TIMEOUT_MS)
            .putLong(KEY_MEMORY, NexusConfig.DEFAULT_MEMORY_BYTES)
            .apply()
    }

    private companion object {
        const val KEY_TIMEOUT = "exec_timeout_ms"
        const val KEY_MEMORY = "exec_memory_bytes"
    }
}

package com.nexus.executor.console

import com.nexus.executor.config.NexusConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory console log with level filters and history.
 *
 * - Keeps at most [NexusConfig.CONSOLE_MAX_ENTRIES] entries (oldest dropped).
 * - Filters are additive: an empty set means "show everything".
 * - Thread-safe: written from the engine thread, observed from the UI.
 */
class ConsoleStore : ConsoleSink {

    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    private val _filters = MutableStateFlow<Set<LogLevel>>(emptySet())
    val filters: StateFlow<Set<LogLevel>> = _filters.asStateFlow()

    private var nextId = 0L

    override fun info(tag: String, message: String) = append(LogLevel.INFO, tag, message)

    override fun result(tag: String, message: String) = append(LogLevel.RESULT, tag, message)

    override fun warn(tag: String, message: String) = append(LogLevel.WARN, tag, message)

    override fun error(tag: String, message: String) = append(LogLevel.ERROR, tag, message)

    private fun append(level: LogLevel, tag: String, message: String) {
        val entry = LogEntry(
            id = nextId++,
            timestampMs = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
        )
        _entries.update { current ->
            val next = current + entry
            if (next.size > NexusConfig.CONSOLE_MAX_ENTRIES) {
                next.takeLast(NexusConfig.CONSOLE_MAX_ENTRIES)
            } else {
                next
            }
        }
    }

    /** Entries after the active level filters are applied. */
    fun visibleEntries(all: List<LogEntry>, activeFilters: Set<LogLevel>): List<LogEntry> {
        if (activeFilters.isEmpty()) return all
        return all.filter { it.level in activeFilters }
    }

    /** Toggles one level inside the filter set (empty set = no filtering). */
    fun toggleFilter(level: LogLevel) {
        _filters.update { current ->
            if (level in current) current - level else current + level
        }
    }

    fun clearFilters() {
        _filters.value = emptySet()
    }

    fun clear() {
        _entries.value = emptyList()
    }

    fun size(): Int = _entries.value.size
}

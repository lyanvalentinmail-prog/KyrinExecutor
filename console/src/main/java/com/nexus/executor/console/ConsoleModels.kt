package com.nexus.executor.console

/** Severity of a console entry – also used as the filter set. */
enum class LogLevel { INFO, RESULT, WARN, ERROR }

/** One line shown in the console. */
data class LogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

/**
 * Sink used by the execution engine to report progress without depending on Compose.
 * Implemented by [ConsoleStore].
 */
interface ConsoleSink {
    fun info(tag: String, message: String)
    fun result(tag: String, message: String)
    fun warn(tag: String, message: String)
    fun error(tag: String, message: String)
}

package com.nexus.executor.engine

/**
 * Abstraction over the native engine so the Kotlin layer can be unit-tested
 * with a fake implementation (no JNI / Android runtime required).
 */
interface LuauBridge {
    /** Runs [code] and returns the raw JSON produced by the native layer. */
    fun execute(code: String, timeoutMs: Int, memoryLimitBytes: Long): String

    /** Requests cancellation of the run in progress (thread-safe). */
    fun cancel()

    /** Drops the Lua state so the next run starts isolated. */
    fun reset()

    /** Current heap usage of the engine in bytes. */
    fun memoryUsed(): Long

    /** Releases native resources. */
    fun close()
}

package com.nexus.executor.engine

import com.nexus.executor.console.ConsoleSink
import com.nexus.executor.config.NexusConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * High-level asynchronous execution API used by the UI.
 *
 * - Runs scripts off the main thread ([Dispatchers.IO]).
 * - Serializes executions with a [Mutex] (the native state is not re-entrant).
 * - Streams progress into the console ([ConsoleSink]) and exposes [isRunning].
 * - Enforces the time/memory limits configured by the user.
 */
class LuauEngine(
    private val bridge: LuauBridge,
    private val console: ConsoleSink,
) {
    private val mutex = Mutex()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /**
     * Executes [code] and returns the structured result.
     * Never throws for script-level problems – errors arrive in [ExecutionResult].
     */
    suspend fun execute(
        code: String,
        timeoutMs: Int = NexusConfig.DEFAULT_TIMEOUT_MS,
        memoryLimitBytes: Long = NexusConfig.DEFAULT_MEMORY_BYTES,
    ): ExecutionResult = withContext(Dispatchers.IO) {
        _isRunning.value = true
        console.info(TAG, "Ejecutando script (${code.length} caracteres, límite ${timeoutMs} ms / ${memoryLimitBytes / (1024 * 1024)} MB)")
        try {
            mutex.withLock {
                val raw = bridge.execute(code, timeoutMs, memoryLimitBytes)
                val result = ExecutionResult.fromJson(raw)
                publish(result)
                result
            }
        } catch (t: Throwable) {
            val failure = ExecutionResult(
                status = ExecStatus.InternalError,
                error = t.message ?: t.toString(),
                output = emptyList(),
                returns = emptyList(),
                durationMs = 0.0,
                memoryBytes = 0L,
            )
            console.error(TAG, "Fallo del motor: ${failure.error}")
            failure
        } finally {
            _isRunning.value = false
        }
    }

    /** Stops the script currently running (no-op when idle). */
    fun cancel() {
        bridge.cancel()
        console.warn(TAG, "Cancelación solicitada")
    }

    /** Clears the Lua state (globals from previous runs are lost). */
    fun reset() {
        bridge.reset()
        console.info(TAG, "Estado de Lua reiniciado")
    }

    fun memoryUsed(): Long = bridge.memoryUsed()

    fun close() {
        bridge.close()
    }

    private fun publish(result: ExecutionResult) {
        result.output.forEach { line ->
            // `warn()` lines are prefixed by the engine with "WARN: " – keep them distinguishable.
            if (line.startsWith(WARN_PREFIX)) {
                console.warn(TAG, line.removePrefix(WARN_PREFIX))
            } else {
                console.info(TAG, line)
            }
        }

        when (result.status) {
            ExecStatus.Ok -> {
                if (result.returns.isNotEmpty()) {
                    console.result(TAG, result.returns.joinToString("\n"))
                }
                console.info(
                    TAG,
                    "OK · ${"%.1f".format(result.durationMs)} ms · " +
                        "${result.memoryBytes / 1024} KB",
                )
            }
            ExecStatus.Cancelled -> console.warn(TAG, "Ejecución cancelada")
            else -> console.error(TAG, "[${result.status.label}] ${result.error}")
        }
    }

    companion object {
        private const val TAG = "EXEC"
        private const val WARN_PREFIX = "WARN: "

        /** Production factory: real JNI bridge. */
        fun create(console: ConsoleSink): LuauEngine =
            LuauEngine(NativeLuauBridge(), console)
    }
}

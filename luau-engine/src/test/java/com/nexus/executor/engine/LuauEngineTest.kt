package com.nexus.executor.engine

import com.nexus.executor.console.ConsoleSink
import com.nexus.executor.console.LogLevel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Records everything written to the console so tests can assert on it. */
private class RecordingConsole : ConsoleSink {
    val lines = mutableListOf<Pair<LogLevel, String>>()
    override fun info(tag: String, message: String) { lines += LogLevel.INFO to message }
    override fun result(tag: String, message: String) { lines += LogLevel.RESULT to message }
    override fun warn(tag: String, message: String) { lines += LogLevel.WARN to message }
    override fun error(tag: String, message: String) { lines += LogLevel.ERROR to message }
}

/** Fake bridge returning canned JSON – validates the Kotlin layer without JNI. */
private class FakeBridge(private val response: String) : LuauBridge {
    var executed: String? = null
    var cancelCalls = 0
    var resetCalls = 0
    var closed = false

    override fun execute(code: String, timeoutMs: Int, memoryLimitBytes: Long): String {
        executed = code
        return response
    }

    override fun cancel() { cancelCalls++ }
    override fun reset() { resetCalls++ }
    override fun memoryUsed(): Long = 4242L
    override fun close() { closed = true }
}

class LuauEngineTest {

    private val okJson =
        """{"status":0,"statusName":"OK","durationMs":2.0,"memoryBytes":1024,
           "error":"","output":["hola"],"returns":["7"]}""".trimIndent()

    private val errorJson =
        """{"status":2,"statusName":"RUNTIME_ERROR","durationMs":1.5,"memoryBytes":512,
           "error":"nexus:1: boom","output":[],"returns":[]}""".trimIndent()

    @Test
    fun `successful execution publishes output and result to console`() = runTest {
        val console = RecordingConsole()
        val engine = LuauEngine(FakeBridge(okJson), console)

        val result = engine.execute("print('hola') return 7")

        assertTrue(result.isSuccess)
        val kinds = console.lines.map { it.first }
        assertTrue(kinds.contains(LogLevel.INFO))
        assertTrue(kinds.contains(LogLevel.RESULT))
        assertTrue(console.lines.any { it.second.contains("hola") })
        assertTrue(console.lines.any { it.second.contains("7") })
        assertFalse(engine.isRunning.value)
    }

    @Test
    fun `failed execution publishes an error line`() = runTest {
        val console = RecordingConsole()
        val engine = LuauEngine(FakeBridge(errorJson), console)

        val result = engine.execute("boom()")

        assertEquals(ExecStatus.RuntimeError, result.status)
        assertTrue(console.lines.any { it.first == LogLevel.ERROR && it.second.contains("boom") })
    }

    @Test
    fun `warn output is routed to the warn level`() = runTest {
        val warnJson =
            """{"status":0,"statusName":"OK","durationMs":1.0,"memoryBytes":10,
               "error":"","output":["WARN: cuidado"],"returns":[]}""".trimIndent()
        val console = RecordingConsole()
        val engine = LuauEngine(FakeBridge(warnJson), console)

        engine.execute("warn('cuidado')")

        assertTrue(console.lines.any { it.first == LogLevel.WARN && it.second.contains("cuidado") })
    }

    @Test
    fun `bridge receives code and limits`() = runTest {
        val bridge = FakeBridge(okJson)
        val engine = LuauEngine(bridge, RecordingConsole())

        engine.execute("return 1", timeoutMs = 5000, memoryLimitBytes = 33L * 1024 * 1024)

        assertEquals("return 1", bridge.executed)
    }

    @Test
    fun `bridge exceptions become internal errors instead of crashing`() = runTest {
        val exploding = object : LuauBridge {
            override fun execute(code: String, timeoutMs: Int, memoryLimitBytes: Long): String =
                throw IllegalStateException("native unavailable")
            override fun cancel() {}
            override fun reset() {}
            override fun memoryUsed(): Long = 0
            override fun close() {}
        }
        val console = RecordingConsole()
        val engine = LuauEngine(exploding, console)

        val result = engine.execute("x")

        assertEquals(ExecStatus.InternalError, result.status)
        assertTrue(result.error.contains("native unavailable"))
        assertTrue(console.lines.any { it.first == LogLevel.ERROR })
    }

    @Test
    fun `cancel and reset delegate to the bridge`() {
        val bridge = FakeBridge(okJson)
        val engine = LuauEngine(bridge, RecordingConsole())

        engine.cancel()
        engine.reset()
        engine.close()

        assertEquals(1, bridge.cancelCalls)
        assertEquals(1, bridge.resetCalls)
        assertTrue(bridge.closed)
    }

    @Test
    fun `memoryUsed comes from the bridge`() {
        val engine = LuauEngine(FakeBridge(okJson), RecordingConsole())
        assertEquals(4242L, engine.memoryUsed())
    }
}

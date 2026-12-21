package com.nexus.executor.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExecutionResultTest {

    @Test
    fun `parses a successful result`() {
        val json = """
            {"status":0,"statusName":"OK","durationMs":12.5,"memoryBytes":2048,
             "error":"","output":["hello","line2"],"returns":["42","true"]}
        """.trimIndent()

        val result = ExecutionResult.fromJson(json)
        assertEquals(ExecStatus.Ok, result.status)
        assertTrue(result.isSuccess)
        assertEquals(listOf("hello", "line2"), result.output)
        assertEquals(listOf("42", "true"), result.returns)
        assertEquals(12.5, result.durationMs, 0.001)
        assertEquals(2048L, result.memoryBytes)
        assertEquals("", result.error)
    }

    @Test
    fun `parses an error result`() {
        val json = """{"status":2,"statusName":"RUNTIME_ERROR","durationMs":3.0,
            "memoryBytes":100,"error":"nexus:1: boom","output":[],"returns":[]}"""
            .trimIndent()

        val result = ExecutionResult.fromJson(json)
        assertEquals(ExecStatus.RuntimeError, result.status)
        assertFalse(result.isSuccess)
        assertEquals("nexus:1: boom", result.error)
        assertTrue(result.output.isEmpty())
    }

    @Test
    fun `maps every native status code`() {
        assertEquals(ExecStatus.Ok, ExecStatus.fromCode(0))
        assertEquals(ExecStatus.SyntaxError, ExecStatus.fromCode(1))
        assertEquals(ExecStatus.RuntimeError, ExecStatus.fromCode(2))
        assertEquals(ExecStatus.Timeout, ExecStatus.fromCode(3))
        assertEquals(ExecStatus.MemoryLimit, ExecStatus.fromCode(4))
        assertEquals(ExecStatus.Cancelled, ExecStatus.fromCode(5))
        assertEquals(ExecStatus.InternalError, ExecStatus.fromCode(6))
        // Unknown codes degrade to internal error instead of crashing
        assertEquals(ExecStatus.InternalError, ExecStatus.fromCode(99))
    }

    @Test
    fun `handles output with special characters`() {
        val json = """{"status":0,"statusName":"OK","durationMs":1.0,"memoryBytes":10,
            "error":"","output":["quote \" backslash \\ newline \n tab \t"],
            "returns":[]}"""
            .trimIndent()

        val result = ExecutionResult.fromJson(json)
        assertEquals(1, result.output.size)
        val line = result.output[0]
        assertTrue(line.contains("\""))
        assertTrue(line.contains("\\"))
        assertTrue(line.contains("\n"))
        assertTrue(line.contains("\t"))
    }

    @Test
    fun `missing arrays degrade to empty lists`() {
        val json = """{"status":0,"durationMs":0.0,"memoryBytes":0,"error":""}"""
        val result = ExecutionResult.fromJson(json)
        assertTrue(result.output.isEmpty())
        assertTrue(result.returns.isEmpty())
    }
}

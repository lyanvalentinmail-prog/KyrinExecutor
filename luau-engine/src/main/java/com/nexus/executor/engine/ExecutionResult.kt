package com.nexus.executor.engine

import org.json.JSONObject

/** Outcome of one script execution. */
data class ExecutionResult(
    val status: ExecStatus,
    val error: String,
    val output: List<String>,
    val returns: List<String>,
    val durationMs: Double,
    val memoryBytes: Long,
) {
    val isSuccess: Boolean get() = status == ExecStatus.Ok

    companion object {
        fun fromJson(json: String): ExecutionResult {
            val obj = JSONObject(json)
            val status = ExecStatus.fromCode(obj.optInt("status", ExecStatus.InternalError.code))
            return ExecutionResult(
                status = status,
                error = obj.optString("error", ""),
                output = obj.optJSONArray("output").toStringList(),
                returns = obj.optJSONArray("returns").toStringList(),
                durationMs = obj.optDouble("durationMs", 0.0),
                memoryBytes = obj.optLong("memoryBytes", 0L),
            )
        }

        private fun org.json.JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return (0 until length()).map { optString(it, "") }
        }
    }
}

/** Mirrors nexus::ExecStatus in kyrin_engine.h – keep both in sync. */
enum class ExecStatus(val code: Int, val label: String) {
    Ok(0, "OK"),
    SyntaxError(1, "Error de sintaxis"),
    RuntimeError(2, "Error en ejecución"),
    Timeout(3, "Tiempo agotado"),
    MemoryLimit(4, "Límite de memoria"),
    Cancelled(5, "Cancelado"),
    InternalError(6, "Error interno"),
    ;

    companion object {
        fun fromCode(code: Int): ExecStatus =
            entries.firstOrNull { it.code == code } ?: InternalError
    }
}

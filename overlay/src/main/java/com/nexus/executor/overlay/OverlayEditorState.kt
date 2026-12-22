package com.nexus.executor.overlay

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.engine.ExecutionResult
import com.nexus.executor.storage.ScriptMeta
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide editor state for the floating executor window. It survives
 * window close/reopen (same lifetime as the service) and mirrors the core of
 * the main EditorViewModel: buffer, save/open without dialogs and execution
 * through the shared [com.nexus.executor.engine.LuauEngine].
 */
object OverlayEditorState {

    private const val TAG = "OVERLAY"

    var editorValue by mutableStateOf(TextFieldValue(text = ""))
        private set

    var currentScriptId by mutableStateOf<String?>(null)
        private set

    var currentScriptName by mutableStateOf<String?>(null)
        private set

    var isDirty by mutableStateOf(false)
        private set

    var lastResult by mutableStateOf<ExecutionResult?>(null)
        private set

    val isRunning: StateFlow<Boolean>
        get() = OverlayDeps.engine.isRunning

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    // ---------------------------------------------------------------- editing

    fun onValueChange(value: TextFieldValue) {
        if (value.text != editorValue.text) {
            isDirty = true
        }
        editorValue = value
    }

    fun clear() {
        editorValue = TextFieldValue(text = "")
        isDirty = currentScriptId != null
        OverlayDeps.console.info(TAG, "Editor limpiado")
    }

    // ------------------------------------------------------------------ save

    /**
     * Saves the current buffer. Without a bound script it creates one with a
     * free name ("script", "script 2", …) — the overlay cannot host dialogs.
     * Returns the persisted metadata (or null when storage failed).
     */
    fun save(): ScriptMeta? {
        val scripts = OverlayDeps.scripts
        val console = OverlayDeps.console
        val id = currentScriptId
        return if (id != null) {
            scripts.saveScript(id, editorValue.text)?.also {
                isDirty = false
                console.info(TAG, "Guardado: ${currentScriptName ?: id}")
            }
        } else {
            val name = uniqueScriptName(scripts.listScripts().mapTo(HashSet()) { it.name })
            val meta = scripts.createScript(name, editorValue.text)
            currentScriptId = meta.id
            currentScriptName = meta.name
            isDirty = false
            console.info(TAG, "Creado y guardado: ${meta.name}")
            meta
        }
    }

    private fun uniqueScriptName(used: HashSet<String>): String {
        val base = NexusConfig.DEFAULT_SCRIPT_NAME
        if (base !in used) return base
        var index = 2
        while ("$base $index" in used) index++
        return "$base $index"
    }

    // ------------------------------------------------------------------ open

    fun loadScript(id: String) {
        val content = OverlayDeps.scripts.readScript(id) ?: run {
            OverlayDeps.console.error(TAG, "No se pudo abrir el script: $id")
            return
        }
        val meta = OverlayDeps.scripts.getScript(id)
        editorValue = TextFieldValue(text = content, selection = TextRange(content.length))
        currentScriptId = id
        currentScriptName = meta?.name
        isDirty = false
        OverlayDeps.console.info(TAG, "Abierto: ${meta?.name ?: id}")
    }

    fun scripts(): List<ScriptMeta> = OverlayDeps.scripts.listScripts()

    // -------------------------------------------------------------- execute

    fun execute() {
        val code = editorValue.text
        val console = OverlayDeps.console
        if (code.isBlank()) {
            console.warn(TAG, "No hay nada que ejecutar")
            return
        }
        if (OverlayDeps.engine.isRunning.value) {
            console.warn(TAG, "Ya hay una ejecución en curso")
            return
        }
        scope.launch {
            lastResult = OverlayDeps.engine.execute(
                code = code,
                timeoutMs = OverlayDeps.settings.timeoutMs,
                memoryLimitBytes = OverlayDeps.settings.memoryBytes,
            )
        }
    }

    fun cancelExecution() {
        OverlayDeps.engine.cancel()
    }
}

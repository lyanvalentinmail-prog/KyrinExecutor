package com.nexus.executor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.console.ConsoleStore
import com.nexus.executor.engine.ExecutionResult
import com.nexus.executor.engine.LuauEngine
import com.nexus.executor.scripts.ScriptRepository
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.storage.SettingsStore
import kotlinx.coroutines.launch

/**
 * Editor screen state: text buffer, current script, save/open flows and execution.
 * The buffer keeps cursor/selection ([TextFieldValue]) so editing stays natural.
 */
class EditorViewModel(
    private val repository: ScriptRepository = NexusGraph.scripts,
    private val engine: LuauEngine = NexusGraph.engine,
    val console: ConsoleStore = NexusGraph.console,
    private val settings: SettingsStore = NexusGraph.settings,
) : ViewModel() {

    var editorValue by mutableStateOf(TextFieldValue(text = NexusConfig.SAMPLE_SCRIPT))
        private set

    var currentScriptId by mutableStateOf<String?>(null)
        private set

    var currentScriptName by mutableStateOf<String?>(null)
        private set

    var isDirty by mutableStateOf(false)
        private set

    var lastResult by mutableStateOf<ExecutionResult?>(null)
        private set

    /** Emits once when the user presses SAVE without a stored script (dialog needed). */
    var saveDialogRequested by mutableStateOf(false)

    val isRunning = engine.isRunning

    val text: String get() = editorValue.text

    // ------------------------------------------------------------------ editing

    fun onValueChange(value: TextFieldValue) {
        if (value.text != editorValue.text) {
            isDirty = true
        }
        editorValue = value
    }

    fun clear() {
        editorValue = TextFieldValue(text = "")
        isDirty = currentScriptId != null
        console.info(TAG, "Editor limpiado")
    }

    fun loadSample() {
        editorValue = TextFieldValue(text = NexusConfig.SAMPLE_SCRIPT)
        currentScriptId = null
        currentScriptName = null
        isDirty = false
        console.info(TAG, "Script de ejemplo cargado")
    }

    // -------------------------------------------------------------------- save

    /**
     * Saves the current buffer. Returns true when persisted; false when the
     * caller must collect a name (no script bound yet).
     */
    fun save(): Boolean {
        val id = currentScriptId ?: return false.also { saveDialogRequested = true }
        repository.saveScript(id, editorValue.text)
        isDirty = false
        console.info(TAG, "Guardado: ${currentScriptName ?: id}")
        return true
    }

    fun saveAs(name: String, projectId: String?) {
        val meta = repository.createScript(name, editorValue.text, projectId)
        currentScriptId = meta.id
        currentScriptName = meta.name
        isDirty = false
        saveDialogRequested = false
        console.info(TAG, "Creado y guardado: ${meta.name}")
    }

    fun dismissSaveDialog() {
        saveDialogRequested = false
    }

    // --------------------------------------------------------------------- open

    fun openScript(id: String) {
        val content = repository.readScript(id) ?: run {
            console.error(TAG, "No se pudo abrir el script: $id")
            return
        }
        val meta = repository.getScript(id)
        editorValue = TextFieldValue(text = content, selection = TextRange(content.length))
        currentScriptId = id
        currentScriptName = meta?.name
        isDirty = false
        console.info(TAG, "Abierto: ${meta?.name ?: id}")
    }

    fun newScript() {
        editorValue = TextFieldValue(text = "")
        currentScriptId = null
        currentScriptName = null
        isDirty = false
    }

    fun allScripts(): List<ScriptMeta> = repository.listScripts()

    fun exportPayload(): ScriptRepository.ExportPayload? {
        val id = currentScriptId ?: return ScriptRepository.ExportPayload(
            fileName = "${NexusConfig.DEFAULT_SCRIPT_NAME}.${NexusConfig.DEFAULT_SCRIPT_EXTENSION}",
            content = editorValue.text,
        )
        return repository.exportScript(id)
    }

    fun onImported(meta: ScriptMeta) {
        openScript(meta.id)
    }

    // ----------------------------------------------------------------- execute

    fun execute() {
        val code = editorValue.text
        if (code.isBlank()) {
            console.warn(TAG, "No hay nada que ejecutar")
            return
        }
        if (engine.isRunning.value) {
            console.warn(TAG, "Ya hay una ejecución en curso")
            return
        }
        viewModelScope.launch {
            lastResult = engine.execute(
                code = code,
                timeoutMs = settings.timeoutMs,
                memoryLimitBytes = settings.memoryBytes,
            )
        }
    }

    fun cancelExecution() {
        engine.cancel()
    }

    fun toggleConsoleReset() {
        engine.reset()
    }

    private companion object {
        const val TAG = "EDITOR"
    }
}

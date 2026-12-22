package com.nexus.executor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.nexus.executor.console.ConsoleStore
import com.nexus.executor.scripts.ScriptRepository
import com.nexus.executor.storage.Project
import com.nexus.executor.storage.ScriptMeta

/** State for the scripts screen: projects, script list, import/export operations. */
class ScriptsViewModel(
    private val repository: ScriptRepository = NexusGraph.scripts,
    private val console: ConsoleStore = NexusGraph.console,
) : ViewModel() {

    var projects by mutableStateOf<List<Project>>(emptyList())
        private set

    var scripts by mutableStateOf<List<ScriptMeta>>(emptyList())
        private set

    /** null = show scripts of every project. */
    var selectedProjectId by mutableStateOf<String?>(null)

    init {
        refresh()
    }

    fun refresh() {
        repository.ensureDefaultProject()
        projects = repository.listProjects()
        scripts = repository.listScripts(selectedProjectId)
    }

    fun selectProject(projectId: String?) {
        selectedProjectId = projectId
        scripts = repository.listScripts(projectId)
    }

    // --------------------------------------------------------------- projects

    fun createProject(name: String) {
        if (name.isBlank()) return
        repository.createProject(name)
        refresh()
        console.info(TAG, "Proyecto creado: ${name.trim()}")
    }

    fun renameProject(projectId: String, name: String) {
        if (name.isBlank()) return
        repository.renameProject(projectId, name)
        refresh()
    }

    fun deleteProject(projectId: String) {
        repository.deleteProject(projectId)
        if (selectedProjectId == projectId) selectedProjectId = null
        refresh()
        console.warn(TAG, "Proyecto eliminado")
    }

    // ---------------------------------------------------------------- scripts

    fun createScript(name: String): ScriptMeta? {
        if (name.isBlank()) return null
        val meta = repository.createScript(name, "")
        refresh()
        console.info(TAG, "Script creado: ${meta.name}")
        return meta
    }

    fun deleteScript(id: String) {
        val name = repository.getScript(id)?.name ?: id
        repository.deleteScript(id)
        refresh()
        console.warn(TAG, "Script eliminado: $name")
    }

    fun renameScript(id: String, name: String) {
        if (name.isBlank()) return
        repository.renameScript(id, name)
        refresh()
    }

    // ------------------------------------------------------------ import/export

    /**
     * Imports a file chosen with the Storage Access Framework.
     * Returns an error message when the extension is not .lua/.luau.
     */
    fun importScript(displayName: String, content: String): String? {
        val meta = repository.importScript(displayName, content, selectedProjectId)
            ?: return "Extensión no soportada: usa .lua o .luau"
        refresh()
        console.info(TAG, "Importado: ${meta.name}")
        return null
    }

    fun exportScript(id: String): ScriptRepository.ExportPayload? = repository.exportScript(id)

    fun scriptsOf(projectId: String): List<ScriptMeta> = scripts.filter { it.projectId == projectId }

    private companion object {
        const val TAG = "SCRIPTS"
    }
}

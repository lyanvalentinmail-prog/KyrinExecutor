package com.nexus.executor.scripts

import com.nexus.executor.config.NexusConfig
import com.nexus.executor.storage.Project
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.storage.ScriptStorage
import java.io.File

/**
 * High-level script management: validates names, guarantees a default project,
 * exposes recents and the import/export payloads used by the UI.
 */
class ScriptRepository(private val storage: ScriptStorage) {

    /** Returns the default project, creating it on first use. */
    fun ensureDefaultProject(): Project {
        val existing = storage.listProjects()
        return existing.firstOrNull() ?: storage.createProject(NexusConfig.DEFAULT_PROJECT_NAME)
    }

    fun listProjects(): List<Project> = storage.listProjects()

    fun createProject(name: String): Project = storage.createProject(name)

    fun renameProject(projectId: String, name: String): Project? = storage.renameProject(projectId, name)

    fun deleteProject(projectId: String) = storage.deleteProject(projectId)

    fun listScripts(projectId: String? = null): List<ScriptMeta> = storage.listScripts(projectId)

    fun recentScripts(limit: Int = 5): List<ScriptMeta> = storage.listScripts().take(limit)

    fun readScript(id: String): String? = storage.readScript(id)

    fun getScript(id: String): ScriptMeta? = storage.listScripts().firstOrNull { it.id == id }

    /** Saves content into an existing script. */
    fun saveScript(id: String, content: String): ScriptMeta? = storage.updateScriptContent(id, content)

    /** Creates a new script inside [projectId] (default project when null). */
    fun createScript(name: String, content: String, projectId: String? = null): ScriptMeta {
        val project = projectId?.let { id -> storage.listProjects().firstOrNull { it.id == id } }
            ?: ensureDefaultProject()
        return storage.createScript(name, project.id, content)
    }

    fun renameScript(id: String, name: String): ScriptMeta? = storage.renameScript(id, name)

    fun deleteScript(id: String) = storage.deleteScript(id)

    /**
     * Imports a .lua/.luau file read from the Storage Access Framework.
     * Returns null when [displayName] does not carry a supported extension.
     */
    fun importScript(displayName: String, content: String, projectId: String? = null): ScriptMeta? {
        val lower = displayName.lowercase()
        if (!lower.endsWith(".lua") && !lower.endsWith(".luau")) return null
        val project = projectId?.let { id -> storage.listProjects().firstOrNull { it.id == id } }
            ?: ensureDefaultProject()
        return storage.importScript(displayName, project.id, content)
    }

    /** Content + suggested file name for the SAF "Create document" exporter. */
    fun exportScript(id: String): ExportPayload? {
        val meta = getScript(id) ?: return null
        val content = storage.readScript(id) ?: return null
        return ExportPayload(fileName = "${meta.name}.${NexusConfig.DEFAULT_SCRIPT_EXTENSION}", content = content)
    }

    data class ExportPayload(val fileName: String, val content: String)

    companion object {
        /** True when the file name carries a supported Luau/Lua extension. */
        fun hasSupportedExtension(name: String): Boolean {
            val lower = name.lowercase()
            return lower.endsWith(".lua") || lower.endsWith(".luau")
        }
    }
}

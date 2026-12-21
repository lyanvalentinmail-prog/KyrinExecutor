package com.nexus.executor.storage

import com.nexus.executor.config.NexusConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * File-based persistence for projects and scripts.
 *
 * Layout (inside the given root directory):
 * ```
 * nexus/
 *   projects.json          -> [{id,name,createdAt}, ...]
 *   scripts.json           -> [{id,name,projectId,createdAt,updatedAt}, ...]
 *   scripts/<id>.luau      -> raw script content
 * ```
 *
 * The class only depends on java.io.File so it can be unit-tested on the JVM.
 * All public methods are synchronized: access from the UI and the engine is serialized.
 */
class ScriptStorage(private val rootDir: File) {

    private val scriptsDir = File(rootDir, "scripts")
    private val projectsFile = File(rootDir, "projects.json")
    private val scriptsMetaFile = File(rootDir, "scripts.json")

    init {
        rootDir.mkdirs()
        scriptsDir.mkdirs()
    }

    // ---------------------------------------------------------------- projects

    @Synchronized
    fun listProjects(): List<Project> {
        val raw = readJsonArray(projectsFile)
        return buildList {
            for (i in 0 until raw.length()) {
                val o = raw.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = o.optString("name")
                if (id.isNotEmpty() && name.isNotEmpty()) {
                    add(Project(id, name, o.optLong("createdAt")))
                }
            }
        }
    }

    @Synchronized
    fun createProject(name: String): Project {
        val trimmed = name.trim().ifEmpty { NexusConfig.DEFAULT_PROJECT_NAME }
        val project = Project(UUID.randomUUID().toString(), trimmed, System.currentTimeMillis())
        val arr = readJsonArray(projectsFile)
        arr.put(project.toJson())
        writeJsonArray(projectsFile, arr)
        return project
    }

    @Synchronized
    fun renameProject(projectId: String, name: String): Project? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val arr = readJsonArray(projectsFile)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == projectId) {
                o.put("name", trimmed)
                writeJsonArray(projectsFile, arr)
                return Project(projectId, trimmed, o.optLong("createdAt"))
            }
        }
        return null
    }

    @Synchronized
    fun deleteProject(projectId: String) {
        // Cascade: remove every script that belongs to the project.
        val metas = listScripts().filter { it.projectId == projectId }
        metas.forEach { deleteScript(it.id) }

        val arr = readJsonArray(projectsFile)
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != projectId) kept.put(o)
        }
        writeJsonArray(projectsFile, kept)
    }

    @Synchronized
    fun projectCount(): Int = readJsonArray(projectsFile).length()

    // ------------------------------------------------------------------ scripts

    @Synchronized
    fun listScripts(projectId: String? = null): List<ScriptMeta> {
        val raw = readJsonArray(scriptsMetaFile)
        val result = buildList {
            for (i in 0 until raw.length()) {
                val o = raw.optJSONObject(i) ?: continue
                val meta = ScriptMeta(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    projectId = o.optString("projectId"),
                    createdAt = o.optLong("createdAt"),
                    updatedAt = o.optLong("updatedAt"),
                )
                if (meta.id.isNotEmpty() && (projectId == null || meta.projectId == projectId)) {
                    add(meta)
                }
            }
        }
        return result.sortedByDescending { it.updatedAt }
    }

    @Synchronized
    fun readScript(id: String): String? {
        val file = contentFile(id)
        return if (file.exists()) file.readText() else null
    }

    /** Creates a new script; [preferredExtension] should be "lua" or "luau". */
    @Synchronized
    fun createScript(name: String, projectId: String, content: String): ScriptMeta {
        val now = System.currentTimeMillis()
        val meta = ScriptMeta(
            id = UUID.randomUUID().toString(),
            name = normalizeScriptName(name),
            projectId = projectId,
            createdAt = now,
            updatedAt = now,
        )
        contentFile(meta.id).writeText(content)
        val arr = readJsonArray(scriptsMetaFile)
        arr.put(meta.toJson())
        writeJsonArray(scriptsMetaFile, arr)
        return meta
    }

    @Synchronized
    fun updateScriptContent(id: String, content: String): ScriptMeta? {
        val arr = readJsonArray(scriptsMetaFile)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == id) {
                contentFile(id).writeText(content)
                o.put("updatedAt", System.currentTimeMillis())
                writeJsonArray(scriptsMetaFile, arr)
                return ScriptMeta(
                    id = id,
                    name = o.optString("name"),
                    projectId = o.optString("projectId"),
                    createdAt = o.optLong("createdAt"),
                    updatedAt = o.optLong("updatedAt"),
                )
            }
        }
        return null
    }

    @Synchronized
    fun renameScript(id: String, name: String): ScriptMeta? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val arr = readJsonArray(scriptsMetaFile)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == id) {
                o.put("name", normalizeScriptName(trimmed))
                o.put("updatedAt", System.currentTimeMillis())
                writeJsonArray(scriptsMetaFile, arr)
                return ScriptMeta(
                    id = id,
                    name = o.optString("name"),
                    projectId = o.optString("projectId"),
                    createdAt = o.optLong("createdAt"),
                    updatedAt = o.optLong("updatedAt"),
                )
            }
        }
        return null
    }

    @Synchronized
    fun deleteScript(id: String) {
        val arr = readJsonArray(scriptsMetaFile)
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != id) kept.put(o)
        }
        writeJsonArray(scriptsMetaFile, kept)
        contentFile(id).delete()
    }

    /** Name for a script coming from an import (keeps .lua/.luau semantics). */
    @Synchronized
    fun importScript(displayName: String, projectId: String, content: String): ScriptMeta {
        return createScript(displayName.removeSuffix(".lua").removeSuffix(".luau"), projectId, content)
    }

    @Synchronized
    fun scriptCount(): Int = readJsonArray(scriptsMetaFile).length()

    // ------------------------------------------------------------------ helpers

    private fun contentFile(id: String): File = File(scriptsDir, "$id.${NexusConfig.DEFAULT_SCRIPT_EXTENSION}")

    private fun normalizeScriptName(name: String): String {
        val cleaned = name.trim()
            .removeSuffix(".lua")
            .removeSuffix(".luau")
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val base = cleaned.ifEmpty { "script" }
        return if (base.length <= NexusConfig.MAX_NAME_LENGTH) base else base.take(NexusConfig.MAX_NAME_LENGTH)
    }

    private fun readJsonArray(file: File): JSONArray {
        if (!file.exists()) return JSONArray()
        return try {
            JSONArray(file.readText())
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun writeJsonArray(file: File, array: JSONArray) {
        file.parentFile?.mkdirs()
        file.writeText(array.toString())
    }

    private fun Project.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("createdAt", createdAt)

    private fun ScriptMeta.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("projectId", projectId)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)
}

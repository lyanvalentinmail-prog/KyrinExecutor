package com.nexus.executor.storage

/** A group of scripts (one folder inside the Nexus storage directory). */
data class Project(
    val id: String,
    val name: String,
    val createdAt: Long,
)

/** Metadata of a stored script; the content lives in a separate .luau file. */
data class ScriptMeta(
    val id: String,
    val name: String,
    val projectId: String,
    val updatedAt: Long,
    val createdAt: Long,
)

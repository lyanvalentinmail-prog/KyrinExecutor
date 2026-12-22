package com.nexus.executor.storage

import com.nexus.executor.config.NexusConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScriptStorageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var storage: ScriptStorage

    @Before
    fun setUp() {
        storage = ScriptStorage(tmp.newFolder("nexus"))
    }

    @Test
    fun `creates and lists projects`() {
        val p1 = storage.createProject("Proyecto A")
        val p2 = storage.createProject("Proyecto B")

        val projects = storage.listProjects()
        assertEquals(2, projects.size)
        assertTrue(projects.any { it.id == p1.id && it.name == "Proyecto A" })
        assertTrue(projects.any { it.id == p2.id && it.name == "Proyecto B" })
    }

    @Test
    fun `empty project name falls back to default`() {
        val p = storage.createProject("   ")
        assertEquals(NexusConfig.DEFAULT_PROJECT_NAME, p.name)
    }

    @Test
    fun `rename project persists`() {
        val p = storage.createProject("Old")
        val renamed = storage.renameProject(p.id, "New")
        assertNotNull(renamed)
        assertEquals("New", storage.listProjects().first { it.id == p.id }.name)
    }

    @Test
    fun `create script stores content and metadata`() {
        val project = storage.createProject("P")
        val meta = storage.createScript("hola", project.id, "print('hola')")

        assertEquals("hola", meta.name)
        assertEquals(project.id, meta.projectId)
        assertEquals("print('hola')", storage.readScript(meta.id))
        assertEquals(1, storage.listScripts().size)
    }

    @Test
    fun `script name loses lua extension and gains canonical one later`() {
        val project = storage.createProject("P")
        val meta = storage.createScript("mi_script.lua", project.id, "-- x")
        assertEquals("mi_script", meta.name)
    }

    @Test
    fun `update script content refreshes timestamp`() {
        val project = storage.createProject("P")
        val meta = storage.createScript("s", project.id, "v1")
        Thread.sleep(5)
        val updated = storage.updateScriptContent(meta.id, "v2")

        assertNotNull(updated)
        assertTrue(updated!!.updatedAt >= meta.updatedAt)
        assertEquals("v2", storage.readScript(meta.id))
    }

    @Test
    fun `update unknown script returns null`() {
        assertNull(storage.updateScriptContent("missing", "content"))
    }

    @Test
    fun `list scripts filtered by project`() {
        val a = storage.createProject("A")
        val b = storage.createProject("B")
        storage.createScript("s1", a.id, "1")
        storage.createScript("s2", b.id, "2")
        storage.createScript("s3", a.id, "3")

        assertEquals(3, storage.listScripts().size)
        assertEquals(2, storage.listScripts(a.id).size)
        assertEquals(1, storage.listScripts(b.id).size)
    }

    @Test
    fun `delete script removes metadata and file`() {
        val project = storage.createProject("P")
        val meta = storage.createScript("s", project.id, "x")
        storage.deleteScript(meta.id)

        assertEquals(0, storage.listScripts().size)
        assertNull(storage.readScript(meta.id))
    }

    @Test
    fun `delete project cascades to its scripts`() {
        val a = storage.createProject("A")
        val b = storage.createProject("B")
        val s1 = storage.createScript("s1", a.id, "1")
        val s2 = storage.createScript("s2", b.id, "2")

        storage.deleteProject(a.id)

        assertEquals(1, storage.listProjects().size)
        assertEquals(1, storage.listScripts().size)
        assertNull(storage.readScript(s1.id))
        assertNotNull(storage.readScript(s2.id))
    }

    @Test
    fun `import script keeps name without extension`() {
        val project = storage.createProject("P")
        val meta = storage.importScript("archivo.luau", project.id, "-- imported")
        assertEquals("archivo", meta.name)
        assertEquals("-- imported", storage.readScript(meta.id))
    }

    @Test
    fun `import accepts lua extension too`() {
        val project = storage.createProject("P")
        val meta = storage.importScript("old.lua", project.id, "-- old")
        assertEquals("old", meta.name)
    }

    @Test
    fun `data survives a new storage instance on the same directory`() {
        val dir = tmp.newFolder("persist")
        val first = ScriptStorage(dir)
        val project = first.createProject("Keep")
        val meta = first.createScript("keepme", project.id, "print('keep')")

        val second = ScriptStorage(dir)
        assertEquals(1, second.listProjects().size)
        assertEquals("print('keep')", second.readScript(meta.id))
    }

    @Test
    fun `corrupted json files degrade to empty lists instead of crashing`() {
        val dir = tmp.newFolder("corrupt")
        java.io.File(dir, "projects.json").writeText("{not valid json")
        java.io.File(dir, "scripts.json").writeText("[[[[")

        val s = ScriptStorage(dir)
        assertTrue(s.listProjects().isEmpty())
        assertTrue(s.listScripts().isEmpty())
        // and it still works afterwards
        s.createProject("New")
        assertEquals(1, s.listProjects().size)
    }

    @Test
    fun `script names are sanitized for filesystem safety`() {
        val project = storage.createProject("P")
        val meta = storage.createScript("../evil/name", project.id, "x")
        assertFalse(meta.name.contains("/"))
        assertFalse(meta.name.contains("\\"))
        assertNotNull(storage.readScript(meta.id))
    }
}

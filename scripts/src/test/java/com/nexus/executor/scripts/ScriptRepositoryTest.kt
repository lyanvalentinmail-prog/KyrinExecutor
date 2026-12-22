package com.nexus.executor.scripts

import com.nexus.executor.config.NexusConfig
import com.nexus.executor.storage.ScriptStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScriptRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var repository: ScriptRepository

    @Before
    fun setUp() {
        repository = ScriptRepository(ScriptStorage(tmp.newFolder("nexus")))
    }

    @Test
    fun `default project is created on demand`() {
        val project = repository.ensureDefaultProject()
        assertEquals(NexusConfig.DEFAULT_PROJECT_NAME, project.name)
        // second call reuses it
        assertEquals(project.id, repository.ensureDefaultProject().id)
        assertEquals(1, repository.listProjects().size)
    }

    @Test
    fun `create script without project uses default project`() {
        repository.ensureDefaultProject()
        val meta = repository.createScript("hola", "print('hi')")
        assertEquals(1, repository.listScripts().size)
        assertEquals(repository.ensureDefaultProject().id, meta.projectId)
    }

    @Test
    fun `save and read round trip`() {
        val meta = repository.createScript("s", "v1")
        repository.saveScript(meta.id, "v2 = true")
        assertEquals("v2 = true", repository.readScript(meta.id))
    }

    @Test
    fun `recent scripts are ordered by update time`() {
        val a = repository.createScript("a", "1")
        Thread.sleep(5)
        val b = repository.createScript("b", "2")
        Thread.sleep(5)
        repository.saveScript(a.id, "updated")

        val recents = repository.recentScripts(5)
        assertEquals(a.id, recents.first().id)
        assertEquals(b.id, recents[1].id)
    }

    @Test
    fun `import accepts lua and luau only`() {
        assertNotNull(repository.importScript("ok.luau", "-- x"))
        assertNotNull(repository.importScript("ok.lua", "-- x"))
        assertNull(repository.importScript("malware.txt", "-- x"))
        assertNull(repository.importScript("noextension", "-- x"))
    }

    @Test
    fun `export produces luau file name and content`() {
        val meta = repository.createScript("hola", "print(1)")
        val payload = repository.exportScript(meta.id)
        assertNotNull(payload)
        assertEquals("hola.${NexusConfig.DEFAULT_SCRIPT_EXTENSION}", payload!!.fileName)
        assertEquals("print(1)", payload.content)
        assertNull(repository.exportScript("missing"))
    }

    @Test
    fun `extension check is case insensitive`() {
        assertTrue(ScriptRepository.hasSupportedExtension("Script.LUAU"))
        assertTrue(ScriptRepository.hasSupportedExtension("Script.Lua"))
        assertFalse(ScriptRepository.hasSupportedExtension("Script.json"))
    }

    @Test
    fun `delete script then get returns null`() {
        val meta = repository.createScript("gone", "x")
        repository.deleteScript(meta.id)
        assertNull(repository.getScript(meta.id))
        assertNull(repository.readScript(meta.id))
    }
}

package com.nexus.executor.console

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsoleStoreTest {

    @Test
    fun `entries are appended in order`() {
        val store = ConsoleStore()
        store.info("T", "uno")
        store.result("T", "dos")
        store.warn("T", "tres")
        store.error("T", "cuatro")

        val entries = store.entries.value
        assertEquals(4, entries.size)
        assertEquals(listOf(LogLevel.INFO, LogLevel.RESULT, LogLevel.WARN, LogLevel.ERROR), entries.map { it.level })
        assertEquals("uno", entries[0].message)
    }

    @Test
    fun `ids are monotonically increasing`() {
        val store = ConsoleStore()
        store.info("T", "a")
        store.info("T", "b")
        val entries = store.entries.value
        assertTrue(entries[1].id > entries[0].id)
    }

    @Test
    fun `clear removes everything`() {
        val store = ConsoleStore()
        store.info("T", "x")
        store.clear()
        assertTrue(store.entries.value.isEmpty())
        assertEquals(0, store.size())
    }

    @Test
    fun `empty filters show every entry`() {
        val store = ConsoleStore()
        store.info("T", "a")
        store.error("T", "b")

        val visible = store.visibleEntries(store.entries.value, emptySet())
        assertEquals(2, visible.size)
    }

    @Test
    fun `filters restrict the visible entries`() {
        val store = ConsoleStore()
        store.info("T", "a")
        store.error("T", "b")
        store.warn("T", "c")

        val onlyErrors = store.visibleEntries(store.entries.value, setOf(LogLevel.ERROR))
        assertEquals(1, onlyErrors.size)
        assertEquals(LogLevel.ERROR, onlyErrors[0].level)

        val errorsAndWarnings = store.visibleEntries(
            store.entries.value,
            setOf(LogLevel.ERROR, LogLevel.WARN),
        )
        assertEquals(2, errorsAndWarnings.size)
    }

    @Test
    fun `toggleFilter adds and removes levels`() {
        val store = ConsoleStore()
        store.toggleFilter(LogLevel.ERROR)
        assertEquals(setOf(LogLevel.ERROR), store.filters.value)

        store.toggleFilter(LogLevel.WARN)
        assertEquals(setOf(LogLevel.ERROR, LogLevel.WARN), store.filters.value)

        store.toggleFilter(LogLevel.ERROR)
        assertEquals(setOf(LogLevel.WARN), store.filters.value)
    }

    @Test
    fun `clearFilters restores the all view`() {
        val store = ConsoleStore()
        store.toggleFilter(LogLevel.INFO)
        store.clearFilters()
        assertTrue(store.filters.value.isEmpty())
    }

    @Test
    fun `history is capped at the configured maximum`() {
        val store = ConsoleStore()
        val total = com.nexus.executor.config.NexusConfig.CONSOLE_MAX_ENTRIES + 50
        repeat(total) { store.info("T", "line $it") }

        val entries = store.entries.value
        assertEquals(com.nexus.executor.config.NexusConfig.CONSOLE_MAX_ENTRIES, entries.size)
        // Newest entries survive; oldest were dropped.
        assertEquals("line ${total - 1}", entries.last().message)
        assertEquals("line 50", entries.first().message)
    }
}

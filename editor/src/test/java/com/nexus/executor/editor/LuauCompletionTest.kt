package com.nexus.executor.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LuauCompletionTest {

    @Test
    fun `extracts identifier prefix before cursor`() {
        assertEquals("pri", LuauCompletion.prefixAt("print", 3))
        assertEquals("count", LuauCompletion.prefixAt("local count", 11))
        assertEquals("", LuauCompletion.prefixAt("local ", 6))
        assertEquals("", LuauCompletion.prefixAt("", 0))
    }

    @Test
    fun `prefix stops at non identifier characters`() {
        assertEquals("fmt", LuauCompletion.prefixAt("x = str.fmt", 11))
        assertEquals("t", LuauCompletion.prefixAt("t[1]", 1))
    }

    @Test
    fun `no suggestions for very short prefixes`() {
        assertTrue(LuauCompletion.suggestionsAt("p", 1).isEmpty())
        assertTrue(LuauCompletion.suggestionsAt("", 0).isEmpty())
    }

    @Test
    fun `suggests builtins matching the prefix`() {
        val suggestions = LuauCompletion.suggestionsAt("pri", 3)
        assertTrue(suggestions.any { it.label == "print" })
        assertTrue(suggestions.none { !it.label.startsWith("pri") })
    }

    @Test
    fun `suggests keywords matching the prefix`() {
        val suggestions = LuauCompletion.suggestionsAt("whi", 3)
        assertTrue(suggestions.any { it.label == "while" })
    }

    @Test
    fun `suggests globals matching the prefix`() {
        val suggestions = LuauCompletion.suggestionsAt("str", 3)
        assertTrue(suggestions.any { it.label == "string" })
    }

    @Test
    fun `member completion after library dot`() {
        val text = "string."
        val suggestions = LuauCompletion.suggestionsAt(text, text.length)
        assertTrue(suggestions.isNotEmpty())
        assertTrue(suggestions.all { it.label.startsWith("string.") })
        assertTrue(suggestions.any { it.label == "string.format" })
    }

    @Test
    fun `member completion filters by partial member`() {
        val text = "table.ins"
        val suggestions = LuauCompletion.suggestionsAt(text, text.length)
        assertTrue(suggestions.any { it.label == "table.insert" })
        assertTrue(suggestions.none { it.label == "table.remove" })
    }

    @Test
    fun `member completion ignores unknown libraries`() {
        val text = "weird."
        assertTrue(LuauCompletion.suggestionsAt(text, text.length).isEmpty())
    }

    @Test
    fun `apply replaces the prefix and positions the cursor`() {
        val text = "x = pri"
        val suggestion = LuauCompletion.Suggestion("print", "print", "función")
        val applied = LuauCompletion.apply(text, text.length, suggestion)
        assertNotNull(applied)
        val (newText, newCursor) = applied!!
        assertEquals("x = print", newText)
        assertEquals(newText.length, newCursor)
    }

    @Test
    fun `apply works mid text keeping the tail`() {
        val text = "pri(nt)"
        val suggestion = LuauCompletion.Suggestion("print", "print", "función")
        val applied = LuauCompletion.apply(text, 3, suggestion)
        assertNotNull(applied)
        val (newText, newCursor) = applied!!
        assertEquals("print(nt)", newText)
        assertEquals(5, newCursor)
    }

    @Test
    fun `apply handles member completion replacing library partial`() {
        val text = "string.fmt(1)"
        // cursor after `string.fmt`
        val cursor = "string.fmt".length
        val suggestion = LuauCompletion.Suggestion("string.format", "string.format", "método")
        val applied = LuauCompletion.apply(text, cursor, suggestion)
        assertNotNull(applied)
        val (newText, _) = applied!!
        assertEquals("string.format(1)", newText)
    }

    @Test
    fun `apply returns null for empty prefix`() {
        val suggestion = LuauCompletion.Suggestion("print", "print", "función")
        assertNull(LuauCompletion.apply("  ", 2, suggestion))
    }

    @Test
    fun `suggestions exclude exact matches to avoid noise`() {
        val text = "print"
        val suggestions = LuauCompletion.suggestionsAt(text, text.length)
        assertFalse(suggestions.any { it.label == "print" })
    }

    @Test
    fun `suggestions are capped`() {
        val text = "s"
        // Bypass minPrefix by using two chars that match many entries.
        val many = LuauCompletion.suggestionsAt("st", 2)
        assertTrue(many.size <= 8)
    }

    @Test
    fun `all suggestions cover keywords builtins and globals`() {
        val all = LuauCompletion.allSuggestions()
        assertTrue(all.any { it.label == "while" })
        assertTrue(all.any { it.label == "print" })
        assertTrue(all.any { it.label == "string" })
        assertTrue(all.any { it.label == "string.format" })
    }
}

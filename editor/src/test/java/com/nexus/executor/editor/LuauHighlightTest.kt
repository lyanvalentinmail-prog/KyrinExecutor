package com.nexus.executor.editor

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LuauHighlightTest {

    @Test
    fun `highlighted text equals the original source`() {
        val code = """
            local function add(a, b)
                -- sum both values
                return a + b
            end
            print("result:", add(1, 2))
        """.trimIndent()

        val highlighted = buildHighlightedCode(code, Color.White)
        assertEquals(code, highlighted.text)
    }

    @Test
    fun `keywords receive a span different from base color`() {
        val code = "local x = 1"
        val highlighted = buildHighlightedCode(code, Color.White)

        val spanStyles = highlighted.spanStyles
        assertTrue("expected at least one span", spanStyles.isNotEmpty())
        // The first span covers `local`
        val first = spanStyles.first()
        assertEquals(0, first.start)
        assertEquals("local".length, first.end)
        assertTrue(first.item.color != Color.White)
    }

    @Test
    fun `string content keeps its characters intact`() {
        val code = """print("hola mundo")"""
        val highlighted = buildHighlightedCode(code, Color.White)
        assertEquals(code, highlighted.text)
    }

    @Test
    fun `token colors cover every token type without unspecified except whitespace`() {
        val types = listOf(
            TokenType.KEYWORD, TokenType.BUILTIN, TokenType.GLOBAL, TokenType.FUNCTION,
            TokenType.IDENTIFIER, TokenType.NUMBER, TokenType.STRING, TokenType.COMMENT,
            TokenType.OPERATOR, TokenType.PUNCTUATION,
        )
        for (type in types) {
            assertTrue("$type must have a color", type.syntaxColor() != Color.Unspecified)
        }
        assertEquals(Color.Unspecified, TokenType.WHITESPACE.syntaxColor())
    }
}

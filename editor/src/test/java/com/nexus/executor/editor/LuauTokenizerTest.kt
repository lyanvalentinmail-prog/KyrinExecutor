package com.nexus.executor.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LuauTokenizerTest {

    private fun types(code: String): List<TokenType> =
        LuauTokenizer.tokenize(code).filter { it.type != TokenType.WHITESPACE }.map { it.type }

    private fun text(code: String, type: TokenType): List<String> =
        LuauTokenizer.tokenize(code).filter { it.type == type }.map { code.substring(it.start, it.end) }

    @Test
    fun `tokenizes keywords`() {
        val code = "local x = nil"
        val keywordTexts = text(code, TokenType.KEYWORD)
        assertEquals(listOf("local", "nil"), keywordTexts)
    }

    @Test
    fun `tokenizes numbers including hex and exponent`() {
        val code = "a = 42 b = 0xFF c = 1.5e3 d = 0.25"
        val numbers = text(code, TokenType.NUMBER)
        assertEquals(listOf("42", "0xFF", "1.5e3", "0.25"), numbers)
    }

    @Test
    fun `tokenizes single quoted strings with escapes`() {
        val code = "s = 'hi \\n there'"
        val strings = text(code, TokenType.STRING)
        assertEquals(1, strings.size)
        assertTrue(strings[0].startsWith("'"))
        assertTrue(strings[0].endsWith("'"))
    }

    @Test
    fun `tokenizes double quoted strings`() {
        val code = """name = "Nexus""""
        val strings = text(code, TokenType.STRING)
        assertEquals(listOf("\"Nexus\""), strings)
    }

    @Test
    fun `tokenizes long bracket strings`() {
        val code = "s = [[line1\nline2]]"
        val strings = text(code, TokenType.STRING)
        assertEquals(1, strings.size)
        assertTrue(strings[0].contains("line2"))
    }

    @Test
    fun `tokenizes line comments`() {
        val code = "x = 1 -- trailing comment"
        val comments = text(code, TokenType.COMMENT)
        assertEquals(listOf("-- trailing comment"), comments)
    }

    @Test
    fun `tokenizes block comments`() {
        val code = "--[[ block\ncomment ]] x = 2"
        val comments = text(code, TokenType.COMMENT)
        assertEquals(1, comments.size)
        assertTrue(comments[0].startsWith("--[["))
        assertTrue(comments[0].endsWith("]]"))
    }

    @Test
    fun `builtins get their own token type`() {
        val code = "print(pairs(t))"
        assertEquals(
            listOf(
                TokenType.BUILTIN, TokenType.PUNCTUATION,
                TokenType.BUILTIN, TokenType.PUNCTUATION,
                TokenType.IDENTIFIER, TokenType.PUNCTUATION, TokenType.PUNCTUATION,
            ),
            types(code),
        )
    }

    @Test
    fun `global libraries are detected`() {
        val code = "string.format"
        val globalTexts = text(code, TokenType.GLOBAL)
        assertEquals(listOf("string"), globalTexts)
    }

    @Test
    fun `function declarations name the defined function as FUNCTION`() {
        val code = "local function greet(who) return who end"
        val functions = text(code, TokenType.FUNCTION)
        assertEquals(listOf("greet"), functions)
    }

    @Test
    fun `function expressions name the function as FUNCTION`() {
        val code = "local f = function() end"
        val functions = text(code, TokenType.FUNCTION)
        // `function` keyword followed by `(`: keyword wins; no FUNCTION token needed here.
        // But named form inside call position:
        val code2 = "onEvent = function handler() end"
        assertEquals(listOf("handler"), text(code2, TokenType.FUNCTION))
        assertTrue(types(code).contains(TokenType.KEYWORD))
    }

    @Test
    fun `operators are recognized`() {
        val code = "a == b ~= c <= d .. e"
        val operators = text(code, TokenType.OPERATOR)
        assertTrue(operators.contains("=="))
        assertTrue(operators.contains("~="))
        assertTrue(operators.contains("<="))
        assertTrue(operators.contains(".."))
    }

    @Test
    fun `compound assignment operators are recognized`() {
        val code = "x += 1 y -= 2 z *= 3 w /= 4"
        val operators = text(code, TokenType.OPERATOR)
        assertTrue(operators.contains("+="))
        assertTrue(operators.contains("-="))
        assertTrue(operators.contains("*="))
        assertTrue(operators.contains("/="))
    }

    @Test
    fun `punctuation is separated from identifiers`() {
        val code = "t.field(1, 2)"
        val punctuation = text(code, TokenType.PUNCTUATION)
        val operators = text(code, TokenType.OPERATOR)
        // '.' behaves as an operator (member access); brackets/commas are punctuation.
        assertTrue(operators.contains("."))
        assertTrue(punctuation.contains("("))
        assertTrue(punctuation.contains(","))
        assertTrue(punctuation.contains(")"))
    }

    @Test
    fun `tokens cover the whole source without gaps or overlaps`() {
        val code = "local t = { x = 0xFF, s = 'str' } -- note\nprint(t)"
        val tokens = LuauTokenizer.tokenize(code)
        var cursor = 0
        for (token in tokens) {
            assertEquals("gap/overlap at $cursor", cursor, token.start)
            assertTrue("negative length", token.length > 0)
            cursor = token.end
        }
        assertEquals("source not fully covered", code.length, cursor)
    }

    @Test
    fun `empty source produces no tokens`() {
        assertTrue(LuauTokenizer.tokenize("").isEmpty())
    }

    @Test
    fun `unterminated string does not crash and ends at source end`() {
        val code = "s = \"unterminated"
        val tokens = LuauTokenizer.tokenize(code)
        assertTrue(tokens.any { it.type == TokenType.STRING && it.end == code.length })
    }

    @Test
    fun `continue keyword is supported`() {
        val code = "for i = 1, 10 do if i == 5 then continue end print(i) end"
        assertTrue(text(code, TokenType.KEYWORD).contains("continue"))
    }
}

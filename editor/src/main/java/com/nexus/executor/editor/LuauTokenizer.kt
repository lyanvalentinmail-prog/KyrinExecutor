package com.nexus.executor.editor

/** Category of a lexical token produced by [LuauTokenizer]. */
enum class TokenType {
    KEYWORD,
    BUILTIN,
    GLOBAL,
    FUNCTION,
    IDENTIFIER,
    NUMBER,
    STRING,
    COMMENT,
    OPERATOR,
    PUNCTUATION,
    WHITESPACE,
}

/** Half-open span [start, end) over the source text. */
data class Token(
    val type: TokenType,
    val start: Int,
    val end: Int,
) {
    val length: Int get() = end - start
}

/**
 * Hand-written lexer for Luau (a superset of Lua 5.1 used by Roblox).
 * Pure Kotlin, no Android dependencies – fully unit-testable.
 */
object LuauTokenizer {

    val KEYWORDS: Set<String> = setOf(
        "and", "break", "do", "else", "elseif", "end", "false", "for", "function",
        "if", "in", "local", "nil", "not", "or", "repeat", "return", "then", "true",
        "until", "while", "continue", "export", "type",
    )

    /** Global functions available in every Luau state. */
    val BUILTINS: Set<String> = setOf(
        "assert", "error", "getmetatable", "ipairs", "loadstring", "next", "pairs",
        "pcall", "print", "rawequal", "rawget", "rawlen", "rawset", "select",
        "setmetatable", "tonumber", "tostring", "type", "unpack", "xpcall",
        "require", "warn", "collectgarbage", "gcinfo", "newproxy", "wait",
    )

    /** Standard libraries / known globals. */
    val GLOBALS: Set<String> = setOf(
        "string", "table", "math", "coroutine", "os", "io", "bit32", "buffer",
        "utf8", "vector", "debug", "game", "workspace", "script", "shared",
        "_G", "_VERSION", "self", "plugin",
    )

    private val OPERATOR_3 = listOf("--[[", "]]", "...", "..=")
    private val OPERATOR_2 = listOf(
        "==", "~=", "!=", "<=", ">=", "..", "&&", "||", "+=", "-=", "*=", "/=", "%=", "^=", "..",
        "//", "<<", ">>",
    )
    private val OPERATORS_1 = "+-*/%^#<>=~!&|?:."
    private val PUNCTUATION = "{}()[],;.::"

    fun tokenize(code: String): List<Token> {
        val tokens = ArrayList<Token>(code.length / 2 + 8)
        var i = 0
        val n = code.length

        while (i < n) {
            val c = code[i]

            // --- whitespace ---
            if (c.isWhitespace()) {
                val start = i
                while (i < n && code[i].isWhitespace()) i++
                tokens += Token(TokenType.WHITESPACE, start, i)
                continue
            }

            // --- comments ---
            if (c == '-' && i + 1 < n && code[i + 1] == '-') {
                val start = i
                if (i + 3 < n && (code[i + 2] == '[' || code[i + 2] == ']')) {
                    // could be --[[ ... ]] long comment
                    val bracketIndex = code.indexOf("[[", i + 2)
                    if (bracketIndex == i + 2) {
                        val close = code.indexOf("]]", bracketIndex + 2)
                        i = if (close == -1) n else close + 2
                        tokens += Token(TokenType.COMMENT, start, i)
                        continue
                    }
                }
                while (i < n && code[i] != '\n') i++
                tokens += Token(TokenType.COMMENT, start, i)
                continue
            }

            // --- strings ---
            if (c == '"' || c == '\'') {
                val start = i
                val quote = c
                i++
                while (i < n) {
                    if (code[i] == '\\') {
                        i += 2
                        continue
                    }
                    if (code[i] == quote || code[i] == '\n') {
                        i++
                        break
                    }
                    i++
                }
                tokens += Token(TokenType.STRING, start, minOf(i, n))
                continue
            }
            if (c == '[' && i + 1 < n && code[i + 1] == '[') {
                val start = i
                val close = code.indexOf("]]", i + 2)
                i = if (close == -1) n else close + 2
                tokens += Token(TokenType.STRING, start, i)
                continue
            }

            // --- numbers ---
            if (c.isDigit() || (c == '.' && i + 1 < n && code[i + 1].isDigit())) {
                val start = i
                if (c == '0' && i + 1 < n && (code[i + 1] == 'x' || code[i + 1] == 'X')) {
                    i += 2
                    while (i < n && (code[i].isDigit() || code[i] in 'a'..'f' || code[i] in 'A'..'F' || code[i] == '.')) i++
                } else {
                    while (i < n && (code[i].isDigit() || code[i] == '.' || code[i] == 'e' || code[i] == 'E' ||
                            ((code[i] == '+' || code[i] == '-') && i > start && (code[i - 1] == 'e' || code[i - 1] == 'E')))
                    ) i++
                }
                tokens += Token(TokenType.NUMBER, start, i)
                continue
            }

            // --- identifiers / keywords ---
            if (c.isLetter() || c == '_') {
                val start = i
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                val word = code.substring(start, i)
                val type = when {
                    word in KEYWORDS -> TokenType.KEYWORD
                    word == "function" -> TokenType.KEYWORD
                    word in BUILTINS -> TokenType.BUILTIN
                    word in GLOBALS -> TokenType.GLOBAL
                    precededByFunctionKeyword(code, start) -> TokenType.FUNCTION
                    else -> TokenType.IDENTIFIER
                }
                tokens += Token(type, start, i)
                continue
            }

            // --- operators & punctuation ---
            val three = code.substring(i, minOf(i + 3, n))
            val two = code.substring(i, minOf(i + 2, n))
            when {
                three == "--[[" -> { // handled above, but keep exhaustive
                    val start = i
                    val close = code.indexOf("]]", i + 3)
                    i = if (close == -1) n else close + 2
                    tokens += Token(TokenType.COMMENT, start, i)
                }
                two in OPERATOR_2 -> {
                    tokens += Token(TokenType.OPERATOR, i, i + 2)
                    i += 2
                }
                c in OPERATORS_1 -> {
                    tokens += Token(TokenType.OPERATOR, i, i + 1)
                    i++
                }
                c in PUNCTUATION -> {
                    tokens += Token(TokenType.PUNCTUATION, i, i + 1)
                    i++
                }
                else -> {
                    // Unknown character: keep it as punctuation so highlighting never crashes.
                    tokens += Token(TokenType.PUNCTUATION, i, i + 1)
                    i++
                }
            }
        }

        return tokens
    }

    /** True when the identifier at [index] is immediately preceded by the `function` keyword. */
    private fun precededByFunctionKeyword(code: String, index: Int): Boolean {
        var j = index - 1
        while (j >= 0 && code[j].isWhitespace()) j--
        if (j < 8) return false
        val end = j + 1
        val start = end - "function".length
        if (start < 0) return false
        return code.substring(start, end) == "function" &&
            (start == 0 || !(code[start - 1].isLetterOrDigit() || code[start - 1] == '_'))
    }
}

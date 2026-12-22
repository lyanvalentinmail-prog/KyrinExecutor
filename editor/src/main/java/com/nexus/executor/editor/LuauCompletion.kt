package com.nexus.executor.editor

/**
 * Autocompletion logic for the Luau editor.
 * Pure Kotlin: prefix extraction, ranking and application are unit-tested.
 */
object LuauCompletion {

    data class Suggestion(
        /** Text shown in the UI. */
        val label: String,
        /** Text inserted when accepted (may include a call suffix). */
        val insert: String,
        /** Short category shown next to the label. */
        val detail: String,
    )

    private val KEYWORD_SUGGESTIONS = LuauTokenizer.KEYWORDS.sorted().map {
        Suggestion(label = it, insert = it, detail = "keyword")
    }

    private val BUILTIN_SUGGESTIONS = LuauTokenizer.BUILTINS.sorted().map { name ->
        Suggestion(label = name, insert = name, detail = "función")
    }

    private val GLOBAL_SUGGESTIONS = LuauTokenizer.GLOBALS.sorted().map {
        Suggestion(label = it, insert = it, detail = "global")
    }

    private val LIBRARY_MEMBERS: Map<String, List<Suggestion>> = mapOf(
        "string" to listOf("format", "rep", "sub", "len", "lower", "upper", "find", "gsub", "gmatch", "reverse", "byte", "char", "split")
            .map { member("string", it) },
        "table" to listOf("insert", "remove", "concat", "sort", "find", "pack", "unpack", "move", "create")
            .map { member("table", it) },
        "math" to listOf("floor", "ceil", "abs", "sqrt", "pow", "max", "min", "random", "round", "clamp", "huge", "pi", "sin", "cos", "tan", "log", "exp")
            .map { member("math", it) },
        "os" to listOf("time", "clock", "date", "difftime")
            .map { member("os", it) },
        "bit32" to listOf("band", "bor", "bxor", "bnot", "lshift", "rshift", "extract", "replace")
            .map { member("bit32", it) },
        "coroutine" to listOf("create", "resume", "yield", "wrap", "status", "running", "isyieldable")
            .map { member("coroutine", it) },
        "buffer" to listOf("create", "fromstring", "tostring", "len", "get", "set", "copy", "fill")
            .map { member("buffer", it) },
        "utf8" to listOf("char", "len", "codepoint", "codes", "nfdnormalize", "nfcnormalize")
            .map { member("utf8", it) },
    )

    private fun member(lib: String, name: String): Suggestion =
        Suggestion(label = "$lib.$name", insert = "$lib.$name", detail = "método")

    /** Identifier characters directly before [cursor]. */
    fun prefixAt(text: String, cursor: Int): String {
        val safeCursor = cursor.coerceIn(0, text.length)
        var start = safeCursor
        while (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_')) {
            start--
        }
        return text.substring(start, safeCursor)
    }

    /**
     * Suggestions for the identifier prefix at [cursor].
     * Returns an empty list when the prefix is empty or too short (avoids popup noise).
     */
    fun suggestionsAt(text: String, cursor: Int, minPrefix: Int = 2): List<Suggestion> {
        // Complete member access: `str|` -> `string.` suggestions.
        val dotPrefix = memberPrefixAt(text, cursor)
        if (dotPrefix != null) {
            val (library, partial) = dotPrefix
            return LIBRARY_MEMBERS[library]
                .orEmpty()
                .filter { it.label.substringAfter('.').startsWith(partial) }
                .sortedBy { it.label }
        }

        val prefix = prefixAt(text, cursor)
        if (prefix.length < minPrefix) return emptyList()

        val all = KEYWORD_SUGGESTIONS + BUILTIN_SUGGESTIONS + GLOBAL_SUGGESTIONS
        return all
            .filter { it.label.startsWith(prefix) && it.label != prefix }
            .sortedWith(compareBy({ !it.label.startsWith(prefix, ignoreCase = false) }, { it.label.length }))
            .take(8)
    }

    /**
     * Detects `library.` completions: returns (library, partialMember) when the cursor
     * sits right after `library.` or inside a member name following it.
     */
    private fun memberPrefixAt(text: String, cursor: Int): Pair<String, String>? {
        val safeCursor = cursor.coerceIn(0, text.length)
        var end = safeCursor
        while (end > 0 && (text[end - 1].isLetterOrDigit() || text[end - 1] == '_')) {
            end--
        }
        if (end == 0 || text[end - 1] != '.') return null
        var libEnd = end - 1
        var libStart = libEnd
        while (libStart > 0 && (text[libStart - 1].isLetterOrDigit() || text[libStart - 1] == '_')) {
            libStart--
        }
        if (libStart == libEnd) return null
        val library = text.substring(libStart, libEnd)
        if (library !in LIBRARY_MEMBERS) return null
        return library to text.substring(end, safeCursor)
    }

    /**
     * Applies [suggestion] over the prefix at [cursor].
     * Returns the new text and the new cursor position, or null when not applicable.
     */
    fun apply(text: String, cursor: Int, suggestion: Suggestion): Pair<String, Int>? {
        val safeCursor = cursor.coerceIn(0, text.length)

        // Member completion replaces `library.partial`.
        val dotPrefix = memberPrefixAt(text, safeCursor)
        if (dotPrefix != null) {
            val (library, partial) = dotPrefix
            val dotIndex = safeCursor - partial.length - 1
            var libStart = dotIndex
            while (libStart > 0 && (text[libStart - 1].isLetterOrDigit() || text[libStart - 1] == '_')) {
                libStart--
            }
            if (library !in LIBRARY_MEMBERS) return null
            val newText = text.substring(0, libStart) + suggestion.insert + text.substring(safeCursor)
            val newCursor = libStart + suggestion.insert.length
            return newText to newCursor
        }

        val prefix = prefixAt(text, safeCursor)
        if (prefix.isEmpty()) return null
        val start = safeCursor - prefix.length
        val newText = text.substring(0, start) + suggestion.insert + text.substring(safeCursor)
        val newCursor = start + suggestion.insert.length
        return newText to newCursor
    }

    /** Convenience for tests/UI: all known suggestions (for a "browse" list). */
    fun allSuggestions(): List<Suggestion> =
        KEYWORD_SUGGESTIONS + BUILTIN_SUGGESTIONS + GLOBAL_SUGGESTIONS +
            LIBRARY_MEMBERS.values.flatten()
}

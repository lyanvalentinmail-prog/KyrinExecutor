package com.nexus.executor.editor

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.nexus.executor.ui.theme.SyntaxBuiltin
import com.nexus.executor.ui.theme.SyntaxComment
import com.nexus.executor.ui.theme.SyntaxFunction
import com.nexus.executor.ui.theme.SyntaxGlobal
import com.nexus.executor.ui.theme.SyntaxIdentifier
import com.nexus.executor.ui.theme.SyntaxKeyword
import com.nexus.executor.ui.theme.SyntaxNumber
import com.nexus.executor.ui.theme.SyntaxOperator
import com.nexus.executor.ui.theme.SyntaxString

fun TokenType.syntaxColor(): Color = when (this) {
    TokenType.KEYWORD -> SyntaxKeyword
    TokenType.BUILTIN -> SyntaxBuiltin
    TokenType.GLOBAL -> SyntaxGlobal
    TokenType.FUNCTION -> SyntaxFunction
    TokenType.IDENTIFIER -> SyntaxIdentifier
    TokenType.NUMBER -> SyntaxNumber
    TokenType.STRING -> SyntaxString
    TokenType.COMMENT -> SyntaxComment
    TokenType.OPERATOR, TokenType.PUNCTUATION -> SyntaxOperator
    TokenType.WHITESPACE -> Color.Unspecified
}

/**
 * Builds the highlighted representation of [code].
 * Untagged spans keep [baseColor] so plain identifiers stay readable.
 */
fun buildHighlightedCode(code: String, baseColor: Color): AnnotatedString {
    val tokens = LuauTokenizer.tokenize(code)
    return buildAnnotatedString {
        for (token in tokens) {
            val color = token.type.syntaxColor()
            val slice = code.substring(token.start, token.end)
            if (color == Color.Unspecified) {
                append(slice)
            } else {
                withStyle(SpanStyle(color = color)) { append(slice) }
            }
        }
    }
}

/** Cached highlighting that only re-tokenizes when the text actually changes. */
@Composable
fun rememberHighlightedCode(code: String, baseColor: Color): AnnotatedString {
    val style = LocalTextStyle.current
    return remember(code, baseColor, style.color) {
        buildHighlightedCode(code, if (baseColor == Color.Unspecified) style.color else baseColor)
    }
}

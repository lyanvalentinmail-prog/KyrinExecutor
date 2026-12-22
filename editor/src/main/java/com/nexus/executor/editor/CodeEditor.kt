package com.nexus.executor.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.executor.ui.components.NexusChip
import com.nexus.executor.ui.theme.NexusSurface
import com.nexus.executor.ui.theme.NexusSurfaceHigh
import com.nexus.executor.ui.theme.SyntaxIdentifier
import com.nexus.executor.ui.theme.TextTertiary
import com.nexus.executor.ui.theme.VioletPrimary

/** Shared metrics so the gutter and the code area stay pixel-aligned. */
object EditorMetrics {
    val FontSize = 13.sp
    val LineHeight = 18.sp
    val GutterWidth = 46.dp
}

/**
 * Luau code editor: syntax highlighting, line numbers, selection/editing,
 * cursor-follow scrolling and inline autocompletion.
 *
 * Layout: a vertical scroll container holds [gutter + code area]; the code area is a
 * [BasicTextField] measured with unbounded width inside a horizontal scroll container,
 * so lines never soft-wrap: one logical line == one visual line and the gutter never
 * drifts. Cursor follow-up (vertical + horizontal) is implemented explicitly against
 * the outer scroll states.
 */
@Composable
fun LuauCodeEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    showCompletions: Boolean = true,
) {
    val scrollState = rememberScrollState()
    val hScrollState = rememberScrollState()
    val density = LocalDensity.current
    val lineHeightPx = with(density) { EditorMetrics.LineHeight.toPx() }
    val lineHeightDp = with(density) { lineHeightPx.toDp() }

    var viewportHeightPx by remember { mutableIntStateOf(0) }
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    val lineCount = value.text.count { it == '\n' } + 1
    val fieldHeightDp = with(density) { (lineCount * lineHeightPx).toDp() }

    val editorStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = EditorMetrics.FontSize,
        lineHeight = EditorMetrics.LineHeight,
        color = SyntaxIdentifier,
    )

    // --- Autocompletion state ---
    val cursor = value.selection.min.coerceIn(0, value.text.length)
    val suggestions = if (showCompletions) {
        LuauCompletion.suggestionsAt(value.text, cursor)
    } else {
        emptyList()
    }

    fun acceptSuggestion(suggestion: LuauCompletion.Suggestion) {
        val applied = LuauCompletion.apply(value.text, value.selection.min, suggestion) ?: return
        val (newText, newCursor) = applied
        onValueChange(
            TextFieldValue(
                text = newText,
                selection = androidx.compose.ui.text.TextRange(newCursor),
                composition = null,
            ),
        )
    }

    // --- Keep the cursor line visible while typing/navigating ---
    LaunchedEffect(value.selection.min, lineCount, viewportHeightPx, viewportWidthPx) {
        if (viewportHeightPx <= 0) return@LaunchedEffect
        val textBefore = value.text.substring(0, value.selection.min.coerceAtMost(value.text.length))
        val lineIndex = textBefore.count { it == '\n' }
        val lineTop = (lineIndex * lineHeightPx).toInt()
        val lineBottom = lineTop + lineHeightPx.toInt()
        val current = scrollState.value
        when {
            lineTop < current -> scrollState.animateScrollTo(lineTop)
            lineBottom > current + viewportHeightPx ->
                scrollState.animateScrollTo(lineBottom - viewportHeightPx)
        }

        // Horizontal follow: monospace advance is ~0.6em, good enough to keep the caret in view.
        if (viewportWidthPx > 0) {
            val charWidthPx = with(density) { EditorMetrics.FontSize.toPx() } * 0.6f
            val column = textBefore.length - (textBefore.lastIndexOf('\n') + 1)
            val caretX = (column * charWidthPx).toInt()
            val hCurrent = hScrollState.value
            when {
                caretX < hCurrent -> hScrollState.animateScrollTo(caretX)
                caretX + charWidthPx.toInt() > hCurrent + viewportWidthPx ->
                    hScrollState.animateScrollTo(
                        (caretX + charWidthPx.toInt() - viewportWidthPx).coerceAtLeast(0),
                    )
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // --- Completion bar ---
        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NexusSurfaceHigh)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sugerencias",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(end = 8.dp),
                )
                suggestions.take(4).forEach { suggestion ->
                    NexusChip(
                        label = suggestion.label,
                        selected = false,
                        onClick = { acceptSuggestion(suggestion) },
                        modifier = Modifier.padding(end = 6.dp),
                    )
                }
            }
        }

        // --- Code area (gutter + text) ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewportHeightPx = it.height },
        ) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Line-number gutter
                    Column(
                        modifier = Modifier
                            .width(EditorMetrics.GutterWidth)
                            .height(fieldHeightDp)
                            .background(NexusSurface),
                        horizontalAlignment = Alignment.End,
                    ) {
                        for (line in 1..lineCount) {
                            Text(
                                text = line.toString(),
                                style = editorStyle,
                                color = TextTertiary,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(lineHeightDp)
                                    .padding(end = 10.dp),
                            )
                        }
                    }

                    // Code text field.
                    // The wrapper is horizontally scrollable and measures the field with
                    // unbounded width, so lines NEVER soft-wrap (one logical line == one
                    // visual line) and the gutter can never drift.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .horizontalScroll(hScrollState)
                            .onSizeChanged { viewportWidthPx = it.width },
                    ) {
                        BasicTextField(
                            value = value,
                            onValueChange = onValueChange,
                            modifier = Modifier
                                .height(fieldHeightDp)
                                .padding(start = 8.dp, end = 16.dp),
                            enabled = true,
                            readOnly = false,
                            textStyle = editorStyle,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Default,
                            ),
                            keyboardActions = KeyboardActions(),
                            singleLine = false,
                            maxLines = Int.MAX_VALUE,
                            cursorBrush = SolidColor(VioletPrimary),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Plain-text convenience wrapper used by screens that don't need selection details.
 * External text changes (open/import) reset the cursor to the end; local edits keep it.
 */
@Composable
fun LuauCodeEditor(
    text: String,
    onTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var fieldValue by remember { mutableStateOf(TextFieldValue(text = text)) }
    LaunchedEffect(text) {
        if (fieldValue.text != text) {
            fieldValue = TextFieldValue(text = text, selection = androidx.compose.ui.text.TextRange(text.length))
        }
    }
    LuauCodeEditor(
        value = fieldValue,
        onValueChange = {
            fieldValue = it
            onTextChange(it.text)
        },
        modifier = modifier,
    )
}

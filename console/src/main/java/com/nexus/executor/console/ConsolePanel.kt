package com.nexus.executor.console

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.executor.ui.components.NexusChip
import com.nexus.executor.ui.theme.LevelError
import com.nexus.executor.ui.theme.LevelInfo
import com.nexus.executor.ui.theme.LevelResult
import com.nexus.executor.ui.theme.LevelWarn
import com.nexus.executor.ui.theme.NexusSurface
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LogLevel.color(): Color = when (this) {
    LogLevel.INFO -> LevelInfo
    LogLevel.RESULT -> LevelResult
    LogLevel.WARN -> LevelWarn
    LogLevel.ERROR -> LevelError
}

private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)

/**
 * Console view: level filters, clear button, scrollable history with colors.
 * Reads directly from [ConsoleStore] – every control is functional.
 */
@Composable
fun ConsolePanel(
    store: ConsoleStore,
    modifier: Modifier = Modifier,
    maxHeightDp: Int = 320,
) {
    val entries by store.entries.collectAsState()
    val filters by store.filters.collectAsState()
    val visible = store.visibleEntries(entries, filters)
    val listState = rememberLazyListState()

    // Auto-scroll to the newest line.
    LaunchedEffect(visible.size) {
        if (visible.isNotEmpty()) listState.animateScrollToItem(visible.size - 1)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(NexusSurface)
            .padding(top = 8.dp),
    ) {
        // --- Header: filters + clear ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexusChip(
                label = "Todos",
                selected = filters.isEmpty(),
                onClick = { store.clearFilters() },
            )
            LogLevel.values().forEach { level ->
                NexusChip(
                    label = level.label(),
                    selected = level in filters,
                    onClick = { store.toggleFilter(level) },
                )
            }
            Box(modifier = Modifier.weight(1f))
            TextButton(onClick = { store.clear() }) {
                Text("Limpiar", color = VioletPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }

        Text(
            text = if (visible.isEmpty()) {
                "Sin registros aún – ejecuta un script para ver la salida"
            } else {
                "${visible.size} registro(s)"
            },
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )

        // --- Log lines ---
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeightDp.dp),
        ) {
            if (visible.isEmpty()) {
                Text(
                    text = "›_",
                    color = NexusSurface,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 24.sp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(bottom = 24.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    items(visible, key = { it.id }) { entry ->
                        ConsoleLine(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleLine(entry: LogEntry) {
    val accent = entry.level.color()
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = timeFormat.format(Date(entry.timestampMs)),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(end = 8.dp),
        )
        if (entry.tag.isNotBlank()) {
            Text(
                text = entry.tag,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodyMedium,
            color = if (entry.level == LogLevel.ERROR) {
                accent
            } else {
                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
            },
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun LogLevel.label(): String = when (this) {
    LogLevel.INFO -> "Info"
    LogLevel.RESULT -> "Resultado"
    LogLevel.WARN -> "Avisos"
    LogLevel.ERROR -> "Errores"
}

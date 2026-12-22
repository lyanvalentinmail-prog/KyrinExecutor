package com.nexus.executor.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nexus.executor.console.ConsolePanel
import com.nexus.executor.editor.LuauCodeEditor
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.ui.components.EmptyState
import com.nexus.executor.ui.components.NexusChip
import com.nexus.executor.ui.theme.LevelError
import com.nexus.executor.ui.theme.LevelResult
import com.nexus.executor.ui.theme.LevelWarn
import com.nexus.executor.ui.theme.NexusBlack
import com.nexus.executor.ui.theme.NexusBorder
import com.nexus.executor.ui.theme.NexusSurface
import com.nexus.executor.ui.theme.NexusSurfaceHigh
import com.nexus.executor.ui.theme.TextPrimary
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletBright
import com.nexus.executor.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class OverlayTab(val label: String) {
    EDITOR("EDITOR"),
    SCRIPTS("SCRIPTS"),
    CONSOLA("CONSOLA"),
}

/**
 * Content of the floating executor window: header with the X close button,
 * tabs (editor / scripts / console) and a working toolbar. Dialogs and SAF
 * pickers are intentionally absent — they need an Activity; import/export and
 * save-as dialogs stay in the main app.
 */
@Composable
fun OverlayExecutorScreen(onClose: () -> Unit) {
    val state = OverlayEditorState
    val isRunning by state.isRunning.collectAsState()
    var tab by remember { mutableStateOf(OverlayTab.EDITOR) }
    // Bumped after save/load so the scripts list recomputes.
    var listTick by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NexusBlack),
    ) {
        // --- Header: title + status + X ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexusSurface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "NEXUS",
                style = MaterialTheme.typography.titleMedium,
                color = VioletPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Executor",
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
            )
            Spacer(Modifier.weight(1f))
            val last = state.lastResult
            when {
                isRunning -> Text(
                    text = "ejecutando…",
                    style = MaterialTheme.typography.labelSmall,
                    color = VioletBright,
                )
                last != null -> Text(
                    text = last.status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (last.isSuccess) LevelResult else LevelError,
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Cerrar executor",
                    tint = TextSecondary,
                )
            }
        }

        // --- Tabs ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OverlayTab.entries.forEach { entry ->
                NexusChip(
                    label = entry.label,
                    selected = tab == entry,
                    onClick = { tab = entry },
                )
            }
        }

        when (tab) {
            OverlayTab.EDITOR -> EditorTab(
                isRunning = isRunning,
                onSaved = { listTick++ },
                modifier = Modifier.weight(1f),
            )
            OverlayTab.SCRIPTS -> ScriptsTab(
                currentScriptId = state.currentScriptId,
                tick = listTick,
                onPick = { id ->
                    state.loadScript(id)
                    tab = OverlayTab.EDITOR
                    listTick++
                },
                modifier = Modifier.weight(1f),
            )
            OverlayTab.CONSOLA -> Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                ConsolePanel(
                    store = OverlayDeps.console,
                    maxHeightDp = 4000,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun EditorTab(
    isRunning: Boolean,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = OverlayEditorState
    Column(modifier = modifier) {
        // --- Status strip ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexusSurface)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.currentScriptName ?: "sin guardar",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.isDirty) LevelWarn else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.isDirty) {
                Text(
                    text = "• cambios sin guardar",
                    style = MaterialTheme.typography.labelSmall,
                    color = LevelWarn,
                )
            }
        }

        // --- Actions ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ActionButton(
                label = if (isRunning) "STOP" else "EXECUTE",
                onClick = { if (isRunning) state.cancelExecution() else state.execute() },
                primary = !isRunning,
                danger = isRunning,
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                label = "CLEAR",
                onClick = { state.clear() },
                modifier = Modifier.weight(1f),
            )
            ActionButton(
                label = "GUARDAR",
                onClick = {
                    state.save()
                    onSaved()
                },
                modifier = Modifier.weight(1f),
            )
        }

        // --- Code ---
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            LuauCodeEditor(
                value = state.editorValue,
                onValueChange = state::onValueChange,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ScriptsTab(
    currentScriptId: String?,
    tick: Int,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scripts: List<ScriptMeta> = remember(tick) { OverlayEditorState.scripts() }
    if (scripts.isEmpty()) {
        EmptyState(
            title = "Sin scripts guardados",
            subtitle = "Escribe código en EDITOR y pulsa GUARDAR; aparecerá aquí.",
            modifier = modifier,
        )
    } else {
        val dateFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()) }
        LazyColumn(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(scripts, key = { it.id }) { meta ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexusSurface)
                        .border(
                            width = 1.dp,
                            color = if (meta.id == currentScriptId) VioletPrimary else NexusBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { onPick(meta.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = meta.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (meta.id == currentScriptId) VioletBright else TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Actualizado ${dateFormat.format(Date(meta.updatedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ABRIR",
                        style = MaterialTheme.typography.labelLarge,
                        color = VioletPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
) {
    val background = when {
        primary -> VioletPrimary
        danger -> NexusSurfaceHigh
        else -> NexusSurfaceHigh
    }
    val contentColor = when {
        primary -> NexusBlack
        danger -> LevelError
        else -> TextPrimary
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .then(
                if (danger) {
                    Modifier.border(1.dp, LevelError, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1,
        )
    }
}

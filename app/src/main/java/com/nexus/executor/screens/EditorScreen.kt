package com.nexus.executor.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.nexus.executor.EditorViewModel
import com.nexus.executor.ScriptsViewModel
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.console.ConsolePanel
import com.nexus.executor.editor.LuauCodeEditor
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.ui.components.NexusChip
import com.nexus.executor.ui.theme.LevelError
import com.nexus.executor.ui.theme.LevelWarn
import com.nexus.executor.ui.theme.NexusBlack
import com.nexus.executor.ui.theme.NexusBorder
import com.nexus.executor.ui.theme.NexusSurface
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletPrimary

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    scriptsViewModel: ScriptsViewModel,
) {
    val isRunning by viewModel.isRunning.collectAsState()
    var showOpenPicker by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }
    var showConsole by remember { mutableStateOf(true) }

    val context = LocalContext.current

    // --- Import a .lua/.luau file through the Storage Access Framework ---
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                var displayName = "imported.luau"
                cursor?.use {
                    if (it.moveToFirst()) {
                        val idx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = it.getString(idx) ?: displayName
                    }
                }
                val content = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(Charsets.UTF_8)
                } ?: ""
                importError = scriptsViewModel.importScript(displayName, content)
            } catch (t: Throwable) {
                importError = "No se pudo leer el archivo: ${t.message}"
            }
        }
    }

    // --- Export the current buffer as a .luau file through SAF ---
    var pendingExportName by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val name = pendingExportName
        pendingExportName = null
        if (uri != null && name != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.text.toByteArray(Charsets.UTF_8))
                }
                importError = null
            } catch (t: Throwable) {
                importError = "No se pudo exportar: ${t.message}"
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // --- Toolbar ---
        EditorToolbar(
            isRunning = isRunning,
            onExecute = viewModel::execute,
            onCancel = viewModel::cancelExecution,
            onClear = viewModel::clear,
            onSave = {
                if (!viewModel.save()) showSaveDialog = true
            },
            onOpen = { showOpenPicker = true },
        )

        // --- Status strip ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NexusSurface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = viewModel.currentScriptName ?: "sin guardar",
                style = MaterialTheme.typography.labelSmall,
                color = if (viewModel.isDirty) LevelWarn else TextSecondary,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (viewModel.isDirty) {
                Text("• cambios sin guardar", style = MaterialTheme.typography.labelSmall, color = LevelWarn)
            }
            val lastResult = viewModel.lastResult
            if (lastResult != null) {
                val color = if (lastResult.isSuccess) VioletPrimary else LevelError
                Text(
                    text = lastResult.status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                )
            }
        }

        // --- Secondary actions ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = {
                importLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
            }) { Text("IMPORTAR", style = MaterialTheme.typography.labelLarge, color = VioletPrimary) }

            TextButton(onClick = {
                val payload = viewModel.exportPayload() ?: return@TextButton
                pendingExportName = payload.fileName
                exportLauncher.launch(payload.fileName)
            }) { Text("EXPORTAR", style = MaterialTheme.typography.labelLarge, color = VioletPrimary) }

            Spacer(Modifier.weight(1f))

            TextButton(onClick = { showConsole = !showConsole }) {
                Text(
                    if (showConsole) "OCULTAR CONSOLA" else "CONSOLA",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
            }
        }

        // --- Code ---
        Box(modifier = Modifier.weight(1f)) {
            LuauCodeEditor(
                value = viewModel.editorValue,
                onValueChange = viewModel::onValueChange,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // --- Console ---
        AnimatedVisibility(
            visible = showConsole,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            ConsolePanel(
                store = viewModel.console,
                maxHeightDp = 200,
                modifier = Modifier.background(NexusBlack),
            )
        }
    }

    // --- Import error feedback ---
    importError?.let { message ->
        AlertDialog(
            onDismissRequest = { importError = null },
            containerColor = NexusSurface,
            title = { Text("Importar / Exportar") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { importError = null }) { Text("OK", color = VioletPrimary) }
            },
        )
    }

    // --- Save-as dialog ---
    if (showSaveDialog) {
        SaveScriptDialog(
            projects = scriptsViewModel.projects,
            onDismiss = { showSaveDialog = false },
            onConfirm = { name, projectId ->
                viewModel.saveAs(name, projectId)
                showSaveDialog = false
            },
        )
    }

    // --- Open picker ---
    if (showOpenPicker) {
        OpenScriptDialog(
            scripts = viewModel.allScripts(),
            onDismiss = { showOpenPicker = false },
            onPick = { id ->
                viewModel.openScript(id)
                showOpenPicker = false
            },
        )
    }
}

@Composable
private fun EditorToolbar(
    isRunning: Boolean,
    onExecute: () -> Unit,
    onCancel: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
    onOpen: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(NexusBlack)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolbarButton(
            label = if (isRunning) "STOP" else "EXECUTE",
            icon = { Icon(if (isRunning) Icons.Filled.Clear else Icons.Filled.PlayArrow, contentDescription = null, tint = if (isRunning) LevelError else NexusBlack) },
            primary = true,
            enabled = true,
            onClick = if (isRunning) onCancel else onExecute,
            modifier = Modifier.weight(1f),
        )
        ToolbarButton(
            label = "CLEAR",
            icon = { Icon(Icons.Filled.Clear, contentDescription = null, tint = VioletPrimary) },
            onClick = onClear,
            modifier = Modifier.weight(1f),
        )
        ToolbarButton(
            label = "SAVE",
            icon = { Icon(Icons.Filled.Check, contentDescription = null, tint = VioletPrimary) },
            onClick = onSave,
            modifier = Modifier.weight(1f),
        )
        ToolbarButton(
            label = "OPEN",
            icon = { Icon(Icons.Filled.List, contentDescription = null, tint = VioletPrimary) },
            onClick = onOpen,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
) {
    val background = when {
        !primary -> NexusSurface
        else -> VioletPrimary
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (primary) NexusBlack else MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

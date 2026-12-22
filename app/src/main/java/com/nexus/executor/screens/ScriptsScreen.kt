package com.nexus.executor.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.nexus.executor.ScriptsViewModel
import com.nexus.executor.storage.Project
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.ui.components.EmptyState
import com.nexus.executor.ui.components.NexusCard
import com.nexus.executor.ui.components.NexusChip
import com.nexus.executor.ui.components.SectionHeader
import com.nexus.executor.ui.theme.LevelError
import com.nexus.executor.ui.theme.NexusSurface
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScriptsScreen(
    viewModel: ScriptsViewModel,
    onOpenScript: (String) -> Unit,
    onEditScript: (String) -> Unit,
) {
    val context = LocalContext.current
    val projects = viewModel.projects
    val scripts = viewModel.scripts
    val dateFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }

    var nameDialog by remember { mutableStateOf<NameDialogRequest?>(null) }
    var deleteTargetScript by remember { mutableStateOf<ScriptMeta?>(null) }
    var deleteTargetProject by remember { mutableStateOf<Project?>(null) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf<ScriptMeta?>(null) }

    // --- Import (.lua / .luau) via SAF ---
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                var displayName = "script.luau"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) displayName = cursor.getString(idx) ?: displayName
                    }
                }
                val content = context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: ""
                importMessage = viewModel.importScript(displayName, content)
                    ?: "Importado correctamente: $displayName"
            } catch (t: Throwable) {
                importMessage = "Error al importar: ${t.message}"
            }
        }
    }

    // --- Export via SAF ---
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val meta = pendingExport
        pendingExport = null
        if (uri != null && meta != null) {
            try {
                val content = viewModel.exportScript(meta.id)?.content ?: ""
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                importMessage = "Exportado: ${meta.name}.luau"
            } catch (t: Throwable) {
                importMessage = "Error al exportar: ${t.message}"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Mis scripts",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { nameDialog = NameDialogRequest(Kind.PROJECT, null) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Nuevo proyecto", tint = VioletPrimary)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // --- Import / create actions ---
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                importLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
            }) {
                Text("IMPORTAR .lua / .luau", color = VioletPrimary, style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = { nameDialog = NameDialogRequest(Kind.SCRIPT, null) }) {
                Text("+ NUEVO", color = VioletPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }

        // --- Project chips ---
        SectionHeader("Proyectos")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NexusChip(
                label = "Todos",
                selected = viewModel.selectedProjectId == null,
                onClick = { viewModel.selectProject(null) },
            )
            projects.forEach { project ->
                NexusChip(
                    label = project.name,
                    selected = viewModel.selectedProjectId == project.id,
                    onClick = { viewModel.selectProject(project.id) },
                )
            }
        }

        // --- Project management ---
        if (projects.isNotEmpty() && viewModel.selectedProjectId != null) {
            val project = projects.firstOrNull { it.id == viewModel.selectedProjectId }
            if (project != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Proyecto: ${project.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { nameDialog = NameDialogRequest(Kind.RENAME_PROJECT, project) }) {
                        Text("Renombrar", color = VioletPrimary, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { deleteTargetProject = project }) {
                        Text("Eliminar", color = LevelError, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // --- Script list ---
        SectionHeader("Scripts (${scripts.size})")
        if (scripts.isEmpty()) {
            EmptyState(
                title = "No hay scripts aquí",
                subtitle = "Toca + NUEVO para crear uno, o IMPORTA un archivo .lua / .luau",
            )
        } else {
            scripts.forEach { script ->
                ScriptRow(
                    script = script,
                    dateFormat = dateFormat,
                    onOpen = { onOpenScript(script.id) },
                    onEdit = { onEditScript(script.id) },
                    onExport = {
                        pendingExport = script
                        exportLauncher.launch("${script.name}.luau")
                    },
                    onDelete = { deleteTargetScript = script },
                )
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(32.dp))
    }

    // --- Dialogs ---
    nameDialog?.let { request ->
        NameDialog(
            request = request,
            onDismiss = { nameDialog = null },
            onConfirm = { value ->
                when (request.kind) {
                    Kind.PROJECT -> viewModel.createProject(value)
                    Kind.SCRIPT -> viewModel.createScript(value)
                    Kind.RENAME_PROJECT -> request.project?.let { viewModel.renameProject(it.id, value) }
                    Kind.RENAME_SCRIPT -> request.script?.let { viewModel.renameScript(it.id, value) }
                }
                nameDialog = null
            },
        )
    }

    deleteTargetScript?.let { script ->
        ConfirmDeleteDialog(
            title = "¿Eliminar script?",
            message = "Se borrará «${script.name}» de forma permanente.",
            onDismiss = { deleteTargetScript = null },
            onConfirm = {
                viewModel.deleteScript(script.id)
                deleteTargetScript = null
            },
        )
    }

    deleteTargetProject?.let { project ->
        ConfirmDeleteDialog(
            title = "¿Eliminar proyecto?",
            message = "Se borrará «${project.name}» y todos sus scripts.",
            onDismiss = { deleteTargetProject = null },
            onConfirm = {
                viewModel.deleteProject(project.id)
                deleteTargetProject = null
            },
        )
    }

    importMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { importMessage = null },
            containerColor = NexusSurface,
            title = { Text("Archivos") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { importMessage = null }) {
                    Text("OK", color = VioletPrimary)
                }
            },
        )
    }
}

private enum class Kind { PROJECT, SCRIPT, RENAME_PROJECT, RENAME_SCRIPT }

private data class NameDialogRequest(
    val kind: Kind,
    val project: Project? = null,
    val script: ScriptMeta? = null,
)

@Composable
private fun NameDialog(
    request: NameDialogRequest,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val title = when (request.kind) {
        Kind.PROJECT -> "Nuevo proyecto"
        Kind.SCRIPT -> "Nuevo script"
        Kind.RENAME_PROJECT -> "Renombrar proyecto"
        Kind.RENAME_SCRIPT -> "Renombrar script"
    }
    val initial = when {
        request.kind == Kind.RENAME_PROJECT -> request.project?.name ?: ""
        request.kind == Kind.RENAME_SCRIPT -> request.script?.name ?: ""
        else -> ""
    }
    var name by remember { mutableStateOf(TextFieldValue(initial)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexusSurface,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VioletPrimary,
                    focusedLabelColor = VioletPrimary,
                    cursorColor = VioletPrimary,
                ),
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.text.isNotBlank(),
                onClick = { onConfirm(name.text.trim()) },
            ) { Text("Aceptar", color = VioletPrimary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        },
    )
}

@Composable
private fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexusSurface,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Eliminar", color = LevelError) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        },
    )
}

@Composable
private fun ScriptRow(
    script: ScriptMeta,
    dateFormat: SimpleDateFormat,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    NexusCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = script.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "editado ${dateFormat.format(Date(script.updatedAt))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Editar", tint = VioletPrimary)
            }
            TextButton(onClick = onExport) {
                Text("Exportar", style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Eliminar", tint = LevelError)
            }
        }
    }
}

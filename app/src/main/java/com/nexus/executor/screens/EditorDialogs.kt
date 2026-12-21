package com.nexus.executor.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.nexus.executor.storage.Project
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.ui.components.NexusChip
import com.nexus.executor.ui.theme.NexusSurface
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Save-as dialog: script name + target project selection. */
@Composable
fun SaveScriptDialog(
    projects: List<Project>,
    onDismiss: () -> Unit,
    onConfirm: (name: String, projectId: String?) -> Unit,
) {
    var name by remember { mutableStateOf(TextFieldValue("")) }
    var selectedProjectId by remember { mutableStateOf(projects.firstOrNull()?.id) }
    val canSave = name.text.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexusSurface,
        title = { Text("Guardar script") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre del script") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VioletPrimary,
                        focusedLabelColor = VioletPrimary,
                        cursorColor = VioletPrimary,
                    ),
                )
                if (projects.isNotEmpty()) {
                    Text("Proyecto", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        projects.take(4).forEach { project ->
                            NexusChip(
                                label = project.name,
                                selected = project.id == selectedProjectId,
                                onClick = { selectedProjectId = project.id },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onConfirm(name.text.trim(), selectedProjectId) },
            ) { Text("Guardar", color = if (canSave) VioletPrimary else TextSecondary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = TextSecondary) }
        },
    )
}

/** Picker listing every stored script; tapping one loads it into the editor. */
@Composable
fun OpenScriptDialog(
    scripts: List<ScriptMeta>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexusSurface,
        title = { Text("Abrir script") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (scripts.isEmpty()) {
                    Text(
                        text = "No hay scripts guardados todavía.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                scripts.forEach { script ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(script.id) }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = script.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = dateFormat.format(Date(script.updatedAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = VioletPrimary) }
        },
    )
}

package com.nexus.executor.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nexus.executor.HomeViewModel
import com.nexus.executor.console.ConsolePanel
import com.nexus.executor.storage.ScriptMeta
import com.nexus.executor.ui.components.EmptyState
import com.nexus.executor.ui.components.NexusBadge
import com.nexus.executor.ui.components.NexusCard
import com.nexus.executor.ui.components.SectionHeader
import com.nexus.executor.ui.components.ToolbarRow
import com.nexus.executor.ui.theme.LevelResult
import com.nexus.executor.ui.theme.LevelWarn
import com.nexus.executor.ui.theme.NexusBlack
import com.nexus.executor.ui.theme.NexusSurfaceHigh
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletBright
import com.nexus.executor.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenScript: (String) -> Unit,
    onGoToEditor: () -> Unit,
    onGoToScripts: () -> Unit,
    onNewScript: () -> Unit,
    onLoadSample: () -> Unit,
) {
    val recents = viewModel.recents
    val isRunning by viewModel.engineRunning.collectAsState()
    var showConsole by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(20.dp))

            // --- Brand header ---
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Nexus Executor",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Editor Luau para Roblox Android",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
                NexusBadge("Luau ${viewModel.luauVersion}")
            }

            Spacer(Modifier.height(16.dp))

            // --- Engine status ---
            NexusCard(accent = true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isRunning) LevelWarn else LevelResult),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = if (isRunning) "Ejecutando…" else "Motor listo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${viewModel.memoryUsedBytes / 1024} KB",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                val (timeout, memory) = viewModel.limits
                Text(
                    text = "Límites actuales: ${timeout / 1000}s · ${memory / (1024 * 1024)} MB · " +
                        "Aislamiento por ejecución",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.TextButton(onClick = { viewModel.resetEngine() }) {
                        Text("Reiniciar motor", color = VioletPrimary)
                    }
                    androidx.compose.material3.TextButton(onClick = { showConsole = !showConsole }) {
                        Text(if (showConsole) "Ocultar consola" else "Ver consola", color = VioletPrimary)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // --- Quick actions ---
            SectionHeader("Acciones rápidas")
            ToolbarRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                QuickAction(
                    modifier = Modifier.weight(1f),
                    icon = { Icon(Icons.Filled.Add, contentDescription = null, tint = NexusBlack) },
                    label = "Nuevo",
                    onClick = onNewScript,
                )
                QuickAction(
                    modifier = Modifier.weight(1f),
                    icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = NexusBlack) },
                    label = "Ejemplo",
                    onClick = onLoadSample,
                )
                QuickAction(
                    modifier = Modifier.weight(1f),
                    icon = { Icon(Icons.Filled.Edit, contentDescription = null, tint = VioletBright) },
                    label = "Editor",
                    onClick = onGoToEditor,
                    secondary = true,
                )
                QuickAction(
                    modifier = Modifier.weight(1f),
                    icon = { Icon(Icons.Filled.List, contentDescription = null, tint = VioletBright) },
                    label = "Scripts",
                    onClick = onGoToScripts,
                    secondary = true,
                )
            }

            Spacer(Modifier.height(8.dp))

            // --- Recent scripts ---
            SectionHeader(
                title = "Recientes",
                actionLabel = "Ver todos",
                onAction = onGoToScripts,
            )
            if (recents.isEmpty()) {
                EmptyState(
                    title = "Aún no tienes scripts",
                    subtitle = "Crea uno desde el editor o importa un archivo .lua / .luau",
                )
            } else {
                recents.forEach { meta ->
                    RecentScriptRow(meta = meta, onClick = { onOpenScript(meta.id) })
                    Spacer(Modifier.height(8.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
        }

        // --- Console overlay ---
        AnimatedVisibility(
            visible = showConsole,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NexusBlack)
                    .padding(bottom = 8.dp),
            ) {
                ConsolePanel(store = viewModel.console, maxHeightDp = 360)
            }
        }
    }
}

@Composable
private fun QuickAction(
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    secondary: Boolean = false,
) {
    val background = if (secondary) NexusSurfaceHigh else VioletPrimary
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { icon() }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (secondary) TextSecondary else NexusBlack,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentScriptRow(meta: ScriptMeta, onClick: () -> Unit) {
    val date = remember(meta.updatedAt) {
        SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(meta.updatedAt))
    }
    NexusCard(onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = meta.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "actualizado $date",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Text(
                text = "Abrir",
                style = MaterialTheme.typography.labelLarge,
                color = VioletBright,
            )
        }
    }
}

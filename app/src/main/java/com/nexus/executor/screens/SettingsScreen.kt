package com.nexus.executor.screens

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexus.executor.SettingsViewModel
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.ui.components.NexusBadge
import com.nexus.executor.ui.components.NexusCard
import com.nexus.executor.ui.components.SectionHeader
import com.nexus.executor.ui.theme.LevelError
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.VioletPrimary
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(20.dp))

        Text(
            text = "Ajustes",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Límites de ejecución y mantenimiento",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )

        Spacer(Modifier.height(16.dp))

        // --- Time limit ---
        NexusCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Tiempo máximo", style = MaterialTheme.typography.titleMedium)
                NexusBadge("${viewModel.timeoutMs / 1000} s")
            }
            Text(
                text = "El script se detiene automáticamente al superar este tiempo.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            Slider(
                value = viewModel.timeoutMs.toFloat(),
                onValueChange = { viewModel.setTimeout(it.roundToInt()) },
                valueRange = NexusConfig.MIN_TIMEOUT_MS.toFloat()..NexusConfig.MAX_TIMEOUT_MS.toFloat(),
                steps = ((NexusConfig.MAX_TIMEOUT_MS - NexusConfig.MIN_TIMEOUT_MS) / NexusConfig.TIMEOUT_STEP_MS - 1).toInt(),
                colors = SliderDefaults.colors(
                    thumbColor = VioletPrimary,
                    activeTrackColor = VioletPrimary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
        }

        Spacer(Modifier.height(12.dp))

        // --- Memory limit ---
        NexusCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Memoria máxima", style = MaterialTheme.typography.titleMedium)
                NexusBadge("${viewModel.memoryBytes / (1024 * 1024)} MB")
            }
            Text(
                text = "Presupuesto de memoria del estado de Luau por ejecución.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            val steps = (
                (NexusConfig.MAX_MEMORY_BYTES - NexusConfig.MIN_MEMORY_BYTES) /
                    NexusConfig.MEMORY_STEP_BYTES - 1
                ).toInt()
            Slider(
                value = viewModel.memoryBytes.toFloat(),
                onValueChange = { viewModel.setMemory(it.roundToInt().toLong()) },
                valueRange = NexusConfig.MIN_MEMORY_BYTES.toFloat()..NexusConfig.MAX_MEMORY_BYTES.toFloat(),
                steps = steps,
                colors = SliderDefaults.colors(
                    thumbColor = VioletPrimary,
                    activeTrackColor = VioletPrimary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { viewModel.resetLimits() }) {
                Text("Restaurar límites", color = VioletPrimary)
            }
        }

        Spacer(Modifier.height(8.dp))

        // --- Maintenance ---
        SectionHeader("Mantenimiento")
        NexusCard {
            Text(
                text = "Consola",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Borra el historial de registros (info, resultados, errores).",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            TextButton(onClick = { viewModel.clearConsole() }) {
                Text("Limpiar consola", color = VioletPrimary)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Motor Luau",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Reinicia el estado de Lua: se pierden las globales de ejecuciones anteriores. " +
                    "Memoria actual: ${viewModel.engineMemoryUsed / 1024} KB.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            TextButton(onClick = { viewModel.resetEngine() }) {
                Text("Reiniciar motor", color = LevelError)
            }
        }

        Spacer(Modifier.height(12.dp))

        // --- About ---
        SectionHeader("Acerca de")
        NexusCard {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${NexusConfig.APP_NAME} v${viewModel.versionName}",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Motor: Luau ${viewModel.luauVersion} (oficial, compilado con NDK)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Text(
                    text = "Scripts guardados en el almacenamiento privado de la app. " +
                        "Importar/exportar usa el selector de archivos del sistema (sin permisos extra).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

package com.nexus.executor.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.nexus.executor.SettingsViewModel
import com.nexus.executor.config.NexusConfig
import com.nexus.executor.overlay.OverlayController
import com.nexus.executor.ui.components.NexusBadge
import com.nexus.executor.ui.components.NexusCard
import com.nexus.executor.ui.components.SectionHeader
import com.nexus.executor.ui.theme.LevelError
import com.nexus.executor.ui.theme.LevelWarn
import com.nexus.executor.ui.theme.TextSecondary
import com.nexus.executor.ui.theme.TextTertiary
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

        // --- Floating overlay (ball over Roblox) ---
        OverlaySettingsCard()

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

/**
 * Overlay section: enable/disable the floating ball, grant the two system
 * permissions it needs and tune when it appears. State is re-read on every
 * resume because the user may return from the system settings screens.
 */
@Composable
private fun OverlaySettingsCard() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var stateTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) stateTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val enabled = remember(stateTick) { OverlayController.isEnabled(context) }
    val canOverlay = remember(stateTick) { OverlayController.hasOverlayPermission(context) }
    val detectionOn = remember(stateTick) { OverlayController.isMatchDetectionEnabled(context) }
    val lastWindow = remember(stateTick) { OverlayController.lastRobloxWindow(context) }
    val showInMenu by OverlayController.showInMenu.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* The FGS notification stays visible in Task Manager either way. */ }

    SectionHeader("Bola flotante")
    NexusCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Bola flotante", style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = enabled,
                onCheckedChange = { value ->
                    OverlayController.setEnabled(context, value)
                    if (value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    stateTick++
                },
            )
        }
        Text(
            text = "Al entrar en una partida de Roblox aparece una bola violeta arrastrable; " +
                "al tocarla se abre el executor flotante (X para cerrar). Los scripts se " +
                "ejecutan en el motor de Nexus: la bola flota sobre Roblox pero no modifica el juego.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Superponer sobre otras apps", style = MaterialTheme.typography.bodyMedium)
            NexusBadge(if (canOverlay) "Otorgado" else "Falta")
        }
        if (!canOverlay) {
            TextButton(onClick = { context.startActivity(OverlayController.overlayPermissionIntent(context)) }) {
                Text("Conceder permiso", color = VioletPrimary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Detección de partida", style = MaterialTheme.typography.bodyMedium)
            NexusBadge(if (detectionOn) "Activa" else "Inactiva")
        }
        if (!detectionOn) {
            TextButton(onClick = { context.startActivity(OverlayController.accessibilitySettingsIntent()) }) {
                Text("Activar detección (accesibilidad)", color = VioletPrimary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Mostrar también en el menú", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "La bola aparece con Roblox abierto, no solo en partida.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
            Switch(
                checked = showInMenu,
                onCheckedChange = { OverlayController.setShowInMenu(context, it) },
            )
        }

        if (enabled && !canOverlay) {
            Text(
                text = "Falta el permiso de superponer apps: la bola no se mostrará.",
                style = MaterialTheme.typography.labelSmall,
                color = LevelWarn,
            )
        }
        if (enabled && canOverlay && !detectionOn && !showInMenu) {
            Text(
                text = "Sin la detección de partida la bola no aparecerá.",
                style = MaterialTheme.typography.labelSmall,
                color = LevelWarn,
            )
        }
        lastWindow?.let { window ->
            Text(
                text = "Última ventana de Roblox: $window",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

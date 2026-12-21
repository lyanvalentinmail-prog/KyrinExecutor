package com.nexus.executor

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexus.executor.screens.EditorScreen
import com.nexus.executor.screens.HomeScreen
import com.nexus.executor.screens.ScriptsScreen
import com.nexus.executor.screens.SettingsScreen
import com.nexus.executor.ui.theme.NexusBlack
import com.nexus.executor.ui.theme.TextTertiary
import com.nexus.executor.ui.theme.VioletPrimary

/** The four sections of the bottom bar. */
enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Filled.Home),
    EDITOR("Editor", Icons.Filled.Edit),
    SCRIPTS("Scripts", Icons.Filled.List),
    SETTINGS("Ajustes", Icons.Filled.Settings),
}

@Composable
fun NexusApp() {
    // ViewModels are activity-scoped: all tabs share the same instances.
    val homeViewModel: HomeViewModel = viewModel()
    val editorViewModel: EditorViewModel = viewModel()
    val scriptsViewModel: ScriptsViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME.name) }
    val tab = remember(selectedTab) { AppTab.valueOf(selectedTab) }

    fun goTo(target: AppTab) {
        selectedTab = target.name
        if (target == AppTab.HOME || target == AppTab.SCRIPTS) {
            homeViewModel.refresh()
        }
        if (target == AppTab.SCRIPTS) {
            scriptsViewModel.refresh()
        }
    }

    fun openInEditor(scriptId: String) {
        editorViewModel.openScript(scriptId)
        goTo(AppTab.EDITOR)
    }

    Scaffold(
        containerColor = NexusBlack,
        bottomBar = {
            NavigationBar(containerColor = NexusBlack) {
                AppTab.entries.forEach { current ->
                    val selected = current == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { goTo(current) },
                        icon = {
                            Icon(
                                imageVector = current.icon,
                                contentDescription = current.label,
                            )
                        },
                        label = {
                            Text(current.label)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = VioletPrimary,
                            selectedTextColor = VioletPrimary,
                            unselectedIconColor = TextTertiary,
                            unselectedTextColor = TextTertiary,
                            indicatorColor = VioletPrimary.copy(alpha = 0.16f),
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Crossfade(
            targetState = tab,
            animationSpec = tween(durationMillis = 220),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) { current ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NexusBlack),
            ) {
                when (current) {
                    AppTab.HOME -> HomeScreen(
                        viewModel = homeViewModel,
                        onOpenScript = ::openInEditor,
                        onGoToEditor = { goTo(AppTab.EDITOR) },
                        onGoToScripts = { goTo(AppTab.SCRIPTS) },
                        onNewScript = {
                            editorViewModel.newScript()
                            goTo(AppTab.EDITOR)
                        },
                        onLoadSample = {
                            editorViewModel.loadSample()
                            goTo(AppTab.EDITOR)
                        },
                    )

                    AppTab.EDITOR -> EditorScreen(
                        viewModel = editorViewModel,
                        scriptsViewModel = scriptsViewModel,
                    )

                    AppTab.SCRIPTS -> ScriptsScreen(
                        viewModel = scriptsViewModel,
                        onOpenScript = ::openInEditor,
                        onEditScript = { scriptId ->
                            editorViewModel.openScript(scriptId)
                            goTo(AppTab.EDITOR)
                        },
                    )

                    AppTab.SETTINGS -> SettingsScreen(viewModel = settingsViewModel)
                }
            }
        }
    }
}

package com.nexus.executor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.nexus.executor.overlay.OverlayController
import com.nexus.executor.ui.theme.NexusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Reconcile the floating ball with preferences (e.g. permission was
        // granted from Settings while the service was down).
        OverlayController.sync(this)
        setContent {
            NexusTheme {
                NexusApp()
            }
        }
    }
}

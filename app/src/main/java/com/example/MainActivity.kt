package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AutoLaunchManager
import com.example.service.MacroAccessibilityService
import com.example.ui.LauncherHomeScreen
import com.example.ui.LauncherViewModel
import com.example.ui.theme.LauncherLiteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        AutoLaunchManager.registerUnlockReceiver(applicationContext) {
            AutoLaunchManager.checkAndTrigger(applicationContext, source = "unlock")
        }

        setContent {
            LauncherLiteTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val macroRuntime by MacroAccessibilityService.runtimeState.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    viewModel.toasts.collect { message ->
                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                    }
                }

                LauncherHomeScreen(
                    state = state,
                    macroRuntimeState = macroRuntime,
                    viewModel = viewModel,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching { viewModel.onResume() }
    }

    override fun onPause() {
        runCatching { viewModel.onPause() }
        super.onPause()
    }

    override fun onDestroy() {
        runCatching { AutoLaunchManager.unregisterUnlockReceiver(applicationContext) }
        super.onDestroy()
    }
}

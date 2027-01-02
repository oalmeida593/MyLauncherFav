package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AutoLaunchManager
import com.example.service.MacroAccessibilityService
import com.example.ui.LauncherHomeScreen
import com.example.ui.LauncherViewModel
import com.example.ui.theme.LauncherLiteTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    private var screenOffReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        viewModel.syncAutoLaunchReceiver()
        registerScreenOffReceiver()

        setContent {
            LauncherLiteTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val macroRuntime by MacroAccessibilityService.runtimeState.collectAsStateWithLifecycle()

                LaunchedEffect(state.settings.customStatusBarEnabled) {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (state.settings.customStatusBarEnabled) {
                        controller.hide(WindowInsetsCompat.Type.statusBars())
                    } else {
                        controller.show(WindowInsetsCompat.Type.statusBars())
                    }
                }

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

    private fun registerScreenOffReceiver() {
        if (screenOffReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                    runCatching { viewModel.onScreenOff() }
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(receiver, filter)
            }
            screenOffReceiver = receiver
        }
    }

    override fun onResume() {
        super.onResume()
        runCatching {
            viewModel.syncAutoLaunchReceiver()
            viewModel.onResume()
        }
    }

    override fun onPause() {
        runCatching { viewModel.onPause() }
        super.onPause()
    }

    override fun onStop() {
        runCatching { viewModel.onStop() }
        super.onStop()
    }

    override fun onDestroy() {
        screenOffReceiver?.let { runCatching { unregisterReceiver(it) } }
        screenOffReceiver = null
        runCatching { AutoLaunchManager.unregisterUnlockReceiver(applicationContext) }
        super.onDestroy()
    }
}

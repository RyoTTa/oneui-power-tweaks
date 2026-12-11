package com.galaxy.powermanager

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.galaxy.powermanager.ui.AdvancedScreen
import com.galaxy.powermanager.ui.MainScreen
import com.galaxy.powermanager.ui.MainViewModel
import com.galaxy.powermanager.ui.PermissionScreen
import com.galaxy.powermanager.ui.theme.GalaxyPowerTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var requestedScreen by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        requestedScreen = intent?.getStringExtra(EXTRA_SCREEN)
        setContent {
            GalaxyPowerTheme {
                App(vm, requestedScreen) { requestedScreen = null }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedScreen = intent.getStringExtra(EXTRA_SCREEN)
    }

    override fun onResume() {
        super.onResume()
        // The permission may have been granted from a PC while the app was in the background.
        vm.refresh()
    }

    companion object {
        const val EXTRA_SCREEN = "screen"
        const val SCREEN_MAIN = "main"
        const val SCREEN_PERMISSION = "permission"
        const val SCREEN_ADVANCED = "advanced"
    }
}

@Composable
private fun App(vm: MainViewModel, requestedScreen: String?, onRequestConsumed: () -> Unit) {
    val state by vm.state.collectAsState()
    var screen by rememberSaveable { mutableStateOf(MainActivity.SCREEN_MAIN) }
    LaunchedEffect(requestedScreen) {
        if (requestedScreen != null) {
            screen = requestedScreen
            onRequestConsumed()
        }
    }
    val goHome = { screen = MainActivity.SCREEN_MAIN }
    BackHandler(enabled = screen != MainActivity.SCREEN_MAIN, onBack = goHome)

    when (screen) {
        MainActivity.SCREEN_PERMISSION -> PermissionScreen(state, vm, onBack = goHome)
        MainActivity.SCREEN_ADVANCED -> AdvancedScreen(state, vm, onBack = goHome)
        else -> MainScreen(
            state, vm,
            onOpenPermission = { screen = MainActivity.SCREEN_PERMISSION },
            onOpenAdvanced = { screen = MainActivity.SCREEN_ADVANCED },
        )
    }
}

package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.ai.configureAppCheck
import com.example.game.render.GameViewModel
import com.example.game.settings.SteeringMode
import com.example.game.ui.GameHudScreen
import com.example.game.ui.TiltSteeringController
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI/ViewModels/Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Full-screen Unity-style sticky immersive landscape mode
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            MyApplicationTheme {
                val hud by gameViewModel.hudState.collectAsStateWithLifecycle()
                val settings by gameViewModel.settingsState.collectAsStateWithLifecycle()
                val aiState by gameViewModel.aiState.collectAsStateWithLifecycle()
                val isSearching by gameViewModel.isSearchingLocation.collectAsStateWithLifecycle()

                // Activate real accelerometer tilt steering whenever Tilt mode is chosen
                DisposableEffect(settings.steeringMode) {
                    val controller = if (settings.steeringMode == SteeringMode.GYRO) {
                        TiltSteeringController(this@MainActivity) { axis ->
                            gameViewModel.updateInput { it.copy(steerAxis = axis) }
                        }.also { it.start() }
                    } else {
                        null
                    }
                    onDispose {
                        controller?.stop()
                        if (settings.steeringMode != SteeringMode.GYRO) {
                            gameViewModel.updateInput { it.copy(steerAxis = 0f) }
                        }
                    }
                }

                val locationLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                ) { grants ->
                    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                        grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (granted) {
                        gameViewModel.activateLiveGps()
                    } else {
                        gameViewModel.engine.showToast("Location denied — using Mumbai district", 2.4f)
                    }
                }
                GameHudScreen(
                    viewModel = gameViewModel,
                    hud = hud,
                    settings = settings,
                    aiState = aiState,
                    isSearchingLocation = isSearching,
                    onRequestLocation = {
                        locationLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onResume()
    }

    override fun onPause() {
        gameViewModel.onPause()
        super.onPause()
    }
}

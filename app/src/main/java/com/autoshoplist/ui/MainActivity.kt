package com.autoshoplist.ui

import android.Manifest
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autoshoplist.ui.theme.AutoShopListTheme
import com.autoshoplist.work.Notifier
import com.autoshoplist.work.RefreshWorker

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            // Debug builds only: lets on-device UI checks run while the test phone is locked,
            // and `adb shell am start ... --ez run_background_check true` runs the background job now.
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            if (intent.getBooleanExtra("run_background_check", false)) {
                RefreshWorker.runNow(this)
                finish()
                return
            }
        }
        enableEdgeToEdge()
        setContent {
            AutoShopListTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                val askForNotifications = {
                    if (Build.VERSION.SDK_INT >= 33 && !Notifier.canNotify(this)) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                when {
                    !state.loaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    !state.prefs.onboarded -> OnboardingScreen(state, viewModel) {
                        viewModel.finishOnboarding()
                        askForNotifications()
                    }
                    showSettings -> {
                        BackHandler { showSettings = false }
                        SettingsScreen(state, viewModel, onBack = { showSettings = false }, onEnableNotifications = askForNotifications)
                    }
                    else -> MainScreen(state, viewModel, onOpenSettings = { showSettings = true })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Coming back to the app after a while: get the latest deals if the saved ones are old.
        viewModel.refreshIfStale()
    }
}

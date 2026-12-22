package com.autoshoplist.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autoshoplist.ui.theme.AutoShopListTheme
import com.autoshoplist.ui.theme.Ink

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** The app speaks Lithuanian, including the built-in texts of dialogs and text fields, whatever the phone's language. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(Configuration().apply { setLocale(Format.lt) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            // Debug builds only: lets on-device UI checks run while the test phone is locked.
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        // Every screen has a dark header and a white page.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            AutoShopListTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                var showSettings by rememberSaveable { mutableStateOf(false) }

                when {
                    !state.loaded -> Box(Modifier.fillMaxSize().background(Ink), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ComposeColor.White)
                    }
                    !state.prefs.onboarded -> OnboardingScreen(state, viewModel) { viewModel.finishOnboarding() }
                    showSettings -> {
                        BackHandler { showSettings = false }
                        SettingsScreen(state, viewModel, onBack = { showSettings = false })
                    }
                    else -> MainScreen(state, viewModel, onOpenSettings = { showSettings = true })
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Every time the app is opened, check the stores for new deals.
        viewModel.refreshOnOpen()
    }
}

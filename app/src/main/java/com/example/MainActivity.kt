package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.FretAppContainer
import com.example.core.designsystem.FretTheme
import com.example.core.preferences.FretSettings
import com.example.navigation.FretAppShell

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: FretAppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        appContainer = FretAppContainer(applicationContext)

        setContent {
            val settings by appContainer.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = FretSettings())

            FretTheme(themeMode = settings.themeMode) {
                FretAppShell(container = appContainer)
            }
        }
    }

    override fun onDestroy() {
        if (::appContainer.isInitialized) {
            appContainer.release()
        }
        super.onDestroy()
    }
}

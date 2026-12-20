package com.jarvis.assistant

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.jarvis.assistant.settings.JarvisSettingsStore
import com.jarvis.assistant.ui.JarvisApp
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.JarvisThemeMode
import com.jarvis.assistant.wakeword.WakeWordEventBus
import com.jarvis.assistant.wakeword.WakeWordForegroundService
import com.jarvis.assistant.wakeword.WakeWordKeywords
import com.jarvis.assistant.wakeword.WakeWordTrigger

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must be called before super.onCreate() to hand off cleanly with zero white flash.
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        handleWakeWordIntent(intent)

        setContent {
            val settingsStore = remember { JarvisSettingsStore.create(applicationContext) }
            val settings by settingsStore.settings.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (settings.themeMode) {
                JarvisThemeMode.DARK -> true
                JarvisThemeMode.LIGHT -> false
                JarvisThemeMode.SYSTEM -> systemDark
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            JarvisTheme(themeMode = settings.themeMode) {
                JarvisApp(
                    settingsStore = settingsStore,
                    themeMode = settings.themeMode,
                    onThemeModeChange = { settingsStore.setThemeMode(it) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeWordIntent(intent)
    }

    private fun handleWakeWordIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(WakeWordForegroundService.EXTRA_WAKE_TRIGGERED, false) == true) {
            val keyword = intent.getStringExtra(WakeWordForegroundService.EXTRA_KEYWORD)
                ?: WakeWordKeywords.HEY_JARVIS
            val confidence = intent.getFloatExtra(WakeWordForegroundService.EXTRA_CONFIDENCE, 0.99f)
            val simulated = intent.getBooleanExtra(WakeWordForegroundService.EXTRA_IS_SIMULATED, false)
            intent.removeExtra(WakeWordForegroundService.EXTRA_WAKE_TRIGGERED)
            WakeWordEventBus.emitTrigger(
                WakeWordTrigger(keyword = keyword, confidence = confidence, isSimulated = simulated),
            )
        }
    }
}

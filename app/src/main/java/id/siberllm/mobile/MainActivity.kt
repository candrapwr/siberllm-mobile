package id.siberllm.mobile

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import id.siberllm.mobile.ui.Mobile
import id.siberllm.mobile.ui.SiberTheme

class MainActivity : ComponentActivity() {
    private val state by viewModels<ChatViewModel>()
    private val hub by viewModels<HubViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { state.busy }
        splash.setOnExitAnimationListener { screen ->
            screen.view.animate().alpha(0f).setDuration(180).withEndAction {
                screen.remove()
                val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
                updateSystemBars(useDarkTheme(systemDark))
            }.start()
        }
        setContent {
            val dark = useDarkTheme(isSystemInDarkTheme())
            SideEffect { updateSystemBars(dark) }
            SiberTheme(dark) { Mobile(state, hub) }
        }
    }

    private fun useDarkTheme(systemDark: Boolean) = when (state.theme) {
        Theme.SYSTEM -> systemDark
        Theme.DARK -> true
        Theme.LIGHT -> false
    }

    private fun updateSystemBars(dark: Boolean) {
        val style = if (dark) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
        enableEdgeToEdge(style, style)
    }
}

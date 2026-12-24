package com.xcodiene.browser

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.ui.browser.BrowserScreen
import com.xcodiene.browser.ui.browser.BrowserViewModel
import com.xcodiene.browser.ui.theme.XcodieneTheme

/**
 * Primary launcher activity for XCODIENE Browser.
 * Applies persisted Appearance mode to both [XcodieneTheme] and edge-to-edge system bars.
 */
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
    )

    val appContainer = (application as XcodieneApplication).container

    setContent {
      val browserViewModel: BrowserViewModel = viewModel(
        factory = BrowserViewModel.Factory(appContainer),
      )
      val uiState by browserViewModel.uiState.collectAsStateWithLifecycle()
      val useDarkBars = when (uiState.settings.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
      }

      SideEffect {
        val barStyle = if (useDarkBars) {
          SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(
          statusBarStyle = barStyle,
          navigationBarStyle = barStyle,
        )
      }

      XcodieneTheme(themeMode = uiState.settings.themeMode) {
        BrowserScreen(viewModel = browserViewModel)
      }
    }
  }
}

package com.xcodiene.browser

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xcodiene.browser.ui.browser.BrowserScreen
import com.xcodiene.browser.ui.browser.BrowserViewModel
import com.xcodiene.browser.ui.theme.XcodieneTheme

/**
 * Primary launcher activity for XCODIENE Browser.
 * Configures edge-to-edge dark system bars and hosts the GeckoView-backed [BrowserScreen].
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
      XcodieneTheme {
        val browserViewModel: BrowserViewModel = viewModel(
          factory = BrowserViewModel.Factory(appContainer),
        )
        BrowserScreen(viewModel = browserViewModel)
      }
    }
  }
}

package com.xcodiene.browser.ui.browser

import androidx.compose.runtime.Immutable
import com.xcodiene.browser.engine.BrowserPageState
import com.xcodiene.browser.engine.EngineState
import com.xcodiene.browser.engine.PendingPermissionPrompt
import com.xcodiene.browser.engine.SessionPrivacyInfo
import com.xcodiene.browser.privacy.NetworkPrivacySnapshot
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.ui.settings.SettingsRoute

/**
 * Immutable UI state for the browser screen and Stage 2.5 settings overlay.
 */
@Immutable
data class BrowserUiState(
  val engineState: EngineState = EngineState.Standby,
  val pageState: BrowserPageState = BrowserPageState(),
  val settings: BrowserSettings = BrowserSettings(),
  val networkPrivacy: NetworkPrivacySnapshot = NetworkPrivacySnapshot(),
  val sessionInfo: SessionPrivacyInfo = SessionPrivacyInfo(),
  val addressInput: String = "",
  val isAddressFocused: Boolean = false,
  val inputError: String? = null,
  val isSettingsOpen: Boolean = false,
  val settingsRoute: SettingsRoute = SettingsRoute.HUB,
  val settingsSearchQuery: String = "",
  val pendingPermission: PendingPermissionPrompt? = null,
  val settingsStatusMessage: String? = null,
)

package com.xcodiene.browser.ui.browser

import androidx.compose.runtime.Immutable
import com.xcodiene.browser.engine.BrowserPageState
import com.xcodiene.browser.engine.EngineState
import com.xcodiene.browser.engine.PendingPermissionPrompt
import com.xcodiene.browser.settings.BrowserSettings

/**
 * Immutable UI state for the browser screen and settings overlay.
 */
@Immutable
data class BrowserUiState(
  val engineState: EngineState = EngineState.Standby,
  val pageState: BrowserPageState = BrowserPageState(),
  val settings: BrowserSettings = BrowserSettings(),
  val addressInput: String = "",
  val isAddressFocused: Boolean = false,
  val inputError: String? = null,
  val isSettingsOpen: Boolean = false,
  val pendingPermission: PendingPermissionPrompt? = null,
  val settingsStatusMessage: String? = null,
)

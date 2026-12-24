package com.xcodiene.browser.ui.browser

import androidx.compose.runtime.Immutable
import com.xcodiene.browser.engine.BrowserPageState
import com.xcodiene.browser.engine.EngineState

/**
 * Immutable UI state for the Stage 2 browser screen.
 */
@Immutable
data class BrowserUiState(
  val engineState: EngineState = EngineState.Standby,
  val pageState: BrowserPageState = BrowserPageState(),
  val addressInput: String = "",
  val isAddressFocused: Boolean = false,
  val inputError: String? = null,
)

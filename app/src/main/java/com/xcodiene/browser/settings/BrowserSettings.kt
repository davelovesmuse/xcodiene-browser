package com.xcodiene.browser.settings

import com.xcodiene.browser.privacy.PrivacyConfig
import kotlinx.coroutines.flow.StateFlow

/**
 * Top-level browser preferences model.
 */
data class BrowserSettings(
  val defaultSearchEngineId: String = "duckduckgo",
  val privacyConfig: PrivacyConfig = PrivacyConfig(),
  val enforceDarkTheme: Boolean = true,
  val hardwareAccelerationEnabled: Boolean = true,
)

/**
 * Persistence boundary for browser settings (implementation deferred to a later stage).
 */
interface SettingsRepositoryContract {
  val settings: StateFlow<BrowserSettings>
}

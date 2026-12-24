package com.xcodiene.browser.privacy

/**
 * Standard tracking protection levels supported by browser policy configuration.
 */
enum class TrackingProtectionLevel {
  STANDARD,
  STRICT,
}

/**
 * Explicit, transparent user privacy preferences model.
 *
 * Stage 1 defines configuration contracts only.
 */
data class PrivacyConfig(
  val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
  val httpsOnlyMode: Boolean = true,
  val clearDataOnExit: Boolean = false,
  val sendGlobalPrivacyControl: Boolean = true,
)

/**
 * Boundary interface for applying user-visible privacy policies to the engine.
 */
interface PrivacyPolicyContract {
  fun currentConfig(): PrivacyConfig
}

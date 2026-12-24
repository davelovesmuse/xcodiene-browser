package com.xcodiene.browser.privacy

/**
 * Enhanced Tracking Protection levels mapped to GeckoView ContentBlocking.EtpLevel.
 */
enum class TrackingProtectionLevel(val id: String, val label: String) {
  OFF("off", "Off"),
  STANDARD("standard", "Standard"),
  STRICT("strict", "Strict");

  companion object {
    fun fromId(raw: String?): TrackingProtectionLevel =
      entries.firstOrNull { it.id == raw } ?: STANDARD
  }
}

/**
 * Cookie storage policies mapped directly to GeckoView ContentBlocking.CookieBehavior.
 */
enum class CookiePolicy(val id: String, val label: String) {
  ALLOW_ALL("allow_all", "Allow All"),
  BLOCK_TRACKERS("block_trackers", "Block Trackers"),
  BLOCK_CROSS_SITE("block_cross_site", "Isolate Cross-Site"),
  BLOCK_ALL("block_all", "Block All");

  companion object {
    fun fromId(raw: String?): CookiePolicy =
      entries.firstOrNull { it.id == raw } ?: BLOCK_TRACKERS
  }
}

/**
 * Explicit, transparent user privacy preferences backed by real GeckoView 140.0 APIs.
 *
 * Does not include fingerprint manipulation, UA spoofing, or anti-abuse bypasses.
 */
data class PrivacyConfig(
  val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STANDARD,
  val cookiePolicy: CookiePolicy = CookiePolicy.BLOCK_TRACKERS,
  val safeBrowsingEnabled: Boolean = true,
)

/**
 * Boundary interface for exposing active user-visible privacy policies.
 */
interface PrivacyPolicyContract {
  fun currentConfig(): PrivacyConfig
}

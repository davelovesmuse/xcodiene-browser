package com.xcodiene.browser.privacy

import com.xcodiene.browser.settings.BrowserProfiles
import com.xcodiene.browser.settings.SitePermissionPolicy
import java.net.URI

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
 * Website permission categories governed by GeckoSession.PermissionDelegate.
 */
enum class SitePermissionType(val id: String, val displayName: String) {
  LOCATION("location", "Location"),
  CAMERA("camera", "Camera"),
  MICROPHONE("microphone", "Microphone"),
  NOTIFICATIONS("notifications", "Notifications");

  companion object {
    fun fromId(raw: String?): SitePermissionType? =
      entries.firstOrNull { it.id == raw }
  }
}

/**
 * Per-origin permission override rule persisted in DataStore.
 */
data class SitePermissionRule(
  val origin: String,
  val type: SitePermissionType,
  val policy: SitePermissionPolicy,
)

/**
 * Bounded permission decision log entry. Simulated test entries are always flagged
 * with [isSimulated] = true.
 */
data class PermissionHistoryEntry(
  val id: String,
  val origin: String,
  val type: SitePermissionType,
  val decisionLabel: String,
  val isSimulated: Boolean = false,
  val timestampMs: Long,
)

/**
 * Explicit, transparent user privacy preferences backed by real GeckoView 140.0 APIs.
 */
data class PrivacyConfig(
  val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STANDARD,
  val cookiePolicy: CookiePolicy = CookiePolicy.BLOCK_TRACKERS,
  val safeBrowsingEnabled: Boolean = true,
  val blockFingerprintingTrackers: Boolean = true,
  val storageIsolationEnabled: Boolean = true,
)

/**
 * Boundary interface for exposing active user-visible privacy policies.
 */
interface PrivacyPolicyContract {
  fun currentConfig(): PrivacyConfig
}

/**
 * Helpers for normalizing website origins and encoding/decoding per-site permission rules
 * and bounded permission history logs for Jetpack DataStore.
 */
object SitePermissionsCodec {
  const val MAX_RULES = 100
  const val MAX_HISTORY_ENTRIES = 50

  fun normalizeOrigin(raw: String): String {
    val trimmed = raw.trim().lowercase()
    if (trimmed.isEmpty()) return ""
    return try {
      val parsed = URI(trimmed)
      val scheme = parsed.scheme
      val host = parsed.host
      if (!scheme.isNullOrBlank() && !host.isNullOrBlank()) {
        val port = if (parsed.port != -1) ":${parsed.port}" else ""
        "$scheme://$host$port"
      } else {
        trimmed.removeSuffix("/")
      }
    } catch (_: Exception) {
      trimmed.removeSuffix("/")
    }
  }

  fun findMatchingRule(
    rules: List<SitePermissionRule>,
    rawOrigin: String,
    type: SitePermissionType,
  ): SitePermissionRule? {
    val normalized = normalizeOrigin(rawOrigin)
    if (normalized.isEmpty()) return null
    return rules.firstOrNull { rule ->
      rule.type == type && normalizeOrigin(rule.origin) == normalized
    }
  }

  fun encodeRules(rules: List<SitePermissionRule>): String {
    return rules.take(MAX_RULES).joinToString(BrowserProfiles.RECORD_SEP) { r ->
      listOf(
        normalizeOrigin(r.origin),
        r.type.id,
        r.policy.id,
      ).joinToString(BrowserProfiles.FIELD_SEP, transform = BrowserProfiles::escapeCodecField)
    }
  }

  fun decodeRules(raw: String?): List<SitePermissionRule> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(BrowserProfiles.RECORD_SEP).mapNotNull { record ->
      val fields = BrowserProfiles.splitEscapedFields(record)
      if (fields.size < 3) return@mapNotNull null
      val origin = normalizeOrigin(fields[0])
      val type = SitePermissionType.fromId(fields[1]) ?: return@mapNotNull null
      val policy = SitePermissionPolicy.fromId(fields[2])
      if (origin.isEmpty()) return@mapNotNull null
      SitePermissionRule(origin = origin, type = type, policy = policy)
    }.take(MAX_RULES)
  }

  fun encodeHistory(entries: List<PermissionHistoryEntry>): String {
    return entries.take(MAX_HISTORY_ENTRIES).joinToString(BrowserProfiles.RECORD_SEP) { e ->
      listOf(
        e.id,
        e.origin,
        e.type.id,
        e.decisionLabel,
        if (e.isSimulated) "1" else "0",
        e.timestampMs.toString(),
      ).joinToString(BrowserProfiles.FIELD_SEP, transform = BrowserProfiles::escapeCodecField)
    }
  }

  fun decodeHistory(raw: String?): List<PermissionHistoryEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(BrowserProfiles.RECORD_SEP).mapNotNull { record ->
      val fields = BrowserProfiles.splitEscapedFields(record)
      if (fields.size < 6) return@mapNotNull null
      val id = fields[0].trim()
      val origin = fields[1].trim()
      val type = SitePermissionType.fromId(fields[2]) ?: return@mapNotNull null
      val decision = fields[3].trim()
      val isSimulated = fields[4] == "1"
      val timestamp = fields[5].toLongOrNull() ?: return@mapNotNull null
      if (id.isEmpty() || origin.isEmpty()) return@mapNotNull null
      PermissionHistoryEntry(
        id = id,
        origin = origin,
        type = type,
        decisionLabel = decision,
        isSimulated = isSimulated,
        timestampMs = timestamp,
      )
    }.take(MAX_HISTORY_ENTRIES)
  }
}

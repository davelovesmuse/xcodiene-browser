package com.xcodiene.browser.ui.settings

/**
 * Navigation routes inside the non-destructive Settings & Privacy overlay.
 * Kept inside the overlay so the underlying GeckoSession and webpage stay live.
 */
enum class SettingsRoute(val title: String, val subtitle: String) {
  HUB("Settings", "Privacy Dashboard & Preferences"),
  PROFILES("Device & Browser Profiles", "Browser presentation & UA modes"),
  FINGERPRINT("Fingerprint Privacy", "Exposure assessment & protections"),
  IP_PRIVACY("IP & Network Privacy", "Live VPN status & IP exposure test"),
  LOCATION("Location Privacy", "Per-site rules, history & test bench"),
  GENERAL("General & Data", "Search, language, theme & browsing data"),
}

/**
 * Searchable entry mapped to a [SettingsRoute] inside the Settings Hub.
 */
data class SettingsSearchEntry(
  val id: String,
  val title: String,
  val description: String,
  val route: SettingsRoute,
  val keywords: List<String>,
)

object SettingsSearchIndex {
  val entries: List<SettingsSearchEntry> = listOf(
    SettingsSearchEntry(
      id = "profiles",
      title = "Device & Browser Profiles",
      description = "Android Phone, Tablet, Desktop Browser, and custom presentation presets",
      route = SettingsRoute.PROFILES,
      keywords = listOf("profile", "device", "user agent", "ua", "desktop", "mobile", "tablet", "viewport", "preset"),
    ),
    SettingsSearchEntry(
      id = "fingerprint",
      title = "Fingerprint Privacy Centre",
      description = "Fingerprinting tracker blocking, storage isolation, assessment, reset",
      route = SettingsRoute.FINGERPRINT,
      keywords = listOf("fingerprint", "canvas", "webgl", "audio", "font", "tracking", "isolation", "session", "private"),
    ),
    SettingsSearchEntry(
      id = "ip_privacy",
      title = "IP Privacy & VPN Status",
      description = "Live Android VPN detection, system VPN settings, public IP test",
      route = SettingsRoute.IP_PRIVACY,
      keywords = listOf("ip", "vpn", "network", "dns", "proxy", "address", "exposure", "wifi", "cellular"),
    ),
    SettingsSearchEntry(
      id = "location",
      title = "Location Privacy",
      description = "Allow/Block/Ask, per-website rules, permission history, simulated test",
      route = SettingsRoute.LOCATION,
      keywords = listOf("location", "gps", "geolocation", "site", "permission", "history", "revoke", "simulated"),
    ),
    SettingsSearchEntry(
      id = "tracking_cookies",
      title = "Tracking Protection & Cookies",
      description = "Enhanced Tracking Protection (ETP), CookieBehavior, Safe Browsing",
      route = SettingsRoute.GENERAL,
      keywords = listOf("etp", "tracking", "cookie", "safe browsing", "malware", "phishing", "ad block", "content"),
    ),
    SettingsSearchEntry(
      id = "browsing_data",
      title = "Clear Browsing Data",
      description = "Session history, cache, cookies, and website data",
      route = SettingsRoute.GENERAL,
      keywords = listOf("clear", "delete", "cache", "history", "cookies", "storage", "data"),
    ),
    SettingsSearchEntry(
      id = "search_language_theme",
      title = "Search, Language & Appearance",
      description = "Default search engine, browser language, dark/light/system theme",
      route = SettingsRoute.GENERAL,
      keywords = listOf("google", "duckduckgo", "brave", "bing", "search", "language", "locale", "theme", "dark", "light"),
    ),
    SettingsSearchEntry(
      id = "camera_mic_notif",
      title = "Camera, Microphone & Notifications",
      description = "Global permission policies and Android OS permission status",
      route = SettingsRoute.GENERAL,
      keywords = listOf("camera", "microphone", "audio", "video", "notification", "android", "os"),
    ),
  )

  fun filter(query: String): List<SettingsSearchEntry> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return emptyList()
    return entries.filter { entry ->
      entry.title.lowercase().contains(needle) ||
        entry.description.lowercase().contains(needle) ||
        entry.keywords.any { it.contains(needle) }
    }
  }
}

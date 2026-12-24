package com.xcodiene.browser.settings

import com.xcodiene.browser.privacy.PermissionHistoryEntry
import com.xcodiene.browser.privacy.PrivacyConfig
import com.xcodiene.browser.privacy.SitePermissionRule
import kotlinx.coroutines.flow.StateFlow

/**
 * Supported default search providers for address bar queries.
 */
enum class SearchEngine(
  val id: String,
  val displayName: String,
  val homeUrl: String,
  val queryUrlPrefix: String,
) {
  GOOGLE("google", "Google", "https://www.google.com/", "https://www.google.com/search?q="),
  DUCKDUCKGO("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/", "https://duckduckgo.com/?q="),
  BRAVE("brave", "Brave Search", "https://search.brave.com/", "https://search.brave.com/search?q="),
  BING("bing", "Bing", "https://www.bing.com/", "https://www.bing.com/search?q=");

  companion object {
    fun fromId(raw: String?): SearchEngine =
      entries.firstOrNull { it.id == raw } ?: GOOGLE
  }
}

/**
 * Supported browser language preferences mapped to GeckoRuntimeSettings.setLocales.
 */
enum class BrowserLanguage(
  val id: String,
  val displayName: String,
  val localeTag: String?,
) {
  SYSTEM("system", "Follow System", null),
  EN_US("en-US", "English (US)", "en-US"),
  EN_GB("en-GB", "English (UK)", "en-GB"),
  ES("es", "Español", "es"),
  FR("fr", "Français", "fr"),
  DE("de", "Deutsch", "de"),
  PT_BR("pt-BR", "Português (BR)", "pt-BR"),
  SW("sw", "Kiswahili", "sw");

  companion object {
    fun fromId(raw: String?): BrowserLanguage =
      entries.firstOrNull { it.id == raw } ?: SYSTEM
  }
}

/**
 * App and web-content theme modes mapped to XcodieneTheme and GeckoRuntimeSettings.
 */
enum class AppThemeMode(val id: String, val displayName: String) {
  DARK("dark", "Dark"),
  LIGHT("light", "Light"),
  SYSTEM("system", "System");

  companion object {
    fun fromId(raw: String?): AppThemeMode =
      entries.firstOrNull { it.id == raw } ?: DARK
  }
}

/**
 * Policy enforced by GeckoSession.PermissionDelegate for website permission requests.
 */
enum class SitePermissionPolicy(val id: String, val displayName: String) {
  ASK("ask", "Ask"),
  BLOCK("block", "Block"),
  ALLOW("allow", "Allow");

  companion object {
    fun fromId(raw: String?): SitePermissionPolicy =
      entries.firstOrNull { it.id == raw } ?: ASK
  }
}

/**
 * Per-category website permission policies.
 */
data class SitePermissionsSettings(
  val camera: SitePermissionPolicy = SitePermissionPolicy.ASK,
  val microphone: SitePermissionPolicy = SitePermissionPolicy.ASK,
  val location: SitePermissionPolicy = SitePermissionPolicy.ASK,
  val notifications: SitePermissionPolicy = SitePermissionPolicy.BLOCK,
)

/**
 * Top-level validated browser preferences persisted via Jetpack DataStore.
 */
data class BrowserSettings(
  val privacyConfig: PrivacyConfig = PrivacyConfig(),
  val searchEngine: SearchEngine = SearchEngine.GOOGLE,
  val browserLanguage: BrowserLanguage = BrowserLanguage.SYSTEM,
  val searchSuggestionsEnabled: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.DARK,
  val sitePermissions: SitePermissionsSettings = SitePermissionsSettings(),
  val selectedProfileId: String = BrowserProfiles.ID_ANDROID_PHONE,
  val customProfiles: List<BrowserProfile> = emptyList(),
  val sitePermissionRules: List<SitePermissionRule> = emptyList(),
  val permissionHistory: List<PermissionHistoryEntry> = emptyList(),
) {
  val activeProfile: BrowserProfile
    get() = BrowserProfiles.resolveActive(selectedProfileId, customProfiles)

  val allProfiles: List<BrowserProfile>
    get() = BrowserProfiles.builtInProfiles + customProfiles
}

/**
 * Persistence boundary for browser settings.
 */
interface SettingsRepositoryContract {
  val settings: StateFlow<BrowserSettings>
  val isLoaded: StateFlow<Boolean>
}

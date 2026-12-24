package com.xcodiene.browser.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.PrivacyConfig
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.xcodieneSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "xcodiene_browser_settings",
)

/**
 * Pure validation/mapping helpers between DataStore [Preferences] and [BrowserSettings].
 */
object SettingsMapper {
  val KEY_TRACKING_PROTECTION = stringPreferencesKey("tracking_protection_level")
  val KEY_COOKIE_POLICY = stringPreferencesKey("cookie_policy")
  val KEY_SAFE_BROWSING = booleanPreferencesKey("safe_browsing_enabled")
  val KEY_SEARCH_ENGINE = stringPreferencesKey("default_search_engine")
  val KEY_LANGUAGE = stringPreferencesKey("browser_language")
  val KEY_SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions_enabled")
  val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
  val KEY_PERM_CAMERA = stringPreferencesKey("perm_camera")
  val KEY_PERM_MICROPHONE = stringPreferencesKey("perm_microphone")
  val KEY_PERM_LOCATION = stringPreferencesKey("perm_location")
  val KEY_PERM_NOTIFICATIONS = stringPreferencesKey("perm_notifications")

  fun fromPreferences(prefs: Preferences): BrowserSettings {
    val tracking = TrackingProtectionLevel.fromId(prefs[KEY_TRACKING_PROTECTION])
    val cookie = CookiePolicy.fromId(prefs[KEY_COOKIE_POLICY])
    val safeBrowsing = prefs[KEY_SAFE_BROWSING] ?: true
    val searchEngine = SearchEngine.fromId(prefs[KEY_SEARCH_ENGINE])
    val language = BrowserLanguage.fromId(prefs[KEY_LANGUAGE])
    val suggestions = prefs[KEY_SEARCH_SUGGESTIONS] ?: false
    val themeMode = AppThemeMode.fromId(prefs[KEY_THEME_MODE])

    val permissions = SitePermissionsSettings(
      camera = SitePermissionPolicy.fromId(prefs[KEY_PERM_CAMERA]),
      microphone = SitePermissionPolicy.fromId(prefs[KEY_PERM_MICROPHONE]),
      location = SitePermissionPolicy.fromId(prefs[KEY_PERM_LOCATION]),
      notifications = prefs[KEY_PERM_NOTIFICATIONS]
        ?.let(SitePermissionPolicy::fromId)
        ?: SitePermissionPolicy.BLOCK,
    )

    return BrowserSettings(
      privacyConfig = PrivacyConfig(
        trackingProtectionLevel = tracking,
        cookiePolicy = cookie,
        safeBrowsingEnabled = safeBrowsing,
      ),
      searchEngine = searchEngine,
      browserLanguage = language,
      searchSuggestionsEnabled = suggestions,
      themeMode = themeMode,
      sitePermissions = permissions,
    )
  }
}

/**
 * Jetpack DataStore-backed implementation of [SettingsRepositoryContract].
 * Restores saved preferences on process launch and writes updates atomically.
 */
class DataStoreSettingsRepository(
  context: Context,
  scope: CoroutineScope,
) : SettingsRepositoryContract {

  private val dataStore: DataStore<Preferences> = context.applicationContext.xcodieneSettingsDataStore

  private val _settings = MutableStateFlow(BrowserSettings())
  override val settings: StateFlow<BrowserSettings> = _settings.asStateFlow()

  private val _isLoaded = MutableStateFlow(false)
  override val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

  init {
    scope.launch {
      dataStore.data
        .catch { exception ->
          if (exception is IOException) {
            emit(emptyPreferences())
          } else {
            throw exception
          }
        }
        .map(SettingsMapper::fromPreferences)
        .collect { loaded ->
          _settings.value = loaded
          _isLoaded.value = true
        }
    }
  }

  suspend fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
    dataStore.edit { it[SettingsMapper.KEY_TRACKING_PROTECTION] = level.id }
  }

  suspend fun setCookiePolicy(policy: CookiePolicy) {
    dataStore.edit { it[SettingsMapper.KEY_COOKIE_POLICY] = policy.id }
  }

  suspend fun setSafeBrowsingEnabled(enabled: Boolean) {
    dataStore.edit { it[SettingsMapper.KEY_SAFE_BROWSING] = enabled }
  }

  suspend fun setSearchEngine(engine: SearchEngine) {
    dataStore.edit { it[SettingsMapper.KEY_SEARCH_ENGINE] = engine.id }
  }

  suspend fun setBrowserLanguage(language: BrowserLanguage) {
    dataStore.edit { it[SettingsMapper.KEY_LANGUAGE] = language.id }
  }

  suspend fun setSearchSuggestionsEnabled(enabled: Boolean) {
    dataStore.edit { it[SettingsMapper.KEY_SEARCH_SUGGESTIONS] = enabled }
  }

  suspend fun setThemeMode(mode: AppThemeMode) {
    dataStore.edit { it[SettingsMapper.KEY_THEME_MODE] = mode.id }
  }

  suspend fun setCameraPermission(policy: SitePermissionPolicy) {
    dataStore.edit { it[SettingsMapper.KEY_PERM_CAMERA] = policy.id }
  }

  suspend fun setMicrophonePermission(policy: SitePermissionPolicy) {
    dataStore.edit { it[SettingsMapper.KEY_PERM_MICROPHONE] = policy.id }
  }

  suspend fun setLocationPermission(policy: SitePermissionPolicy) {
    dataStore.edit { it[SettingsMapper.KEY_PERM_LOCATION] = policy.id }
  }

  suspend fun setNotificationPermission(policy: SitePermissionPolicy) {
    dataStore.edit { it[SettingsMapper.KEY_PERM_NOTIFICATIONS] = policy.id }
  }
}

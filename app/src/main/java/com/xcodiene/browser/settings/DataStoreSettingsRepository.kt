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
import com.xcodiene.browser.privacy.PermissionHistoryEntry
import com.xcodiene.browser.privacy.PrivacyConfig
import com.xcodiene.browser.privacy.SitePermissionRule
import com.xcodiene.browser.privacy.SitePermissionType
import com.xcodiene.browser.privacy.SitePermissionsCodec
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import java.io.IOException
import java.util.UUID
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
  val KEY_BLOCK_FINGERPRINTING = booleanPreferencesKey("block_fingerprinting_trackers")
  val KEY_STORAGE_ISOLATION = booleanPreferencesKey("storage_isolation_enabled")
  val KEY_SEARCH_ENGINE = stringPreferencesKey("default_search_engine")
  val KEY_LANGUAGE = stringPreferencesKey("browser_language")
  val KEY_SEARCH_SUGGESTIONS = booleanPreferencesKey("search_suggestions_enabled")
  val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
  val KEY_PERM_CAMERA = stringPreferencesKey("perm_camera")
  val KEY_PERM_MICROPHONE = stringPreferencesKey("perm_microphone")
  val KEY_PERM_LOCATION = stringPreferencesKey("perm_location")
  val KEY_PERM_NOTIFICATIONS = stringPreferencesKey("perm_notifications")
  val KEY_SELECTED_PROFILE = stringPreferencesKey("selected_browser_profile_id")
  val KEY_CUSTOM_PROFILES = stringPreferencesKey("custom_browser_profiles")
  val KEY_SITE_PERM_RULES = stringPreferencesKey("site_permission_rules")
  val KEY_PERM_HISTORY = stringPreferencesKey("permission_history_log")

  fun fromPreferences(prefs: Preferences): BrowserSettings {
    val tracking = TrackingProtectionLevel.fromId(prefs[KEY_TRACKING_PROTECTION])
    val cookie = CookiePolicy.fromId(prefs[KEY_COOKIE_POLICY])
    val safeBrowsing = prefs[KEY_SAFE_BROWSING] ?: true
    val blockFingerprinting = prefs[KEY_BLOCK_FINGERPRINTING] ?: true
    val storageIsolation = prefs[KEY_STORAGE_ISOLATION] ?: true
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

    val customProfiles = BrowserProfiles.decodeCustomProfiles(prefs[KEY_CUSTOM_PROFILES])
    val rawSelectedProfile = prefs[KEY_SELECTED_PROFILE] ?: BrowserProfiles.ID_ANDROID_PHONE
    val validatedSelectedProfile = BrowserProfiles.resolveActive(rawSelectedProfile, customProfiles).id

    val rules = SitePermissionsCodec.decodeRules(prefs[KEY_SITE_PERM_RULES])
    val history = SitePermissionsCodec.decodeHistory(prefs[KEY_PERM_HISTORY])

    return BrowserSettings(
      privacyConfig = PrivacyConfig(
        trackingProtectionLevel = tracking,
        cookiePolicy = cookie,
        safeBrowsingEnabled = safeBrowsing,
        blockFingerprintingTrackers = blockFingerprinting,
        storageIsolationEnabled = storageIsolation,
      ),
      searchEngine = searchEngine,
      browserLanguage = language,
      searchSuggestionsEnabled = suggestions,
      themeMode = themeMode,
      sitePermissions = permissions,
      selectedProfileId = validatedSelectedProfile,
      customProfiles = customProfiles,
      sitePermissionRules = rules,
      permissionHistory = history,
    )
  }
}

/**
 * Jetpack DataStore-backed implementation of [SettingsRepositoryContract].
 * Restores saved preferences, browser profiles, per-site rules, and bounded
 * permission history across restarts.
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

  suspend fun setBlockFingerprintingTrackers(enabled: Boolean) {
    dataStore.edit { it[SettingsMapper.KEY_BLOCK_FINGERPRINTING] = enabled }
  }

  suspend fun setStorageIsolationEnabled(enabled: Boolean) {
    dataStore.edit { it[SettingsMapper.KEY_STORAGE_ISOLATION] = enabled }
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

  // --- Browser Profile CRUD ---

  suspend fun selectProfile(profileId: String) {
    dataStore.edit { prefs ->
      val customs = BrowserProfiles.decodeCustomProfiles(prefs[SettingsMapper.KEY_CUSTOM_PROFILES])
      val resolved = BrowserProfiles.resolveActive(profileId, customs)
      prefs[SettingsMapper.KEY_SELECTED_PROFILE] = resolved.id
    }
  }

  suspend fun saveCustomProfile(profile: BrowserProfile, selectAfterSave: Boolean = true) {
    val cleanProfile = profile.copy(
      isBuiltIn = false,
      name = profile.name.trim().take(BrowserProfiles.MAX_PROFILE_NAME_LENGTH),
      viewportHint = BrowserProfiles.sanitizeViewportHint(profile.viewportHint, profile.viewportMode),
      userAgentOverride = profile.userAgentOverride?.trim()?.ifEmpty { null },
      compatibilityNote = BrowserProfiles.sanitizeNote(profile.compatibilityNote),
    )
    dataStore.edit { prefs ->
      val current = BrowserProfiles.decodeCustomProfiles(prefs[SettingsMapper.KEY_CUSTOM_PROFILES])
        .toMutableList()
      val existingIndex = current.indexOfFirst { it.id == cleanProfile.id }
      if (existingIndex >= 0) {
        current[existingIndex] = cleanProfile
      } else {
        if (current.size >= BrowserProfiles.MAX_CUSTOM_PROFILES) {
          current.removeAt(0)
        }
        current.add(cleanProfile)
      }
      prefs[SettingsMapper.KEY_CUSTOM_PROFILES] = BrowserProfiles.encodeCustomProfiles(current)
      if (selectAfterSave) {
        prefs[SettingsMapper.KEY_SELECTED_PROFILE] = cleanProfile.id
      }
    }
  }

  suspend fun renameCustomProfile(profileId: String, newName: String) {
    val cleanName = newName.trim().take(BrowserProfiles.MAX_PROFILE_NAME_LENGTH)
    if (BrowserProfiles.validateName(cleanName) != null) return
    dataStore.edit { prefs ->
      val updated = BrowserProfiles.decodeCustomProfiles(prefs[SettingsMapper.KEY_CUSTOM_PROFILES])
        .map { if (it.id == profileId) it.copy(name = cleanName) else it }
      prefs[SettingsMapper.KEY_CUSTOM_PROFILES] = BrowserProfiles.encodeCustomProfiles(updated)
    }
  }

  suspend fun deleteCustomProfile(profileId: String) {
    dataStore.edit { prefs ->
      val updated = BrowserProfiles.decodeCustomProfiles(prefs[SettingsMapper.KEY_CUSTOM_PROFILES])
        .filterNot { it.id == profileId }
      prefs[SettingsMapper.KEY_CUSTOM_PROFILES] = BrowserProfiles.encodeCustomProfiles(updated)
      if (prefs[SettingsMapper.KEY_SELECTED_PROFILE] == profileId) {
        prefs[SettingsMapper.KEY_SELECTED_PROFILE] = BrowserProfiles.ID_ANDROID_PHONE
      }
    }
  }

  suspend fun restoreDefaultProfiles() {
    dataStore.edit { prefs ->
      prefs.remove(SettingsMapper.KEY_CUSTOM_PROFILES)
      prefs[SettingsMapper.KEY_SELECTED_PROFILE] = BrowserProfiles.ID_ANDROID_PHONE
    }
  }

  // --- Per-Site Permission Rules & History ---

  suspend fun upsertSitePermissionRule(
    rawOrigin: String,
    type: SitePermissionType,
    policy: SitePermissionPolicy,
  ) {
    val origin = SitePermissionsCodec.normalizeOrigin(rawOrigin)
    if (origin.isEmpty()) return
    dataStore.edit { prefs ->
      val current = SitePermissionsCodec.decodeRules(prefs[SettingsMapper.KEY_SITE_PERM_RULES])
        .filterNot { it.type == type && SitePermissionsCodec.normalizeOrigin(it.origin) == origin }
        .toMutableList()
      current.add(0, SitePermissionRule(origin = origin, type = type, policy = policy))
      prefs[SettingsMapper.KEY_SITE_PERM_RULES] = SitePermissionsCodec.encodeRules(current)
    }
  }

  suspend fun revokeSitePermissionRule(rawOrigin: String, type: SitePermissionType) {
    val origin = SitePermissionsCodec.normalizeOrigin(rawOrigin)
    dataStore.edit { prefs ->
      val updated = SitePermissionsCodec.decodeRules(prefs[SettingsMapper.KEY_SITE_PERM_RULES])
        .filterNot { it.type == type && SitePermissionsCodec.normalizeOrigin(it.origin) == origin }
      prefs[SettingsMapper.KEY_SITE_PERM_RULES] = SitePermissionsCodec.encodeRules(updated)
    }
  }

  suspend fun revokeAllSitePermissionRules(type: SitePermissionType? = null) {
    dataStore.edit { prefs ->
      val updated = if (type == null) {
        emptyList()
      } else {
        SitePermissionsCodec.decodeRules(prefs[SettingsMapper.KEY_SITE_PERM_RULES])
          .filterNot { it.type == type }
      }
      prefs[SettingsMapper.KEY_SITE_PERM_RULES] = SitePermissionsCodec.encodeRules(updated)
    }
  }

  suspend fun recordPermissionHistory(
    origin: String,
    type: SitePermissionType,
    decisionLabel: String,
    isSimulated: Boolean = false,
  ) {
    val cleanOrigin = SitePermissionsCodec.normalizeOrigin(origin).ifEmpty { origin.trim() }
    if (cleanOrigin.isEmpty()) return
    val entry = PermissionHistoryEntry(
      id = UUID.randomUUID().toString(),
      origin = cleanOrigin,
      type = type,
      decisionLabel = decisionLabel,
      isSimulated = isSimulated,
      timestampMs = System.currentTimeMillis(),
    )
    dataStore.edit { prefs ->
      val current = SitePermissionsCodec.decodeHistory(prefs[SettingsMapper.KEY_PERM_HISTORY])
        .toMutableList()
      current.add(0, entry)
      prefs[SettingsMapper.KEY_PERM_HISTORY] = SitePermissionsCodec.encodeHistory(current)
    }
  }

  suspend fun clearPermissionHistory() {
    dataStore.edit { it.remove(SettingsMapper.KEY_PERM_HISTORY) }
  }

  // --- Full Privacy Configuration Reset ---

  suspend fun resetPrivacyToDefaults() {
    val defaults = PrivacyConfig()
    val defaultPerms = SitePermissionsSettings()
    dataStore.edit { prefs ->
      prefs[SettingsMapper.KEY_TRACKING_PROTECTION] = defaults.trackingProtectionLevel.id
      prefs[SettingsMapper.KEY_COOKIE_POLICY] = defaults.cookiePolicy.id
      prefs[SettingsMapper.KEY_SAFE_BROWSING] = defaults.safeBrowsingEnabled
      prefs[SettingsMapper.KEY_BLOCK_FINGERPRINTING] = defaults.blockFingerprintingTrackers
      prefs[SettingsMapper.KEY_STORAGE_ISOLATION] = defaults.storageIsolationEnabled
      prefs[SettingsMapper.KEY_PERM_CAMERA] = defaultPerms.camera.id
      prefs[SettingsMapper.KEY_PERM_MICROPHONE] = defaultPerms.microphone.id
      prefs[SettingsMapper.KEY_PERM_LOCATION] = defaultPerms.location.id
      prefs[SettingsMapper.KEY_PERM_NOTIFICATIONS] = defaultPerms.notifications.id
      prefs.remove(SettingsMapper.KEY_SITE_PERM_RULES)
    }
  }
}

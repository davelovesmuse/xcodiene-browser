package com.xcodiene.browser.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xcodiene.browser.common.AppContainer
import com.xcodiene.browser.common.AppResult
import com.xcodiene.browser.engine.GeckoBrowserEngine
import com.xcodiene.browser.engine.PendingPermissionPrompt
import com.xcodiene.browser.engine.ResolvedInput
import com.xcodiene.browser.engine.SessionPrivacyInfo
import com.xcodiene.browser.engine.UrlInputResolver
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.NetworkPrivacySnapshot
import com.xcodiene.browser.privacy.SitePermissionType
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.privacy.VpnStatusMonitor
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserLanguage
import com.xcodiene.browser.settings.BrowserProfile
import com.xcodiene.browser.settings.DataStoreSettingsRepository
import com.xcodiene.browser.settings.SearchEngine
import com.xcodiene.browser.settings.SitePermissionPolicy
import com.xcodiene.browser.ui.settings.SettingsRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * ViewModel owning the single [GeckoBrowserEngine] session, real [VpnStatusMonitor],
 * and DataStore-backed Stage 2.5 browser settings and profiles.
 */
class BrowserViewModel(
  container: AppContainer,
) : ViewModel() {

  private val settingsRepository: DataStoreSettingsRepository = container.settingsRepository
  private val vpnStatusMonitor: VpnStatusMonitor = container.vpnStatusMonitor
  val engine: GeckoBrowserEngine = GeckoBrowserEngine(container.geckoRuntimeProvider)

  private val addressInput = MutableStateFlow("")
  private val isAddressFocused = MutableStateFlow(false)
  private val inputError = MutableStateFlow<String?>(null)
  private val isSettingsOpen = MutableStateFlow(false)
  private val settingsRoute = MutableStateFlow(SettingsRoute.HUB)
  private val settingsSearchQuery = MutableStateFlow("")
  private val settingsStatusMessage = MutableStateFlow<String?>(null)

  private val _uiState = MutableStateFlow(BrowserUiState())
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  private data class OverlayState(
    val isSettingsOpen: Boolean,
    val route: SettingsRoute,
    val searchQuery: String,
    val statusMessage: String?,
    val pendingPermission: PendingPermissionPrompt?,
  )

  private data class EditorState(
    val addressInput: String,
    val isFocused: Boolean,
    val inputError: String?,
  )

  private data class EnvironmentState(
    val networkPrivacy: NetworkPrivacySnapshot,
    val sessionInfo: SessionPrivacyInfo,
  )

  init {
    vpnStatusMonitor.start()

    engine.onPermissionDecision = { event ->
      viewModelScope.launch {
        settingsRepository.recordPermissionHistory(
          origin = event.origin,
          type = event.type,
          decisionLabel = event.decisionLabel,
          isSimulated = event.isSimulated,
        )
      }
    }

    viewModelScope.launch {
      settingsRepository.settings.collect { latestSettings ->
        engine.applySettings(latestSettings)
      }
    }

    val overlayFlow = combine(
      isSettingsOpen,
      settingsRoute,
      settingsSearchQuery,
      settingsStatusMessage,
      engine.pendingPermission,
    ) { open, route, query, message, prompt ->
      OverlayState(open, route, query, message, prompt)
    }

    val editorFlow = combine(
      addressInput,
      isAddressFocused,
      inputError,
    ) { input, focused, error ->
      EditorState(input, focused, error)
    }

    val envFlow = combine(
      vpnStatusMonitor.snapshot,
      engine.sessionInfo,
    ) { network, session ->
      EnvironmentState(network, session)
    }

    viewModelScope.launch {
      combine(
        combine(engine.engineState, engine.pageState, ::Pair),
        settingsRepository.settings,
        envFlow,
        editorFlow,
        overlayFlow,
      ) { (engineState, pageState), settings, env, editor, overlay ->
        BrowserUiState(
          engineState = engineState,
          pageState = pageState,
          settings = settings,
          networkPrivacy = env.networkPrivacy,
          sessionInfo = env.sessionInfo,
          addressInput = if (editor.isFocused) {
            editor.addressInput
          } else {
            pageState.url.ifEmpty { editor.addressInput }
          },
          isAddressFocused = editor.isFocused,
          inputError = editor.inputError,
          isSettingsOpen = overlay.isSettingsOpen,
          settingsRoute = overlay.route,
          settingsSearchQuery = overlay.searchQuery,
          pendingPermission = overlay.pendingPermission,
          settingsStatusMessage = overlay.statusMessage,
        )
      }.collect { combined ->
        _uiState.value = combined
      }
    }

    initializeEngine()
  }

  fun initializeEngine() {
    viewModelScope.launch {
      engine.applySettings(settingsRepository.settings.value)
      engine.initialize()
    }
  }

  // --- Settings Overlay Navigation ---

  fun openSettings(route: SettingsRoute = SettingsRoute.HUB) {
    if (route == SettingsRoute.IP_PRIVACY) {
      vpnStatusMonitor.refresh()
    }
    settingsRoute.value = route
    isSettingsOpen.value = true
  }

  fun navigateSettingsTo(route: SettingsRoute) {
    if (route == SettingsRoute.IP_PRIVACY) {
      vpnStatusMonitor.refresh()
    }
    settingsRoute.value = route
  }

  fun navigateSettingsBack() {
    if (settingsRoute.value != SettingsRoute.HUB) {
      settingsRoute.value = SettingsRoute.HUB
    } else {
      isSettingsOpen.value = false
      settingsSearchQuery.value = ""
    }
  }

  fun closeSettings() {
    isSettingsOpen.value = false
    settingsRoute.value = SettingsRoute.HUB
    settingsSearchQuery.value = ""
  }

  fun onSettingsSearchChanged(query: String) {
    settingsSearchQuery.value = query
  }

  fun consumeSettingsStatusMessage() {
    settingsStatusMessage.value = null
  }

  fun refreshVpnStatus() {
    vpnStatusMonitor.refresh()
    settingsStatusMessage.value = "Network status refreshed."
  }

  // --- Browser Navigation ---

  fun onAddressChanged(value: String) {
    addressInput.value = value
    if (inputError.value != null) {
      inputError.value = null
    }
  }

  fun onAddressFocusChanged(focused: Boolean) {
    if (focused && !isAddressFocused.value) {
      val currentUrl = engine.pageState.value.url
      if (currentUrl.isNotBlank()) {
        addressInput.value = currentUrl
      }
    }
    isAddressFocused.value = focused
    if (!focused) {
      inputError.value = null
    }
  }

  fun onClearAddress() {
    addressInput.value = ""
    inputError.value = null
  }

  fun onSubmitAddress(): Boolean {
    val activeSearchEngine = settingsRepository.settings.value.searchEngine
    return when (val resolved = UrlInputResolver.resolve(addressInput.value, activeSearchEngine)) {
      ResolvedInput.Empty -> false
      is ResolvedInput.Url -> loadExternalUrl(resolved.url)
      is ResolvedInput.Search -> loadExternalUrl(resolved.searchUrl)
      is ResolvedInput.Invalid -> {
        inputError.value = resolved.reason
        false
      }
    }
  }

  fun loadExternalUrl(url: String): Boolean {
    inputError.value = null
    addressInput.value = url
    isAddressFocused.value = false
    closeSettings()
    engine.loadUrl(url)
    return true
  }

  fun onOpenHome() {
    loadExternalUrl(settingsRepository.settings.value.searchEngine.homeUrl)
  }

  fun onOpenIpExposureTest() {
    loadExternalUrl("https://api.ipify.org/")
  }

  fun onGoBack() {
    engine.goBack()
  }

  fun onGoForward() {
    engine.goForward()
  }

  fun onReloadOrStop() {
    if (engine.pageState.value.isLoading) engine.stop() else engine.reload()
  }

  fun onRetryError() {
    val failedUri = engine.pageState.value.error?.uri
    if (!failedUri.isNullOrBlank()) engine.loadUrl(failedUri) else engine.reload()
  }

  fun onDismissInputError() {
    inputError.value = null
  }

  fun respondToPermission(granted: Boolean) {
    engine.respondToPendingPermission(granted)
  }

  // --- Device & Browser Profiles ---

  fun selectProfile(profile: BrowserProfile) {
    viewModelScope.launch {
      settingsRepository.selectProfile(profile.id)
      settingsStatusMessage.value = "Active profile set to ${profile.name}."
    }
  }

  fun saveCustomProfile(profile: BrowserProfile) {
    viewModelScope.launch {
      settingsRepository.saveCustomProfile(profile, selectAfterSave = true)
      settingsStatusMessage.value = "Saved profile \"${profile.name.trim()}\"."
    }
  }

  fun renameCustomProfile(profileId: String, newName: String) {
    viewModelScope.launch {
      settingsRepository.renameCustomProfile(profileId, newName)
      settingsStatusMessage.value = "Renamed profile to \"${newName.trim()}\"."
    }
  }

  fun deleteCustomProfile(profile: BrowserProfile) {
    viewModelScope.launch {
      settingsRepository.deleteCustomProfile(profile.id)
      settingsStatusMessage.value = "Deleted profile \"${profile.name}\"."
    }
  }

  fun restoreDefaultProfiles() {
    viewModelScope.launch {
      settingsRepository.restoreDefaultProfiles()
      settingsStatusMessage.value = "Restored default browser profiles."
    }
  }

  // --- Privacy & Fingerprint Settings ---

  fun setTrackingProtectionLevel(level: TrackingProtectionLevel) {
    viewModelScope.launch {
      settingsRepository.setTrackingProtectionLevel(level)
      settingsStatusMessage.value = "Tracking protection set to ${level.label}."
    }
  }

  fun setCookiePolicy(policy: CookiePolicy) {
    viewModelScope.launch {
      settingsRepository.setCookiePolicy(policy)
      settingsStatusMessage.value = "Cookie policy set to ${policy.label}."
    }
  }

  fun setSafeBrowsingEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setSafeBrowsingEnabled(enabled)
      settingsStatusMessage.value = if (enabled) "Safe Browsing enabled." else "Safe Browsing disabled."
    }
  }

  fun setBlockFingerprintingTrackers(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setBlockFingerprintingTrackers(enabled)
      settingsStatusMessage.value =
        if (enabled) "Fingerprinting tracker blocking enabled." else "Fingerprinting tracker blocking disabled."
    }
  }

  fun setStorageIsolationEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setStorageIsolationEnabled(enabled)
      settingsStatusMessage.value =
        if (enabled) "First-party storage isolation enabled." else "First-party storage isolation disabled."
    }
  }

  fun resetPrivacyConfiguration(alsoClearSiteData: Boolean) {
    viewModelScope.launch {
      settingsRepository.resetPrivacyToDefaults()
      if (alsoClearSiteData) {
        engine.clearSessionHistory()
        engine.clearCache()
        engine.clearCookiesAndSiteData()
        settingsStatusMessage.value = "Privacy configuration reset and browsing data cleared."
      } else {
        settingsStatusMessage.value = "Privacy configuration reset to defaults."
      }
    }
  }

  fun startNewPrivacySession() {
    viewModelScope.launch {
      when (val result = engine.startNewPrivacySession(privateMode = true)) {
        is AppResult.Success -> {
          addressInput.value = ""
          settingsStatusMessage.value =
            "Started new isolated private session (${result.data.sessionIdShort})."
        }
        is AppResult.Error -> {
          settingsStatusMessage.value = result.message
        }
      }
    }
  }

  // --- Search, Language, Theme & Global Permissions ---

  fun setSearchEngine(searchEngine: SearchEngine) {
    viewModelScope.launch {
      settingsRepository.setSearchEngine(searchEngine)
      settingsStatusMessage.value = "Default search engine set to ${searchEngine.displayName}."
    }
  }

  fun setBrowserLanguage(language: BrowserLanguage) {
    viewModelScope.launch {
      settingsRepository.setBrowserLanguage(language)
      settingsStatusMessage.value = "Browser language set to ${language.displayName}."
    }
  }

  fun setSearchSuggestionsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsRepository.setSearchSuggestionsEnabled(enabled)
      settingsStatusMessage.value = if (enabled) {
        "Search suggestions preference saved (live endpoint not yet connected)."
      } else {
        "Search suggestions turned off."
      }
    }
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch {
      settingsRepository.setThemeMode(mode)
      settingsStatusMessage.value = "Appearance set to ${mode.displayName}."
    }
  }

  fun setCameraPermission(policy: SitePermissionPolicy) {
    viewModelScope.launch {
      settingsRepository.setCameraPermission(policy)
      settingsStatusMessage.value = "Camera site policy set to ${policy.displayName}."
    }
  }

  fun setMicrophonePermission(policy: SitePermissionPolicy) {
    viewModelScope.launch {
      settingsRepository.setMicrophonePermission(policy)
      settingsStatusMessage.value = "Microphone site policy set to ${policy.displayName}."
    }
  }

  fun setLocationPermission(policy: SitePermissionPolicy) {
    viewModelScope.launch {
      settingsRepository.setLocationPermission(policy)
      settingsStatusMessage.value = "Location site policy set to ${policy.displayName}."
    }
  }

  fun setNotificationPermission(policy: SitePermissionPolicy) {
    viewModelScope.launch {
      settingsRepository.setNotificationPermission(policy)
      settingsStatusMessage.value = "Notification site policy set to ${policy.displayName}."
    }
  }

  // --- Per-Site Permission Rules & History ---

  fun upsertSitePermissionRule(
    origin: String,
    type: SitePermissionType,
    policy: SitePermissionPolicy,
  ) {
    viewModelScope.launch {
      settingsRepository.upsertSitePermissionRule(origin, type, policy)
      settingsStatusMessage.value = "Rule saved: $origin → ${policy.displayName}."
    }
  }

  fun revokeSitePermissionRule(origin: String, type: SitePermissionType) {
    viewModelScope.launch {
      settingsRepository.revokeSitePermissionRule(origin, type)
      settingsStatusMessage.value = "Revoked ${type.displayName.lowercase()} rule for $origin."
    }
  }

  fun revokeAllLocationRules() {
    viewModelScope.launch {
      settingsRepository.revokeAllSitePermissionRules(SitePermissionType.LOCATION)
      settingsStatusMessage.value = "Revoked all per-site location rules."
    }
  }

  fun clearPermissionHistory() {
    viewModelScope.launch {
      settingsRepository.clearPermissionHistory()
      settingsStatusMessage.value = "Permission history cleared."
    }
  }

  fun runSimulatedLocationTest(origin: String) {
    engine.runSimulatedLocationTest(origin)
    settingsStatusMessage.value = "Simulated location check executed for $origin."
  }

  // --- Browsing Data Actions ---

  fun clearSessionHistory() {
    when (val result = engine.clearSessionHistory()) {
      is AppResult.Success -> settingsStatusMessage.value = "Active session navigation history cleared."
      is AppResult.Error -> settingsStatusMessage.value = result.message
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      when (val result = engine.clearCache()) {
        is AppResult.Success -> settingsStatusMessage.value = "Browser cache cleared."
        is AppResult.Error -> settingsStatusMessage.value = result.message
      }
    }
  }

  fun clearCookiesAndSiteData() {
    viewModelScope.launch {
      when (val result = engine.clearCookiesAndSiteData()) {
        is AppResult.Success -> settingsStatusMessage.value = "Cookies and website data cleared."
        is AppResult.Error -> settingsStatusMessage.value = result.message
      }
    }
  }

  override fun onCleared() {
    engine.onPermissionDecision = null
    vpnStatusMonitor.stop()
    engine.releaseSession()
    super.onCleared()
  }

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(BrowserViewModel::class.java)) {
        "Unknown ViewModel class: ${modelClass.name}"
      }
      return BrowserViewModel(container) as T
    }
  }
}

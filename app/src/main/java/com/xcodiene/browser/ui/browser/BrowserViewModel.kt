package com.xcodiene.browser.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xcodiene.browser.common.AppContainer
import com.xcodiene.browser.common.AppResult
import com.xcodiene.browser.engine.GeckoBrowserEngine
import com.xcodiene.browser.engine.ResolvedInput
import com.xcodiene.browser.engine.UrlInputResolver
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserLanguage
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.DataStoreSettingsRepository
import com.xcodiene.browser.settings.SearchEngine
import com.xcodiene.browser.settings.SitePermissionPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * ViewModel owning the single [GeckoBrowserEngine] session and coordinating
 * DataStore-backed [BrowserSettings] without interrupting the active webpage.
 */
class BrowserViewModel(
  container: AppContainer,
) : ViewModel() {

  private val settingsRepository: DataStoreSettingsRepository = container.settingsRepository
  val engine: GeckoBrowserEngine = GeckoBrowserEngine(container.geckoRuntimeProvider)

  private val addressInput = MutableStateFlow("")
  private val isAddressFocused = MutableStateFlow(false)
  private val inputError = MutableStateFlow<String?>(null)
  private val isSettingsOpen = MutableStateFlow(false)
  private val settingsStatusMessage = MutableStateFlow<String?>(null)

  private val _uiState = MutableStateFlow(BrowserUiState())
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  private data class OverlayState(
    val isSettingsOpen: Boolean,
    val statusMessage: String?,
    val pendingPermission: com.xcodiene.browser.engine.PendingPermissionPrompt?,
  )

  private data class EditorState(
    val addressInput: String,
    val isFocused: Boolean,
    val inputError: String?,
  )

  init {
    viewModelScope.launch {
      settingsRepository.settings.collect { latestSettings ->
        engine.applySettings(latestSettings)
      }
    }

    val overlayFlow = combine(
      isSettingsOpen,
      settingsStatusMessage,
      engine.pendingPermission,
    ) { open, message, prompt ->
      OverlayState(open, message, prompt)
    }

    val editorFlow = combine(
      addressInput,
      isAddressFocused,
      inputError,
    ) { input, focused, error ->
      EditorState(input, focused, error)
    }

    viewModelScope.launch {
      combine(
        engine.engineState,
        engine.pageState,
        settingsRepository.settings,
        editorFlow,
        overlayFlow,
      ) { engineState, pageState, settings, editor, overlay ->
        BrowserUiState(
          engineState = engineState,
          pageState = pageState,
          settings = settings,
          addressInput = if (editor.isFocused) {
            editor.addressInput
          } else {
            pageState.url.ifEmpty { editor.addressInput }
          },
          isAddressFocused = editor.isFocused,
          inputError = editor.inputError,
          isSettingsOpen = overlay.isSettingsOpen,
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

  fun openSettings() {
    isSettingsOpen.value = true
  }

  fun closeSettings() {
    isSettingsOpen.value = false
  }

  fun consumeSettingsStatusMessage() {
    settingsStatusMessage.value = null
  }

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

      is ResolvedInput.Url -> {
        inputError.value = null
        addressInput.value = resolved.url
        isAddressFocused.value = false
        engine.loadUrl(resolved.url)
        true
      }

      is ResolvedInput.Search -> {
        inputError.value = null
        addressInput.value = resolved.searchUrl
        isAddressFocused.value = false
        engine.loadUrl(resolved.searchUrl)
        true
      }

      is ResolvedInput.Invalid -> {
        inputError.value = resolved.reason
        false
      }
    }
  }

  fun onOpenHome() {
    val homeUrl = settingsRepository.settings.value.searchEngine.homeUrl
    inputError.value = null
    isAddressFocused.value = false
    addressInput.value = homeUrl
    engine.loadUrl(homeUrl)
  }

  fun onGoBack() {
    engine.goBack()
  }

  fun onGoForward() {
    engine.goForward()
  }

  fun onReloadOrStop() {
    if (engine.pageState.value.isLoading) {
      engine.stop()
    } else {
      engine.reload()
    }
  }

  fun onRetryError() {
    val failedUri = engine.pageState.value.error?.uri
    if (!failedUri.isNullOrBlank()) {
      engine.loadUrl(failedUri)
    } else {
      engine.reload()
    }
  }

  fun onDismissInputError() {
    inputError.value = null
  }

  fun respondToPermission(granted: Boolean) {
    engine.respondToPendingPermission(granted)
  }

  // --- Persisted Settings Actions ---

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
      settingsStatusMessage.value =
        if (enabled) "Safe Browsing enabled." else "Safe Browsing disabled."
    }
  }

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
      settingsStatusMessage.value =
        if (enabled) {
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

  // --- Browsing Data Actions ---

  fun clearSessionHistory() {
    when (val result = engine.clearSessionHistory()) {
      is AppResult.Success -> {
        settingsStatusMessage.value = "Active session navigation history cleared."
      }
      is AppResult.Error -> {
        settingsStatusMessage.value = result.message
      }
    }
  }

  fun clearCache() {
    viewModelScope.launch {
      when (val result = engine.clearCache()) {
        is AppResult.Success -> {
          settingsStatusMessage.value = "Browser cache cleared."
        }
        is AppResult.Error -> {
          settingsStatusMessage.value = result.message
        }
      }
    }
  }

  fun clearCookiesAndSiteData() {
    viewModelScope.launch {
      when (val result = engine.clearCookiesAndSiteData()) {
        is AppResult.Success -> {
          settingsStatusMessage.value = "Cookies and website data cleared."
        }
        is AppResult.Error -> {
          settingsStatusMessage.value = result.message
        }
      }
    }
  }

  override fun onCleared() {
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

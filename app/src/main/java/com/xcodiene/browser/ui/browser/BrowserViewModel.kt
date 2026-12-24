package com.xcodiene.browser.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.xcodiene.browser.common.AppContainer
import com.xcodiene.browser.engine.GeckoBrowserEngine
import com.xcodiene.browser.engine.ResolvedInput
import com.xcodiene.browser.engine.UrlInputResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * ViewModel owning the single [GeckoBrowserEngine] session across configuration changes.
 *
 * Keeps the singleton [org.mozilla.geckoview.GeckoRuntime] alive in [AppContainer] while
 * releasing delegates and closing the session safely in [onCleared].
 */
class BrowserViewModel(
  container: AppContainer,
) : ViewModel() {

  val engine: GeckoBrowserEngine = GeckoBrowserEngine(container.geckoRuntimeProvider)

  private val addressInput = MutableStateFlow("")
  private val isAddressFocused = MutableStateFlow(false)
  private val inputError = MutableStateFlow<String?>(null)

  private val _uiState = MutableStateFlow(BrowserUiState())
  val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      combine(
        engine.engineState,
        engine.pageState,
        addressInput,
        isAddressFocused,
        inputError,
      ) { engineState, pageState, typedInput, focused, error ->
        BrowserUiState(
          engineState = engineState,
          pageState = pageState,
          addressInput = if (focused) typedInput else pageState.url.ifEmpty { typedInput },
          isAddressFocused = focused,
          inputError = error,
        )
      }.collect { combined ->
        _uiState.value = combined
      }
    }

    initializeEngine()
  }

  fun initializeEngine() {
    viewModelScope.launch {
      engine.initialize()
    }
  }

  fun onAddressChanged(value: String) {
    addressInput.value = value
    if (inputError.value != null) {
      inputError.value = null
    }
  }

  fun onAddressFocusChanged(focused: Boolean) {
    if (focused && !isAddressFocused.value) {
      // Seed editor with current URL so the user can edit or replace it cleanly.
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
    return when (val resolved = UrlInputResolver.resolve(addressInput.value)) {
      ResolvedInput.Empty -> {
        false
      }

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
    inputError.value = null
    isAddressFocused.value = false
    addressInput.value = UrlInputResolver.DEFAULT_HOME_URL
    engine.loadUrl(UrlInputResolver.DEFAULT_HOME_URL)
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

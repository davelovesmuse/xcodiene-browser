package com.xcodiene.browser.ui.shell

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.xcodiene.browser.R
import com.xcodiene.browser.common.AppContainer
import com.xcodiene.browser.common.AppMetadata
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * ViewModel powering the Stage 1 architecture shell.
 * Surfaces honest compile-time metadata and lets the user inspect each package boundary.
 */
class XcodieneShellViewModel(
  container: AppContainer,
) : ViewModel() {

  private val _uiState = MutableStateFlow(
    XcodieneShellUiState(
      engineName = container.engineInfo.engineName,
      runtimeBindingLabel = "${container.engineInfo.runtimeClassName} · Standby",
      applicationId = AppMetadata.APPLICATION_ID,
      versionName = AppMetadata.VERSION_NAME,
      minSdk = AppMetadata.MIN_SDK,
      targetSdk = AppMetadata.TARGET_SDK,
      modules = buildModuleCatalog(),
      expandedModuleId = "engine",
    ),
  )
  val uiState: StateFlow<XcodieneShellUiState> = _uiState.asStateFlow()

  fun onModuleClicked(moduleId: String) {
    _uiState.update { current ->
      current.copy(
        expandedModuleId = if (current.expandedModuleId == moduleId) null else moduleId,
      )
    }
  }

  private fun buildModuleCatalog(): List<ModuleDescriptor> = listOf(
    ModuleDescriptor(
      id = "engine",
      packagePath = "${AppMetadata.BASE_PACKAGE}.engine",
      titleRes = R.string.module_engine_title,
      descriptionRes = R.string.module_engine_desc,
      status = ModuleStatus.FOUNDATION,
      contractName = "BrowserEngineContract · GeckoEngineInfo",
    ),
    ModuleDescriptor(
      id = "tabs",
      packagePath = "${AppMetadata.BASE_PACKAGE}.tabs",
      titleRes = R.string.module_tabs_title,
      descriptionRes = R.string.module_tabs_desc,
      status = ModuleStatus.FOUNDATION,
      contractName = "TabManagerContract · BrowserTab",
    ),
    ModuleDescriptor(
      id = "privacy",
      packagePath = "${AppMetadata.BASE_PACKAGE}.privacy",
      titleRes = R.string.module_privacy_title,
      descriptionRes = R.string.module_privacy_desc,
      status = ModuleStatus.FOUNDATION,
      contractName = "PrivacyPolicyContract · PrivacyConfig",
    ),
    ModuleDescriptor(
      id = "settings",
      packagePath = "${AppMetadata.BASE_PACKAGE}.settings",
      titleRes = R.string.module_settings_title,
      descriptionRes = R.string.module_settings_desc,
      status = ModuleStatus.FOUNDATION,
      contractName = "SettingsRepositoryContract · BrowserSettings",
    ),
    ModuleDescriptor(
      id = "ui",
      packagePath = "${AppMetadata.BASE_PACKAGE}.ui",
      titleRes = R.string.module_ui_title,
      descriptionRes = R.string.module_ui_desc,
      status = ModuleStatus.ACTIVE_SHELL,
      contractName = "XcodieneTheme · XcodieneAppShell",
    ),
    ModuleDescriptor(
      id = "downloads",
      packagePath = "${AppMetadata.BASE_PACKAGE}.downloads",
      titleRes = R.string.module_downloads_title,
      descriptionRes = R.string.module_downloads_desc,
      status = ModuleStatus.FOUNDATION,
      contractName = "DownloadManagerContract · DownloadItem",
    ),
    ModuleDescriptor(
      id = "bookmarks",
      packagePath = "${AppMetadata.BASE_PACKAGE}.bookmarks",
      titleRes = R.string.module_bookmarks_title,
      descriptionRes = R.string.module_bookmarks_desc,
      status = ModuleStatus.FOUNDATION,
      contractName = "BookmarkRepositoryContract · BookmarkItem",
    ),
    ModuleDescriptor(
      id = "common",
      packagePath = "${AppMetadata.BASE_PACKAGE}.common",
      titleRes = R.string.module_common_title,
      descriptionRes = R.string.module_common_desc,
      status = ModuleStatus.ACTIVE_SHELL,
      contractName = "AppContainer · AppMetadata · AppResult",
    ),
  )

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      require(modelClass.isAssignableFrom(XcodieneShellViewModel::class.java)) {
        "Unknown ViewModel class: ${modelClass.name}"
      }
      return XcodieneShellViewModel(container) as T
    }
  }
}

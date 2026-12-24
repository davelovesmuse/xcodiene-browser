package com.xcodiene.browser.ui.shell

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/**
 * Readiness status displayed honestly in the Stage 1 architecture shell.
 */
enum class ModuleStatus {
  ACTIVE_SHELL,
  FOUNDATION,
}

/**
 * Descriptor for one of the 8 required architecture packages.
 */
@Immutable
data class ModuleDescriptor(
  val id: String,
  val packagePath: String,
  @param:StringRes val titleRes: Int,
  @param:StringRes val descriptionRes: Int,
  val status: ModuleStatus,
  val contractName: String,
)

/**
 * Immutable UI state for the Stage 1 application shell.
 */
@Immutable
data class XcodieneShellUiState(
  val engineName: String,
  val runtimeBindingLabel: String,
  val applicationId: String,
  val versionName: String,
  val minSdk: Int,
  val targetSdk: Int,
  val modules: List<ModuleDescriptor>,
  val expandedModuleId: String? = null,
)

package com.xcodiene.browser.engine

import androidx.compose.runtime.Immutable

/**
 * Structured representation of a GeckoView navigation/load failure.
 */
@Immutable
data class NavigationError(
  val uri: String?,
  val category: Int,
  val code: Int,
  val message: String,
  val isSecurityError: Boolean,
)

/**
 * Immutable snapshot of the active GeckoSession page state.
 */
@Immutable
data class BrowserPageState(
  val url: String = "",
  val title: String = "",
  val progress: Int = 0,
  val isLoading: Boolean = false,
  val isSecure: Boolean = false,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val error: NavigationError? = null,
)

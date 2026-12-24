package com.xcodiene.browser.engine

import com.xcodiene.browser.common.AppResult

/**
 * Represents the lifecycle state of the underlying Mozilla GeckoView runtime.
 */
sealed interface EngineState {
  /** Stage 1 default: GeckoView dependency is linked, runtime is not yet booted. */
  data object Standby : EngineState

  data object Initializing : EngineState

  data object Ready : EngineState

  data class Failed(val reason: String, val cause: Throwable? = null) : EngineState
}

/**
 * Contract for managing the GeckoView runtime lifecycle in subsequent stages.
 * Android WebView must not be used to implement this interface.
 */
interface BrowserEngineContract {
  val state: EngineState

  suspend fun initialize(): AppResult<Unit>

  suspend fun shutdown(): AppResult<Unit>
}

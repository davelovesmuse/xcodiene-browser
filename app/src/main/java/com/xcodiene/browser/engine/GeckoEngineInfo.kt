package com.xcodiene.browser.engine

import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Holds compile-time verified metadata and configuration references for Mozilla GeckoView.
 *
 * Deliberately does not boot a GeckoRuntime process during Stage 1 foundation setup.
 */
class GeckoEngineInfo {
  val engineName: String = "Mozilla GeckoView"
  val runtimeClassName: String = GeckoRuntime::class.java.simpleName
  val settingsClassName: String = GeckoRuntimeSettings::class.java.simpleName
  val state: EngineState = EngineState.Standby
}

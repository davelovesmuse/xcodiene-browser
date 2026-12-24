package com.xcodiene.browser.common

import android.content.Context
import com.xcodiene.browser.engine.GeckoEngineInfo
import com.xcodiene.browser.engine.GeckoRuntimeProvider

/**
 * Manual dependency container for XCODIENE Browser.
 *
 * Exposes core dispatchers, engine metadata, and the process-scoped [GeckoRuntimeProvider]
 * so GeckoRuntime is initialized at most once across Activity recreations.
 */
class AppContainer(
  appContext: Context,
  val dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
) {
  private val applicationContext: Context = appContext.applicationContext

  val engineInfo: GeckoEngineInfo = GeckoEngineInfo()

  val geckoRuntimeProvider: GeckoRuntimeProvider by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    GeckoRuntimeProvider(applicationContext)
  }

  fun context(): Context = applicationContext
}

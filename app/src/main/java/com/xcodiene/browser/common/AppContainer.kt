package com.xcodiene.browser.common

import android.content.Context
import com.xcodiene.browser.engine.GeckoEngineInfo
import com.xcodiene.browser.engine.GeckoRuntimeProvider
import com.xcodiene.browser.privacy.VpnStatusMonitor
import com.xcodiene.browser.settings.DataStoreSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container for XCODIENE Browser.
 *
 * Exposes process-scoped dispatchers, DataStore settings repository,
 * engine metadata, real VPN status monitor, and singleton [GeckoRuntimeProvider].
 */
class AppContainer(
  appContext: Context,
  val dispatchers: DispatcherProvider = DefaultDispatcherProvider(),
) {
  private val applicationContext: Context = appContext.applicationContext

  val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + dispatchers.io)

  val engineInfo: GeckoEngineInfo = GeckoEngineInfo()

  val settingsRepository: DataStoreSettingsRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    DataStoreSettingsRepository(applicationContext, applicationScope)
  }

  val geckoRuntimeProvider: GeckoRuntimeProvider by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    GeckoRuntimeProvider(applicationContext)
  }

  val vpnStatusMonitor: VpnStatusMonitor by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
    VpnStatusMonitor(applicationContext)
  }

  fun context(): Context = applicationContext
}

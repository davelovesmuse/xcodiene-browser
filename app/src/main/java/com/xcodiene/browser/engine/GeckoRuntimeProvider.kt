package com.xcodiene.browser.engine

import android.content.Context
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

/**
 * Process-scoped provider ensuring [GeckoRuntime] is created at most once.
 *
 * Per Mozilla GeckoView lifecycle requirements, creating multiple [GeckoRuntime]
 * instances in the same Android process is unsupported and throws at runtime.
 */
class GeckoRuntimeProvider(
  context: Context,
) {
  private val appContext: Context = context.applicationContext

  @Volatile
  private var runtimeInstance: GeckoRuntime? = null

  /**
   * Returns the singleton [GeckoRuntime], creating it lazily on the first call.
   * Must be invoked on the main/UI thread when initializing GeckoView.
   */
  @Synchronized
  fun getOrCreate(): GeckoRuntime {
    runtimeInstance?.let { return it }

    val settings = GeckoRuntimeSettings.Builder()
      .javaScriptEnabled(true)
      .consoleOutput(false)
      .build()

    return GeckoRuntime.create(appContext, settings).also { created ->
      runtimeInstance = created
    }
  }

  /** Returns true if the process-wide [GeckoRuntime] has already been created. */
  fun isInitialized(): Boolean = runtimeInstance != null
}

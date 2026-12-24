package com.xcodiene.browser

import android.app.Application
import com.xcodiene.browser.common.AppContainer

/**
 * Application entry point for XCODIENE Browser.
 * Holds the process-scoped [AppContainer] for clean manual dependency wiring.
 */
class XcodieneApplication : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(appContext = this)
  }
}

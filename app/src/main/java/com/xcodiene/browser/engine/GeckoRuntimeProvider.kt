package com.xcodiene.browser.engine

import android.content.Context
import com.xcodiene.browser.common.AppResult
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserSettings
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController

/**
 * Process-scoped provider ensuring [GeckoRuntime] is created at most once
 * and applying validated [BrowserSettings] to real GeckoView 140.0 runtime APIs.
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
  fun getOrCreate(initialSettings: BrowserSettings = BrowserSettings()): GeckoRuntime {
    runtimeInstance?.let { existing ->
      applySettingsToRuntime(existing, initialSettings)
      return existing
    }

    val contentBlocking = ContentBlocking.Settings.Builder()
      .cookieBehavior(toGeckoCookieBehavior(initialSettings.privacyConfig.cookiePolicy))
      .enhancedTrackingProtectionLevel(
        toGeckoEtpLevel(initialSettings.privacyConfig.trackingProtectionLevel),
      )
      .safeBrowsing(toGeckoSafeBrowsing(initialSettings.privacyConfig.safeBrowsingEnabled))
      .build()

    val settingsBuilder = GeckoRuntimeSettings.Builder()
      .javaScriptEnabled(true)
      .consoleOutput(false)
      .contentBlocking(contentBlocking)
      .preferredColorScheme(toGeckoColorScheme(initialSettings.themeMode))

    initialSettings.browserLanguage.localeTag?.let { tag ->
      settingsBuilder.locales(arrayOf(tag))
    }

    return GeckoRuntime.create(appContext, settingsBuilder.build()).also { created ->
      runtimeInstance = created
    }
  }

  /**
   * Applies updated [BrowserSettings] to the active [GeckoRuntime] if already initialized.
   */
  fun applySettings(settings: BrowserSettings) {
    val runtime = runtimeInstance ?: return
    applySettingsToRuntime(runtime, settings)
  }

  /**
   * Clears all GeckoView network and image caches via [StorageController.ClearFlags.ALL_CACHES].
   */
  suspend fun clearCache(): AppResult<Unit> =
    clearStorageData(StorageController.ClearFlags.ALL_CACHES)

  /**
   * Clears cookies and origin-bound site data via [StorageController.ClearFlags].
   */
  suspend fun clearCookiesAndSiteData(): AppResult<Unit> =
    clearStorageData(
      StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.SITE_DATA,
    )

  /** Returns true if the process-wide [GeckoRuntime] has already been created. */
  fun isInitialized(): Boolean = runtimeInstance != null

  private suspend fun clearStorageData(flags: Long): AppResult<Unit> {
    val runtime = runtimeInstance
      ?: return AppResult.Error("Browser engine is not initialized yet.")

    return suspendCancellableCoroutine { continuation ->
      runtime.storageController.clearData(flags).accept(
        {
          if (continuation.isActive) {
            continuation.resume(AppResult.Success(Unit))
          }
        },
        { error ->
          if (continuation.isActive) {
            continuation.resume(
              AppResult.Error(
                message = error?.message ?: "Failed to clear GeckoView storage data.",
                cause = error,
              ),
            )
          }
        },
      )
    }
  }

  private fun applySettingsToRuntime(runtime: GeckoRuntime, settings: BrowserSettings) {
    val cb = runtime.settings.contentBlocking
    cb.setCookieBehavior(toGeckoCookieBehavior(settings.privacyConfig.cookiePolicy))
    cb.setEnhancedTrackingProtectionLevel(
      toGeckoEtpLevel(settings.privacyConfig.trackingProtectionLevel),
    )
    cb.setSafeBrowsing(toGeckoSafeBrowsing(settings.privacyConfig.safeBrowsingEnabled))

    runtime.settings.setPreferredColorScheme(toGeckoColorScheme(settings.themeMode))

    val localeTag = settings.browserLanguage.localeTag
    if (localeTag != null) {
      runtime.settings.setLocales(arrayOf(localeTag))
    } else {
      runtime.settings.setLocales(emptyArray())
    }
  }

  companion object {
    fun toGeckoEtpLevel(level: TrackingProtectionLevel): Int = when (level) {
      TrackingProtectionLevel.OFF -> ContentBlocking.EtpLevel.NONE
      TrackingProtectionLevel.STANDARD -> ContentBlocking.EtpLevel.DEFAULT
      TrackingProtectionLevel.STRICT -> ContentBlocking.EtpLevel.STRICT
    }

    fun toGeckoCookieBehavior(policy: CookiePolicy): Int = when (policy) {
      CookiePolicy.ALLOW_ALL -> ContentBlocking.CookieBehavior.ACCEPT_ALL
      CookiePolicy.BLOCK_TRACKERS -> ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
      CookiePolicy.BLOCK_CROSS_SITE ->
        ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
      CookiePolicy.BLOCK_ALL -> ContentBlocking.CookieBehavior.ACCEPT_NONE
    }

    fun toGeckoSafeBrowsing(enabled: Boolean): Int =
      if (enabled) ContentBlocking.SafeBrowsing.DEFAULT else ContentBlocking.SafeBrowsing.NONE

    fun toGeckoColorScheme(mode: AppThemeMode): Int = when (mode) {
      AppThemeMode.DARK -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
      AppThemeMode.LIGHT -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
      AppThemeMode.SYSTEM -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
    }
  }
}

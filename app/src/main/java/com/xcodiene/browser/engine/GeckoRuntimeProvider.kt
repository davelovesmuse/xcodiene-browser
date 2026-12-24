package com.xcodiene.browser.engine

import android.content.Context
import com.xcodiene.browser.common.AppResult
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.PrivacyConfig
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserSettings
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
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

    val privacy = initialSettings.privacyConfig
    val contentBlocking = ContentBlocking.Settings.Builder()
      .cookieBehavior(toGeckoCookieBehavior(privacy.cookiePolicy, privacy.storageIsolationEnabled))
      .enhancedTrackingProtectionLevel(toGeckoEtpLevel(privacy.trackingProtectionLevel))
      .antiTracking(toGeckoAntiTracking(privacy))
      .safeBrowsing(toGeckoSafeBrowsing(privacy.safeBrowsingEnabled))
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

  /**
   * Clears storage tied to a closed session context ID via GeckoView's
   * [StorageController.clearDataForSessionContext].
   */
  fun clearDataForSessionContext(contextId: String) {
    val runtime = runtimeInstance ?: return
    if (contextId.isBlank()) return
    try {
      runtime.storageController.clearDataForSessionContext(contextId)
    } catch (_: Throwable) {
      // Defensive: do not crash teardown if runtime is already shutting down.
    }
  }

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
    val privacy = settings.privacyConfig
    val cb = runtime.settings.contentBlocking
    cb.setCookieBehavior(
      toGeckoCookieBehavior(privacy.cookiePolicy, privacy.storageIsolationEnabled),
    )
    cb.setEnhancedTrackingProtectionLevel(toGeckoEtpLevel(privacy.trackingProtectionLevel))
    cb.setAntiTracking(toGeckoAntiTracking(privacy))
    cb.setSafeBrowsing(toGeckoSafeBrowsing(privacy.safeBrowsingEnabled))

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

    /**
     * Maps user cookie policy plus storage isolation flag to real GeckoView
     * [ContentBlocking.CookieBehavior] constants. Storage isolation upgrades
     * permissive policies to first-party cookie isolation (dFPI).
     */
    fun toGeckoCookieBehavior(
      policy: CookiePolicy,
      storageIsolationEnabled: Boolean = true,
    ): Int = when (policy) {
      CookiePolicy.BLOCK_ALL -> ContentBlocking.CookieBehavior.ACCEPT_NONE
      CookiePolicy.BLOCK_CROSS_SITE ->
        ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
      CookiePolicy.BLOCK_TRACKERS -> {
        if (storageIsolationEnabled) {
          ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        } else {
          ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        }
      }
      CookiePolicy.ALLOW_ALL -> {
        if (storageIsolationEnabled) {
          ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        } else {
          ContentBlocking.CookieBehavior.ACCEPT_ALL
        }
      }
    }

    /**
     * Combines Enhanced Tracking Protection level with explicit fingerprinting-tracker
     * blocking mapped directly to [ContentBlocking.AntiTracking.FINGERPRINTING].
     */
    fun toGeckoAntiTracking(privacy: PrivacyConfig): Int {
      val base = when (privacy.trackingProtectionLevel) {
        TrackingProtectionLevel.OFF -> ContentBlocking.AntiTracking.NONE
        TrackingProtectionLevel.STANDARD -> ContentBlocking.AntiTracking.DEFAULT
        TrackingProtectionLevel.STRICT -> ContentBlocking.AntiTracking.STRICT
      }
      return if (privacy.blockFingerprintingTrackers) {
        base or ContentBlocking.AntiTracking.FINGERPRINTING
      } else {
        base and ContentBlocking.AntiTracking.FINGERPRINTING.inv()
      }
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

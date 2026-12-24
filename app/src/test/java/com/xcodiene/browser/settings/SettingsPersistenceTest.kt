package com.xcodiene.browser.settings

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.xcodiene.browser.engine.GeckoRuntimeProvider
import com.xcodiene.browser.engine.ResolvedInput
import com.xcodiene.browser.engine.UrlInputResolver
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.PermissionHistoryEntry
import com.xcodiene.browser.privacy.PrivacyConfig
import com.xcodiene.browser.privacy.SitePermissionRule
import com.xcodiene.browser.privacy.SitePermissionType
import com.xcodiene.browser.privacy.SitePermissionsCodec
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntimeSettings

class SettingsPersistenceTest {

  @Test
  fun `preferences round-trip maps all validated fields including stage 2_5 data`() {
    val customProfile = BrowserProfile(
      id = "custom_1234",
      name = "Work Desktop",
      isBuiltIn = false,
      userAgentMode = BrowserUserAgentMode.DESKTOP,
      viewportMode = BrowserViewportMode.DESKTOP,
      viewportHint = "Desktop ~980 px",
      userAgentOverride = "Mozilla/5.0 Custom/1.0",
      compatibilityNote = "Used for web apps",
    )
    val rule = SitePermissionRule(
      origin = "https://maps.example.com",
      type = SitePermissionType.LOCATION,
      policy = SitePermissionPolicy.BLOCK,
    )
    val historyEntry = PermissionHistoryEntry(
      id = "evt_1",
      origin = "https://simulated-test.local",
      type = SitePermissionType.LOCATION,
      decisionLabel = "Blocked (simulated test)",
      isSimulated = true,
      timestampMs = 1_700_000_000_000L,
    )

    val prefs = mutablePreferencesOf(
      SettingsMapper.KEY_TRACKING_PROTECTION to TrackingProtectionLevel.STRICT.id,
      SettingsMapper.KEY_COOKIE_POLICY to CookiePolicy.BLOCK_CROSS_SITE.id,
      SettingsMapper.KEY_SAFE_BROWSING to false,
      SettingsMapper.KEY_BLOCK_FINGERPRINTING to false,
      SettingsMapper.KEY_STORAGE_ISOLATION to false,
      SettingsMapper.KEY_SEARCH_ENGINE to SearchEngine.DUCKDUCKGO.id,
      SettingsMapper.KEY_LANGUAGE to BrowserLanguage.SW.id,
      SettingsMapper.KEY_SEARCH_SUGGESTIONS to true,
      SettingsMapper.KEY_THEME_MODE to AppThemeMode.LIGHT.id,
      SettingsMapper.KEY_PERM_CAMERA to SitePermissionPolicy.BLOCK.id,
      SettingsMapper.KEY_PERM_MICROPHONE to SitePermissionPolicy.ALLOW.id,
      SettingsMapper.KEY_PERM_LOCATION to SitePermissionPolicy.BLOCK.id,
      SettingsMapper.KEY_PERM_NOTIFICATIONS to SitePermissionPolicy.ASK.id,
      SettingsMapper.KEY_CUSTOM_PROFILES to BrowserProfiles.encodeCustomProfiles(listOf(customProfile)),
      SettingsMapper.KEY_SELECTED_PROFILE to customProfile.id,
      SettingsMapper.KEY_SITE_PERM_RULES to SitePermissionsCodec.encodeRules(listOf(rule)),
      SettingsMapper.KEY_PERM_HISTORY to SitePermissionsCodec.encodeHistory(listOf(historyEntry)),
    )

    val settings = SettingsMapper.fromPreferences(prefs)

    assertEquals(TrackingProtectionLevel.STRICT, settings.privacyConfig.trackingProtectionLevel)
    assertEquals(CookiePolicy.BLOCK_CROSS_SITE, settings.privacyConfig.cookiePolicy)
    assertFalse(settings.privacyConfig.safeBrowsingEnabled)
    assertFalse(settings.privacyConfig.blockFingerprintingTrackers)
    assertFalse(settings.privacyConfig.storageIsolationEnabled)
    assertEquals(SearchEngine.DUCKDUCKGO, settings.searchEngine)
    assertEquals(BrowserLanguage.SW, settings.browserLanguage)
    assertTrue(settings.searchSuggestionsEnabled)
    assertEquals(AppThemeMode.LIGHT, settings.themeMode)
    assertEquals(SitePermissionPolicy.BLOCK, settings.sitePermissions.camera)
    assertEquals(SitePermissionPolicy.ALLOW, settings.sitePermissions.microphone)
    assertEquals(SitePermissionPolicy.BLOCK, settings.sitePermissions.location)
    assertEquals(SitePermissionPolicy.ASK, settings.sitePermissions.notifications)
    assertEquals("custom_1234", settings.selectedProfileId)
    assertEquals("Work Desktop", settings.activeProfile.name)
    assertEquals(1, settings.sitePermissionRules.size)
    assertEquals(SitePermissionPolicy.BLOCK, settings.sitePermissionRules.first().policy)
    assertEquals(1, settings.permissionHistory.size)
    assertTrue(settings.permissionHistory.first().isSimulated)
  }

  @Test
  fun `invalid or corrupt preference ids fall back safely to defaults`() {
    val prefs = mutablePreferencesOf(
      SettingsMapper.KEY_TRACKING_PROTECTION to "bogus_level",
      SettingsMapper.KEY_COOKIE_POLICY to "invalid_cookie",
      SettingsMapper.KEY_SEARCH_ENGINE to "unknown_engine",
      SettingsMapper.KEY_LANGUAGE to "xx-INVALID",
      SettingsMapper.KEY_THEME_MODE to "neon_rainbow",
      SettingsMapper.KEY_PERM_CAMERA to "maybe",
      SettingsMapper.KEY_PERM_NOTIFICATIONS to "sometimes",
      SettingsMapper.KEY_SELECTED_PROFILE to "nonexistent_profile_id",
      SettingsMapper.KEY_CUSTOM_PROFILES to "corrupt\u001Fpayload",
      SettingsMapper.KEY_SITE_PERM_RULES to "bad_rule",
      SettingsMapper.KEY_PERM_HISTORY to "bad_history",
    )

    val settings = SettingsMapper.fromPreferences(prefs)

    assertEquals(TrackingProtectionLevel.STANDARD, settings.privacyConfig.trackingProtectionLevel)
    assertEquals(CookiePolicy.BLOCK_TRACKERS, settings.privacyConfig.cookiePolicy)
    assertTrue(settings.privacyConfig.safeBrowsingEnabled)
    assertTrue(settings.privacyConfig.blockFingerprintingTrackers)
    assertTrue(settings.privacyConfig.storageIsolationEnabled)
    assertEquals(SearchEngine.GOOGLE, settings.searchEngine)
    assertEquals(BrowserLanguage.SYSTEM, settings.browserLanguage)
    assertEquals(AppThemeMode.DARK, settings.themeMode)
    assertEquals(SitePermissionPolicy.ASK, settings.sitePermissions.camera)
    assertEquals(SitePermissionPolicy.ASK, settings.sitePermissions.notifications)
    assertEquals(BrowserProfiles.ID_ANDROID_PHONE, settings.selectedProfileId)
    assertTrue(settings.customProfiles.isEmpty())
    assertTrue(settings.sitePermissionRules.isEmpty())
    assertTrue(settings.permissionHistory.isEmpty())
  }

  @Test
  fun `empty preferences default notification policy to BLOCK and profile to Android Phone`() {
    val settings = SettingsMapper.fromPreferences(mutablePreferencesOf())
    assertEquals(SitePermissionPolicy.BLOCK, settings.sitePermissions.notifications)
    assertEquals(SearchEngine.GOOGLE, settings.searchEngine)
    assertEquals(AppThemeMode.DARK, settings.themeMode)
    assertEquals(BrowserProfiles.ID_ANDROID_PHONE, settings.selectedProfileId)
    assertTrue(settings.privacyConfig.blockFingerprintingTrackers)
    assertTrue(settings.privacyConfig.storageIsolationEnabled)
  }

  @Test
  fun `geckoview constant mappings match expected API flags`() {
    assertEquals(
      ContentBlocking.EtpLevel.NONE,
      GeckoRuntimeProvider.toGeckoEtpLevel(TrackingProtectionLevel.OFF),
    )
    assertEquals(
      ContentBlocking.EtpLevel.DEFAULT,
      GeckoRuntimeProvider.toGeckoEtpLevel(TrackingProtectionLevel.STANDARD),
    )
    assertEquals(
      ContentBlocking.EtpLevel.STRICT,
      GeckoRuntimeProvider.toGeckoEtpLevel(TrackingProtectionLevel.STRICT),
    )

    // Without storage isolation, cookie policies map 1:1
    assertEquals(
      ContentBlocking.CookieBehavior.ACCEPT_ALL,
      GeckoRuntimeProvider.toGeckoCookieBehavior(CookiePolicy.ALLOW_ALL, storageIsolationEnabled = false),
    )
    assertEquals(
      ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS,
      GeckoRuntimeProvider.toGeckoCookieBehavior(CookiePolicy.BLOCK_TRACKERS, storageIsolationEnabled = false),
    )
    assertEquals(
      ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS,
      GeckoRuntimeProvider.toGeckoCookieBehavior(CookiePolicy.BLOCK_CROSS_SITE, storageIsolationEnabled = false),
    )
    assertEquals(
      ContentBlocking.CookieBehavior.ACCEPT_NONE,
      GeckoRuntimeProvider.toGeckoCookieBehavior(CookiePolicy.BLOCK_ALL, storageIsolationEnabled = false),
    )

    // With storage isolation enabled, permissive policies upgrade to dFPI isolation
    assertEquals(
      ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS,
      GeckoRuntimeProvider.toGeckoCookieBehavior(CookiePolicy.BLOCK_TRACKERS, storageIsolationEnabled = true),
    )
    assertEquals(
      ContentBlocking.CookieBehavior.ACCEPT_NONE,
      GeckoRuntimeProvider.toGeckoCookieBehavior(CookiePolicy.BLOCK_ALL, storageIsolationEnabled = true),
    )

    // Fingerprinting tracker bit toggling
    val fpOn = GeckoRuntimeProvider.toGeckoAntiTracking(
      PrivacyConfig(
        trackingProtectionLevel = TrackingProtectionLevel.OFF,
        blockFingerprintingTrackers = true,
      ),
    )
    assertTrue((fpOn and ContentBlocking.AntiTracking.FINGERPRINTING) != 0)

    val fpOff = GeckoRuntimeProvider.toGeckoAntiTracking(
      PrivacyConfig(
        trackingProtectionLevel = TrackingProtectionLevel.STRICT,
        blockFingerprintingTrackers = false,
      ),
    )
    assertEquals(0, fpOff and ContentBlocking.AntiTracking.FINGERPRINTING)

    assertEquals(
      ContentBlocking.SafeBrowsing.DEFAULT,
      GeckoRuntimeProvider.toGeckoSafeBrowsing(true),
    )
    assertEquals(
      ContentBlocking.SafeBrowsing.NONE,
      GeckoRuntimeProvider.toGeckoSafeBrowsing(false),
    )

    assertEquals(
      GeckoRuntimeSettings.COLOR_SCHEME_DARK,
      GeckoRuntimeProvider.toGeckoColorScheme(AppThemeMode.DARK),
    )
    assertEquals(
      GeckoRuntimeSettings.COLOR_SCHEME_LIGHT,
      GeckoRuntimeProvider.toGeckoColorScheme(AppThemeMode.LIGHT),
    )
    assertEquals(
      GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM,
      GeckoRuntimeProvider.toGeckoColorScheme(AppThemeMode.SYSTEM),
    )
  }

  @Test
  fun `per-site permission rule matching normalizes origin and ignores unrelated hosts`() {
    val rules = listOf(
      SitePermissionRule("https://Maps.Example.COM/some/path?q=1", SitePermissionType.LOCATION, SitePermissionPolicy.BLOCK),
    )
    val match = SitePermissionsCodec.findMatchingRule(rules, "https://maps.example.com/other", SitePermissionType.LOCATION)
    assertNotNull(match)
    assertEquals(SitePermissionPolicy.BLOCK, match?.policy)

    val wrongType = SitePermissionsCodec.findMatchingRule(rules, "https://maps.example.com", SitePermissionType.CAMERA)
    assertNull(wrongType)

    val otherHost = SitePermissionsCodec.findMatchingRule(rules, "https://example.org", SitePermissionType.LOCATION)
    assertNull(otherHost)
  }

  @Test
  fun `permission history codec bounds stored entries to MAX_HISTORY_ENTRIES`() {
    val entries = (1..75).map { idx ->
      PermissionHistoryEntry(
        id = "id_$idx",
        origin = "https://site$idx.example",
        type = SitePermissionType.LOCATION,
        decisionLabel = "Blocked (policy)",
        isSimulated = false,
        timestampMs = idx.toLong(),
      )
    }
    val decoded = SitePermissionsCodec.decodeHistory(SitePermissionsCodec.encodeHistory(entries))
    assertEquals(SitePermissionsCodec.MAX_HISTORY_ENTRIES, decoded.size)
  }

  @Test
  fun `url resolver honors selected default search engine`() {
    val ddg = UrlInputResolver.resolve("privacy browser", SearchEngine.DUCKDUCKGO) as ResolvedInput.Search
    assertEquals("https://duckduckgo.com/?q=privacy+browser", ddg.searchUrl)

    val brave = UrlInputResolver.resolve("geckoview", SearchEngine.BRAVE) as ResolvedInput.Search
    assertEquals("https://search.brave.com/search?q=geckoview", brave.searchUrl)

    val bing = UrlInputResolver.resolve("kotlin", SearchEngine.BING) as ResolvedInput.Search
    assertEquals("https://www.bing.com/search?q=kotlin", bing.searchUrl)
  }
}

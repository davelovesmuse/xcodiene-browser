package com.xcodiene.browser.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserProfileTest {

  @Test
  fun `predefined profiles include all four required presentations`() {
    val names = BrowserProfiles.builtInProfiles.map { it.name }
    assertTrue(names.contains("Android Phone"))
    assertTrue(names.contains("Android Tablet"))
    assertTrue(names.contains("Desktop Browser"))
    assertTrue(names.contains("Custom Browser Presentation"))
    assertEquals(4, BrowserProfiles.builtInProfiles.size)

    assertEquals(BrowserUserAgentMode.MOBILE, BrowserProfiles.androidPhone.userAgentMode)
    assertEquals(BrowserViewportMode.MOBILE, BrowserProfiles.androidPhone.viewportMode)

    assertEquals(BrowserUserAgentMode.MOBILE, BrowserProfiles.androidTablet.userAgentMode)
    assertEquals(BrowserViewportMode.DESKTOP, BrowserProfiles.androidTablet.viewportMode)

    assertEquals(BrowserUserAgentMode.DESKTOP, BrowserProfiles.desktopBrowser.userAgentMode)
    assertEquals(BrowserViewportMode.DESKTOP, BrowserProfiles.desktopBrowser.viewportMode)
  }

  @Test
  fun `validation rejects empty names, overlong names, and unsafe UA control chars`() {
    assertNotNull(BrowserProfiles.validateName(""))
    assertNotNull(BrowserProfiles.validateName("   "))
    assertNotNull(BrowserProfiles.validateName("x".repeat(BrowserProfiles.MAX_PROFILE_NAME_LENGTH + 1)))
    assertNull(BrowserProfiles.validateName("Galaxy A04s Desktop"))

    assertNull(BrowserProfiles.validateUserAgentOverride(null))
    assertNull(BrowserProfiles.validateUserAgentOverride(""))
    assertNull(BrowserProfiles.validateUserAgentOverride("Mozilla/5.0 (X11; Linux x86_64) Gecko/140.0 Firefox/140.0"))
    assertNotNull(BrowserProfiles.validateUserAgentOverride("Bad\nInjected-Header: 1"))
    assertNotNull(BrowserProfiles.validateUserAgentOverride("a".repeat(BrowserProfiles.MAX_USER_AGENT_LENGTH + 1)))
  }

  @Test
  fun `custom profile codec preserves special delimiters and escapes cleanly`() {
    val original = listOf(
      BrowserProfile(
        id = "custom_alpha",
        name = "Test\\Preset\u001FOne",
        isBuiltIn = false,
        userAgentMode = BrowserUserAgentMode.DESKTOP,
        viewportMode = BrowserViewportMode.DESKTOP,
        viewportHint = "Wide 1280px",
        userAgentOverride = "Mozilla/5.0 (Custom\\UA)",
        compatibilityNote = "Line1\nLine2",
      ),
    )

    val encoded = BrowserProfiles.encodeCustomProfiles(original)
    val decoded = BrowserProfiles.decodeCustomProfiles(encoded)

    assertEquals(1, decoded.size)
    val item = decoded.first()
    assertEquals("custom_alpha", item.id)
    assertEquals("Test\\Preset\u001FOne", item.name)
    assertEquals(BrowserUserAgentMode.DESKTOP, item.userAgentMode)
    assertEquals(BrowserViewportMode.DESKTOP, item.viewportMode)
    assertEquals("Mozilla/5.0 (Custom\\UA)", item.userAgentOverride)
  }

  @Test
  fun `resolveActive falls back to Android Phone when selected id is missing`() {
    val resolved = BrowserProfiles.resolveActive("deleted_custom_id", emptyList())
    assertEquals(BrowserProfiles.ID_ANDROID_PHONE, resolved.id)
  }
}

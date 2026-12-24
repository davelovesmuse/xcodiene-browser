package com.xcodiene.browser.engine

import com.xcodiene.browser.common.AppResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlInputResolverTest {

  @Test
  fun `blank input returns Empty`() {
    assertEquals(ResolvedInput.Empty, UrlInputResolver.resolve(""))
    assertEquals(ResolvedInput.Empty, UrlInputResolver.resolve("   \t  "))
  }

  @Test
  fun `valid https and http urls are preserved`() {
    assertEquals(
      ResolvedInput.Url("https://www.google.com/"),
      UrlInputResolver.resolve("https://www.google.com/"),
    )
    assertEquals(
      ResolvedInput.Url("http://example.com/path?q=1"),
      UrlInputResolver.resolve("  http://example.com/path?q=1  "),
    )
  }

  @Test
  fun `bare domains resolve to https urls`() {
    assertEquals(
      ResolvedInput.Url("https://google.com"),
      UrlInputResolver.resolve("google.com"),
    )
    assertEquals(
      ResolvedInput.Url("https://www.google.com/search?q=test"),
      UrlInputResolver.resolve("www.google.com/search?q=test"),
    )
  }

  @Test
  fun `localhost resolves to http url`() {
    assertEquals(
      ResolvedInput.Url("http://localhost:8080/status"),
      UrlInputResolver.resolve("localhost:8080/status"),
    )
  }

  @Test
  fun `ordinary text resolves to Google Search url`() {
    val result = UrlInputResolver.resolve("xcodiene privacy browser")
    assertTrue(result is ResolvedInput.Search)
    val search = result as ResolvedInput.Search
    assertEquals("xcodiene privacy browser", search.query)
    assertEquals(
      "https://www.google.com/search?q=xcodiene+privacy+browser",
      search.searchUrl,
    )
  }

  @Test
  fun `single word non-domain resolves to Google Search`() {
    val result = UrlInputResolver.resolve("weather")
    assertTrue(result is ResolvedInput.Search)
    assertEquals(
      "https://www.google.com/search?q=weather",
      (result as ResolvedInput.Search).searchUrl,
    )
  }

  @Test
  fun `colon text with spaces resolves to Google Search`() {
    val result = UrlInputResolver.resolve("time: now")
    assertTrue(result is ResolvedInput.Search)
    assertEquals("time: now", (result as ResolvedInput.Search).query)
  }

  @Test
  fun `malformed http and https urls return Invalid`() {
    assertTrue(UrlInputResolver.resolve("https://") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("http:///path") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("https:google.com") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("https://bad host.com") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("https://..example.com") is ResolvedInput.Invalid)
  }

  @Test
  fun `unsupported or restricted schemes return Invalid`() {
    assertTrue(UrlInputResolver.resolve("javascript:alert(1)") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("file:///etc/passwd") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("data:text/html,hi") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("intent://scan") is ResolvedInput.Invalid)
    assertTrue(UrlInputResolver.resolve("ftp://example.com") is ResolvedInput.Invalid)
  }

  @Test
  fun `navigation URI guard allows only http https and about blank`() {
    assertTrue(GeckoErrorMapper.isSupportedNavigationUri("https://www.google.com/") is AppResult.Success)
    assertTrue(GeckoErrorMapper.isSupportedNavigationUri("http://example.com") is AppResult.Success)
    assertTrue(GeckoErrorMapper.isSupportedNavigationUri("about:blank") is AppResult.Success)
    assertTrue(GeckoErrorMapper.isSupportedNavigationUri("javascript:void(0)") is AppResult.Error)
    assertTrue(GeckoErrorMapper.isSupportedNavigationUri("") is AppResult.Error)
  }
}

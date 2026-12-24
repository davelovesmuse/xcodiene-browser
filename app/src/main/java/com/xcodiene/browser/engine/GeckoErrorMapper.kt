package com.xcodiene.browser.engine

import com.xcodiene.browser.common.AppResult
import org.mozilla.geckoview.WebRequestError

/**
 * Maps real Mozilla GeckoView [WebRequestError] categories and codes into user-readable messages.
 */
internal object GeckoErrorMapper {

  fun toNavigationError(uri: String?, error: WebRequestError): NavigationError {
    val isSecurity = error.category == WebRequestError.ERROR_CATEGORY_SECURITY ||
      error.category == WebRequestError.ERROR_CATEGORY_SAFEBROWSING

    val message = when (error.category) {
      WebRequestError.ERROR_CATEGORY_SECURITY -> securityMessage(error.code)
      WebRequestError.ERROR_CATEGORY_NETWORK -> networkMessage(error.code)
      WebRequestError.ERROR_CATEGORY_URI -> "The web address is invalid or unsupported."
      WebRequestError.ERROR_CATEGORY_PROXY -> "The proxy server rejected or failed the connection."
      WebRequestError.ERROR_CATEGORY_SAFEBROWSING -> "This page was blocked by browser safety checks."
      WebRequestError.ERROR_CATEGORY_CONTENT -> "The page content could not be rendered safely."
      else -> "The page could not be loaded (category ${error.category}, code ${error.code})."
    }

    return NavigationError(
      uri = uri,
      category = error.category,
      code = error.code,
      message = message,
      isSecurityError = isSecurity,
    )
  }

  private fun securityMessage(code: Int): String = when (code) {
    WebRequestError.ERROR_SECURITY_SSL -> "A secure SSL/TLS connection could not be established."
    WebRequestError.ERROR_SECURITY_BAD_CERT -> "The site's security certificate could not be verified."
    else -> "A security error prevented loading this page safely."
  }

  private fun networkMessage(code: Int): String = when (code) {
    WebRequestError.ERROR_UNKNOWN_HOST -> "The server address could not be found. Check the URL and your connection."
    WebRequestError.ERROR_CONNECTION_REFUSED -> "The server refused the connection."
    WebRequestError.ERROR_NET_TIMEOUT -> "The connection timed out while waiting for the server."
    WebRequestError.ERROR_NET_INTERRUPT -> "The network connection was interrupted."
    WebRequestError.ERROR_NET_RESET -> "The connection was reset by the server."
    WebRequestError.ERROR_OFFLINE -> "Your device appears to be offline."
    WebRequestError.ERROR_REDIRECT_LOOP -> "Too many redirects occurred while opening this page."
    else -> "A network error occurred while loading the page."
  }

  /** Helper validating whether a delegate-requested URI scheme is allowed for navigation. */
  fun isSupportedNavigationUri(uri: String): AppResult<String> {
    val trimmed = uri.trim()
    if (trimmed.isEmpty()) {
      return AppResult.Error("Navigation URI is empty.")
    }
    val lower = trimmed.lowercase()
    return if (
      lower.startsWith("http://") ||
      lower.startsWith("https://") ||
      lower.startsWith("about:blank")
    ) {
      AppResult.Success(trimmed)
    } else {
      AppResult.Error("Unsupported URI scheme.")
    }
  }
}

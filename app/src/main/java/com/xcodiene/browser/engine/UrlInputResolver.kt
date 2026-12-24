package com.xcodiene.browser.engine

import com.xcodiene.browser.settings.SearchEngine
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Outcome of parsing user input entered into the XCODIENE Browser address/search bar.
 */
sealed interface ResolvedInput {
  data object Empty : ResolvedInput

  data class Url(val url: String) : ResolvedInput

  data class Search(val query: String, val searchUrl: String) : ResolvedInput

  data class Invalid(val reason: String) : ResolvedInput
}

/**
 * Safely classifies address bar input as an HTTP/HTTPS URL, a Google Search query,
 * or a rejected malformed/unsupported URL.
 */
object UrlInputResolver {

  const val DEFAULT_HOME_URL: String = "https://www.google.com/"
  const val GOOGLE_SEARCH_PREFIX: String = "https://www.google.com/search?q="

  private val blockedOrUnsupportedSchemes = setOf(
    "javascript",
    "data",
    "file",
    "intent",
    "content",
    "blob",
    "ftp",
    "ftps",
    "about",
    "chrome",
    "view-source",
  )

  private val hostPortRegex = Regex("^[a-zA-Z0-9.-]+(:\\d{1,5})?(/.*)?$")
  private val ipv4Regex = Regex("^(\\d{1,3}\\.){3}\\d{1,3}(:\\d{1,5})?(/.*)?$")
  private val schemePrefixRegex = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):(.*)$")

  fun resolve(
    rawInput: String,
    searchEngine: SearchEngine = SearchEngine.GOOGLE,
  ): ResolvedInput {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
      return ResolvedInput.Empty
    }

    // Check explicit schemes first (e.g., https://, http://, javascript:, file://)
    val schemeMatch = schemePrefixRegex.matchEntire(trimmed)
    if (schemeMatch != null) {
      val scheme = schemeMatch.groupValues[1].lowercase()
      val remainder = schemeMatch.groupValues[2]

      if (scheme == "http" || scheme == "https") {
        if (!remainder.startsWith("//")) {
          return ResolvedInput.Invalid("Malformed URL: expected '://' after '$scheme'.")
        }
        return validateHttpUrl(trimmed)
      }

      if (scheme in blockedOrUnsupportedSchemes) {
        return ResolvedInput.Invalid("Unsupported or restricted URL scheme: '$scheme:'.")
      }

      // If input has no whitespace and looks like "host:port", treat as host.
      if (!trimmed.contains(Regex("\\s")) && isLikelyHostPort(trimmed)) {
        return validateHttpUrl("http://$trimmed")
      }

      // Otherwise treat ordinary colon-containing text (e.g., "time: now") as a search query.
      return buildSearch(trimmed, searchEngine)
    }

    // Any whitespace implies a natural-language search query.
    if (trimmed.any { it.isWhitespace() }) {
      return buildSearch(trimmed, searchEngine)
    }

    // Bare localhost / IPv4 addresses.
    if (isLocalhost(trimmed)) {
      return validateHttpUrl("http://$trimmed")
    }
    if (ipv4Regex.matches(trimmed)) {
      return validateHttpUrl("https://$trimmed")
    }

    // Bare domain names (contains at least one dot, no leading/trailing dot, valid host syntax).
    if (looksLikeDomain(trimmed)) {
      return validateHttpUrl("https://$trimmed")
    }

    // Default: selected search provider query.
    return buildSearch(trimmed, searchEngine)
  }

  private fun validateHttpUrl(candidate: String): ResolvedInput {
    if (candidate.any { it.isWhitespace() }) {
      return ResolvedInput.Invalid("Malformed URL: spaces are not allowed in web addresses.")
    }

    return try {
      val uri = URI(candidate)
      val scheme = uri.scheme?.lowercase()
      val host = uri.host
      if (scheme != "http" && scheme != "https") {
        return ResolvedInput.Invalid("Only HTTP and HTTPS web addresses are supported.")
      }
      if (host.isNullOrBlank()) {
        return ResolvedInput.Invalid("Malformed URL: missing host name.")
      }
      if (host.startsWith(".") || host.endsWith(".") || host.contains("..")) {
        return ResolvedInput.Invalid("Malformed URL: invalid host name.")
      }
      if (uri.port != -1 && uri.port !in 1..65535) {
        return ResolvedInput.Invalid("Malformed URL: port number out of range.")
      }
      ResolvedInput.Url(uri.toASCIIString())
    } catch (e: Exception) {
      ResolvedInput.Invalid("Malformed URL: please enter a valid HTTP or HTTPS address.")
    }
  }

  private fun buildSearch(query: String, searchEngine: SearchEngine): ResolvedInput {
    val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
    return ResolvedInput.Search(
      query = query,
      searchUrl = searchEngine.queryUrlPrefix + encoded,
    )
  }

  private fun isLikelyHostPort(value: String): Boolean {
    val hostPortPart = value.substringBefore('/')
    val parts = hostPortPart.split(':')
    if (parts.size != 2) return false
    val port = parts[1].toIntOrNull() ?: return false
    val host = parts[0]
    return port in 1..65535 && (isLocalhost(host) || looksLikeDomain(host) || ipv4Regex.matches(host))
  }

  private fun isLocalhost(value: String): Boolean {
    val host = value.substringBefore('/').substringBefore(':').lowercase()
    return host == "localhost"
  }

  private fun looksLikeDomain(value: String): Boolean {
    if (!hostPortRegex.matches(value)) return false
    val host = value.substringBefore('/').substringBefore(':')
    if (!host.contains('.')) return false
    if (host.startsWith('.') || host.endsWith('.') || host.contains("..")) return false
    val tld = host.substringAfterLast('.')
    return tld.length >= 2 && tld.all { it.isLetter() }
  }
}

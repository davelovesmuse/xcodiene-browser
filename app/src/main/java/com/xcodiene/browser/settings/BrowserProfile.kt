package com.xcodiene.browser.settings

/**
 * Browser presentation user-agent mode mapped to GeckoView 140.0
 * `GeckoSessionSettings.USER_AGENT_MODE_*` constants.
 *
 * Controls browser presentation only — never hardware model, Android OS version,
 * or device identifiers.
 */
enum class BrowserUserAgentMode(val id: String, val label: String) {
  MOBILE("mobile", "Mobile"),
  DESKTOP("desktop", "Desktop");

  companion object {
    fun fromId(raw: String?): BrowserUserAgentMode =
      entries.firstOrNull { it.id == raw } ?: MOBILE
  }
}

/**
 * Browser viewport presentation mode mapped to GeckoView 140.0
 * `GeckoSessionSettings.VIEWPORT_MODE_*` constants.
 */
enum class BrowserViewportMode(val id: String, val label: String) {
  MOBILE("mobile", "Mobile Viewport"),
  DESKTOP("desktop", "Desktop Viewport");

  companion object {
    fun fromId(raw: String?): BrowserViewportMode =
      entries.firstOrNull { it.id == raw } ?: MOBILE
  }
}

/**
 * Represents a predefined or user-created browser presentation profile.
 *
 * IMPORTANT: Profiles configure GeckoView's website-facing presentation only
 * (user-agent mode, viewport layout mode, and optional custom UA string).
 * They do not alter real Android hardware properties or system IDs.
 */
data class BrowserProfile(
  val id: String,
  val name: String,
  val isBuiltIn: Boolean = false,
  val userAgentMode: BrowserUserAgentMode = BrowserUserAgentMode.MOBILE,
  val viewportMode: BrowserViewportMode = BrowserViewportMode.MOBILE,
  val viewportHint: String = "Device width (responsive)",
  val userAgentOverride: String? = null,
  val compatibilityNote: String = "Standard web compatibility via GeckoView.",
) {
  val presentationSummary: String
    get() = "${userAgentMode.label} UA · ${viewportMode.label}"
}

/**
 * Predefined presentation profiles, validation rules, and lossless pure-Kotlin codec
 * for DataStore persistence without extra dependencies.
 */
object BrowserProfiles {
  const val ID_ANDROID_PHONE = "preset_android_phone"
  const val ID_ANDROID_TABLET = "preset_android_tablet"
  const val ID_DESKTOP_BROWSER = "preset_desktop_browser"
  const val ID_CUSTOM_PRESENTATION = "preset_custom_presentation"

  const val MAX_PROFILE_NAME_LENGTH = 40
  const val MAX_USER_AGENT_LENGTH = 320
  const val MAX_CUSTOM_PROFILES = 20

  val androidPhone = BrowserProfile(
    id = ID_ANDROID_PHONE,
    name = "Android Phone",
    isBuiltIn = true,
    userAgentMode = BrowserUserAgentMode.MOBILE,
    viewportMode = BrowserViewportMode.MOBILE,
    viewportHint = "Mobile responsive (CSS width ~360–412 px)",
    userAgentOverride = null,
    compatibilityNote = "Best default for Google Search, mobile sites, and Samsung Galaxy A04s.",
  )

  val androidTablet = BrowserProfile(
    id = ID_ANDROID_TABLET,
    name = "Android Tablet",
    isBuiltIn = true,
    userAgentMode = BrowserUserAgentMode.MOBILE,
    viewportMode = BrowserViewportMode.DESKTOP,
    viewportHint = "Expanded layout (desktop viewport width)",
    userAgentOverride = null,
    compatibilityNote = "Uses mobile GeckoView UA with wider viewport scaling for tablet-style pages.",
  )

  val desktopBrowser = BrowserProfile(
    id = ID_DESKTOP_BROWSER,
    name = "Desktop Browser",
    isBuiltIn = true,
    userAgentMode = BrowserUserAgentMode.DESKTOP,
    viewportMode = BrowserViewportMode.DESKTOP,
    viewportHint = "Desktop layout (~980 px virtual viewport)",
    userAgentOverride = null,
    compatibilityNote = "Requests desktop websites via GeckoView desktop UA & viewport modes.",
  )

  val customPresentation = BrowserProfile(
    id = ID_CUSTOM_PRESENTATION,
    name = "Custom Browser Presentation",
    isBuiltIn = true,
    userAgentMode = BrowserUserAgentMode.MOBILE,
    viewportMode = BrowserViewportMode.MOBILE,
    viewportHint = "Configurable per custom preset",
    userAgentOverride = null,
    compatibilityNote = "Baseline template. Duplicate or create your own custom preset to customize UA/layout.",
  )

  val builtInProfiles: List<BrowserProfile> = listOf(
    androidPhone,
    androidTablet,
    desktopBrowser,
    customPresentation,
  )

  fun resolveActive(selectedId: String, customProfiles: List<BrowserProfile>): BrowserProfile {
    return (builtInProfiles + customProfiles).firstOrNull { it.id == selectedId } ?: androidPhone
  }

  fun validateName(raw: String): String? {
    val trimmed = raw.trim()
    return when {
      trimmed.isEmpty() -> "Profile name cannot be empty."
      trimmed.length > MAX_PROFILE_NAME_LENGTH ->
        "Profile name must be $MAX_PROFILE_NAME_LENGTH characters or fewer."
      else -> null
    }
  }

  fun validateUserAgentOverride(raw: String?): String? {
    val cleaned = raw?.trim().orEmpty()
    if (cleaned.isEmpty()) return null
    if (cleaned.length > MAX_USER_AGENT_LENGTH) {
      return "User-Agent string must be $MAX_USER_AGENT_LENGTH characters or fewer."
    }
    if (cleaned.any { it == '\n' || it == '\r' || it.code < 0x20 || it.code == 0x7F }) {
      return "User-Agent string cannot contain control characters or line breaks."
    }
    return null
  }

  fun sanitizeViewportHint(raw: String, mode: BrowserViewportMode): String {
    val trimmed = raw.trim()
    return if (trimmed.isNotEmpty()) {
      trimmed.take(80)
    } else if (mode == BrowserViewportMode.DESKTOP) {
      "Wide desktop viewport (~980 px)"
    } else {
      "Mobile responsive (device width)"
    }
  }

  fun sanitizeNote(raw: String): String {
    val trimmed = raw.trim()
    return trimmed.ifEmpty { "Custom browser presentation profile (presentation only)." }.take(160)
  }

  fun encodeCustomProfiles(profiles: List<BrowserProfile>): String {
    return profiles
      .filter { !it.isBuiltIn }
      .take(MAX_CUSTOM_PROFILES)
      .joinToString(separator = RECORD_SEP) { p ->
        listOf(
          p.id,
          p.name,
          p.userAgentMode.id,
          p.viewportMode.id,
          p.viewportHint,
          p.userAgentOverride.orEmpty(),
          p.compatibilityNote,
        ).joinToString(separator = FIELD_SEP, transform = ::escapeCodecField)
      }
  }

  fun decodeCustomProfiles(raw: String?): List<BrowserProfile> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(RECORD_SEP).mapNotNull { record ->
      val fields = splitEscapedFields(record)
      if (fields.size < 7) return@mapNotNull null
      val id = fields[0].trim()
      val name = fields[1].trim()
      if (id.isEmpty() || validateName(name) != null) return@mapNotNull null
      val uaMode = BrowserUserAgentMode.fromId(fields[2])
      val viewportMode = BrowserViewportMode.fromId(fields[3])
      val uaOverrideRaw = fields[5].trim().ifEmpty { null }
      val safeUaOverride = if (validateUserAgentOverride(uaOverrideRaw) == null) uaOverrideRaw else null

      BrowserProfile(
        id = id,
        name = name.take(MAX_PROFILE_NAME_LENGTH),
        isBuiltIn = false,
        userAgentMode = uaMode,
        viewportMode = viewportMode,
        viewportHint = sanitizeViewportHint(fields[4], viewportMode),
        userAgentOverride = safeUaOverride,
        compatibilityNote = sanitizeNote(fields[6]),
      )
    }.take(MAX_CUSTOM_PROFILES)
  }

  internal const val RECORD_SEP = "\u001E"
  internal const val FIELD_SEP = "\u001F"
  private const val ESC = '\\'

  internal fun escapeCodecField(value: String): String {
    val sb = StringBuilder(value.length)
    for (ch in value) {
      when (ch) {
        ESC -> sb.append("\\\\")
        '\u001E' -> sb.append("\\r")
        '\u001F' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  internal fun splitEscapedFields(record: String): List<String> {
    val fields = mutableListOf<String>()
    val current = StringBuilder()
    var escaping = false
    for (ch in record) {
      if (escaping) {
        when (ch) {
          ESC -> current.append(ESC)
          'r' -> current.append('\u001E')
          'f' -> current.append('\u001F')
          'n' -> current.append('\n')
          else -> current.append(ch)
        }
        escaping = false
      } else {
        when (ch) {
          ESC -> escaping = true
          '\u001F' -> {
            fields += current.toString()
            current.clear()
          }
          else -> current.append(ch)
        }
      }
    }
    fields += current.toString()
    return fields
  }
}

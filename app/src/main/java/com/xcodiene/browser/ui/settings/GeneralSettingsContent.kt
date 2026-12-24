package com.xcodiene.browser.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Cached
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsApplications
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.xcodiene.browser.R
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserLanguage
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.SearchEngine
import com.xcodiene.browser.settings.SitePermissionPolicy

private enum class GeneralDestructiveAction {
  HISTORY,
  CACHE,
  COOKIES_AND_SITE_DATA,
}

/**
 * General preferences, GeckoView tracking/cookies, content blocking disclosure,
 * browsing data clearing, search/language/theme, and global media/notification permissions.
 */
@Composable
fun GeneralSettingsContent(
  settings: BrowserSettings,
  cameraOsGranted: Boolean,
  micOsGranted: Boolean,
  notificationOsGranted: Boolean,
  onTrackingProtectionChanged: (TrackingProtectionLevel) -> Unit,
  onCookiePolicyChanged: (CookiePolicy) -> Unit,
  onSafeBrowsingChanged: (Boolean) -> Unit,
  onSearchEngineChanged: (SearchEngine) -> Unit,
  onBrowserLanguageChanged: (BrowserLanguage) -> Unit,
  onSearchSuggestionsChanged: (Boolean) -> Unit,
  onThemeModeChanged: (AppThemeMode) -> Unit,
  onCameraPermissionChanged: (SitePermissionPolicy) -> Unit,
  onMicrophonePermissionChanged: (SitePermissionPolicy) -> Unit,
  onNotificationPermissionChanged: (SitePermissionPolicy) -> Unit,
  onClearHistory: () -> Unit,
  onClearCache: () -> Unit,
  onClearCookiesAndSiteData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var pendingDestructiveAction by remember { mutableStateOf<GeneralDestructiveAction?>(null) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp)
        .testTag("general_settings_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      item(key = "section_privacy") {
        SettingsSection(
          title = stringResource(R.string.settings_section_privacy),
          icon = Icons.Outlined.Shield,
        ) {
          SettingsOptionGroup(
            title = stringResource(R.string.settings_tracking_protection_title),
            subtitle = stringResource(R.string.settings_tracking_protection_desc),
            options = TrackingProtectionLevel.entries,
            selectedOption = settings.privacyConfig.trackingProtectionLevel,
            optionLabel = { it.label },
            onOptionSelected = onTrackingProtectionChanged,
            testTagPrefix = "tracking_level",
          )
          SettingsDivider()
          SettingsOptionGroup(
            title = stringResource(R.string.settings_cookie_policy_title),
            subtitle = stringResource(R.string.settings_cookie_policy_desc),
            options = CookiePolicy.entries,
            selectedOption = settings.privacyConfig.cookiePolicy,
            optionLabel = { it.label },
            onOptionSelected = onCookiePolicyChanged,
            testTagPrefix = "cookie_policy",
          )
          SettingsDivider()
          SettingsSwitchRow(
            title = stringResource(R.string.settings_safe_browsing_title),
            subtitle = stringResource(R.string.settings_safe_browsing_desc),
            checked = settings.privacyConfig.safeBrowsingEnabled,
            onCheckedChange = onSafeBrowsingChanged,
            testTag = "safe_browsing_switch",
          )
          SettingsDivider()
          SettingsInfoRow(
            title = stringResource(R.string.settings_secure_browsing_title),
            subtitle = stringResource(R.string.settings_secure_browsing_desc),
            badgeText = stringResource(R.string.settings_badge_active),
            isAccent = true,
          )
        }
      }

      item(key = "section_content_blocking") {
        SettingsSection(
          title = stringResource(R.string.settings_section_content_blocking),
          icon = Icons.Outlined.Block,
          accentColor = MaterialTheme.colorScheme.secondary,
        ) {
          SettingsInfoRow(
            title = stringResource(R.string.settings_ad_blocking_title),
            subtitle = stringResource(R.string.settings_ad_blocking_desc),
            badgeText = stringResource(R.string.settings_badge_planned),
          )
          SettingsDivider()
          SettingsInfoRow(
            title = stringResource(R.string.settings_tracker_rules_title),
            subtitle = stringResource(R.string.settings_tracker_rules_desc),
            badgeText = stringResource(R.string.settings_badge_planned),
          )
        }
      }

      item(key = "section_browsing_data") {
        SettingsSection(
          title = stringResource(R.string.settings_section_browsing_data),
          icon = Icons.Outlined.DeleteOutline,
        ) {
          SettingsActionRow(
            title = stringResource(R.string.settings_clear_history_title),
            subtitle = stringResource(R.string.settings_clear_history_desc),
            icon = Icons.Outlined.History,
            onClick = { pendingDestructiveAction = GeneralDestructiveAction.HISTORY },
            testTag = "clear_history_row",
            isDestructive = true,
          )
          SettingsDivider()
          SettingsActionRow(
            title = stringResource(R.string.settings_clear_cache_title),
            subtitle = stringResource(R.string.settings_clear_cache_desc),
            icon = Icons.Outlined.Cached,
            onClick = { pendingDestructiveAction = GeneralDestructiveAction.CACHE },
            testTag = "clear_cache_row",
            isDestructive = true,
          )
          SettingsDivider()
          SettingsActionRow(
            title = stringResource(R.string.settings_clear_cookies_title),
            subtitle = stringResource(R.string.settings_clear_cookies_desc),
            icon = Icons.Outlined.Cookie,
            onClick = { pendingDestructiveAction = GeneralDestructiveAction.COOKIES_AND_SITE_DATA },
            testTag = "clear_cookies_row",
            isDestructive = true,
          )
        }
      }

      item(key = "section_search_language") {
        SettingsSection(
          title = stringResource(R.string.settings_section_search_language),
          icon = Icons.Outlined.Search,
        ) {
          SettingsOptionGroup(
            title = stringResource(R.string.settings_search_engine_title),
            subtitle = stringResource(R.string.settings_search_engine_desc),
            options = SearchEngine.entries,
            selectedOption = settings.searchEngine,
            optionLabel = { it.displayName },
            onOptionSelected = onSearchEngineChanged,
            testTagPrefix = "search_engine",
          )
          SettingsDivider()
          SettingsOptionGroup(
            title = stringResource(R.string.settings_language_title),
            subtitle = stringResource(R.string.settings_language_desc),
            options = BrowserLanguage.entries,
            selectedOption = settings.browserLanguage,
            optionLabel = { it.displayName },
            onOptionSelected = onBrowserLanguageChanged,
            testTagPrefix = "language",
          )
          SettingsDivider()
          SettingsSwitchRow(
            title = stringResource(R.string.settings_suggestions_title),
            subtitle = stringResource(R.string.settings_suggestions_desc),
            checked = settings.searchSuggestionsEnabled,
            onCheckedChange = onSearchSuggestionsChanged,
            testTag = "search_suggestions_switch",
            badgeText = stringResource(R.string.settings_badge_saved_only),
          )
        }
      }

      item(key = "section_appearance") {
        SettingsSection(
          title = stringResource(R.string.settings_section_appearance),
          icon = Icons.Outlined.Palette,
          accentColor = MaterialTheme.colorScheme.secondary,
        ) {
          SettingsOptionGroup(
            title = stringResource(R.string.settings_theme_title),
            subtitle = stringResource(R.string.settings_theme_desc),
            options = AppThemeMode.entries,
            selectedOption = settings.themeMode,
            optionLabel = { it.displayName },
            onOptionSelected = onThemeModeChanged,
            testTagPrefix = "theme_mode",
          )
        }
      }

      item(key = "section_site_permissions") {
        SettingsSection(
          title = stringResource(R.string.settings_section_permissions),
          icon = Icons.Outlined.Security,
        ) {
          SettingsOptionGroup(
            title = stringResource(R.string.settings_perm_camera_title),
            subtitle = osStatusNote(cameraOsGranted, "CAMERA"),
            options = SitePermissionPolicy.entries,
            selectedOption = settings.sitePermissions.camera,
            optionLabel = { it.displayName },
            onOptionSelected = onCameraPermissionChanged,
            testTagPrefix = "perm_camera",
          )
          SettingsDivider()
          SettingsOptionGroup(
            title = stringResource(R.string.settings_perm_microphone_title),
            subtitle = osStatusNote(micOsGranted, "RECORD_AUDIO"),
            options = SitePermissionPolicy.entries,
            selectedOption = settings.sitePermissions.microphone,
            optionLabel = { it.displayName },
            onOptionSelected = onMicrophonePermissionChanged,
            testTagPrefix = "perm_microphone",
          )
          SettingsDivider()
          SettingsOptionGroup(
            title = stringResource(R.string.settings_perm_notifications_title),
            subtitle = osStatusNote(notificationOsGranted, "POST_NOTIFICATIONS"),
            options = SitePermissionPolicy.entries,
            selectedOption = settings.sitePermissions.notifications,
            optionLabel = { it.displayName },
            onOptionSelected = onNotificationPermissionChanged,
            testTagPrefix = "perm_notifications",
          )
          SettingsDivider()
          SettingsActionRow(
            title = stringResource(R.string.settings_open_os_permissions_title),
            subtitle = stringResource(R.string.settings_open_os_permissions_desc),
            icon = Icons.Outlined.SettingsApplications,
            onClick = {
              val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
              )
              context.startActivity(intent)
            },
            testTag = "open_os_permissions_row",
          )
        }
      }

      item(key = "general_bottom_space") {
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }

  pendingDestructiveAction?.let { action ->
    val (dialogTitle, dialogBody, onConfirm) = when (action) {
      GeneralDestructiveAction.HISTORY -> Triple(
        stringResource(R.string.dialog_clear_history_title),
        stringResource(R.string.dialog_clear_history_body),
        onClearHistory,
      )
      GeneralDestructiveAction.CACHE -> Triple(
        stringResource(R.string.dialog_clear_cache_title),
        stringResource(R.string.dialog_clear_cache_body),
        onClearCache,
      )
      GeneralDestructiveAction.COOKIES_AND_SITE_DATA -> Triple(
        stringResource(R.string.dialog_clear_cookies_title),
        stringResource(R.string.dialog_clear_cookies_body),
        onClearCookiesAndSiteData,
      )
    }
    AlertDialog(
      onDismissRequest = { pendingDestructiveAction = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text(text = dialogTitle) },
      text = { Text(text = dialogBody, color = MaterialTheme.colorScheme.onSurfaceVariant) },
      confirmButton = {
        Button(
          onClick = {
            pendingDestructiveAction = null
            onConfirm()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_clear_data_button"),
        ) {
          Text(text = stringResource(R.string.settings_confirm_clear))
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDestructiveAction = null }) {
          Text(text = stringResource(R.string.settings_cancel))
        }
      },
    )
  }
}

private fun osStatusNote(osGranted: Boolean, permissionName: String): String =
  if (osGranted) {
    "Android OS permission ($permissionName): granted. Site policy enforced by GeckoSession."
  } else {
    "Android OS permission ($permissionName): not granted in current manifest."
  }

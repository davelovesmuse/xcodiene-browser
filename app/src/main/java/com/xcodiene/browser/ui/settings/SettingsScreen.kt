package com.xcodiene.browser.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.xcodiene.browser.R
import com.xcodiene.browser.privacy.CookiePolicy
import com.xcodiene.browser.privacy.TrackingProtectionLevel
import com.xcodiene.browser.settings.AppThemeMode
import com.xcodiene.browser.settings.BrowserLanguage
import com.xcodiene.browser.settings.BrowserSettings
import com.xcodiene.browser.settings.SearchEngine
import com.xcodiene.browser.settings.SitePermissionPolicy

private enum class DestructiveDataAction {
  HISTORY,
  CACHE,
  COOKIES_AND_SITE_DATA,
}

/**
 * XCODIENE Browser Settings & Privacy Dashboard.
 * Every functional control binds directly to Jetpack DataStore and GeckoView 140.0 APIs;
 * unimplemented future features are clearly labeled with zero decorative no-op toggles.
 */
@Composable
fun SettingsScreen(
  settings: BrowserSettings,
  statusMessage: String?,
  onConsumeStatusMessage: () -> Unit,
  onBack: () -> Unit,
  onTrackingProtectionChanged: (TrackingProtectionLevel) -> Unit,
  onCookiePolicyChanged: (CookiePolicy) -> Unit,
  onSafeBrowsingChanged: (Boolean) -> Unit,
  onSearchEngineChanged: (SearchEngine) -> Unit,
  onBrowserLanguageChanged: (BrowserLanguage) -> Unit,
  onSearchSuggestionsChanged: (Boolean) -> Unit,
  onThemeModeChanged: (AppThemeMode) -> Unit,
  onCameraPermissionChanged: (SitePermissionPolicy) -> Unit,
  onMicrophonePermissionChanged: (SitePermissionPolicy) -> Unit,
  onLocationPermissionChanged: (SitePermissionPolicy) -> Unit,
  onNotificationPermissionChanged: (SitePermissionPolicy) -> Unit,
  onClearHistory: () -> Unit,
  onClearCache: () -> Unit,
  onClearCookiesAndSiteData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  var pendingDestructiveAction by remember { mutableStateOf<DestructiveDataAction?>(null) }

  LaunchedEffect(statusMessage) {
    if (!statusMessage.isNullOrBlank()) {
      snackbarHostState.showSnackbar(statusMessage)
      onConsumeStatusMessage()
    }
  }

  val cameraOsGranted = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.CAMERA,
  ) == PackageManager.PERMISSION_GRANTED
  val micOsGranted = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.RECORD_AUDIO,
  ) == PackageManager.PERMISSION_GRANTED
  val locationOsGranted = ContextCompat.checkSelfPermission(
    context,
    Manifest.permission.ACCESS_FINE_LOCATION,
  ) == PackageManager.PERMISSION_GRANTED
  val notificationOsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.POST_NOTIFICATIONS,
    ) == PackageManager.PERMISSION_GRANTED
  } else {
    true
  }

  Scaffold(
    modifier = modifier
      .fillMaxSize()
      .testTag("settings_screen"),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.testTag("settings_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.cd_settings_back),
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.settings_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .widthIn(max = 680.dp)
          .testTag("settings_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        item(key = "protection_summary") {
          ProtectionSummaryCard(settings = settings)
        }

        // A. Privacy & Security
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

        // B. Content Blocking (Future Engine Preparation — Honestly Labeled)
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

        // C. Browsing Data
        item(key = "section_browsing_data") {
          SettingsSection(
            title = stringResource(R.string.settings_section_browsing_data),
            icon = Icons.Outlined.DeleteOutline,
          ) {
            SettingsActionRow(
              title = stringResource(R.string.settings_clear_history_title),
              subtitle = stringResource(R.string.settings_clear_history_desc),
              icon = Icons.Outlined.History,
              onClick = { pendingDestructiveAction = DestructiveDataAction.HISTORY },
              testTag = "clear_history_row",
              isDestructive = true,
            )
            SettingsDivider()
            SettingsActionRow(
              title = stringResource(R.string.settings_clear_cache_title),
              subtitle = stringResource(R.string.settings_clear_cache_desc),
              icon = Icons.Outlined.Cached,
              onClick = { pendingDestructiveAction = DestructiveDataAction.CACHE },
              testTag = "clear_cache_row",
              isDestructive = true,
            )
            SettingsDivider()
            SettingsActionRow(
              title = stringResource(R.string.settings_clear_cookies_title),
              subtitle = stringResource(R.string.settings_clear_cookies_desc),
              icon = Icons.Outlined.Cookie,
              onClick = { pendingDestructiveAction = DestructiveDataAction.COOKIES_AND_SITE_DATA },
              testTag = "clear_cookies_row",
              isDestructive = true,
            )
          }
        }

        // D. Search & Language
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

        // E. Appearance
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

        // F. Site Permissions
        item(key = "section_site_permissions") {
          SettingsSection(
            title = stringResource(R.string.settings_section_permissions),
            icon = Icons.Outlined.Security,
          ) {
            SettingsOptionGroup(
              title = stringResource(R.string.settings_perm_camera_title),
              subtitle = permissionStatusNote(cameraOsGranted, "CAMERA"),
              options = SitePermissionPolicy.entries,
              selectedOption = settings.sitePermissions.camera,
              optionLabel = { it.displayName },
              onOptionSelected = onCameraPermissionChanged,
              testTagPrefix = "perm_camera",
            )
            SettingsDivider()
            SettingsOptionGroup(
              title = stringResource(R.string.settings_perm_microphone_title),
              subtitle = permissionStatusNote(micOsGranted, "RECORD_AUDIO"),
              options = SitePermissionPolicy.entries,
              selectedOption = settings.sitePermissions.microphone,
              optionLabel = { it.displayName },
              onOptionSelected = onMicrophonePermissionChanged,
              testTagPrefix = "perm_microphone",
            )
            SettingsDivider()
            SettingsOptionGroup(
              title = stringResource(R.string.settings_perm_location_title),
              subtitle = permissionStatusNote(locationOsGranted, "ACCESS_FINE_LOCATION"),
              options = SitePermissionPolicy.entries,
              selectedOption = settings.sitePermissions.location,
              optionLabel = { it.displayName },
              onOptionSelected = onLocationPermissionChanged,
              testTagPrefix = "perm_location",
            )
            SettingsDivider()
            SettingsOptionGroup(
              title = stringResource(R.string.settings_perm_notifications_title),
              subtitle = permissionStatusNote(notificationOsGranted, "POST_NOTIFICATIONS"),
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

        item(key = "settings_bottom_space") {
          Spacer(modifier = Modifier.height(16.dp))
        }
      }
    }
  }

  pendingDestructiveAction?.let { action ->
    val (dialogTitle, dialogBody, onConfirm) = when (action) {
      DestructiveDataAction.HISTORY -> Triple(
        stringResource(R.string.dialog_clear_history_title),
        stringResource(R.string.dialog_clear_history_body),
        onClearHistory,
      )
      DestructiveDataAction.CACHE -> Triple(
        stringResource(R.string.dialog_clear_cache_title),
        stringResource(R.string.dialog_clear_cache_body),
        onClearCache,
      )
      DestructiveDataAction.COOKIES_AND_SITE_DATA -> Triple(
        stringResource(R.string.dialog_clear_cookies_title),
        stringResource(R.string.dialog_clear_cookies_body),
        onClearCookiesAndSiteData,
      )
    }

    AlertDialog(
      onDismissRequest = { pendingDestructiveAction = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = {
        Text(
          text = dialogTitle,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text = dialogBody,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDestructiveAction = null
            onConfirm()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
          modifier = Modifier.testTag("confirm_clear_data_button"),
        ) {
          Text(text = stringResource(R.string.settings_confirm_clear))
        }
      },
      dismissButton = {
        TextButton(
          onClick = { pendingDestructiveAction = null },
          modifier = Modifier.testTag("cancel_clear_data_button"),
        ) {
          Text(text = stringResource(R.string.settings_cancel))
        }
      },
    )
  }
}

@Composable
private fun ProtectionSummaryCard(settings: BrowserSettings) {
  val privacy = settings.privacyConfig
  val statusLabel = when {
    privacy.trackingProtectionLevel == TrackingProtectionLevel.STRICT &&
      privacy.safeBrowsingEnabled -> stringResource(R.string.protection_status_strict)
    privacy.trackingProtectionLevel == TrackingProtectionLevel.STANDARD &&
      privacy.safeBrowsingEnabled -> stringResource(R.string.protection_status_standard)
    privacy.trackingProtectionLevel == TrackingProtectionLevel.OFF &&
      !privacy.safeBrowsingEnabled -> stringResource(R.string.protection_status_minimal)
    else -> stringResource(R.string.protection_status_custom)
  }

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("protection_summary_card"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Outlined.Shield,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = statusLabel,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "ETP: ${privacy.trackingProtectionLevel.label} · Cookies: ${privacy.cookiePolicy.label} · Safe Browsing: ${if (privacy.safeBrowsingEnabled) "On" else "Off"}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun permissionStatusNote(osGranted: Boolean, permissionName: String): String {
  return if (osGranted) {
    "Android OS permission ($permissionName): granted. Site policy enforced by GeckoSession."
  } else {
    "Android OS permission ($permissionName): not granted in current manifest. Site requests cannot access hardware until declared & granted."
  }
}
